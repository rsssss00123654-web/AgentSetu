#!/usr/bin/env python3
"""Fail closed if any unsafe permission or other Android component survives merger."""
import sys,xml.etree.ElementTree as ET
root=ET.parse(sys.argv[1]).getroot()
a='{http://schemas.android.com/apk/res/android}'
app_id='io.github.rsssss00123654_web.agentsetu'
assert root.get('package')==app_id,(root.get('package'),app_id)
permissions=[n.get(a+'name') for n in root if n.tag.startswith('uses-permission')]
assert all(p == app_id+'.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION' for p in permissions),permissions
app=root.find('application')
assert app is not None and app.get(a+'allowBackup')=='false' and not app.get(a+'name')
components=[(n.tag,n.get(a+'name')) for n in app if n.tag in ('activity','activity-alias','receiver','service','provider')]
assert components==[('activity','com.phoneuse.coding.AgentSetuActivity')],components
print('Restricted mock manifest PASS:',components,permissions)
