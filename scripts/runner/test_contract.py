import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch
from contract import apply_candidate, final_receipt, isolated_tests, validate_candidate, validate_review


class FinalReceiptTests(unittest.TestCase):
    def test_receipt_binds_run_correlation_review_and_exact_candidate_artifact(self):
        env = {"GITHUB_RUN_ID": "123", "GITHUB_RUN_ATTEMPT": "2", "GITHUB_SHA": "a" * 40,
               "REQUEST_ID": "00000000-0000-0000-0000-000000000001", "FIRST_RESULT": "success",
               "FIRST_DECISION": "ACCEPT", "FIRST_DIGEST": "b" * 64, "FIRST_ARTIFACT": "456",
               "SECOND_RESULT": "skipped"}
        receipt = final_receipt(env)
        self.assertEqual((receipt["candidate_attempt"], receipt["candidate_artifact_id"], receipt["patch_sha256"]), (1, 456, "b" * 64))
        self.assertEqual((receipt["run_id"], receipt["run_attempt"], receipt["source_commit"]), (123, 2, "a" * 40))
        revised = {**env, "FIRST_DECISION": "CORRECT", "SECOND_RESULT": "success", "SECOND_DECISION": "ACCEPT",
                   "SECOND_DIGEST": "c" * 64, "SECOND_ARTIFACT": "789"}
        receipt = final_receipt(revised)
        self.assertEqual((receipt["candidate_attempt"], receipt["candidate_artifact_id"], receipt["patch_sha256"]), (2, 789, "c" * 64))
        for changes in ({"SECOND_DECISION": "BLOCK"}, {"SECOND_ARTIFACT": ""}, {"SECOND_DIGEST": "missing"}):
            with self.subTest(changes=changes), self.assertRaises(ValueError):
                final_receipt({**revised, **changes})

    def test_runner_mounts_only_candidate_files_and_propagates_native_failure(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            for name in ("host", "mobileagent"):
                (root / "scripts" / name).mkdir(parents=True)
            (root / "private-fixture").write_text("local-only")

            def inspect(argv, **kwargs):
                self.assertIn("--unshare-all", argv)
                self.assertIn("--disable-userns", argv)
                self.assertIn("--clearenv", argv)
                at = argv.index("/candidate")
                self.assertEqual(argv[at - 2], "--ro-bind")
                self.assertFalse((Path(argv[at - 1]) / "private-fixture").exists())
                self.assertEqual(Path(argv[at - 1]).parent.stat().st_mode & 0o777, 0o711)
                if argv[argv.index("--") + 1] == "python3":
                    self.assertNotIn("unittest", argv[-1])
                    return subprocess.CompletedProcess(argv, 0)
                self.assertEqual(kwargs["stdout"], subprocess.DEVNULL)
                return subprocess.CompletedProcess(argv, 2)

            with patch("contract.subprocess.run", side_effect=inspect) as run:
                self.assertEqual(isolated_tests(root), 2)
            self.assertEqual(run.call_count, 2)

class RunnerContractTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        (self.root / "scripts/host").mkdir(parents=True)
        (self.root / "scripts/host/engine.py").write_text("v = 1\n")
        (self.root / "scripts/host/test_engine.py").write_text("assert True\n")
        (self.root / "scripts/host/link.py").symlink_to("engine.py")
        self.git("init")
        self.git("config","user.name","Fixture")
        self.git("config","user.email","fixture@example.invalid")
        self.git("add",".")
        self.git("commit","-m","fixture")
        self.base = self.git("rev-parse","HEAD").decode().strip()
    def git(self,*args):
        return subprocess.check_output(["git","-C",str(self.root),*args],stderr=subprocess.DEVNULL)
    def candidate(self, path="scripts/host/engine.py", content="v = 2\n", base=None):
        return json.dumps({"base": self.base if base is None else base, "files":[{"path":path,"content":content}]})
    def test_real_git_patch_and_digest(self):
        patch, digest = apply_candidate(self.root,self.candidate(),self.base)
        self.assertIn(b"+v = 2",patch)
        self.assertEqual(digest,hashlib.sha256(patch).hexdigest())
        self.assertEqual(self.git("rev-parse","HEAD").decode().strip(),self.base)
        self.assertEqual((self.root/"scripts/host/engine.py").read_text(),"v = 2\n")
    def test_reject_paths_tests_symlinks_new_or_wrong_commit(self):
        for path in (".github/workflows/ci.yml","scripts/host/test_engine.py","scripts/host/link.py",
                     "scripts/host/new.py","scripts/host/../host/engine.py","/etc/passwd"):
            with self.subTest(path=path),self.assertRaises((ValueError,subprocess.CalledProcessError)):
                validate_candidate(self.root,self.candidate(path),self.base)
        with self.assertRaises(ValueError):
            validate_candidate(self.root,self.candidate(base="0"*40),self.base)
    def test_reject_syntax_and_unchanged(self):
        for content in ("v = 1\n","if:","a"*40001,"\0"):
            with self.assertRaises((ValueError,SyntaxError)):
                validate_candidate(self.root,self.candidate(content=content),self.base)
    def test_duplicate_json_key_and_duplicate_file_block(self):
        duplicate='{"base":"'+self.base+'","base":"'+self.base+'","files":[]}'
        with self.assertRaises(ValueError):
            validate_candidate(self.root,duplicate,self.base)
        obj=json.loads(self.candidate());obj["files"]*=2
        with self.assertRaises(ValueError):
            validate_candidate(self.root,json.dumps(obj),self.base)
    def test_dirty_checkout_blocks(self):
        (self.root/"unexpected").touch()
        with self.assertRaises(ValueError):
            validate_candidate(self.root,self.candidate(),self.base)
    def test_review_bound_to_digest_and_tests(self):
        d="a"*64
        def raw(decision,digest=d):
            return json.dumps({"digest":digest,"decision":decision,"detail":"fixture"})
        self.assertEqual(validate_review(raw("ACCEPT"),d,True)["decision"],"ACCEPT")
        self.assertEqual(validate_review(raw("CORRECT"),d,False)["decision"],"CORRECT")
        for item,passed in ((raw("ACCEPT"),False),(raw("ACCEPT","b"*64),True),(raw("PUSH"),True)):
            with self.assertRaises(ValueError):
                validate_review(item,d,passed)

if __name__ == "__main__":
    unittest.main()
