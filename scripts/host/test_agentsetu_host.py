import json
from pathlib import Path
import subprocess
import tempfile
import threading
import time
import unittest
import uuid
from agentsetu_host import Host, bounded_command, json_object, make_handler
from http.server import ThreadingHTTPServer
from http.client import HTTPConnection
import sys

class HostTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.work = self.root / "work"; self.work.mkdir()
        self.home = self.root / "login" / ".codex"; self.home.mkdir(parents=True)
        self.cli = self.root / "codex"; self.cli.write_text("#!/bin/sh\nexit 1\n"); self.cli.chmod(0o700)
        self.git("init","-b","feat/test")
        self.git("config","user.name","Fixture")
        self.git("config","user.email","fixture@example.invalid")
        (self.work / "main.txt").write_text("original")
        self.git("add","main.txt"); self.git("commit","-m","initial")
        self.git("remote","add","origin","https://github.com/owner/repo.git")
        self.test_runner = self.root / "fixture-test"; self.test_runner.write_text("#!/bin/sh\nexit 1\n"); self.test_runner.chmod(0o700)
        self.state = self.root / "state"
        self.invocations = 0
        self.pushes = 0
        self.test_exit = 0
        self.block = False
        self.host = self.create_host()
    def git(self,*args):
        return subprocess.check_output(["git","-C",str(self.work),*args],stderr=subprocess.DEVNULL)
    def create_host(self):
        return Host(self.work,"owner/repo","feat/test",self.cli,self.home,"fixture",self.state,
                    [str(self.test_runner)],allow_push=True,runner=self.run_fake)
    def run_fake(self,args,cwd,env,timeout,stop=lambda:False,stdin=None):
        if args[0] == str(self.cli):
            if args[1] == "--version":
                return 0,b"codex-cli 0.172.0-alpha.2\n"
            self.invocations += 1
            self.assertIn("--sandbox",args)
            self.assertIn("workspace-write",args)
            self.assertIn('approval_policy="never"',args)
            self.assertIn(b"Task:",stdin)
            self.assertNotIn("AGENTSETU_HOST_TOKEN",env)
            if self.block:
                while not stop():
                    time.sleep(.01)
                raise InterruptedError()
            (self.work / "main.txt").write_text("changed")
            (self.work / "new.txt").write_text("new")
            return 0,b'{"type":"turn.completed"}\n'
        if args[0] == str(self.test_runner):
            return self.test_exit,b""
        if "push" in args:
            self.pushes += 1
            self.assertEqual(args[-1],"HEAD:refs/heads/feat/test")
            return 0,b"fixture only"
        return bounded_command(args,cwd,env,timeout,stop,stdin)
    def submit(self,goal="Implement fixture"):
        return {"id":str(uuid.uuid4()),"repository":"owner/repo","branch":"feat/test","goal":goal}
    def finish(self):
        self.host.thread.join(timeout=10)
        self.assertFalse(self.host.thread.is_alive())
        return self.host.status()
    def tearDown(self):
        self.host.close()
        self.temp.cleanup()
    def test_run_duplicate_and_publish(self):
        request=self.submit()
        self.host.submit(request)
        self.host.submit(request)
        row=self.finish()
        self.assertEqual(self.invocations,1)
        self.assertEqual(row["state"],"READY_FOR_REVIEW")
        self.assertEqual(row["paths"],["main.txt","new.txt"])
        review=self.host.review({"id":row["id"],"digest":row["digest"]})
        self.assertIn("+changed",review["patch"]); self.assertIn("+new",review["patch"])
        self.assertFalse(review["truncated"])
        with self.assertRaises(ValueError):
            self.host.publish({"id":row["id"],"digest":row["digest"],"approved":False})
        self.assertEqual(self.pushes,0)
        self.host.publish({"id":row["id"],"digest":row["digest"],"approved":True})
        row=self.finish()
        self.assertEqual(row["state"],"PUSHED")
        self.assertEqual(self.pushes,1)
        self.assertEqual(self.git("status","--porcelain"),b"")
        with self.assertRaises(ValueError):
            self.host.publish({"id":row["id"],"digest":row["digest"],"approved":True})
    def test_wrong_scope_dirty_and_duplicate_conflict(self):
        request=self.submit(); request["branch"]="main"
        with self.assertRaises(ValueError): self.host.submit(request)
        request=self.submit()
        (self.work/"extra").write_text("dirty")
        with self.assertRaises(ValueError): self.host.submit(request)
        (self.work/"extra").unlink()
        self.host.submit(request); self.finish()
        with self.assertRaises(ValueError): self.host.submit({**request,"goal":"different"})
        self.assertEqual(self.invocations,1)
    def test_test_failure_blocks_push_and_one_correction(self):
        self.test_exit=1
        self.host.submit(self.submit()); row=self.finish()
        self.assertEqual(row["state"],"FAILED")
        with self.assertRaises(ValueError): self.host.publish({"id":row["id"],"digest":row["digest"],"approved":True})
        self.test_exit=0
        correction={**self.submit("correct"),"previousId":row["id"],"digest":row["digest"]}
        self.host.submit(correction,correction=True); row=self.finish()
        self.assertEqual(row["state"],"READY_FOR_REVIEW"); self.assertEqual(row["attempt"],2)
        with self.assertRaises(ValueError): self.host.submit({**self.submit(),"previousId":row["id"],"digest":row["digest"]},correction=True)
    def test_changed_evidence_blocks_push(self):
        self.host.submit(self.submit()); row=self.finish()
        (self.work/"new.txt").write_text("tampered")
        with self.assertRaises(ValueError): self.host.publish({"id":row["id"],"digest":row["digest"],"approved":True})
        self.assertEqual(self.pushes,0)
    def test_stop_is_durable_and_never_resends(self):
        self.block=True
        request=self.submit(); self.host.submit(request)
        self.host.request_stop(request["id"])
        row=self.finish()
        self.assertEqual(row["state"],"STOPPED")
        self.host.submit(request)
        with self.assertRaises(ValueError): self.host.submit(self.submit())
    def test_unknown_restart_blocks(self):
        # Simulate a durable intent after host process death, no process actually launched.
        row={"id":str(uuid.uuid4()),"state":"RUNNING"}
        self.host.update(row)
        self.host.close()
        self.host=self.create_host()
        self.assertEqual(self.host.status()["state"],"UNKNOWN")
        with self.assertRaises(ValueError): self.host.submit(self.submit())
    def test_origin_mismatch(self):
        self.git("remote","set-url","origin","https://github.com/other/repo.git")
        with self.assertRaises(ValueError): self.host.submit(self.submit())
    def test_http_handler_auth_and_scope(self):
        bearer="fixture-only-not-a-real-secret"
        with ThreadingHTTPServer(("127.0.0.1",0),make_handler(self.host,bearer)) as server:
            thread=threading.Thread(target=server.serve_forever,daemon=True); thread.start()
            def call(method,path,body=None,authorized=True):
                con=HTTPConnection("127.0.0.1",server.server_port,timeout=3)
                try:
                    headers={"Content-Type":"application/json"}
                    if authorized: headers["Authorization"]="Bearer "+bearer
                    con.request(method,path,body=json.dumps(body) if body is not None else None,headers=headers)
                    res=con.getresponse()
                    return res.status,json.loads(res.read())
                finally: con.close()
            try:
                self.assertEqual(call("GET","/v1/status",authorized=False)[0],401)
                code,data=call("GET","/v1/status")
                self.assertEqual(code,200); self.assertEqual(data["scope"]["branch"],"feat/test")
                self.assertEqual(call("POST","/v1/task",{"goal":"not scoped"})[0],409)
                self.assertEqual(call("GET","/v1/arbitrary")[0],404)
                req=self.submit()
                self.assertEqual(call("POST","/v1/task",req)[0],200)
                row=self.finish()
                self.assertEqual(call("POST","/v1/review",{"id":row["id"],"digest":row["digest"]})[0],200)
            finally:
                server.shutdown(); thread.join()
    def test_json_and_command_bounds(self):
        with self.assertRaises(ValueError): json_object('{"id":1,"id":2}')
        with self.assertRaises(ValueError):
            bounded_command([sys.executable,"-c","print('x'*100)"],self.work,{},10,output_limit=5)
        with self.assertRaises(InterruptedError):
            bounded_command([sys.executable,"-c","import time;time.sleep(10)"],self.work,{},10,stop=lambda:True)

if __name__ == "__main__": unittest.main()
