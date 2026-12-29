import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from device_auth import DeviceSessionAuth, LocalProof, canonical


class DeviceAuthTest(unittest.TestCase):
    def setUp(self):
        self.auth = DeviceSessionAuth("a" * 43)
        self.first, self.second = LocalProof(), LocalProof()
        self.addCleanup(self.first.close)
        self.addCleanup(self.second.close)

    def exchange(self, key, token, path, body=b"", method="GET", nonce=None):
        headers = key.headers(method, path, token, body, nonce)
        pub = json.loads(body)["publicKey"] if path == "/v1/session" else None
        return self.auth.exchange("Bearer " + token, method, path, body,
                                  headers["X-AgentSetu-Nonce"], headers["X-AgentSetu-Proof"], pub)

    def pair(self):
        body = json.dumps({"publicKey": self.first.public}).encode()
        return self.exchange(self.first, "a" * 43, "/v1/session", body, "POST")["token"]

    def test_key_binding_rotation_and_revocation(self):
        token = self.pair()
        self.assertIsNone(self.exchange(self.second, token, "/v1/status"))
        self.assertIsNotNone(self.exchange(self.first, token, "/v1/status"))
        self.assertIsNone(self.exchange(self.second, token, "/v1/session-renew", b"{}", "POST"))
        fresh = self.exchange(self.first, token, "/v1/session-renew", b"{}", "POST")["token"]
        self.assertIsNone(self.exchange(self.first, token, "/v1/status"))
        self.assertIsNone(self.exchange(self.second, fresh, "/v1/status"))
        self.assertEqual(self.exchange(self.first, fresh, "/v1/session-revoke", b"{}", "POST"), {"revoked": True})
        self.assertIsNone(self.exchange(self.first, fresh, "/v1/status"))

    def test_bootstrap_cannot_replace_pinned_key_even_after_revocation(self):
        token = self.pair()
        other = json.dumps({"publicKey": self.second.public}).encode()
        self.assertIsNone(self.exchange(self.second, "a" * 43, "/v1/session", other, "POST"))
        self.assertIsNotNone(self.exchange(self.first, token, "/v1/status"))
        self.assertEqual(self.exchange(self.first, token, "/v1/session-revoke", b"{}", "POST"), {"revoked": True})
        self.assertIsNone(self.exchange(self.second, "a" * 43, "/v1/session", other, "POST"))
        renewed = self.pair()
        self.assertNotEqual(token, renewed)
        self.assertIsNotNone(self.exchange(self.first, renewed, "/v1/status"))

    def test_restart_keeps_public_key_pin_and_forgets_session_token(self):
        with tempfile.TemporaryDirectory() as folder:
            pin = Path(folder) / "peer.der"
            self.auth = DeviceSessionAuth("a" * 43, pin_path=pin)
            old_token = self.pair()
            fingerprint = self.auth.fingerprint()
            self.assertEqual(pin.stat().st_mode & 0o777, 0o600)
            self.auth = DeviceSessionAuth("b" * 43, pin_path=pin)
            self.assertEqual(self.auth.fingerprint(), fingerprint)
            self.assertIsNone(self.exchange(self.first, old_token, "/v1/status"))
            other = json.dumps({"publicKey": self.second.public}).encode()
            self.assertIsNone(self.exchange(self.second, "b" * 43, "/v1/session", other, "POST"))
            same = json.dumps({"publicKey": self.first.public}).encode()
            self.assertIsNotNone(self.exchange(self.first, "b" * 43, "/v1/session", same, "POST"))
            with self.assertRaisesRegex(ValueError, "fingerprint"):
                DeviceSessionAuth("b" * 43, pin_path=pin, clear_fingerprint="0" * 64)
            self.assertTrue(pin.exists())
            self.auth = DeviceSessionAuth("c" * 43, pin_path=pin, clear_fingerprint=fingerprint)
            self.assertIsNotNone(self.exchange(self.second, "c" * 43, "/v1/session", other, "POST"))
            self.assertNotEqual(self.auth.fingerprint(), fingerprint)

    def test_enrollment_audit_records_only_authorized_lifecycle_intents(self):
        with tempfile.TemporaryDirectory() as folder:
            pin = Path(folder) / "peer.der"
            self.auth = DeviceSessionAuth("a" * 43, pin_path=pin)
            token = self.pair()
            fingerprint = self.auth.fingerprint()
            self.assertIsNone(self.exchange(self.second, token, "/v1/session-renew", b"{}", "POST"))
            fresh = self.exchange(self.first, token, "/v1/session-renew", b"{}", "POST")["token"]
            self.assertEqual(self.exchange(self.first, fresh, "/v1/session-revoke", b"{}", "POST"), {"revoked": True})
            self.pair()
            self.auth = DeviceSessionAuth("a" * 43, pin_path=pin, clear_fingerprint=fingerprint)
            events = self.auth.audit.read()
            self.assertEqual([event["operation"] for event in events], ["enroll", "renew", "revoke", "recover", "clear"])
            self.assertTrue(all(event["publicKeySha256"] == fingerprint for event in events))
            raw = self.auth.audit.path.read_text()
            for sensitive in (token, fresh, self.first.public, "a" * 43):
                self.assertNotIn(sensitive, raw)
            self.assertFalse(pin.exists())

    def test_audit_failure_blocks_pair_and_renew_but_still_revokes(self):
        with tempfile.TemporaryDirectory() as folder:
            pin = Path(folder) / "peer.der"
            self.auth = DeviceSessionAuth("a" * 43, pin_path=pin)
            with patch.object(self.auth.audit, "record", side_effect=OSError("fixture")):
                with self.assertRaises(OSError):
                    self.pair()
            self.assertFalse(pin.exists())
            token = self.pair()
            with patch.object(self.auth.audit, "record", side_effect=OSError("fixture")):
                with self.assertRaises(OSError):
                    self.exchange(self.first, token, "/v1/session-renew", b"{}", "POST")
                self.assertTrue(self.auth.token_valid("Bearer " + token))
                with self.assertRaises(OSError):
                    self.exchange(self.first, token, "/v1/session-revoke", b"{}", "POST")
                self.assertFalse(self.auth.token_valid("Bearer " + token))
            self.assertTrue(pin.exists())

    def test_corrupt_or_unsafe_enrollment_fails_closed(self):
        with tempfile.TemporaryDirectory() as folder:
            pin = Path(folder) / "peer.der"
            pin.write_bytes(b"invalid")
            pin.chmod(0o600)
            with self.assertRaises(ValueError):
                DeviceSessionAuth("a" * 43, pin_path=pin)
            pin.unlink()
            pin.symlink_to(Path(folder) / "does-not-exist")
            with self.assertRaises(OSError):
                DeviceSessionAuth("a" * 43, pin_path=pin)

    def test_expiry_allows_same_device_recovery_only(self):
        now = [0.0]
        self.auth = DeviceSessionAuth("a" * 43, ttl=60, clock=lambda: now[0])
        token = self.pair()
        now[0] = 61
        self.assertIsNone(self.exchange(self.first, token, "/v1/status"))
        other = json.dumps({"publicKey": self.second.public}).encode()
        self.assertIsNone(self.exchange(self.second, "a" * 43, "/v1/session", other, "POST"))
        fresh = self.pair()
        self.assertIsNotNone(self.exchange(self.first, fresh, "/v1/status"))

    def test_replay_and_payload_tampering(self):
        token = self.pair()
        nonce = "0" * 32
        self.assertIsNotNone(self.exchange(self.first, token, "/v1/status", nonce=nonce))
        self.assertIsNone(self.exchange(self.first, token, "/v1/status", nonce=nonce))
        proof = self.first.headers("POST", "/v1/task", token, b'{"a":1}')
        for path, raw in (("/v1/task", b'{"a":2}'), ("/v1/publish", b'{"a":1}')):
            self.assertIsNone(self.auth.exchange("Bearer " + token, "POST", path, raw,
                proof["X-AgentSetu-Nonce"], proof["X-AgentSetu-Proof"]))

    def test_pairing_replay_and_wrong_key_refused(self):
        body = json.dumps({"publicKey": self.first.public}).encode()
        nonce = "1" * 32
        self.assertIsNone(self.exchange(self.second, "a"*43, "/v1/session", body, "POST", nonce))
        self.assertIsNotNone(self.exchange(self.first, "a"*43, "/v1/session", body, "POST", nonce))
        self.assertIsNone(self.exchange(self.first, "a"*43, "/v1/session", body, "POST", nonce))

    def test_cross_language_canonical_vector(self):
        message = canonical("POST", "/v1/status", "a"*43, "0"*32, b"{}").decode()
        self.assertEqual(message, "\n".join(("agentsetu-device-v1", "POST", "/v1/status",
            "66d34fba71f8f450f7e45598853e53bfc23bbd129027cbb131a2f4ffd7878cd0",
            "0"*32, "44136fa355b3678a1146ad16f7e8649e94fb4fc21fe77e8310c060f61caaff8a")))


if __name__ == "__main__":
    unittest.main()
