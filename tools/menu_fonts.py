"""Pack the seven 03.50 guest font exports from tools/rm362/font_lcd.py."""
import json
from pathlib import Path
import struct
from PIL import Image

ROOT = Path("app/src/main/assets/font")
RECORD = struct.Struct(">HHHBBBbB")  # code, x, y, width, height, top, left, advance
COUNTS = (736, 752, 752, 661, 661, 661, 11)


def build():
    index = bytearray(b"LCD1")
    tiles = []
    x = y = row = 0
    for face, count in enumerate(COUNTS):
        data = json.loads(Path(f"build/font-lcd/face{face}.json").read_text("ascii"))
        assert len(data) == count
        index.extend(struct.pack(">H", count))
        for char, (metrics, mask) in sorted(data.items()):
            h, top, w, kind, left, right = struct.unpack(">BBBBbbxx", bytes.fromhex(metrics))
            stride = (w + 1) // 2
            assert kind == 7 and len(mask) == 2 * h * stride and w + left + right > 0
            # The last low nibble of an odd-width row is padding.
            alpha = bytes(int(mask[j*stride*2+i], 16)*17 for j in range(h) for i in range(w))
            if x + w > 512:
                x, y, row = 0, y + row, 0
            index.extend(RECORD.pack(ord(char), x, y, w, h, top, left, w+left+right))
            tiles.append((Image.frombytes("L", (w, h), alpha), (x, y)))
            x += w
            row = max(row, h)
    sheet = Image.new("L", (512, y + row))
    for image, xy in tiles:
        sheet.paste(image, xy)
    out = Image.new("RGBA", sheet.size, "white")
    out.putalpha(sheet)
    out.save(ROOT/"menu.png", optimize=True)
    (ROOT/"menu.bin").write_bytes(index)
    print(len(tiles), "glyphs", sheet.size)


def load():
    """Read the Android assets back for LCD regression checks."""
    sheet = Image.open(ROOT/"menu.png").getchannel("A")
    assert set(sheet.tobytes()) == set(range(0, 256, 17))
    faces = []
    with (ROOT/"menu.bin").open("rb") as stream:
        assert stream.read(4) == b"LCD1"
        for count in COUNTS:
            assert int.from_bytes(stream.read(2), "big") == count
            face = {}
            for _ in range(count):
                code, x, y, w, h, top, left, advance = RECORD.unpack(stream.read(RECORD.size))
                assert x+w <= sheet.width and y+h <= sheet.height and advance > 0
                face[chr(code)] = (sheet.crop((x, y, x+w, y+h)), top, left, advance)
            assert len(face) == count
            faces.append(face)
        assert not stream.read()
    return faces


def render(face, text, x, pen):
    mask = Image.new("L", (240, 320))
    x += max(0, -face[text[0]][2])
    for char in text:
        glyph, top, left, advance = face[char]
        mask.paste(255, (x+left, pen-top, x+left+glyph.width, pen-top+glyph.height), glyph)
        x += advance
    return mask


if __name__ == "__main__":
    build()
    load()
