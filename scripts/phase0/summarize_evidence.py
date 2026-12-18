#!/usr/bin/env python3
"""Summarize resolved dependencies/POM license declarations and JUnit XML.
Missing license declarations are unresolved, not automatically compliant.
"""
import csv
import json
import pathlib
import sys
import xml.etree.ElementTree as ET

out = pathlib.Path(sys.argv[1])
cache = pathlib.Path(sys.argv[2]) / 'caches/modules-2/files-2.1'
totals = dict(tests=0, failures=0, errors=0, skipped=0)
reports = list((out/'junit').glob('TEST-*.xml'))
for path in reports:
    suite = ET.parse(path).getroot()
    for key in totals:
        totals[key] += int(suite.get(key, 0))

license_rows = []
deps = out/'resolved-dependencies.tsv'
if deps.is_file():
    with deps.open() as f:
        components = sorted(set((r['group'], r['module'], r['version']) for r in csv.DictReader(f, delimiter='\t')))
    for group, module, version in components:
        licenses = set()
        poms = sorted((cache/group/module/version).glob('*/*.pom'))
        for pom in poms:
            try:
                root = ET.parse(pom).getroot()
                for lic in root.findall('./{*}licenses/{*}license'):
                    name = lic.findtext('{*}name', '').strip()
                    url = lic.findtext('{*}url', '').strip()
                    if name or url:
                        licenses.add((name, url))
            except ET.ParseError:
                continue
        license_rows.append({'group': group, 'module': module, 'version': version,
                             'pom_license_declarations': sorted(licenses),
                             'status': 'declared-review-required' if licenses else 'missing-or-inherited-review-required'})
(out/'pom-license-inventory.json').write_text(json.dumps(license_rows, indent=2)+'\n')
summary = {'junit_report_files': len(reports), 'junit_totals': totals,
           'resolved_unique_modules': len(license_rows),
           'missing_or_inherited_license_declarations': sum(not r['pom_license_declarations'] for r in license_rows),
           'note': 'POM declarations are not legal clearance; transitive licenses, assets and vulnerability review still required.'}
(out/'summary.json').write_text(json.dumps(summary, indent=2)+'\n')
print(json.dumps(summary, indent=2))
