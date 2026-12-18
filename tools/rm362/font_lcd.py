"""Extract real four-bit text masks using the offline 03.50 EJ font engine.

The guest boots normally, then the menu reveals the seven font handles.
Only the offline workbench executes the renderer. The native app uses the
resulting atlas. Run tools/earlier.py first to obtain the EJ cmap tables.
"""
import argparse
import json
from pathlib import Path
import struct
import unicodedata

import unicorn
import unicorn.arm_const as arm
from call_lcd import CallLab

# Order matches MenuType.java. The high byte is Nokia's size selector.
FACES = [(0x1009,"CNDS"), (0x1411,"STSB"), (0x1811,"STSB"), (0x1801,"RGLR"),
         (0x1401,"RGLR"), (0x1001,"RGLR"), (0x1219,"DIGI")]
LOOKUP = 0x013F419F
CALLSITE = 0x013D5412
RETURN, OUT = 0x007F8000, 0x007FE000


def coverage(path):
    """Read the Unicode BMP format 4 cmap of a recovered EJ face."""
    data = path.read_bytes()

    def u16(pos):
        return struct.unpack_from(">H", data, pos)[0]

    for i in range(12, 12 + u16(4)*16, 16):
        if data[i:i+4] != b"cmap":
            continue
        table = struct.unpack_from(">I", data, i+8)[0]
        for k in range(table+4, table+4+8*u16(table+2), 8):
            sub = table + struct.unpack_from(">I", data, k+4)[0]
            if u16(sub) != 4:
                continue
            count = u16(sub+6)//2
            codes = set()
            for j in range(count):
                end = sub + 14 + 2*j
                start = end + count*2 + 2
                delta = start + count*2
                offset = delta + count*2
                for code in range(u16(start), u16(end)+1):
                    glyph = code
                    if u16(offset):
                        glyph = u16(offset + u16(offset) + 2*(code-u16(start)))
                    if glyph and (glyph + u16(delta)) % 65536:
                        codes.add(code)
            # Combining marks and complex scripts use Android's shaping fallback.
            return sorted(c for c in codes if 32 <= c < 0xE000 and
                          not unicodedata.category(chr(c)).startswith(("M", "C")))
    raise ValueError(f"No format 4 cmap in {path}")


def word(cpu, addr):
    return int.from_bytes(cpu.mem_read(addr, 4), "big")


def handles(lab):
    found = {}

    def record(cpu, address, size, data):
        font = cpu.reg_read(arm.UC_ARM_REG_R0)
        found[word(cpu, font+36)] = (font, cpu.reg_read(arm.UC_ARM_REG_R3))

    cpu = lab.machine.cpu
    hook = cpu.hook_add(unicorn.UC_HOOK_CODE, record, begin=CALLSITE, end=CALLSITE)
    cpu.ctl_flush_tb()
    try:
        for name, keys in [("main", ["Return"]), ("settings", ["Left","Return"]),
                           ("standby", ["F2","F2"])]:
            lab.press(*keys)
            lab.capture(name)
    finally:
        cpu.hook_del(hook)
        cpu.ctl_flush_tb()
    return found


def glyph(cpu, font, context, code):
    # At guest idle, borrow the firmware's own cache and restore the registers
    # after each lookup. Use a separate stack and a unique Thumb return site.
    saved = cpu.context_save()
    try:
        for reg, value in [(arm.UC_ARM_REG_R0,font), (arm.UC_ARM_REG_R1,OUT),
                           (arm.UC_ARM_REG_R2,code), (arm.UC_ARM_REG_R3,context),
                           (arm.UC_ARM_REG_SP,OUT-256), (arm.UC_ARM_REG_LR,RETURN|1)]:
            cpu.reg_write(reg,value)
        cpu.mem_write(OUT, bytes(16))
        cpu.emu_start(LOOKUP, RETURN, count=2500000)
        if cpu.reg_read(arm.UC_ARM_REG_PC) != RETURN or not word(cpu, OUT):
            raise RuntimeError(f"Unsettled glyph U+{code:04X}")
        metrics = bytes(cpu.mem_read(OUT+8, 8))
        height, top, width, kind, left, right = struct.unpack(">BBBBbbxx", metrics)
        if kind != 7 or not 0 < width+left+right <= 64 or max(width,height,top) > 64:
            raise ValueError(f"Unexpected metrics {metrics.hex()} for U+{code:04X}")
        data = cpu.mem_read(word(cpu, word(cpu,OUT)), ((width+1)//2)*height)
        return metrics.hex(), data.hex()
    finally:
        cpu.context_restore(saved)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=Path("build/font-lcd"))
    args = parser.parse_args()
    base = Path("build/0350")
    lab = CallLab(str(base/"rm362__03.50.mcusw"), args.output)
    lab.boot()
    fonts = handles(lab)
    cpu = lab.machine.cpu
    for index,(selector,face) in enumerate(FACES):
        font, context = fonts[selector]
        if word(cpu,font+36) != selector:
            raise ValueError("Font handle changed")
        if face == "DIGI":
            codes = list(map(ord, "0123456789:"))
        else:
            folder = base / ("typography" if face == "CNDS" else "font")
            codes = coverage(folder/(face+".ttf"))
        table = {chr(c):glyph(cpu,font,context,c) for c in codes}
        (args.output/f"face{index}.json").write_text(json.dumps(table),encoding="ascii")
        print(face, hex(selector), len(table), flush=True)


if __name__ == "__main__":
    main()
