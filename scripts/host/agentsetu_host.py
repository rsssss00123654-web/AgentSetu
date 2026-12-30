#!/usr/bin/env python3
"""Opt-in single-workspace Codex host. No network listener until owner invokes serve."""
import argparse
import hashlib
import difflib
import json
import os
from pathlib import Path
import re
import selectors
import signal
import sqlite3
import ssl
import stat
import subprocess
import threading
import tempfile
import time
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from device_auth import DeviceSessionAuth
from isolated_tests import TestSandbox
from scoped_writes import validated_roots, wrapped_command, require_persistent_quota

REPO_RE = re.compile(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")
BRANCH_RE = re.compile(r"(?:feat|fix|chore|docs|test)/[A-Za-z0-9][A-Za-z0-9._/-]{0,100}")
ID_RE = re.compile(r"[a-f0-9-]{36}")
SHA_RE = re.compile(r"[0-9a-f]{40,64}")
MAX_OUTPUT = 4 * 1024 * 1024
MAX_REQUEST = 16_384
SUPPORTED_CLI_VERSIONS = {"codex-cli 0.172.0-alpha.2", "codex-cli 0.177.4"}
TERMINAL = {"READY_FOR_REVIEW", "FAILED", "STOPPED", "UNKNOWN", "PUSHED"}

def require(condition, message):
    if not condition:
        raise ValueError(message)

def bounded_command(args, cwd, env, timeout, stop=lambda: False, stdin=None, output_limit=MAX_OUTPUT):
    """No shell. Bound duration/output, stop process group, never replay."""
    with tempfile.TemporaryFile() as input_file:
        if stdin is not None:
            input_file.write(stdin)
            input_file.seek(0)
        proc = subprocess.Popen(args, cwd=cwd, env=env, stdin=input_file if stdin is not None else subprocess.DEVNULL,
                                stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, start_new_session=True)
    try:
        result = bytearray()
        deadline = time.monotonic() + timeout
        with selectors.DefaultSelector() as sel:
            sel.register(proc.stdout, selectors.EVENT_READ)
            while True:
                if stop():
                    raise InterruptedError("stop requested")
                if time.monotonic() >= deadline:
                    raise TimeoutError("command deadline")
                for key, _ in sel.select(0.1):
                    chunk = os.read(key.fd, 65536)
                    if not chunk:
                        sel.unregister(key.fileobj)
                    result.extend(chunk)
                    require(len(result) <= output_limit, "command output exceeded limit")
                if proc.poll() is not None and not sel.get_map():
                    return proc.returncode, bytes(result)
    finally:
        # Also kill any surviving child in the process group, not merely the CLI.
        try:
            os.killpg(proc.pid, signal.SIGTERM)
        except ProcessLookupError:
            pass
        try:
            proc.wait(timeout=2)
        except subprocess.TimeoutExpired:
            os.killpg(proc.pid, signal.SIGKILL)
            proc.wait()
        try:
            os.killpg(proc.pid, signal.SIGKILL)
        except ProcessLookupError:
            pass
        proc.stdout.close()
        if proc.stdin and not proc.stdin.closed:
            proc.stdin.close()

def json_object(raw):
    def unique(pairs):
        obj = {}
        for k, v in pairs:
            require(k not in obj, "duplicate JSON key")
            obj[k] = v
        return obj
    obj = json.loads(raw, object_pairs_hook=unique)
    require(isinstance(obj, dict), "expected JSON object")
    return obj

class Host:
    def __init__(self, workspace, repo, branch, codex, codex_home, model, state_dir, tests,
                 allow_push=False, timeout=300, runner=bounded_command, quota_check=require_persistent_quota):
        self.workspace = Path(workspace).resolve(strict=True)
        self.codex = Path(codex).resolve(strict=True)
        self.codex_home = Path(codex_home).resolve(strict=True)
        self.repo, self.branch, self.model = repo, branch, model
        require(REPO_RE.fullmatch(repo) and all(x not in (".", "..") for x in repo.split("/")), "invalid repository")
        require(BRANCH_RE.fullmatch(branch) and ".." not in branch and not branch.endswith(("/", ".", ".lock")), "feature branch only")
        require(re.fullmatch(r"[A-Za-z0-9_.:-]{1,100}", model), "exact model required")
        require(self.workspace.is_dir() and not self.codex.is_relative_to(self.workspace) and self.codex.is_file() and os.access(self.codex, os.X_OK), "invalid workspace or CLI")
        require(self.codex_home.is_dir() and not self.codex_home.is_relative_to(self.workspace) and not self.workspace.is_relative_to(self.codex_home), "separate Codex home required")
        require(type(timeout) is int and 10 <= timeout <= 1800, "invalid deadline")
        require(isinstance(tests, list) and 0 < len(tests) <= 12 and all(isinstance(i, str) and 0 < len(i) <= 500 and "\0" not in i for i in tests), "owner-configured test argv required")
        test_runner = Path(tests[0]).resolve(strict=True)
        require(Path(tests[0]).is_absolute() and test_runner.is_file() and os.access(test_runner, os.X_OK)
                and not test_runner.is_relative_to(self.workspace), "trusted external test runner required")
        self.tests, self.allow_push, self.timeout, self.runner = [str(test_runner),*tests[1:]], allow_push, timeout, runner
        self.test_sandbox = TestSandbox()
        self.state_dir = Path(state_dir).resolve()
        require(not self.state_dir.is_relative_to(self.workspace) and not self.workspace.is_relative_to(self.state_dir) and not self.state_dir.is_relative_to(self.codex_home) and not self.codex_home.is_relative_to(self.state_dir), "separate private state directory required")
        self.state_dir.mkdir(mode=0o700, parents=True, exist_ok=True)
        self.quota_check = quota_check
        self.quota_check(self.workspace, self.codex_home, self.state_dir)
        require(self.state_dir.stat().st_mode & 0o077 == 0, "state directory must be private")
        import fcntl
        self.lock_file = open(self.state_dir / "host.lock", "a")
        fcntl.flock(self.lock_file, fcntl.LOCK_EX | fcntl.LOCK_NB)
        self.db = sqlite3.connect(self.state_dir / "jobs.sqlite", check_same_thread=False)
        self.db.execute("PRAGMA synchronous=FULL")
        self.db.execute("CREATE TABLE IF NOT EXISTS job (id TEXT PRIMARY KEY, body TEXT NOT NULL)")
        self.db.commit()
        self.guard = threading.RLock()
        self.condition = threading.Condition(self.guard)
        self.relay_pending = None
        self.stop = threading.Event()
        self.thread = None
        self.env = {"PATH": os.defpath, "LANG": "C.UTF-8", "HOME": str(self.codex_home.parent),
                    "CODEX_HOME": str(self.codex_home), "GIT_TERMINAL_PROMPT": "0", "GIT_CONFIG_NOSYSTEM": "1"}
        # Git publication uses the owner's local git credential helper; never pass the bridge bearer to subprocesses.
        self.git_env = {**self.env, "HOME": str(Path.home())}
        self.validate_scope()
        old = self.status()
        if old and old["state"] == "PUBLISHING" and old.get("commit") and self.remote_confirms_publication(old["commit"]):
            self.update(old, state="PUSHED", reason="Remote branch matches the reviewed commit after host restart")
        elif old and old["state"] in ("RUNNING", "PUBLISHING", "STOP_REQUESTED"):
            self.update(old, state="UNKNOWN", reason="Host restarted; inspect workspace and remote before any new run",
                        **({"paused":False,"pauseRequested":False,"relayId":""} if old.get("automatic") else {}))
    def close(self):
        self.stop.set()
        if self.thread:
            self.thread.join()
        self.db.close()
        self.lock_file.close()
    def git(self, *args, timeout=20, stop=lambda: False):
        code, raw = self.runner(["git", "-c", "core.hooksPath=/dev/null", "-c", "core.fsmonitor=false", "-c", "protocol.file.allow=never",
                                 "-C", str(self.workspace), *args], self.workspace, self.git_env, timeout, stop)
        require(code == 0, "git operation failed")
        return raw
    def validate_scope(self):
        require(self.git("rev-parse", "--show-toplevel").decode().strip() == str(self.workspace), "workspace must be Git root")
        require(self.git("symbolic-ref", "--short", "HEAD").decode().strip() == self.branch, "wrong branch")
        expected = "https://github.com/" + self.repo + ".git"
        require(self.git("remote", "get-url", "--all", "origin").decode().splitlines() == [expected], "wrong origin")
        require(self.git("remote", "get-url", "--push", "--all", "origin").decode().splitlines() == [expected], "wrong push origin")
        head = self.git("rev-parse", "HEAD").decode().strip()
        require(SHA_RE.fullmatch(head), "invalid HEAD")
        return head
    def require_no_ignored_files(self):
        require(not self.git("ls-files", "--others", "--ignored", "--exclude-standard", "-z"),
                "ignored files present; use a clean disposable clone")

    def scope(self):
        return {"repository": self.repo, "branch": self.branch, "model": self.model, "allowPush": self.allow_push}
    def status(self):
        with self.guard:
            row = self.db.execute("SELECT body FROM job ORDER BY rowid DESC LIMIT 1").fetchone()
            return json.loads(row[0]) if row else None
    def update(self, row, **changes):
        with self.guard:
            row = {**row, **changes}
            self.db.execute("INSERT INTO job(id,body) VALUES (?,?) ON CONFLICT(id) DO UPDATE SET body=excluded.body",
                            (row["id"], json.dumps(row, ensure_ascii=True)))
            self.db.commit()
            return row
    def submit(self, body, correction=False, automatic=False):
        fields = {"id","repository","branch","goal","allowedPaths","approved"}
        if correction: fields |= {"previousId","digest"}
        if automatic: fields |= {"criteria","maxTasks"}
        optional = {"plannerMode","tokenBudget","estimatedBudgetMicros","inputRateMicros","outputRateMicros","strictMoney","projectContext","projectContextApproved"} if automatic else set()
        require(fields <= set(body) <= fields | optional and not (automatic and correction), "wrong request fields")
        from automatic_loop import validate_config, validate_paths
        require(body["approved"] is True, "explicit execution approval required")
        validate_paths(body["allowedPaths"])
        if automatic:
            validate_config(body)
        identifier, goal = body["id"], body["goal"]
        require(isinstance(identifier, str) and ID_RE.fullmatch(identifier) and str(uuid.UUID(identifier)) == identifier, "invalid request ID")
        require(body["repository"] == self.repo and body["branch"] == self.branch, "scope mismatch")
        require(isinstance(goal,str) and 1 <= len(goal.strip()) <= 4000 and len(goal) <= 4000 and "\0" not in goal, "invalid goal")
        with self.guard:
            previous = self.db.execute("SELECT body FROM job WHERE id=?", (identifier,)).fetchone()
            if previous:
                existing = json.loads(previous[0])
                require(existing["goalHash"] == hashlib.sha256(json.dumps(body,sort_keys=True).encode()).hexdigest(), "request identity conflict")
                return existing
            existing = self.status()
            require(self.db.execute("SELECT count(*) FROM job").fetchone()[0] < 100, "host journal limit reached")
            base = self.validate_scope()
            self.require_no_ignored_files()
            validated_roots(self.workspace, body["allowedPaths"])
            if correction:
                require(existing and not existing.get("automatic") and existing["state"] in ("READY_FOR_REVIEW", "FAILED") and existing["id"] == body["previousId"]
                        and existing["digest"] == body["digest"] and existing["digest"] and existing["attempt"] == 1
                        and existing.get("allowedPaths") == body["allowedPaths"]
                        and existing["base"] == base and self.evidence(base) == (existing["paths"],existing["digest"]), "correction not authorized")
            else:
                require(existing is None or existing["state"] == "PUSHED", "host already has an unresolved run; owner reconciliation required")
                require(not self.git("status","--porcelain=v1","-z","--untracked-files=all"), "workspace must be clean")
            row = self.update({"id": identifier, "repository": self.repo, "branch": self.branch,
                               "base": base, "goalHash": hashlib.sha256(json.dumps(body,sort_keys=True).encode()).hexdigest(),
                               "state": "RUNNING", "attempt": 2 if correction else 1, "reason": "Codex task reserved", "paths": [], "digest": "",
                               "testExit": None, "codexExit": None, "commit": "", "allowedPaths": body["allowedPaths"],
                               **({"automatic":True,"loopPhase":"PRECHECK","taskNumber":0,
                                   "modelCalls":0,"checkpoints":[],"maxTasks":body["maxTasks"],
                                   "pauseRequested":False,"paused":False,"relayId":"",
                                   "plannerMode":body.get("plannerMode","HOST"),
                                   "tokenBudget":body.get("tokenBudget",500000),"inputTokens":0,"outputTokens":0,
                                   "usageUnknown":False,"estimatedBudgetMicros":body.get("estimatedBudgetMicros",0),
                                   "estimatedMicros":0,
                                   **({"projectContextSha256":hashlib.sha256(body["projectContext"].encode("utf-8")).hexdigest()}
                                      if "projectContext" in body else {})} if automatic else {})})
            self.stop.clear()
            self.relay_pending = None
            if automatic:
                from automatic_loop import run_loop
                self.thread = threading.Thread(target=run_loop, args=(self,row,body), daemon=True)
            else:
                self.thread = threading.Thread(target=self.execute, args=(row,goal), daemon=True)
            self.thread.start()
            return row
    def evidence(self, base):
        require(self.validate_scope() == base, "HEAD changed during task")
        self.require_no_ignored_files()
        tracked = self.git("diff","--name-only","--no-renames","-z",base).split(b"\0")
        untracked = self.git("ls-files","--others","--exclude-standard","-z").split(b"\0")
        paths = sorted(set(p for p in tracked + untracked if p))
        require(0 < len(paths) <= 100, "expected bounded changed files")
        digest = hashlib.sha256(base.encode() + b"\0")
        names = []
        for raw in paths:
            name = raw.decode("utf-8")
            p = self.workspace / name
            require(len(name) <= 240 and all(ord(c) >= 32 and ord(c) != 127 for c in name), "unsafe file name")
            require(not p.is_symlink() and p.resolve() == p and ".git" not in Path(name).parts, "unsafe changed path")
            digest.update(raw + b"\0")
            if p.exists():
                info = p.lstat()
                require(stat.S_ISREG(info.st_mode) and info.st_nlink == 1 and info.st_size <= MAX_OUTPUT,
                        "unsafe or oversized changed file")
                content = p.read_bytes()
                digest.update(b"FILE" + len(content).to_bytes(8,"big") + content)
                digest.update(str(p.stat().st_mode & 0o777).encode() + b"\0")
            else:
                digest.update(b"DELETED")
            names.append(name)
        return names, digest.hexdigest()
    def verify_cli(self):
        self.quota_check(self.workspace, self.codex_home, self.state_dir)
        code, version = self.runner([str(self.codex), "--version"], self.workspace, self.env, 10, self.stop.is_set)
        version = version.decode().strip()
        require(code == 0 and version in SUPPORTED_CLI_VERSIONS, "CLI version must be reviewed")
        return version

    def cli_command(self, version, write):
        require(version in SUPPORTED_CLI_VERSIONS, "CLI version must be reviewed")
        command = [str(self.codex), "exec", "--json", "--ephemeral", "--ignore-user-config",
                   "--sandbox", "workspace-write" if write else "read-only", "--model", self.model,
                   "--cd", str(self.workspace), "-c", 'approval_policy="never"',
                   "-c", 'shell_environment_policy.inherit="none"']
        # The newer CLI advertises strict config validation; fail rather than
        # silently ignoring unknown legacy security settings.
        if version == "codex-cli 0.177.4":
            command += ["--strict-config"]
        if write:
            command += ["-c", "sandbox_workspace_write.network_access=false",
                        "-c", "sandbox_workspace_write.writable_roots=[]",
                        "-c", "sandbox_workspace_write.exclude_tmpdir_env_var=true",
                        "-c", "sandbox_workspace_write.exclude_slash_tmp=true"]
        return command + ["-"]

    def run_cli(self, version, write, allowed_paths, timeout, prompt):
        self.quota_check(self.workspace, self.codex_home, self.state_dir)
        command = self.cli_command(version, write)
        if write:
            validated_roots(self.workspace, allowed_paths)
        # Separate trusted CLI scratch and auth state; the existing native
        # CLI sandbox still excludes them from the agent's writable roots.
        with tempfile.TemporaryDirectory(prefix="scoped-cli-", dir=self.state_dir) as raw:
            scratch = Path(raw)
            command = wrapped_command(self.workspace, allowed_paths if write else [], [self.codex_home, scratch], command, bounded_runtime=scratch, persistent_runtime=self.codex_home, read_only=not write)
            return self.runner(command, self.workspace, {**self.env, "TMPDIR": str(scratch)},
                               timeout, self.stop.is_set, prompt)

    def run_tests(self, timeout):
        return self.test_sandbox.run(self, timeout)

    def execute(self, row, goal):
        try:
            version = self.verify_cli()
            from automatic_loop import in_scope
            prompt = ("Implement only this bounded task in the current feature branch. Do not commit, push, change Git configuration, credentials or permissions. "
                      "No network or external actions. Leave changes unstaged for owner review. "
                      "Only approved paths: " + json.dumps(row["allowedPaths"]) + ". Task:\n" + goal)
            code, output = self.run_cli(version, True, row["allowedPaths"], self.timeout, prompt.encode())
            events = [json_object(line) for line in output.splitlines() if line.strip()]
            require(code == 0 and sum(e.get("type") == "turn.completed" for e in events) == 1
                    and events[-1].get("type") == "turn.completed"
                    and not any(e.get("type") in ("turn.failed","error") for e in events), "Codex completion unconfirmed")
            paths, digest = self.evidence(row["base"])
            require(all(in_scope(path, row["allowedPaths"]) for path in paths), "outside approved scope")
            require(not self.git("diff","--cached","--name-only","-z"), "unexpected staged changes")
            test_code, _ = self.run_tests(min(self.timeout,300))
            require(self.evidence(row["base"]) == (paths,digest), "tests altered changed files")
            require(not self.git("diff","--cached","--name-only","-z"), "tests staged changes")
            require(not self.stop.is_set(), "stop requested")
            with self.guard:
                if self.stop.is_set():
                    raise InterruptedError("stop requested")
                self.update(row,state="READY_FOR_REVIEW" if test_code == 0 else "FAILED",
                            reason="Independent Git evidence; inspect diff on host" if test_code == 0 else "Configured tests failed",
                            paths=paths,digest=digest,testExit=test_code,codexExit=code)
        except InterruptedError:
            self.update(row,state="STOPPED",reason="Local process stopped; inspect workspace; provider completion unconfirmed")
        except Exception:
            self.update(row,state="UNKNOWN",reason="Execution/evidence unconfirmed; inspect host; no retry")
    def request_stop(self, identifier):
        with self.guard:
            row = self.status()
            require(row and row["id"] == identifier and row["state"] in ("RUNNING","STOP_REQUESTED"), "no matching active task")
            self.stop.set()
            return self.update(row,state="STOP_REQUESTED",reason="Stop requested; wait for local process cleanup")
    def pause_control(self, body, pause):
        require(set(body) == {"id"}, "wrong pause fields")
        with self.condition:
            row = self.status()
            require(row and row.get("automatic") and row["id"] == body["id"] and row["state"] == "RUNNING", "no active automatic run")
            row = self.update(row, pauseRequested=pause)
            self.condition.notify_all()
            return row
    def relay(self, body, reply=False):
        require(set(body) == ({"id","relayId","response","approved"} if reply else {"id","relayId"}), "wrong relay fields")
        with self.condition:
            row = self.status()
            pending = self.relay_pending
            require(row and row["state"] == "RUNNING" and pending and row["id"] == body["id"]
                    and row.get("relayId") == body["relayId"] == pending["relayId"], "relay identity mismatch")
            if not reply:
                require(pending["response"] is None, "relay already answered")
                return {"id":row["id"],"relayId":pending["relayId"],"prompt":pending["prompt"]}
            require(not row.get("pauseRequested") and not row.get("paused") and pending["response"] is None
                    and body["approved"] is True and isinstance(body["response"],str)
                    and 0 < len(body["response"]) <= 8000, "relay reply refused")
            pending["response"] = body["response"]
            self.condition.notify_all()
            return row
    def review(self, body):
        require(set(body) == {"id","digest"}, "wrong review fields")
        with self.guard:
            row = self.status()
            require(row and row["id"] == body["id"] and row["state"] in ("READY_FOR_REVIEW","FAILED")
                    and row["digest"] and row["digest"] == body["digest"], "review not available")
            require(self.evidence(row["base"]) == (row["paths"],row["digest"]), "evidence changed")
            diff = self.git("diff","--no-ext-diff","--no-textconv","--no-renames",row["base"])
            patches = [diff.decode("utf-8",errors="replace")]
            untracked = self.git("ls-files","--others","--exclude-standard","-z").split(b"\0")
            for item in (i for i in untracked if i):
                name = item.decode("utf-8")
                content = (self.workspace/name).read_bytes()
                if b"\0" in content:
                    patches.append("Binary new file: "+name+"\n")
                    continue
                new = content.decode("utf-8",errors="replace")
                patches.append("".join(difflib.unified_diff([],new.splitlines(keepends=True),fromfile="/dev/null",tofile=name)))
            full = "".join(patches)
            safe = "".join(c for c in full if c in "\n\t" or ord(c) >= 32 and ord(c) != 127)
            # Limit mobile previews; review full patch on the host when truncated.
            return {"id":row["id"],"digest":row["digest"],"patch":safe[:24000],"truncated":len(safe)>24000}
    def publish(self, body):
        require(set(body) == {"id","digest","approved"} and body["approved"] is True, "explicit publication approval required")
        with self.guard:
            row = self.status()
            require(self.allow_push and row and row["id"] == body["id"] and row["state"] == "READY_FOR_REVIEW"
                    and row["testExit"] == 0 and row["digest"] == body["digest"], "push not allowed")
            require(self.evidence(row["base"]) == (row["paths"],row["digest"]), "evidence changed since review")
            row = self.update(row,state="PUBLISHING",reason="Push intent reserved; no automatic retry")
            self.thread = threading.Thread(target=self.do_publish,args=(row,),daemon=True)
            self.thread.start()
            return row
    def do_publish(self,row):
        try:
            require(self.evidence(row["base"]) == (row["paths"],row["digest"]), "evidence changed")
            # Stage only reviewed paths (no arbitrary commands supplied by mobile).
            self.git("--literal-pathspecs","add","-A","--",*row["paths"])
            require(self.evidence(row["base"]) == (row["paths"],row["digest"]), "staging altered evidence")
            staged = self.git("diff","--cached","--name-only","--no-renames","-z").split(b"\0")
            require(sorted(i.decode("utf-8") for i in staged if i) == row["paths"], "wrong staged paths")
            require(not self.git("diff","--name-only","-z"), "unstaged changes")
            self.git("commit","--no-gpg-sign","-m","AgentSetu task "+row["id"])
            commit = self.validate_scope()
            require(self.git("rev-parse","HEAD^").decode().strip() == row["base"], "unexpected commit parent")
            require(not self.git("status","--porcelain=v1","-z","--untracked-files=all"), "dirty after commit")
            ref = "refs/heads/" + self.branch
            row = self.update(row, commit=commit, reason="Reviewed commit recorded; one push attempt")
            self.git("push", "--porcelain", "origin", commit + ":" + ref, timeout=60)
            self.update(row, state="PUSHED", reason="Git push reported success; inspect remote branch")
        except Exception:
            if row.get("commit") and self.remote_confirms_publication(row["commit"]):
                self.update(row, state="PUSHED", reason="Remote branch matches the reviewed commit after ambiguous push")
            else:
                self.update(row, state="UNKNOWN", reason="Publication outcome unconfirmed; inspect local and remote; no retry")

    def remote_confirms_publication(self, commit):
        try:
            require(self.allow_push and self.validate_scope() == commit, "publication scope changed")
            ref = "refs/heads/" + self.branch
            observed = self.git("ls-remote", "--exit-code", "--refs", "origin", ref)
            return observed.decode("ascii").splitlines() == [commit + "\t" + ref]
        except Exception:
            return False

def make_handler(host, secret, *, auth=None):
    sessions = auth or DeviceSessionAuth(secret)
    class Handler(BaseHTTPRequestHandler):
        def log_message(self,*args): pass
        def response(self,status,body):
            raw = json.dumps(body,ensure_ascii=True).encode()
            self.send_response(status)
            self.send_header("Content-Type","application/json")
            self.send_header("Cache-Control","no-store")
            self.send_header("Content-Length",str(len(raw)))
            self.end_headers()
            self.wfile.write(raw)
        def read_body(self):
            lengths = self.headers.get_all("Content-Length") or []
            types = self.headers.get_all("Content-Type") or []
            require(self.headers.get("Transfer-Encoding") is None and len(lengths) == len(types) == 1
                    and types[0].split(";")[0].strip() == "application/json", "invalid headers")
            size = int(lengths[0])
            require(0 < size <= MAX_REQUEST, "invalid request size")
            raw = self.rfile.read(size)
            require(len(raw) == size, "incomplete request body")
            return raw, json_object(raw)

        def dispatch(self,method):
            values = self.headers.get_all("Authorization") or []
            authorization = values[0] if len(values) == 1 else ""
            try:
                pairing = method == "POST" and self.path == "/v1/session"
                if not sessions.token_valid(authorization, pairing):
                    self.response(401, {"error":"Unauthorized"}); return
                nonces = self.headers.get_all("X-AgentSetu-Nonce") or []
                proofs = self.headers.get_all("X-AgentSetu-Proof") or []
                if len(nonces) != 1 or len(proofs) != 1:
                    self.response(401, {"error":"Unauthorized"}); return
                raw, data = self.read_body() if method == "POST" else (b"", {})
                key = None
                if pairing:
                    require(set(data) == {"publicKey"}, "Expected device key")
                    key = data["publicKey"]
                elif method == "POST" and self.path in ("/v1/session-renew", "/v1/session-revoke"):
                    require(data == {}, "Invalid session request")
                issued = sessions.exchange(authorization, method, self.path, raw, nonces[0], proofs[0], key)
                if issued is None:
                    self.response(401, {"error":"Unauthorized"}); return
                if method == "POST" and self.path in ("/v1/session", "/v1/session-renew", "/v1/session-revoke"):
                    self.response(200, issued if self.path == "/v1/session-revoke" else {**issued, "scope":host.scope()}); return
                if method == "GET" and self.path == "/v1/status":
                    self.response(200,{"scope":host.scope(),"job":host.status()}); return
                if method != "POST" or self.path not in ("/v1/task","/v1/correct","/v1/stop","/v1/publish","/v1/review","/v1/auto","/v1/pause","/v1/resume","/v1/relay","/v1/relay-reply"):
                    self.response(404,{"error":"Unknown route"}); return
                if not sessions.token_valid(authorization):
                    self.response(401, {"error":"Unauthorized"}); return
                if self.path in ("/v1/task","/v1/correct","/v1/auto"): row = host.submit(data, correction=self.path == "/v1/correct", automatic=self.path == "/v1/auto")
                elif self.path == "/v1/stop":
                    require(set(data) == {"id"},"invalid stop"); row = host.request_stop(data["id"])
                elif self.path in ("/v1/pause","/v1/resume"): row = host.pause_control(data,self.path == "/v1/pause")
                elif self.path == "/v1/relay":
                    self.response(200,host.relay(data)); return
                elif self.path == "/v1/relay-reply": row = host.relay(data,reply=True)
                elif self.path == "/v1/review":
                    self.response(200,host.review(data)); return
                else: row = host.publish(data)
                self.response(200,{"scope":host.scope(),"job":row})
            except (ValueError,TypeError,KeyError, OSError, sqlite3.Error):
                self.response(409,{"error":"Request refused; inspect host status"})
        def setup(self):
            super().setup()
            self.connection.settimeout(10)
        def do_GET(self): self.dispatch("GET")
        def do_POST(self): self.dispatch("POST")
    return Handler

class TLSHostServer(ThreadingHTTPServer):
    """HTTPS only; handshake inside bounded workers, never the accept loop."""

    def __init__(self, address, handler, cert, key, *, limit=16, handshake_timeout=10):
        require(type(limit) is int and 1 <= limit <= 64, "invalid connection limit")
        require(0 < handshake_timeout <= 10, "invalid handshake timeout")
        self.tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        self.tls.minimum_version = ssl.TLSVersion.TLSv1_2
        self.tls.load_cert_chain(cert, key)
        self.slots = threading.BoundedSemaphore(limit)
        self.handshake_timeout = handshake_timeout
        super().__init__(address, handler)

    def process_request(self, request, client_address):
        if not self.slots.acquire(blocking=False):
            self.shutdown_request(request)
            return
        try:
            super().process_request(request, client_address)
        except BaseException:
            self.slots.release()
            raise

    def process_request_thread(self, request, client_address):
        wrapped = None
        try:
            request.settimeout(self.handshake_timeout)
            wrapped = self.tls.wrap_socket(request, server_side=True, do_handshake_on_connect=False)
            wrapped.do_handshake()
            super().process_request_thread(wrapped, client_address)
        except (OSError, ValueError):
            # Invalid certificate/TLS/plaintext/timeout: close silently and
            # never pass an unencrypted connection to the HTTP handler.
            self.shutdown_request(wrapped if wrapped is not None else request)
        finally:
            self.slots.release()


def main():
    p = argparse.ArgumentParser(description=__doc__)
    for key in ("workspace","repo","branch","codex","codex-home","model","state-dir","cert","key","test-argv"):
        p.add_argument("--"+key,required=True)
    p.add_argument("--bind",default="127.0.0.1")
    p.add_argument("--port",type=int,default=8443)
    p.add_argument("--timeout",type=int,default=300)
    p.add_argument("--allow-push",action="store_true")
    p.add_argument("--enable-live-host",action="store_true")
    p.add_argument("--ack-isolated-host",action="store_true",help="Owner verified dedicated host and isolated test runner")
    p.add_argument("--clear-device-fingerprint", help="Clear this exact enrolled public-key SHA-256 before pairing a replacement")
    a = p.parse_args()
    require(a.enable_live_host and a.ack_isolated_host,"explicit owner host activation and isolation review required")
    secret = os.environ.pop("AGENTSETU_HOST_TOKEN","")
    require(re.fullmatch(r"[A-Za-z0-9_-]{43,128}",secret),"set a random bridge bearer in host environment")
    host = Host(a.workspace,a.repo,a.branch,a.codex,a.codex_home,a.model,a.state_dir,json.loads(a.test_argv),
                a.allow_push,a.timeout)
    try:
        host.test_sandbox.preflight(host.state_dir, host.runner)
        # Actual native CLI sandbox probe with a separate empty temporary home.
        # It does not access the owner's account or actual worktree.
        from native_sandbox_preflight import run_preflight
        from scoped_writes import preflight as scoped_write_preflight
        scoped_write_preflight(host.state_dir)
        run_preflight(host.codex, host.state_dir)
        auth = DeviceSessionAuth(secret, pin_path=host.state_dir / "paired-device.der",
                                 clear_fingerprint=a.clear_device_fingerprint)
        with TLSHostServer((a.bind,a.port),make_handler(host,secret,auth=auth),a.cert,a.key) as server:
            if auth.fingerprint() is not None:
                print("Enrolled device public-key SHA-256 " + auth.fingerprint(), flush=True)
            print("AgentSetu host ready; TLS and owner-paired sessions required",flush=True)
            server.serve_forever()
    finally:
        host.close()

if __name__ == "__main__":
    main()



