import json
import unittest
from protocol_session import ProtocolSession, State


class ProtocolTests(unittest.TestCase):
    def setUp(self):
        self.time = 0
        self.s = ProtocolSession("/tmp/disposable", lambda: self.time)

    def rpc(self, req, result):
        return self.s.receive(json.dumps({"id": req["id"], "result": result}))

    def initialized(self):
        r = self.s.initialize()
        self.assertEqual(r["method"], "initialize")
        self.assertEqual(self.rpc(r, {"userAgent": "fixture", "codexHome": "/hidden",
                                    "platformFamily": "unix", "platformOs": "linux"}), {"method": "initialized"})

    def thread(self, **overrides):
        self.initialized()
        r = self.s.start_thread()
        self.assertEqual(r["params"]["sandbox"], "read-only")
        result = {"cwd": self.s.cwd, "approvalPolicy": "never",
                  "sandbox": {"type": "readOnly", "networkAccess": False},
                  "thread": {"cwd": self.s.cwd, "id": "t1", "ephemeral": True, "status": {"type": "idle"}}}
        result.update(overrides)
        self.rpc(r, result)

    def running(self):
        self.thread()
        r = self.s.submit()
        self.assertEqual(r["params"]["threadId"], "t1")
        self.rpc(r, {"turn": {"id": "job1", "status": "inProgress"}})
        self.assertEqual(self.s.state, State.RUNNING)

    def terminal(self, status="completed", thread="t1", turn="job1"):
        self.s.receive(json.dumps({"method": "turn/completed", "params": {
            "threadId": thread, "turn": {"id": turn, "status": status}}}))

    def test_completed_is_not_verified(self):
        self.running()
        self.terminal()
        self.assertEqual(self.s.state, State.COMPLETED_REPORTED)
        self.assertFalse(self.s.summary()["accepted_checkpoint"])

    def test_failed_and_interrupted_not_success(self):
        for status, expected in (("failed", State.FAILED), ("interrupted", State.INTERRUPTED)):
            self.setUp()
            self.running()
            self.terminal(status)
            self.assertEqual(self.s.state, expected)

    def test_wrong_workspace(self):
        self.thread(cwd="/elsewhere")
        self.assertEqual(self.s.state, State.BLOCKED)

    def test_unrestricted_sandbox(self):
        self.thread(sandbox={"type": "dangerFullAccess"})
        self.assertEqual(self.s.state, State.BLOCKED)

    def test_network_access(self):
        self.thread(sandbox={"type": "readOnly", "networkAccess": True})
        self.assertEqual(self.s.state, State.BLOCKED)

    def test_approval_does_not_grant(self):
        self.running()
        self.assertIsNone(self.s.receive('{"id":77,"method":"item/commandExecution/requestApproval","params":{}}'))
        self.assertEqual(self.s.state, State.BLOCKED)

    def test_wrong_turn(self):
        self.running()
        self.terminal(turn="wrong")
        self.assertEqual(self.s.state, State.BLOCKED)

    def test_wrong_thread(self):
        self.running()
        self.terminal(thread="wrong")
        self.assertEqual(self.s.state, State.BLOCKED)

    def test_dropped_submit_no_retry(self):
        self.thread()
        self.s.submit()
        self.s.disconnected()
        with self.assertRaises(RuntimeError):
            self.s.submit()
        self.assertEqual(self.s.state, State.BLOCKED)

    def test_timeout_no_retry(self):
        self.thread()
        self.s.submit()
        self.time = 30
        self.s.tick()
        self.assertEqual(self.s.state, State.BLOCKED)
        with self.assertRaises(RuntimeError):
            self.s.submit()

    def test_interrupt_ack_is_not_terminal(self):
        self.running()
        r = self.s.interrupt()
        self.rpc(r, {})
        self.assertEqual(self.s.state, State.INTERRUPTING)
        self.terminal("interrupted")
        self.assertEqual(self.s.state, State.INTERRUPTED)

    def test_interrupt_race_completion_is_reported(self):
        self.running()
        self.s.interrupt()
        self.terminal()
        self.assertEqual(self.s.state, State.COMPLETED_REPORTED)

    def test_early_terminal_blocks(self):
        self.thread()
        self.s.submit()
        self.terminal()
        self.assertEqual(self.s.state, State.BLOCKED)

    def test_delta_not_success(self):
        self.running()
        self.s.receive('{"method":"item/agentMessage/delta","params":{"delta":"success"}}')
        self.assertEqual(self.s.state, State.RUNNING)

    def test_bad_response_identity(self):
        self.s.initialize()
        self.s.receive('{"id":999,"result":{}}')
        self.assertEqual(self.s.state, State.BLOCKED)

    def test_malformed_json(self):
        self.s.initialize()
        self.s.receive("{")
        self.assertEqual(self.s.state, State.BLOCKED)

    def test_duplicate_json_field_rejected(self):
        self.s.initialize()
        self.s.receive('{"id":999,"id":1,"result":{}}')
        self.assertEqual(self.s.state, State.BLOCKED)

    def test_non_json_constant_rejected(self):
        self.s.initialize()
        self.s.receive('{"id":1,"result":{"extra":NaN}}')
        self.assertEqual(self.s.state, State.BLOCKED)

    def test_oversized_input(self):
        self.s.initialize()
        self.s.receive("x" * (self.s.MAX_MESSAGE + 1))
        self.assertEqual(self.s.state, State.BLOCKED)

    def test_summary_no_sensitive_content(self):
        self.running()
        summary = json.dumps(self.s.summary())
        for raw in ("/tmp/", "job1", "t1", "AGENTSETU_PROTOCOL_OK", "/hidden"):
            self.assertNotIn(raw, summary)

    def test_rpc_error_redacted(self):
        r = self.s.initialize()
        self.s.receive(json.dumps({"id": r["id"], "error": {"message": "secret"}}))
        self.assertNotIn("secret", json.dumps(self.s.summary()))
        self.assertEqual(self.s.state, State.BLOCKED)


if __name__ == "__main__":
    unittest.main()
