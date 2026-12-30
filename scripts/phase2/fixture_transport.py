"""Bounded stdio transport for a fixed synthetic child ONLY, not a live host adapter."""
import json
import os
from pathlib import Path
import selectors
import subprocess
import sys
import time
from contextlib import contextmanager

from protocol_session import ProtocolSession

SCENARIOS = frozenset(("completed", "failed", "interrupt", "disconnect", "oversize",
                       "truncated", "timeout", "startup-timeout", "approval", "mismatch"))


@contextmanager
def fixture_transport(scenario):
    if scenario not in SCENARIOS:
        raise ValueError("Unknown fixture")
    child = Path(__file__).resolve().with_name("fixture_server.py")
    # Python isolated mode, fixed script, no inherited account credentials, no shell.
    process = subprocess.Popen([sys.executable, "-I", str(child), scenario],
                               cwd=child.parent, env={"LANG": "C.UTF-8"},
                               stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    transport = FixtureTransport(process)
    try:
        yield transport
    finally:
        transport.close()


class FixtureTransport:
    def __init__(self, process):
        self.process = process
        self.buffer = bytearray()
        os.set_blocking(process.stdout.fileno(), False)
        os.set_blocking(process.stdin.fileno(), False)

    def wait_ready(self, deadline):
        if self.receive(deadline) != "AGENTSETU_FIXTURE_READY":
            raise ValueError("Unexpected fixture startup marker")

    @staticmethod
    def _wait(fd, event, deadline):
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            raise TimeoutError("Fixture I/O deadline")
        with selectors.DefaultSelector() as selector:
            selector.register(fd, event)
            if not selector.select(remaining):
                raise TimeoutError("Fixture I/O deadline")

    def send(self, value, deadline):
        data = json.dumps(value, allow_nan=False, separators=(",", ":")).encode() + b"\n"
        if len(data) > ProtocolSession.MAX_MESSAGE:
            raise ValueError("Fixture request too large")
        fd = self.process.stdin.fileno()
        while data:
            self._wait(fd, selectors.EVENT_WRITE, deadline)
            try:
                n = os.write(fd, data)
            except BlockingIOError:
                continue
            if n <= 0:
                raise OSError("Fixture write failed")
            data = data[n:]

    def receive(self, deadline):
        fd = self.process.stdout.fileno()
        while True:
            pos = self.buffer.find(b"\n")
            if pos >= 0:
                if pos > ProtocolSession.MAX_MESSAGE:
                    raise ValueError("Fixture message too large")
                result = bytes(self.buffer[:pos])
                del self.buffer[:pos+1]
                return result.decode("utf-8", errors="strict")
            if len(self.buffer) > ProtocolSession.MAX_MESSAGE:
                raise ValueError("Fixture message too large")
            self._wait(fd, selectors.EVENT_READ, deadline)
            try:
                chunk = os.read(fd, 8192)
            except BlockingIOError:
                continue
            if not chunk:
                raise EOFError("Fixture closed or truncated")
            self.buffer.extend(chunk)

    def close(self):
        self.process.stdin.close()
        self.process.stdout.close()
        if self.process.poll() is None:
            self.process.terminate()
            try:
                self.process.wait(timeout=1)
            except subprocess.TimeoutExpired:
                self.process.kill()
                self.process.wait(timeout=1)
        else:
            self.process.wait()
