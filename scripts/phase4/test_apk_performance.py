import hashlib
from pathlib import Path
import tempfile
import unittest
import zipfile

from apk_performance import apk_metrics


class ApkMetricsTests(unittest.TestCase):
    def test_measures_only_zip_entry_sizes_and_binds_exact_apk(self):
        with tempfile.TemporaryDirectory() as tmp:
            apk = Path(tmp) / "fixture.apk"
            with zipfile.ZipFile(apk, "w", compression=zipfile.ZIP_DEFLATED) as archive:
                archive.writestr("classes.dex", b"x" * 200)
                archive.writestr("lib/arm64-v8a/fixture.so", b"y" * 100)
                archive.writestr("res/layout/main.xml", b"<fixture />")
            m = apk_metrics(apk, "a" * 40)
            self.assertEqual(m["apkSha256"], hashlib.sha256(apk.read_bytes()).hexdigest())
            self.assertEqual(m["apkBytes"], apk.stat().st_size)
            self.assertEqual(m["groups"]["dex"]["uncompressedBytes"], 200)
            self.assertEqual(m["groups"]["native/arm64-v8a"]["entries"], 1)
            self.assertGreater(m["archiveOverheadBytes"], 0)
