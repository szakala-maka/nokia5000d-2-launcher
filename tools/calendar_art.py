"""Recover the detail indicators after the Calendar entries and repeat replays."""
import argparse
from pathlib import Path
from PIL import Image, ImageChops

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--check", action="store_true", help="compare against the installed artwork")
args = parser.parse_args()
assets = Path("app/src/main/assets/art")
empty = Image.open("build/entries21/empty.png").convert("RGB")
for name, frame, y, count in [
    ("bell", "entries21/meeting_detail", 48, 251),
    ("repeat", "repeat21/replay/det", 78, 137),
]:
    # The detail and empty views use the same background at these coordinates.
    box = (200, y, 224, y + 24)
    icon = Image.open(f"build/{frame}.png").convert("RGB").crop(box)
    delta = ImageChops.difference(icon, empty.crop(box))
    r, g, b = delta.split()
    mask = ImageChops.lighter(r, ImageChops.lighter(g, b)).point(lambda p: 255 if p else 0)
    assert mask.histogram()[255] == count, frame
    icon.putalpha(mask)
    dest = assets / f"calendar-{name}.png"
    if args.check:
        assert Image.open(dest).convert("RGBA").tobytes() == icon.tobytes(), dest
    else:
        icon.save(dest)
    print(dest, count, "opaque pixels")
