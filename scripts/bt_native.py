"""Batch 3.1. Use the existing factory Bluetooth APEX and its OEM allowlist."""
import hashlib
import os
import shutil
import sys
import tempfile
import zipfile
import struct
from pathlib import Path
from batch2 import apk

root = Path(sys.argv[1])/'system/system'
work = Path('batch31')
work.mkdir(exist_ok=True)
jar = root/'framework/services.jar'
base = work/'services.before.jar'
sha = lambda p: hashlib.sha256(p.read_bytes()).hexdigest()
if sha(root/'apex/com.android.bt.apex') != '5e6b39c9b65f69fb9cc079e4b59a3410dc0d56876c40a62721dcc5511ab561b7':
    raise ValueError('Unexpected Bluetooth APEX')
before = '7b39033b6b5a902afccb52fb370eed6fd385cc437607eb563cfce94d8a12b024'
if not base.exists() and sha(jar)==before:
    shutil.copy2(jar,base)
if sha(base)!=before:
    raise ValueError('Expected Batch 3 services.jar')
out = work/'services.jar'
if sha(jar)!=before and (not out.exists() or sha(jar)!=sha(out)):
    raise ValueError('Unexpected services.jar')
# Only a factory APEX with the exact Bluetooth path can use this layout.
# Preserve PackageManager certificate checks and permission allowlists.
code = '''    if-eqz p3, :normal_scan
    if-eqz p0, :normal_scan
    iget-boolean v0, p3, Lcom/android/server/pm/ApexManager$ActiveApexInfo;->isFactory:Z
    if-eqz v0, :normal_scan
    const-string/jumbo v0, "com.android.bt"
    iget-object v1, p3, Lcom/android/server/pm/ApexManager$ActiveApexInfo;->apexModuleName:Ljava/lang/String;
    invoke-virtual {v0, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :normal_scan
    invoke-virtual {p0}, Ljava/io/File;->getAbsolutePath()Ljava/lang/String;
    move-result-object v0
    const-string/jumbo v1, "/apex/com.android.bt/app"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :normal_scan
    const/high16 v0, 0x20000
    or-int/2addr p2, v0
    :normal_scan
'''
with tempfile.TemporaryDirectory(dir=work) as tmp, zipfile.ZipFile(base) as z:
    d=Path(tmp)
    assert z.read('classes3.dex')==Path('services/build/apk/classes3.dex').read_bytes()
    shutil.copy('services/apktool.yml',d)
    shutil.copytree('services/smali_classes3',d/'smali')
    f=d/'smali/com/android/server/pm/InitAppsHelper$ScanParams.smali'
    s=f.read_text()
    anchor='    .line 368\n    new-instance v0, Lcom/android/server/pm/InitAppsHelper$ScanParams;'
    assert s.count(anchor)==1 and 'forApkInApexScan(' in s[:s.index(anchor)].split('.method')[-1]
    f.write_text(s.replace(anchor,code+anchor))
    apk('b',d,'-o',d/'tmp.apk')
    data=(d/'build/apk/classes.dex').read_bytes()
    assert b'/apex/com.android.bt/app' in data
    assert data[96:100]==z.read('classes3.dex')[96:100]
    with zipfile.ZipFile(d/'out.jar','w') as w:
        for n in z.namelist():
            info=zipfile.ZipInfo(n)
            pad=(-(w.fp.tell()+30+len(n.encode())+4))%4
            info.extra=struct.pack('<HH',65535,pad)+bytes(pad)
            w.writestr(info,data if n=='classes3.dex' else z.read(n),compress_type=z.getinfo(n).compress_type)
    with zipfile.ZipFile(d/'out.jar') as check:
        assert check.testzip() is None
        assert [n for n in z.namelist() if z.read(n)!=check.read(n)]==['classes3.dex']
    (d/'out.jar').replace(out)
tmp=jar.with_suffix('.jar.new')
shutil.copyfile(out,tmp)
tmp.chmod(0o644)
os.setxattr(tmp,'security.selinux',b'u:object_r:system_file:s0\0')
tmp.replace(jar)
meta=Path(str(jar)+'.fsv_meta')
if meta.exists():
    shutil.copy2(meta,work/meta.name)
    meta.unlink()
print(sha(jar),os.getxattr(jar,'security.selinux'))
