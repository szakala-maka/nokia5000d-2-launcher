"""Extract offline Opera Mini 4.0.10 UI art from the Nokia 03.50 preload.

Run with .venv/Scripts/python.exe tools/opera_art.py from the repository root.
Only the PNGs go into Android assets. The indexed sheet, English strings and
layout notes are local research aids in build/opera10. No Java runtime needed.
"""

import hashlib
import struct
import zlib
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
JAR = (ROOT / "build/0350/content/ej_blu/fs/predefjava/predefcollections"
       / "opera_hifi_nokia_s40_6-all.jar")
SHA256 = "c3f2f05edfc15a6675f591abea55247c8b4966b3d70ce0c69c58fa5f76ba722e"
ASSETS = ROOT / "app/src/main/assets/opera"
STUDY = ROOT / "build/opera10"

# Descriptive filenames. Numeric IDs are the client's own lookup keys.
ART = {
    2: "controls", 3: "page", 4: "font_bold", 5: "font_regular",
    7: "feeds", 8: "zoom", 9: "folder", 10: "speed_dial", 11: "sync",
    65: "hand_zoom", 68: "skin", 69: "splash",
    71: "pointer", 72: "hand", 73: "pointer_move", 74: "pointer_zoom",
    75: "hand_zoom_shadow", 76: "focus_frame", 77: "pointer_plain",
    78: "hand_plain", 79: "pointer_move_plain", 80: "pointer_zoom_plain",
}

# From static inspection of a.paint(Graphics), a.I(), and the I image helpers
# with javap -p -c. Coordinates use the MIDP canvas, before device scaling.
LAYOUT = """Opera Mini 4.0.10   /   Nokia S40   /   03.50

Static resource reference. No device measurements or network responses.
Artwork names and sheet groups are descriptive. Text IDs are zero-based.
english.tsv preserves every slot, including blanks, duplicates and placeholders.
presets.tsv lists the bundled targets verbatim. The final byte is shown as flag.

Startup   /   a.paint, bytecode offsets 13-385
Clear white. Center splash.png (69, 98x24) at (W >> 1, H >> 1).
For a 240x320 canvas the top left is (71,148).
Set x = W // 10, y = H - font[0].height - 15.
Fill #AC1614 at (x,y) with width (8*W*completed) // (10*total), height 10.
Then outline black using MIDP drawRect(x,y,8*W // 10,10), inclusive endpoints.
Loading (134) uses completed = 256 * (step+1), total = 1280.
Installing (113) adds 512 per item to total and includes item progress.
Draw black font[0] centered on x = W >> 1, bottom at H-2. No trailing dots.
The label is omitted if empty or starting with a question mark.

Skin   /   resource 68, source coordinates before scaling, x y width height
 0  0 42 21   O motif. The first column supplies both bars' horizontal lines.
42  0 20 20   Dark button, scaled to the softkey bar height minus one.
62  0 20 21   Lock
82  0 20 21   Arrows
 0 21 42  1   Indexed colors in palette.tsv, excluded from displayed art.
The motif, lock and arrows scale proportionally to the title bar height.
The title uses font[1] at y=1, palette 0. Softkey labels use font[1], palette 1,
with palette 2 for the pressed state. The softkey top rule uses palette 26.

Controls   /   resource 2
Four 11x10 cells begin at y=0,10,20,30. Further pieces are at (0,40),
(4,40), (0,44) each 4x4, then (4,44) 1x4, also used with MIDP transform 6.

Resource IDs 0-11 map to t, 64-81 map to v. Dotted suffixes are preset indices.
The single-pixel JPEG test (6) and non-art binary data are excluded.
"""


def resources(data):
    """I.Code(int, DataInputStream) reads two BE offsets, then skips the first.

    Every entry is relative to the byte after that pair. The final offset
    points to EOF. Bit 6 of the lookup key selects v instead of t.
    """
    count = struct.unpack_from(">I", data)[0] // 4 + 1
    offsets = struct.unpack_from(f">{count + 1}I", data)
    ends = [offset + 4 * (i + 2) for i, offset in enumerate(offsets)]
    if ends[-1] != len(data) or ends[0] != 4 * len(offsets):
        raise ValueError("Invalid resource directory")
    return [data[a:b] for a, b in zip(ends, ends[1:])]


def decode(data):
    if data.startswith(b"\x89PNG"):
        with Image.open(BytesIO(data)) as image:
            return image.convert("RGBA")
    if data[:1] != b"C":
        raise ValueError("Unknown image encoding")
    # C, one-byte width and height, raw DEFLATE of big-endian ARGB4444.
    width, height = data[1:3]
    raw = zlib.decompress(data[3:], -15)
    if len(raw) != width * height * 2:
        raise ValueError("Bad compressed image length")
    rgba = bytes(n * 17 for ar, gb in struct.iter_unpack("BB", raw)
                 for n in (ar & 15, gb >> 4, gb & 15, ar >> 4))
    return Image.frombytes("RGBA", (width, height), rgba)


def field(stream):
    size, = struct.unpack(">H", stream.read(2))
    result = stream.read(size)
    if len(result) != size:
        raise ValueError("Truncated field")
    return result


