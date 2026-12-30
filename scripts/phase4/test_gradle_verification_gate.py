import tempfile
import unittest
from pathlib import Path
from gradle_verification_gate import install, read_metadata

BASE = '''<verification-metadata xmlns="https://schema.gradle.org/dependency-verification">
<configuration><verify-metadata>true</verify-metadata><verify-signatures>false</verify-signatures></configuration>
<components><component group="g" name="m" version="1">
<artifact name="m-1.jar"><sha256 value="{digest}"/></artifact>
<artifact name="m-1.pom"><sha256 value="{digest}"/></artifact>
</component></components></verification-metadata>'''.format(digest="a"*64)


class GradleVerificationGateTest(unittest.TestCase):
    def setUp(self):
        tmp=tempfile.TemporaryDirectory(); self.addCleanup(tmp.cleanup)
        self.root=Path(tmp.name); self.xml=self.root/"trusted.xml"; self.xml.write_text(BASE)
        self.tsv=self.root/"trusted.tsv"
        self.tsv.write_text("configuration\tgroup\tmodule\tversion\tfile\tbytes\tsha256\n" +
            "".join(f"{c}\tg\tm\t1\tm-1.jar\t1\t{'a'*64}\n" for c in ("releaseRuntimeClasspath","rootBuildscriptClasspath")))
        self.build=self.root/"build"; (self.build/"gradle").mkdir(parents=True)

    def test_reviewed_verified_metadata_precedes_execution(self):
        self.assertEqual(install(self.xml,self.tsv,self.build)["status"],"INSTALLED_REVIEWED_METADATA")
        self.assertEqual((self.build/"gradle/verification-metadata.xml").read_text(),BASE)
        with self.assertRaises(ValueError):
            install(self.xml,self.tsv,self.build)

    def test_missing_or_mismatched_binary_refuses_install(self):
        self.tsv.write_text(self.tsv.read_text().replace("a"*64,"b"*64))
        with self.assertRaises(ValueError):
            install(self.xml,self.tsv,self.build)
        self.assertFalse((self.build/"gradle/verification-metadata.xml").exists())

    def test_per_component_metadata_and_cross_configuration_identity_required(self):
        self.xml.write_text(BASE.replace("</components>", '<component group="g" name="other" version="2">'
            '<artifact name="other-2.jar"><sha256 value="' + "b"*64 + '"/></artifact></component></components>'))
        with self.tsv.open("a") as f:
            f.write(f"releaseRuntimeClasspath\tg\tother\t2\tother-2.jar\t1\t{'b'*64}\n")
        with self.assertRaisesRegex(ValueError, "lacks an exact POM"):
            install(self.xml, self.tsv, self.build)
        self.xml.write_text(BASE)
        self.tsv.write_text("configuration\tgroup\tmodule\tversion\tfile\tbytes\tsha256\n" +
            f"releaseRuntimeClasspath\tg\tm\t1\tm-1.jar\t1\t{'a'*64}\n" +
            f"rootBuildscriptClasspath\tg\tm\t1\tm-1.jar\t2\t{'a'*64}\n")
        with self.assertRaisesRegex(ValueError, "Inconsistent reviewed artifact"):
            install(self.xml, self.tsv, self.build)
        self.assertFalse((self.build/"gradle/verification-metadata.xml").exists())

    def test_exclusions_unverified_metadata_and_dtd_rejected(self):
        for xml in (BASE.replace("true","false"), BASE.replace("</configuration>","<trusted-artifacts/></configuration>"),
                    BASE.replace("</artifact>","<sha256 value=\""+("b"*64)+"\"/></artifact>"),
                    "<!DOCTYPE x>"+BASE, BASE.replace("m-1.pom","other.jar")):
            self.xml.write_text(xml)
            with self.subTest(xml=xml[:80]), self.assertRaises(ValueError):
                read_metadata(self.xml)
