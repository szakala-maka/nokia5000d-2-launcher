"""Verify Blue Impressions bars on default 480 x 640 smoke-test captures."""

from hashlib import sha256
from pathlib import Path
from menu_fonts import load, render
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

# The reference digest comes from a second extraction validated on seven LCDs.
clock = load()[6]
strip = render(clock, "0123456789:", 0, 32).crop((0, 10, 105, 34))
assert sha256(strip.tobytes()).hexdigest() == (
    "753670645d26dc7e20937944fe28c30f3be0c3a1ce101e25e1e4cca4823877e2"
)
for ch, (_, _, _, advance) in clock.items():
    assert advance == (5 if ch == ":" else 10)

# Identify the visible time without assuming the AVD clock or capture second.
# Only fully covered pixels should be the exact foreground colour.
for x, choices in [(195,"0123456789"), (205,"0123456789"), (215,":"),
                   (220,"0123456789"), (230,"0123456789")]:
    width = clock[choices[0]][3]
    box = (x, 10, x+width, 34)
    actual = [standby.getpixel((i, j)) == (206, 207, 206)
              for j in range(10, 34) for i in range(x, x+width)]
    assert any(actual == [v == 255 for v in render(clock, ch, x, 32).crop(box).tobytes()]
               for ch in choices), ("Unexpected clock cell", x)
print("Antenna, battery, text colours and all five standby clock cells verified")
