"""Offline release preflight. No keys, publishing, provider requests or signing."""
import argparse
import csv
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys

CONFIGS = {"debugRuntimeClasspath", "releaseRuntimeClasspath", "debugUnitTestRuntimeClasspath"}
BUILD_CONFIGS = {"rootBuildscriptClasspath"}
COORD = re.compile(r"[A-Za-z0-9_.+\-]+")
# Conservative detection only; never print matched material.
SECRET_PATTERNS = (
    ("private-key", re.compile(rb"-----BEGIN (?:[A-Z0-9]+ )*PRIVATE KEY-----")),
    ("github-token", re.compile(rb"(?:gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{40,})")),
    ("openai-key", re.compile(rb"sk-(?:proj-|svcacct-)?[A-Za-z0-9_-]{40,}")),
    ("google-api-key", re.compile(rb"AIza[A-Za-z0-9_-]{35}")),
    ("aws-access-key", re.compile(rb"(?:AKIA|ASIA)[A-Z0-9]{16}")),
)
FORBIDDEN_NAMES = {".env", "keystore.properties", "credentials.json", "auth.json", "id_rsa", "id_ed25519"}
FORBIDDEN_SUFFIXES = {".jks", ".keystore", ".p12", ".pfx", ".pem", ".key"}


def read_inventory(path, expected_configs=CONFIGS):
    with Path(path).open(newline="", encoding="utf-8") as f:
        reader = csv.reader(f, delimiter="\t")
        if next(reader, None) != ["configuration", "group", "module", "version"]:
            raise ValueError("Unexpected dependency inventory header")
        rows = set()
        for row in reader:
            if (len(row) != 4 or row[0] not in expected_configs or
                    any(not COORD.fullmatch(v) for v in row[1:]) or tuple(row) in rows):
                raise ValueError("Malformed or duplicate dependency row")
            rows.add(tuple(row))
        if {r[0] for r in rows} != expected_configs:
            raise ValueError("Missing dependency configuration")
        return rows


def dependency_report(baseline, actual, pom, crosscheck):
    audited, resolved = read_inventory(baseline), read_inventory(actual)
    # Deliberate exact-coordinate pruning; do not rewrite historical evidence.
    pruned_coordinates = {
        ("org.osmdroid", "osmdroid-android", "6.1.20"),
        ("com.google.android.gms", "play-services-location", "21.4.0"),
        ("com.google.android.gms", "play-services-base", "18.9.0"),
        ("com.google.android.gms", "play-services-basement", "18.9.0"),
        ("com.google.android.gms", "play-services-tasks", "18.4.0"),
        ("androidx.glance", "glance", "1.2.0"),
        ("androidx.glance", "glance-appwidget", "1.2.0"),
        ("androidx.glance", "glance-appwidget-external-protobuf", "1.2.0"),
        ("androidx.glance", "glance-appwidget-proto", "1.2.0"),
        ("androidx.glance", "glance-material3", "1.2.0"),
        ("androidx.core", "core-remoteviews", "1.1.0"),
        ("androidx.compose.ui", "ui-text-google-fonts", "1.12.1"),
    }
    planned = {row for row in audited if row[1:] in pruned_coordinates}
    # Exact planned Jackson LTS upgrade; unknown modules, additions, removals,
    # or subsequent version changes still fail the drift gate.
    jackson = {
        ("com.fasterxml.jackson", "jackson-bom"),
        ("com.fasterxml.jackson.core", "jackson-annotations"),
        ("com.fasterxml.jackson.core", "jackson-core"),
        ("com.fasterxml.jackson.core", "jackson-databind"),
        ("com.fasterxml.jackson.datatype", "jackson-datatype-jdk8"),
        ("com.fasterxml.jackson.datatype", "jackson-datatype-jsr310"),
        ("com.fasterxml.jackson.module", "jackson-module-kotlin"),
    }
    upgraded = {row: (*row[:3], "2.21" if row[2] == "jackson-annotations" else "2.21.10")
                for row in audited if row[1:3] in jackson and row[3] == "2.19.4"}
    # GHSA-ccrj-gw8r-854m: keep OpenTelemetry API/common/context aligned at the
    # published patched version. No new platform coordinate is introduced.
    upgraded.update({row: (*row[:3], "1.67.0") for row in audited
                     if row[1] == "io.opentelemetry" and row[2] in {
                         "opentelemetry-api", "opentelemetry-common", "opentelemetry-context"}
                     and row[3] == "1.62.0"})
    expected = (audited - planned - upgraded.keys()) | set(upgraded.values())
    names = {(g, m, v) for _, g, m, v in resolved}
    declarations = json.loads(Path(pom).read_text())
    covered = {(r["group"], r["module"], r["version"]) for r in declarations
               if r.get("pom_license_declarations")}
    cross = json.loads(Path(crosscheck).read_text())
    covered.update(tuple(x["coordinate"].split(":")) for x in cross
                   if x.get("present_in_release_notices") is True and x.get("generated_release_license_ids"))
    return {"added": sorted(resolved - expected), "removed": sorted(expected - resolved),
            "planned_pruned_rows": sorted(planned),
            "planned_upgrades": [{"from": before, "to": after} for before, after in sorted(upgraded.items())],
            "coordinates_without_recorded_license": sorted(names - covered),
            "resolved_count": len(resolved), "license_clearance": False,
            "note": "Inventory drift and missing metadata only; not license or vulnerability clearance."}


