"""Regression against silently path-skipped/ambiguous required CI job names."""
import json
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]


class RequiredCITest(unittest.TestCase):
    def test_all_required_workflows_run_for_pr_and_main_push(self):
        policy = json.loads((ROOT / "docs/audit/evidence/required-ci-checks.json").read_text())
        self.assertEqual(policy["branch"], "main")
        self.assertEqual(len(policy["checks"]), 10)
        checks = [check for jobs in policy["checks"].values() for check in jobs]
        self.assertEqual(len(checks), len(set(checks)))
        for filename, required in policy["checks"].items():
            with self.subTest(workflow=filename):
                content = (ROOT / ".github/workflows" / filename).read_text()
                triggers = content.split("on:\n", 1)[1].split("\n\n", 1)[0]
                self.assertIn("  pull_request:", triggers)
                self.assertIn("  push:\n    branches: ['main']", triggers)
                self.assertNotIn("paths:", triggers)
                self.assertNotIn("paths-ignore:", triggers)
                jobs = content.split("\njobs:\n", 1)[1]
                declarations = list(re.finditer(r"^  ([a-zA-Z0-9_-]+):\s*$", jobs, re.M))
                found = {}
                for i, declaration in enumerate(declarations):
                    body = jobs[declaration.end():declarations[i+1].start() if i+1 < len(declarations) else len(jobs)]
                    explicit = re.search(r"^    name: ([a-zA-Z0-9_-]+)$", body, re.M)
                    name = explicit.group(1) if explicit else declaration.group(1)
                    found[name] = body
                for check in required:
                    self.assertIn(check, found)
                    self.assertNotRegex(found[check], r"(?m)^    (if|continue-on-error):")


if __name__ == "__main__":
    unittest.main()
