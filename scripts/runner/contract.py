"""Bounded candidate verification. Never evaluate a model result as a command."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import uuid

MAX_TEXT = 40_000
MAX_FILES = 4
SAFE_PATH = re.compile(r"scripts/(host|mobileagent)/[A-Za-z][A-Za-z0-9_]*\.py")
SHA = re.compile(r"[0-9a-f]{40}")
DIGEST = re.compile(r"[0-9a-f]{64}")


def require(ok, reason="invalid runner contract"):
    if not ok:
        raise ValueError(reason)


def object_from(raw):
    require(isinstance(raw, str) and 0 < len(raw) <= 120_000)
    def unique(pairs):
        result = {}
        for k, v in pairs:
            require(k not in result, "duplicate JSON key")
            result[k] = v
        return result
    result = json.loads(raw, object_pairs_hook=unique)
    require(type(result) is dict)
    return result


def git(root, *args):
    return subprocess.check_output(["git", "-C", str(root), *args], timeout=20)


def validate_candidate(root, raw, base):
    require(SHA.fullmatch(base) and git(root, "rev-parse", "HEAD").decode().strip() == base)
    require(git(root, "status", "--porcelain", "--untracked-files=all") == b"", "unclean checkout")
    obj = object_from(raw)
    require(set(obj) == {"base", "files"} and obj["base"] == base)
    files = obj["files"]
    require(type(files) is list and 1 <= len(files) <= MAX_FILES)
    result = {}
    for item in files:
        require(type(item) is dict and set(item) == {"path", "content"})
        name, content = item["path"], item["content"]
        require(type(name) is str and SAFE_PATH.fullmatch(name))
        require(not Path(name).name.startswith("test_") and name not in result)
        require(type(content) is str and 0 < len(content.encode()) <= MAX_TEXT and "\0" not in content)
        target = root / name
        require(target.is_file() and not any(p.is_symlink() for p in (target, target.parent, target.parent.parent)))
        require(target.resolve().is_relative_to(root.resolve()))
        require(git(root, "ls-files", "--error-unmatch", "--", name).decode().strip() == name)
        require(target.read_bytes() != content.encode(), "unchanged candidate")
        # Syntax-check, but never import or execute model content in verifier process.
        compile(content, name, "exec")
        result[name] = content
    return result


def diff(root):
    return git(root, "diff", "--no-ext-diff", "--binary", "HEAD", "--")


def apply_candidate(root, raw, base):
    changes = validate_candidate(root, raw, base)
    for name, content in changes.items():
        (root / name).write_bytes(content.encode())
    patch = diff(root)
    require(0 < len(patch) <= 200_000)
    require(set(git(root, "diff", "--name-only", "HEAD").decode().splitlines()) == set(changes))
    return patch, hashlib.sha256(patch).hexdigest()


def isolated_tests(root):
    """Only disposable GitHub Linux runners. Candidate code sees a read-only copy and a private tmpfs."""
    with tempfile.TemporaryDirectory(prefix="agentsetu-test-") as tmp:
        staging = Path(tmp)
        # Bubblewrap resolves the mount after changing UID. Allow traversal of this
        # random directory without allowing enumeration of its contents.
        staging.chmod(0o711)
        scratch = staging / "candidate"
        scratch.mkdir(mode=0o755)
        for name in ("host", "mobileagent"):
            source = root / "scripts" / name
            require(source.is_dir() and not any(p.is_symlink() for p in source.rglob("*")))
            shutil.copytree(source, scratch / "scripts" / name,
                            ignore=shutil.ignore_patterns("__pycache__", "*.pyc"))
        command = ["sudo", "-n", "timeout", "--kill-after=10s", "180s", "/usr/bin/bwrap",
                   "--unshare-user", "--unshare-all", "--disable-userns", "--uid", "65534", "--gid", "65534",
                   "--cap-drop", "ALL", "--new-session", "--die-with-parent", "--clearenv",
                   "--ro-bind", "/usr", "/usr", "--tmpfs", "/usr/local",
                   "--ro-bind", "/etc/ssl/openssl.cnf", "/etc/ssl/openssl.cnf", "--symlink", "usr/bin", "/bin",
                   "--symlink", "usr/lib", "/lib", "--symlink", "usr/lib64", "/lib64", "--proc", "/proc",
                   "--dev", "/dev", "--size", "536870912", "--perms", "1777", "--tmpfs", "/tmp",
                   "--ro-bind", str(scratch), "/candidate", "--chdir", "/candidate",
                   "--setenv", "PATH", "/usr/bin:/bin", "--setenv", "HOME", "/tmp/home", "--setenv", "LANG", "C.UTF-8",
                   "--setenv", "PYTHONDONTWRITEBYTECODE", "1",
                   "--setenv", "AGENTSETU_ISOLATED_CANDIDATE", "1", "--"]
        # This fixed probe never imports candidate code. Native startup errors can be logged safely here.
        probe = subprocess.run([*command, "python3", "-I", "-c",
                                "import os, pathlib, socket; "
                                "assert os.getuid() == 65534; "
                                "assert pathlib.Path('/etc/ssl/openssl.cnf').is_file(); "
                                "assert os.statvfs('/candidate').f_flag & os.ST_RDONLY; "
                                "pathlib.Path('/tmp/probe').touch(); "
                                "sock = socket.socket(); sock.bind(('127.0.0.1', 0)); sock.close()"],
                               timeout=20)
        if probe.returncode != 0:
            return probe.returncode
        # Never emit candidate-controlled output into GitHub's workflow-command stream.
        process = subprocess.run([*command, "bash", "-eu", "-c",
                                  "mkdir -m 700 /tmp/home; python3 -m unittest discover -s scripts/host; "
                                  "python3 -m unittest discover -s scripts/mobileagent"],
                                 stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=210)
        if process.returncode:
            print(f"Isolated candidate fixture process exited {process.returncode}", flush=True)
        return process.returncode


def validate_review(raw, digest, tests_passed):
    require(DIGEST.fullmatch(digest))
    obj = object_from(raw)
    require(set(obj) == {"digest", "decision", "detail"} and obj["digest"] == digest)
    require(obj["decision"] in ("ACCEPT", "CORRECT", "BLOCK"))
    require(type(obj["detail"]) is str and 0 < len(obj["detail"]) <= 1200)
    require(not any(ord(c) < 32 and c not in "\n\t" for c in obj["detail"]))
    require(obj["decision"] != "ACCEPT" or tests_passed, "failed tests cannot be accepted")
    return obj


def output(name, value):
    require(name in {"digest", "tests", "decision"} and re.fullmatch(r"[a-zA-Z0-9_-]+", value))
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as f:
        f.write(f"{name}={value}\n")


def final_receipt(env):
    require(env["FIRST_RESULT"] == "success")
    if env["FIRST_DECISION"] == "ACCEPT" and env["SECOND_RESULT"] == "skipped":
        attempt, selected = 1, "FIRST"
    else:
        require(env["FIRST_DECISION"] == "CORRECT" and env["SECOND_RESULT"] == "success"
                and env["SECOND_DECISION"] == "ACCEPT", "No independently tested candidate")
        attempt, selected = 2, "SECOND"
    digest, artifact = env[selected + "_DIGEST"], env[selected + "_ARTIFACT"]
    require(DIGEST.fullmatch(digest) and re.fullmatch(r"[1-9][0-9]{0,18}", artifact))
    require(SHA.fullmatch(env["GITHUB_SHA"]) and str(uuid.UUID(env["REQUEST_ID"])) == env["REQUEST_ID"])
    for field in ("GITHUB_RUN_ID", "GITHUB_RUN_ATTEMPT"):
        require(re.fullmatch(r"[1-9][0-9]{0,18}", env[field]))
    return {"schema": 1, "source_commit": env["GITHUB_SHA"], "request_id": env["REQUEST_ID"],
            "run_id": int(env["GITHUB_RUN_ID"]), "run_attempt": int(env["GITHUB_RUN_ATTEMPT"]),
            "candidate_attempt": attempt, "candidate_artifact_id": int(artifact),
            "patch_sha256": digest, "review_decision": "ACCEPT", "test_exit": 0}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("mode", choices=("verify", "review", "final"))
    args = parser.parse_args()
    if args.mode == "verify":
        root = Path.cwd().resolve()
        patch, digest = apply_candidate(root, os.environ["CANDIDATE"], os.environ["BASE_SHA"])
        result = isolated_tests(root)
        require(diff(root) == patch, "candidate altered by tests")
        artifact = Path(os.environ["RUNNER_TEMP"]) / "agentsetu-candidate"
        artifact.mkdir(mode=0o700, exist_ok=False)
        (artifact / "candidate.patch").write_bytes(patch)
        (artifact / "evidence.json").write_text(json.dumps({"base":os.environ["BASE_SHA"],
            "digest":digest, "test_exit":result}, indent=2))
        output("digest", digest)
        output("tests", "passed" if result == 0 else "failed")
    elif args.mode == "review":
        require(os.environ["TEST_RESULT"] in ("passed", "failed"))
        review = validate_review(os.environ["REVIEW"], os.environ["EVIDENCE_DIGEST"],
                                 os.environ["TEST_RESULT"] == "passed")
        output("decision", review["decision"])
    else:
        derived = final_receipt(os.environ)
        artifact = Path(os.environ["RUNNER_TEMP"]) / "agentsetu-final-receipt.json"
        with artifact.open("x", encoding="utf-8") as f:
            json.dump(derived, f, indent=2)

if __name__ == "__main__":
    try:
        main()
    except Exception:
        # Input and exception strings may include model output. Never echo them.
        raise SystemExit("AgentSetu runner contract blocked; inspect trusted workflow.")
