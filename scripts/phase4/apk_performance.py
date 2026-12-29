"""Measure unsigned APK size by entry type without extracting its contents."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import zipfile


def apk_metrics(apk, source):
    if not re.fullmatch(r"[0-9a-f]{40}", source) or apk.is_symlink() or not apk.is_file():
        raise ValueError("Expected a regular APK and a full source commit")
    apk_bytes = apk.stat().st_size
    if not 0 < apk_bytes <= 100 * 1024 * 1024:
        raise ValueError("APK size outside the measurement bound")
    groups = {}
    with zipfile.ZipFile(apk) as archive:
        entries = archive.infolist()
        if len(entries) > 30000 or len({entry.filename for entry in entries}) != len(entries):
            raise ValueError("Unexpected APK entries")
        for entry in entries:
            if entry.is_dir():
                continue
            name = entry.filename
            if re.fullmatch(r"classes[0-9]*\.dex", name):
                group = "dex"
            elif name.startswith("lib/") and name.endswith(".so"):
                group = "native/" + name.split("/")[1]
            elif name.startswith("res/") or name == "resources.arsc":
                group = "resources"
            elif name.startswith("assets/"):
                group = "assets"
            else:
                group = "other"
            stats = groups.setdefault(group, {"entries": 0, "compressedBytes": 0, "uncompressedBytes": 0})
            stats["entries"] += 1
            stats["compressedBytes"] += entry.compress_size
            stats["uncompressedBytes"] += entry.file_size
    with apk.open("rb") as f:
        digest = hashlib.file_digest(f, "sha256").hexdigest()
    return {"source": source, "apkSha256": digest, "apkBytes": apk_bytes, "groups": groups,
            "archiveOverheadBytes": apk_bytes - sum(row["compressedBytes"] for row in groups.values())}


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("apk", type=Path)
    p.add_argument("source")
    args = p.parse_args()
    print(json.dumps(apk_metrics(args.apk, args.source), indent=2, sort_keys=True))
