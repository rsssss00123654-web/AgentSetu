from contextlib import contextmanager
import json
from pathlib import Path
import tempfile
import time
import unittest
from unittest.mock import patch

from authorized_probe import AppGrant, PLAN_SCOPE, PROVIDER, launch_spec, run_authorized_readonly_probe
from run_journal import open_journal


class ScriptedTransport:
    def __init__(self, workspace, model, wrong_provider=False, drop=False):
        self.workspace = str(workspace)
        self.model = model
        self.wrong_provider = wrong_provider
        self.drop = drop
        self.queue = []
        self.methods = []

    def send(self, req, deadline):
        method = req["method"]
        self.methods.append(method)
        if method == "initialized":
            return
        if method == "initialize":
            result = {"userAgent": "fixture", "codexHome": "fixture",
                      "platformFamily": "unix", "platformOs": "linux"}
        elif method == "thread/start":
            assert req["params"]["model"] == self.model
            assert req["params"]["modelProvider"] == PROVIDER
            result = {"cwd": self.workspace, "approvalPolicy": "never", "model": self.model,
                      "modelProvider": "unexpected" if self.wrong_provider else PROVIDER,
                      "sandbox": {"type": "readOnly", "networkAccess": False},
                      "thread": {"id": "thread", "cwd": self.workspace, "ephemeral": True,
                                 "modelProvider": PROVIDER, "status": {"type": "idle"}}}
        elif method == "turn/start":
            if self.drop:
                return
            result = {"turn": {"id": "turn", "status": "inProgress"}}
        else:
            raise AssertionError("Unexpected request")
        self.queue.append(json.dumps({"id": req["id"], "result": result}))
        if method == "turn/start":
            self.queue.append(json.dumps({"method": "turn/completed", "params": {
                "threadId": "thread", "turn": {"id": "turn", "status": "completed"}}}))

    def receive(self, deadline):
        if not self.queue:
            raise EOFError("fixture dropped")
        return self.queue.pop(0)


class AuthorizedProbeTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.path = Path(self.tmp.name) / "live"
        self.grant = AppGrant("synthetic-fixture-not-a-token", int(time.time()) + 600, frozenset([PLAN_SCOPE]))
        self.model = "fixture-model"
        self.sent = []

    def launcher(self, wrong_provider=False, drop=False):
        @contextmanager
        def launch(args, env, workspace):
            self.assertIn("ACCESS_TOKEN", env)
            self.assertNotIn(self.grant.access_token, str(args))
            t = ScriptedTransport(workspace, self.model, wrong_provider, drop)
            self.sent = t.methods
            yield t
        return launch

    def run_probe(self, **kwargs):
        return run_authorized_readonly_probe("/fixture/codex", self.grant, self.model, self.path,
            live_verification_approved=True, launch=self.launcher(**kwargs))

    def test_default_gate_refuses_without_launching(self):
        with self.assertRaises(PermissionError):
            run_authorized_readonly_probe("/fixture/codex", self.grant, self.model, self.path,
                                          launch=self.launcher())
        self.assertFalse(self.path.exists())

    def test_valid_launch_spec_no_inherited_secret(self):
        with patch.dict("os.environ", {"OPENAI_API_KEY": "do-not-inherit"}):
            args, env = launch_spec("/fixture/codex", "/tmp/workspace", "/tmp/home",
                                    self.grant, self.model, True, int(time.time()))
        self.assertNotIn("OPENAI_API_KEY", env)
        self.assertNotIn(self.grant.access_token, str(args))
        self.assertNotIn(self.grant.access_token, repr(self.grant))
        self.assertIn('model_providers.openai_chatgpt_plan.base_url="https://api.openai.com/v1"', args)

    def test_expired_or_no_plan_scope_rejected(self):
        for grant in (AppGrant("synthetic", 0, frozenset([PLAN_SCOPE])),
                      AppGrant("synthetic", int(time.time()) + 600, frozenset())):
            with self.assertRaises(ValueError):
                launch_spec("/fixture/codex", "/tmp/workspace", "/tmp/home",
                            grant, self.model, True, int(time.time()))

    def test_fixture_path_exercises_live_adapter_without_real_process(self):
        _, result = self.run_probe()
        self.assertEqual(result["state"], "COMPLETED_REPORTED")
        self.assertEqual(result["evidence"], "injected_fixture_only")
        self.assertTrue(result["workspace_empty"])
        self.assertFalse(result["accepted_checkpoint"])
        self.assertEqual(self.sent, ["initialize", "initialized", "thread/start", "turn/start"])

    def test_wrong_provider_blocks_before_submit(self):
        _, result = self.run_probe(wrong_provider=True)
        self.assertEqual(result["state"], "BLOCKED")
        self.assertNotIn("turn/start", self.sent)

    def test_dropped_live_receipt_no_fixture_ack(self):
        rid, result = self.run_probe(drop=True)
        self.assertEqual(result["state"], "BLOCKED")
        self.assertFalse(result["closed"])
        with self.assertRaises(ValueError):
            with open_journal(self.path):
                self.fail("Live journal treated as fixture")
        with open_journal(self.path, kind="live_readonly") as journal:
            with self.assertRaises(RuntimeError):
                journal.acknowledge_blocked_fixture(rid)


if __name__ == "__main__":
    unittest.main()
