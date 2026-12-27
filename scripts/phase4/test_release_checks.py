import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from release_checks import BUILD_CONFIGS, apk_evidence, dependency_report, scan_file, scan_tracked, read_inventory


class ReleaseChecksTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)

    def write(self, name, value):
        p = self.root / name
        p.write_text(value)
        return p

    def inventory(self, name, version="1.0"):
        return self.write(name, "configuration\tgroup\tmodule\tversion\n" +
                          "".join(f"{c}\torg.example\tlib\t{version}\n" for c in
                          ("debugRuntimeClasspath", "releaseRuntimeClasspath", "debugUnitTestRuntimeClasspath")))

    def test_matching_inventory_not_clearance(self):
        baseline = self.inventory("baseline")
        actual = self.inventory("actual")
        pom = self.write("pom", json.dumps([{"group": "org.example", "module": "lib", "version": "1.0",
                                            "pom_license_declarations": [["MIT", "example"]]}]))
        report = dependency_report(baseline, actual, pom, self.write("cross", "[]"))
        self.assertFalse(report["added"] or report["removed"] or report["coordinates_without_recorded_license"])
        self.assertFalse(report["license_clearance"])

    def test_drift_and_unknown_license(self):
        report = dependency_report(self.inventory("base"), self.inventory("new", "2.0"),
                                   self.write("pom", "[]"), self.write("cross", "[]"))
        self.assertEqual(len(report["added"]), 3)
        self.assertEqual(len(report["removed"]), 3)
        self.assertEqual(report["coordinates_without_recorded_license"], [("org.example", "lib", "2.0")])

    def test_only_exact_planned_map_removal_is_accepted(self):
        actual = self.inventory("actual")
        historical = actual.read_text() + "".join(
            f"{c}\torg.osmdroid\tosmdroid-android\t6.1.20\n"
            for c in ("debugRuntimeClasspath", "releaseRuntimeClasspath", "debugUnitTestRuntimeClasspath"))
        baseline = self.write("historical", historical)
        report = dependency_report(baseline, actual, self.write("pom", "[]"), self.write("cross", "[]"))
        self.assertFalse(report["added"] or report["removed"])
        self.assertEqual(len(report["planned_pruned_rows"]), 3)
        unchanged = dependency_report(baseline, baseline, self.write("pom", "[]"), self.write("cross", "[]"))
        self.assertEqual(len(unchanged["added"]), 3)

    def test_only_exact_play_services_pruning_is_accepted(self):
        configs = ("debugRuntimeClasspath", "releaseRuntimeClasspath", "debugUnitTestRuntimeClasspath")
        actual = self.inventory("actual")
        baseline = self.write("baseline", actual.read_text() + "".join(
            f"{c}\tcom.google.android.gms\t{m}\t{v}\n" for c in configs
            for m, v in (("play-services-location", "21.4.0"), ("play-services-base", "18.9.0"),
                         ("play-services-basement", "18.9.0"), ("play-services-tasks", "18.4.0"))))
        pom, cross = self.write("pom", "[]"), self.write("cross", "[]")
        report = dependency_report(baseline, actual, pom, cross)
        self.assertFalse(report["added"] or report["removed"])
        self.assertEqual(len(report["planned_pruned_rows"]), 12)
        actual.write_text(actual.read_text() + "releaseRuntimeClasspath\tcom.google.android.gms\tplay-services-base\t18.9.0\n")
        self.assertTrue(dependency_report(baseline, actual, pom, cross)["added"])

    def test_only_exact_glance_pruning_is_accepted(self):
        configs = ("debugRuntimeClasspath", "releaseRuntimeClasspath", "debugUnitTestRuntimeClasspath")
        actual = self.inventory("actual")
        common = actual.read_text()
        coords = [("androidx.glance", n, "1.2.0") for n in (
            "glance", "glance-appwidget", "glance-appwidget-external-protobuf",
            "glance-appwidget-proto", "glance-material3")]
        coords.append(("androidx.core", "core-remoteviews", "1.1.0"))
        retained = "".join(f"{c}\tandroidx.work\twork-runtime\t2.12.0\n" for c in configs)
        actual.write_text(common + retained)
        baseline = self.write("baseline", common + retained + "".join(
            f"{c}\t{g}\t{m}\t{v}\n" for c in configs for g,m,v in coords))
        pom, cross = self.write("pom", "[]"), self.write("cross", "[]")
        report = dependency_report(baseline, actual, pom, cross)
        self.assertFalse(report["added"] or report["removed"])
        self.assertEqual(len(report["planned_pruned_rows"]), 18)
        actual.write_text(common)
        self.assertEqual(len(dependency_report(baseline, actual, pom, cross)["removed"]), 3)

    def test_only_exact_downloadable_font_pruning_is_accepted(self):
        configs = ("debugRuntimeClasspath", "releaseRuntimeClasspath", "debugUnitTestRuntimeClasspath")
        actual = self.inventory("actual")
        baseline = self.write("baseline", actual.read_text() + "".join(
            f"{c}\tandroidx.compose.ui\tui-text-google-fonts\t1.12.1\n" for c in configs))
        pom, cross = self.write("pom", "[]"), self.write("cross", "[]")
        report = dependency_report(baseline, actual, pom, cross)
        self.assertFalse(report["added"] or report["removed"])
        self.assertEqual(len(report["planned_pruned_rows"]), 3)
        self.assertEqual(len(dependency_report(baseline, baseline, pom, cross)["added"]), 3)
        other_version = self.write("other", baseline.read_text().replace("1.12.1", "1.12.2"))
        self.assertEqual(len(dependency_report(other_version, actual, pom, cross)["removed"]), 3)

    def test_only_exact_jackson_upgrade_is_accepted(self):
        configs = ("debugRuntimeClasspath", "releaseRuntimeClasspath", "debugUnitTestRuntimeClasspath")
        common = self.inventory("common").read_text()
        baseline = self.write("baseline", common + "".join(
            f"{c}\tcom.fasterxml.jackson.core\t{m}\t2.19.4\n"
            for c in configs for m in ("jackson-databind", "jackson-annotations")))
        actual = self.write("actual", baseline.read_text().replace("jackson-databind\t2.19.4", "jackson-databind\t2.21.10")
                            .replace("jackson-annotations\t2.19.4", "jackson-annotations\t2.21"))
        pom, cross = self.write("pom", "[]"), self.write("cross", "[]")
        report = dependency_report(baseline, actual, pom, cross)
        self.assertFalse(report["added"] or report["removed"])
        self.assertEqual(len(report["planned_upgrades"]), 6)
        self.assertIn(("com.fasterxml.jackson.core", "jackson-databind", "2.21.10"),
                      report["coordinates_without_recorded_license"])
        self.assertTrue(dependency_report(baseline, baseline, pom, cross)["added"])
        actual.write_text(actual.read_text().replace("2.21.10", "2.21.11"))
        self.assertTrue(dependency_report(baseline, actual, pom, cross)["added"])

    def test_only_exact_opentelemetry_upgrade_is_accepted(self):
        configs = ("debugRuntimeClasspath", "releaseRuntimeClasspath", "debugUnitTestRuntimeClasspath")
        common = self.inventory("common").read_text()
        baseline = self.write("baseline", common + "".join(
            f"{c}\tio.opentelemetry\t{m}\t1.62.0\n"
            for c in configs for m in ("opentelemetry-api", "opentelemetry-common", "opentelemetry-context")))
        actual = self.write("actual", baseline.read_text().replace("1.62.0", "1.67.0"))
        pom, cross = self.write("pom", "[]"), self.write("cross", "[]")
        report = dependency_report(baseline, actual, pom, cross)
        self.assertFalse(report["added"] or report["removed"])
        self.assertEqual(len(report["planned_upgrades"]), 9)
        actual.write_text(actual.read_text().replace("opentelemetry-common\t1.67.0", "opentelemetry-common\t1.62.0"))
        self.assertTrue(dependency_report(baseline, actual, pom, cross)["added"])

    def test_buildscript_scope_requires_explicit_schema(self):
        inv = self.write("plugins", "configuration\tgroup\tmodule\tversion\n"
                         "rootBuildscriptClasspath\torg.example\tplugin\t1.0\n")
        with self.assertRaises(ValueError):
            read_inventory(inv)
        self.assertEqual(read_inventory(inv, BUILD_CONFIGS),
                         {("rootBuildscriptClasspath", "org.example", "plugin", "1.0")})
        with self.assertRaises(ValueError):
            read_inventory(self.inventory("runtime"), BUILD_CONFIGS)

    def test_missing_configuration_fails(self):
        with self.assertRaises(ValueError):
            read_inventory(self.write("bad", "configuration\tgroup\tmodule\tversion\n"))

    def test_secret_rules_do_not_return_material(self):
        token = b"gh" + b"p_" + b"z" * 36
        self.assertEqual(scan_file("notes.txt", token), ["github-token"])
        self.assertEqual(scan_file("release.jks", b"x"), ["credential-file"])
        self.assertEqual(scan_file("notes.txt", b"ACCESS_TOKEN"), [])

    def test_scan_uses_committed_tree(self):
        def git(*args):
            subprocess.run(["git", "-C", str(self.root), *args], check=True, stdout=subprocess.DEVNULL,
                           stderr=subprocess.DEVNULL)
        git("init")
        self.write("keystore.properties", "fixture")
        git("add", ".")
        git("-c", "user.name=fixture", "-c", "user.email=fixture@example.invalid", "commit", "-m", "fixture")
        (self.root / "keystore.properties").unlink()
        self.assertEqual(scan_tracked(self.root), [{"path": "keystore.properties", "rules": ["credential-file"]}])

    def test_apk_evidence_bound_to_commit(self):
        p = self.write("preview.apk", "fixture")
        result = apk_evidence(p, "a" * 40)
        self.assertEqual(result["sha256"], hashlib.sha256(b"fixture").hexdigest())
        self.assertFalse(result["release_approved"])
        self.assertFalse(result["device_verified"])
        with self.assertRaises(ValueError):
            apk_evidence(p, "main")

    def test_apk_symlink_rejected(self):
        p = self.write("preview.apk", "fixture")
        link = self.root / "other.apk"
        link.symlink_to(p)
        with self.assertRaises(ValueError):
            apk_evidence(link, "a" * 40)


if __name__ == "__main__":
    unittest.main()
