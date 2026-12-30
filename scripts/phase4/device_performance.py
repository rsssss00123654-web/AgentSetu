#!/usr/bin/env python3
"""Owner-operated performance sample of an already installed verified APK."""
import argparse
import json
from pathlib import Path
import re
from statistics import median
import subprocess
import time

from device_acceptance import PACKAGES, inspect_device, require, run, verify_artifact_metadata

ACTIVITY = "com.phoneuse.coding.AgentSetuActivity"
SAMPLES = 3


def launch_metrics(output, package):
    require(re.findall(r"^Status: (.+)$", output, re.M) == ["ok"], "Launch did not succeed")
    activity = re.findall(r"^Activity: (.+)$", output, re.M)
    require(activity == [f"{package}/{ACTIVITY}"], "Unexpected launched activity")
    result = {}
    for label in ("TotalTime", "WaitTime"):
        values = re.findall(r"^" + label + r": ([0-9]+)$", output, re.M)
        require(len(values) == 1 and 0 <= int(values[0]) <= 60_000, "Invalid launch metric")
        result[label + "Ms"] = int(values[0])
    launch_state = re.findall(r"^LaunchState: ([A-Z]+)$", output, re.M)
    require(not launch_state or launch_state == ["COLD"], "Launch was not reported cold")
    result["launchState"] = launch_state[0] if launch_state else "NOT_REPORTED"
    return result


def pss_kib(output):
    # Newer dumpsys summaries have TOTAL PSS; older releases use a TOTAL row.
    values = re.findall(r"^\s*TOTAL PSS:\s*([0-9]+)(?:\s|$)", output, re.M)
    if not values:
        values = re.findall(r"^\s*TOTAL\s+([0-9]+)\s+", output, re.M)
    require(len(values) == 1 and 0 < int(values[0]) < 16 * 1024 * 1024, "PSS unavailable or ambiguous")
    return int(values[0])


def measure(serial, variant, run_command=run, sleep=time.sleep):
    pkg = PACKAGES[variant]
    adb = ("adb", "-s", serial, "shell")
    samples = []
    for _ in range(SAMPLES):
        # Only invoked after explicit owner acknowledgement and identity check.
        run_command(*adb, "am", "force-stop", pkg)
        out = run_command(*adb, "am", "start", "-W", "-n", f"{pkg}/{ACTIVITY}")
        sample = launch_metrics(out, pkg)
        sleep(2)
        sample["pssKiB"] = pss_kib(run_command(*adb, "dumpsys", "meminfo", "-s", pkg))
        samples.append(sample)
    return samples


def report(variant, source, observed, apk_bytes, samples, metadata):
    require(len(samples) == SAMPLES, "Incomplete performance samples")
    return {"schema": 1, "variant": variant, "sourceCommit": source, "device": observed,
            "artifactMetadata": metadata, "apkFileBytes": apk_bytes, "samples": samples,
            "median": {key: median(sample[key] for sample in samples)
                       for key in ("TotalTimeMs", "WaitTimeMs", "pssKiB")},
            "limitations": "Owner-operated force-stop/start samples, 2s memory delay; no device serial, total installed data, energy, live-provider or dependency reachability verification."}


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--owner-authorized-disposable-device", required=True, metavar="ADB_SERIAL")
    p.add_argument("--confirm-idle-app-and-restart", action="store_true", required=True)
    p.add_argument("--variant", choices=PACKAGES, required=True)
    p.add_argument("--apk", type=Path, required=True)
    p.add_argument("--cert-sha256", required=True)
    p.add_argument("--source-commit", required=True)
    p.add_argument("--build-info", type=Path, required=True)
    p.add_argument("--checksums", type=Path, required=True)
    p.add_argument("--record", type=Path, required=True)
    a = p.parse_args()
    try:
        require(re.fullmatch(r"[0-9a-f]{40}", a.source_commit) is not None, "Invalid source commit")
        cert = a.cert_sha256.lower()
        require(re.fullmatch(r"[0-9a-f]{64}", cert) is not None, "Invalid signer")
        require(a.apk.is_file() and not a.apk.is_symlink(), "Expected regular APK")
        require(not a.record.exists() and not a.record.is_symlink(), "Choose new record path")
        observed = inspect_device(a.owner_authorized_disposable_device, a.apk, cert, a.variant)
        metadata = verify_artifact_metadata(a.build_info, a.checksums, a.variant, a.source_commit, observed)
        samples = measure(a.owner_authorized_disposable_device, a.variant)
        evidence = report(a.variant, a.source_commit, observed, a.apk.stat().st_size, samples, metadata)
        with a.record.open("x", encoding="utf-8") as stream:
            json.dump(evidence, stream, indent=2, sort_keys=True)
            stream.write("\n")
        print("Performance samples recorded; compare on the same device.")
        return 0
    except (ValueError, OSError, subprocess.SubprocessError):
        print("Performance measurement incomplete; no passing record claimed.")
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
