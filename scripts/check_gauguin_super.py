"""Read only. Check sparse framing and the primary LP metadata for a gauguin super."""
import hashlib
import os
import struct
import sys

def require(ok, message):
    if not ok:
        raise ValueError(message)

def verify(f):
    magic, major, _, fh, ch, bs, blocks, chunks, _ = struct.unpack('<I4H4I', f.read(28))
    require(magic==0xed26ff3a and major==1 and fh>=28 and ch>=12, 'sparse header')
    require(bs*blocks==9126805504, 'wrong device size')
    f.seek(fh)
    total=0
    b=bytearray()
    for _ in range(chunks):
        kind, _, count, length=struct.unpack('<2H2I', f.read(12))
        payload={0xcac1:count*bs,0xcac2:4,0xcac3:0,0xcac4:4}.get(kind)
        require(payload is not None and length==ch+payload, 'bad chunk length')
        offset=f.tell()-12
        f.seek(offset+ch)
        n=min(count*bs, 131072-len(b))
        if kind==0xcac1:
            b.extend(f.read(n))
        elif kind==0xcac2:
            b.extend((f.read(4)*((n+3)//4))[:n])
        else:
            b.extend(bytes(n))
        f.seek(offset+length)
        total+=count
    require(total==blocks and f.tell()==os.fstat(f.fileno()).st_size,'size mismatch')
    h=12288
    def u(i): return struct.unpack_from('<I',b,i)[0]
    require(u(h)==0x414c5030,'metadata magic')
    t=h+u(h+8)
    header=b[h:t]
    checksum=header[12:44]
    header[12:44]=bytes(32)
    require(hashlib.sha256(header).digest()==checksum,'header checksum')
    require(hashlib.sha256(b[t:t+u(h+44)]).digest()==b[h+48:h+80],'table checksum')
    sizes={}
    for i in range(u(h+84)):
        p=t+u(h+80)+i*u(h+88)
        name=b[p:p+36].split(bytes(1))[0].decode()
        require(name not in sizes,'duplicate partition')
        sizes[name]=sum(struct.unpack_from('<Q',b,t+u(h+92)+j*u(h+100))[0]*512
                        for j in range(u(p+40),u(p+40)+u(p+44)))
    require(set(sizes)==set('system system_ext product mi_ext vendor odm'.split()),'partition names')
    require(min(sizes.values())>0 and sum(sizes.values())<9122611200,'partition size')
    print('3aff26ed',chunks,sizes,sum(sizes.values()))

if __name__=='__main__':
    with open(sys.argv[1],'rb') as image:
        verify(image)
