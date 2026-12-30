import os
from pathlib import Path
import subprocess
import sys
import unittest


class DispatchBindingTest(unittest.TestCase):
    def test_reviewed_commit_must_match_before_workflow_execution(self):
        workflows = Path(__file__).resolve().parents[2] / ".github" / "workflows"
        for name in ("agentsetu-coding-runner", "agentsetu-runner-fixture"):
            source = (workflows / f"{name}.yml").read_text()
            snippet = source.split("python3 - <<'PY'\n", 1)[1].split("\n          PY", 1)[0]
            program = "\n".join(line.removeprefix(" " * 10) for line in snippet.splitlines())
            env = {**os.environ, "ACTOR": "owner", "OWNER": "owner", "TRIGGER_ACTOR": "owner",
                   "REF": "refs/heads/feat/example", "REQUEST_ID": "00000000-0000-0000-0000-000000000001",
                   "GOAL": "Fixture", "ACTUAL_SHA": "a" * 40}
            for sha, succeeds in (("a" * 40, True), ("b" * 40, False), ("main", False)):
                with self.subTest(workflow=name, reviewed_commit=sha):
                    result = subprocess.run([sys.executable, "-I", "-c", program],
                                            env={**env, "EXPECTED_SHA": sha}, capture_output=True)
                    self.assertEqual(result.returncode == 0, succeeds, result.stderr)
