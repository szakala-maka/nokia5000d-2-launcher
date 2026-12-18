"""Recover call and keypad lock indicators from EJ PPM and the hold LCD."""
from pathlib import Path
from struct import unpack_from
from PIL import Image


def indicator(record):
    data = (Path('build/0350/graphics') / f'legacy-{record}.dat').read_bytes()
    src, mask = unpack_from('>II', data, 4)
    w, h, _, mode = unpack_from('>HHHB', data, src)
    assert mode == 9 and h in (22,24)
    alpha = Image.frombytes('1', (w, h), data[mask:])
    n = data[src + 8]
    codes = {(bits, code): index for code, bits, index in
             (unpack_from('>HBB', data, src + 12 + 4*i) for i in range(n))}
    stream = iter(''.join(f'{v:08b}' for v in data[src+12+4*n:mask]))
    im = Image.new('RGBA', (w, h))
    for y in range(h):
        for x in range(w):
            code = 0
            for bits in range(1, 17):
                code = code * 2 + int(next(stream))
                if (bits, code) in codes:
                    break
            else:
                raise ValueError('Bad prefix code')
            if alpha.getpixel((x, y)):
                index = codes[bits, code]
                assert index < 216
                rgb = tuple(255 - 51 * (index // stride % 6) for stride in (36, 6, 1))
                im.putpixel((x, y), rgb + (255,))
    return im


def held():
    # Record 158 uses compression 14. Take colours from the same
    # guest LCD position and retain the original one-bit transparency.
    data = Path("build/0350/graphics/legacy-158.dat").read_bytes()
    mask = Image.frombytes("1", (24, 24), data[unpack_from(">I", data, 8)[0]:])
    frame = Image.open("build/call-lcd/hold-ind.png").crop((3, 221, 27, 245))
    frame.putalpha(mask.convert("L"))
    return frame


if __name__ == '__main__':
    for record, name in [(19, 'handset'), (20, 'keyguard'), (46, 'speaker'), (155, 'in-call')]:
        indicator(record).save(f'app/src/main/assets/art/{name}.png')
    held().save("app/src/main/assets/art/on-hold.png")