def english(data):
    stream = BytesIO(data)
    locales = [field(stream).decode("ascii") for _ in range(stream.read(1)[0])]
    size, = struct.unpack(">H", stream.read(2))
    result = {}
    for locale in locales:
        field(stream)  # Language name is separate from zero-based UI string IDs.
        labels = [field(stream) for _ in range(size - 1)]
        if locale in ("en-US", "en-GB"):
            result[locale] = [raw.decode("utf-8") for raw in labels]
    if stream.read() or len(locales) != 62 or size != 169:
        raise ValueError("Unexpected language table")
    return result["en-US"], result["en-GB"]


def presets(data):
    stream = BytesIO(data)
    for index in range(stream.read(1)[0]):
        target = field(stream).decode("utf-8")
        title = field(stream).decode("utf-8")
        image = field(stream)
        flag, = stream.read(1)
        yield index, title, target, image, flag
    if stream.read():
        raise ValueError("Trailing preset data")


def sheet(art, labels, colors):
    """Contact sheet with native IDs, dimensions and selected en-US strings."""
    page = Image.new("RGB", (1104, 1420), "#f1f3f6")
    pen = ImageDraw.Draw(page)
    title, heading, body, small = [ImageFont.load_default(size=s) for s in (26, 17, 15, 13)]

    def text(x, y, value, font=body, color="#1e2b3b"):
        pen.text((x, y), value, font=font, fill=color)

    text(24, 19, "Opera Mini 4.0.10    /    Nokia S40    /    03.50", title)
    text(24, 59, "Source IDs and native pixel dimensions    /    Integer zoom    /    Descriptive filenames", body)
    for i, (name, (key, image)) in enumerate(art.items()):
        x, y = 24 + i % 4 * 266, 96 + i // 4 * 154
        pen.rectangle((x, y, x + 256, y + 144), fill="white")
        text(x + 9, y + 7, f"{key}    {name}", body)
        text(x + 193, y + 8, f"{image.width}x{image.height}", small, "#50657e")
        zoom = min(4, 244 // image.width, 112 // image.height)
        w, h = image.width * zoom, image.height * zoom
        thumb = image.resize((w, h), Image.Resampling.NEAREST)
        left, top = x + (256 - w) // 2, y + 28 + (112 - h) // 2
        pen.rectangle((left, top, left + w - 1, top + h - 1), fill="#d9e3ed")
        page.paste(thumb, (left, top), thumb)
    text(24, 1186, "68    /    Skin palette     0 - 41", heading)
    for i, color in enumerate(colors):
        x = 24 + i * 25
        pen.rectangle((x, 1216, x + 23, 1237), fill=color)
    groups = [
        ("Startup", [113, 134, 20, 22, 83]),
        ("Start page", [46, 39, 47, 33, 7]),
        ("Navigation", [28, 43, 4, 1, 10]),
        ("Tools", [36, 9, 16, 34, 90]),
    ]
    for index, (name, ids) in enumerate(groups):
        x = 24 + index * 266
        text(x, 1260, name, heading, "#ac1614")
        for i, key in enumerate(ids):
            text(x, 1288 + i * 22, f"{key:03}    {labels[key]}", small)
    page.save(STUDY / "sheet.png")


def main():
    if hashlib.sha256(JAR.read_bytes()).hexdigest() != SHA256:
        raise ValueError("Expected the Nokia 03.50 Opera Mini 4.0.10 preload")
    with ZipFile(JAR) as jar:
        entries = dict(enumerate(resources(jar.read("t"))))
        entries.update(enumerate(resources(jar.read("v")), 64))
        icon = jar.read("i.png")
    us, gb = english(entries[81])
    art = {}
    ASSETS.mkdir(parents=True, exist_ok=True)
    STUDY.mkdir(parents=True, exist_ok=True)

    def add(key, name, data):
        image = decode(data)
        art[name] = (key, image)
        path = ASSETS / f"{name}.png"
        if data.startswith(b"\x89PNG"):
            path.write_bytes(data)
        else:
            image.save(path)

    add("i", "logo", icon)
    for key in (69, 68, 2, 3, 7, 8, 9, 10, 11):
        add(key, ART[key], entries[key])
    index = ["resource\ttitle\ttarget\tflag\tasset"]
    for key in (66, 67):
        for i, title, target, image, flag in presets(entries[key]):
            name = title.lower().removesuffix(".com")
            add(f"{key}.{i}", name, image)
            index.append(f"{key}.{i}\t{title}\t{target}\t{flag}\t{name}.png")
    for key, name in ART.items():
        if name not in art:
            add(key, name, entries[key])

    # /v[4] stores 42 RGB color slots on its last scanline.
    skin = art["skin"][1]
    colors = ["#%02X%02X%02X" % skin.getpixel((x, 21))[:3] for x in range(42)]
    labels = ["id\ten-US\ten-GB"]
    labels.extend(f"{i}\t{a}\t{b}" for i, (a, b) in enumerate(zip(us, gb, strict=True)))
    for name, rows in (("english", labels), ("presets", index),
                       ("palette", ["id\tRGB"] + [f"{i}\t{c}" for i, c in enumerate(colors)])):
        (STUDY / f"{name}.tsv").write_text("\n".join(rows) + "\n", encoding="utf-8", newline="\n")
    sheet(art, us, colors)
    (STUDY / "layout.txt").write_text(LAYOUT, encoding="utf-8", newline="\n")
    print(f"{len(art)} PNGs, {len(us)} strings per English locale, {len(colors)} colors")


if __name__ == "__main__":
    main()
