"""Compare a previous Android capture and the current APK to one firmware LCD.

Before the upgrade, save the previous build/system-pairs/*.png and the menu.png
and settings.png from build/screens under build/font20/before. Run smoke.py,
system_settings_smoke.py and compare_system_settings.py on the new installation.
"""
from pathlib import Path
from statistics import mean
from PIL import Image, ImageChops, ImageStat
from compare_system_settings import SCREENS
from menu_fonts import load, render

BASE = Path("build/font20")
BEFORE = BASE / "before"


def lcd(file):
    image = Image.open(file).convert("RGB")
    assert image.size == (480, 640)
    return image.resize((240, 320), Image.Resampling.NEAREST)


def compare(name, guest, old, new):
    # Include text, icons, highlight, background and softkeys. Skip live indicators.
    def error(im):
        diff = ImageChops.difference(guest, im).crop((0, 22, 240, 320))
        return mean(ImageStat.Stat(diff).mean)
    out = Image.new("RGB", (736, 320), "#191d23")
    for x, image in zip((0, 248, 496), (guest, old, new)):
        out.paste(image, (x, 0))
    out.save(BASE / ("type-" + name + ".png"))
    a, b = error(old), error(new)
    print(f"{name:24} {a:.3f} {b:.3f}")
    return a, b


def check_labels(name, guest, app, faces):
    # Observed pen positions and foreground values on Blue Impressions.
    labels = {
        "settings": [(3,"Profiles",48,72,255), (3,"Themes",48,132,206),
                     (3,"Tones",48,192,206), (4,"1",239,39,206),
                     (2,"Select",120,315,206), (1,"Settings",2,39,206), (1,"Back",238,316,206)],
        "paired": [(3,"Add new device",28,70,255)],
        "access-points": [(2,"Activate",120,315,206)],
        "menu": [(0,"Gallery",111,206,255), (0,"Apps.",111,287,206),
                 (0,"Web",185,287,206), (0,"Messaging",37,125,206)],
    }
    for role, text, x, pen, red in labels[name]:
        face = faces[role]
        width = sum(face[c][3] for c in text) + max(0, -face[text[0]][2])
        if role in (0, 2):
            x -= width // 2
        elif x > 230:
            x -= width
        mask = render(face, text, x, pen)
        box = mask.getbbox()
        solid = mask.crop(box).point(lambda v: 255 * (v == 255))
        assert solid.histogram()[255] > 20
        for image in (guest, app):
            actual = image.crop(box).getchannel("R").point(lambda v: 255 * (v == red))
            assert actual.tobytes() == solid.tobytes(), text


def main():
    faces = load()
    for name, source in [("menu", "main"), ("settings", "settings")]:
        guest = Image.open(f"build/font-lcd/{source}.png").convert("RGB")
        app = lcd(f"build/screens/{name}.png")
        check_labels(name, guest, app, faces)
        compare(name, guest, lcd(BEFORE / (name+".png")), app)
    results = []
    for names in SCREENS.values():
        for name in names.split():
            path = "settings-" + name + ".png"
            old = Image.open(BEFORE/path).convert("RGB")
            new = Image.open(Path("build/system-pairs")/path).convert("RGB")
            guest = old.crop((0, 0, 240, 320))
            assert guest.tobytes() == new.crop((0, 0, 240, 320)).tobytes()
            box = (248, 0, 488, 320)
            if name in ("paired", "access-points"):
                check_labels(name, guest, new.crop(box), faces)
            results.append(compare(name, guest, old.crop(box), new.crop(box)))
    print("Settings screens improved", sum(a>b for a, b in results), "of", len(results))
    print("Mean absolute channel errors", *(mean(values) for values in zip(*results)))


if __name__ == "__main__":
    main()
