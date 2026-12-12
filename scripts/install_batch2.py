"""Assemble unsigned Settings and verify all replacements before deploying JARs."""
from batch2 import paths, root, Path, os, shutil, zipfile, hashlib, re
import struct, zlib
batch3 = os.environ.get("GAUGUIN_BATCH3")=="1"

def check(b):
    assert b[:4]==b'dex\n' and hashlib.sha1(b[32:]).digest()==b[12:32]
    def u(i): return struct.unpack_from('<I',b,i)[0]
    assert u(8)==zlib.adler32(b[12:]) and u(32)==len(b)
    def desc(i):
        pos=u(u(60)+4*u(u(68)+4*u(u(100)+32*i)))
        while b[pos]&128: pos+=1
        return b[pos+1:b.index(0,pos+1)]
    p=u(52)
    return {desc(i) for i in range(u(96))},any(u(p+4+12*i)&65535==0xf000 for i in range(u(p)))

def assemble(name,target):
    settings=name=='Settings'
    dex='classes3.dex' if settings else 'classes.dex'
    src=Path(target.name)
    out=Path('Settings-unsigned.apk' if settings else name+'-patched.jar')
    change=Path(name+'.dex').read_bytes()
    with zipfile.ZipFile(src) as z,zipfile.ZipFile(out.with_suffix('.tmp'),'w') as w:
        old,api=check(z.read(dex))
        new,api2=check(change)
        assert api==api2 and old<=new and len(new)==len(old)+(name=='framework')
        assert b'Gauguin' in change
        def add(n,b,compression):
            info=zipfile.ZipInfo(n)
            if not compression:
                pad=16384 if n.endswith('.so') else 4
                size=(-(w.fp.tell()+30+len(n.encode())+4))%pad
                info.extra=struct.pack('<HH',0xffff,size)+bytes(size)
            w.writestr(info,b,compress_type=compression)
        for n in z.namelist():
            if settings and re.fullmatch(r'META-INF/[^/]+\.(RSA|DSA|EC|SF|MF)',n,re.I):continue
            payload=change if n==dex else z.read(n)
            if batch3 and name=='framework' and n=='classes4.dex':
                radio=Path('batch3/radio.dex').read_bytes()
                assert check(radio)==check(payload) and b'com.qti.phone' in radio
                payload=radio
            add(n,payload,z.getinfo(n).compress_type)
        if name=='miui-services':
            profiles=Path('profiles.dex').read_bytes()
            assert b'Lcom/android/server/GauguinProfiles;' in check(profiles)[0]
            assert b'Lcom/android/server/GauguinProfiles;' in change
            assert 'classes3.dex' not in z.namelist()
            add('classes3.dex',profiles,0)
        if settings:
            page=Path('page.dex').read_bytes()
            assert b'Lcom/android/settings/GauguinPage;' in check(page)[0]
            assert 'classes13.dex' not in z.namelist()
            add('classes13.dex',page,0)
    with zipfile.ZipFile(out.with_suffix('.tmp')) as z:
        assert z.testzip() is None and z.read(dex)==change
    out.with_suffix('.tmp').replace(out)
    print(out,hashlib.sha256(out.read_bytes()).hexdigest(),flush=True)
    return out

outputs={}
for name,path in paths.items():
    target=root/path
    out=assemble(name,target)
    if name!='Settings':
        allowed=[Path(target.name),out,Path('batch3/original')/target.name,Path('v2backup')/out,Path('pre-engine')/out]
        assert any(f.exists() and target.read_bytes()==f.read_bytes() for f in allowed),target
        outputs[target]=out
backup=Path('batch2-cache-backup')
for target,out in outputs.items():
    tmp=target.with_suffix('.jar.batch2')
    shutil.copyfile(out,tmp)
    tmp.chmod(0o644)
    os.setxattr(tmp,'security.selinux',b'u:object_r:system_file:s0\0')
    assert os.getxattr(tmp,'security.selinux').rstrip(b'\0')==b'u:object_r:system_file:s0'
for target in outputs:
    target.with_suffix('.jar.batch2').replace(target)
    caches=[Path(str(target)+'.fsv_meta')]
    for arch in ('arm64','arm'):
        for ext in ('odex','vdex','art'):
            caches.append(target.parent/'oat'/arch/(target.stem+'.'+ext))
    for p in caches+ [Path(str(f)+'.fsv_meta') for f in caches[1:]]:
        if p.exists() or p.is_symlink():
            dst=backup/p.relative_to(root)
            dst.parent.mkdir(parents=True,exist_ok=True)
            if not dst.exists() and not dst.is_symlink():
                shutil.copy2(p,dst,follow_symlinks=False)
            p.unlink()
    assert target.read_bytes()==outputs[target].read_bytes()
    print(target,oct(target.stat().st_mode&511),os.getxattr(target,'security.selinux'))