def scan_file(relative, data):
    p = Path(relative)
    findings = []
    if p.name.lower() in FORBIDDEN_NAMES or p.suffix.lower() in FORBIDDEN_SUFFIXES:
        findings.append("credential-file")
    for name, regex in SECRET_PATTERNS:
        if regex.search(data):
            findings.append(name)
    return findings


def scan_tracked(root):
    # Scan exact committed Git blobs rather than following workspace symlinks.
    raw = subprocess.check_output(["git", "-C", str(root), "ls-tree", "-rz", "HEAD"])
    findings = []
    for entry in raw.split(b"\0"):
        if not entry:
            continue
        meta, name = entry.split(b"\t", 1)
        mode, kind, oid = meta.split()
        relative = name.decode("utf-8", errors="strict")
        if kind != b"blob" or mode == b"120000":
            findings.append({"path": relative, "rules": ["unreviewed-nonregular-entry"]})
            continue
        size = int(subprocess.check_output(["git", "-C", str(root), "cat-file", "-s", oid.decode()]))
        if size > 8 * 1024 * 1024:
            findings.append({"path": relative, "rules": ["unreviewed-large-file"]})
            continue
        data = subprocess.check_output(["git", "-C", str(root), "cat-file", "blob", oid.decode()])
        hits = scan_file(relative, data)
        if hits:
            findings.append({"path": relative, "rules": hits})
    return findings


def apk_evidence(path, sha):
    p = Path(path)
    if p.is_symlink() or not p.is_file() or p.suffix != ".apk" or p.stat().st_size == 0:
        raise ValueError("Expected a nonempty APK file")
    if not re.fullmatch(r"[0-9a-f]{40}", sha):
        raise ValueError("Expected exact source commit")
    with p.open("rb") as f:
        digest = hashlib.file_digest(f, "sha256").hexdigest()
    return {"apk": p.name, "bytes": p.stat().st_size, "sha256": digest, "source_commit": sha,
            "classification": "offline-debug-preview", "device_verified": False,
            "release_approved": False}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    s = sub.add_parser("secrets"); s.add_argument("root", type=Path)
    d = sub.add_parser("dependencies")
    for name in ("baseline", "actual", "pom", "crosscheck"):
        d.add_argument(name, type=Path)
    a = sub.add_parser("apk"); a.add_argument("path", type=Path); a.add_argument("sha")
    args = parser.parse_args()
    if args.command == "secrets":
        result = scan_tracked(args.root)
        print(json.dumps({"findings": result, "scope": "HEAD blobs; pattern scan only"}, indent=2))
        return int(bool(result))
    if args.command == "dependencies":
        result = dependency_report(args.baseline, args.actual, args.pom, args.crosscheck)
        print(json.dumps(result, indent=2))
        # Unknown version/coordinate changes are gate failures; manually reviewed baseline
        # license omissions stay explicit rather than falsely marked cleared.
        return int(bool(result["added"] or result["removed"]))
    print(json.dumps(apk_evidence(args.path, args.sha), indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
