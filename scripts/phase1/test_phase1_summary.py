#!/usr/bin/env python3
"""Offline fixtures for scripts/phase1/test_summary.py; no Gradle reports required."""
import io
import pathlib
import subprocess
import sys
import tempfile
import unittest
from contextlib import redirect_stdout

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import test_summary  # noqa: E402


def write_report(directory, name, tests, failures=0, errors=0, skipped=0):
    path = pathlib.Path(directory) / f"TEST-{name}.xml"
    path.write_text(
        f'<testsuite name="{name}" tests="{tests}" failures="{failures}" '
        f'errors="{errors}" skipped="{skipped}"></testsuite>',
        encoding="utf-8",
    )


class Phase1SummaryTest(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self._tmp.cleanup)
        self.dir = self._tmp.name

    def run_main(self):
        out = io.StringIO()
        with redirect_stdout(out):
            test_summary.main(["test_summary.py", self.dir])
        return out.getvalue()

    def test_valid_reports_pass(self):
        write_report(self.dir, "com.phoneuse.coding.Phase3SafetyTest", 11)
        write_report(self.dir, "com.phoneuse.coding.CodingOrchestratorTest", 26)
        output = self.run_main()
        self.assertIn("AgentSetu offline cases: 37", output)

    def test_missing_reports_fail(self):
        with self.assertRaisesRegex(AssertionError, "No test reports"):
            self.run_main()

    def test_failed_test_fails(self):
        write_report(self.dir, "com.phoneuse.coding.Phase3SafetyTest", 11)
        write_report(self.dir, "com.phoneuse.coding.CodingOrchestratorTest", 26, failures=1)
        with self.assertRaises(AssertionError):
            self.run_main()

    def test_small_safety_suite_fails(self):
        write_report(self.dir, "com.phoneuse.coding.Phase3SafetyTest", 10)
        write_report(self.dir, "com.phoneuse.coding.CodingOrchestratorTest", 27)
        with self.assertRaisesRegex(AssertionError, "Phase 3 safety suite"):
            self.run_main()

    def test_small_offline_suite_fails(self):
        write_report(self.dir, "com.phoneuse.coding.Phase3SafetyTest", 11)
        write_report(self.dir, "com.phoneuse.coding.CodingOrchestratorTest", 25)
        with self.assertRaisesRegex(AssertionError, "AgentSetu test suite"):
            self.run_main()

    def test_skipped_safety_cases_do_not_count(self):
        write_report(self.dir, "com.phoneuse.coding.Phase3SafetyTest", 11, skipped=1)
        write_report(self.dir, "com.phoneuse.coding.CodingOrchestratorTest", 27)
        with self.assertRaisesRegex(AssertionError, "Phase 3 safety suite"):
            self.run_main()

    def test_skipped_offline_cases_do_not_count(self):
        write_report(self.dir, "com.phoneuse.coding.Phase3SafetyTest", 11)
        write_report(self.dir, "com.phoneuse.coding.CodingOrchestratorTest", 26, skipped=1)
        with self.assertRaisesRegex(AssertionError, "AgentSetu test suite"):
            self.run_main()

    def test_invalid_counts_fail(self):
        write_report(self.dir, "com.phoneuse.coding.Phase3SafetyTest", 11, skipped=12)
        with self.assertRaisesRegex(AssertionError, "Inconsistent test counts"):
            self.run_main()

    def test_duplicate_coding_suite_fails(self):
        write_report(self.dir, "com.phoneuse.coding.Phase3SafetyTest", 11)
        report = pathlib.Path(self.dir) / "TEST-com.phoneuse.coding.Phase3SafetyTest.xml"
        (pathlib.Path(self.dir) / "TEST-duplicate.xml").write_text(report.read_text())
        with self.assertRaisesRegex(AssertionError, "Duplicate coding test suite"):
            self.run_main()

    def test_optimized_python_keeps_report_gate(self):
        script = pathlib.Path(test_summary.__file__).resolve()
        result = subprocess.run([sys.executable, "-O", str(script), self.dir],
                                capture_output=True, text=True, check=False)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("No test reports", result.stderr)

    def test_missing_cli_argument_fails(self):
        with redirect_stdout(io.StringIO()):
            self.assertEqual(test_summary.main(["test_summary.py"]), 2)


if __name__ == "__main__":
    unittest.main()
