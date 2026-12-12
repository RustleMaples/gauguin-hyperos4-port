"""Batch 3 for the verified gauguin Batch 2.1 workspace. Run in APK stage."""
import hashlib
import os
from pathlib import Path
import shutil
import sys
import tempfile
import re
from zipfile import ZipFile

from batch2 import apk, root

stage=Path('batch3')
stage.mkdir(exist_ok=True)
ext=root/'system_ext'
fw=root/'system/system/framework/framework.jar'

def digest(f):
    return hashlib.sha256(f.read_bytes()).hexdigest()

def radio():
    # No edits to the stock dex tree. Only the deprecated radio version query.
    with tempfile.TemporaryDirectory(dir=stage) as tmp:
        w=Path(tmp)
        sm=w/'smali'
        shutil.copytree('framework/smali_classes4', sm)
        shutil.copy('framework/apktool.yml',w)
        file=sm/'android/telephony/TelephonyManager.smali'
        s=file.read_text()
        anchor='    .line 16094\n    const/4 v0, 0x0'
        assert s.count(anchor)==1
        start=s.index('.method public greylist getRadioHalVersion()')
        assert start<s.index(anchor)<s.index('.end method',start)
        # This vendor uses HIDL. Only QTI during the pre-phone startup gap
        # gets TelephonyManager's existing unknown-version sentinel.
        code='''    invoke-static {}, Landroid/telephony/TelephonyManager;->getITelephony()Lcom/android/internal/telephony/ITelephony;
    move-result-object v0
    if-nez v0, :radio_ready
    invoke-static {}, Landroid/app/Application;->getProcessName()Ljava/lang/String;
    move-result-object v0
    const-string/jumbo v1, "com.qti.phone"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :radio_ready
    sget-object v0, Landroid/telephony/TelephonyManager;->HAL_VERSION_UNKNOWN:Landroid/util/Pair;
    return-object v0
    :radio_ready
'''
        s=s.replace('getRadioHalVersion()Landroid/util/Pair;\n    .locals 1',
                    'getRadioHalVersion()Landroid/util/Pair;\n    .locals 2',1)
        assert '.locals 2' in s[start:start+110]
        file.write_text(s.replace(anchor,code+anchor))
        apk('b',w,'-o',w/'tmp.apk')
        shutil.copyfile(w/'build/apk/classes.dex',stage/'radio.dex')

def bluetooth():
    old=ext/'app/BluetoothExtension'
    new=ext/'priv-app/BluetoothExtension'
    assert old.exists()!=new.exists()
    path=old if old.exists() else new
    assert digest(path/'BluetoothExtension.apk')=='f305de0f5039d2802a3953a365d556b2185d91806b391731914a58fd8083d061'
    perms=set()
    for name in ('privapp_allowlist_com.xiaomi.bluetooth.xml','privapp-permissions-miui-system-ext.xml'):
        xml=re.sub(r'<!--.*?-->', '', (ext/'etc/permissions'/name).read_text(), flags=re.S)
        block,=re.findall(r'<privapp-permissions\s+package="com\.xiaomi\.bluetooth"\s*>(.*?)</privapp-permissions>',xml,re.S)
        perms.update(re.findall(r'<permission\s+name="([^"]+)"',block))
    assert len(perms)==11 and 'android.permission.WRITE_SECURE_SETTINGS' in perms
    if old.exists():
        if (old/'oat').exists():
            old.joinpath('oat').rename(stage/'BluetoothExtension-oat')
        old.rename(new)
    print('BluetoothExtension in system_ext/priv-app, original signer and OEM permission lists retained')

if __name__=='__main__':
    if 'radio' in sys.argv[2:]:
        radio()
    if 'bluetooth' in sys.argv[2:]:
        bluetooth()
