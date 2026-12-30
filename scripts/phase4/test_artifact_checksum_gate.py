import tempfile
import unittest
from pathlib import Path

from artifact_checksum_gate import HEADER, check, read_manifest


class ArtifactChecksumGateTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.rows = [
            ["releaseRuntimeClasspath", "example", "app", "1.0", "app-1.0.aar", "12", "a"*64],
            ["rootBuildscriptClasspath", "example", "plugin", "2.0", "plugin-2.0.jar", "20", "b"*64],
        ]

    def manifest(self, name, rows):
        path = self.root / name
        path.write_text("\t".join(HEADER) + "\n" + "\n".join("\t".join(row) for row in rows) + "\n")
        return path

    def test_unsigned_evidence_allowed_but_release_requires_reviewed_hashes(self):
        actual = self.manifest("actual", self.rows)
        self.assertEqual(check(actual)["status"], "EVIDENCE_ONLY")
        self.assertFalse(check(actual, require_trusted=True)["accepted"])
        self.assertTrue(check(actual, self.manifest("trusted", self.rows), True)["accepted"])

    def test_changed_bytes_and_missing_or_added_artifacts_fail(self):
        actual = self.manifest("actual", self.rows)
        different = [row[:] for row in self.rows]
        different[0][6] = "c"*64
        different.append(["rootBuildscriptClasspath", "example", "extra", "1", "extra.jar", "1", "d"*64])
        report = check(actual, self.manifest("trusted", different))
        self.assertFalse(report["accepted"])
        self.assertEqual(len(report["changed"]), 1)
        self.assertEqual(len(report["missing"]), 1)

    def test_duplicate_path_and_partial_config_are_rejected(self):
        for rows in ([self.rows[0]], self.rows + [self.rows[0]], [self.rows[0][:-3] + ["../outside", "20", "a"*64], self.rows[1]]):
            with self.subTest(rows=rows), self.assertRaises(ValueError):
                read_manifest(self.manifest("invalid", rows))
