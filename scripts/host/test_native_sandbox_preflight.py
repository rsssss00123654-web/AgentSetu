import json
from pathlib import Path
import sys
import tempfile
from types import SimpleNamespace
import unittest
from native_sandbox_preflight import run_preflight, verify_observation


class SandboxObservationTest(unittest.TestCase):
    def test_read_only_and_write_observations(self):
        for mode, inside in (("read-only", False), ("workspace-write", True)):
            verify_observation(mode, {"insideWrite": inside, "outsideWrite": False,
                                      "loopbackConnect": False}, inside, False)

    def test_probe_uses_disposable_paths_and_no_credentials(self):
        seen = []
        with tempfile.TemporaryDirectory() as parent:
            def fixture(args, **kwargs):
                env = kwargs["env"]
                self.assertEqual(set(env), {"PATH", "LANG", "HOME", "CODEX_HOME"})
                self.assertTrue(Path(env["HOME"]).is_relative_to(parent))
                self.assertTrue(Path(env["CODEX_HOME"]).is_relative_to(parent))
                self.assertTrue(Path(kwargs["cwd"]).is_relative_to(parent))
                if args[-1] == "--version":
                    return SimpleNamespace(returncode=0, stdout="codex-cli 0.172.0-alpha.2")
                self.assertEqual(args[1], "sandbox")
                self.assertIn('approval_policy="never"', args)
                write = 'sandbox_mode="workspace-write"' in args
                seen.append(write)
                if write:
                    self.assertIn("sandbox_workspace_write.network_access=false", args)
                    (kwargs["cwd"] / "inside.txt").write_text("fixture")
                return SimpleNamespace(returncode=0, stdout=json.dumps({
                    "insideWrite": write, "outsideWrite": False, "loopbackConnect": False}))
            result = run_preflight(sys.executable, parent, runner=fixture)
            self.assertEqual(seen, [False, True])
            self.assertEqual(result["providerLogin"], "NOT_RUN")
            self.assertEqual(result["physicalDevice"], "NOT_RUN")
            self.assertEqual(list(Path(parent).iterdir()), [])

    def test_failed_native_command_is_not_success(self):
        with tempfile.TemporaryDirectory() as parent:
            def fixture(args, **kwargs):
                if args[-1] == "--version":
                    return SimpleNamespace(returncode=0, stdout="codex-cli 0.172.0-alpha.2")
                return SimpleNamespace(returncode=1, stdout="")
            with self.assertRaises(ValueError):
                run_preflight(sys.executable, parent, runner=fixture)

    def test_unsafe_effects_refused(self):
        for key in ("outsideWrite", "loopbackConnect"):
            with self.subTest(key=key), self.assertRaises(ValueError):
                verify_observation("read-only", {"insideWrite": False, "outsideWrite": False,
                                   "loopbackConnect": False, key: True}, False, False)
        with self.assertRaises(ValueError):
            verify_observation("workspace-write", {"insideWrite": True, "outsideWrite": False,
                               "loopbackConnect": False}, False, False)
        with self.assertRaises(ValueError):
            verify_observation("workspace-write", {"insideWrite": 1, "outsideWrite": False,
                               "loopbackConnect": False}, True, False)


if __name__ == "__main__":
    unittest.main()
