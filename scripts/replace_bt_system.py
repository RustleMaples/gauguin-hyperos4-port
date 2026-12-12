"""Copy Batch 3 sparse image, preserving LP layout. Replace only system RAW data."""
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
p,=[p for p in parts if h[p:p+7]==b'system\0']
assert u(p+44)==1
blocks,kind,lba,dev=struct.unpack_from('<QIQI',h,t+u(92)+u(p+40)*u(100))
assert kind==dev==0 and blocks*512==953716736 and base.stat().st_size==6152701268
data=system.read_bytes()
assert data[1024:1028]==bytes.fromhex('e2e1f5e0') and len(data)<=blocks*512
data=data.ljust(blocks*512,b'\0')
lo=lba*512
hi=lo+len(data)
assert not out.exists()
with out.open('xb') as f,base.open('rb') as src:
    shutil.copyfileobj(src,f,8<<20)
    count=0
    for k,start,size,offset in r.chunks:
        a,b=max(start,lo),min(start+size,hi)
        if a<b:
            assert k=='RAW'
            f.seek(offset+a-start)
            count+=f.write(memoryview(data)[a-lo:b-lo])
    assert count==len(data)
r.close()
with out.open('rb') as f:
    verify(f)
r=ImageReader(out)
for pos in range(0,len(data),8<<20):
    expected=data[pos:pos+(8<<20)]
    assert r.read_at(lo+pos,len(expected))==expected
r.close()
with out.open('rb') as f:
    print(hashlib.file_digest(f,'sha256').hexdigest())
