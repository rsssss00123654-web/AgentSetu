import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from contract import apply_candidate, validate_candidate, validate_review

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
