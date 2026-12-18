"""Pair the original and Android recipient editors and compare matching regions."""
from pathlib import Path
from PIL import Image, ImageChops, ImageStat

TO = (2, 81, 224, 119)
KEYS = (0, 294, 240, 320)
PICK = (2, 186, 238, 292)
SYMBOLS = (2, 120, 238, 292)

PAIRS = [
    ("recipient18/replay", "new", KEYS),
    ("recipient18/replay", "ad", TO),
    ("recipient18/replay", "match", TO),
    ("recipient18/replay", "up", TO),
    ("recipient18/replay", "miss", (0, 48, 240, 88)),
    ("recipient18/replay", "heldhash", (0, 214, 240, 292)),
    ("recipient18/replay", "numdigits", TO),
    ("recipient18/replay", "mamat", (0, 252, 232, 290)),
    ("recipient18/replay", "pick", PICK),
    ("recipient18/replay", "pickhome", PICK),
    ("recipient18/replay", "homechosen", TO),
    ("source18", "viaNames", (0, 48, 224, 150)),
    ("source18", "home", PICK),
    ("source18", "resolved", TO),
    ("glyph18", "syma", SYMBOLS),
    ("glyph18", "smilea", SYMBOLS),
    ("glyph18", "insert01", (2, 152, 224, 236)),
]


def main():
    out = Path("build/recipient-pairs")
    out.mkdir(exist_ok=True, parents=True)
    for folder, name, box in PAIRS:
        guest = Image.open(f"build/{folder}/{name}.png").convert("RGB")
        apk = Image.open(f"build/screens/recipient18-{name}.png").convert("RGB")
        assert guest.size == (240, 320) and apk.size == (480, 640)
        apk = apk.resize(guest.size, Image.Resampling.NEAREST)
        pair = Image.new("RGB", (488, 320), "#191d23")
        pair.paste(guest)
        pair.paste(apk, (248, 0))
        pair.save(out / ("sms-" + name + ".png"))
        diff = ImageChops.difference(guest, apk).crop(box)
        means = ImageStat.Stat(diff).mean
        print(name, "mean absolute RGB error", *(round(v, 2) for v in means))


if __name__ == "__main__":
    main()
