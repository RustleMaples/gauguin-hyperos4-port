"""Label only kp_mode for the existing system_server power policy."""
import os, shutil, sys, subprocess
from pathlib import Path

root=Path(sys.argv[1])
system=root/'system/system/etc'
node='/sys/module/kprofiles/parameters/kp_mode'
fc=system/'selinux/plat_file_contexts'
rc=system/'init/gauguin-kprofiles.rc'
backup=Path('v2backup')
backup.mkdir(exist_ok=True)
if not (backup/fc.name).exists():
    shutil.copy2(fc,backup/fc.name)
label=node+'    u:object_r:sysfs_power:s0'
if label not in fc.read_text().splitlines():
    with fc.open('a') as f:
        f.write('\n'+label+'\n')
rc.write_text(f'on post-fs-data\n    restorecon {node}\n    chown root system {node}\n    chmod 0660 {node}\n')
rc.chmod(0o644)
os.setxattr(rc,'security.selinux',b'u:object_r:system_file:s0\0')
if len(sys.argv)>2:
    apk=Path(sys.argv[2])
    dest=root/'system_ext/priv-app/Settings/Settings.apk'
    tool=Path(os.environ.get('ANDROID_HOME','/mnt/c/Users/13722/AppData/Local/Android/Sdk'))/'build-tools/36.0.0/lib/apksigner.jar'
    def signer(path):
        out=subprocess.check_output(['java','-jar',tool,'verify','--print-certs',path],text=True)
        return next(x for x in out.splitlines() if 'certificate SHA-256 digest:' in x)
    if signer(apk)!=signer(dest):
        raise ValueError('Settings signer mismatch')
    if not (backup/dest.name).exists():
        shutil.copy2(dest,backup/dest.name)
    shutil.copyfile(apk,dest)
    dest.chmod(0o644)
    os.setxattr(dest,'security.selinux',b'u:object_r:system_file:s0\0')
    assert dest.read_bytes()==apk.read_bytes()
for f in (fc,rc):
    print(f,os.getxattr(f,'security.selinux'))
