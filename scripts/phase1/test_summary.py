#!/usr/bin/env python3
"""Aggregate JUnit reports; fail if the offline suite is missing or failed."""
import pathlib
import sys
import xml.etree.ElementTree as ET

reports = list(pathlib.Path(sys.argv[1]).glob("TEST-*.xml"))
assert reports, "No test reports"
totals = dict.fromkeys(("tests", "failures", "errors", "skipped"), 0)
offline = 0
safety = 0
for report in reports:
    suite = ET.parse(report).getroot()
    assert suite.tag == "testsuite", report.name
    for name in totals:
        totals[name] += int(suite.attrib.get(name, "0"))
    if suite.attrib.get("name", "").startswith("com.phoneuse.coding."):
        offline += int(suite.attrib["tests"])
    if suite.attrib.get("name") == "com.phoneuse.coding.Phase3SafetyTest":
        safety += int(suite.attrib["tests"])
print(f"Unit test results: {totals}; AgentSetu offline cases: {offline}")
assert safety >= 11, "Phase 3 safety suite missing or incomplete"
assert offline >= 37, "AgentSetu test suite missing or incomplete"
assert totals["failures"] == totals["errors"] == 0
