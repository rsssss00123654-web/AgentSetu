"""Offline fake Codex and local disposable git integration fixtures."""
import json
import contextlib
import io
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
import uuid
import time
from unittest.mock import patch

if __package__:
    from . import termux_relay
else:
    import termux_relay

SCRIPT = Path(__file__).with_name("termux_relay.py")

def nonce_v7(now=None):
    now = int(time.time() * 1000) if now is None else now
    entropy = uuid.uuid4().int
    return str(uuid.UUID(int=(now << 80) | (7 << 76) | (entropy & ((1 << 76) - 1))))


class NativeCheckCommandTests(unittest.TestCase):
    def test_owner_probe_does_not_use_config_or_create_intents(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            with patch.object(termux_relay, "ROOT", root), patch.object(termux_relay, "prepare_native") as preflight:
                with contextlib.redirect_stdout(io.StringIO()) as output:
                    termux_relay.main(["--check-native"])
                preflight.assert_called_once()
                self.assertEqual(preflight.call_args.args[0], root)
                self.assertIn("local fixture only", output.getvalue())
                self.assertEqual(list(root.iterdir()), [])
                preflight.side_effect = ValueError("native unavailable")
                with self.assertRaises(ValueError), contextlib.redirect_stdout(io.StringIO()) as blocked:
                    termux_relay.main(["--check-native"])
                self.assertEqual(blocked.getvalue(), "")
                self.assertEqual(list(root.iterdir()), [])


class TermuxResourceTests(unittest.TestCase):
    def setUp(self):
        workspace = tempfile.TemporaryDirectory()
        self.addCleanup(workspace.cleanup)
        self.work = Path(workspace.name)

    def run_child(self, script, timeout=5, stdin=None):
        return termux_relay.run([sys.executable, "-c", script], self.work, timeout, stdin)

    def test_exact_stream_limits_and_bidirectional_io(self):
        payload = b"x" * 200_000
        script = (
            "import sys\n"
            "sys.stderr.buffer.write(b'e' * 200_000)\n"
            "sys.stdout.buffer.write(sys.stdin.buffer.read())\n"
        )
        with patch.object(termux_relay, "MAX_OUTPUT", len(payload)):
            self.assertEqual(self.run_child(script, stdin=payload), (0, payload.decode()))

    def test_aborts_running_child_when_either_stream_overflows(self):
        with patch.object(termux_relay, "MAX_OUTPUT", 1024):
            for fd in (1, 2):
                with self.subTest(fd=fd), self.assertRaisesRegex(ValueError, "relay guard"):
                    self.run_child(f"import os, time; os.write({fd}, b'x' * 1025); time.sleep(30)")

    def test_deadline_applies_after_output_streams_close(self):
        with self.assertRaises(subprocess.TimeoutExpired):
            self.run_child("import os, time; os.close(1); os.close(2); time.sleep(30)", timeout=0.5)

    def test_early_stdin_close_keeps_child_status_and_output(self):
        script = "import os; os.close(0); print('done'); raise SystemExit(7)"
        self.assertEqual(self.run_child(script, stdin=b"x" * 200_000), (7, "done\n"))

    def test_full_ledger_keeps_existing_receipts(self):
        ledger = self.work / "relay-intents-v2"
        results = self.work / "relay-results-v2"
        now = 1_700_000_000_000
        original = nonce_v7(now)
        with patch.object(termux_relay, "MAX_INTENTS", 1):
            termux_relay.record_intent(ledger, original, "run", results, now)
            with self.assertRaisesRegex(ValueError, "relay guard"):
                termux_relay.record_intent(ledger, nonce_v7(now), "run", results, now)
        self.assertEqual({path.name for path in ledger.iterdir()}, {original + ".intent", ".clock"})
        self.assertEqual((ledger / (original + ".intent")).read_text(), "run\n")

    def test_expired_rotation_cannot_replay_even_after_clock_rollback(self):
        ledger = self.work / "relay-intents-v2"
        results = self.work / "relay-results-v2"
        now = 1_700_000_000_000
        original = nonce_v7(now)
        termux_relay.record_intent(ledger, original, "run", results, now)
        termux_relay.record_result(results, original, {"digest": "fixture"})
        with self.assertRaises(FileExistsError):
            termux_relay.record_intent(ledger, original, "run", results, now + 1)
        later = now + termux_relay.NONCE_TTL_MS + termux_relay.RETENTION_MS + 1
        fresh = nonce_v7(later)
        termux_relay.record_intent(ledger, fresh, "run", results, later)
        self.assertFalse((ledger / (original + ".intent")).exists())
        self.assertFalse((results / (original + ".json")).exists())
        for clock in (later, now):
            with self.assertRaises(ValueError):
                termux_relay.record_intent(ledger, original, "run", results, clock)

    def test_missing_clock_and_legacy_nonce_fail_closed(self):
        ledger = self.work / "relay-intents-v2"
        results = self.work / "relay-results-v2"
        now = 1_700_000_000_000
        with self.assertRaises(ValueError):
            termux_relay.record_intent(ledger, str(uuid.uuid4()), "run", results, now)
        termux_relay.record_intent(ledger, nonce_v7(now), "run", results, now)
        (ledger / ".clock").unlink()
        with self.assertRaises(ValueError):
            termux_relay.record_intent(ledger, nonce_v7(now), "run", results, now)

    def test_aggregate_growth_stops_child_even_when_streams_closed(self):
        budget = termux_relay.WorkspaceBudget((self.work,))
        script = ("import os, pathlib, time; os.close(1); os.close(2); "
                  "[pathlib.Path(str(i)).write_bytes(b'x'*4096) for i in range(5)]; time.sleep(30)")
        with patch.object(termux_relay, "MAX_TEST_GROWTH_BYTES", 8192):
            with self.assertRaisesRegex(ValueError, "relay guard"):
                termux_relay.run([sys.executable, "-c", script], self.work, 5,
                                 file_limit=8192, monitor=budget.check)

    def test_aggregate_entry_growth_and_free_space_are_bounded(self):
        budget = termux_relay.WorkspaceBudget((self.work,))
        for i in range(3):
            (self.work / str(i)).touch()
        with patch.object(termux_relay, "MAX_TEST_NEW_ENTRIES", 2):
            with self.assertRaisesRegex(ValueError, "relay guard"):
                budget.check()
        with patch.object(termux_relay, "MIN_FREE_BYTES", 2**63):
            with self.assertRaisesRegex(ValueError, "relay guard"):
                budget.check()

    def test_workspace_measure_does_not_follow_outside_symlink(self):
        with tempfile.TemporaryDirectory() as outside:
            target = Path(outside) / "large"
            target.write_bytes(b"x" * 128_000)
            (self.work / "link").symlink_to(outside, target_is_directory=True)
            budget = termux_relay.WorkspaceBudget((self.work,))
            self.assertLess(budget.before_bytes, 128_000)

    def test_test_child_per_file_write_limit(self):
        target = self.work / "large"
        code, _ = termux_relay.run([sys.executable, "-c", "with open('large','wb') as f: f.write(b'x'*4096)"],
                                   self.work, 5, file_limit=1024)
        self.assertNotEqual(code, 0)
        self.assertLessEqual(target.stat().st_size, 1024)


class TermuxRelayTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.home = Path(self.tmp.name)
        self.root = self.home / ".agentsetu"
        self.root.mkdir(mode=0o700)
        (self.home / ".codex").mkdir(mode=0o700)
        self.work = self.home / "workspace"
        self.work.mkdir()
        self.env = dict(os.environ, HOME=str(self.home))
        for argv in (["init","-b","feat/test"],["config","user.name","fixture"],
                     ["config","user.email","fixture@example.invalid"],["commit","--allow-empty","-m","fixture"],
                     ["remote","add","origin","https://github.com/demo/repo.git"]):
            subprocess.run(["git",*argv],cwd=self.work,env=self.env,check=True,capture_output=True)
        self.codex = self.home / "fake-codex"
        self.codex.write_text(f"#!{sys.executable}\n"+'''import json,os,sys
if sys.argv[1] == "--version":
    print(os.environ.get("FIXTURE_CODEX_VERSION","codex-cli 0.177.4"))
    raise SystemExit(0)
assert "--sandbox" in sys.argv and "workspace-write" in sys.argv
assert 'approval_policy="never"' in sys.argv
assert "sandbox_workspace_write.network_access=false" in sys.argv
if os.environ.get("FIXTURE_CODEX_VERSION","codex-cli 0.177.4") == "codex-cli 0.177.4":
    assert "--strict-config" in sys.argv
reply=json.loads(sys.stdin.read().split("\\nOwner-approved file or directory paths:")[0])
path = os.environ.get("FIXTURE_CHANGE_PATH", "approved.txt")
if path:
    with open(path, "a") as changed:
        changed.write("fixture change\\n")
print(json.dumps({"type":"item.completed","item":{"type":"agent_message","phase":"commentary","text":"fixture"}}))
print(json.dumps({"type":"item.completed","item":{"type":"agent_message","phase":"final_answer","text":json.dumps(reply)}}))
print(json.dumps({"type":"turn.completed"}))
''')
        self.codex.chmod(0o700)
        self.config = {"repository":"demo/repo","branch":"feat/test","workspace":str(self.work),
                       "codex":str(self.codex),"test_argv":[sys.executable,"-c","raise SystemExit(0)"],
                       "allowed_paths":["approved.txt"], "ack_isolated_workspace":True}
        self.run_id,self.nonce = str(uuid.uuid4()),nonce_v7()
        self.reply = {"run":self.run_id,"nonce":self.nonce,"role":"DEVELOPER","task":1,"attempt":1,
                      "decision":"RESULT","detail":"Fixture result","tests":"UNKNOWN"}
    def call(self, repo="demo/repo", *, crash_during_result=False, native_fixture=True):
        (self.root/"relay-config.json").write_text(json.dumps(self.config))
        # Inject only in the isolated test process, not via a production flag.
        # Native effects are verified by separate kernel tests/preflight.
        fixture = """
import os, sys, runpy, tempfile
from pathlib import Path
script = sys.argv.pop(1)
ns = runpy.run_path(script)
g = ns['main'].__globals__
class FakeNative:
    def developer(self, approved, runtime, command):
        return command
    def run_tests(self, runner, git, executable, args, deadline, limit):
        with tempfile.TemporaryDirectory(dir=g['ROOT']) as tmp:
            env = {'HOME':tmp,'TMPDIR':tmp,'PATH':os.defpath}
            return runner([str(executable),*args], Path(g['__fixture_work']), 5, env=env, file_limit=limit)
def prepare(root, work, binary, run):
    g['__fixture_work'] = str(work)
    return FakeNative()
g['prepare_native'] = prepare
try:
    ns['main'](sys.argv[1:])
except Exception:
    print('AgentSetu relay blocked; inspect local Termux workspace.', file=sys.stderr)
    sys.exit(1)
"""
        if crash_during_result:
            fixture = ("import os; real_replace = os.replace; os.replace = lambda src,dst: os._exit(42) "
                       "if str(src).endswith('.pending-result') else real_replace(src,dst)\n") + fixture
        command = [sys.executable, "-c", fixture] if native_fixture else [sys.executable]
        return subprocess.run([*command,str(SCRIPT),repo,"feat/test",self.run_id,self.nonce,"1","1",
                               json.dumps(self.reply)],env=self.env,capture_output=True,text=True,timeout=15)

    def test_missing_native_companion_or_namespace_refuses_before_intent(self):
        result = self.call(native_fixture=False)
        self.assertNotEqual(result.returncode, 0)
        self.assertFalse((self.root/"relay-intents-v2").exists())

    def test_actual_fake_test_result_and_duplicate_block(self):
        r=self.call(); self.assertEqual(r.returncode,0,r.stderr)
        reply = json.loads(r.stdout)
        self.assertEqual(reply["tests"], "PASSED")
        self.assertEqual(reply["evidence"]["changedFiles"], 1)
        self.assertEqual(reply["evidence"]["testExit"], 0)
        self.assertRegex(reply["evidence"]["digest"], "^[0-9a-f]{64}$")
        stored = json.loads((self.root / "relay-results-v2" / (self.nonce + ".json")).read_text())
        self.assertEqual(stored, {"run": self.run_id, "task": 1, "attempt": 1,
                                  **{k: v for k, v in reply["evidence"].items() if k != "patch"}})
        self.assertEqual(reply["evidence"]["repository"], "demo/repo")
        self.assertEqual(reply["evidence"]["branch"], "feat/test")
        self.assertIn("+fixture change", reply["evidence"]["patch"])
        self.assertNotIn("patch", stored)
        self.assertNotEqual(self.call().returncode,0)

    def test_crashes_reuse_result_staging_without_replaying_intents(self):
        first = self.call()
        self.assertEqual(first.returncode, 0, first.stderr)
        results = self.root / "relay-results-v2"
        ledger = self.root / "relay-intents-v2"
        published = results / (self.nonce + ".json")
        original_result = published.read_bytes()
        pending = results / ".pending-result"
        crashed_nonces = []
        for _ in range(2):
            self.nonce = self.reply["nonce"] = nonce_v7()
            crashed_nonces.append(self.nonce)
            crashed = self.call(crash_during_result=True)
            self.assertEqual(crashed.returncode, 42, crashed.stderr)
            self.assertEqual(set(results.iterdir()), {published, pending})
            self.assertEqual(crashed.stdout, "")
            change = self.work / "approved.txt"
            before_retry = change.read_bytes()
            self.assertNotEqual(self.call().returncode, 0)
            self.assertEqual(change.read_bytes(), before_retry)

        self.nonce = self.reply["nonce"] = nonce_v7()
        recovered = self.call()
        self.assertEqual(recovered.returncode, 0, recovered.stderr)
        self.assertEqual(set(results.iterdir()), {published, results / (self.nonce + ".json")})
        self.assertEqual(published.read_bytes(), original_result)
        for nonce in crashed_nonces:
            self.assertEqual((ledger / (nonce + ".intent")).read_text(), self.run_id + "\n")

    def test_large_patch_is_not_truncated_and_identity_is_retained(self):
        self.codex.write_text(self.codex.read_text().replace("fixture change\\n", "x" * 1000 + "\\n"))
        result = self.call()
        self.assertEqual(result.returncode, 0, result.stderr)
        receipt = json.loads(result.stdout)["evidence"]
        self.assertEqual(receipt["patch"], "")
        self.assertEqual(receipt["changedFiles"], 1)
        self.assertRegex(receipt["digest"], "^[0-9a-f]{64}$")

    def test_hardlinked_changed_file_refused_before_dispatch(self):
        outside = self.home / "outside.txt"
        outside.write_text("fixture")
        os.link(outside, self.work / "approved.txt")
        self.assertNotEqual(self.call().returncode, 0)
        self.assertEqual(outside.read_text(), "fixture")
        self.assertFalse((self.root / "relay-intents-v2").exists())

    def test_workspace_hosted_codex_is_refused_before_dispatch(self):
        nested = self.work / "codex"
        nested.write_bytes(self.codex.read_bytes())
        nested.chmod(0o700)
        self.config["codex"] = str(nested)
        self.assertNotEqual(self.call().returncode, 0)
        self.assertFalse((self.root / "relay-intents-v2").exists())

    def test_wrong_push_origin_refuses_before_intent(self):
        subprocess.run(["git", "remote", "set-url", "--push", "origin", "https://github.com/wrong/repo.git"],
                       cwd=self.work, env=self.env, check=True)
        self.assertNotEqual(self.call().returncode, 0)
        self.assertFalse((self.root / "relay-intents-v2").exists())

    def test_failed_test_overrides_model_claim(self):
        self.config["test_argv"]=[sys.executable,"-c","raise SystemExit(1)"]
        self.reply["tests"]="PASSED"
        r=self.call(); self.assertEqual(r.returncode,0,r.stderr)
        self.assertEqual(json.loads(r.stdout)["tests"],"FAILED")
        self.assertEqual(json.loads(r.stdout)["evidence"]["testExit"], 1)
    def test_rejects_outside_scope_and_no_change(self):
        self.env["FIXTURE_CHANGE_PATH"] = "outside.txt"
        self.assertNotEqual(self.call().returncode, 0)
        (self.work / "outside.txt").unlink()
        self.nonce = self.reply["nonce"] = nonce_v7()
        self.env["FIXTURE_CHANGE_PATH"] = ""
        self.assertNotEqual(self.call().returncode, 0)
    def test_rejects_test_mutation_and_excludes_parent_environment(self):
        self.config["test_argv"] = [sys.executable, "-c",
                                   "import os,pathlib; assert 'FIXTURE_SECRET' not in os.environ; "
                                   "pathlib.Path('approved.txt').write_text('changed by test')"]
        self.env["FIXTURE_SECRET"] = "fixture"
        result = self.call()
        self.assertNotEqual(result.returncode, 0, result.stdout)
    def test_unknown_cli_blocks_before_intent(self):
        self.env["FIXTURE_CODEX_VERSION"]="codex-cli 99.0.0"
        self.assertNotEqual(self.call().returncode,0)
        self.assertFalse((self.root/"relay-intents-v2").exists())
    def test_old_cli_dispatched(self):
        self.env["FIXTURE_CODEX_VERSION"]="codex-cli 0.172.0-alpha.2"
        self.assertEqual(self.call().returncode,0)
    def test_wrong_scope_never_dispatches(self):
        self.assertNotEqual(self.call(repo="wrong/repo").returncode,0)
        self.assertFalse((self.root/"relay-intents-v2").exists())
    def test_wrong_nonce_blocks_result(self):
        self.reply["nonce"]=str(uuid.uuid4())
        self.assertNotEqual(self.call().returncode,0)
    def test_isolation_ack_required(self):
        self.config["ack_isolated_workspace"]=False
        self.assertNotEqual(self.call().returncode,0)

if __name__=="__main__":
    unittest.main()

