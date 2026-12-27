"""Verify generated license notice texts survive packaging; no legal-clearance claim."""
import argparse
import hashlib
import json
from pathlib import Path
import sys
import zipfile

MAX_NOTICE = 2 * 1024 * 1024
MAX_ENTRIES = 100_000
ATTRIBUTION_FILES = ("agentsetu_own_license.txt", "agentsetu_upstream_license.txt",
                     "agentsetu_third_party_notices.txt")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def read_notice(path):
    require(path.is_file() and not path.is_symlink() and 0 < path.stat().st_size <= MAX_NOTICE,
            "Missing or oversized notice")
    raw = path.read_bytes()
    require(0 < len(raw) <= MAX_NOTICE, "Invalid notice size")
    return raw


def notice_report(apk, generated, source_raw):
    require(apk.is_file() and not apk.is_symlink() and apk.suffix == ".apk", "Expected APK")
    about = read_notice(generated)
    data = json.loads(about)
    libraries, licenses = data["libraries"], data["licenses"]
    require(isinstance(libraries, list) and libraries and isinstance(licenses, dict),
            "Missing dependency notices")
    seen = set()
    for library in libraries:
        identity = (library["uniqueId"], library["artifactVersion"])
        require(all(isinstance(v, str) and v.strip() for v in identity) and identity not in seen,
                "Duplicate or invalid notice library")
        seen.add(identity)
        ids = library["licenses"]
        require(isinstance(ids, list) and ids and all(isinstance(i, str) and i in licenses for i in ids),
                "Missing dependency license IDs")
        for i in ids:
            require(isinstance(licenses[i].get("content"), str) and licenses[i]["content"].strip(),
                    "Referenced license lacks bundled text")
    expected = {"aboutlibraries.json": about, **{name: read_notice(source_raw / name)
                                                 for name in ATTRIBUTION_FILES}}
    # Resource shrinking/path optimization may rewrite names. Match exact
    # bytes rather than assuming an APK resource path. Never extract entries.
    results = {name: [] for name in expected}
    sizes = {len(raw) for raw in expected.values()}
    with zipfile.ZipFile(apk) as archive:
        entries = archive.infolist()
        require(len(entries) <= MAX_ENTRIES and len({i.filename for i in entries}) == len(entries),
                "Invalid APK entry list")
        for entry in entries:
            if entry.is_dir() or entry.file_size not in sizes:
                continue
            require(entry.file_size <= MAX_NOTICE, "Notice candidate too large")
            with archive.open(entry) as stream:
                raw = stream.read(MAX_NOTICE + 1)
            for name, wanted in expected.items():
                if raw == wanted:
                    results[name].append(entry.filename)
    require(all(results.values()), "At least one exact notice missing from APK")
    return {"generatedLibraries": len(libraries), "generatedLicenseTexts": len(licenses),
            "packaged": {name: {"sha256": hashlib.sha256(expected[name]).hexdigest(),
                                "entries": sorted(paths)} for name, paths in results.items()},
            "licenseClearance": False,
            "limitations": "Verifies exact emitted notice bytes and referenced texts in APK, not completeness of artifact/asset licensing or legal approval."}


def main():
    p = argparse.ArgumentParser(description=__doc__)
    for name in ("apk", "generated", "source_raw"):
        p.add_argument(name, type=Path)
    a = p.parse_args()
    try:
        print(json.dumps(notice_report(a.apk, a.generated, a.source_raw), indent=2))
        return 0
    except (OSError, ValueError, KeyError, TypeError, AttributeError, zipfile.BadZipFile):
        print(json.dumps({"status": "INCOMPLETE", "licenseClearance": False,
                          "reason": "Invalid notice metadata or exact packaged notice unavailable."}))
        return 1


if __name__ == "__main__":
    sys.exit(main())
