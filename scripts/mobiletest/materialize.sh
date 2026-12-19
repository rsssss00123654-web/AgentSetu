#!/usr/bin/env bash
# Explicitly separate install/signing identity; default materialization remains network-free.
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
baseline="$(realpath "${1:?pass a pristine OpenPhoneUse checkout}")"
bash "$root/scripts/phase1/materialize.sh" "$baseline"
python3 - "$baseline" <<'PY'
from pathlib import Path
import sys
r=Path(sys.argv[1])
p=r/'app/build.gradle.kts'; s=p.read_text()
old='applicationId = "io.github.rsssss00123654_web.agentsetu"'
assert s.count(old)==1
p.write_text(s.replace(old,old[:-1]+'.mobiletest"'))
p=r/'app/src/main/AndroidManifest.xml'; s=p.read_text()
for name in ('INTERNET','ACCESS_NETWORK_STATE','POST_NOTIFICATIONS','WAKE_LOCK','RECEIVE_BOOT_COMPLETED'):
    old=f'<uses-permission android:name="android.permission.{name}" tools:node="remove" />'
    assert s.count(old)==1
    s=s.replace(old,f'<uses-permission android:name="android.permission.{name}" />')
for component in ('androidx.startup.InitializationProvider','androidx.work.impl.background.systemjob.SystemJobService',
                  'androidx.work.impl.utils.ForceStopRunnable$BroadcastReceiver','androidx.work.impl.background.systemalarm.RescheduleReceiver'):
    lines=s.splitlines(keepends=True)
    removed=[line for line in lines if f'android:name="{component}"' in line and 'tools:node="remove"' in line]
    assert len(removed)==1,component
    s=s.replace(removed[0],'')
s=s.replace('android:label="AgentSetu"','android:label="AgentSetu Mobile Test" android:usesCleartextTraffic="false"')
p.write_text(s)
PY
