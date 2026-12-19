"""Adversarial fixture-only tests for the gated host safety boundary."""
from contextlib import contextmanager
import json
from pathlib import Path
import tempfile
import time
import unittest

from authorized_probe import AppGrant, PLAN_SCOPE, PROVIDER, run_authorized_readonly_probe
from host_safety import validate_outbound
from protocol_session import ProtocolSession
from run_journal import open_journal, JournalBusy
from test_authorized_probe import ScriptedTransport


def terminal(status="interrupted", turn="turn"):
    return {"method": "turn/completed", "params": {"threadId": "thread",
            "turn": {"id": turn, "status": status}}}


def usage(n, turn="turn"):
    return {"method": "thread/tokenUsage/updated", "params": {"threadId": "thread",
            "turnId": turn, "tokenUsage": {"total": {"inputTokens": n, "outputTokens": 0,
            "cachedInputTokens": 0, "reasoningOutputTokens": 0, "totalTokens": n}}}}


class SafetyTransport(ScriptedTransport):
    def __init__(self, workspace, events, cancellation):
        super().__init__(workspace, "fixture-model")
        self.events = events
        self.cancellation = cancellation
        self.receipt = False
        self.replies = []

    def send(self, req, deadline):
        if "method" not in req:
            self.replies.append(req)
        elif req["method"] == "turn/interrupt":
            self.methods.append(req["method"])
            self.queue[:] = [json.dumps({"id": req["id"], "result": {}})]
            if self.cancellation is not None:
                self.queue.append(json.dumps(self.cancellation))
        else:
            super().send(req, deadline)
            if req["method"] == "turn/start":
                self.queue[-1:] = [json.dumps(e) for e in self.events]

    def receive(self, deadline):
        line = super().receive(deadline)
        if json.loads(line).get("result", {}).get("turn", {}).get("status") == "inProgress":
            self.receipt = True
        return line


class HostSafetyTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.path = Path(tmp.name) / "journal"
        self.grant = AppGrant("fixture-only", int(time.time()) + 900, frozenset([PLAN_SCOPE]))

    def run_case(self, events, *, stop=False, cancellation=terminal(), limit=100):
        @contextmanager
        def launch(args, env, workspace):
            self.transport = SafetyTransport(workspace, events, cancellation)
            yield self.transport
        return run_authorized_readonly_probe("/fixture/codex", self.grant, "fixture-model",
            self.path, live_verification_approved=True, launch=launch, max_observed_tokens=limit,
            stop_signal=lambda: stop and getattr(getattr(self, "transport", None), "receipt", False))

    def test_stop_interrupt_once_and_persist(self):
        rid, result = self.run_case([], stop=True)
        self.assertTrue(result["stop_requested"])
        self.assertTrue(result["remote_interrupt_confirmed"])
        self.assertEqual(self.transport.methods.count("turn/interrupt"), 1)
        with open_journal(self.path, kind="live_readonly") as j:
            self.assertTrue(j.probe_stop_requested(rid))
            self.assertEqual(j.probe_usage(rid)["reserved_turns"], 1)

    def test_interrupt_ack_not_confirmation_and_no_retry(self):
        rid, result = self.run_case([], stop=True, cancellation=None)
        self.assertEqual(result["state"], "BLOCKED")
        self.assertTrue(result["stop_requested"])
        self.assertFalse(result["remote_interrupt_confirmed"])
        with open_journal(self.path, kind="live_readonly") as j:
            self.assertEqual(j.recover()["run_id"], rid)
            with self.assertRaises(JournalBusy):
                j.start()

    def test_completion_race_not_interruption(self):
        _, result = self.run_case([], stop=True, cancellation=terminal("completed"))
        self.assertEqual(result["state"], "COMPLETED_REPORTED")
        self.assertFalse(result["remote_interrupt_confirmed"])
        self.assertFalse(result["accepted_checkpoint"])

    def test_limit_triggers_interrupt(self):
        _, result = self.run_case([usage(100)])
        self.assertEqual(result["observed_tokens"], 100)
        self.assertTrue(result["remote_interrupt_confirmed"])
        self.assertEqual(self.transport.methods.count("turn/start"), 1)

    def test_unknown_usage_is_not_zero(self):
        _, result = self.run_case([terminal("completed")])
        self.assertIsNone(result["observed_tokens"])
        self.assertEqual(result["reserved_turns"], 1)

    def test_decreasing_usage_blocks(self):
        _, result = self.run_case([usage(50), usage(49), terminal("completed")])
        self.assertEqual(result["state"], "BLOCKED")
        self.assertEqual(result["observed_tokens"], 50)

    def test_wrong_usage_identity_blocks(self):
        _, result = self.run_case([usage(500, "different")])
        self.assertEqual(result["state"], "BLOCKED")
        self.assertIsNone(result["observed_tokens"])

    def test_malformed_usage_blocks(self):
        _, result = self.run_case([{"method": "thread/tokenUsage/updated", "params": []}])
        self.assertEqual(result["state"], "BLOCKED")

    def test_native_approval_cancel_only(self):
        _, result = self.run_case([{"id": 27, "method": "item/commandExecution/requestApproval",
            "params": {"threadId": "thread", "turnId": "turn", "itemId": "item", "command": "sensitive"}}])
        self.assertEqual(result["state"], "BLOCKED")
        self.assertEqual(self.transport.replies, [{"id": 27, "result": {"decision": "cancel"}}])
        self.assertNotIn("sensitive", str(result))

    def test_wrong_native_identity_no_response(self):
        _, result = self.run_case([{"id": 27, "method": "item/fileChange/requestApproval",
            "params": {"threadId": "thread", "turnId": "other", "itemId": "item"}}])
        self.assertEqual(result["state"], "BLOCKED")
        self.assertEqual(self.transport.replies, [])

    def test_unknown_permission_request_no_response(self):
        _, result = self.run_case([{"id": 27, "method": "item/permissions/requestApproval", "params": {}}])
        self.assertEqual(result["state"], "BLOCKED")
        self.assertEqual(self.transport.replies, [])

    def test_allowlist_rejects_injected_rpc_fields(self):
        s = ProtocolSession("/fixture", time.monotonic, model="fixture-model", provider=PROVIDER)
        msg = s.initialize()
        validate_outbound(s, msg)
        msg["params"]["clientInfo"]["extra"] = True
        with self.assertRaises(PermissionError):
            validate_outbound(s, msg)
        with self.assertRaises(PermissionError):
            validate_outbound(s, {"id": 1, "method": "command/exec", "params": {}})


if __name__ == "__main__":
    unittest.main()
