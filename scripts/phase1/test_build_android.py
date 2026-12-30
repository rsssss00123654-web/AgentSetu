"""Check the release entry point without invoking Gradle or signing."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]


class BuildAndroidTest(unittest.TestCase):
    def test_unsigned_release_requires_version_and_rejects_extra_tasks(self):
        for variant in ("unsigned-stable", "unsigned-core"):
            for args in ([], ["10009"], ["10009", "1.0.9", "assembleDebug"]):
                with self.subTest(variant=variant, args=args), tempfile.TemporaryDirectory() as directory:
                    dest = Path(directory) / "build"
                    result = subprocess.run(
                        ["bash", str(ROOT / "scripts/build_android.sh"), variant, str(dest), *args],
                        capture_output=True, text=True, check=False,
                    )
                    self.assertEqual(result.returncode, 2)
                    self.assertIn("require VERSION_CODE and VERSION_NAME", result.stderr)
                    self.assertFalse(dest.exists())

    def test_preview_workflows_assemble_unsigned_debug_candidates(self):
        for workflow in ("phase1-offline", "mobileagent-preview", "mobiletest-preview"):
            with self.subTest(workflow=workflow):
                source = (ROOT / f".github/workflows/{workflow}.yml").read_text()
                assemble = [line for line in source.splitlines() if "assembleDebug" in line]
                self.assertEqual(len(assemble), 1)
                self.assertIn("-PagentsetuUnsignedDebug=true", assemble[0])
                self.assertIn("/outputs/apk/debug/*-unsigned.apk", source)

    def test_emulator_signing_jobs_require_explicit_dispatch(self):
        for workflow in ("stable-release", "core-release"):
            with self.subTest(workflow=workflow):
                source = (ROOT / f".github/workflows/{workflow}.yml").read_text()
                self.assertIn("        type: boolean\n        default: false",
                              source.split("      preview_install:\n", 1)[1].split("      publish:", 1)[0])
                sign_job, preview_job = source.split("  sign:\n", 1)[1].split("  preview-install:\n", 1)
                self.assertEqual(sign_job.splitlines()[0].strip(),
                                 "if: github.event_name == 'workflow_dispatch' && inputs.publish == true && "
                                 "github.ref == 'refs/heads/main'")
                self.assertIn("environment: agentsetu-release", sign_job)
                self.assertIn("AGENTSETU_REQUIRE_TRUSTED_CHECKSUMS: ${{ github.event_name == 'workflow_dispatch' && inputs.publish == true }}", source)
                self.assertIn("needs: build", sign_job)
                guard = preview_job.splitlines()[0].strip()
                self.assertEqual(guard, "if: github.event_name == 'workflow_dispatch' && "
                                        "inputs.preview_install == true && inputs.publish != true")
                preview_job, signed_install = preview_job.split("  signed-install:\n", 1)
                expected_apis = "api: [" + ", ".join(map(str, range(30, 37))) + "]"
                self.assertIn(expected_apis, preview_job)
                self.assertIn(expected_apis, signed_install.split("  publish:\n", 1)[0])
                self.assertIn("apksigner", preview_job)

    def test_pristine_upstream_default_checks_do_not_assemble_debug(self):
        workflow = (ROOT / ".github/workflows/phase0-baseline.yml").read_text()
        self.assertIn("github.event_name == 'workflow_dispatch' && inputs.build_signed_debug",
                      workflow)
        script = (ROOT / "scripts/phase0/verify_baseline.sh").read_text()
        self.assertIn('case "${3:-checks-only}" in', script)
        self.assertEqual([line.strip() for line in script.splitlines() if "assembleDebug" in line],
                         ["signed-debug) build_tasks+=(assembleDebug) ;;"])
