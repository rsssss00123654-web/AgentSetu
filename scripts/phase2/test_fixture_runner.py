from pathlib import Path
import tempfile
import time
import unittest
from unittest.mock import patch

from fixture_runner import run_fixture
from fixture_transport import fixture_transport
from protocol_session import ProtocolSession, State
from run_journal import open_journal, JournalBusy


class RunnerTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.path = Path(self.temp.name) / "journal"

    def test_completed_reported_not_verified(self):
        run_id, result = run_fixture(self.path)
        self.assertEqual(result["state"], "COMPLETED_REPORTED")
        self.assertTrue(result["closed"])
        self.assertFalse(result["accepted_checkpoint"])
        with open_journal(self.path) as j:
            self.assertEqual(j.summary(run_id), result)
            self.assertIsNone(j.active())

    def test_failed_not_accepted(self):
        _, result = run_fixture(self.path, "failed")
        self.assertEqual(result["state"], "FAILED")
        self.assertTrue(result["closed"])
        self.assertFalse(result["accepted_checkpoint"])

    def test_interrupt_confirmed_by_notification(self):
        _, result = run_fixture(self.path, "interrupt")
        self.assertEqual(result["state"], "INTERRUPTED")
        self.assertTrue(result["closed"])

    def test_disconnect_blocks_new_run(self):
        run_id, result = run_fixture(self.path, "disconnect")
        self.assertEqual(result["state"], "BLOCKED")
        self.assertFalse(result["closed"])
        self.assertFalse(result["turn_bound"])
        with self.assertRaises(JournalBusy):
            run_fixture(self.path)
        with open_journal(self.path) as j:
            j.acknowledge_blocked_fixture(run_id)
            self.assertFalse(j.summary(run_id)["accepted_checkpoint"])
        next_id, next_result = run_fixture(self.path)
        self.assertNotEqual(next_id, run_id)
        self.assertEqual(next_result["state"], "COMPLETED_REPORTED")

    def test_mismatch_blocks(self):
        _, result = run_fixture(self.path, "mismatch")
        self.assertEqual(result["state"], "BLOCKED")
        self.assertTrue(result["turn_bound"])

    def test_approval_blocks_without_grant(self):
        _, result = run_fixture(self.path, "approval")
        self.assertEqual(result["state"], "BLOCKED")
        self.assertIn("no approval", result["reason"])

    def test_oversized_line_blocks(self):
        _, result = run_fixture(self.path, "oversize")
        self.assertEqual(result["state"], "BLOCKED")

    def test_truncated_line_blocks(self):
        _, result = run_fixture(self.path, "truncated")
        self.assertEqual(result["state"], "BLOCKED")

    def test_global_timeout_bounds_wait(self):
        start = time.monotonic()
        _, result = run_fixture(self.path, "timeout", timeout=1)
        self.assertEqual(result["state"], "BLOCKED")
        self.assertTrue(result["reason"].startswith("Deadline reached"))
        self.assertLess(time.monotonic() - start, 4)

    def test_fixture_startup_timeout_is_distinct_from_protocol_timeout(self):
        _, result = run_fixture(self.path, "startup-timeout", timeout=10, startup_timeout=1)
        self.assertEqual(result["state"], "BLOCKED")
        self.assertEqual(result["reason"], "Deadline reached during transport startup; no request dispatched")
        self.assertFalse(result["turn_bound"])

    def test_intent_persisted_before_send_even_when_write_fails(self):
        class Unwritable:
            def wait_ready(_, deadline):
                pass

            def send(_, request, deadline):
                # Separate SQLite read verifies the committed state before transport writes.
                import sqlite3
                with sqlite3.connect(self.path / "session.sqlite") as db:
                    self.assertEqual(db.execute("SELECT state FROM runs").fetchone()[0], "INITIALIZING")
                raise OSError("synthetic failure")
        from contextlib import nullcontext
        with patch("fixture_runner.fixture_transport", return_value=nullcontext(Unwritable())):
            _, result = run_fixture(self.path)
        self.assertEqual(result["state"], "BLOCKED")

    def test_submit_intent_recovery_no_resend(self):
        session = ProtocolSession("/tmp/fixture", time.monotonic)
        with open_journal(self.path) as j:
            run_id = j.start()
            # Simulate crash after persisting submit intent but before receipt.
            session.state = State.SUBMITTING
            session.thread_id = "fixture-thread"
            j.record(run_id, 0, session)
        with open_journal(self.path) as j:
            recovered = j.recover()
            self.assertEqual(recovered["state"], "BLOCKED")
            self.assertEqual(recovered["thread_id"], "fixture-thread")
            self.assertFalse(j.summary(run_id)["accepted_checkpoint"])
            with self.assertRaises(JournalBusy):
                j.start()

    def test_running_receipt_survives_recovery(self):
        session = ProtocolSession("/tmp/fixture", time.monotonic)
        with open_journal(self.path) as j:
            run_id = j.start()
            session.state = State.RUNNING
            session.thread_id = "fixture-thread"
            session.turn_id = "fixture-turn"
            j.record(run_id, 0, session)
        with open_journal(self.path) as j:
            self.assertEqual(j.recover()["turn_id"], "fixture-turn")
            self.assertTrue(j.summary(run_id)["turn_bound"])

    def test_lock_rejects_concurrent_owner(self):
        with open_journal(self.path):
            with self.assertRaises(JournalBusy):
                with open_journal(self.path):
                    self.fail("duplicate owner")

    def test_stale_journal_transition_rejected(self):
        session = ProtocolSession("/tmp/fixture", time.monotonic)
        with open_journal(self.path) as j:
            rid = j.start()
            session.initialize()
            j.record(rid, 0, session)
            with self.assertRaises(RuntimeError):
                j.record(rid, 0, session)

    def test_ack_nonblocked_run_rejected(self):
        with open_journal(self.path) as j:
            rid = j.start()
            with self.assertRaises(RuntimeError):
                j.acknowledge_blocked_fixture(rid)

    def test_only_allowlisted_child(self):
        with self.assertRaises(ValueError):
            with fixture_transport("unapproved"):
                self.fail("arbitrary fixture")

    def test_summary_redacted(self):
        _, result = run_fixture(self.path)
        self.assertNotIn("fixture-turn", str(result))
        self.assertNotIn("fixture-thread", str(result))
        self.assertNotIn("/tmp/", str(result))


if __name__ == "__main__":
    unittest.main()
