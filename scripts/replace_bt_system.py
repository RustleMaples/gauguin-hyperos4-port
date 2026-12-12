"""Copy Batch 3 sparse image, preserving LP layout. Replace selected system, vendor or system_ext data."""
import hashlib
from pathlib import Path
import shutil
import struct
import sys
from unpack_super import ImageReader
from check_gauguin_super import verify

base,*images,out=map(Path,sys.argv[1:])
with base.open('rb') as f:
    verify(f)
r=ImageReader(base)
h=r.read_at(12288,65536)
def u(i): return struct.unpack_from('<I',h,i)[0]
t=u(8)
parts=[t+u(80)+i*u(88) for i in range(u(84))]
regions=[]
assert images
for system in images:
    name=system.stem.encode()
    assert name in (b'system', b'system_ext', b'vendor')
    p,=[p for p in parts if h[p:p+len(name)+1]==name+b'\0']
    assert u(p+44)==1
    blocks,kind,lba,dev=struct.unpack_from('<QIQI',h,t+u(92)+u(p+40)*u(100))
    assert kind==dev==0 and blocks*512=={b'system':953716736,b'system_ext':838819840,b'vendor':959074304}[name]
    data=system.read_bytes()
    assert data[1024:1028]==bytes.fromhex('e2e1f5e0') and len(data)<=blocks*512
    lo=lba*512
    hi=lo+blocks*512
    assert not any(lo<end and hi>start for start,end,_ in regions)
    regions.append((lo,hi,data.ljust(hi-lo,b'\0')))
    print(system.name,len(data),hashlib.sha256(data).hexdigest())
def u32(buf,pos):return struct.unpack_from("<I",buf,pos)[0]
assert not out.exists()
with out.open('xb') as f,base.open('rb') as src:
    header=src.read(28)
    assert struct.unpack_from('<HHI',header,8)==(28,12,4096)
    assert len(r.chunks)==u32(header,20) and u32(header,24)==0
    f.write(header)
    count=0
    digest=hashlib.sha256()
    digest.update(header)
    for k,start,size,offset in r.chunks:
        region=next((q for q in regions if start<q[1] and start+size>q[0]),None)
        ch=src.read(12)
        length=u32(ch,8)-12
        if region:
            lo,hi,data=region
            a,b=max(start,lo),min(start+size,hi)
            assert a==start and b==start+size
            src.seek(length,1)
            ch=struct.pack('<HHII',0xcac1,0,size//4096,12+size)
            payload=memoryview(data)[a-lo:b-lo]
            count+=size
        else:
            payload=src.read(length)
            assert len(payload)==length
        for buf in (ch,payload):
            f.write(buf)
            digest.update(buf)
    assert count==sum(y-x for x,y,_ in regions) and not src.read(1)
r.close()
with out.open('rb') as f:
    verify(f)
r=ImageReader(out)
for lo,hi,data in regions:
    for pos in range(0,len(data),8<<20):
        expected=data[pos:pos+(8<<20)]
        assert r.read_at(lo+pos,len(expected))==expected
r.close()
with out.open('rb') as f:
    assert hashlib.file_digest(f,'sha256').digest()==digest.digest()
    print(digest.hexdigest())
