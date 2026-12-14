"""Read the two distinct RM-362 layout banks using the MCU's Thumb routines."""

import hashlib
import struct

from unicorn import UC_ARCH_ARM, UC_MODE_BIG_ENDIAN, UC_MODE_THUMB, UC_PROT_EXEC, UC_PROT_READ, Uc
from unicorn.arm_const import UC_ARM_REG_LR, UC_ARM_REG_PC, UC_ARM_REG_R0, UC_ARM_REG_SP


_BASE = 0x01000000
_BUILDS = {
    # Profile directory, select, open, next, active bank byte
    "6ad5628c7bb9cf7d59b9eb0ee7337bacb9e6b4769e82ec70b048c222acb8ee68":
        (0x019F3598, 0x0142A14C, 0x0142A20C, 0x0142A2AE, 0x03062D54),
    "87b71e1d98820c256550e7fb724cb970d1c467c7fc4ab63b8832110c386d8291":
        (0x01A08FB4, 0x014557F0, 0x01455898, 0x0145593A, 0x0306421C),
}
_CONTEXT = 0x03010000
_OUTPUT = _CONTEXT + 0x40
_RETURN = 0x03000000

Zone = tuple[int, int, int, int, int, int]
Bank = dict[int, list[Zone]]


def _decode(mcu: bytes, bank: int, profiles: int) -> Bank:
    """Walk records by length, independently of the firmware's ID lookups."""
    zones, rects = struct.unpack_from(">II", mcu, profiles - _BASE + bank * 16 + 4)
    limit = (rects - zones) // 4
    layouts = {}
    index = 1
    while index < limit:
        addr = zones - _BASE + 4 * index
        template, count, flags = struct.unpack_from(">HBB", mcu, addr)
        if (template, count, flags) == (0, 0, 0):
            index += 1
            continue
        if template != index or index + count >= limit:
            raise ValueError(f"Bad layout header in bank {bank} at {index:#x}")
        row = []
        for i in range(count):
            zone, variant, slot = struct.unpack_from(">HBB", mcu, addr + 4 * (i + 1))
            offset = rects - _BASE + 4 * (zone + 2 * variant - 1)
            row.append((zone, slot, *struct.unpack_from(">hhHH", mcu, offset)))
        layouts[template] = row
        index += count + 1
    return layouts


def read_layouts(mcu: bytes) -> list[Bank]:
    """Return template ID -> ordered (zone_id, slot, x, y, width, height) for each bank."""
    build = _BUILDS.get(hashlib.sha256(mcu).hexdigest())
    if not build:
        raise ValueError("Expected decoded RM-362 03.50 or 05.45 MCU")
    profiles, select, open_template, next_zone, active = build
    cpu = Uc(UC_ARCH_ARM, UC_MODE_THUMB | UC_MODE_BIG_ENDIAN)
    cpu.mem_map(_BASE, (len(mcu) + 4095) & ~4095, UC_PROT_READ | UC_PROT_EXEC)
    cpu.mem_write(_BASE, mcu)
    cpu.mem_map(0x03000000, 0x100000)

    def call(address, *args):
        for i, value in enumerate(args):
            cpu.reg_write(UC_ARM_REG_R0 + i, value)
        cpu.reg_write(UC_ARM_REG_SP, 0x030FF000)
        cpu.reg_write(UC_ARM_REG_LR, _RETURN | 1)
        cpu.emu_start(address | 1, _RETURN, count=20000)
        if cpu.reg_read(UC_ARM_REG_PC) != _RETURN:
            raise RuntimeError(f"MCU layout routine {address:#x} did not return")
        return cpu.reg_read(UC_ARM_REG_R0)

    banks = []
    for bank, selector in enumerate((1, 25)):
        call(select, selector)
        if cpu.mem_read(active, 1)[0] != bank:
            raise RuntimeError(f"MCU failed to select layout bank {bank}")
        expected = _decode(mcu, bank, profiles)
        layouts = {}
        for template in range(1, max(expected)+1):
            if not call(open_template, _CONTEXT, template):
                continue
            row = []
            while (cursor := call(next_zone, _CONTEXT, len(row), _OUTPUT)):
                if cursor != len(row) + 1 or cursor > 255:
                    raise RuntimeError(f"Invalid layout cursor for template {template:#x}")
                # The output struct reverses the dimensions relative to the ROM record.
                zone, slot, x, y, height, width = struct.unpack(">HxBhhHH", cpu.mem_read(_OUTPUT, 12))
                row.append((zone, slot, x, y, width, height))
            if row != expected.get(template):
                raise RuntimeError(f"Layout mismatch in bank {bank}, template {template:#x}")
            layouts[template] = row
        if layouts.keys() != expected.keys():
            raise RuntimeError(f"Missing MCU templates in bank {bank}")
        banks.append(layouts)
    return banks
