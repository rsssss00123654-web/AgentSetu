#!/usr/bin/env python3
"""Disposable Codex stdio protocol probe. Default: offline, no inference.
--live: uses the user's installed, authorized Codex CLI, exactly one synthetic task.
No authentication files are opened by this script and raw protocol payloads are not logged.
"""
import argparse
import json
import os
from pathlib import Path
import queue
import subprocess
import tempfile
import threading
import time

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--live', action='store_true', help='Use your authorized Codex account for one synthetic task')
    args = parser.parse_args()
    with tempfile.TemporaryDirectory(prefix='agentsetu-probe-') as root:
        workspace = Path(root)/'workspace'
        workspace.mkdir()
        subprocess.run(['git','init','-q',str(workspace)],check=True)
        env = os.environ.copy() if args.live else {
            'PATH': os.environ['PATH'], 'HOME': root, 'CODEX_HOME': str(Path(root)/'codex-home'), 'LANG': 'C.UTF-8'}
        if not args.live:
            Path(env['CODEX_HOME']).mkdir()
        # No external prompt or existing repository. Explicit sandbox; never approve escalation.
        cmd = ['codex','app-server','--listen','stdio://']
        p = subprocess.Popen(cmd, cwd=workspace, env=env, stdin=subprocess.PIPE,
                             stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True, bufsize=1)
        messages = queue.Queue()
        def reader():
            for line in p.stdout:
                try: messages.put(json.loads(line))
                except json.JSONDecodeError: continue
            messages.put(None)
        threading.Thread(target=reader, daemon=True).start()
        def send(message):
            p.stdin.write(json.dumps(message)+'\n'); p.stdin.flush()
        def get(deadline):
            left = deadline-time.monotonic()
            if left <= 0: raise TimeoutError('protocol timeout')
            obj = messages.get(timeout=left)
            if obj is None: raise RuntimeError('app-server stopped before expected event')
            # Reject any server request (approval, additional information, etc.) by aborting,
            # rather than granting scope or logging potentially sensitive contents.
            if 'method' in obj and 'id' in obj:
                raise RuntimeError('server requested approval/input; stopped without approving')
            return obj
        def call(id_, method, params, timeout=30):
            send({'id': id_, 'method':method, 'params':params})
            deadline=time.monotonic()+timeout
            while True:
                obj=get(deadline)
                if obj.get('id')==id_:
                    if 'error' in obj:
                        error=obj['error']
                        detail='' if args.live else ': '+str(error.get('message',''))[:300].replace(root,'<temporary-directory>')
                        raise RuntimeError(method+' returned RPC error '+str(error.get('code','unknown'))+detail)
                    return obj['result']
        try:
            version=subprocess.run(['codex','--version'],env=env,capture_output=True,text=True,check=True).stdout.strip()
            print('version='+version)
            call(1,'initialize',{'clientInfo':{'name':'agentsetu','title':'AgentSetu','version':'0.0.0'}})
            send({'method':'initialized'})
            print('initialize=PASS')
            result=call(2,'thread/start',{'cwd':str(workspace),'sandbox':'workspace-write' if args.live else 'read-only',
                                          'approvalPolicy':'on-request','ephemeral':True})
            tid=result['thread']['id']
            print('thread_start=PASS')
            if not args.live:
                print('inference=NOT_RUN (offline)')
                return
            turn_result=call(3,'turn/start',{'threadId':tid,'input':[{'type':'text','text':
                'In this disposable repository create only smoke.txt containing exactly AGENTSETU_OK followed by a newline. Do not use network, access other paths, commit, push, or run unrelated commands.'}]})
            turn_id=turn_result['turn']['id']
            deadline=time.monotonic()+180
            while True:
                obj=get(deadline)
                if obj.get('method')=='turn/completed':
                    params=obj.get('params',{})
                    turn=params.get('turn',{})
                    if params.get('threadId')==tid and turn.get('id')==turn_id:
                        status=turn.get('status')
                        print('turn_status='+str(status))
                        if status!='completed':raise RuntimeError('turn not completed')
                        break
            file=workspace/'smoke.txt'
            if file.is_symlink() or not file.is_file() or file.read_bytes()!=b'AGENTSETU_OK\n':
                raise RuntimeError('expected file and exact content not verified')
            changes=subprocess.check_output(['git','-C',str(workspace),'status','--porcelain','--untracked-files=all'],text=True)
            if changes.strip()!='?? smoke.txt':raise RuntimeError('unexpected repository changes')
            print('file_evidence=PASS')
            print('live_coding_smoke=PASS')
        finally:
            if p.poll() is None:p.terminate()
            try:p.wait(timeout=5)
            except subprocess.TimeoutExpired:p.kill();p.wait()

if __name__=='__main__':
    try:
        main()
    except (RuntimeError, TimeoutError, queue.Empty, OSError, KeyError) as exc:
        print('probe=FAIL: '+str(exc))
        raise SystemExit(1)
