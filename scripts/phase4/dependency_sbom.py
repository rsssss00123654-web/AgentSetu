"""Emit a CycloneDX component inventory from a resolved AgentSetu Gradle graph."""
import argparse
import hashlib
import json
import re
from pathlib import Path
from urllib.parse import quote

from release_checks import BUILD_CONFIGS, CONFIGS, read_inventory


def sbom(inventory, source_sha, build_plugins=False):
    if not re.fullmatch(r"[0-9a-f]{40}", source_sha):
        raise ValueError("Invalid source commit")
    if inventory.stat().st_size > 2 * 1024 * 1024:
        raise ValueError("Dependency inventory exceeds the byte limit")
    raw = inventory.read_bytes()
    rows = read_inventory(inventory, BUILD_CONFIGS if build_plugins else CONFIGS)
    if raw != inventory.read_bytes():
        raise ValueError("Dependency inventory changed during SBOM creation")
    configurations = {}
    for config, group, name, version in rows:
        configurations.setdefault((group, name, version), set()).add(config)
    components = []
    for (group, name, version), configs in sorted(configurations.items()):
        purl = "pkg:maven/" + quote(group, safe="") + "/" + quote(name, safe="") + "@" + quote(version, safe="")
        components.append({"type": "library", "bom-ref": purl, "group": group, "name": name,
                           "version": version, "purl": purl, "properties": [
                               {"name": "agentsetu:gradle:configuration", "value": item} for item in sorted(configs)
                           ]})
    return {"bomFormat": "CycloneDX", "specVersion": "1.6", "version": 1,
            "metadata": {"component": {"type": "application", "name": "AgentSetu", "version": source_sha},
                         "properties": [
                             {"name": "agentsetu:inventory:scope", "value": "build-plugins" if build_plugins else "app"},
                             {"name": "agentsetu:inventory:sha256", "value": hashlib.sha256(raw).hexdigest()},
                         ]},
            "components": components}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("inventory", type=Path)
    parser.add_argument("source_sha")
    parser.add_argument("--build-plugins", action="store_true")
    args = parser.parse_args()
    print(json.dumps(sbom(args.inventory, args.source_sha, args.build_plugins), indent=2))


if __name__ == "__main__":
    main()
