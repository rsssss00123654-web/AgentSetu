#!/usr/bin/env python3
"""Compare actual resolved artifact byte hashes to separately reviewed metadata."""
import argparse
import csv
import json
from pathlib import Path
import re

HEADER = ["configuration", "group", "module", "version", "file", "bytes", "sha256"]
CONFIGS = {"releaseRuntimeClasspath", "rootBuildscriptClasspath"}
COORD = re.compile(r"[A-Za-z0-9_.+\-]{1,180}")
FILE = re.compile(r"[A-Za-z0-9_.+@\-]{1,240}")
SHA = re.compile(r"[0-9a-f]{64}")
MAX_ROWS = 4000
MAX_REPORT = 4 * 1024 * 1024


def read_manifest(path):
    path = Path(path)
    if path.is_symlink() or not path.is_file() or not 0 < path.stat().st_size <= MAX_REPORT:
        raise ValueError("Expected bounded regular checksum manifest")
    records = {}
    with path.open(newline="", encoding="utf-8") as stream:
        reader = csv.reader(stream, delimiter="\t", quoting=csv.QUOTE_NONE)
        if next(reader, None) != HEADER:
            raise ValueError("Invalid artifact checksum header")
        for row in reader:
            if (len(row) != 7 or len(records) >= MAX_ROWS or row[0] not in CONFIGS
                    or any(not COORD.fullmatch(value) for value in row[1:4])
                    or not FILE.fullmatch(row[4]) or row[4] in {".", ".."}
                    or not re.fullmatch(r"0|[1-9][0-9]{0,9}", row[5])
                    or int(row[5]) > 512 * 1024 * 1024 or not SHA.fullmatch(row[6])):
                raise ValueError("Invalid artifact checksum row")
            identity = tuple(row[:5])
            if identity in records:
                raise ValueError("Duplicate artifact identity")
            records[identity] = (int(row[5]), row[6])
    if {identity[0] for identity in records} != CONFIGS:
        raise ValueError("Incomplete artifact checksum configuration coverage")
    return records


def check(actual, trusted=None, require_trusted=False):
    current = read_manifest(actual)
    if trusted is None:
        return {"status": "MISSING_TRUSTED_BASELINE" if require_trusted else "EVIDENCE_ONLY",
                "actualCount": len(current), "accepted": not require_trusted,
                "reviewedManifestSupplied": False}
    reviewed = read_manifest(trusted)
    missing = sorted(reviewed.keys() - current.keys())
    added = sorted(current.keys() - reviewed.keys())
    changed = sorted(key for key in (current.keys() & reviewed.keys()) if current[key] != reviewed[key])
    matches = not (missing or added or changed)
    return {"status": "MATCHES_SUPPLIED_BASELINE" if matches else "CHECKSUM_DRIFT",
            "accepted": matches, "actualCount": len(current), "reviewedCount": len(reviewed),
            "reviewedManifestSupplied": True,
            "missing": missing, "added": added, "changed": changed,
            "limitation": "Matching bytes do not independently establish publisher authenticity."}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("actual", type=Path)
    parser.add_argument("--trusted", type=Path)
    parser.add_argument("--require-trusted", action="store_true")
    args = parser.parse_args()
    try:
        result = check(args.actual, args.trusted, args.require_trusted)
    except (ValueError, OSError, UnicodeError, csv.Error):
        result = {"status": "INVALID_CHECKSUM_MANIFEST", "accepted": False}
    print(json.dumps(result, indent=2, sort_keys=True))
    return 0 if result["accepted"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
