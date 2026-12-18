import unittest
from dataclasses import replace
from next_stage_contracts import (HostTestGate, build_write_turn, check_write_policy,
                                  build_resume, check_resume_response, checkpoint_precheck)
from authorized_probe import PROVIDER


class ContractTests(unittest.TestCase):
    def setUp(self):
        # These booleans are synthetic test inputs, not real host evidence.
        self.gate = HostTestGate(True, True, True, "/tmp/disposable", "fixture-model")

    def test_write_requires_all_gate_evidence(self):
        for flag in ("readonly_completed", "native_sandbox_verified", "approved_disposable_host"):
            with self.assertRaises(PermissionError):
                build_write_turn(replace(self.gate, **{flag: False}), "fixture-thread", 1)

    def test_write_scope_exact(self):
        req = build_write_turn(self.gate, "fixture-thread", 1)
        self.assertEqual(req["approvalPolicy"], "never")
        self.assertTrue(check_write_policy(req["sandboxPolicy"], self.gate.workspace))
        self.assertEqual(req["sandboxPolicy"]["writableRoots"], [self.gate.workspace])

    def test_network_and_extra_roots_rejected(self):
        req = build_write_turn(self.gate, "fixture-thread", 1)
        policy = req["sandboxPolicy"]
        self.assertFalse(check_write_policy({**policy, "networkAccess": True}, self.gate.workspace))
        self.assertFalse(check_write_policy({**policy, "writableRoots": [self.gate.workspace, "/tmp"]}, self.gate.workspace))
        self.assertFalse(check_write_policy({**policy, "excludeSlashTmp": False}, self.gate.workspace))

    def test_correction_requires_failure_and_stops_at_two(self):
        with self.assertRaises(PermissionError):
            build_write_turn(self.gate, "fixture-thread", 2)
        self.assertIn("Correct only smoke.txt", build_write_turn(self.gate, "fixture-thread", 2,
                      first_evidence_failed=True)["input"][0]["text"])
        with self.assertRaises(ValueError):
            build_write_turn(self.gate, "fixture-thread", 3, first_evidence_failed=True)

    def test_resume_refuses_ephemeral_and_unknown(self):
        for kwargs in (dict(ephemeral=True, prior_status="idle", grant_renewed=True),
                       dict(ephemeral=False, prior_status="unknown", grant_renewed=True),
                       dict(ephemeral=False, prior_status="idle", grant_renewed=False)):
            with self.assertRaises(PermissionError):
                build_resume(self.gate, "fixture-thread", **kwargs)

    def test_resume_request_exact_scope(self):
        req = build_resume(self.gate, "fixture-thread", ephemeral=False, prior_status="idle", grant_renewed=True)
        self.assertEqual(req["threadId"], "fixture-thread")
        self.assertEqual(req["sandbox"], "read-only")
        self.assertEqual(req["modelProvider"], PROVIDER)

    def test_resume_response_requires_matching_thread(self):
        response = {"cwd": self.gate.workspace, "model": self.gate.model, "modelProvider": PROVIDER,
                    "approvalPolicy": "never", "sandbox": {"type": "readOnly", "networkAccess": False},
                    "thread": {"id": "fixture-thread", "cwd": self.gate.workspace, "modelProvider": PROVIDER,
                               "ephemeral": False, "status": {"type": "idle"}}}
        self.assertTrue(check_resume_response(response, self.gate, "fixture-thread"))
        self.assertFalse(check_resume_response(response, self.gate, "wrong"))

    def test_synthetic_checkpoint_never_real(self):
        checks = {key: True for key in ("reported_completed", "head_unchanged", "branch_unchanged",
                                        "scope_exact", "expected_content")}
        result = checkpoint_precheck({"checks": checks, "synthetic_evidence_passed": True},
                                     "COMPLETED_REPORTED", owner_reviewed=True)
        self.assertTrue(result["synthetic_evidence_passed"])
        self.assertFalse(result["accepted_checkpoint"])
        self.assertFalse(checkpoint_precheck({"checks": {}, "synthetic_evidence_passed": True},
                                             "COMPLETED_REPORTED", owner_reviewed=True)["synthetic_evidence_passed"])


if __name__ == "__main__":
    unittest.main()
