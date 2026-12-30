"""Static generated-source checks, not a substitute for Android compilation."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]


class GeneratedPruningTest(unittest.TestCase):
    def test_dependency_drift_pipeline_fails_closed(self):
        workflow = (ROOT / ".github/workflows/phase1-offline.yml").read_text()
        step = workflow.split("name: Compare resolved dependencies against reviewed pin", 1)[1].split("- name:", 1)[0]
        self.assertIn("set -o pipefail", step)
        self.assertLess(step.index("set -o pipefail"), step.index("release_checks.py dependencies"))
        check = subprocess.run(["bash", "-c", "set -o pipefail; false | tee /dev/null"])
        self.assertNotEqual(check.returncode, 0)

    def test_variants_omit_widgets_but_preserve_upstream_tests_and_work(self):
        variants = [
            ("phase1", "scripts/phase1/materialize.sh", []),
            ("mobiletest", "scripts/mobiletest/materialize.sh", []),
            ("mobileagent", "scripts/mobileagent/materialize.sh", []),
            ("release", "scripts/release/materialize.sh", ["10009", "1.0.9"]),
            ("core", "scripts/release/materialize_core.sh", ["10009", "1.0.9"]),
        ]
        with tempfile.TemporaryDirectory() as directory:
            for name, script, extra in variants:
                with self.subTest(variant=name):
                    dest = Path(directory) / name
                    subprocess.run(["python3", str(ROOT / "scripts/phase1/vendored_baseline.py"),
                                    "prepare", str(dest)], check=True, stdout=subprocess.DEVNULL)
                    subprocess.run(["bash", str(ROOT / script), str(dest), *extra],
                                   check=True, stdout=subprocess.DEVNULL)
                    app = dest / "app"
                    main = app / "src/main"
                    java = main / "java/com/phoneuse"
                    gradle = (app / "build.gradle.kts").read_text()
                    self.assertIn('apply(from = "agentsetu-dependency-locking.gradle.kts")', gradle)
                    lock = ROOT / "phase1/overlay/app/gradle.lockfile"
                    self.assertEqual((app / "gradle.lockfile").read_bytes(), lock.read_bytes())
                    self.assertIn('            signingConfig = null', gradle)
                    self.assertIn('if (providers.gradleProperty("agentsetuUnsignedDebug").orNull == "true") {\n'
                                  '            getByName("debug").signingConfig = null', gradle)
                    for implicit_signing_input in ("signingConfigs", "RELEASE_STORE_", "RELEASE_KEY_",
                                                   "keystore.properties", "java.util.Properties"):
                        self.assertNotIn(implicit_signing_input, gradle)
                    root_gradle = (dest / "build.gradle.kts").read_text()
                    root_lock = (dest / "buildscript-gradle.lockfile").read_text()
                    self.assertEqual(root_lock, (ROOT / "phase1/overlay/buildscript-gradle.lockfile").read_text())
                    plugin_inventory = (ROOT / "docs/audit/evidence/reviewed-build-plugins.tsv").read_text().splitlines()[1:]
                    expected = {":".join(row.split("\t")[1:]) + "=classpath" for row in plugin_inventory}
                    actual = {line for line in root_lock.splitlines() if not line.startswith("#") and line != "empty="}
                    self.assertEqual(expected, actual)
                    self.assertEqual(len(expected), 125)
                    self.assertIn("lockMode.set(org.gradle.api.artifacts.dsl.LockMode.STRICT)", root_gradle)
                    self.assertIn("resolutionStrategy.activateDependencyLocking()", root_gradle)

                    for pin in ("guava:33.7.2-jre", "commons-lang3:3.18.0", "jose4j:0.9.6",
                                "bcpkix-jdk18on:1.85", "bcprov-jdk18on:1.85",
                                "bcutil-jdk18on:1.85", "jdom2:2.0.6.1"):
                        self.assertIn(pin, root_gradle)
                        self.assertNotIn(pin, gradle)
                    self.assertIn("options.chatOutputCap", (java / "model/ChatCompletionsClient.kt").read_text())
                    self.assertNotIn("libs.compose.ui.text.google.fonts", gradle)
                    self.assertIn('implementation("androidx.core:core:1.19.0")', gradle)
                    self.assertIn('implementation("androidx.core:core-ktx:1.19.0")', gradle)
                    self.assertFalse((main / "res/values/font_certs.xml").exists())
                    theme = (java / "ui/theme/Theme.kt").read_text()
                    self.assertIn("PlexSans = FontFamily.SansSerif", theme)
                    self.assertIn("PlexMono = FontFamily.Monospace", theme)
                    self.assertFalse(any("androidx.compose.ui.text.googlefonts" in f.read_text()
                                         for f in java.rglob("*.kt")))
                    self.assertNotIn("libs.glance.", gradle)
                    self.assertIn("implementation(libs.work.runtime)", gradle)
                    self.assertNotIn("androidx.glance.", (main / "AndroidManifest.xml").read_text())
                    self.assertFalse(list((main / "res/xml").glob("widget_*_info.xml")))
                    self.assertFalse(any("import androidx.glance." in f.read_text() for f in java.rglob("*.kt")))
                    self.assertFalse((java / "widget/BriefWork.kt").exists())
                    self.assertFalse((java / "widget/WidgetSync.kt").exists())
                    self.assertTrue((java / "understand/UnderstandWorker.kt").is_file())
                    self.assertIn("WidgetPrompt? = null", (java / "widget/WidgetLinks.kt").read_text())
                    for name, source in [
                        ("agentsetu_own_license.txt", ROOT / "LICENSE"),
                        ("agentsetu_upstream_license.txt", ROOT / "vendor/openphoneuse/LICENSE"),
                        ("agentsetu_third_party_notices.txt", ROOT / "THIRD_PARTY_NOTICES")
                    ]:
                        self.assertEqual(source.read_bytes(), (main / "res/raw" / name).read_bytes())
                    self.assertIn("R.raw.aboutlibraries", (java / "coding/AgentSetuLicensesScreen.kt").read_text())
                    tests = "app/src/test/java/com/phoneuse/widget"
                    for original in (ROOT / "vendor/openphoneuse" / tests).glob("*.kt"):
                        self.assertEqual(original.read_bytes(), (dest / tests / original.name).read_bytes())
