from pathlib import Path
import tempfile
import unittest

from set_release_identity import APP_PREFIX, set_release_identity


class ReleaseIdentityTests(unittest.TestCase):
    def test_applies_stable_identity_without_renaming_the_accessibility_service(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            main = root / "app/src/main"
            main.mkdir(parents=True)
            gradle = root / "app/build.gradle.kts"
            gradle.write_text(f'applicationId = "{APP_PREFIX}.mobiletest.mobileagent"\nversionCode = 1\nversionName = "0.1.0-dev"\n')
            manifest = main / "AndroidManifest.xml"
            source = '<application android:label="AgentSetu Mobile Agent"><service android:label="AgentSetu Mobile Agent" /></application>'
            manifest.write_text(source)
            with self.assertRaises(ValueError):
                set_release_identity(root, "stable", "10003", "1.0.4")
            self.assertEqual(manifest.read_text(), source)
            set_release_identity(root, "stable", "10003", "1.0.3")
            self.assertIn(f'applicationId = "{APP_PREFIX}.mobileagent"', gradle.read_text())
            self.assertIn('<application android:label="AgentSetu">', manifest.read_text())
            self.assertIn('<service android:label="AgentSetu Mobile Agent" />', manifest.read_text())
