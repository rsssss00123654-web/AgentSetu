"""Owner-operated HTTPS acceptance probe. Never publishes or treats fixtures as live proof."""
import argparse
import getpass
import http.client
import json
import re
import ssl
import subprocess
import time
import uuid
from urllib.parse import urlsplit

from automatic_loop import in_scope, validate_config
from session_auth import TOKEN
from device_auth import LocalProof

HEX = re.compile(r"[0-9a-f]{64}")
TERMINAL = {"READY_FOR_REVIEW", "FAILED", "STOPPED", "UNKNOWN", "PUSHED"}


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


class Client:
    def __init__(self, origin):
        url = urlsplit(origin)
        require(url.scheme == "https" and url.hostname and not url.username
                and not url.password and url.path in ("", "/")
                and not url.query and not url.fragment, "trusted HTTPS origin required")
        self.host, self.port = url.hostname, url.port or 443
        self.token = None
        self.renew_at = 0
        self.proof = None

    def request(self, method, path, body=None, token=None):
        conn = http.client.HTTPSConnection(self.host, self.port, timeout=20,
                                           context=ssl.create_default_context())
        credential = token or self.token
        if self.proof is None:
            self.proof = LocalProof()
        headers = {"Authorization": "Bearer " + credential}
        if path == "/v1/session":
            body = {"publicKey": self.proof.public}
        if body is not None:
            headers["Content-Type"] = "application/json"
            body = json.dumps(body).encode()
        headers.update(self.proof.headers(method, path, credential, body or b""))
        try:
            conn.request(method, path, body=body, headers=headers)
            response = conn.getresponse()
            require(response.status == 200, f"Host refused {path}: HTTP {response.status}")
            raw = response.read(262145)
            require(len(raw) <= 262144, "Oversized host response")
            result = json.loads(raw)
            require(isinstance(result, dict), "Invalid host response")
            return result
        finally:
            conn.close()

    def rotate(self, scope, bootstrap=None):
        result = self.request("POST", "/v1/session" if bootstrap else "/v1/session-renew",
                              {}, token=bootstrap)
        require(result.get("scope") == scope, "Unexpected host scope")
        token, ttl = result.get("token"), result.get("ttlSeconds")
        require(isinstance(token, str) and TOKEN.fullmatch(token)
                and type(ttl) is int and 60 <= ttl <= 3600, "Invalid session")
        self.token, self.renew_at = token, time.monotonic() + ttl / 2

    def status(self, scope):
        if time.monotonic() >= self.renew_at:
            self.rotate(scope)
        result = self.request("GET", "/v1/status")
        require(result.get("scope") == scope, "Host scope changed")
        return result["job"]


def verify_receipt(job, request, review):
    require(job["id"] == request["id"] and job["repository"] == request["repository"]
            and job["branch"] == request["branch"] and job["automatic"] is True
            and job["plannerMode"] == "HOST" and job["allowedPaths"] == request["allowedPaths"]
            and job["state"] == "READY_FOR_REVIEW" and job["loopPhase"] == "COMPLETE"
            and job["testExit"] == job["codexExit"] == 0
            and job["usageUnknown"] is False and job["tokenBudget"] == request["tokenBudget"],
            "Loop did not complete with known usage and successful tests")
    paths, digest, checkpoints = job["paths"], job["digest"], job["checkpoints"]
    require(all(isinstance(p, str) and in_scope(p, request["allowedPaths"]) for p in paths)
            and 0 < len(paths) <= 100 and len(set(paths)) == len(paths)
            and HEX.fullmatch(digest), "Invalid scoped evidence")
    require(1 <= len(checkpoints) <= request["maxTasks"]
            and all(c["task"] == i and c["attempt"] in (1, 2)
                    and HEX.fullmatch(c["digest"]) and HEX.fullmatch(c["fingerprint"])
                    for i, c in enumerate(checkpoints, 1))
            and checkpoints[-1]["digest"] == digest, "Invalid checkpoints")
    counters = [job["inputTokens"], job["outputTokens"]]
    require(all(type(v) is int and v >= 0 for v in counters)
            and 0 < sum(counters) < request["tokenBudget"]
            and type(job["modelCalls"]) is int and 3 * len(checkpoints) + 2 <= job["modelCalls"] <= 17,
            "Invalid bounded usage")
    require(review["id"] == job["id"] and review["digest"] == digest
            and isinstance(review["patch"], str) and bool(review["patch"])
            and review["truncated"] is False, "Review evidence unavailable or truncated")
    return {"result": "HOST_EVIDENCE_VERIFIED", "runId": job["id"], "digest": digest,
            "paths": paths, "modelCalls": job["modelCalls"], "reportedTokens": sum(counters),
            "acceptedTasks": len(checkpoints),
            "correctionObserved": any(c["attempt"] == 2 for c in checkpoints),
            "providerIdentity": "OWNER_VERIFICATION_REQUIRED",
            "physicalDevice": "NOT_RUN", "published": False}


