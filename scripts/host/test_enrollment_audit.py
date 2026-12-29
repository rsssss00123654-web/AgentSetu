import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from enrollment_audit import EnrollmentAudit


class EnrollmentAuditTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.path = Path(directory.name) / "enrollment-audit.json"
        self.audit = EnrollmentAudit(self.path)

    def test_bounded_retention_survives_restart_and_preserves_sequence(self):
        with patch("enrollment_audit.MAX_EVENTS", 3):
            for event in ("enroll", "recover", "renew", "revoke", "clear"):
                self.audit.record(event, "a" * 64)
            events = EnrollmentAudit(self.path).read()
            self.assertEqual([item["sequence"] for item in events], [3, 4, 5])
            self.assertEqual([item["operation"] for item in events], ["renew", "revoke", "clear"])
            self.assertEqual(self.path.stat().st_mode & 0o777, 0o600)
            for item in events:
                self.assertEqual(set(item), {"sequence", "unixTime", "operation", "publicKeySha256"})

    def test_failed_publish_keeps_old_log_and_stale_stage_is_replaced(self):
        self.audit.record("enroll", "a" * 64)
        before = self.path.read_bytes()
        with patch("enrollment_audit.os.replace", side_effect=OSError("fixture")):
            with self.assertRaises(OSError):
                self.audit.record("renew", "a" * 64)
        self.assertEqual(self.path.read_bytes(), before)
        stage = self.path.with_name(".enrollment-audit-pending")
        stage.write_text("crash stale staging")
        self.audit.record("renew", "a" * 64)
        self.assertFalse(stage.exists())
        self.assertEqual([item["sequence"] for item in self.audit.read()], [1, 2])

    def test_corrupt_or_unsafe_log_fails_closed(self):
        for raw in (b"invalid", b"[]", b"x" * 65537,
                    json.dumps([{"sequence": 1, "unixTime": 0, "operation": "enroll", "publicKeySha256": "a" * 64, "secret": "bad"}]).encode()):
            self.path.write_bytes(raw)
            self.path.chmod(0o600)
            with self.assertRaises(ValueError):
                EnrollmentAudit(self.path)
        self.path.unlink()
        self.path.symlink_to(self.path.parent / "missing")
        with self.assertRaises(OSError):
            EnrollmentAudit(self.path)

    def test_unsafe_mode_refused_and_no_unauthorized_event_type(self):
        with self.assertRaises(ValueError):
            self.audit.record("token", "a" * 64)
        self.audit.record("enroll", "a" * 64)
        self.path.chmod(0o644)
        with self.assertRaises(ValueError):
            self.audit.record("recover", "a" * 64)


if __name__ == "__main__":
    unittest.main()
