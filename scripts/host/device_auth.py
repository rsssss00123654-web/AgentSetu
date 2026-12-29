"""App-key proof of possession for owner-paired host sessions (not device attestation)."""
import base64
import hashlib
import os
from pathlib import Path
import re
import secrets
import stat
import subprocess
import tempfile
import threading

from session_auth import SessionAuth, bearer

NONCE = re.compile(r"[0-9a-f]{32}")
B64 = re.compile(r"[A-Za-z0-9_-]+")
P256_PREFIX = bytes.fromhex("3059301306072a8648ce3d020106082a8648ce3d03010703420004")
MAX_NONCES = 4096


def decode(value, limit):
    if not isinstance(value, str) or len(value) > limit or not B64.fullmatch(value):
        raise ValueError("Invalid proof encoding")
    decoded = base64.urlsafe_b64decode(value + "=" * (-len(value) % 4))
    if base64.urlsafe_b64encode(decoded).decode().rstrip("=") != value:
        raise ValueError("Noncanonical proof encoding")
    return decoded


def canonical(method, path, token, nonce, raw):
    return ("agentsetu-device-v1\n" + method + "\n" + path + "\n"
            + hashlib.sha256(token.encode("ascii")).hexdigest() + "\n" + nonce + "\n"
            + hashlib.sha256(raw).hexdigest()).encode("ascii")


def public_key(encoded):
    raw = decode(encoded, 128)
    return validate_public_key(raw)


def validate_public_key(raw):
    if len(raw) != 91 or not raw.startswith(P256_PREFIX):
        raise ValueError("Expected P-256 SPKI public key")
    return raw


def sync_parent(path):
    fd = os.open(path.parent, os.O_RDONLY | os.O_DIRECTORY)
    try:
        os.fsync(fd)
    finally:
        os.close(fd)


def load_pin(path):
    try:
        fd = os.open(path, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    except FileNotFoundError:
        return None
    with os.fdopen(fd, "rb") as pin:
        info = os.fstat(pin.fileno())
        if not stat.S_ISREG(info.st_mode) or info.st_mode & 0o077 or info.st_uid != os.getuid():
            raise ValueError("Unsafe device pin file")
        return validate_public_key(pin.read(92))


def persist_pin(path, key):
    with tempfile.NamedTemporaryFile(dir=path.parent, prefix=".device-pin-", delete=False) as output:
        temp = Path(output.name)
        try:
            output.write(key)
            output.flush()
            os.fsync(output.fileno())
            os.link(temp, path)  # Never overwrite an existing enrollment.
            sync_parent(path)
        finally:
            temp.unlink(missing_ok=True)


def verify(key, signature, message):
    """OpenSSL verifies DER ECDSA/SHA256; no shell or private key on host."""
    try:
        sig = decode(signature, 112)
        if not 8 <= len(sig) <= 80:
            return False
        with tempfile.TemporaryDirectory(prefix="agentsetu-proof-") as tmp:
            pub, proof = Path(tmp) / "public.der", Path(tmp) / "signature.der"
            pub.write_bytes(key)
            proof.write_bytes(sig)
            cmd = ["openssl", "dgst", "-sha256", "-keyform", "DER", "-verify", str(pub),
                   "-signature", str(proof)]
            result = subprocess.run(cmd, input=message, stdout=subprocess.DEVNULL,
                                    stderr=subprocess.DEVNULL, timeout=3, check=False,
                                    env={"PATH": "/usr/bin:/bin", "LANG": "C"})
            return result.returncode == 0
    except (ValueError, OSError, subprocess.SubprocessError):
        return False


class DeviceSessionAuth:
    """Rotate in-memory bearers while retaining the owner-enrolled public key."""
    def __init__(self, bootstrap, pin_path=None, clear_fingerprint=None, **kwargs):
        self.sessions = SessionAuth(bootstrap, **kwargs)
        self.pin_path = pin_path
        self.key = load_pin(pin_path) if pin_path is not None else None
        if clear_fingerprint is not None:
            if self.fingerprint() != clear_fingerprint or pin_path is None:
                raise ValueError("Current paired device fingerprint did not match")
            pin_path.unlink()
            sync_parent(pin_path)
            self.key = None
        self.nonces = set()
        self.pair_nonces = set()
        self.guard = threading.RLock()

    def fingerprint(self):
        return hashlib.sha256(self.key).hexdigest() if self.key is not None else None

    def token_valid(self, authorization, pairing=False):
        return (self.sessions.bootstrap_valid(authorization) if pairing
                else self.sessions.valid(authorization))

    def exchange(self, authorization, method, path, raw, nonce, signature, key_encoded=None):
        pairing = method == "POST" and path == "/v1/session"
        with self.guard:
            if not self.token_valid(authorization, pairing) or not isinstance(nonce, str) or not NONCE.fullmatch(nonce):
                return None
            seen = self.pair_nonces if pairing else self.nonces
            if nonce in seen or len(seen) >= MAX_NONCES:
                return None
            try:
                key = public_key(key_encoded) if pairing else self.key
                # The reusable bootstrap can recover the same device after
                # expiry/uncertain delivery, but cannot silently enrol another
                # key once the owner has paired. Changing keys needs local
                # operator confirmation of the old fingerprint.
                if pairing and self.key is not None and key != self.key:
                    return None
                if key is None or not verify(key, signature, canonical(method, path, bearer(authorization), nonce, raw)):
                    return None
            except (ValueError, TypeError):
                return None
            seen.add(nonce)
            if pairing:
                if self.key is None and self.pin_path is not None:
                    try:
                        persist_pin(self.pin_path, key)
                    except OSError:
                        return None
                issued = self.sessions.pair(authorization)
                if issued is not None:
                    self.key = key
                    self.nonces.clear()
                return issued
            if method == "POST" and path == "/v1/session-renew":
                issued = self.sessions.renew(authorization)
                if issued is not None:
                    self.nonces.clear()
                return issued
            if method == "POST" and path == "/v1/session-revoke":
                if not self.sessions.revoke(authorization):
                    return None
                # Revoke the session, not the device enrollment.
                self.nonces.clear()
                return {"revoked": True}
            return {"authorized": True}


class LocalProof:
    """Ephemeral owner-probe/test key. Android uses an app-specific Keystore key."""
    def __init__(self):
        self.tmp = tempfile.TemporaryDirectory(prefix="agentsetu-client-key-")
        self.key = Path(self.tmp.name) / "private.pem"
        try:
            self.run(["genpkey", "-algorithm", "EC", "-pkeyopt", "ec_paramgen_curve:P-256",
                      "-out", str(self.key)])
            self.key.chmod(0o600)
            raw = self.run(["pkey", "-in", str(self.key), "-pubout", "-outform", "DER"])
            self.public = base64.urlsafe_b64encode(raw).decode().rstrip("=")
            public_key(self.public)
        except BaseException:
            self.close()
            raise

    def run(self, args, data=b""):
        return subprocess.run(["openssl", *args], input=data, stdout=subprocess.PIPE,
                              stderr=subprocess.DEVNULL, timeout=10, check=True,
                              env={"PATH": "/usr/bin:/bin", "LANG": "C"}).stdout

    def headers(self, method, path, token, raw, nonce=None):
        nonce = nonce or secrets.token_hex(16)
        sig = self.run(["dgst", "-sha256", "-sign", str(self.key)],
                       canonical(method, path, token, nonce, raw))
        return {"X-AgentSetu-Nonce": nonce,
                "X-AgentSetu-Proof": base64.urlsafe_b64encode(sig).decode().rstrip("=")}

    def close(self):
        self.tmp.cleanup()
