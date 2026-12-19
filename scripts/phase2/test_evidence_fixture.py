from pathlib import Path
import tempfile
import unittest
from evidence_fixture import create_fixture, verify_fixture, EXPECTED, FILE, _git


class EvidenceTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.base = create_fixture(self.root)

    def verify(self, status="COMPLETED_REPORTED"):
        return verify_fixture(self.base, status)

    def write_expected(self):
        (self.root / FILE).write_bytes(EXPECTED)

    def test_exact_file_evidence(self):
        self.write_expected()
        result = self.verify()
        self.assertTrue(result["synthetic_evidence_passed"])
        self.assertFalse(result["accepted_checkpoint"])

    def test_agent_claim_without_file_fails(self):
        self.assertFalse(self.verify()["synthetic_evidence_passed"])

    def test_wrong_content_rejected(self):
        (self.root / FILE).write_bytes(b"wrong")
        self.assertFalse(self.verify()["synthetic_evidence_passed"])

    def test_extra_untracked_file_rejected(self):
        self.write_expected()
        (self.root / "unrelated.txt").write_text("extra")
        self.assertFalse(self.verify()["checks"]["scope_exact"])

    def test_symlink_rejected(self):
        (self.root / FILE).symlink_to("/dev/null")
        self.assertFalse(self.verify()["checks"]["expected_content"])

    def test_wrong_branch_rejected(self):
        self.write_expected()
        _git(self.root, "checkout", "-qb", "wrong")
        self.assertFalse(self.verify()["checks"]["branch_unchanged"])

    def test_git_config_change_rejected_without_running_git(self):
        self.write_expected()
        with (self.root / ".git/config").open("a") as f:
            f.write("\n[core]\n  fsmonitor = unexpected\n")
        self.assertFalse(self.verify()["synthetic_evidence_passed"])

    def test_git_metadata_symlink_rejected(self):
        self.write_expected()
        (self.root / ".git" / "extra").symlink_to("/dev/null")
        self.assertFalse(self.verify()["synthetic_evidence_passed"])

    def test_hardlink_rejected(self):
        self.write_expected()
        (self.root / ".git" / "extra").hardlink_to(self.root / FILE)
        self.assertFalse(self.verify()["synthetic_evidence_passed"])

    def test_failed_report_not_accepted_even_if_file_matches(self):
        self.write_expected()
        self.assertFalse(self.verify("FAILED")["synthetic_evidence_passed"])

    def test_committed_or_staged_change_not_accepted(self):
        self.write_expected()
        _git(self.root, "add", FILE)
        self.assertFalse(self.verify()["checks"]["scope_exact"])


if __name__ == "__main__":
    unittest.main()
