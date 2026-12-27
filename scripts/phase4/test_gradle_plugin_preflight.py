"""Offline fixtures for narrowly scoped Gradle plugin resolution retry."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / "phase1" / "gradle_plugin_preflight.sh"
GRADLE = """#!/bin/bash
set -eu
printf '%s\\n' "$*" >> calls
count=$(wc -l < calls)
if [[ "$MODE" == unrelated ]]; then
    echo 'Unrelated Gradle configuration error'
    exit 17
fi
if [[ "$MODE" == success ]] || [[ ( "$MODE" == recover || "$MODE" == direct ) && "$count" -ge 2 ]]; then
    exit 0
fi
echo "Plugin [id: 'org.jetbrains.kotlin.plugin.compose', version: '2.5.0', apply: false] was not found"
if [[ "$MODE" == direct ]]; then
    echo "Plugin Repositories (could not resolve plugin artifact 'org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.5.0')"
else
    echo "Plugin Repositories (could not resolve plugin artifact 'org.jetbrains.kotlin.plugin.compose:org.jetbrains.kotlin.plugin.compose.gradle.plugin:2.5.0')"
fi
exit 23
"""

class GradlePreflightTest(unittest.TestCase):
    def run_fixture(self, mode):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            gradle = root / "gradlew"
            gradle.write_text(GRADLE)
            gradle.chmod(0o700)
            sleep = root / "sleep"
            sleep.write_text("#!/bin/bash\nexit 0\n")
            sleep.chmod(0o700)
            result = subprocess.run(["bash", str(SCRIPT)], cwd=root,
                                    env={**os.environ, "PATH": str(root)+":"+os.environ["PATH"], "MODE": mode},
                                    capture_output=True, text=True, timeout=10)
            return result.returncode, (root / "calls").read_text().splitlines()

    def test_success_calls_once(self):
        self.assertEqual(self.run_fixture("success"), (0, ["help --console=plain"]))

    def test_exact_resolution_error_retries_with_refresh(self):
        self.assertEqual(self.run_fixture("recover"), (0, ["help --console=plain", "help --console=plain --refresh-dependencies --no-daemon --info"]))

    def test_exact_direct_implementation_error_retries(self):
        self.assertEqual(self.run_fixture("direct"), (0, ["help --console=plain", "help --console=plain --refresh-dependencies --no-daemon --info"]))

    def test_unrelated_failure_preserves_exit_code(self):
        self.assertEqual(self.run_fixture("unrelated"), (17, ["help --console=plain"]))

    def test_persistent_resolution_failure_is_not_hidden(self):
        code, calls = self.run_fixture("persistent")
        self.assertEqual(code, 23)
        self.assertEqual(calls, ["help --console=plain"] + ["help --console=plain --refresh-dependencies --no-daemon --info"]*3)

if __name__ == "__main__":
    unittest.main()
