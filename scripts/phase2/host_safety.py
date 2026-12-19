"""Fail-closed safety boundary for the one-turn read-only probe.

No permission grants, arbitrary commands, automatic retries or paid fallback.
The real host integration still requires owner-authorized verification.
"""
import json
import time
from protocol_session import ProtocolSession, State

TERMINAL = (State.BLOCKED, State.COMPLETED_REPORTED, State.FAILED, State.INTERRUPTED)
USAGE_METHOD = "thread/tokenUsage/updated"
CANCEL_METHODS = frozenset(("item/commandExecution/requestApproval", "item/fileChange/requestApproval"))


def parse_message(line):
    if not isinstance(line, str) or len(line.encode("utf-8")) > ProtocolSession.MAX_MESSAGE:
        raise ValueError("Invalid message size")
    obj = json.loads(line, object_pairs_hook=ProtocolSession._unique_object,
                     parse_constant=ProtocolSession._reject_constant)
    if not isinstance(obj, dict):
        raise ValueError("Invalid message envelope")
    if "method" in obj and (not isinstance(obj["method"], str) or not obj["method"]):
        raise ValueError("Invalid method")
    return obj


def validate_outbound(session, msg):
    """Exact RPC allowlist, tied to the state and identity. No generic execution channel."""
    if not isinstance(msg, dict):
        raise ValueError("RPC refused")
    method = msg.get("method")
    if method == "initialized":
        allowed = session.state == State.INITIALIZED and msg == {"method": "initialized"}
    else:
        state_params = {
            "initialize": (State.INITIALIZING, {"clientInfo": {
                "name": "agentsetu", "title": "AgentSetu", "version": "0.1.0-dev"}}),
            "thread/start": (State.STARTING_THREAD, {"cwd": session.cwd, "sandbox": "read-only",
                "approvalPolicy": "never", "ephemeral": True, "model": session.model, "modelProvider": session.provider}),
            "turn/start": (State.SUBMITTING, {"threadId": session.thread_id,
                "input": [{"type": "text", "text": session.SYNTHETIC_PROMPT}],
                "cwd": session.cwd, "approvalPolicy": "never",
                "sandboxPolicy": {"type": "readOnly", "networkAccess": False}}),
            "turn/interrupt": (State.INTERRUPTING, {"threadId": session.thread_id, "turnId": session.turn_id}),
        }
        expected = state_params.get(method) if isinstance(method, str) else None
        allowed = (expected is not None and session.state == expected[0]
                   and type(msg.get("id")) is int and msg["id"] == session._pending
                   and msg == {"id": session._pending, "method": method, "params": expected[1]})
        if method == "turn/start" and allowed:
            allowed = msg["params"]["sandboxPolicy"]["networkAccess"] is False
    if not allowed:
        raise PermissionError("Outgoing RPC outside read-only allowlist")


def native_cancel_response(session, msg):
    """Only schema-known, identity-bound command/file requests may get a cancel response.

    Other server requests (including auth, input, MCP, permission expansion) get no
    reply; caller blocks and closes transport. Never emit accept/acceptForSession.
    """
    if session.state not in (State.RUNNING, State.INTERRUPTING):
        return None
    if msg.get("method") not in CANCEL_METHODS:
        return None
    rid = msg.get("id")
    if not (type(rid) is int and 0 <= rid <= 2**53-1 or ProtocolSession._valid_id(rid)):
        return None
    p = msg.get("params")
    if not isinstance(p, dict) or not session.thread_id or not session.turn_id:
        return None
    if p.get("threadId") != session.thread_id or p.get("turnId") != session.turn_id:
        return None
    if not ProtocolSession._valid_id(p.get("itemId")):
        return None
    return {"id": rid, "result": {"decision": "cancel"}}


def usage_total(session, msg):
    """Validate cumulative token counters, not currency or provider entitlement."""
    p = msg["params"]
    if (session.state not in (State.RUNNING, State.INTERRUPTING)
            or p["threadId"] != session.thread_id or p["turnId"] != session.turn_id):
        raise ValueError("Usage identity mismatch")
    total = p["tokenUsage"]["total"]
    keys = ("inputTokens", "outputTokens", "cachedInputTokens", "reasoningOutputTokens", "totalTokens")
    values = [total[k] for k in keys]
    if any(type(v) is not int or not 0 <= v <= 2**53-1 for v in values):
        raise ValueError("Invalid usage counter")
    inp, out, cached, reasoning, all_tokens = values
    if cached > inp or reasoning > out or all_tokens != inp + out:
        raise ValueError("Inconsistent usage counter")
    return all_tokens


def drive_readonly(session, transport, journal, rid, *, deadline, stop_signal, max_tokens,
                   clock=time.monotonic):
    """Persist reservation/intent before send, poll STOP, never resend an uncertain turn."""
    version = 0
    stopping = False
    cancel_deadline = None

    def persist():
        nonlocal version
        version = journal.record(rid, version, session)

    def send(msg, until):
        validate_outbound(session, msg)
        persist()  # record exact pending state first
        transport.send(msg, until)

    def block(reason):
        session._block(reason)
        persist()

    def wants_stop():
        return stop_signal() is True

    if wants_stop():
        journal.mark_probe_stop(rid)
        block("Stopped before initialization")
    else:
        send(session.initialize(), deadline)

    while session.state not in TERMINAL:
        now = clock()
        if not stopping and (wants_stop() or now >= deadline or journal.token_limit_reached(rid)):
            journal.mark_probe_stop(rid)
            if session.state == State.RUNNING:
                # One interrupt only; remote completion requires matching terminal event.
                stopping = True
                cancel_deadline = now + 3
                send(session.interrupt(), cancel_deadline)
            else:
                block("Stopped without confirmed turn; no retry")
                break
        until = cancel_deadline if stopping else deadline
        if clock() >= until:
            block("Cancellation unconfirmed; no retry" if stopping else "Deadline reached; no retry")
            break
        if session.state == State.INITIALIZED:
            send(session.start_thread(), until)
        elif session.state == State.THREAD_READY:
            journal.reserve_probe_turn(rid, max_tokens)
            # Reservation is durable even when a concurrent STOP prevents or interrupts sending.
            if wants_stop() or clock() >= deadline:
                journal.mark_probe_stop(rid)
                block("Stopped before turn submit; no retry")
                break
            send(session.submit(), until)
        else:
            try:
                line = transport.receive(min(until, clock() + 0.2))
            except TimeoutError:
                continue
            if clock() >= until:
                continue  # do not accept a late frame past the active deadline
            msg = parse_message(line)
            if "id" in msg and "method" in msg:
                cancel = native_cancel_response(session, msg)
                block("Native request refused; remote outcome unknown")
                if cancel is not None:
                    transport.send(cancel, min(until, clock() + 1))
                break
            if msg.get("method") == USAGE_METHOD:
                journal.observe_probe_tokens(rid, usage_total(session, msg))
                continue
            response = session.receive(line)
            persist()
            if response is not None:
                validate_outbound(session, response)
                transport.send(response, until)
    return
