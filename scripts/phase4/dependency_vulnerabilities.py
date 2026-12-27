"""Opt-in OSV scan of exact resolved public Maven coordinates; not security clearance."""
import argparse
from datetime import datetime, timezone
import hashlib
import json
from pathlib import Path
import re
import ssl
import sys
import urllib.error
import urllib.request

from release_checks import BUILD_CONFIGS, CONFIGS, read_inventory

ENDPOINT = "https://api.osv.dev/v1/querybatch"
BATCH = 50
MAX_PAGES = 8
MAX_REPLY = 4 * 1024 * 1024
ID = re.compile(r"[A-Za-z0-9_.:-]{1,160}")


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def osv_request(queries):
    # Only public group/artifact/version and OSV page tokens are sent, no
    # workspace contents, credentials, remote URL, or repository identity.
    request = urllib.request.Request(ENDPOINT, method="POST",
        data=json.dumps({"queries": queries}).encode("utf-8"),
        headers={"Content-Type": "application/json", "Accept": "application/json"})
    opener = urllib.request.build_opener(NoRedirect(), urllib.request.HTTPSHandler(
        context=ssl.create_default_context()))
    with opener.open(request, timeout=30) as response:
        if response.status != 200:
            raise ValueError("OSV HTTP response unconfirmed")
        raw = response.read(MAX_REPLY + 1)
    if len(raw) > MAX_REPLY:
        raise ValueError("OSV response exceeds bound")
    return json.loads(raw)


def require(condition, message):
    if not condition:
        raise ValueError(message)


def scan_inventory(rows, request):
    """Return one report per unique coordinate; raise on incomplete response."""
    scopes = {}
    for config, group, module, version in rows:
        scopes.setdefault((group, module, version), set()).add(config)
    coords = sorted(scopes)
    findings = {}
    for start in range(0, len(coords), BATCH):
        pending = [(coord, None) for coord in coords[start:start + BATCH]]
        seen = {coord: set() for coord, _ in pending}
        for _ in range(MAX_PAGES):
            queries = [{"package": {"ecosystem": "Maven", "name": f"{g}:{m}"},
                        "version": v, **({"page_token": token} if token else {})}
                       for (g, m, v), token in pending]
            reply = request(queries)
            require(type(reply) is dict and type(reply.get("results")) is list
                    and len(reply["results"]) == len(pending), "OSV batch incomplete")
            following = []
            for (coord, _), result in zip(pending, reply["results"]):
                require(type(result) is dict and set(result) <= {"vulns", "next_page_token"},
                        "Unexpected OSV result")
                vulns = result.get("vulns", [])
                require(type(vulns) is list, "Malformed vulnerability list")
                for vuln in vulns:
                    require(type(vuln) is dict and isinstance(vuln.get("id"), str)
                            and ID.fullmatch(vuln["id"]) is not None,
                            "Malformed advisory identity")
                    findings.setdefault(coord, set()).add(vuln["id"])
                token = result.get("next_page_token")
                if token is not None and token != "":
                    require(isinstance(token, str) and 0 < len(token) <= 4096
                            and token not in seen[coord], "Invalid or repeated OSV page token")
                    seen[coord].add(token)
                    following.append((coord, token))
            if not following:
                break
            pending = following
        else:
            raise ValueError("OSV pagination bound exhausted")
    return {"queriedCoordinates": len(coords),
            "findings": [{"coordinate": ":".join(c), "configurations": sorted(scopes[c]),
                          "advisoryIds": sorted(ids)} for c, ids in sorted(findings.items())],
            "status": "ADVISORIES_FOUND" if findings else "NO_OSV_MATCHES",
            "securityClearance": False,
            "limitations": "Maven OSV advisory matches only; source repository coverage, other ecosystems, other build configurations, native binaries, and undisclosed vulnerabilities are not exhaustively checked."}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("inventory", type=Path, help="Exact resolved TSV from current variant build")
    parser.add_argument("--allow-online-osv-query", action="store_true", required=True,
                        help="Send public dependency coordinates only to api.osv.dev")
    parser.add_argument("--build-plugin-inventory", action="store_true", help="Require the separate root buildscript classpath schema")
    args = parser.parse_args()
    try:
        raw = args.inventory.read_bytes()
        require(len(raw) <= 2 * 1024 * 1024, "Inventory exceeds bound")
        rows = read_inventory(args.inventory, BUILD_CONFIGS if args.build_plugin_inventory else CONFIGS)
        require(args.inventory.read_bytes() == raw, "Inventory changed during read")
        report = scan_inventory(rows, osv_request)
        report["inventoryScope"] = "root buildscript classpath" if args.build_plugin_inventory else "app runtime configurations"
        report["inventorySha256"] = hashlib.sha256(raw).hexdigest()
        report["queriedAt"] = datetime.now(timezone.utc).isoformat()
        print(json.dumps(report, indent=2))
        return 2 if report["findings"] else 0
    except (ValueError, OSError, urllib.error.URLError):
        print(json.dumps({"status": "INCOMPLETE", "securityClearance": False,
                          "reason": "Inventory invalid or OSV response unavailable/incomplete."}))
        return 1


if __name__ == "__main__":
    sys.exit(main())
