import os
from pathlib import Path
import tempfile
import subprocess
import unittest
from scoped_writes import FILE_RIGHTS, DIR_RIGHTS, abi, preflight, validated_roots, wrapped_command


class ScopedWritesTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name).resolve()
        self.workspace = self.root / "workspace"
        self.workspace.mkdir()
        (self.workspace / "file").write_text("original")
        (self.workspace / "dir").mkdir()

    def test_exact_file_and_directory_have_distinct_rights(self):
        self.assertEqual(validated_roots(self.workspace, ["file", "dir"]),
                         [(self.workspace / "file", FILE_RIGHTS), (self.workspace / "dir", DIR_RIGHTS)])
        for scope in ("missing", "../workspace/file", ".", "/etc", ".git"):
            with self.subTest(scope=scope), self.assertRaises((ValueError, OSError)):
                validated_roots(self.workspace, [scope])

    def test_hardlinks_and_symlink_descendants_refused(self):
        outside = self.root / "outside"
        outside.write_text("fixture")
        os.link(outside, self.workspace / "dir" / "hardlink")
        with self.assertRaises(ValueError):
            validated_roots(self.workspace, ["dir"])
        (self.workspace / "dir" / "hardlink").unlink()
        (self.workspace / "dir" / "symlink").symlink_to(outside)
        with self.assertRaises(ValueError):
            validated_roots(self.workspace, ["dir"])
        (self.workspace / "link").symlink_to(self.workspace / "file")
        with self.assertRaises(ValueError):
            validated_roots(self.workspace, ["link"])

    def test_wrapper_uses_exact_arguments_without_shell(self):
        parts = wrapped_command(self.workspace, ["file"], [self.root / "runtime"], ["/bin/true", "arg with spaces"])
        self.assertEqual(parts[parts.index("--") + 1:], ["/bin/true", "arg with spaces"])
        self.assertEqual(parts[parts.index("--allow") + 1], "file")

    def test_native_landlock_probe_when_kernel_supports_it(self):
        if os.environ.get("AGENTSETU_ISOLATED_CANDIDATE") == "1":
            # The independently verified outer runner intentionally disables
            # nested user namespaces. Exercise fail-closed behavior here; the
            # separate host native job still must pass real positive effects.
            probe = subprocess.run(["unshare", "--user", "--", "true"],
                                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=5)
            self.assertNotEqual(probe.returncode, 0)
            with self.assertRaises(ValueError):
                preflight(self.root)
            return
        try:
            version = abi()
        except (OSError, ValueError) as exc:
            self.skipTest(f"Landlock unavailable on fixture host: {exc}")
        if version < 3:
            self.skipTest("Landlock ABI below 3")
        try:
            preflight(self.root, fixture_diagnostics=True)
        except ValueError as error:
            # Ubuntu hosted runners can deny unprivileged UID mappings; that is
            # not a positive isolation test. CI separately requires a positive
            # disposable privileged-launch probe. Production never uses sudo.
            if (os.environ.get("AGENTSETU_HOST_CI") == "1" and
                "bwrap: setting up uid map: Permission denied" in str(error)):
                with self.assertRaises(ValueError):
                    preflight(self.root)
                self.skipTest("Unprivileged UID map denied; positive launcher probe is mandatory in CI")
            raise


if __name__ == "__main__":
    unittest.main()
