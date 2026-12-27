import unittest
from session_auth import SessionAuth


class SessionAuthTest(unittest.TestCase):
    def setUp(self):
        self.now = 100.0
        self.owner = "Bearer " + "a" * 43
        self.auth = SessionAuth("a" * 43, ttl=60, clock=lambda: self.now)

    def pair(self):
        return "Bearer " + self.auth.pair(self.owner)["token"]

    def test_bootstrap_only_pairs(self):
        self.assertFalse(self.auth.valid(self.owner))
        self.assertIsNone(self.auth.pair("Bearer " + "b" * 43))
        token = self.pair()
        self.assertTrue(self.auth.valid(token))
        self.assertFalse(self.auth.valid(self.owner))

    def test_expiry_and_no_expired_renewal(self):
        token = self.pair()
        self.now += 60
        self.assertFalse(self.auth.valid(token))
        self.assertIsNone(self.auth.renew(token))
        self.assertTrue(self.auth.valid(self.pair()))

    def test_rotation_is_one_use(self):
        old = self.pair()
        fresh = "Bearer " + self.auth.renew(old)["token"]
        self.assertIsNone(self.auth.renew(old))
        self.assertFalse(self.auth.valid(old))
        self.assertTrue(self.auth.valid(fresh))

    def test_pairing_replaces_old_session_and_revocation(self):
        old = self.pair()
        fresh = self.pair()
        self.assertFalse(self.auth.valid(old))
        self.assertFalse(self.auth.revoke(old))
        self.assertTrue(self.auth.revoke(fresh))
        self.assertFalse(self.auth.valid(fresh))

    def test_tls_pairing_and_revocation(self):
        import json
        import ssl
        import subprocess
        import tempfile
        import threading
        from pathlib import Path
        from http.client import HTTPSConnection
        from http.server import ThreadingHTTPServer
        from agentsetu_host import make_handler
        from device_auth import LocalProof
        proof = LocalProof()
        self.addCleanup(proof.close)

        class FixtureHost:
            def scope(self):
                return {"repository": "owner/repo", "branch": "feat/test",
                        "model": "fixture", "allowPush": False}

            def status(self):
                return None

        with tempfile.TemporaryDirectory() as tmp:
            cert, key = Path(tmp) / "ca.crt", Path(tmp) / "ephemeral.key"
            subprocess.run(["openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes",
                            "-days", "1", "-subj", "/CN=localhost", "-addext",
                            "subjectAltName=DNS:localhost,IP:127.0.0.1",
                            "-keyout", str(key), "-out", str(cert)],
                           check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            server_tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
            server_tls.minimum_version = ssl.TLSVersion.TLSv1_2
            server_tls.load_cert_chain(cert, key)
            trusted = ssl.create_default_context(cafile=str(cert))
            with ThreadingHTTPServer(("127.0.0.1", 0), make_handler(FixtureHost(), "a"*43)) as server:
                server.socket = server_tls.wrap_socket(server.socket, server_side=True)
                thread = threading.Thread(target=server.serve_forever, daemon=True)
                thread.start()

                def call(method, path, token, context=trusted):
                    con = HTTPSConnection("127.0.0.1", server.server_port, context=context, timeout=4)
                    try:
                        body = json.dumps({"publicKey": proof.public} if path == "/v1/session" else {}).encode() if method == "POST" else None
                        headers = {"Authorization": "Bearer " + token, "Content-Type": "application/json"}
                        headers.update(proof.headers(method, path, token, body or b""))
                        con.request(method, path, body=body, headers=headers)
                        response = con.getresponse()
                        return response.status, json.loads(response.read())
                    finally:
                        con.close()

                try:
                    with self.assertRaises(ssl.SSLCertVerificationError):
                        call("POST", "/v1/session", "a"*43, context=ssl.create_default_context())
                    self.assertEqual(call("GET", "/v1/status", "a"*43)[0], 401)
                    code, issued = call("POST", "/v1/session", "a"*43)
                    self.assertEqual(code, 200)
                    session = issued["token"]
                    self.assertEqual(call("GET", "/v1/status", session)[0], 200)
                    self.assertEqual(call("POST", "/v1/session-revoke", session)[0], 200)
                    self.assertEqual(call("GET", "/v1/status", session)[0], 401)
                finally:
                    server.shutdown()
                    thread.join()
