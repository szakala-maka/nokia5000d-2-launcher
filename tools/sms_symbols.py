"""Extract SMS foregrounds from tools/rm362/glyph_lcd.py captures (03.50)."""
from pathlib import Path

from PIL import Image


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "build/glyph18"
DEST = ROOT / "app/src/main/assets/sms"


def unselected(name, width, height):
    a, b = [Image.open(SOURCE / f"{name}{suffix}.png").convert("RGB")
            for suffix in "ab"]
    # Each pair has the cursor in cell zero then cell one.
    box = (10, 126, 10 + width, 126 + height)
    if a.getpixel((10, 126)) != b.getpixel((10 + width, 126)):
        raise ValueError(f"Unexpected selection in {name}")
    a.paste(b.crop(box), box)
    return a


def symbols():
    lcd = unselected("sym", 22, 26)
    mask = Image.new("L", (198, 130))
    for y in range(mask.height):
        for x in range(mask.width):
            # The LCD alternates blue levels on odd and even columns. Recover
            # black glyph coverage from the adjacent background of each row.
            bg = lcd.getpixel((8 + x % 2, 126 + y))
            ink = lcd.getpixel((10 + x, 126 + y))
            alpha = round(255 * (1 - sum(ink) / sum(bg)))
            if alpha > 6:
                mask.putpixel((x, y), alpha)
    for name, color in (("symbols", "black"), ("selected", "white")):
        grid = Image.new("RGBA", mask.size, color)
        grid.putalpha(mask)
        grid.save(DEST / f"{name}.png", optimize=True)


def faces():
    lcd = unselected("smile", 51, 40)
    for i in range(16):
        left, top = 21 + i % 4 * 51, 127 + i // 4 * 40
        face = Image.new("RGBA", (30, 30))
        for y in range(30):
            for x in range(30):
                bg = lcd.getpixel((8 + (left + x) % 2, top + y))
                rgb = lcd.getpixel((left + x, top + y))
                if max(abs(a - b) for a, b in zip(rgb, bg)) > 8:
                    face.putpixel((x, y), (*rgb, 255))
        if not 600 < face.getchannel("A").histogram()[255] < 700:
            raise ValueError(f"Unexpected foreground for face {i}")
        face.save(DEST / f"face{i}.png", optimize=True)


if __name__ == "__main__":
    DEST.mkdir(parents=True, exist_ok=True)
    symbols()
    faces()
    # The green rectangles have different measured widths. Avoid wallpaper pixels.
    for frame, mode, width in [(1, "upper", 29), (2, "lower", 26)]:
        path = ROOT / f"build/recipient18/replay/hash{frame}.png"
        with Image.open(path) as image:
            image.convert("RGB").crop((96, 2, 96 + width, 20)).save(
                DEST.parent / f"art/mode-{mode}.png")
