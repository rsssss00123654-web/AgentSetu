"""Owner-paired, short-lived in-memory host sessions; no provider credentials."""
import hashlib
import hmac
import re
import secrets
import threading
import time

TOKEN = re.compile(r"[A-Za-z0-9_-]{43,128}")
DEFAULT_TTL = 900


def digest(token):
    return hashlib.sha256(token.encode("ascii")).digest()


def bearer(header):
    if not isinstance(header, str) or not header.startswith("Bearer "):
        return None
    token = header[7:]
    return token if TOKEN.fullmatch(token) else None


class SessionAuth:
    """One active session, explicit rotation/revocation, no automatic retries."""
    def __init__(self, bootstrap, ttl=DEFAULT_TTL, clock=time.monotonic):
        if not TOKEN.fullmatch(bootstrap) or type(ttl) is not int or not 60 <= ttl <= 3600:
            raise ValueError("Invalid host pairing configuration")
        self._bootstrap = digest(bootstrap)
        self._ttl = ttl
        self._clock = clock
        self._active = None
        self._guard = threading.RLock()

    def _new(self):
        token = secrets.token_urlsafe(32)
        self._active = (digest(token), self._clock() + self._ttl)
        return {"token": token, "ttlSeconds": self._ttl}

    def _valid(self, raw):
        return (raw is not None and self._active is not None
                and self._clock() < self._active[1]
                and hmac.compare_digest(digest(raw), self._active[0]))

    def bootstrap_valid(self, header):
        raw = bearer(header)
        with self._guard:
            return raw is not None and hmac.compare_digest(digest(raw), self._bootstrap)

    def pair(self, header):
        raw = bearer(header)
        with self._guard:
            if raw is None or not hmac.compare_digest(digest(raw), self._bootstrap):
                return None
            return self._new()

    def valid(self, header):
        with self._guard:
            return self._valid(bearer(header))

    def renew(self, header):
        with self._guard:
            return self._new() if self._valid(bearer(header)) else None

    def revoke(self, header):
        with self._guard:
            if not self._valid(bearer(header)):
                return False
            self._active = None
            return True
