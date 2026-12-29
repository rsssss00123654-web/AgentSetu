"""Bounded owner-local journal of authorized enrollment/session operations.

Entries attest authorization intent, not completion of a subsequent mutation.
The host state lock and DeviceSessionAuth guard serialize all writers.
"""
import json
import os
from pathlib import Path
import re
import stat
import time

MAX_EVENTS = 256
MAX_BYTES = 64 * 1024
EVENTS = frozenset({"enroll", "recover", "renew", "revoke", "clear"})
FINGERPRINT = re.compile(r"[0-9a-f]{64}")


class EnrollmentAudit:
    def __init__(self, path):
        self.path = Path(path)
        self.read()  # Refuse corrupt or unsafe existing state at startup.

    def read(self):
        try:
            fd = os.open(self.path, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
        except FileNotFoundError:
            return []
        with os.fdopen(fd, "rb") as source:
            info = os.fstat(source.fileno())
            if (not stat.S_ISREG(info.st_mode) or info.st_mode & 0o077
                    or info.st_uid != os.getuid() or info.st_nlink != 1):
                raise ValueError("Unsafe enrollment audit file")
            raw = source.read(MAX_BYTES + 1)
        if len(raw) > MAX_BYTES:
            raise ValueError("Enrollment audit byte limit exceeded")
        events = json.loads(raw)
        if not isinstance(events, list) or not 1 <= len(events) <= MAX_EVENTS:
            raise ValueError("Invalid enrollment audit")
        previous = None
        for entry in events:
            if (not isinstance(entry, dict) or set(entry) != {"sequence", "unixTime", "operation", "publicKeySha256"}
                    or type(entry["sequence"]) is not int or not 1 <= entry["sequence"] < 2**63
                    or (previous is not None and entry["sequence"] != previous + 1)
                    or type(entry["unixTime"]) is not int or not 0 <= entry["unixTime"] < 2**63
                    or not isinstance(entry["operation"], str) or entry["operation"] not in EVENTS
                    or not isinstance(entry["publicKeySha256"], str) or not FINGERPRINT.fullmatch(entry["publicKeySha256"])):
                raise ValueError("Invalid enrollment audit entry")
            previous = entry["sequence"]
        return events

    def record(self, operation, fingerprint):
        if operation not in EVENTS or not FINGERPRINT.fullmatch(fingerprint):
            raise ValueError("Invalid enrollment audit operation")
        events = self.read()
        seq = events[-1]["sequence"] + 1 if events else 1
        if seq >= 2**63:
            raise ValueError("Enrollment audit sequence exhausted")
        events.append({"sequence": seq, "unixTime": max(0, int(time.time())),
                       "operation": operation, "publicKeySha256": fingerprint})
        raw = json.dumps(events[-MAX_EVENTS:], separators=(",", ":")).encode() + b"\n"
        if len(raw) > MAX_BYTES:
            raise ValueError("Enrollment audit byte limit exceeded")
        pending = self.path.with_name(".enrollment-audit-pending")
        # A crash may leave this single staging path. Never reopen it or follow links.
        pending.unlink(missing_ok=True)
        fd = os.open(pending, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
        try:
            with os.fdopen(fd, "wb") as output:
                output.write(raw)
                output.flush()
                os.fsync(output.fileno())
            os.replace(pending, self.path)
            directory_fd = os.open(self.path.parent, os.O_RDONLY | os.O_DIRECTORY)
            try:
                os.fsync(directory_fd)
            finally:
                os.close(directory_fd)
        finally:
            pending.unlink(missing_ok=True)
