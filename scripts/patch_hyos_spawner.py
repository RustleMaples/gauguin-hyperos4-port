#!/usr/bin/env python3
"""Safely prepend DT_NEEDED libgauguin_weather.so to hyos_spawner ELF using existing file padding."""
import struct
import sys

PT_LOAD = 1
PT_DYNAMIC = 2
PT_GNU_RELRO = 0x6474E552

DT_NULL = 0
DT_NEEDED = 1
DT_STRSZ = 10

NEEDED_LIB = b"libgauguin_weather.so\x00"


def main() -> None:
    if len(sys.argv) != 3:
        raise SystemExit(f"Usage: {sys.argv[0]} <in_hyos_spawner> <out_hyos_spawner>")
    in_path, out_path = sys.argv[1], sys.argv[2]
    buf = bytearray(open(in_path, "rb").read())

    # Validate ELF64 AArch64 header
    assert buf[:4] == b"\x7fELF" and buf[4] == 2 and buf[5] == 1
    e_phoff, e_shoff = struct.unpack_from("<QQ", buf, 32)
    e_phentsize, e_phnum, e_shentsize, e_shnum, e_shstrndx = struct.unpack_from("<HHHHH", buf, 54)
    assert e_phentsize == 56 and e_phnum == 13 and e_shentsize == 64 and e_shnum == 29

    # Locate key program headers
    load_idxs = []
    dyn_ph_idx = None
    relro_ph_idx = None
    for i in range(e_phnum):
        off = e_phoff + i * e_phentsize
        p_type, p_flags, p_offset, p_vaddr, p_paddr, p_filesz, p_memsz, p_align = struct.unpack_from("<IIQQQQQQ", buf, off)
        if p_type == PT_LOAD:
            load_idxs.append((i, off, p_offset, p_vaddr, p_filesz, p_memsz))
        elif p_type == PT_DYNAMIC:
            dyn_ph_idx = (i, off, p_offset, p_vaddr, p_filesz, p_memsz)
        elif p_type == PT_GNU_RELRO:
            relro_ph_idx = (i, off, p_offset, p_vaddr, p_filesz, p_memsz)

    assert len(load_idxs) == 3 and dyn_ph_idx and relro_ph_idx
    l0 = load_idxs[0]
    l1 = load_idxs[1]
    assert l0[2] == 0 and l0[3] == 0 and l0[4] == 0x24570 and l0[5] == 0x24570
    assert l1[2] == 0x25000 and l1[3] == 0x25000 and l1[4] == 0x37e8 and l1[5] == 0x4000
    assert dyn_ph_idx[2] == 0x27c78 and dyn_ph_idx[4] == 0x2a0
    assert relro_ph_idx[2] == 0x25000 and relro_ph_idx[4] == 0x37e8 and relro_ph_idx[5] == 0x4000

    # Locate section headers: .dynstr [10], .dynamic [21], .relro_padding [24]
    shstr_hdr_off = e_shoff + e_shstrndx * e_shentsize
    shstr_off, shstr_sz = struct.unpack_from("<QQ", buf, shstr_hdr_off + 24)
    shstr = bytes(buf[shstr_off : shstr_off + shstr_sz])

    def sec_name(sh_name):
        return shstr[sh_name:].split(b"\x00", 1)[0]

    secs = {}
    for i in range(e_shnum):
        soff = e_shoff + i * e_shentsize
        sh_name = struct.unpack_from("<I", buf, soff)[0]
        secs[sec_name(sh_name)] = (i, soff)

    dynstr_off_hdr = secs[b".dynstr"][1]
    dynstr_vaddr, dynstr_foff, dynstr_sz = struct.unpack_from("<QQQ", buf, dynstr_off_hdr + 16)
    assert dynstr_vaddr == 0x293C and dynstr_foff == 0x293C and dynstr_sz == 0x4C3D

    dynamic_off_hdr = secs[b".dynamic"][1]
    relro_pad_off_hdr = secs[b".relro_padding"][1]

    # Verify slack regions are zero-filled
    str_place = 0x24570
    str_end = 0x24588  # 0x24570 + 22 bytes rounded up to 8 bytes (0x24588 <= 0x25000)
    assert all(b == 0 for b in buf[str_place:0x25000]), "Unexpected non-zero data after .plt"

    new_dyn_off = 0x28800
    new_dyn_entries = 43
    new_dyn_sz = new_dyn_entries * 16  # 0x2b0
    new_dyn_end = new_dyn_off + new_dyn_sz  # 0x28ab0 <= 0x29000
    assert all(b == 0 for b in buf[0x287E8:0x29000]), "Unexpected non-zero data in .relro_padding"

    # 1. Place NEEDED_LIB string at 0x24570 and update LOAD[0] & DT_STRSZ
    buf[str_place : str_place + len(NEEDED_LIB)] = NEEDED_LIB
    str_dyn_idx = str_place - dynstr_vaddr  # 0x21c34
    new_strsz = str_end - dynstr_vaddr      # 0x21c4c

    struct.pack_into("<QQ", buf, l0[1] + 32, str_end, str_end)

    # 2. Read old 42 .dynamic entries (41 non-NULL + DT_NULL), update DT_STRSZ, prepend DT_NEEDED
    old_dyn = []
    for k in range(42):
        tag, val = struct.unpack_from("<qQ", buf, 0x27C78 + k * 16)
        if tag == DT_STRSZ:
            val = new_strsz
        old_dyn.append((tag, val))
        if tag == DT_NULL:
            assert k == 41
            break

    new_dyn = [(DT_NEEDED, str_dyn_idx)] + old_dyn
    assert len(new_dyn) == new_dyn_entries
    for k, (tag, val) in enumerate(new_dyn):
        struct.pack_into("<qQ", buf, new_dyn_off + k * 16, tag, val)

    # 3. Update LOAD[1], PT_GNU_RELRO, PT_DYNAMIC
    new_relro_filesz = new_dyn_end - 0x25000  # 0x3ab0 <= 0x4000
    struct.pack_into("<Q", buf, l1[1] + 32, new_relro_filesz)
    struct.pack_into("<Q", buf, relro_ph_idx[1] + 32, new_relro_filesz)
    struct.pack_into("<QQQQQ", buf, dyn_ph_idx[1] + 8, new_dyn_off, new_dyn_off, new_dyn_off, new_dyn_sz, new_dyn_sz)

    # 4. Update section headers for .dynstr, .dynamic and .relro_padding
    struct.pack_into("<Q", buf, dynstr_off_hdr + 32, new_strsz)
    struct.pack_into("<QQQ", buf, dynamic_off_hdr + 16, new_dyn_off, new_dyn_off, new_dyn_sz)
    struct.pack_into("<QQQ", buf, relro_pad_off_hdr + 16, new_dyn_end, new_dyn_end, 0x29000 - new_dyn_end)

    open(out_path, "wb").write(buf)
    print(f"Patched {out_path} ({len(buf)} bytes): DT_NEEDED idx=0x{str_dyn_idx:x}, DT_STRSZ=0x{new_strsz:x}, .dynamic=0x{new_dyn_off:x}..0x{new_dyn_end:x}")


if __name__ == "__main__":
    main()
