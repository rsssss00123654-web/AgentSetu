import hashlib
from pathlib import Path
import tempfile
import unittest

from dependency_sbom import sbom


class DependencySbomTest(unittest.TestCase):
    def test_build_components_bind_inventory_and_commit(self):
        with tempfile.TemporaryDirectory() as raw:
            inventory = Path(raw) / "resolved.tsv"
            inventory.write_text("configuration\tgroup\tmodule\tversion\n"
                                 "rootBuildscriptClasspath\tfixture.group\tbase\t1.2+test\n")
            digest = hashlib.sha256(inventory.read_bytes()).hexdigest()
            result = sbom(inventory, "a" * 40, build_plugins=True)
            self.assertEqual(result["specVersion"], "1.6")
            self.assertEqual(result["metadata"]["component"]["version"], "a" * 40)
            self.assertIn({"name": "agentsetu:inventory:sha256", "value": digest}, result["metadata"]["properties"])
            self.assertEqual(result["components"][0]["purl"], "pkg:maven/fixture.group/base@1.2%2Btest")
            with self.assertRaises(ValueError):
                sbom(inventory, "main", build_plugins=True)
            with self.assertRaises(ValueError):
                sbom(inventory, "a" * 40, build_plugins=False)
