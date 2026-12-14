"""Install the EJ calendar backgrounds and original form controls after earlier.py."""
from pathlib import Path
from xml.etree import ElementTree
from shutil import copyfile
from PIL import Image, ImageChops
from graphics import bitmap, uint

assets = Path("app/src/main/assets")
alarm = Image.open("docs/screens/firmware-alarm.png").convert("RGB")
base = Image.open("docs/screens/firmware-menu.png").convert("RGB")
box = (64, 0, 94, 22)
pencil = alarm.crop(box)
mask = ImageChops.difference(pencil, base.crop(box)).convert("L")
pencil.putalpha(mask.point(lambda x: 255 if x > 4 else 0))
pencil.save(assets / "art/pencil.png")
alarm.crop((96,2,124,20)).save(assets / "art/mode-numbers.png")
editor = Image.open("docs/screens/firmware-editor.png").convert("RGB")
editor.crop((96,2,124,20)).save(assets / "art/mode-sentence.png")
types = Image.open("docs/screens/firmware-new-note.png").convert("RGB")
for name, top in (("reminder",53), ("anniversary",189)):
    icon = types.crop((2,top,26,top+24))
    # The highlight and list background are flat across each scanline.
    background = types.crop((27,top,28,top+24)).resize((24,24))
    mask = ImageChops.difference(icon, background).convert("L")
    icon.putalpha(mask.point(lambda x: 255 if x > 12 else 0))
    icon.save(assets / "art" / f"{name}.png")

for index in (18, 30, 31, 75, 664, 665, 779, 780, 833, 835):
    copyfile(f"build/graphics/{index}.png", assets / "art" / f"{index}.png")

def install(path, target, output):
    data = path.read_bytes()
    if data.startswith(b"NFIM"):
        pos = data.index(b"BMP0") + 4
        image = bitmap(data[pos+4:pos+4+uint(data,pos)], uint(data,8), uint(data,12))
    else:
        image = Image.open(path)
    if output == "calendar" and image.size != (240,320):
        raise ValueError(path)
    image.save(target / (output + ".png"))


for folder in Path("build/0350/content/ej_blu/themes").iterdir():
    root = ElementTree.parse(folder / "theme_descriptor.xml")
    target = assets / "themes" / folder.name.rstrip("2")
    for output, node, key in [("form", "highlight", "forms_unselected"),
                              ("calendar", "calendar_bg", "january")]:
        path = folder / root.find(node).attrib[key]
        install(path, target, output)

# The remaining themes have a newer XML vocabulary.
for descriptor in Path("build/content/el_black/themes").glob("*/theme.xml"):
    folder = descriptor.parent
    root = ElementTree.parse(descriptor)
    target = assets / "themes" / folder.name
    month = root.find(".//month-background[@month='january']/background")
    install(folder / month.attrib["source"], target, "calendar")
    install(folder / "form_unselected_222x38.png", target, "form")
    install(folder / "form_selected_222x38.png", target, "selected")
    install(folder / "message_box_background_236x133.png", target, "popup")
