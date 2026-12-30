#!/usr/bin/env python3
"""Owner-installed AgentSetu Termux relay. No shell=True, no model-selected executable/cwd."""
import json
import hashlib
import os
from pathlib import Path
import re
import selectors
import subprocess
import sys
import time
import fcntl
import signal
import tempfile
from itertools import islice

ROOT = Path.home() / ".agentsetu"
MAX_OUTPUT = 2_000_000
IO_CHUNK = 16_384
MAX_INTENTS = 1000
MAX_REVIEW_PATCH = 800
TERMUX_BIN = "/data/data/com.termux/files/usr/bin"

def require(ok):
    if not ok:
        raise ValueError("relay guard")

def run(argv, cwd, timeout, stdin=None, env=None):
    deadline = time.monotonic() + timeout
    with selectors.DefaultSelector() as streams, subprocess.Popen(
        argv, cwd=cwd,
        stdin=subprocess.PIPE if stdin is not None else subprocess.DEVNULL,
        stdout=subprocess.PIPE, stderr=subprocess.PIPE, start_new_session=True, env=env,
    ) as p:
        try:
            output = bytearray()
            error_size = 0
            for stream in (p.stdout, p.stderr):
                os.set_blocking(stream.fileno(), False)
                streams.register(stream, selectors.EVENT_READ)
            if stdin:
                pending = memoryview(stdin)
                os.set_blocking(p.stdin.fileno(), False)
                streams.register(p.stdin, selectors.EVENT_WRITE)
            elif p.stdin is not None:
                p.stdin.close()

            while streams.get_map():
                remaining = deadline - time.monotonic()
                if remaining <= 0:
                    raise subprocess.TimeoutExpired(argv, timeout)
                for key, event in streams.select(remaining):
                    stream = key.fileobj
                    try:
                        if event == selectors.EVENT_WRITE:
                            pending = pending[os.write(key.fd, pending[:IO_CHUNK]):]
                            if pending:
                                continue
                        else:
                            chunk = os.read(key.fd, IO_CHUNK)
                            if chunk:
                                if stream is p.stdout:
                                    require(len(output) + len(chunk) <= MAX_OUTPUT)
                                    output.extend(chunk)
                                else:
                                    error_size += len(chunk)
                                    require(error_size <= MAX_OUTPUT)
                                continue
                    except BlockingIOError:
                        continue
                    except BrokenPipeError:
                        if stream is not p.stdin:
                            raise
                    streams.unregister(stream)
                    stream.close()

            return p.wait(timeout=max(0, deadline - time.monotonic())), output.decode("utf-8")
        finally:
            # Timeout or completion must not leave descendants running.
            try:
                os.killpg(p.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass
            p.wait()

def sync_directory(path):
    fd = os.open(path, os.O_RDONLY | os.O_DIRECTORY)
    try:
        os.fsync(fd)
    finally:
        os.close(fd)

def record_intent(ledger, nonce, run_id):
    ledger.mkdir(mode=0o700, exist_ok=True)
    # Older requests carry no enforceable expiry, so retain their replay receipts.
    with os.scandir(ledger) as entries:
        require(sum(1 for _ in islice(entries, MAX_INTENTS)) < MAX_INTENTS)
    fd = os.open(ledger / (nonce + ".intent"), os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
    with os.fdopen(fd, "w") as receipt:
        receipt.write(run_id + "\n")
        receipt.flush()
        os.fsync(receipt.fileno())
    sync_directory(ledger)
    sync_directory(ledger.parent)

def record_result(directory, nonce, receipt):
    directory.mkdir(mode=0o700, exist_ok=True)
    # The caller holds relay.lock. Reuse one staging path even after an abrupt exit.
    path = directory / ".pending-result"
    path.unlink(missing_ok=True)
    fd = os.open(path, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as pending:
            json.dump(receipt, pending, separators=(",", ":"))
            pending.flush()
            os.fsync(pending.fileno())
        os.replace(path, directory / (nonce + ".json"))
        sync_directory(directory)
        sync_directory(directory.parent)
    finally:
        path.unlink(missing_ok=True)

def git(work, *args):
    code, out = run(["git", "-c", "core.hooksPath=/dev/null", "-c", "core.fsmonitor=false", *args], work, 10)
    require(code == 0)
    return out if "-z" in args else out.strip()

def safe_scope_path(raw):
    return (isinstance(raw, str) and 0 < len(raw) <= 240
            and not raw.startswith("/") and all(not c.isspace() and c.isprintable() and c != "\\" for c in raw)
            and all(part.lower() not in {"", ".", "..", ".git", ".github", ".codex", ".ssh",
                                         ".gnupg", ".env", "credentials.json", "auth.json",
                                         "keystore.properties", "local.properties"}
                    and not part.lower().startswith(".env.")
                    and not part.lower().endswith((".jks", ".keystore", ".p12", ".pfx", ".pem", ".key"))
                    for part in raw.split("/")))

def workspace_evidence(work, head, allowed):
    require(not git(work, "diff", "--cached", "--name-only", "-z"))
    require(not git(work, "ls-files", "--others", "--ignored", "--exclude-standard", "-z"))
    changed = git(work, "diff", "--name-only", "--no-renames", "-z", head)
    untracked = git(work, "ls-files", "--others", "--exclude-standard", "-z")
    paths = sorted(set(changed.split("\0") + untracked.split("\0")) - {""})
    require(len(paths) <= 100)
    digest = hashlib.sha256(head.encode() + b"\0")
    total = 0
    for name in paths:
        require(safe_scope_path(name) and any(name == entry or name.startswith(entry + "/") for entry in allowed))
        path = work / name
        require(path.resolve() == path)
        digest.update(name.encode() + b"\0")
        if path.exists():
            require(path.is_file())
            with path.open("rb") as reader:
                content = reader.read(MAX_OUTPUT - total + 1)
            total += len(content)
            require(total <= MAX_OUTPUT)
            digest.update(str(path.stat().st_mode & 0o777).encode() + b"\0")
            digest.update(len(content).to_bytes(8, "big") + content)
        else:
            digest.update(b"DELETED\0")
    return len(paths), digest.hexdigest()

def review_patch(work, head):
    """Return a complete small text Git patch, or an empty owner-review signal."""
    command = ["git", "-c", "core.hooksPath=/dev/null", "-c", "core.fsmonitor=false",
               "diff", "--no-color", "--no-ext-diff", "--no-textconv", "--no-renames",
               "--no-relative", "--ignore-submodules=none", "--full-index"]
    try:
        exit_code, patch = run(command + [head, "--"], work, 10)
        require(exit_code == 0)
        if len(patch.encode()) > MAX_REVIEW_PATCH:
            return ""
        for path in git(work, "ls-files", "--others", "--exclude-standard", "-z").split("\0"):
            if not path:
                continue
            require(safe_scope_path(path))
            exit_code, addition = run(command + ["--no-index", "--", "/dev/null", path], work, 10)
            require(exit_code == 1 and addition)
            patch += addition
            if len(patch.encode()) > MAX_REVIEW_PATCH:
                return ""
        if not patch or "\0" in patch or "Binary files " in patch or "GIT binary patch" in patch:
            return ""
        return patch
    except (ValueError, UnicodeError, subprocess.TimeoutExpired, OSError):
        # A missing/large/unreadable patch cannot authorize another task.
        return ""


def main(argv):
    require(len(argv) == 7)
    repo, branch, run_id, nonce, task, attempt, prompt = argv
    require(re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", repo))
    require(re.fullmatch(r"feat/[A-Za-z0-9][A-Za-z0-9_.-]{0,79}", branch) and ".." not in branch)
    require(all(re.fullmatch(r"[0-9a-f-]{36}", s) for s in (run_id, nonce)))
    require(task in ("1","2") and attempt in ("1","2") and 0 < len(prompt) <= 3500)
    cfg = json.loads((ROOT / "relay-config.json").read_text())
    require(set(cfg) == {"repository","branch","workspace","codex","test_argv","allowed_paths","ack_isolated_workspace"})
    require(cfg["ack_isolated_workspace"] is True and cfg["repository"] == repo and cfg["branch"] == branch)
    work = Path(cfg["workspace"]).resolve(strict=True)
    codex = Path(cfg["codex"]).resolve(strict=True)
    require(work.is_dir() and work != Path.home() and codex.is_file() and os.access(codex,os.X_OK))
    tests = cfg["test_argv"]
    require(isinstance(tests,list) and 1 <= len(tests) <= 16 and all(isinstance(x,str) and 0 < len(x) <= 300 for x in tests))
    runner = Path(tests[0]).resolve(strict=True)
    require(Path(tests[0]).is_absolute() and runner.is_file() and os.access(runner, os.X_OK)
            and not runner.is_relative_to(work))
    allowed = cfg["allowed_paths"]
    require(isinstance(allowed, list) and 0 < len(allowed) <= 20 and all(safe_scope_path(x) for x in allowed))
    with (ROOT / "relay.lock").open("a+") as lock:
        fcntl.flock(lock,fcntl.LOCK_EX | fcntl.LOCK_NB)
        def scope():
            require(Path(git(work,"rev-parse","--show-toplevel")).resolve() == work)
            require(git(work,"branch","--show-current") == branch)
            expected = (f"https://github.com/{repo}.git", f"https://github.com/{repo}", f"git@github.com:{repo}.git")
            for args in (("--all",), ("--push", "--all")):
                require(git(work, "remote", "get-url", *args, "origin") in expected)
            return git(work,"rev-parse","HEAD")
        head = scope()
        require(re.fullmatch(r"[0-9a-f]{40}|[0-9a-f]{64}", head))
        before = workspace_evidence(work, head, allowed)
        version_exit, version = run([str(codex),"--version"],work,10)
        version = version.strip()
        require(version_exit == 0 and version in ("codex-cli 0.172.0-alpha.2","codex-cli 0.177.4"))
        # Persist the nonce before dispatch. A failed/unknown request cannot be retried.
        record_intent(ROOT / "relay-intents", nonce, run_id)
        command = [str(codex),"exec","--json","--ephemeral","--ignore-user-config",
                   "--sandbox","workspace-write","-c",'approval_policy="never"',
                   "-c","sandbox_workspace_write.network_access=false",
                   "-c","sandbox_workspace_write.writable_roots=[]",
                   "-c","sandbox_workspace_write.exclude_tmpdir_env_var=true",
                   "-c","sandbox_workspace_write.exclude_slash_tmp=true",
                   "-c",'shell_environment_policy.inherit="none"']
        if version == "codex-cli 0.177.4":
            command.append("--strict-config")
        scope_notice = "\nOwner-approved file or directory paths: " + json.dumps(allowed) + "."
        code, output = run(command+["-"],work,150,(prompt + scope_notice).encode())
        require(code == 0 and scope() == head)
        events = [json.loads(line) for line in output.splitlines() if line.strip()]
        require(events and events[-1].get("type") == "turn.completed"
                and sum(event.get("type") == "turn.completed" for event in events) == 1
                and not any(event.get("type") in ("turn.failed","error") for event in events))
        items = [event["item"] for event in events if event.get("type") == "item.completed"
                 and event.get("item",{}).get("type") == "agent_message"]
        if any("phase" in item for item in items):
            require(all(item.get("phase") in ("commentary","final_answer") for item in items))
            items = [item for item in items if item["phase"] == "final_answer"]
        require(len(items) == 1)
        reply = json.loads(items[0]["text"])
        require(set(reply) == {"run","nonce","role","task","attempt","decision","detail","tests"})
        require(reply["run"] == run_id and reply["nonce"] == nonce and reply["role"] == "DEVELOPER" and
                type(reply["task"]) is int and reply["task"] == int(task) and
                type(reply["attempt"]) is int and reply["attempt"] == int(attempt))
        require(reply["decision"] in ("RESULT","BLOCK") and isinstance(reply["detail"],str) and 0 < len(reply["detail"]) <= 500)
        evidence = workspace_evidence(work, head, allowed)
        if reply["decision"] == "RESULT":
            require(evidence[0] > 0 and evidence != before)
            with tempfile.TemporaryDirectory(prefix="test-", dir=ROOT) as tmp:
                clean_env = {"PATH": os.pathsep.join([str(runner.parent), TERMUX_BIN, os.defpath]), "HOME": tmp, "TMPDIR": tmp,
                             "LANG": "C.UTF-8", "GIT_CONFIG_NOSYSTEM": "1", "GIT_CONFIG_GLOBAL": os.devnull}
                status,_ = run([str(runner), *tests[1:]],work,40,env=clean_env)
            require(scope() == head and workspace_evidence(work, head, allowed) == evidence)
            reply["tests"] = "PASSED" if status == 0 else "FAILED"
            receipt = {"repository": repo, "branch": branch, "base": head, "digest": evidence[1],
                       "changedFiles": evidence[0], "testExit": status}
            patch = review_patch(work, head)
            require(scope() == head and workspace_evidence(work, head, allowed) == evidence)
            reply["evidence"] = {**receipt, "patch": patch}
            # Match Android's bounded callback. Never truncate a patch and present it as complete.
            if len(json.dumps(reply, ensure_ascii=False, separators=(",", ":")).encode()) > 1950:
                reply["evidence"]["patch"] = ""
            # Persist identity and test evidence, not the patch or model report.
            record_result(ROOT / "relay-results", nonce, {"run": run_id, "task": int(task), "attempt": int(attempt), **receipt})
        else:
            reply["tests"] = "UNKNOWN"
        print(json.dumps(reply,ensure_ascii=False,separators=(",",":")))

if __name__ == "__main__":
    try:
        main(sys.argv[1:])
    except Exception:
        # Do not leak terminal output, paths, credentials or traceback.
        print("AgentSetu relay blocked; inspect local Termux workspace.",file=sys.stderr)
        sys.exit(1)

