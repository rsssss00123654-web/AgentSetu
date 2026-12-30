from pathlib import Path
import tempfile
import unittest
from device_acceptance import CHECKS, PACKAGES, record, verify_artifact_metadata


class DeviceAcceptanceTest(unittest.TestCase):
    def test_not_run_never_passes(self):
        answers = {k: "PASS" for k in CHECKS["common"] + CHECKS["core"]}
        answers["stop_reconnect_and_no_duplicate"] = "NOT_RUN"
        self.assertEqual(record("core", "a"*40, {}, answers)["acceptance"], "INCOMPLETE")

    def test_missing_check_refused(self):
        with self.assertRaises(ValueError):
            record("mobileagent", "a"*40, {}, {})

    def test_full_owner_attestation_has_distinct_label(self):
        answers = {k: "PASS" for k in CHECKS["common"] + CHECKS["mobileagent"]}
        observed = {"package":PACKAGES["mobileagent"], "abi":"arm64-v8a", "sdk":34,
                    "installedApkMatches":True, "apkSha256":"b"*64, "certificateSha256":"c"*64}
        self.assertEqual(record("mobileagent", "a"*40, {}, answers)["acceptance"], "INCOMPLETE")
        metadata = {"sourceCommit":"a"*40, "apkSha256":"b"*64, "buildInfoSha256":"d"*64, "checksumsSha256":"e"*64}
        ui = {"source":"OWNER_SUPPLIED_CLEAN_UI_TREE", "locale":"hi", "blockedStart":True, "visibleEnabledStop":True}
        self.assertEqual(record("mobileagent", "a"*40, observed, answers)["acceptance"], "INCOMPLETE")
        self.assertEqual(record("mobileagent", "a"*40, observed, answers, metadata)["acceptance"], "INCOMPLETE")
        self.assertEqual(record("mobileagent", "a"*40, observed, answers, {**metadata, "sourceCommit":"f"*40}, ui)["acceptance"], "INCOMPLETE")
        result = record("mobileagent", "a"*40, observed, answers, metadata, ui)
        self.assertEqual(result["schema"], 4)
        self.assertEqual(result["acceptance"], "OWNER_ATTESTED_PASS")
        self.assertIn("Owner attestation", result["limitations"])
        for item in ("hindi_english_voice_dictation_stop_and_denial", "termux_result_receipt_and_no_duplicate_after_restart", "termux_native_sandbox_outside_write_network_and_metadata_denied", "small_screen_large_font_ime_and_talkback_navigation"):
            with self.subTest(item=item):
                incomplete = {**answers, item: "NOT_RUN"}
                self.assertEqual(record("mobileagent", "a" * 40, observed, incomplete, metadata, ui)["acceptance"], "INCOMPLETE")

    def test_ci_metadata_must_match_installed_apk_source_signer_and_version(self):
        source, digest, cert = "a" * 40, "b" * 64, "c" * 64
        observed = {"apkSha256": digest, "certificateSha256": cert, "versionCode": 10042}
        with tempfile.TemporaryDirectory() as directory:
            build = Path(directory, "BUILD.txt")
            checksums = Path(directory, "SHA256SUMS.txt")
            build.write_text(f"Source: {source}\nCertificate SHA-256: {cert}\nVersion code: 10042\n")
            checksums.write_text(f"{digest}  AgentSetu-Core.apk\n")
            evidence = verify_artifact_metadata(build, checksums, "core", source, observed)
            self.assertEqual(evidence["apkSha256"], digest)
            for key, value in (("apkSha256", "d" * 64), ("certificateSha256", "e" * 64), ("versionCode", 10043)):
                with self.subTest(key=key), self.assertRaises(ValueError):
                    verify_artifact_metadata(build, checksums, "core", source, {**observed, key: value})
            with self.assertRaises(ValueError):
                verify_artifact_metadata(build, checksums, "core", "d" * 40, observed)
