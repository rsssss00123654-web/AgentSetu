#!/usr/bin/env python3
"""Aggregate JUnit reports; fail if the offline suite is missing or failed."""
import pathlib
import sys
import xml.etree.ElementTree as ET

MIN_OFFLINE_TESTS = 37
MIN_SAFETY_TESTS = 11


def require(condition, message):
    # Do not disable CI checks when Python is run with -O.
    if not condition:
        raise AssertionError(message)


def summarize(directory):
    reports = sorted(pathlib.Path(directory).glob("TEST-*.xml"))
    require(reports, "No test reports")
    totals = dict.fromkeys(("tests", "failures", "errors", "skipped"), 0)
    offline = 0
    safety = 0
    seen_coding_suites = set()
    for report in reports:
        suite = ET.parse(report).getroot()
        require(suite.tag == "testsuite", report.name)
        counts = {name: int(suite.attrib.get(name, "0")) for name in totals}
        require("tests" in suite.attrib, "Missing test count: " + report.name)
        require(all(value >= 0 for value in counts.values()), "Negative test count: " + report.name)
        require(sum(counts[name] for name in ("failures", "errors", "skipped")) <= counts["tests"],
                "Inconsistent test counts: " + report.name)
        for name, value in counts.items():
            totals[name] += value
        suite_name = suite.attrib.get("name", "")
        executed = counts["tests"] - counts["skipped"]
        if suite_name.startswith("com.phoneuse.coding."):
            require(suite_name not in seen_coding_suites, "Duplicate coding test suite: " + suite_name)
            seen_coding_suites.add(suite_name)
            offline += executed
        if suite_name == "com.phoneuse.coding.Phase3SafetyTest":
            safety += executed
    return totals, offline, safety


def main(argv):
    if len(argv) != 2:
        print("Usage: test_summary.py <JUnit report directory>", file=sys.stderr)
        return 2
    totals, offline, safety = summarize(argv[1])
    print(f"Unit test results: {totals}; AgentSetu offline cases: {offline}")
    require(safety >= MIN_SAFETY_TESTS, "Phase 3 safety suite missing or incomplete")
    require(offline >= MIN_OFFLINE_TESTS, "AgentSetu test suite missing or incomplete")
    require(totals["failures"] == totals["errors"] == 0, "JUnit tests failed")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
