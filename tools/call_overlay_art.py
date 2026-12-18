"""Rebuild calloverlay after earlier.py, graphics.py and call_lcd.py editors + outgoing."""
from pathlib import Path
from struct import unpack_from

from PIL import Image, ImageChops

ASSETS = Path("app/src/main/assets")
GRAPHICS = Path("build/0350/graphics")
CAPTURES = Path("build/call-lcd")
OUT = ASSETS / "calloverlay"


def lcd(x, r, g, b):
    # RM-362 LCD expands the low blue bits differently on adjacent columns.
    word = (r << 11) | (g << 5) | b
    return r << 3 | r >> 2, g << 2 | g >> 4, b << 3 | (word >> (2 if x & 1 else 3) & 7), 255


def opaque_art(path):
    image = Image.open(path).convert("RGBA")
    for y in range(image.height):
        for x in range(image.width):
            r, g, b, a = image.getpixel((x, y))
            if a:
                image.putpixel((x, y), lcd(x, r >> 3, (g >> 3) * 2 + 1, b >> 3))
            else:
                image.putpixel((x, y), (0, 0, 0, 0))
    return image


def panel(popup, height):
    # Nearest source row with both origins at the first pixel centre.
    image = Image.new("RGBA", (236, height))
    for y in range(height):
        row = (y * popup.height + height // 2) // height
        image.paste(popup.crop((0, row, 236, row + 1)), (0, y))
    return image


def label(frame, background, x, y, width):
    # Keep only ink, including the LCD's antialiased edge pixels. MenuType's
    # monochrome glyphs remain available for other messages and themes.
    top = 292 - background.height
    ink = Image.new("RGBA", (width, 16))
    for j in range(16):
        for i in range(width):
            pixel = frame.getpixel((x + i, y + j))
            if pixel != background.getpixel((x - 2 + i, y - top + j)):
                ink.putpixel((i, j), pixel)
    return ink


def headset(frame):
    # The popup uses record 1000, distinct from the 27x22 status icon.
    data = (GRAPHICS / "legacy-1000.dat").read_bytes()
    src, mask = unpack_from(">II", data, 4)
    size = unpack_from(">HH", data, src)
    assert size == (24, 22)
    alpha = Image.frombytes("1", size, data[mask:])
    assert alpha.histogram()[255] == 226
    image = Image.new("RGBA", size)
    image.paste(frame.crop((12, 106, 36, 128)), mask=alpha)
    return image


def meter(level, background):
    """Return both the LCD composite on Blue Impressions and a themeable sprite."""
    data = Image.open(GRAPHICS / f"{203 + level}.png").convert("RGBA")
    assert data.size == (218, 152)
    source = data.crop((63, 14, 155, 138))
    blue = Image.new("RGBA", source.size)
    generic = Image.new("RGBA", source.size)
    for y in range(source.height):
        for x in range(source.width):
            r, g, b, a = source.getpixel((x, y))
            if a:
                pixel = lcd(x, r >> 3, (g >> 3) * 2 + 1, b >> 3)
                blue.putpixel((x, y), pixel)
                generic.putpixel((x, y), pixel)
            elif r:
                # The 55X5 extractor preserves the packed edge codes in RGB
                # even where its binary alpha is zero. The six edge weights
                # below reproduce every blended pixel of the five-bar LCD.
                weight = 39 * ((g >> 3 & 3) | (b >> 5 & 4))
                assert 0 < weight < 256 and r in (74, 189)
                fg = (8, 42, 2) if r == 74 else (23, 46, 23)
                red, green, blue_channel, _ = background.getpixel((72 + x, 50 + y))
                bg = (red >> 3, green >> 2, blue_channel >> 3)
                mixed = [(f * (256 - weight) + c * weight) >> 8 for f, c in zip(fg, bg)]
                blue.putpixel((x, y), lcd(x, *mixed))
                generic.putpixel((x, y), lcd(x, *fg)[:3] + (256 - weight,))
    return blue, generic


def verify(frame, background, parts):
    result = background.copy()
    top = 292 - result.height
    for image, x, y in parts:
        result.alpha_composite(image, (x - 2, y - top))
    reference = frame.crop((2, top, 238, 292))
    diff = ImageChops.difference(result.convert("RGB"), reference.convert("RGB"))
    diff.paste((0, 0, 0), (0, 0, *result.size), ImageChops.invert(result.getchannel("A")))
    assert diff.getbbox() is None, diff.getbbox()
    print(result.size, result.getchannel("A").histogram()[255], "opaque pixels match")


def main():
    up = Image.open(CAPTURES / "volume.png").convert("RGBA")
    unmuted = Image.open(CAPTURES / "unmuted.png").convert("RGBA")
    popup = opaque_art(ASSETS / "themes/Blue Impressions/popup.png")
    volume, note = panel(popup, 196), panel(popup, 130)
    icon = headset(up)
    check = opaque_art(ASSETS / "art/693-2.png")
    title = label(up, volume, 37, 110, 76)
    message = label(unmuted, note, 12, 174, 89)
    # Each half is a 4x3 grid of 92x124 cells. Cell zero holds the small art.
    sheet = Image.new("RGBA", (368, 744))
    sheet.paste(check, (0, 0))
    sheet.paste(Image.open(ASSETS / "art/handset.png"), (54, 0))
    sheet.paste(title, (0, 46))
    sheet.paste(message, (0, 62))
    for level in range(11):
        x, y = (level + 1) % 4 * 92, (level + 1) // 4 * 124
        blue, generic = meter(level, volume)
        sheet.paste(blue, (x, y))
        sheet.paste(generic, (x, y + 372))
        if level == 5:
            verify(up, volume, [(icon, 12, 106), (title, 37, 110), (blue, 74, 146)])
    verify(unmuted, note, [(message, 12, 174), (check, 174, 204)])
    OUT.mkdir(exist_ok=True)
    for name, image in [("popup", popup), ("headset", icon), ("indicators", sheet)]:
        image.save(OUT / (name + ".png"), optimize=True)


if __name__ == "__main__":
    main()
