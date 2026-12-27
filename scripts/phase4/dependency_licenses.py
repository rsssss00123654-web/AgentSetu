"""Collect current resolved Maven license metadata from Gradle cache, without network."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

from release_checks import BUILD_CONFIGS, CONFIGS, read_inventory

MAX_POM = 2 * 1024 * 1024
MAX_PARENTS = 8
SAFE_COMPONENT = re.compile(r"[A-Za-z0-9_+.-]+")


def valid_coordinate(coord):
    return len(coord) == 3 and all(SAFE_COMPONENT.fullmatch(x) and x not in {".", ".."}
                                   for x in coord)


def read_poms(cache, coord):
    if not valid_coordinate(coord):
        raise ValueError("Unsafe Maven coordinate")
    result = []
    for path in sorted(cache.joinpath(*coord).glob("*/*.pom")):
        if path.is_symlink() or not path.is_file() or path.stat().st_size > MAX_POM:
            raise ValueError("Invalid cached POM")
        if not path.resolve().is_relative_to(cache.resolve()):
            raise ValueError("Cached POM escapes Gradle cache")
        raw = path.read_bytes()
        if len(raw) > MAX_POM or b"<!DOCTYPE" in raw.upper() or b"<!ENTITY" in raw.upper():
            raise ValueError("Unsafe cached POM XML")
        root = ET.fromstring(raw)
        if root.tag.split("}")[-1] != "project":
            raise ValueError("Unexpected POM root")
        result.append((hashlib.sha256(raw).hexdigest(), root))
    return result


def pom_licenses(cache, coord, ancestors=()):
    if coord in ancestors or len(ancestors) >= MAX_PARENTS:
        return None, [], "PARENT_CYCLE_OR_LIMIT"
    try:
        poms = read_poms(cache, coord)
    except (OSError, ValueError, ET.ParseError):
        return None, [], "INVALID_POM"
    if not poms:
        return None, [], "POM_NOT_CACHED"
    # Conflicting cached descriptors cannot silently select a preferred license.
    if len({digest for digest, _ in poms}) != 1:
        return None, [], "CONFLICTING_POMS"
    digest, root = poms[0]
    evidence = [{"coordinate": ":".join(coord), "pomSha256": digest}]
    direct = sorted({(lic.findtext("{*}name", "").strip(), lic.findtext("{*}url", "").strip())
                     for lic in root.findall("./{*}licenses/{*}license")
                     if lic.findtext("{*}name", "").strip() or lic.findtext("{*}url", "").strip()})
    if direct:
        return direct, evidence, "DIRECT_POM"
    parent = root.find("./{*}parent")
    if parent is None:
        return None, evidence, "NO_LICENSE_DECLARATION"
    parent_coord = tuple(parent.findtext("{*}" + field, "").strip()
                         for field in ("groupId", "artifactId", "version"))
    if not valid_coordinate(parent_coord):
        return None, evidence, "UNRESOLVED_PARENT_COORDINATE"
    found, chain, status = pom_licenses(cache, parent_coord, ancestors + (coord,))
    return found, evidence + chain, "INHERITED_POM" if found else status


def report(inventory, gradle_home, expected_configs=CONFIGS):
    raw = inventory.read_bytes()
    if len(raw) > MAX_POM:
        raise ValueError("Inventory exceeds bound")
    rows = read_inventory(inventory, expected_configs)
    if inventory.read_bytes() != raw:
        raise ValueError("Inventory changed during read")
    cache = gradle_home / "caches/modules-2/files-2.1"
    if not cache.is_dir():
        raise ValueError("Gradle POM cache absent")
    configs = {}
    for config, group, module, version in rows:
        configs.setdefault((group, module, version), set()).add(config)
    entries = []
    for coord in sorted(configs):
        licenses, chain, status = pom_licenses(cache, coord)
        entries.append({"coordinate": ":".join(coord), "configurations": sorted(configs[coord]),
                        "licenses": licenses or [], "pomEvidence": chain, "status": status})
    missing = [r["coordinate"] for r in entries if not r["licenses"]]
    release_missing = [r["coordinate"] for r in entries if not r["licenses"]
                       and "releaseRuntimeClasspath" in r["configurations"]]
    return {"inventorySha256": hashlib.sha256(raw).hexdigest(), "uniqueCoordinates": len(entries),
            "coordinatesWithoutPomLicense": missing, "releaseCoordinatesWithoutPomLicense": release_missing,
            "entries": entries, "licenseClearance": False,
            "limitations": "Exact cached POM and literal parent metadata only; missing, malformed or conflicting metadata requires review. No artifact, asset, notice or legal clearance."}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("inventory", type=Path)
    parser.add_argument("gradle_home", type=Path)
    parser.add_argument("--build-plugin-inventory", action="store_true", help="Require the separate root buildscript classpath schema")
    args = parser.parse_args()
    try:
        result = report(args.inventory, args.gradle_home, BUILD_CONFIGS if args.build_plugin_inventory else CONFIGS)
        print(json.dumps(result, indent=2))
        # Missing metadata is explicit in the retained report; legal approval is
        # always separate. Invalid inventory/cache itself must fail the job.
        return 0
    except (OSError, ValueError):
        print(json.dumps({"status": "INCOMPLETE", "licenseClearance": False,
                          "reason": "Inventory or Gradle cache unavailable/invalid."}))
        return 1


if __name__ == "__main__":
    sys.exit(main())
