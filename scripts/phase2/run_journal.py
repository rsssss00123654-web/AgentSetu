"""Durable local fixture journal. A blocked/unknown run is never automatically retried."""
from contextlib import contextmanager
import fcntl
import os
from pathlib import Path
import sqlite3
import uuid

from protocol_session import State


FINAL = (State.COMPLETED_REPORTED.value, State.FAILED.value, State.INTERRUPTED.value)


class JournalBusy(RuntimeError):
    pass


@contextmanager
def open_journal(directory, *, kind="fixture"):
    """Hold a nonblocking process lock across the entire fixture session/recovery."""
    if kind not in ("fixture", "live_readonly"):
        raise ValueError("Unknown journal kind")
    directory = Path(directory)
    directory.mkdir(mode=0o700, parents=True, exist_ok=True)
    if directory.is_symlink() or not directory.is_dir() or directory.stat().st_mode & 0o077:
        raise ValueError("Journal needs a private directory")
    lock_path = directory / "session.lock"
    db_path = directory / "session.sqlite"
    if db_path.is_symlink():
        raise ValueError("Journal symlink refused")
    fd = os.open(lock_path, os.O_CREAT | os.O_RDWR | os.O_NOFOLLOW, 0o600)
    try:
        try:
            fcntl.flock(fd, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            raise JournalBusy("Another session owns the journal") from None
        db_fd = os.open(db_path, os.O_CREAT | os.O_RDWR | os.O_NOFOLLOW, 0o600)
        try:
            if os.fstat(db_fd).st_mode & 0o077:
                raise ValueError("Journal database must be private")
        finally:
            os.close(db_fd)
        db = sqlite3.connect(db_path)
        try:
            db.execute("PRAGMA synchronous=FULL")
            db.execute("PRAGMA journal_mode=DELETE")
            journal = RunJournal(db, kind)
            yield journal
        finally:
            db.close()
    finally:
        os.close(fd)


class RunJournal:
    def __init__(self, db, kind="fixture"):
        self.db = db
        self.kind = kind
        self.db.row_factory = sqlite3.Row
        with db:
            db.execute("""CREATE TABLE IF NOT EXISTS runs (
                run_id TEXT PRIMARY KEY, version INTEGER NOT NULL, state TEXT NOT NULL,
                reason TEXT NOT NULL, thread_id TEXT, turn_id TEXT, closed INTEGER NOT NULL
            )""")
            db.execute("CREATE UNIQUE INDEX IF NOT EXISTS one_open_run ON runs(closed) WHERE closed=0")
            db.execute("""CREATE TABLE IF NOT EXISTS probe_budget (
                run_id TEXT PRIMARY KEY, max_tokens INTEGER NOT NULL, reserved_turns INTEGER NOT NULL,
                observed_tokens INTEGER
            )""")
            db.execute("CREATE TABLE IF NOT EXISTS probe_stop (run_id TEXT PRIMARY KEY)")
            db.execute("CREATE TABLE IF NOT EXISTS journal_kind (kind TEXT NOT NULL)")
            existing = db.execute("SELECT kind FROM journal_kind").fetchone()
            if existing is None:
                # Legacy fixture journals contain runs without a kind. Never repurpose them.
                if kind != "fixture" and db.execute("SELECT 1 FROM runs LIMIT 1").fetchone():
                    raise ValueError("Cannot reuse fixture history for live probe")
                db.execute("INSERT INTO journal_kind VALUES (?)", (kind,))
            elif existing["kind"] != kind:
                raise ValueError("Journal kind mismatch")

    def active(self):
        row = self.db.execute("SELECT * FROM runs WHERE closed=0").fetchone()
        return dict(row) if row else None

    def start(self):
        run_id = uuid.uuid4().hex
        with self.db:
            if self.active() is not None:
                raise JournalBusy("Unresolved run; explicit recovery or acknowledgement required")
            self.db.execute("INSERT INTO runs VALUES (?,0,?, '',NULL,NULL,0)", (run_id, State.NEW.value))
        return run_id

    def load(self, run_id):
        row = self.db.execute("SELECT * FROM runs WHERE run_id=?", (run_id,)).fetchone()
        if row is None:
            raise RuntimeError("Unknown fixture run")
        return dict(row)

    def record(self, run_id, expected_version, session):
        """Snapshot protocol state before send and after receive; reject stale versions."""
        state = session.state.value
        reason = session.reason
        if len(reason) > 200:
            raise ValueError("Invalid reason")
        with self.db:
            c = self.db.execute("""UPDATE runs SET version=version+1,state=?,reason=?,
                thread_id=?,turn_id=?,closed=? WHERE run_id=? AND version=? AND closed=0""",
                (state, reason, session.thread_id, session.turn_id,
                 int(state in FINAL), run_id, expected_version))
            if c.rowcount != 1:
                raise RuntimeError("Stale or closed journal state")
        return expected_version + 1

    def recover(self):
        """Called only with process lock, after a prior fixture owner has exited."""
        active = self.active()
        if active is None:
            return None
        if active["state"] != State.BLOCKED.value:
            with self.db:
                self.db.execute("""UPDATE runs SET version=version+1,state=?,reason=?
                    WHERE run_id=? AND version=?""", (State.BLOCKED.value,
                    "Previous session exited; outcome unknown; no resend", active["run_id"], active["version"]))
        return self.load(active["run_id"])

    def acknowledge_blocked_fixture(self, run_id):
        """Close ONLY a synthetic run, never assert remote cancellation or completion."""
        if self.kind != "fixture":
            raise RuntimeError("Real probe cannot be acknowledged as a fixture")
        with self.db:
            c = self.db.execute("""UPDATE runs SET version=version+1,closed=1,
                reason='User acknowledged unknown synthetic outcome'
                WHERE run_id=? AND state=? AND closed=0""", (run_id, State.BLOCKED.value))
            if c.rowcount != 1:
                raise RuntimeError("Not an unresolved blocked fixture")

    def reserve_probe_turn(self, run_id, max_tokens):
        if self.kind != "live_readonly" or type(max_tokens) is not int or not 1 <= max_tokens <= 1_000_000:
            raise ValueError("Invalid probe budget")
        with self.db:
            row = self.load(run_id)
            if row["closed"] or row["state"] != State.THREAD_READY.value:
                raise RuntimeError("Probe turn not ready")
            if self.db.execute("SELECT 1 FROM probe_budget WHERE run_id=?", (run_id,)).fetchone():
                raise RuntimeError("Probe turn already reserved; no retry")
            self.db.execute("INSERT INTO probe_budget VALUES (?,?,1,NULL)", (run_id, max_tokens))

    def observe_probe_tokens(self, run_id, total):
        if type(total) is not int or not 0 <= total <= 2**53-1:
            raise ValueError("Invalid observed usage")
        with self.db:
            row = self.db.execute("SELECT observed_tokens FROM probe_budget WHERE run_id=?", (run_id,)).fetchone()
            if row is None or self.load(run_id)["closed"] or (row[0] is not None and total < row[0]):
                raise RuntimeError("Unknown or decreasing usage; no retry")
            self.db.execute("UPDATE probe_budget SET observed_tokens=? WHERE run_id=?", (total, run_id))

    def mark_probe_stop(self, run_id):
        if self.kind != "live_readonly" or self.load(run_id)["closed"]:
            raise RuntimeError("No open probe")
        with self.db:
            self.db.execute("INSERT OR IGNORE INTO probe_stop VALUES (?)", (run_id,))

    def probe_stop_requested(self, run_id):
        return bool(self.db.execute("SELECT 1 FROM probe_stop WHERE run_id=?", (run_id,)).fetchone())

    def probe_usage(self, run_id):
        r = self.db.execute("SELECT * FROM probe_budget WHERE run_id=?", (run_id,)).fetchone()
        if r is None:
            return {"reserved_turns": 0, "observed_tokens": None, "max_observed_tokens": None}
        return {"reserved_turns": r["reserved_turns"], "observed_tokens": r["observed_tokens"],
                "max_observed_tokens": r["max_tokens"]}

    def token_limit_reached(self, run_id):
        usage = self.probe_usage(run_id)
        return usage["observed_tokens"] is not None and usage["observed_tokens"] >= usage["max_observed_tokens"]

    def summary(self, run_id):
        r = self.load(run_id)
        return {"state": r["state"], "reason": r["reason"],
                "thread_bound": r["thread_id"] is not None, "turn_bound": r["turn_id"] is not None,
                "closed": bool(r["closed"]), "evidence": "protocol_fixture_only" if self.kind == "fixture" else "live_protocol_reported", "accepted_checkpoint": False}
