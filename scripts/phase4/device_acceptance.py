#!/usr/bin/env python3
"""Owner-operated ARM64 acceptance record. No install, security bypass or provider calls."""
import argparse
from datetime import datetime, timezone
import hashlib
import json
from pathlib import Path
import re
import subprocess
import tempfile
import sys
import xml.etree.ElementTree as ET

PACKAGES = {
    "mobileagent": "io.github.rsssss00123654_web.agentsetu.mobileagent",
    "core": "io.github.rsssss00123654_web.agentsetu.core",
}
CHECKS = {
    "common": (
        "normal_package_installer_play_protect_enabled",
        "launch_and_settings",
        "provider_sign_in_and_logout",
        "same_provider_planner_developer_reviewer_responses",
        "catalog_partial_manual_model_and_credential_destination_reconsent",
        "provider_usage_cached_ancillary_and_billing_reconciliation",
        "small_screen_large_font_ime_and_talkback_navigation",
        "host_pair_renew_revoke",
        "bounded_real_coding_with_test_and_diff",
        "one_correction_and_resume",
        "stop_reconnect_and_no_duplicate",
        "no_sensitive_data_or_unexpected_access",
    ),
    "mobileagent": (
        "accessibility_disclosure_and_revocation",
        "termux_permission_denial_and_revocation",
        "read_only_selector_preview_and_changed_target_refusal",
        "termux_native_sandbox_outside_write_network_and_metadata_denied",
        "relay_saved_setup_clears_goal_and_consent_and_stop_remains_visible",
        "durable_attempt_history_after_process_death_and_manual_reconciliation",
        "termux_result_receipt_and_no_duplicate_after_restart",
        "hindi_english_voice_dictation_stop_and_denial",
        "lock_rotation_and_process_death_recovery",
    ),
    "core": ("no_accessibility_or_termux_capability",),
}


def run(*args):
    return subprocess.check_output(args, text=True, stderr=subprocess.DEVNULL, timeout=60).strip()


def require(condition, message):
    if not condition:
        raise ValueError(message)


def file_hash(path):
    h = hashlib.sha256()
    with Path(path).open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def inspect_device(serial, apk, cert, variant):
    pkg = PACKAGES[variant]
    adb = ("adb", "-s", serial)
    require(run(*adb, "get-state") == "device", "Authorized Android device unavailable")
    require(not serial.startswith("emulator-"), "Emulator cannot satisfy this acceptance gate")
    for name in ("ro.kernel.qemu", "ro.boot.qemu"):
        require(run(*adb, "shell", "getprop", name) not in ("1", "true"), "Emulator detected")
    abi = run(*adb, "shell", "getprop", "ro.product.cpu.abi")
    sdk = run(*adb, "shell", "getprop", "ro.build.version.sdk")
    require(abi == "arm64-v8a" and sdk.isdigit() and int(sdk) >= 30, "Expected physical ARM64 Android 11+")
    badging = run("aapt", "dump", "badging", str(apk))
    version_codes = re.findall(r"^package: name='" + re.escape(pkg) + r"' versionCode='([0-9]+)'", badging, re.M)
    require(len(version_codes) == 1, "Unexpected APK identity")
    signature = run("apksigner", "verify", "--verbose", "--print-certs", str(apk))
    certs = re.findall(r"^Signer #[0-9]+ certificate SHA-256 digest: ([a-fA-F0-9]{64})$", signature, re.M)
    require(len(certs) == 1 and certs[0].lower() == cert, "Candidate certificate mismatch")
    digest = file_hash(apk)
    installed = run(*adb, "shell", "pm", "path", pkg).splitlines()
    require(len(installed) == 1 and installed[0].startswith("package:/data/app/") and installed[0].endswith("/base.apk"),
            "Expected exact installed single APK; install manually with Play Protect enabled")
    with tempfile.TemporaryDirectory() as temp:
        copy = Path(temp) / "base.apk"
        run(*adb, "pull", installed[0][len("package:"):], str(copy))
        require(file_hash(copy) == digest, "Installed APK does not exactly match candidate")
    return {"package": pkg, "sdk": int(sdk), "abi": abi,
            "apkSha256": digest, "certificateSha256": cert, "installedApkMatches": True,
            "versionCode": int(version_codes[0]), "installedBaseApkBytes": apk.stat().st_size}


def verify_artifact_metadata(build_info, checksums, variant, source, observed):
    for path in (build_info, checksums):
        require(path.is_file() and not path.is_symlink() and path.stat().st_size <= 4096,
                "Expected bounded regular CI metadata files")
    build = build_info.read_text(encoding="utf-8")
    expected = {
        "Source": source,
        "Certificate SHA-256": observed["certificateSha256"],
        "Version code": str(observed["versionCode"]),
    }
    for label, value in expected.items():
        require(re.findall(r"^" + re.escape(label) + r": (.*)$", build, re.M) == [value],
                "CI build metadata mismatch")
    name = "AgentSetu-Core.apk" if variant == "core" else "AgentSetu.apk"
    require(checksums.read_text(encoding="utf-8").splitlines() == [f'{observed["apkSha256"]}  {name}'],
            "CI APK checksum mismatch")
    return {
        "sourceCommit": source,
        "apkSha256": observed["apkSha256"],
        "buildInfoSha256": file_hash(build_info),
        "checksumsSha256": file_hash(checksums),
    }


