"""Recover TrueType fonts and English strings from the RM-362 05.45 EL PPM."""

import hashlib
import json
import struct
from io import BytesIO
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "RM-362 v.05.45 5000" / "rm362__05.45.ppm_el"
BUILD = ROOT / "build" / "typography"
ASSETS = ROOT / "app" / "src" / "main" / "assets" / "font"
FACES = ("DIGI", "CNDS", "RGLR", "STSB", "SBNL")
UI_FACES = ("DIGI", "RGLR", "STSB")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def word_sum(data):
    return sum(word for word, in struct.iter_unpack(">I", data)) & 0xFFFFFFFF


def unpack_flash(raw):
    require(raw[:1] == b"\xa2", "Expected a DCT4 flash image")
    offset = 5 + int.from_bytes(raw[1:5], "big")
    ppm = bytearray()
    while offset < len(raw):
        header = raw[offset:offset + 10]
        require(len(header) == 10 and header[0] == 0x14 and sum(header[1:]) % 256 == 255,
                f"Bad flash header at {offset:#x}")
        address = int.from_bytes(header[1:5], "big")
        require(address == 0x01C00000 + len(ppm), f"Unexpected address {address:#x}")
        size = int.from_bytes(header[6:9], "big")
        offset += 10
        block = raw[offset:offset + size]
        require(len(block) == size and (sum(block) + header[5]) % 256 == 0,
                f"Bad flash payload at {offset:#x}")
        ppm.extend(block)
        offset += size
    require((ppm.startswith(b"PPM\0V 05.45\n11-12-08\nRM-362\n") and ppm[64:68] == b"EL\0\0")
            or (ppm.startswith(b"PPM\0V 03.50\n11-04-08\nRM-362\n") and ppm[64:68] == b"EJ\0\0"),
            "Expected RM-362 05.45 EL or 03.50 EJ")
    return bytes(ppm)


def chunks(data, offset, *, checksum=False):
    while offset + 12 <= len(data):
        check, size, tag = struct.unpack_from(">II4s", data, offset)
        if tag == bytes(4):
            return
        require(size >= 16 and offset + size <= len(data), f"Invalid {tag!r} length")
        part = data[offset:offset + size]
        if checksum and tag in (b"TEXT", b"VFNT"):
            require(word_sum(part[4:]) == check, f"Bad {tag!r} checksum")
        yield tag, part
        offset += (size + 3) & ~3
    raise ValueError("Missing PPM end marker")


def decode_common(common):
    require(common[12:16] == b"\x80\0\0\0", "Unexpected COMM encoding")
    lengths, marker, data = common[16:].partition(b"\xff")
    require(marker and 2 * sum(lengths) == len(data), "Bad COMM lengths")
    strings = []
    pos = 0
    for n in lengths:
        strings.append(data[pos:pos + 2 * n].decode("utf-16-be"))
        pos += 2 * n
    return strings


def decode_english(en):
    require(en[12:16] in (b"\x98\0\0\0", b"\xd8\0\0\0"), "Unexpected EN00 encoding")
    stride = 2 if en[12] == 0xd8 else 1
    # Each dictionary slot is either a BMP literal or a pair of earlier
    # literals / higher-numbered expansions. The last slot gives the bounds.
    table = en[16:528]
    literals, escape = table[-2:]
    require((literals, escape) == (75, 255), "Unexpected EN00 dictionary")
    tokens = [chr(code) for code, in struct.iter_unpack(">H", table[:2 * literals])]
    tokens.extend([""] * (escape - literals))
    for i in reversed(range(literals, escape)):
        a, b = table[2 * i:2 * i + 2]
        require(a < escape and b < escape and tokens[a] and tokens[b],
                f"Invalid pair in slot {i}")
        tokens[i] = tokens[a] + tokens[b]

    def expand(data):
        result = []
        pos = 0
        while pos < len(data):
            code = data[pos]
            pos += 1
            if code == escape:
                require(pos + 2 <= len(data), "Truncated EN00 literal")
                result.append(data[pos:pos + 2].decode("utf-16-be"))
                pos += 2
            else:
                result.append(tokens[code])
        return "".join(result)

    # Lengths are one byte in EL and two bytes in EJ.
    # Their running total reaches the block size exactly at the table end.
    pos = 528
    remaining = len(en) - pos
    lengths = []
    while remaining > 0:
        lengths.append(int.from_bytes(en[pos:pos+stride], "big"))
        remaining -= stride + lengths[-1]
        pos += stride
    require(remaining == 0, "EN00 encoded lengths do not match payload")
    strings = []
    for n in lengths:
        strings.append(expand(en[pos:pos + n]))
        pos += n
    require(len(strings) == (7590 if stride==1 else 8111) and strings[0] == "English\0", "Bad EN00 directory")
    strings = strings[1:]
    if stride == 2:
        require("Grid with labels" in strings and "Menu" in strings, "Bad EJ menu text")
        return strings
    require(strings[0] == "Default profile selected" and strings[3462] == "Grid with labels"
            and strings[6902] == "Menu" and strings[-1] == "Lets you modify the connection settings.",
            "Unexpected English string boundaries")
    return strings


