"""Rebuild the offline Download! art from the EJ 03.50 preinstalled suite."""
from io import BytesIO
from pathlib import Path
from struct import unpack_from
from zipfile import ZipFile

from PIL import Image


def extract():
    root = Path(__file__).resolve().parents[1]
    source = root / "build/0350/content/ej_blu/fs/predefjava/predefcollections"
    jar, = source.glob("down*.jar")
    target = root / "app/src/main/assets/download"
    target.mkdir(exist_ok=True)
    with ZipFile(jar) as suite:
        skin = suite.read("resource/skin240.skin")
        lang = suite.read("lang.xx")

        def label(index):
            # Big-endian offset table followed by length-prefixed UTF strings.
            offset, = unpack_from(">H", lang, 2 * index)
            size, = unpack_from(">H", lang, offset)
            return lang[offset + 2:offset + 2 + size].decode()

        if (b"MIDlet-Version: 3.2.8" not in suite.read("META-INF/MANIFEST.MF")
                or not skin.startswith(b"\x00\x0cNCD_Skin_4.2")
                or label(270) != "Download!" or label(292) != "Download latest content?"):
            raise ValueError(f"Unexpected Download! resources in {jar}")

        for name in ("Splash", "skin_tabview_bg", "skin_tab_hilight", "skin_scrollbar",
                     "skin_left_arrow", "skin_right_arrow", "skin_selection_highlight",
                     "skin_dialog_bg", "icon_main", "icon_search", "icon_my_items",
                     "icon_my_downloads", "icon_my_favourites", "icon_my_subscriptions"):
            path = f"graphics/{name}.png"
            if path.encode() not in skin:
                raise ValueError(f"{path} missing from skin")
            data = suite.read(path)
            if name == "skin_tabview_bg":
                # The upper two bands hold the tabs and category. Only the list
                # gradient below them stretches on screens taller than 320.
                image = Image.open(BytesIO(data)).convert("RGBA")
                if image.size != (240, 248):
                    raise ValueError(image.size)
                image.crop((0, 0, 240, 83)).save(target / "tabs.png")
                image.crop((0, 83, 240, 248)).save(target / "list.png")
            else:
                (target / f"{name}.png").write_bytes(data)


if __name__ == "__main__":
    extract()
