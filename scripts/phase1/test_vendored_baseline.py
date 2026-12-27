import subprocess
import tempfile
import unittest
from pathlib import Path
from vendored_baseline import tree_digest, verify


class VendoredBaselineTest(unittest.TestCase):
    def test_git_tree_digest_matches_git(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "sub").mkdir()
            (root / "sub" / "file").write_bytes(b"binary\0\xff")
            (root / "a.txt").write_text("alpha\n")
            (root / "sub.toml").write_text("other")
            (root / "run").write_text("#!/bin/sh\n")
            (root / "run").chmod(0o755)
            self.assertEqual(tree_digest(root), tree_digest(root))
            computed = tree_digest(root).hex()
            subprocess.run(["git", "init", "-q", tmp], check=True)
            subprocess.run(["git", "-C", tmp, "add", "."], check=True)
            expected = subprocess.check_output(["git", "-C", tmp, "write-tree"], text=True).strip()
            self.assertEqual(computed, expected)

    def test_windows_wrapper_checkout_line_endings(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "gradlew.bat").write_bytes(b"one\ntwo\n")
            expected = tree_digest(root).hex()
            (root / "gradlew.bat").write_bytes(b"one\r\ntwo\r\n")
            self.assertEqual(verify(root, expected), expected)

    def test_modified_content_and_mode_refused(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            p = root / "run"
            p.write_text("original")
            expected = tree_digest(root).hex()
            self.assertEqual(verify(root, expected), expected)
            p.chmod(0o755)
            with self.assertRaisesRegex(ValueError, "mismatch"):
                verify(root, expected)
            p.chmod(0o644)
            p.write_text("modified")
            with self.assertRaisesRegex(ValueError, "mismatch"):
                verify(root, expected)

    def test_symlink_and_unexpected_empty_folder_refused(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            p = root / "file"
            p.write_text("text")
            (root / "link").symlink_to(p)
            with self.assertRaisesRegex(ValueError, "Nonregular"):
                tree_digest(root)
            (root / "link").unlink()
            (root / "extra").mkdir()
            with self.assertRaisesRegex(ValueError, "empty"):
                tree_digest(root)
