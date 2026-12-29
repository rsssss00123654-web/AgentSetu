"""Deterministic JSONL child, NOT Codex. No repository, auth or network operations."""
import json
import sys


def emit(value):
    print(json.dumps(value), flush=True)


def serve(scenario):
    if scenario == "startup-timeout":
        sys.stdin.read()
        return
    print("AGENTSETU_FIXTURE_READY", flush=True)
    for line in sys.stdin:
        req = json.loads(line)
        method = req["method"]
        if method == "initialized":
            continue
        rid = req["id"]
        if method == "initialize":
            result = {"userAgent": "fixture", "codexHome": "/fixture",
                      "platformFamily": "unix", "platformOs": "linux"}
        elif method == "thread/start":
            cwd = req["params"]["cwd"]
            result = {"cwd": cwd, "approvalPolicy": "never",
                      "sandbox": {"type": "readOnly", "networkAccess": False},
                      "thread": {"cwd": cwd, "id": "fixture-thread", "ephemeral": True, "status": {"type": "idle"}}}
        elif method == "turn/start":
            if scenario == "disconnect":
                return
            if scenario == "oversize":
                print("x" * 256001, flush=True)
                return
            if scenario == "truncated":
                sys.stdout.write('{"id":')
                sys.stdout.flush()
                return
            if scenario == "timeout":
                # Remain idle until parent closes stdin.
                continue
            result = {"turn": {"id": "fixture-turn", "status": "inProgress"}}
        elif method == "turn/interrupt":
            result = {}
        else:
            raise ValueError("unexpected fixture request")
        emit({"id": rid, "result": result})
        if method == "turn/start":
            if scenario == "approval":
                emit({"id": 99, "method": "item/commandExecution/requestApproval", "params": {}})
            elif scenario != "interrupt":
                status = "failed" if scenario == "failed" else "completed"
                emit({"method": "turn/completed", "params": {"threadId": "fixture-thread",
                      "turn": {"id": "wrong" if scenario == "mismatch" else "fixture-turn", "status": status}}})
        elif method == "turn/interrupt":
            emit({"method": "turn/completed", "params": {"threadId": "fixture-thread",
                  "turn": {"id": "fixture-turn", "status": "interrupted"}}})


if __name__ == "__main__":
    serve(sys.argv[1])
