#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
baseline="$(realpath "${1:?pass a pristine OpenPhoneUse checkout}")"
test "$(git -C "$baseline" rev-parse HEAD)" = de9fb5dd645c2c9c1ef338f6e4e2f95019bb44ad
test -z "$(git -C "$baseline" status --porcelain)"
# Explicitly modify only this disposable checkout; no upstream push.
cp -a "$root/phase1/overlay/." "$baseline/"
python3 - "$baseline" <<'PY'
from pathlib import Path
import sys
r=Path(sys.argv[1])
p=r/'app/build.gradle.kts'; s=p.read_text()
for a,b in [('applicationId = "com.phoneuse"','applicationId = "io.github.rsssss00123654_web.agentsetu"'),('versionCode = 10','versionCode = 1'),('versionName = "0.0.10"','versionName = "0.1.0-dev"'),('.openphoneuse/keystore.properties','.agentsetu/keystore.properties')]:
 assert a in s,a
 s=s.replace(a,b)
p.write_text(s)
p=r/'settings.gradle.kts';p.write_text(p.read_text().replace('rootProject.name = "PhoneUse"','rootProject.name = "AgentSetu"'))
# Upstream class namespace remains for reuse; identity-specific constants are changed.
for path,old,new in [('auth/PlanAuth.kt','const val AGENT_NAME = "OpenPhoneUse"','const val AGENT_NAME = "AgentSetu"'),
 ('security/SecretBox.kt','"phoneuse_secrets"','"agentsetu_secrets"')]:
 p=r/'app/src/main/java/com/phoneuse'/path;s=p.read_text();assert old in s;p.write_text(s.replace(old,new))
# Adjust only identity assertion literals, preserving the upstream regression suite.
p=r/'app/src/test/java/com/phoneuse/auth/PlanAuthTest.kt';s=p.read_text()
assert s.count('assertEquals("OpenPhoneUse",') == 2
p.write_text(s.replace('assertEquals("OpenPhoneUse",','assertEquals("AgentSetu",'))
# Keep resource names needed by dormant upstream source, replace upstream launcher art.
res=r/'app/src/main/res'
for p in res.glob('drawable*-nodpi/ic_launcher_*.png'):p.unlink()
for name in ('ic_launcher_background','ic_launcher_flat','ic_launcher_monochrome','ic_stat_phoneuse'):
 (res/'drawable'/f'{name}.xml').write_text((res/'drawable/agentsetu_icon.xml').read_text())
PY
# Preserve upstream LICENSE file untouched. Add AgentSetu's own and attribution.
cp "$root/LICENSE" "$baseline/AGENTSETU-LICENSE"