def relay_observation(path, locale, variant):
    require(variant == "mobileagent", "Relay observation is only applicable to Mobile Agent")
    # Import reviewed local observer only; never retain the raw owner-supplied UI tree.
    sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "release"))
    from check_execution_ui import read_tree, check_blocked_relay
    check_blocked_relay(read_tree(path), PACKAGES[variant], locale)
    return {"source": "OWNER_SUPPLIED_CLEAN_UI_TREE", "locale": locale,
            "blockedStart": True, "visibleEnabledStop": True}


def record(variant, source, observed, answers, artifact_metadata=None, relay_ui=None):
    required = CHECKS["common"] + CHECKS[variant]
    require(set(answers) == set(required) and set(answers.values()) <= {"PASS", "FAIL", "NOT_RUN"},
            "Acceptance answers incomplete")
    device_verified = (observed.get("package") == PACKAGES[variant]
                       and observed.get("abi") == "arm64-v8a"
                       and type(observed.get("sdk")) is int and observed["sdk"] >= 30
                       and observed.get("installedApkMatches") is True
                       and isinstance(observed.get("apkSha256"), str)
                       and bool(re.fullmatch(r"[0-9a-f]{64}", observed["apkSha256"]))
                       and isinstance(observed.get("certificateSha256"), str)
                       and bool(re.fullmatch(r"[0-9a-f]{64}", observed["certificateSha256"])))
    metadata_verified = (isinstance(artifact_metadata, dict)
                         and artifact_metadata.get("sourceCommit") == source
                         and artifact_metadata.get("apkSha256") == observed.get("apkSha256")
                         and all(isinstance(artifact_metadata.get(key), str) and
                                 re.fullmatch(r"[a-f0-9]{64}", artifact_metadata[key])
                                 for key in ("buildInfoSha256", "checksumsSha256")))
    relay_verified = variant == "core" or (isinstance(relay_ui, dict)
                         and relay_ui.get("source") == "OWNER_SUPPLIED_CLEAN_UI_TREE"
                         and relay_ui.get("locale") in ("en", "hi", "ar", "ko")
                         and relay_ui.get("blockedStart") is True and relay_ui.get("visibleEnabledStop") is True)
    return {"schema": 4, "variant": variant, "sourceCommitOwnerSupplied": source,
            "recordedAt": datetime.now(timezone.utc).isoformat(),
            "observedDeviceChecks": observed,
            "ownerAttestations": answers,
            "suppliedCiArtifactMetadata": artifact_metadata,
            "suppliedRelayUiObservation": relay_ui,
            "acceptance": "OWNER_ATTESTED_PASS" if device_verified and metadata_verified and relay_verified and all(v == "PASS" for v in answers.values()) else "INCOMPLETE",
            "limitations": "Owner attestation is not independent provider/security clearance or cryptographic source provenance."}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--owner-authorized-device", required=True, metavar="ADB_SERIAL")
    parser.add_argument("--variant", choices=PACKAGES, required=True)
    parser.add_argument("--apk", type=Path, required=True)
    parser.add_argument("--cert-sha256", required=True)
    parser.add_argument("--source-commit", required=True)
    parser.add_argument("--build-info", type=Path, help="BUILD.txt from the trusted signed CI artifact")
    parser.add_argument("--checksums", type=Path, help="SHA256SUMS.txt from the same CI artifact")
    parser.add_argument("--record", type=Path, required=True)
    parser.add_argument("--blocked-relay-ui-dump", type=Path, help="Owner-prepared non-sensitive UI tree, never retained")
    parser.add_argument("--relay-ui-locale", choices=("en", "hi", "ar", "ko"))
    args = parser.parse_args()
    try:
        cert = args.cert_sha256.lower()
        require(bool(re.fullmatch(r"[0-9a-f]{64}", cert)), "Expected certificate SHA-256")
        require(bool(re.fullmatch(r"[0-9a-f]{40}", args.source_commit)), "Expected source commit")
        require(args.apk.is_file() and not args.apk.is_symlink(), "Expected regular APK")
        require(not args.record.exists() and not args.record.is_symlink(), "Choose a new evidence path")
        observed = inspect_device(args.owner_authorized_device, args.apk, cert, args.variant)
        require((args.build_info is None) == (args.checksums is None), "Supply both CI metadata files")
        artifact_metadata = verify_artifact_metadata(
            args.build_info, args.checksums, args.variant, args.source_commit, observed
        ) if args.build_info is not None else None
        require((args.blocked_relay_ui_dump is None) == (args.relay_ui_locale is None),
                "Supply both relay observation inputs")
        relay_ui = relay_observation(args.blocked_relay_ui_dump, args.relay_ui_locale, args.variant) if args.blocked_relay_ui_dump is not None else None
        print("Installed APK checksum and signer verified on ARM64 device. Manually exercise each item now.")
        answers = {}
        for item in CHECKS["common"] + CHECKS[args.variant]:
            while True:
                response = input(item + " (PASS/FAIL/NOT_RUN): ").strip().upper()
                if response in ("PASS", "FAIL", "NOT_RUN"):
                    answers[item] = response
                    break
        evidence = record(args.variant, args.source_commit, observed, answers, artifact_metadata, relay_ui)
        with args.record.open("x", encoding="utf-8") as f:
            json.dump(evidence, f, indent=2)
            f.write("\n")
        print("Acceptance:", evidence["acceptance"])
        return 0 if evidence["acceptance"] == "OWNER_ATTESTED_PASS" else 1
    except (ValueError, OSError, subprocess.SubprocessError, EOFError, ET.ParseError) as error:
        # Do not reveal subprocess arguments or device serial in evidence/logs.
        print("Acceptance could not be completed:", type(error).__name__)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
