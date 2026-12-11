#!/usr/bin/env python3
"""Pure-Python Android LP metadata v10 + sparse super.img unpacker."""
import bisect
import os
import struct
import sys


class ImageReader:
    def __init__(self, path):
        self.f = open(path, "rb")
        magic = self.f.read(4)
        self.f.seek(0)
        self.is_sparse = magic == b"\x3a\xff\x26\xed"
        if self.is_sparse:
            hdr = self.f.read(28)
            _, _, _, fhdr_sz, chdr_sz, blk_sz, tot_blks, tot_chunks, _ = struct.unpack("<IHHHHIIII", hdr)
            if fhdr_sz > 28:
                self.f.seek(fhdr_sz)
            self.blk_sz = blk_sz
            self.total_size = tot_blks * blk_sz
            self.starts = []
            self.chunks = []
            v_off = 0
            for _ in range(tot_chunks):
                ch = self.f.read(12)
                if chdr_sz > 12:
                    self.f.read(chdr_sz - 12)
                ctype, _, c_blks, tot_sz = struct.unpack("<HHII", ch)
                v_len = c_blks * blk_sz
                data_len = tot_sz - chdr_sz
                pos = self.f.tell()
                if ctype == 0xCAC1:
                    self.starts.append(v_off)
                    self.chunks.append(("RAW", v_off, v_len, pos))
                    self.f.seek(pos + data_len)
                elif ctype == 0xCAC2:
                    fill = self.f.read(4)
                    self.starts.append(v_off)
                    self.chunks.append(("FILL", v_off, v_len, fill))
                    if data_len > 4:
                        self.f.seek(pos + data_len)
                elif ctype == 0xCAC3:
                    self.starts.append(v_off)
                    self.chunks.append(("ZERO", v_off, v_len, None))
                    if data_len > 0:
                        self.f.seek(pos + data_len)
                elif ctype == 0xCAC4:
                    if data_len > 0:
                        self.f.seek(pos + data_len)
                v_off += v_len
        else:
            self.f.seek(0, os.SEEK_END)
            self.total_size = self.f.tell()

    def read_at(self, offset, size):
        if not self.is_sparse:
            self.f.seek(offset)
            return self.f.read(size)
        out = bytearray()
        rem = size
        cur = offset
        while rem > 0:
            idx = bisect.bisect_right(self.starts, cur) - 1
            if idx < 0:
                raise EOFError(f"Offset {cur} before sparse range")
            ctype, c_start, c_len, payload = self.chunks[idx]
            in_off = cur - c_start
            take = min(rem, c_len - in_off)
            if take <= 0:
                raise EOFError(f"Offset {cur} past sparse chunks")
            if ctype == "RAW":
                self.f.seek(payload + in_off)
                out.extend(self.f.read(take))
            elif ctype == "FILL":
                while take > 0:
                    b_off = in_off % 4
                    piece = (payload * ((take + 7) // 4))[b_off : b_off + take]
                    out.extend(piece)
                    take -= len(piece)
                    in_off += len(piece)
                    rem -= len(piece)
                    cur += len(piece)
                continue
            else:
                out.extend(b"\x00" * take)
            rem -= take
            cur += take
        return bytes(out)

    def copy_to_file(self, offset, size, dst_path, buf_size=8 * 1024 * 1024):
        with open(dst_path, "wb") as out_f:
            rem = size
            cur = offset
            while rem > 0:
                n = min(rem, buf_size)
                out_f.write(self.read_at(cur, n))
                cur += n
                rem -= n

    def close(self):
        self.f.close()


def main():
    if len(sys.argv) != 3:
        print(f"Usage: {sys.argv[0]} <super.img> <out_dir>", file=sys.stderr)
        sys.exit(1)
    super_img, out_dir = sys.argv[1], sys.argv[2]
    os.makedirs(out_dir, exist_ok=True)
    rdr = ImageReader(super_img)
    geom = rdr.read_at(4096, 52)
    g_magic, _, _, _, _, _ = struct.unpack("<II32sIII", geom)
    if g_magic != 0x616C4467:
        raise RuntimeError(f"Bad LP geometry magic: {hex(g_magic)}")

    meta_off = 12288
    hdr = rdr.read_at(meta_off, 128)
    (h_magic, maj, minv, hdr_sz, _, tables_sz, _,
     p_off, p_num, p_esz, e_off, e_num, e_esz,
     _, _, _, _, _, _) = struct.unpack("<IHHI32sI32s12I", hdr)
    if h_magic != 0x414C5030:
        raise RuntimeError(f"Bad LP metadata magic: {hex(h_magic)}")

    tables = rdr.read_at(meta_off + hdr_sz, tables_sz)
    extents = [struct.unpack("<QIQI", tables[e_off + i * e_esz : e_off + i * e_esz + 24]) for i in range(e_num)]

    for i in range(p_num):
        raw_name, _, first_ext, num_ext, _ = struct.unpack("<36sIIII", tables[p_off + i * p_esz : p_off + i * p_esz + 52])
        name = raw_name.split(b"\x00", 1)[0].decode("utf-8", "replace")
        if num_ext == 0:
            continue
        if num_ext != 1:
            raise RuntimeError(f"Partition {name} has {num_ext} extents")
        num_sec, t_type, t_data, _ = extents[first_ext]
        if t_type != 0:
            raise RuntimeError(f"Partition {name} non-linear extent {t_type}")
        dst = os.path.join(out_dir, f"{name}.img")
        print(f"Extracting {name}.img ({num_sec * 512 // 1048576} MiB)...")
        rdr.copy_to_file(t_data * 512, num_sec * 512, dst)

    rdr.close()


if __name__ == "__main__":
    main()
