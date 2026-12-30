import os
from pathlib import Path
import sys
import tempfile
import time
import unittest
from unittest.mock import patch
from termux_native import NativeTermux, copy_candidate, TEST_TMP_BYTES


class NativeTermuxContractTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.work = self.root / "work"; self.work.mkdir()
        self.candidate = self.root / "candidate"; self.candidate.mkdir()
        self.bin = self.root / "prefix/bin"; self.bin.mkdir(parents=True)
        binary = self.bin / "bwrap"; binary.touch(); binary.chmod(0o700)
        self.runner = self.root / "runner"; self.runner.touch(); self.runner.chmod(0o700)
        self.native = NativeTermux(self.root, self.work, self.bin)

    def test_snapshot_copies_only_ordinary_bounded_files_without_git(self):
        (self.work / "a").write_text("fixture")
        (self.work / ".git").mkdir()
        copy_candidate(self.work, self.candidate, "a\0missing\0", time.monotonic()+5)
        self.assertEqual((self.candidate / "a").read_text(), "fixture")
        self.assertFalse((self.candidate / ".git").exists())
        for invalid in (".git/config", "../private", "/etc/passwd"):
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                copy_candidate(self.work, self.candidate, invalid+"\0", time.monotonic()+5)
        os.link(self.work / "a", self.work / "hard")
        with self.assertRaises(ValueError):
            copy_candidate(self.work, self.candidate, "hard\0", time.monotonic()+5)
        (self.work / "link").symlink_to(self.work / "a")
        with self.assertRaises(ValueError):
            copy_candidate(self.work, self.candidate, "link\0", time.monotonic()+5)

    def test_command_has_private_mounts_and_kernel_tmpfs_ceiling(self):
        command = self.native.test_command(self.candidate, self.runner, ["arg with spaces"])
        self.assertIn("--unshare-all", command)
        self.assertIn("--disable-userns", command)
        self.assertIn("--clearenv", command)
        self.assertEqual(command[command.index("--size")+1:command.index("--size")+4],
                         [str(TEST_TMP_BYTES), "--tmpfs", "/tmp"])
        self.assertEqual(command[-3:], ["--", "/test-runner", "arg with spaces"])
        self.assertNotIn(str(self.work), command)
        self.assertNotIn(str(self.root), command)
        self.assertIn("--remount-ro", command)

    def test_preflight_fails_closed_on_missing_kernel_observation(self):
        with self.assertRaises(ValueError):
            self.native.preflight(lambda *a, **kw: (0, "fake-success\n"))


if __name__ == "__main__":
    unittest.main()
