"""Read-only Bluetooth acceptance checks. No pairing data or hardware addresses."""
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

def shell(*args):
    return subprocess.check_output(['adb','-s',sys.argv[1],'shell',*args],encoding='utf-8',errors='replace')

pkg='com.android.bluetooth'
data=shell('dumpsys','package',pkg)
xml=ET.fromstring(shell('cat','/apex/com.android.bt/etc/permissions/com.android.bluetooth.xml'))
listed={p.attrib['name'] for p in xml.findall("./privapp-permissions[@package='com.android.bluetooth']/permission")}
requested=set(re.findall(r'^\s+(android\.permission\.\w+)\s*$',data,re.M))
granted=set(re.findall(r'^\s+(android\.permission\.\w+): granted=true',data,re.M))
missing=sorted((listed & requested)-granted)
print('Role:',shell('cmd','role','get-role-holders','android.app.role.SYSTEM_BLUETOOTH_STACK').strip())
print('Path:',shell('pm','path',pkg).strip())
print('Requested and listed without an explicit grant:',len(missing))
for name in missing:
    print(name)
state=re.search(r'^\s*State:\s*(\w+)',shell('dumpsys','bluetooth_manager'),re.M)
print('Adapter state:',state[1] if state else 'unknown')
if not state or state[1]!='ON' or not {'android.permission.MANAGE_USERS','android.permission.BLUETOOTH_PRIVILEGED'}<=granted:
    sys.exit(1)
