"""Run the fixed protocol fixture with durable intent tracking; no live mode."""
import time
from protocol_session import ProtocolSession, State
from run_journal import open_journal
from fixture_transport import fixture_transport, SCENARIOS

TERMINAL = (State.COMPLETED_REPORTED, State.FAILED, State.INTERRUPTED, State.BLOCKED)


DEFAULT_FIXTURE_TIMEOUT = 10
DEFAULT_FIXTURE_STARTUP_TIMEOUT = 10


def run_fixture(directory, scenario="completed", timeout=DEFAULT_FIXTURE_TIMEOUT,
                *, startup_timeout=DEFAULT_FIXTURE_STARTUP_TIMEOUT):
    if scenario not in SCENARIOS:
        raise ValueError("Unknown fixture")
    # A single absolute deadline bounds the entire fixture run, even on noisy output.
    session = ProtocolSession("/tmp/agentsetu-disposable-fixture", time.monotonic, timeout)
    if not 1 <= startup_timeout <= 180:
        raise ValueError("Invalid fixture startup timeout")
    with open_journal(directory) as journal:
        run_id = journal.start()
        version = 0

        def persist():
            nonlocal version
            version = journal.record(run_id, version, session)

        try:
            startup_deadline = time.monotonic() + startup_timeout
            with fixture_transport(scenario) as transport:
                transport.wait_ready(startup_deadline)
                deadline = time.monotonic() + timeout

                def send(request):
                    # Persist the state/intent before any write. If the write fails,
                    # the journal cannot automatically resend.
                    persist()
                    transport.send(request, deadline)

                def advance():
                    reply = session.receive(transport.receive(deadline))
                    persist()
                    if reply is not None:
                        transport.send(reply, deadline)

                send(session.initialize())
                while session.state not in TERMINAL:
                    if session.state == State.INITIALIZED:
                        send(session.start_thread())
                    elif session.state == State.THREAD_READY:
                        send(session.submit())
                    elif session.state == State.RUNNING and scenario == "interrupt":
                        send(session.interrupt())
                    else:
                        advance()
        except (EOFError, OSError, UnicodeError, ValueError) as error:
            # Do not log raw exception data, or infer successful cleanup remotely.
            if session.state not in TERMINAL:
                if isinstance(error, TimeoutError):
                    session.disconnected(deadline_expired=True)
                else:
                    session.disconnected()
                persist()
        return run_id, journal.summary(run_id)
