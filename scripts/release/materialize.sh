#!/usr/bin/env bash
# Build a single permanent application identity, independently of preview IDs.
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
baseline="$(realpath "${1:?pass pinned checkout}")"
version_code="${2:?pass monotonically increasing version code}"
version_name="${3:?pass version name}"
bash "$root/scripts/mobileagent/materialize.sh" "$baseline"
python3 - "$baseline" "$version_code" "$version_name" <<'PY'
from pathlib import Path
import re, sys
r = Path(sys.argv[1])
code, name = sys.argv[2:]
assert re.fullmatch(r'[1-9][0-9]{0,8}', code) and 10000 < int(code) < 2100000000
assert re.fullmatch(r'1\.0\.[1-9][0-9]{0,8}', name) and int(code) == 10000 + int(name.split('.')[-1])
p = r / 'app/build.gradle.kts'
s = p.read_text()
for old, new in [
    ('applicationId = "io.github.rsssss00123654_web.agentsetu.mobiletest.mobileagent"', 'applicationId = "io.github.rsssss00123654_web.agentsetu.mobileagent"'),
    ('versionCode = 1', 'versionCode = ' + code),
    ('versionName = "0.1.0-dev"', 'versionName = "' + name + '"'),
]:
    assert s.count(old) == 1, old
    s = s.replace(old, new)
p.write_text(s)
p = r / 'app/src/main/AndroidManifest.xml'
s = p.read_text()
old = 'android:label="AgentSetu Mobile Agent"'
assert s.count(old) >= 1
# Only the application label; the accessibility service remains labeled clearly.
p.write_text(s.replace(old, 'android:label="AgentSetu"', 1))
PY
