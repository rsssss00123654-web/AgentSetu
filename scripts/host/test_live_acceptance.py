import unittest

from live_acceptance import Client, verify_receipt


class AcceptanceTest(unittest.TestCase):
    def setUp(self):
        self.req = {"id": "fixture", "repository": "owner/repo", "branch": "feat/test",
                    "allowedPaths": ["notes"], "tokenBudget": 999, "maxTasks": 2}
        self.job = {**self.req, "automatic": True, "plannerMode": "HOST",
                    "state": "READY_FOR_REVIEW", "loopPhase": "COMPLETE",
                    "testExit": 0, "codexExit": 0, "usageUnknown": False,
                    "paths": ["notes/demo.txt"], "digest": "a" * 64,
                    "checkpoints": [{"task": 1, "attempt": 1, "digest": "a" * 64,
                                     "fingerprint": "b" * 64}],
                    "inputTokens": 100, "outputTokens": 100, "modelCalls": 5}
        self.review = {"id": "fixture", "digest": "a" * 64, "patch": "+demo",
                       "truncated": False}

    def test_fixture_receipt_does_not_claim_device_or_provider(self):
        receipt = verify_receipt(self.job, self.req, self.review)
        self.assertEqual(receipt["providerIdentity"], "OWNER_VERIFICATION_REQUIRED")
        self.assertEqual(receipt["physicalDevice"], "NOT_RUN")
        self.assertFalse(receipt["published"])

    def test_refuse_incomplete_or_wrong_evidence(self):
        for key, value in (("state", "FAILED"), ("usageUnknown", True),
                           ("paths", ["secret.txt"]), ("testExit", 1),
                           ("inputTokens", 999), ("modelCalls", 18),
                           ("checkpoints", []), ("branch", "main")):
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_receipt({**self.job, key: value}, self.req, self.review)
        with self.assertRaises(ValueError):
            verify_receipt(self.job, self.req, {**self.review, "truncated": True})
        with self.assertRaises(ValueError):
            verify_receipt(self.job, self.req, {**self.review, "digest": "c" * 64})

    def test_reject_non_https_or_ambiguous_origin(self):
        for url in ("http://localhost", "https://user:pass@host", "https://host/path",
                    "https://host/?q=1", "https://host/#anchor"):
            with self.subTest(url=url), self.assertRaises(ValueError):
                Client(url)


if __name__ == "__main__":
    unittest.main()