def main():
    p = argparse.ArgumentParser(description=__doc__)
    for name in ("origin", "repo", "branch", "model", "goal", "criteria"):
        p.add_argument("--" + name, required=True)
    p.add_argument("--allow-path", action="append", required=True)
    p.add_argument("--max-tasks", type=int, default=2)
    p.add_argument("--token-budget", type=int, required=True)
    p.add_argument("--owner-authorized-live", action="store_true", required=True,
                   help="Authorizes one charged coding run on an isolated disposable host; no push")
    args = p.parse_args()
    request = {"id": str(uuid.uuid4()), "repository": args.repo, "branch": args.branch,
               "goal": args.goal, "criteria": args.criteria, "maxTasks": args.max_tasks,
               "allowedPaths": args.allow_path, "approved": True, "plannerMode": "HOST",
               "tokenBudget": args.token_budget}
    scope = {"repository": args.repo, "branch": args.branch, "model": args.model, "allowPush": False}
    validate_config(request)
    client = Client(args.origin)
    try:
        bootstrap = getpass.getpass("Owner pairing token (existing session will be replaced): ")
        require(TOKEN.fullmatch(bootstrap), "Invalid pairing token")
        client.rotate(scope, bootstrap)
        del bootstrap
        require(client.status(scope) is None, "Acceptance requires a fresh host journal")
        print("Reserved run ID:", request["id"], flush=True)
        result = client.request("POST", "/v1/auto", request)
        require(result.get("scope") == scope and result["job"]["id"] == request["id"],
                "Unexpected submit response; inspect host, do not retry")
        deadline = time.monotonic() + 1800
        while time.monotonic() < deadline:
            job = client.status(scope)
            require(job and job["id"] == request["id"], "Unexpected active run")
            if job["state"] in TERMINAL:
                require(job["state"] == "READY_FOR_REVIEW", "Loop stopped or failed; inspect host")
                review = client.request("POST", "/v1/review", {"id": job["id"], "digest": job["digest"]})
                print(json.dumps(verify_receipt(job, request, review), indent=2))
                break
            time.sleep(5)
        else:
            raise ValueError("Acceptance deadline reached; inspect host, do not retry")
    except (ValueError, TypeError, KeyError, OSError, http.client.HTTPException, subprocess.SubprocessError, KeyboardInterrupt) as exc:
        p.exit(1, f"Acceptance not established ({type(exc).__name__}); inspect host using the printed run ID. No automatic retry.\n")
    finally:
        if client.token:
            try:
                client.request("POST", "/v1/session-revoke", {})
            except (ValueError, OSError, http.client.HTTPException, subprocess.SubprocessError):
                print("Session revocation unconfirmed; re-pair to replace it or wait for expiry.")
        if client.proof:
            client.proof.close()


if __name__ == "__main__":
    main()
