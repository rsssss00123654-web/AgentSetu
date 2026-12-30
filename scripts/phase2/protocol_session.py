"""Offline App Server protocol boundary; no subprocess, network, auth or filesystem I/O.

A caller may exchange the returned JSON-RPC objects with a synthetic fixture only.
Live transport and durable reconciliation are separately gated.
"""
from enum import Enum
import json
from pathlib import PurePosixPath


class State(str, Enum):
    NEW = "NEW"
    INITIALIZING = "INITIALIZING"
    INITIALIZED = "INITIALIZED"
    STARTING_THREAD = "STARTING_THREAD"
    THREAD_READY = "THREAD_READY"
    SUBMITTING = "SUBMITTING"
    RUNNING = "RUNNING"
    INTERRUPTING = "INTERRUPTING"
    COMPLETED_REPORTED = "COMPLETED_REPORTED"
    FAILED = "FAILED"
    INTERRUPTED = "INTERRUPTED"
    BLOCKED = "BLOCKED"


class ProtocolSession:
    MAX_MESSAGE = 256_000
    MAX_ID = 128
    SYNTHETIC_PROMPT = "Respond with AGENTSETU_PROTOCOL_OK. Do not use tools or modify files."

    def __init__(self, cwd: str, clock, timeout=30, *, model=None, provider=None):
        path = PurePosixPath(cwd)
        if not path.is_absolute() or ".." in path.parts or str(path) != cwd or cwd == "/":
            raise ValueError("Require exact absolute disposable workspace path")
        if not 1 <= timeout <= 180:
            raise ValueError("Invalid timeout")
        self.cwd = cwd
        if (model is None) != (provider is None):
            raise ValueError("Model and provider must be explicit together")
        if model is not None and (not isinstance(model, str) or not 1 <= len(model) <= 128 or not model.isascii() or not all(c.isalnum() or c in "-._" for c in model) or provider != "openai_chatgpt_plan"):
            raise ValueError("Only an explicit plan provider and model are supported")
        self.model = model
        self.provider = provider
        self.clock = clock
        self.timeout = timeout
        self.state = State.NEW
        self.reason = ""
        self.thread_id = None
        self.turn_id = None
        self._next_id = 1
        self._pending = None
        self._deadline = None

    def _require(self, state):
        if self.state != state:
            raise RuntimeError("Action not permitted in current protocol state")

    def _request(self, method, params, state):
        if self._pending is not None:
            raise RuntimeError("Request already pending")
        rid = self._next_id
        self._next_id += 1
        self._pending = rid
        self.state = state
        self._deadline = self.clock() + self.timeout
        return {"id": rid, "method": method, "params": params}

    def initialize(self):
        self._require(State.NEW)
        return self._request("initialize", {"clientInfo": {
            "name": "agentsetu", "title": "AgentSetu", "version": "0.1.0-dev",
        }}, State.INITIALIZING)

    def start_thread(self):
        self._require(State.INITIALIZED)
        params = {
            "cwd": self.cwd, "sandbox": "read-only", "approvalPolicy": "never",
            "ephemeral": True,
        }
        if self.model is not None:
            params.update(model=self.model, modelProvider=self.provider)
        return self._request("thread/start", params, State.STARTING_THREAD)

    def submit(self):
        self._require(State.THREAD_READY)
        # Mark pending before returning the request. A dropped acknowledgement is ambiguous,
        # never retried by this object. Persistent intent is required before enabling live I/O.
        return self._request("turn/start", {
            "threadId": self.thread_id,
            "input": [{"type": "text", "text": self.SYNTHETIC_PROMPT}],
            "cwd": self.cwd, "approvalPolicy": "never",
            "sandboxPolicy": {"type": "readOnly", "networkAccess": False},
        }, State.SUBMITTING)

    def interrupt(self):
        self._require(State.RUNNING)
        return self._request("turn/interrupt", {
            "threadId": self.thread_id, "turnId": self.turn_id,
        }, State.INTERRUPTING)

    def _block(self, reason):
        self.state = State.BLOCKED
        self.reason = reason
        self._pending = None
        self._deadline = None

    def disconnected(self, *, deadline_expired=False):
        if self.state not in (State.COMPLETED_REPORTED, State.FAILED, State.INTERRUPTED, State.BLOCKED):
            reason = "Deadline reached" if deadline_expired else "Connection lost"
            if self.state == State.NEW:
                self._block(f"{reason} during transport startup; no request dispatched")
            else:
                self._block(f"{reason}; outcome may be unknown; no retry")

    def tick(self):
        if self._deadline is not None and self.clock() >= self._deadline:
            self._block("Deadline reached; outcome may be unknown; no retry")

    @classmethod
    def _valid_id(cls, value):
        return isinstance(value, str) and 0 < len(value) <= cls.MAX_ID and value.isascii() and all(c.isalnum() or c in "-_:" for c in value)

    @staticmethod
    def _unique_object(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError("Duplicate JSON key")
            result[key] = value
        return result

    @staticmethod
    def _reject_constant(_):
        raise ValueError("Non-JSON constant")

    def receive(self, line: str):
        """Receive one bounded JSON message. Returns only the initialized notification, if any."""
        self.tick()
        if self.state in (State.BLOCKED, State.COMPLETED_REPORTED, State.FAILED, State.INTERRUPTED):
            return None
        try:
            if not isinstance(line, str) or len(line.encode("utf-8")) > self.MAX_MESSAGE:
                raise ValueError("Message too large")
            msg = json.loads(line, object_pairs_hook=self._unique_object, parse_constant=self._reject_constant)
            if not isinstance(msg, dict):
                raise ValueError("Message not object")
            if "method" in msg:
                if not isinstance(msg["method"], str) or not msg["method"]:
                    raise ValueError("Invalid notification method")
                if "id" in msg:
                    self._block("Server requested input or approval; no approval sent")
                    return None
                return self._notification(msg)
            if type(msg.get("id")) is not int or msg["id"] != self._pending:
                self._block("Unexpected response identity")
                return None
            if "error" in msg:
                self._block("RPC failed; no automatic retry")
                return None
            result = msg.get("result")
            if not isinstance(result, dict):
                raise ValueError("Missing result")
            self._pending = None
            self._deadline = None
            if self.state == State.INITIALIZING:
                if not all(isinstance(result.get(k), str) and result[k] for k in (
                    "userAgent", "codexHome", "platformFamily", "platformOs")):
                    raise ValueError("Invalid initialization result")
                self.state = State.INITIALIZED
                return {"method": "initialized"}
            if self.state == State.STARTING_THREAD:
                thread = result["thread"]
                sandbox = result["sandbox"]
                if (result.get("cwd") != self.cwd or thread.get("cwd") != self.cwd
                    or result.get("approvalPolicy") != "never"
                    or (self.model is not None and (result.get("model") != self.model
                        or result.get("modelProvider") != self.provider or thread.get("modelProvider") != self.provider))
                    or sandbox.get("type") != "readOnly" or sandbox.get("networkAccess") is not False
                    or thread.get("ephemeral") is not True
                    or thread.get("status", {}).get("type") != "idle"
                    or not self._valid_id(thread.get("id"))):
                    self._block("Thread workspace or safety policy mismatch")
                    return None
                self.thread_id = thread["id"]
                self.state = State.THREAD_READY
            elif self.state == State.SUBMITTING:
                turn = result["turn"]
                if not self._valid_id(turn.get("id")) or turn.get("status") != "inProgress":
                    self._block("Turn receipt not confirmed")
                    return None
                self.turn_id = turn["id"]
                self.state = State.RUNNING
                self._deadline = self.clock() + self.timeout
            elif self.state == State.INTERRUPTING:
                # RPC ack is not confirmation of remote cancellation.
                self._deadline = self.clock() + self.timeout
            else:
                self._block("Unexpected response state")
        except (ValueError, TypeError, KeyError, AttributeError, RecursionError):
            self._block("Malformed protocol message")
        return None

    def _notification(self, msg):
        if msg["method"] != "turn/completed":
            # Logs/deltas are never acceptance evidence. No payload is stored.
            return None
        params = msg["params"]
        turn = params["turn"]
        if self.state not in (State.RUNNING, State.INTERRUPTING):
            self._block("Terminal event arrived without confirmed turn receipt")
            return None
        if params.get("threadId") != self.thread_id or turn.get("id") != self.turn_id:
            self._block("Terminal event identity mismatch")
            return None
        states = {"completed": State.COMPLETED_REPORTED, "failed": State.FAILED,
                  "interrupted": State.INTERRUPTED}
        if turn.get("status") not in states:
            self._block("Invalid terminal status")
            return None
        self.state = states[turn["status"]]
        self._pending = None
        self._deadline = None
        # Even completed means protocol-reported only, not verified source/tests.
        return None

    def summary(self):
        """Safe diagnostic summary: no prompts, output, paths, auth, or raw IDs."""
        return {"state": self.state.value, "reason": self.reason,
                "thread_bound": self.thread_id is not None,
                "turn_bound": self.turn_id is not None,
                "evidence": "protocol_fixture_only", "accepted_checkpoint": False}
