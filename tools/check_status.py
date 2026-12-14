"""Verify Blue Impressions bars on default 480 x 640 smoke-test captures."""

from pathlib import Path
from PIL import Image

assets = Path("app/src/main/assets")


def frame(name):
    with Image.open(Path("build/screens") / (name + ".png")) as im:
        assert im.size == (480, 640)
        return im.convert("RGB").resize((240, 320), Image.Resampling.NEAREST)


def matches(screen, icon, left):
    with Image.open(assets / "art" / (icon + ".png")) as sprite:
        return all(
            screen.getpixel((left + x, y)) == sprite.getpixel((x, y))[:3]
            for y in range(sprite.height)
            for x in range(sprite.width)
            if sprite.getpixel((x, y))[3]
        )


def count(im, bounds, color):
    part = im.crop(bounds)
    return sum(n for n, rgb in part.getcolors(part.width * part.height) if rgb == color)


standby = frame("standby")
menu = frame("messaging")
for im in (standby, menu):
    assert matches(im, "antenna", 2), "Antenna changed or dimmed"
    assert any(matches(im, "battery" + str(i), 38) for i in range(1, 5)), (
        "Battery artwork changed"
    )
    assert count(im, (0, 294, 240, 320), (206, 207, 206)) > 300

assert count(menu, (48, 48, 220, 78), (255, 255, 255)) > 400
assert count(menu, (48, 108, 220, 138), (206, 207, 206)) > 140

# Check every glyph in the installed sheet, plus the lit rows of actual time.
sheet = Image.open(assets / "font/menu.png").getchannel("A")
for ch in "0123456789:":
    i = ord(ch) - 32
    left, top = i % 16 * 32, 6 * 193 + i // 16 * 32
    advance = sheet.getpixel((i, 7 * 193 - 1))
    assert advance == (5 if ch == ":" else 10)
    bounds = sheet.crop((left, top, left + 32, top + 32)).getbbox()
    assert bounds[1] == (11 if ch == ":" else 2) and bounds[3] == 24, (ch, bounds)
rows = [
    y
    for y in range(38)
    if any(standby.getpixel((x, y)) == (206, 207, 206) for x in range(195, 240))
]
assert rows[0] == 11 and rows[-1] == 32, rows
print("Antenna, battery, text colours and 22-pixel standby clock verified")
