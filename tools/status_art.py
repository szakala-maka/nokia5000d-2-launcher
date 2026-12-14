"""Decode four specific 03.50 legacy ANIM records after tools/earlier.py.

The Blue Impressions LCD supplies the indexed colour palette. It also checks
the antenna, headset and full battery masks independently of the PPM.
"""

from collections import Counter
from pathlib import Path
from struct import unpack_from
from PIL import Image

out = Path("app/src/main/assets/art")
live = Image.open("docs/screens/firmware-standby.png").convert("RGB")


def frames(d):
    for pos in range(0, len(d), 12):
        n, delay, a, b = unpack_from(">HHII", d, pos)
        if n > 1 and a > 3:
            a += pos
            b += pos
            w, h, _, t, k = unpack_from(">HHHBB", d, a)
            if len(d) - b < ((w + 7) // 8) * h:
                break
            yield Image.frombytes("1", (w, h), d[b:]), t, d[a + 8 : b]
        if n == 2:
            break


def huff(m, data):
    n = data[0]
    table = {
        format(c, "0%db" % l): v
        for c, l, v in (unpack_from(">HBB", data, 4 + 4 * i) for i in range(n))
    }
    raw = "".join(format(c, "08b") for c in data[4 + 4 * n :])
    p = 0
    arr = []
    for j in range(m.width * m.height):
        for l in range(1, 17):
            if raw[p : p + l] in table:
                arr.append(table[raw[p : p + l]])
                p += l
                break
        else:
            raise ValueError(p)
    return arr


def points(m):
    return {
        (x, y) for y in range(m.height) for x in range(m.width) if m.getpixel((x, y))
    }


def get(i):
    return list(
        frames((Path("build/0350") / "graphics" / f"legacy-{i}.dat").read_bytes())
    )


def battery_runs(data):
    bits = "".join(format(c, "08b") for c in data)
    p = 0
    values = []
    while len(values) < 528:
        v = int(bits[p : p + 8], 2)
        p += 8
        if bits[p] == "0":
            p += 1
            n = 1
        else:
            width = {"100": 2, "101": 6, "110": 4, "111": 8}[bits[p : p + 3]]
            p += 3
            n = int(bits[p : p + width], 2) + 1
            p += width
        values.extend([v] * n)
    assert len(values) == 528 and "1" not in bits[p:]
    return values


def decode(i, j):
    m, t, d = get(i)[j]
    if t == 9:
        vals = huff(m, d)
    elif t == 14:
        vals = battery_runs(d)
    else:
        assert i == 993 and j < 2 and t == 13
        # Both type-13 bars have a 14-bit lead, 21-bit repeated dots and 24-bit tail.
        # Interpret the dot color from the equal-width Huffman bars, not a general codec.
        bits = "".join(format(c, "08b") for c in d)
        start = int(bits[7:14], 2) + 1
        dots = "111010111100000110011"
        tail = "111010111100000101101101"
        count = bits.count(dots) + 1
        assert bits[14:].rstrip("0") == dots * (count - 1) + tail
        vals = [0] * (m.width * m.height)
        for k in range(count):
            vals[start + 5 * k] = 0xDF
    assert len(vals) == m.width * m.height
    return {(x, y): vals[y * m.width + x] for x, y in points(m)}, m.size


palette = {}
for i, j, x0 in [(995, 0, 2), (370, 0, 64), (992, 3, 38)]:
    mapping, size = decode(i, j)
    target = {
        (x, y)
        for y in range(20)
        for x in range(size[0])
        if live.getpixel((x + x0, y))[1] > 65
    }
    assert set(mapping) == target, set(mapping) ^ target
    for (x, y), v in mapping.items():
        rgb = live.getpixel((x + x0, y))
        # Capture has low-bit blue variation. Retain the even-column sample if present.
        if v in palette:
            assert palette[v][:2] == rgb[:2] and abs(palette[v][2] - rgb[2]) <= 4
        if v not in palette or (x + x0) % 2 == 0:
            palette[v] = rgb
    print(i, j, x0, len(mapping), "mask pixels match")
print(palette)
for i, name, x0, levels in [
    (995, "antenna", 2, 1),
    (370, "headset", 64, 1),
    (992, "battery", 38, 4),
    (993, "bar", None, 4),
]:
    for j in range(levels):
        mapping, size = decode(i, j)
        im = Image.new("RGBA", size)
        for xy, v in mapping.items():
            im.putpixel(xy, palette[v] + (255,))
        path = out / (name + (str(j + 1) if levels > 1 else "") + ".png")
        if x0 is not None and j == levels - 1:
            for x, y in mapping:
                im.putpixel((x, y), live.getpixel((x + x0, y)) + (255,))
        im.save(path)
        print(path.name, size, Counter(mapping.values()))
