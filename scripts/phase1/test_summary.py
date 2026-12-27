#!/usr/bin/env python3
"""Aggregate JUnit reports; fail if the offline suite is missing or failed."""
import pathlib
import sys
import xml.etree.ElementTree as ET

MIN_OFFLINE_TESTS = 37
MIN_SAFETY_TESTS = 11


def summarize(directory):
    reports = sorted(pathlib.Path(directory).glob("TEST-*.xml"))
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
    return totals, offline, safety


def main(argv):
    totals, offline, safety = summarize(argv[1])
    print(f"Unit test results: {totals}; AgentSetu offline cases: {offline}")
    assert safety >= MIN_SAFETY_TESTS, "Phase 3 safety suite missing or incomplete"
    assert offline >= MIN_OFFLINE_TESTS, "AgentSetu test suite missing or incomplete"
    assert totals["failures"] == totals["errors"] == 0
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
