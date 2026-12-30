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
import resource
import stat
import uuid
from itertools import islice

ROOT = Path.home() / ".agentsetu"
MAX_OUTPUT = 2_000_000
IO_CHUNK = 16_384
MAX_INTENTS = 1000
MAX_REVIEW_PATCH = 800
MAX_TEST_FILE_BYTES = 16 * 1024 * 1024
MAX_TEST_GROWTH_BYTES = 128 * 1024 * 1024
MIN_FREE_BYTES = 128 * 1024 * 1024
MAX_TEST_TREE_ENTRIES = 30_000
MAX_TEST_NEW_ENTRIES = 4_000
MONITOR_INTERVAL = 0.5
NONCE_TTL_MS = 5 * 60 * 1000
NONCE_FUTURE_MS = 30 * 1000
RETENTION_MS = 7 * 24 * 60 * 60 * 1000
TERMUX_BIN = "/data/data/com.termux/files/usr/bin"

def require(ok):
    if not ok:
        raise ValueError("relay guard")

class WorkspaceBudget:
    """Best-effort sampled aggregate guard; not a kernel quota or sandbox."""
    def __init__(self, roots):
        self.roots = tuple(Path(root).resolve(strict=True) for root in roots)
        require(all(root.is_dir() for root in self.roots))
        self.before_bytes, self.before_entries = self.measure()
        self.check()

    def measure(self):
        total = entries = 0
        # fwalk uses directory descriptors and does not follow swapped symlinks.
        def fail(error):
            raise error
        for root in self.roots:
            require(root.resolve(strict=True) == root and root.is_dir())
            for _, dirs, names, fd in os.fwalk(root, follow_symlinks=False, onerror=fail):
                for name in dirs + names:
                    entries += 1
                    require(entries <= MAX_TEST_TREE_ENTRIES)
                    try:
                        info = os.stat(name, dir_fd=fd, follow_symlinks=False)
                    except FileNotFoundError:
                        continue  # Concurrent temporary-file cleanup.
                    total += max(info.st_size, getattr(info, "st_blocks", 0) * 512)
        return total, entries

    def check(self):
        for root in self.roots:
            fs = os.statvfs(root)
            require(fs.f_bavail * fs.f_frsize >= MIN_FREE_BYTES)
        total, entries = self.measure()
        require(total <= self.before_bytes + MAX_TEST_GROWTH_BYTES and
                entries <= self.before_entries + MAX_TEST_NEW_ENTRIES)


