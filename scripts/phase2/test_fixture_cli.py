from contextlib import redirect_stdout
import io
import json
from pathlib import Path
import tempfile
import unittest
from fixture_cli import main


class CliTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.base = ["--journal", str(Path(self.tmp.name) / "fixture")]

    def invoke(self, *args):
        output = io.StringIO()
        with redirect_stdout(output):
            code = main(self.base + list(args))
        return code, json.loads(output.getvalue())

    def test_completed_summary(self):
        code, summary = self.invoke("run")
        self.assertEqual(code, 0)
        self.assertFalse(summary["accepted_checkpoint"])
        self.assertEqual(summary["state"], "COMPLETED_REPORTED")

    def test_explicit_ack_then_new_run(self):
        code, summary = self.invoke("run", "--scenario", "disconnect")
        self.assertEqual(code, 2)
        rid = summary["fixture_run_id"]
        self.assertEqual(self.invoke("run")[1]["state"], "REFUSED")
        self.assertEqual(self.invoke("recover")[1]["fixture_run_id"], rid)
        code, summary = self.invoke("acknowledge", "--run-id", rid, "--confirm-fixture-only")
        self.assertEqual(code, 0)
        self.assertTrue(summary["closed"])
        self.assertFalse(summary["accepted_checkpoint"])
        self.assertEqual(self.invoke("run")[0], 0)

    def test_recovery_without_run(self):
        self.assertEqual(self.invoke("recover"), (0, {"state": "NO_OPEN_FIXTURE"}))


if __name__ == "__main__":
    unittest.main()
