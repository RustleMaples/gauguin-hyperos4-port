"""Copy Batch 3 sparse image, preserving LP layout. Replace only system or system_ext data."""
import hashlib
from pathlib import Path
import shutil
import struct
import sys
from unpack_super import ImageReader
from check_gauguin_super import verify

base,system,out=map(Path,sys.argv[1:])
with base.open('rb') as f:
    verify(f)
r=ImageReader(base)
h=r.read_at(12288,65536)
def u(i): return struct.unpack_from('<I',h,i)[0]
t=u(8)
parts=[t+u(80)+i*u(88) for i in range(u(84))]
name=b'system_ext' if system.name=='system_ext.img' else b'system'
p,=[p for p in parts if h[p:p+len(name)+1]==name+b'\0']
assert u(p+44)==1
blocks,kind,lba,dev=struct.unpack_from('<QIQI',h,t+u(92)+u(p+40)*u(100))
assert kind==dev==0 and blocks*512==(953716736 if name==b'system' else 838819840) and base.stat().st_size==6152701268
data=system.read_bytes()
assert data[1024:1028]==bytes.fromhex('e2e1f5e0') and len(data)<=blocks*512
data=data.ljust(blocks*512,b'\0')
lo=lba*512
hi=lo+len(data)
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
        a,b=max(start,lo),min(start+size,hi)
        ch=src.read(12)
        length=u32(ch,8)-12
        if a<b:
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
    assert count==len(data) and not src.read(1)
r.close()
with out.open('rb') as f:
    verify(f)
r=ImageReader(out)
for pos in range(0,len(data),8<<20):
    expected=data[pos:pos+(8<<20)]
    assert r.read_at(lo+pos,len(expected))==expected
r.close()
with out.open('rb') as f:
    assert hashlib.file_digest(f,'sha256').digest()==digest.digest()
    print(digest.hexdigest())
