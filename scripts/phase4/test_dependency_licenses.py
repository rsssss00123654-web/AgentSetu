from pathlib import Path
import tempfile
import unittest

from dependency_licenses import (BUILD_PLUGIN_CROSSCHECKS, pom_licenses, report,
                                 reviewed_build_plugin_license)


class LicenseEvidenceTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.home = Path(temp.name)
        self.cache = self.home / "caches/modules-2/files-2.1"
        self.cache.mkdir(parents=True)
        self.coord = ("org.example", "library", "1.0")
        self.parent = ("org.example", "parent", "1.0")

    def pom(self, coord, inside, bucket="a"):
        path = self.cache.joinpath(*coord, bucket, "artifact.pom")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text('<project xmlns="http://maven.apache.org/POM/4.0.0">' + inside + '</project>')
        return path

    def test_direct_and_inherited_metadata(self):
        self.pom(self.parent, "<licenses><license><name>Apache-2.0</name><url>https://example.org/license</url></license></licenses>")
        self.pom(self.coord, "<parent><groupId>org.example</groupId><artifactId>parent</artifactId><version>1.0</version></parent>")
        licenses, evidence, status = pom_licenses(self.cache, self.coord)
        self.assertEqual(status, "INHERITED_POM")
        self.assertEqual(licenses, [("Apache-2.0", "https://example.org/license")])
        self.assertEqual(len(evidence), 2)
        self.assertEqual(len(evidence[0]["pomSha256"]), 64)
        self.assertEqual(pom_licenses(self.cache, self.parent)[2], "DIRECT_POM")

    def test_conflicting_poms_and_invalid_xml_not_accepted(self):
        self.pom(self.coord, "<licenses><license><name>MIT</name></license></licenses>")
        self.pom(self.coord, "<licenses><license><name>Apache-2.0</name></license></licenses>", "b")
        self.assertEqual(pom_licenses(self.cache, self.coord)[2], "CONFLICTING_POMS")
        self.pom(self.parent, "").write_text("<!DOCTYPE bad><project/>")
        self.assertEqual(pom_licenses(self.cache, self.parent)[2], "INVALID_POM")

    def test_parent_not_literal_and_missing_are_visible(self):
        self.pom(self.coord, "<parent><groupId>org.example</groupId><artifactId>parent</artifactId><version>${version}</version></parent>")
        self.assertEqual(pom_licenses(self.cache, self.coord)[2], "UNRESOLVED_PARENT_COORDINATE")
        self.assertEqual(pom_licenses(self.cache, self.parent)[2], "POM_NOT_CACHED")
        self.assertEqual(pom_licenses(self.cache, ("..", "a", "1"))[2], "INVALID_POM")

    def test_buildscript_metadata_is_separate_from_release(self):
        from release_checks import BUILD_CONFIGS
        inv = self.home / "plugins.tsv"
        inv.write_text("configuration\tgroup\tmodule\tversion\n"
                       "rootBuildscriptClasspath\torg.example\tlibrary\t1.0\n")
        result = report(inv, self.home, BUILD_CONFIGS)
        self.assertEqual(result["coordinatesWithoutPomLicense"], ["org.example:library:1.0"])
        self.assertEqual(result["releaseCoordinatesWithoutPomLicense"], [])
        self.assertEqual(result["entries"][0]["configurations"], ["rootBuildscriptClasspath"])
        self.assertEqual(result["buildPluginCoordinatesWithoutReviewedLicense"], ["org.example:library:1.0"])
        self.assertEqual(result["reviewedBuildPluginLicenseCrossChecks"], [])

    def test_reviewed_missing_plugin_metadata_matches_only_exact_pom(self):
        for coord, digest in BUILD_PLUGIN_CROSSCHECKS.items():
            entry = {"coordinate": coord, "configurations": ["rootBuildscriptClasspath"],
                     "licenses": [], "status": "NO_LICENSE_DECLARATION",
                     "pomEvidence": [{"coordinate": coord, "pomSha256": digest}]}
            matched = reviewed_build_plugin_license(entry)
            self.assertEqual(matched["licenseId"], "Apache-2.0")
            self.assertEqual(matched["coordinate"], coord)
            for change in (
                {"coordinate": coord.replace("15.3.0", "15.3.1")},
                {"pomEvidence": [{"coordinate": coord, "pomSha256": "0" * 64}]},
                {"pomEvidence": []}, {"status": "CONFLICTING_POMS"},
                {"configurations": ["releaseRuntimeClasspath"]},
                {"licenses": [["MIT", "https://example.org"]]},
            ):
                self.assertIsNone(reviewed_build_plugin_license(dict(entry, **change)))


    def test_inventory_preserves_scopes_and_never_claims_clearance(self):
        inv = self.home / "resolved.tsv"
        inv.write_text("configuration\tgroup\tmodule\tversion\n" + "".join(
            f"{c}\torg.example\tlibrary\t1.0\n" for c in
            ("debugRuntimeClasspath", "releaseRuntimeClasspath", "debugUnitTestRuntimeClasspath")))
        result = report(inv, self.home)
        self.assertEqual(result["uniqueCoordinates"], 1)
        self.assertEqual(result["releaseCoordinatesWithoutPomLicense"], ["org.example:library:1.0"])
        self.assertFalse(result["licenseClearance"])