def run(argv, cwd, timeout, stdin=None, env=None, file_limit=None, monitor=None):
    def limit_test_files():
        # The relay process is single-threaded. The limit is inherited by test
        # descendants; it is per-file, not an aggregate filesystem quota.
        soft, hard = resource.getrlimit(resource.RLIMIT_FSIZE)
        bound = min(value for value in (file_limit, soft, hard) if value != resource.RLIM_INFINITY)
        resource.setrlimit(resource.RLIMIT_FSIZE, (bound, bound))
        resource.setrlimit(resource.RLIMIT_CORE, (0, 0))
    deadline = time.monotonic() + timeout
    if monitor is not None:
        monitor()
    next_check = time.monotonic() + MONITOR_INTERVAL
    with selectors.DefaultSelector() as streams, subprocess.Popen(
        argv, cwd=cwd,
        stdin=subprocess.PIPE if stdin is not None else subprocess.DEVNULL,
        stdout=subprocess.PIPE, stderr=subprocess.PIPE, start_new_session=True, env=env,
        preexec_fn=limit_test_files if file_limit is not None else None,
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
                if monitor is not None and time.monotonic() >= next_check:
                    monitor()
                    next_check = time.monotonic() + MONITOR_INTERVAL
                wait = remaining if monitor is None else min(remaining, max(0, next_check - time.monotonic()))
                for key, event in streams.select(wait):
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

            while monitor is not None and p.poll() is None:
                monitor()
                remaining = deadline - time.monotonic()
                if remaining <= 0:
                    raise subprocess.TimeoutExpired(argv, timeout)
                try:
                    p.wait(timeout=min(remaining, MONITOR_INTERVAL))
                except subprocess.TimeoutExpired:
                    pass
            status = p.wait(timeout=max(0, deadline - time.monotonic()))
            if monitor is not None:
                monitor()
            return status, output.decode("utf-8")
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

def nonce_time(nonce):
    parsed = uuid.UUID(nonce)
    require(str(parsed) == nonce and parsed.version == 7 and parsed.variant == uuid.RFC_4122)
    return parsed.int >> 80

def read_clock(path):
    try:
        fd = os.open(path, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    except FileNotFoundError:
        return None
    with os.fdopen(fd, "rb") as clock:
        info = os.fstat(clock.fileno())
        require(stat.S_ISREG(info.st_mode) and info.st_nlink == 1 and info.st_uid == os.getuid()
                and not info.st_mode & 0o077)
        raw = clock.read(32)
        require(re.fullmatch(rb"[0-9]{1,15}\n", raw))
        return int(raw)

def persist_clock(ledger, now):
    pending = ledger / ".clock.pending"
    pending.unlink(missing_ok=True)
    fd = os.open(pending, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
    try:
        with os.fdopen(fd, "w") as clock:
            clock.write(str(now) + "\n")
            clock.flush()
            os.fsync(clock.fileno())
        os.replace(pending, ledger / ".clock")
        sync_directory(ledger)
        sync_directory(ledger.parent)
    finally:
        pending.unlink(missing_ok=True)

def record_intent(ledger, nonce, run_id, results, now_ms=None):
    # Version 7 binds an immutable creation timestamp to the nonce identity.
    # Older v4 requests have no enforceable expiry; the new entrypoint refuses
    # them. Leave their existing relay-intents/relay-results trees untouched.
    now = int(time.time() * 1000) if now_ms is None else now_ms
    issued = nonce_time(nonce)
    require(0 <= now < (1 << 48) and now - NONCE_TTL_MS <= issued <= now + NONCE_FUTURE_MS)
    ledger.mkdir(mode=0o700, exist_ok=True)
    require(ledger.resolve() == ledger and ledger.stat().st_uid == os.getuid() and not ledger.stat().st_mode & 0o077)
    floor = read_clock(ledger / ".clock")
    with os.scandir(ledger) as entries:
        names = [entry.name for entry in islice(entries, MAX_INTENTS + 3)]
    require(len(names) <= MAX_INTENTS + 2)
    intents = [name for name in names if name not in (".clock", ".clock.pending")]
    require(all(name.endswith(".intent") for name in intents))
    require(floor is not None or not intents)
    require(floor is None or now >= floor)  # Clock rollback cannot resurrect a pruned nonce.
    # Persist the high-water clock BEFORE pruning anything.
    persist_clock(ledger, now)
    for name in intents:
        prior = name.removesuffix(".intent")
        created = nonce_time(prior)
        info = (ledger / name).lstat()
        require(stat.S_ISREG(info.st_mode) and info.st_nlink == 1 and info.st_uid == os.getuid()
                and not info.st_mode & 0o077)
        if created + NONCE_TTL_MS + RETENTION_MS < now:
            # Preserve result/uncertain intent together through the retention
            # window. Delete receipt first; a crash can leave an intent, never
            # allow an expired nonce to dispatch again.
            if results.exists():
                require(results.resolve() == results and not results.stat().st_mode & 0o077)
                (results / (prior + ".json")).unlink(missing_ok=True)
                sync_directory(results)
            (ledger / name).unlink()
            sync_directory(ledger)
    with os.scandir(ledger) as entries:
        require(sum(entry.name.endswith(".intent") for entry in entries) < MAX_INTENTS)
    fd = os.open(ledger / (nonce + ".intent"), os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
    with os.fdopen(fd, "w") as receipt:
        receipt.write(run_id + "\n")
        receipt.flush()
        os.fsync(receipt.fileno())
    sync_directory(ledger)
    sync_directory(ledger.parent)

def record_result(directory, nonce, receipt):
    directory.mkdir(mode=0o700, exist_ok=True)
    require(directory.resolve() == directory and directory.stat().st_uid == os.getuid()
            and not directory.stat().st_mode & 0o077)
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
            info = path.lstat()
            require(stat.S_ISREG(info.st_mode) and info.st_nlink == 1)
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


def prepare_native(root, work, binary_dir, run_process):
    from termux_native import NativeTermux
    native = NativeTermux(root, work, binary_dir)
    native.preflight(run_process)
    native.preflight_developer()
    return native


def check_native():
    """Owner-operated capability probe only; no repo/config, CLI, network request or nonce."""
    require(ROOT.is_dir() and ROOT.resolve(strict=True) == ROOT and not ROOT.is_symlink())
    with tempfile.TemporaryDirectory(prefix="owner-native-check-", dir=ROOT) as raw:
        fixture = Path(raw) / "workspace"
        fixture.mkdir()
        prepare_native(ROOT, fixture, TERMUX_BIN, run)
    print("AgentSetu native isolation preflight passed (local fixture only; CLI and device workflow remain unverified).")


def main(argv):
    if argv == ["--check-native"]:
        check_native()
        return
    require(len(argv) == 7)
    repo, branch, run_id, nonce, task, attempt, prompt = argv
    require(re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", repo))
    require(re.fullmatch(r"feat/[A-Za-z0-9][A-Za-z0-9_.-]{0,79}", branch) and ".." not in branch)
    require(all(re.fullmatch(r"[0-9a-f-]{36}", s) for s in (run_id, nonce)))
    # The v2 protocol rejects old timestamp-free requests before a dispatch.
    require(str(uuid.UUID(run_id)) == run_id)
    nonce_time(nonce)
    require(task in ("1","2") and attempt in ("1","2") and 0 < len(prompt) <= 3500)
    cfg = json.loads((ROOT / "relay-config.json").read_text())
    require(set(cfg) == {"repository","branch","workspace","codex","test_argv","allowed_paths","ack_isolated_workspace"})
    require(cfg["ack_isolated_workspace"] is True and cfg["repository"] == repo and cfg["branch"] == branch)
    work = Path(cfg["workspace"]).resolve(strict=True)
    codex = Path(cfg["codex"]).resolve(strict=True)
    require(work.is_dir() and work != Path.home() and codex.is_file() and os.access(codex,os.X_OK))
    private_root = ROOT.resolve(strict=True)
    require(private_root == ROOT and not private_root.is_relative_to(work) and
            not work.is_relative_to(private_root) and not codex.is_relative_to(work))
    tests = cfg["test_argv"]
    require(isinstance(tests,list) and 1 <= len(tests) <= 16 and all(isinstance(x,str) and 0 < len(x) <= 300 for x in tests))
    runner = Path(tests[0]).resolve(strict=True)
    require(Path(tests[0]).is_absolute() and runner.is_file() and os.access(runner, os.X_OK)
            and not runner.is_relative_to(work))
    allowed = cfg["allowed_paths"]
    require(isinstance(allowed, list) and 0 < len(allowed) <= 12 and all(safe_scope_path(x) for x in allowed))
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
        # Fail before consuming a nonce or contacting a provider if native
        # test/metadata isolation cannot actually be demonstrated.
        native = prepare_native(ROOT, work, TERMUX_BIN, run)
        codex_home = Path(os.environ.get("CODEX_HOME", str(Path.home() / ".codex"))).resolve(strict=True)
        require(codex_home.is_dir() and not codex_home.is_relative_to(work) and
                not work.is_relative_to(codex_home) and not ROOT.is_relative_to(codex_home))
        # Persist the nonce before dispatch. A failed/unknown request cannot be retried.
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
        with tempfile.TemporaryDirectory(prefix="developer-runtime-", dir=ROOT) as scratch:
            env = dict(os.environ, CODEX_HOME=str(codex_home), TMPDIR=scratch)
            budget = WorkspaceBudget((work, codex_home, Path(scratch)))
            scoped = native.developer(allowed, [codex_home, Path(scratch)], command + ["-"])
            record_intent(ROOT / "relay-intents-v2", nonce, run_id, ROOT / "relay-results-v2")
            code, output = run(scoped, work, 150, (prompt + scope_notice).encode(), env=env,
                               file_limit=MAX_TEST_FILE_BYTES, monitor=budget.check)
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
            status,_ = native.run_tests(run, git, runner, tests[1:],
                                        time.monotonic() + 40, MAX_TEST_FILE_BYTES)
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
            record_result(ROOT / "relay-results-v2", nonce, {"run": run_id, "task": int(task), "attempt": int(attempt), **receipt})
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

