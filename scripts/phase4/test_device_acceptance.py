import unittest
from device_acceptance import CHECKS, PACKAGES, record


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
        result = record("mobileagent", "a"*40, observed, answers)
        self.assertEqual(result["acceptance"], "OWNER_ATTESTED_PASS")
        self.assertIn("Owner attestation", result["limitations"])
