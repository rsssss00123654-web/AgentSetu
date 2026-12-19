#!/usr/bin/env python3
"""Experimental mobile agent: one OS-bound service and optional Termux command permission."""
import sys
import xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
a = '{http://schemas.android.com/apk/res/android}'
app_id = ('io.github.rsssss00123654_web.agentsetu.mobileagent' if len(sys.argv) == 3 and sys.argv[2] == '--stable'
          else 'io.github.rsssss00123654_web.agentsetu.mobiletest.mobileagent')
assert len(sys.argv) == 2 or (len(sys.argv) == 3 and sys.argv[2] == '--stable')
assert root.get('package') == app_id
required = {'android.permission.' + p for p in ('INTERNET','ACCESS_NETWORK_STATE','POST_NOTIFICATIONS','WAKE_LOCK','RECEIVE_BOOT_COMPLETED')}
required.add("com.termux.permission.RUN_COMMAND")
permissions = {n.get(a+'name') for n in root if n.tag.startswith('uses-permission')}
assert required <= permissions <= required | {app_id+'.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'}, permissions
app = root.find('application')
assert app is not None and app.get(a+'allowBackup') == 'false' and app.get(a+'usesCleartextTraffic') == 'false' and not app.get(a+'name')
allowed = {
    ('activity','com.phoneuse.coding.AgentSetuActivity'): 'true',
    ('service','com.phoneuse.coding.MobileAgentService'): 'true',
    ('receiver','com.phoneuse.coding.TermuxRelayResultReceiver'): 'false',
    ('provider','androidx.startup.InitializationProvider'): 'false',
    ('service','androidx.work.impl.background.systemjob.SystemJobService'): 'true',
    ('receiver','androidx.work.impl.utils.ForceStopRunnable$BroadcastReceiver'): 'false',
    ('receiver','androidx.work.impl.background.systemalarm.RescheduleReceiver'): 'false',
}
components = {(n.tag,n.get(a+'name')): n for n in app if n.tag in ('activity','activity-alias','receiver','service','provider')}
assert set(components) == set(allowed), components.keys()
for key, exported in allowed.items():
    assert components[key].get(a+'exported') == exported, key
assert components[('service','androidx.work.impl.background.systemjob.SystemJobService')].get(a+'permission') == 'android.permission.BIND_JOB_SERVICE'
provider = components[('provider','androidx.startup.InitializationProvider')]
assert any(n.get(a+'name') == 'androidx.work.WorkManagerInitializer' for n in provider.findall('meta-data'))
service = components[('service','com.phoneuse.coding.MobileAgentService')]
assert service.get(a+'permission') == 'android.permission.BIND_ACCESSIBILITY_SERVICE'
assert {x.get(a+'name') for x in service.findall('intent-filter/action')} == {'android.accessibilityservice.AccessibilityService'}
assert any(n.get(a+'name') == 'android.accessibilityservice' and
           n.get(a+'resource') == '@xml/agentsetu_mobile_accessibility' for n in service.findall('meta-data'))
print('Mobile agent manifest PASS (separate app, OS-bound service, restricted components)')

