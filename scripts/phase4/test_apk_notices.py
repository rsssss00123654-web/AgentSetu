import json
from pathlib import Path
import tempfile
import unittest
import zipfile
from apk_notices import ATTRIBUTION_FILES, notice_report


class ApkNoticesTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.about = self.root / "aboutlibraries.json"
        self.data = {"libraries": [{"uniqueId": "org.example:library", "artifactVersion": "1",
                                    "licenses": ["MIT"]}],
                     "licenses": {"MIT": {"content": "fixture license"}}}
        for name in ATTRIBUTION_FILES:
            (self.root / name).write_text("fixture " + name)
        self.apk = self.root / "fixture.apk"

    def package(self, omit=None):
        self.about.write_text(json.dumps(self.data))
        with zipfile.ZipFile(self.apk, "w") as z:
            for idx, path in enumerate([self.about, *(self.root / n for n in ATTRIBUTION_FILES)]):
                if path.name != omit:
                    z.writestr(f"res/raw/renamed-{idx}", path.read_bytes())

    def test_checks_exact_bytes_even_with_optimized_names(self):
        self.package()
        result = notice_report(self.apk, self.about, self.root)
        self.assertEqual(result["generatedLibraries"], 1)
        self.assertEqual(len(result["packaged"]), 4)
        self.assertFalse(result["licenseClearance"])

    def test_missing_packaged_notice_fails(self):
        self.package(omit=ATTRIBUTION_FILES[0])
        with self.assertRaisesRegex(ValueError, "missing from APK"):
            notice_report(self.apk, self.about, self.root)

    def test_missing_dependency_license_text_fails(self):
        self.data["licenses"]["MIT"]["content"] = ""
        self.package()
        with self.assertRaisesRegex(ValueError, "lacks bundled text"):
            notice_report(self.apk, self.about, self.root)