def inspect_font(font):
    require(font[:4] == b"\0\1\0\0" and word_sum(font) == 0xB1B0AFBA, "Invalid sfnt")
    tables = {}
    count, = struct.unpack_from(">H", font, 4)
    for i in range(count):
        tag, check, offset, size = struct.unpack_from(">4sIII", font, 12 + i * 16)
        data = font[offset:offset + size]
        require(len(data) == size, f"Short {tag!r} table")
        if tag == b"head":
            data = data[:8] + bytes(4) + data[12:]
        require(word_sum(data + bytes(-size % 4)) == check, f"Bad {tag!r} checksum")
        tables[tag] = data
    face = ImageFont.truetype(BytesIO(font), 16)
    return {
        "family": face.getname()[0],
        "bytes": len(font),
        "sha256": hashlib.sha256(font).hexdigest(),
        "glyphs": int.from_bytes(tables[b"maxp"][4:6], "big"),
        "units_per_em": int.from_bytes(tables[b"head"][18:20], "big"),
        "hhea": struct.unpack_from(">hhh", tables[b"hhea"], 4),
        "gasp": list(struct.iter_unpack(">HH", tables[b"gasp"][4:])),
    }


def specimen(fonts):
    # One column for monochrome grid fitting and one for greyscale.
    image = Image.new("RGB", (480, 320), "white")
    draw = ImageDraw.Draw(image)
    for left, mode in ((0, "1"), (240, "L")):
        draw.fontmode = mode
        for tag, size, baseline, sample in (
            ("RGLR", 14, 21, "14   Messaging  Gallery  Web"),
            ("RGLR", 16, 48, "16   Settings  Organiser"),
            ("RGLR", 18, 78, "18   Contacts  Applications"),
            ("STSB", 16, 107, "16   Go to    Menu    Names"),
            ("STSB", 18, 138, "18   Options  Select  Back"),
            ("STSB", 20, 171, "20   Grid with labels"),
            ("CNDS", 18, 205, "18   Connectivity  Bluetooth"),
            ("DIGI", 36, 250, "12:45"),
            ("DIGI", 42, 303, "08:39"),
        ):
            face = ImageFont.truetype(BytesIO(fonts[tag]), size)
            draw.text((left + 6, baseline), sample, font=face, anchor="ls", fill="black")
    return image


def main():
    raw = SOURCE.read_bytes()
    ppm = unpack_flash(raw)
    sections = dict(chunks(ppm, 68, checksum=True))
    text = dict(chunks(sections[b"TEXT"], 20))
    strings = decode_english(text[b"EN00"])
    common = decode_common(text[b"COMM"])
    vfnt = dict(chunks(sections[b"VFNT"], 20))
    offset = 40 if ppm[64:66] == b"EJ" else 64
    fonts = {tag: vfnt[tag.encode()][offset:] for tag in FACES}
    metadata = {tag: inspect_font(data) for tag, data in fonts.items()}
    preview = specimen(fonts)
    ASSETS.mkdir(parents=True, exist_ok=True)
    BUILD.mkdir(parents=True, exist_ok=True)
    for tag, data in fonts.items():
        target = ASSETS if tag in UI_FACES else BUILD
        (target / f"{tag}.ttf").write_bytes(data)
    report = {
        "source_sha256": hashlib.sha256(raw).hexdigest(),
        "fonts": metadata,
        "common_slots": len(common),
        "english_slots": len(strings),
        "nonempty": sum(bool(s) for s in strings),
        "unique_nonempty": len(set(strings) - {""}),
    }
    for name, value in (("english", strings), ("common", common), ("report", report)):
        (BUILD / f"{name}.json").write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")
    preview.save(BUILD / "specimen.png")
    print(f"Validated {len(fonts)} TrueType faces, {len(common)} COMM and {len(strings)} EN00 slots "
          f"({report['nonempty']} nonempty).")


if __name__ == "__main__":
    main()
