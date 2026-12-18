"""Verify the EJ 03.50 standby clock against the offline guest's own LCD.

Run from the project root with build/arm-tools and tools/rm362 on PYTHONPATH.
The L strip alpha.png contains 0 through 9 and the colon at LCD y=10..33.
comparison.json records SHA-256 over raw L and cropped RGB bytes in row order.
Only simulated keys change the time and visibility. The separate glyph probe
uses the guest's Thumb renderer and a scratch stack, never the host clock.
"""
import argparse
from hashlib import sha256
import json
from pathlib import Path
import struct

from PIL import Image
import unicorn.arm_const as arm

from call_lcd import CallLab


OUT = Path("build/clock20")
TIMES = ("0900", "1111", "2345", "0607", "1819", "1234", "2058")
FIELD = (195, 10, 240, 34)
BASELINE = 32
CHARS = "0123456789:"


def glyph(machine, char):
    """Call the routine used at 013D5412 with the standby Digi face."""
    cpu = machine.cpu
    state = cpu.context_save()
    result, stop = 0x7FE000, 0x7F8000
    try:
        cpu.mem_write(result, bytes(128))
        for i, value in enumerate((0x03289ED0, result, ord(char), 0x0326610C)):
            cpu.reg_write(arm.UC_ARM_REG_R0 + i, value)
        cpu.reg_write(arm.UC_ARM_REG_SP, 0x7FDF00)
        cpu.reg_write(arm.UC_ARM_REG_LR, stop | 1)
        cpu.emu_start(0x013F419F, stop, count=2_500_000)
        if machine.pc != stop:
            raise RuntimeError(f"Glyph {char!r} stopped at {machine.pc:08x}")
        desc = cpu.mem_read(result, 16)
        ptr = int.from_bytes(desc[:4], "big")
        if not ptr:
            raise ValueError(f"No glyph for {char!r}")
        bitmap = int.from_bytes(cpu.mem_read(ptr, 4), "big")
        data = cpu.mem_read(bitmap, ((desc[10] + 1) // 2) * desc[8])
        return desc[8:].hex(), data.hex()
    finally:
        cpu.context_restore(state)


def date_menu(lab):
    lab.press("Return", "Left", "Return", *["Down"] * 4, "Return")


def collect():
    lab = CallLab("build/0350/rm362__03.50.mcusw", OUT)
    lab.boot()
    OUT.mkdir(parents=True, exist_ok=True)
    font = {c: glyph(lab.machine, c) for c in CHARS}
    (OUT / "clock.json").write_text(json.dumps(font, indent=2) + "\n", encoding="ascii")
    for time in TIMES:
        if time != "0900":
            date_menu(lab)
            lab.press("Return", "Down", *time, "Return", "F2", "F2", "F2")
        lab.machine.run(300)
        lab.capture(time)
    # Date and time format > Time > Clock > Hide clock
    date_menu(lab)
    lab.press("Down", "Return", "Down", "Return", "Return", "Down", "Return", *["F2"] * 5)
    lab.machine.run(300)
    lab.capture("hidden")


def decode(char, record):
    """Unpack high nibble first and position the ink inside its advance."""
    metrics, bits = record
    h, bearing, w, left, right = struct.unpack(">BBBxbbxx", bytes.fromhex(metrics))
    advance = left + w + right
    if advance != (5 if char == ":" else 10):
        raise ValueError(f"Unexpected advance for {char!r}")
    stride = w + w % 2
    pixels = bytes(17 * int(n, 16) for n in bits)
    bitmap = Image.frombytes("L", (stride, h), pixels).crop((0, 0, w, h))
    cell = Image.new("L", (advance, FIELD[3] - FIELD[1]))
    cell.paste(bitmap, (left, BASELINE - FIELD[1] - bearing))
    # Some bearings place blank rows or columns outside the cell.
    if cell.histogram()[1:] != bitmap.histogram()[1:]:
        raise ValueError(f"Clipped ink for {char!r}")
    return cell


def strip(cells, text):
    result = Image.new("L", (sum(cells[c].width for c in text), FIELD[3] - FIELD[1]))
    x = 0
    for c in text:
        result.paste(cells[c], (x, 0))
        x += cells[c].width
    return result


def composite(x, background, alpha):
    # Empirical RGB565 blend for the default Blue Impressions foreground.
    r, g, b = background

    def blend(bg, fg):
        return fg if alpha == 255 else bg + ((alpha * (fg - bg) + 15) >> 8)

    r, g, b = blend(r >> 3, 25), blend(g >> 2, 51), blend(b >> 3, 25)
    # The MCU expands even-column blue as six bits, taking bit 0 from green.
    blue = (b << 3) | (b >> 2) if x % 2 else (b << 3) | ((g & 1) << 2) | (b >> 3)
    return (r << 3) | (r >> 2), (g << 2) | (g >> 4), blue


def crop(name):
    with Image.open(OUT / (name + ".png")) as image:
        return image.crop(FIELD)


def verify():
    records = json.loads((OUT / "clock.json").read_text(encoding="ascii"))
    cells = {c: decode(c, records[c]) for c in CHARS}
    atlas = strip(cells, CHARS)
    atlas.save(OUT / "alpha.png")
    digest = sha256(atlas.tobytes()).hexdigest()
    print(f"Raw {atlas.width}x{atlas.height} L SHA-256 {digest}")
    bg = crop("hidden")
    checks = {}
    for t in TIMES:
        mask = strip(cells, t[:2] + ":" + t[2:])
        actual = crop(t)
        errors = 0
        for y in range(mask.height):
            for x in range(mask.width):
                p = (x, y)
                expected = composite(FIELD[0] + x, bg.getpixel(p), mask.getpixel(p))
                errors += expected != actual.getpixel(p)
        print(f"{t}  {errors}/{mask.width * mask.height} RGB pixels differ")
        checks[t] = {"mismatches": errors, "rgb_sha256": sha256(actual.tobytes()).hexdigest()}
    report = {"field": FIELD, "baseline": BASELINE, "alpha_sha256": digest, "times": checks}
    (OUT / "comparison.json").write_text(json.dumps(report, indent=2) + "\n", encoding="ascii")
    if any(check["mismatches"] for check in checks.values()):
        raise RuntimeError("Standby clock differs from guest LCD")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--verify-only", action="store_true", help="reuse saved guest captures and glyphs")
    if not parser.parse_args().verify_only:
        collect()
    verify()
