"""Offline RM-362 03.50 SMS symbol picker probes."""
import json
from pathlib import Path
from PIL import Image, ImageChops
from call_lcd import CallLab


def walk(lab, prefix, keys):
    """Capture each step and show the changed rectangle in LCD coordinates."""
    def frame():
        return Image.frombytes("RGB", (240, 320), bytes(lab.machine.panel.pixels))

    before = frame()
    for i, key in enumerate(keys, 1):
        lab.press(key)
        name = f"{prefix}{i:02d}"
        lab.capture(name)
        after = frame()
        print(key, ImageChops.difference(before, after).getbbox(), flush=True)
        before = after


def pair(lab, name):
    lab.capture(name + "a")
    lab.press("Right")
    lab.capture(name + "b")
    lab.press("Left")


def tables(lab):
    """Read the two contiguous UTF-16BE tables while the picker is open."""
    ram = bytes(lab.machine.cpu.mem_read(0x03000000, 0x400000))

    def read(prefix, count):
        offset = ram.index(prefix.encode("utf-16-be"))
        return ram[offset:offset + 2 * count].decode("utf-16-be")

    symbols = read(".,'?!", 41)
    if not symbols.endswith("\uf700\uf706"):
        raise ValueError("Unexpected space and line break glyphs")
    faces = read(":-):-D;-)", 48)
    data = {"symbols": list(symbols[:-2] + " \n"),
            "smileys": [faces[i:i+3] for i in range(0, 48, 3)]}
    (lab.output / "tables.json").write_text(
        json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    lab = CallLab("build/0350/rm362__03.50.mcusw", Path("build/glyph18"))
    lab.boot()
    lab.press("Left", "Down")
    lab.capture("blank")
    lab.press("*")
    pair(lab, "sym")
    lab.press("*")
    pair(lab, "smile")
    tables(lab)
    walk(lab, "sd", ["Down"] * 5 + ["Up", "Left", "Right"])
    walk(lab, "digit", "12345")  # #15 in a blank SMS
    lab.press("F2", "F2", "F2", "*")
    walk(lab, "down", ["Down"] * 9)
    walk(lab, "num", "67891")
    lab.press("F2", "*", "*", "Return")
    lab.capture("insert01")
    lab.press("*")
    walk(lab, "wrap", ["Up", "Down", "Left", "Down", "Up", "Up", "Down",
                       "Right", "*", "*"])
    walk(lab, "tail", ["*", "Left", "Up", "Right", "Down", "Down"])
    lab.press("Left", "Left", "Return")
    lab.capture("space")
    lab.press("*", "*", "Left", "Return")
    lab.capture("newline")
