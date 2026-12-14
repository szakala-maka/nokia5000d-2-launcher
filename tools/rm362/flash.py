"""RM-362 Nokia A2 image loader. No updates are written to the source files.

The DCT4 bit matrices below are from sp00nznet/nokia-recomp at 3470247,
recompiler/dct4decrypt.py (MIT, see DCT4-LICENSE.txt), based on g3gg0/DCT4Crypt.
"""
from array import array
from dataclasses import dataclass
from hashlib import sha256
from pathlib import Path
import sys

MBIT = [0x1221,0xa91a,0x52a5,0x0908, 0xa918,0x1020,0xffff,0x52a1,
        0x0100,0x1220,0xad1a,0x0900, 0x1000,0x2908,0x5221,0xa908]
MADDR = [0x0fae,0x3e7f,0xc99f,0xd6f7, 0xa71b,0x14c4,0x52a5,0xcbb1,
         0x4285,0xefdf,0xdff7,0x5080, 0xee9f,0x0000,0x8432,0x5221,
         0x4084,0xa91a,0x56e7,0xb93a, 0x5b21,0xa818,0x0000,0xefdf]
MADDR_ADJ = [(0x00140,0x1000),(0x00220,0x52a1),(0x00480,0x1221),(0x00600,0xb928),
             (0x00810,0x5221),(0x00840,0x1220),(0x00900,0x2008),(0x01020,0x1221),
             (0x01080,0x0908),(0x01100,0x52a1),(0x02020,0x0100),(0x02080,0xfbbd),
             (0x04010,0xa91a),(0x04040,0xa908),(0x08008,0x2908),(0x09000,0x1000),
             (0x0a000,0xbd3a),(0x10010,0xad1a),(0x10040,0x5221),(0x10400,0x0908),
             (0x20200,0x53a5),(0x40040,0xa91a),(0x44000,0x1b20),(0x80100,0xa918),
             (0x800000,0xb908)]

BASE = 0x01000000
PPM = 0x01C00000
CONTENT = 0x02180000
# Pin the two known builds. All guest code and data stay in emulator memory.
BUILDS = {
    "849f133edd88bed4857746db26e95a88609352b52976ea737b79e20cdf261f63":
        ("03.50", "ej", "6ad5628c7bb9cf7d59b9eb0ee7337bacb9e6b4769e82ec70b048c222acb8ee68"),
    "ed8b891bd4f86e997f9e4acbc32a4d55a4a08bd1a3c472f292e893e1dae5b152":
        ("05.45", "el", "87b71e1d98820c256550e7fb724cb970d1c467c7fc4ab63b8832110c386d8291"),
}


def unpack(data: bytes, base: int, limit: int) -> bytes:
    if data[:1] != b"\xa2":
        raise ValueError("Expected Nokia A2 image")
    pos = 5 + int.from_bytes(data[1:5], "big")
    image = bytearray()
    while pos < len(data):
        header = data[pos:pos+10]
        if len(header) != 10 or header[0] != 20 or sum(header[1:]) % 256 != 255:
            raise ValueError(f"Bad record at file offset {pos:#x}")
        address = int.from_bytes(header[1:5], "big")
        size = int.from_bytes(header[6:9], "big")
        pos += 10
        block = data[pos:pos+size]
        if len(block) != size or not size or (sum(block)+header[5]) % 256:
            raise ValueError(f"Payload checksum failed at {address:#x}")
        # The MCU update omits a 56-byte region of per-device data.
        if base == BASE and len(image) == 44 and address == BASE+100:
            image.extend(bytes(56))
        if address != base + len(image) or address+size > limit:
            raise ValueError(f"Unexpected flash range at {address:#x}")
        image.extend(block)
        pos += size
    if not image:
        raise ValueError("Empty update")
    return bytes(image)


def _matrix(columns):
    values = [0]
    for v in columns:
        values += [x ^ v for x in values]
    return values


def decode(raw: bytes) -> bytes:
    """Apply the DCT4 wiring transform in 1 MiB banks, validating separately on load."""
    inverse = [0]*65536
    for plain, coded in enumerate(_matrix(MBIT)):
        inverse[coded] = plain
    low = _matrix(MADDR[:19])
    high = _matrix(MADDR[19:])
    for mask, value in MADDR_ADJ:
        if mask == 0x800000:
            continue
        # Both set bits must be present. Walk runs where the low one is set.
        bit = mask & -mask
        for start in range(bit//2, len(low), bit):
            if (start*2) & mask == mask:
                for i in range(start, start+bit//2):
                    low[i] ^= value
    key = 0xffff ^ inverse[int.from_bytes(raw[132:134], "big") ^ low[66] ^ high[16]]
    out = array("H")
    for pos in range(0, len(raw), 1 << 20):
        base = BASE + pos
        bits = high[base >> 20] ^ (0xb908 if base & 0x800000 else 0)
        words = array("H", raw[pos:pos+(1 << 20)])
        if sys.byteorder == "little":
            words.byteswap()
        out.extend(inverse[w ^ m ^ bits] ^ key for w, m in zip(words, low))
    if sys.byteorder == "little":
        out.byteswap()
    return raw[:132] + out.tobytes()[132:]


@dataclass
class Firmware:
    version: str
    mcu: bytes
    raw: bytes
    ppm: bytes
    content: bytes
    variant: str

    @classmethod
    def load(cls, path, variant="blu"):
        path = Path(path)
        if path.stat().st_size > 13_000_000:
            raise ValueError("Select the extracted RM-362 .mcusw file")
        data = path.read_bytes()
        info = BUILDS.get(sha256(data).hexdigest())
        if not info:
            raise ValueError("Select an unmodified RM-362 03.50 or 05.45 .mcusw file")
        version, region, expected = info
        raw = unpack(data, BASE, PPM)
        mcu = decode(raw)
        if sha256(mcu).hexdigest() != expected or b"RM-362" not in mcu:
            raise ValueError("MCU verification failed")
        if variant not in ("blu", "gre", "pur", "black"):
            raise ValueError("Unknown content variant")
        def sibling(ext, start, end):
            file = path.with_suffix(ext)
            if not file.is_file():
                return b""
            if file.stat().st_size > 7_000_000:
                raise ValueError(f"Unexpected size of {file.name}")
            return unpack(file.read_bytes(), start, end)
        ppm = sibling(".ppm_"+region, PPM, CONTENT)
        content = sibling(".image_"+region+"_"+variant, CONTENT, 0x03000000)
        if ppm and not ppm.startswith(b"PPM\x00V "+version.encode()):
            raise ValueError("Mismatched PPM")
        return cls(version, mcu, raw, ppm, content, variant)
