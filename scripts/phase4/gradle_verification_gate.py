#!/usr/bin/env python3
"""Install only reviewed SHA-256 verification metadata before any Gradle execution."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import xml.etree.ElementTree as ET
from artifact_checksum_gate import read_manifest, COORD, FILE, SHA

NS = "{https://schema.gradle.org/dependency-verification}"
MAX_XML = 16 * 1024 * 1024
MAX_ARTIFACTS = 20_000


def read_metadata(path):
    if path.is_symlink() or not path.is_file() or not 0 < path.stat().st_size <= MAX_XML:
        raise ValueError("Expected bounded reviewed Gradle metadata")
    raw = path.read_bytes()
    if len(raw) > MAX_XML or b"<!DOCTYPE" in raw.upper() or b"<!ENTITY" in raw.upper():
        raise ValueError("Unsafe verification metadata")
    root = ET.fromstring(raw)
    if root.tag != NS + "verification-metadata" or [n.tag for n in root] != [NS+"configuration", NS+"components"]:
        raise ValueError("Invalid Gradle verification document")
    config, components = root
    fields = {n.tag: n.text for n in config}
    if (len(fields) != len(config) or fields.get(NS+"verify-metadata") != "true"
            or fields.get(NS+"verify-signatures", "false") != "false"
            or set(fields) - {NS+"verify-metadata", NS+"verify-signatures"}
            or any(n.attrib or len(n) for n in config)):
        raise ValueError("Metadata verification must be enabled without exclusions or trusted wildcards")
    records = {}
    coordinates = set()
    for node in components:
        if node.tag != NS+"component" or set(node.attrib) != {"group","name","version"}:
            raise ValueError("Invalid verification component")
        coord = tuple(node.get(k) for k in ("group","name","version"))
        if coord in coordinates or not all(COORD.fullmatch(x) for x in coord) or not len(node):
            raise ValueError("Invalid or duplicate verification coordinate")
        coordinates.add(coord)
        for artifact in node:
            name = artifact.get("name", "")
            if (len(records) >= MAX_ARTIFACTS or artifact.tag != NS+"artifact"
                    or set(artifact.attrib) != {"name"} or not FILE.fullmatch(name) or name in {".",".."}
                    or len(artifact) != 1):
                raise ValueError("Invalid verification artifact")
            digest = artifact[0]
            value = digest.get("value", "")
            if (digest.tag != NS+"sha256" or not SHA.fullmatch(value) or len(digest)
                    or set(digest.attrib) - {"value","origin","reason"} or (*coord,name) in records):
                raise ValueError("Require one exact SHA-256 per artifact, no alternatives")
            records[(*coord,name)] = value
    if not records or not any(name.endswith((".pom", ".module")) for *_, name in records):
        raise ValueError("Dependency metadata hashes missing")
    return raw, records


def install(metadata, reviewed_artifacts, build):
    raw, records = read_metadata(metadata)
    manifest = read_manifest(reviewed_artifacts)
    metadata_coordinates = {key[:3] for key in records if key[-1].endswith((".pom", ".module"))}
    reviewed = {}
    for (_, group, module, version, filename), (size, digest) in manifest.items():
        identity = (group, module, version, filename)
        if identity in reviewed and reviewed[identity] != (size, digest):
            raise ValueError("Inconsistent reviewed artifact across configurations")
        reviewed[identity] = (size, digest)
        if identity[:3] not in metadata_coordinates:
            raise ValueError("Reviewed component lacks an exact POM or module metadata checksum")
        if records.get(identity) != digest:
            raise ValueError("Reviewed binary checksum does not match Gradle verification metadata")
    target = build / "gradle/verification-metadata.xml"
    if build.is_symlink() or not build.is_dir() or not target.parent.is_dir() or target.parent.is_symlink():
        raise ValueError("Invalid disposable build directory")
    if target.exists() or target.is_symlink():
        raise ValueError("Refusing to replace verification metadata")
    with target.open("xb") as stream:
        stream.write(raw)
    return {"status":"INSTALLED_REVIEWED_METADATA", "sha256":hashlib.sha256(raw).hexdigest(),
            "artifacts":len(records), "selectedBinaryIdentities":len(manifest),
            "limitations":"Reviewed inputs supplied by owner; this gate does not independently authenticate publishers."}


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("metadata", type=Path); p.add_argument("reviewed_artifacts", type=Path); p.add_argument("build", type=Path)
    args=p.parse_args()
    try:
        print(json.dumps(install(args.metadata,args.reviewed_artifacts,args.build)))
        return 0
    except (ValueError,OSError,ET.ParseError):
        print("Missing, invalid or inconsistent reviewed Gradle verification metadata; no verified build.")
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
