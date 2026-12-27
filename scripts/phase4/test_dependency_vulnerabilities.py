import unittest
from dependency_vulnerabilities import scan_inventory


class DependencyVulnerabilityTest(unittest.TestCase):
    def setUp(self):
        self.rows = {
            ("debugRuntimeClasspath", "g", "artifact", "1.0"),
            ("releaseRuntimeClasspath", "g", "artifact", "1.0"),
            ("debugUnitTestRuntimeClasspath", "g", "test", "2.0"),
        }

    def test_exact_coordinates_and_scope(self):
        def fake(queries):
            self.assertEqual(queries, [
                {"package": {"ecosystem": "Maven", "name": "g:artifact"}, "version": "1.0"},
                {"package": {"ecosystem": "Maven", "name": "g:test"}, "version": "2.0"},
            ])
            return {"results": [{"vulns": [{"id": "GHSA-fixture-1"}]}, {}]}
        result = scan_inventory(self.rows, fake)
        self.assertEqual(result["status"], "ADVISORIES_FOUND")
        self.assertEqual(result["queriedCoordinates"], 2)
        self.assertEqual(result["findings"][0]["configurations"],
                         ["debugRuntimeClasspath", "releaseRuntimeClasspath"])
        self.assertFalse(result["securityClearance"])

    def test_empty_results_are_not_security_clearance(self):
        result = scan_inventory(self.rows, lambda q: {"results": [{} for _ in q]})
        self.assertEqual(result["status"], "NO_OSV_MATCHES")
        self.assertFalse(result["securityClearance"])

    def test_pagination_keeps_coordinate_identity(self):
        calls = []
        def fake(queries):
            calls.append(queries)
            if len(calls) == 1:
                return {"results": [{"vulns": [{"id": "first"}], "next_page_token": "page"}, {}]}
            self.assertEqual(queries, [{"package": {"ecosystem": "Maven", "name": "g:artifact"},
                                        "version": "1.0", "page_token": "page"}])
            return {"results": [{"vulns": [{"id": "next"}, {"id": "first"}]}]}
        result = scan_inventory(self.rows, fake)
        self.assertEqual(result["findings"][0]["advisoryIds"], ["first", "next"])

    def test_partial_and_malformed_responses_never_pass(self):
        for reply in ({"results": [{}]}, {"results": [None, {}]},
                      {"results": [{"vulns": [{"id": "bad id"}]}, {}]},
                      {"results": [{"unknown": True}, {}]}):
            with self.subTest(reply=reply), self.assertRaises(ValueError):
                scan_inventory(self.rows, lambda _: reply)
        with self.assertRaises(ValueError):
            scan_inventory(self.rows, lambda q: {"results": [{"next_page_token": "same"} for _ in q]})


if __name__ == "__main__":
    unittest.main()
