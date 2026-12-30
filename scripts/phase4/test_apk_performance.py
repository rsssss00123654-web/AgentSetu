import hashlib
from pathlib import Path
import tempfile
import unittest
import zipfile

from apk_performance import apk_metrics, compare_baseline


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


    def test_baseline_delta_and_growth_gate(self):
        baseline = {"source": "a" * 40, "apkSha256": "b" * 64, "apkBytes": 5_000_000,
                    "groups": {"dex": {"entries": 1, "compressedBytes": 3, "uncompressedBytes": 7}}}
        current = {"apkBytes": 6_100_000, "groups": {"dex": {"entries": 2, "compressedBytes": 5, "uncompressedBytes": 6}}}
        comparison = compare_baseline(current, baseline)
        self.assertEqual(comparison["apkDeltaBytes"], 1_100_000)
        self.assertFalse(comparison["withinGrowthBudget"])
        self.assertEqual(comparison["groupDeltas"]["dex"], {"entries": 1, "compressedBytes": 2, "uncompressedBytes": -1})
        current["apkBytes"] = 5_000_001
        self.assertTrue(compare_baseline(current, baseline)["withinGrowthBudget"])
        with self.assertRaises(ValueError):
            compare_baseline(current, {**baseline, "source": "bad"})
