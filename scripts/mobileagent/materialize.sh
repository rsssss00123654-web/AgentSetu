#!/usr/bin/env bash
# Separate experimental install identity; does not expand standard mobile-test or offline permissions.
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
baseline="$(realpath "${1:?pass a pristine OpenPhoneUse checkout}")"
bash "$root/scripts/mobiletest/materialize.sh" "$baseline"
python3 - "$baseline" <<'PY'
from pathlib import Path
import sys
r=Path(sys.argv[1])
p=r/'app/build.gradle.kts'; s=p.read_text()
old='applicationId = "io.github.rsssss00123654_web.agentsetu.mobiletest"'
assert s.count(old)==1
p.write_text(s.replace(old,old[:-1]+'.mobileagent"'))
p=r/'app/src/main/AndroidManifest.xml'; s=p.read_text()
assert s.count('<application ')==1 and s.count('</application>')==1
s=s.replace('<application ', '''<uses-permission android:name="com.termux.permission.RUN_COMMAND"/>
  <queries>
    <package android:name="com.termux"/>
    <intent><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent>
    <intent><action android:name="android.speech.action.RECOGNIZE_SPEECH"/></intent>
  </queries>
  <application ''')
s=s.replace('android:label="AgentSetu Mobile Test"', 'android:label="AgentSetu Mobile Agent"')
s=s.replace('</application>', '''<service android:name="com.phoneuse.coding.MobileAgentService"
      android:label="AgentSetu Mobile Agent" android:exported="true"
      android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE">
      <intent-filter><action android:name="android.accessibilityservice.AccessibilityService"/></intent-filter>
      <meta-data android:name="android.accessibilityservice" android:resource="@xml/agentsetu_mobile_accessibility"/>
    </service>
    <receiver android:name="com.phoneuse.coding.TermuxRelayResultReceiver" android:exported="false"/>
  </application>''')
p.write_text(s)
PY
