#!/usr/bin/env python3
"""Owner-installed AgentSetu Termux relay. No shell=True, no model-selected executable/cwd."""
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import fcntl
import signal

ROOT = Path.home() / ".agentsetu"
MAX_OUTPUT = 2_000_000

def require(ok):
    if not ok:
        raise ValueError("relay guard")

def run(argv, cwd, timeout, stdin=None):
    # Redirect to private temporary files, not Termux callback/logcat. Bound reads and time.
    with tempfile.TemporaryFile() as out, tempfile.TemporaryFile() as err:
        p = subprocess.Popen(argv, cwd=cwd, stdin=subprocess.PIPE if stdin is not None else subprocess.DEVNULL,
                             stdout=out, stderr=err, start_new_session=True)
        try:
            p.communicate(input=stdin, timeout=timeout)
            require(out.tell() <= MAX_OUTPUT and err.tell() <= MAX_OUTPUT)
            out.seek(0)
            return p.returncode, out.read().decode("utf-8", errors="strict")
        finally:
            # Timeout or completion must not leave descendants running.
            try:
                os.killpg(p.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass
            p.wait()

def git(work, *args):
    code, out = run(["git", *args], work, 10)
    require(code == 0)
    return out.strip()

def main(argv):
    require(len(argv) == 7)
    repo, branch, run_id, nonce, task, attempt, prompt = argv
    require(re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", repo))
    require(re.fullmatch(r"feat/[A-Za-z0-9][A-Za-z0-9_.-]{0,79}", branch) and ".." not in branch)
    require(all(re.fullmatch(r"[0-9a-f-]{36}", s) for s in (run_id, nonce)))
    require(task in ("1","2") and attempt in ("1","2") and 0 < len(prompt) <= 3500)
    cfg = json.loads((ROOT / "relay-config.json").read_text())
    require(set(cfg) == {"repository","branch","workspace","codex","test_argv","ack_isolated_workspace"})
    require(cfg["ack_isolated_workspace"] is True and cfg["repository"] == repo and cfg["branch"] == branch)
    work = Path(cfg["workspace"]).resolve(strict=True)
    codex = Path(cfg["codex"]).resolve(strict=True)
    require(work.is_dir() and work != Path.home() and codex.is_file() and os.access(codex,os.X_OK))
    tests = cfg["test_argv"]
    require(isinstance(tests,list) and 1 <= len(tests) <= 16 and all(isinstance(x,str) and 0 < len(x) <= 300 for x in tests))
    with (ROOT / "relay.lock").open("a+") as lock:
        fcntl.flock(lock,fcntl.LOCK_EX | fcntl.LOCK_NB)
        def scope():
            require(Path(git(work,"rev-parse","--show-toplevel")).resolve() == work)
            require(git(work,"branch","--show-current") == branch)
            require(git(work,"remote","get-url","origin") in (f"https://github.com/{repo}.git",f"https://github.com/{repo}",f"git@github.com:{repo}.git"))
            return git(work,"rev-parse","HEAD")
        head = scope()
        version_exit, version = run([str(codex),"--version"],work,10)
        version = version.strip()
        require(version_exit == 0 and version in ("codex-cli 0.172.0-alpha.2","codex-cli 0.177.4"))
        # Persist the nonce before dispatch. A failed/unknown request cannot be retried.
        ledger = ROOT / "relay-intents"
        ledger.mkdir(mode=0o700,exist_ok=True)
        require(len(list(ledger.iterdir())) < 1000)
        fd = os.open(ledger / (nonce + ".intent"),os.O_CREAT | os.O_EXCL | os.O_WRONLY,0o600)
        with os.fdopen(fd,"w") as receipt:
            receipt.write(run_id + "\n"); receipt.flush(); os.fsync(receipt.fileno())
        command = [str(codex),"exec","--json","--ephemeral","--ignore-user-config",
                   "--sandbox","workspace-write","-c",'approval_policy="never"',
                   "-c","sandbox_workspace_write.network_access=false",
                   "-c","sandbox_workspace_write.writable_roots=[]",
                   "-c","sandbox_workspace_write.exclude_tmpdir_env_var=true",
                   "-c","sandbox_workspace_write.exclude_slash_tmp=true",
                   "-c",'shell_environment_policy.inherit="none"']
        if version == "codex-cli 0.177.4":
            command.append("--strict-config")
        code, output = run(command+["-"],work,150,prompt.encode())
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
        if reply["decision"] == "RESULT":
            status,_ = run(tests,work,40)
            require(scope() == head)
            reply["tests"] = "PASSED" if status == 0 else "FAILED"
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

