"""Copy HyperTi B7 sparse super image, preserving LP layout. Splice selected system, system_ext, vendor, or product images."""
import hashlib
from pathlib import Path
import struct
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
from check_gauguin_super import verify
from unpack_super import ImageReader

LIMITS = {
    b"system": 953716736,
    b"system_ext": 838819840,
    b"vendor": 959074304,
    b"product": 3084775424,
}


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        while chunk := f.read(4 << 20):
            h.update(chunk)
    return h.hexdigest()


def read_region_slice(path: Path, data_size: int, off: int, length: int) -> bytes:
    if off >= data_size:
        return b"\0" * length
    to_read = min(length, data_size - off)
    with path.open("rb") as pf:
        pf.seek(off)
        buf = pf.read(to_read)
    if len(buf) != to_read:
        raise IOError(f"Short read on {path}: got {len(buf)}, expected {to_read}")
    if to_read < length:
        buf += b"\0" * (length - to_read)
    return buf


def main() -> None:
    if len(sys.argv) < 4:
        raise SystemExit("Usage: splice_super.py <base_super.img> <part.img>... <out_super.img>")
    base, *images, out = map(Path, sys.argv[1:])
    with base.open("rb") as f:
        verify(f)
    r = ImageReader(base)
    h = r.read_at(12288, 65536)

    def u(i: int) -> int:
        return struct.unpack_from("<I", h, i)[0]

    t = u(8)
    parts = [t + u(80) + i * u(88) for i in range(u(84))]
    regions = []
    assert images
    for part in images:
        name = part.stem.encode()
        assert name in LIMITS, f"Unsupported partition: {part.stem}"
        matches = [p for p in parts if h[p : p + len(name) + 1] == name + b"\0"]
        assert len(matches) == 1, f"Partition {part.stem} lookup failed"
        p = matches[0]
        assert u(p + 44) == 1
        blocks, kind, lba, dev = struct.unpack_from("<QIQI", h, t + u(92) + u(p + 40) * u(100))
        assert kind == dev == 0 and blocks * 512 == LIMITS[name], (
            f"Extent mismatch for {part.stem}: got {blocks * 512}, expected {LIMITS[name]}"
        )
        data_size = part.stat().st_size
        with part.open("rb") as pf:
            pf.seek(1024)
            assert pf.read(4) == bytes.fromhex("e2e1f5e0"), f"Invalid EROFS magic in {part}"
        assert data_size <= blocks * 512, f"{part} ({data_size}) exceeds extent ({blocks * 512})"
        lo = lba * 512
        hi = lo + blocks * 512
        assert not any(lo < end and hi > start for start, end, _, _ in regions)
        regions.append((lo, hi, part, data_size))
        print(part.name, data_size, sha256_file(part))

    def u32(buf: bytes, pos: int) -> int:
        return struct.unpack_from("<I", buf, pos)[0]

    assert not out.exists(), f"Refusing to overwrite existing {out}"
    with out.open("xb") as f, base.open("rb") as src:
        header = src.read(28)
        assert struct.unpack_from("<HHI", header, 8) == (28, 12, 4096)
        assert len(r.chunks) == u32(header, 20) and u32(header, 24) == 0
        f.write(header)
        count = 0
        digest = hashlib.sha256()
        digest.update(header)
        for _k, start, size, _offset in r.chunks:
            region = next((q for q in regions if start < q[1] and start + size > q[0]), None)
            ch = src.read(12)
            length = u32(ch, 8) - 12
            if region:
                lo, hi, part_path, data_size = region
                a, b = max(start, lo), min(start + size, hi)
                assert a == start and b == start + size, (
                    f"Chunk [{start}, {start + size}) crosses region [{lo}, {hi})"
                )
                src.seek(length, 1)
                ch = struct.pack("<HHII", 0xCAC1, 0, size // 4096, 12 + size)
                payload = read_region_slice(part_path, data_size, a - lo, size)
                count += size
            else:
                payload = src.read(length)
                assert len(payload) == length
            f.write(ch)
            digest.update(ch)
            f.write(payload)
            digest.update(payload)
        assert count == sum(hi - lo for lo, hi, _, _ in regions) and not src.read(1)
    r.close()

    with out.open("rb") as f:
        verify(f)
    r = ImageReader(out)
    for lo, hi, part_path, data_size in regions:
        total = hi - lo
        for pos in range(0, total, 8 << 20):
            span = min(8 << 20, total - pos)
            expected = read_region_slice(part_path, data_size, pos, span)
            assert r.read_at(lo + pos, span) == expected, f"Readback mismatch at {lo + pos}"
    r.close()
    with out.open("rb") as f:
        assert hashlib.file_digest(f, "sha256").digest() == digest.digest()
        print(digest.hexdigest())


if __name__ == "__main__":
    main()
