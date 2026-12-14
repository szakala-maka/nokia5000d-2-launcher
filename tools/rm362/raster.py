"""Capture RM-362 LCD writes by executing isolated MCU routines in Unicorn.

The harness supplies RAM, port pointers, a return address and the requested
calls. The original code selects its bitmaps, expands bits, sets the LCD
window and writes each byte. A minimal panel model stores the stream as RGB
in increasing x, then y. Physical panel color order and orientation have
not been measured. There is no boot, font engine or menu emulation here.
"""

import hashlib
import struct
from typing import NamedTuple

from unicorn import (
    UC_ARCH_ARM, UC_HOOK_MEM_WRITE, UC_MODE_BIG_ENDIAN, UC_MODE_THUMB,
    UC_PROT_EXEC, UC_PROT_READ, Uc,
)
from unicorn.arm_const import UC_ARM_REG_LR, UC_ARM_REG_PC, UC_ARM_REG_R0, UC_ARM_REG_SP


class _Driver(NamedTuple):
    diagnostic: int
    blit: int
    readback: int
    flush: int
    ports: int
    dirty: int


# Absolute addresses are valid only in these decoded 03.50 and 05.45 images.
_DRIVERS = {
    "6ad5628c7bb9cf7d59b9eb0ee7337bacb9e6b4769e82ec70b048c222acb8ee68":
        _Driver(0x0117D4D8, 0x0117DA7E, 0x0117DE6A, 0x0117DC54, 0x2520, 0x7448),
    "87b71e1d98820c256550e7fb724cb970d1c467c7fc4ab63b8832110c386d8291":
        _Driver(0x0117E644, 0x0117EBE6, 0x0117EFD6, 0x0117EDBC, 0x2470, 0x6F50),
}
_WIDTH, _HEIGHT = 240, 320
_BASE = 0x01000000
_FRAME = 0x03000000
_SOURCE = 0x03030000
_COMMAND = 0x03070000
_DATA = _COMMAND + 4
_STACK = 0x030FF000
_RETURN = 0x9000


class _LCD:
    def __init__(self, mcu: bytes):
        digest = hashlib.sha256(mcu).hexdigest()
        if digest not in _DRIVERS:
            raise ValueError("Expected decoded RM-362 03.50 or 05.45 MCU bytes")
        self.driver = _DRIVERS[digest]
        self.cpu = cpu = Uc(UC_ARCH_ARM, UC_MODE_THUMB | UC_MODE_BIG_ENDIAN)
        cpu.mem_map(_BASE, (len(mcu) + 4095) & ~4095, UC_PROT_READ | UC_PROT_EXEC)
        cpu.mem_write(_BASE, mcu)
        cpu.mem_map(0, 0x10000)
        cpu.mem_map(_FRAME, 0x100000)
        cpu.mem_write(self.driver.ports, struct.pack(">4I", _COMMAND, _DATA, _DATA + 4, _DATA + 8))
        self.panel = bytearray(_WIDTH * _HEIGHT * 3)
        self.commands = bytearray()
        self.data = bytearray()
        cpu.hook_add(UC_HOOK_MEM_WRITE, self._write, (self.commands, self.data),
                     begin=_COMMAND, end=_DATA)

    @staticmethod
    def _write(cpu, access, address, size, value, streams):
        if size != 1 or address not in (_COMMAND, _DATA):
            raise RuntimeError("Unexpected LCD access")
        commands, data = streams
        if address == _COMMAND:
            commands.append(value)
        else:
            data.append(value)

    def call(self, address, *args):
        cpu = self.cpu
        self.commands.clear()
        self.data.clear()
        for i, value in enumerate(args[:4]):
            cpu.reg_write(UC_ARM_REG_R0 + i, value)
        if len(args) > 4:
            cpu.mem_write(_STACK, struct.pack(">" + "I" * (len(args) - 4), *args[4:]))
        cpu.reg_write(UC_ARM_REG_SP, _STACK)
        cpu.reg_write(UC_ARM_REG_LR, _RETURN | 1)
        cpu.emu_start(address | 1, _RETURN, count=6_500_000)
        if cpu.reg_read(UC_ARM_REG_PC) != _RETURN or cpu.reg_read(UC_ARM_REG_SP) != _STACK:
            raise RuntimeError(f"LCD routine {address:#x} did not return cleanly")
        return cpu.reg_read(UC_ARM_REG_R0)

    def transfer(self, expected_window):
        # 2B sets inclusive row bounds, 2A columns, 2C starts the pixel stream.
        if self.commands != b"\x00\x2b\x00\x2a\x00\x2c" or len(self.data) < 8:
            raise RuntimeError("Unexpected LCD command sequence")
        y, bottom, x, right = struct.unpack_from(">4H", self.data)
        width, rows = expected_window[2:]
        stride = 3 * width
        # Text modes set the bottom to 319 but stop after 16 or 32 rows.
        if ((x, y) != expected_window[:2] or right != x + width - 1
                or bottom != _HEIGHT - 1 or len(self.data) != 8 + rows * stride):
            raise RuntimeError("Unexpected LCD window or transfer length")
        for row in range(rows):
            dst = ((y + row) * _WIDTH + x) * 3
            src = 8 + row * stride
            self.panel[dst:dst + stride] = self.data[src:src + stride]


_FULL = (0, 0, _WIDTH, _HEIGHT)
_WINDOWS = {
    1: _FULL, 2: _FULL, 5: (66, 158, 108, 16), 6: (64, 158, 112, 16),
    7: (83, 156, 74, 32), 8: _FULL,
}


def render(mcu: bytes, mode: int = 5) -> bytes:
    """Return 240x320 RGB bytes from a firmware diagnostic.

    Modes 1 and 2 clear to white, 5 displays Test mode, 6 Local mode,
    7 Contact service and 8 three runs of 25,600 red, green and blue pixels.
    For text the harness chooses a mode 1 clear first. The text routine
    itself writes only a small rectangle, emitting 000000 and 00ffff.
    """
    if not isinstance(mode, int) or mode not in _WINDOWS:
        raise ValueError("LCD mode must be 1, 2, 5, 6, 7 or 8")
    lcd = _LCD(mcu)
    for selected in ((1, mode) if mode in (5, 6, 7) else (mode,)):
        if lcd.call(lcd.driver.diagnostic, selected) != 1:
            raise RuntimeError(f"MCU rejected LCD mode {selected}")
        lcd.transfer(_WINDOWS[selected])
    return bytes(lcd.panel)


def render_rgb565(mcu: bytes, pixels: bytes) -> bytes:
    """Copy a caller's 240x320 big-endian RGB565 frame and capture LCD RGB.

    The source imagery is external. Firmware performs the type 4 blit,
    rectangle readback and refresh, including its exact low blue bits.
    """
    if len(pixels) != _WIDTH * _HEIGHT * 2:
        raise ValueError("Expected 153600 bytes of big-endian RGB565")
    lcd = _LCD(mcu)
    driver, cpu = lcd.driver, lcd.cpu
    cpu.mem_write(driver.ports + 0x20, struct.pack(">I", _FRAME))
    cpu.mem_write(driver.dirty - 3, b"\x01")  # refresh enabled
    cpu.mem_write(driver.dirty + 0x2E, b"\x01")  # framebuffer mode
    cpu.mem_write(_SOURCE, struct.pack(">HH", 4, _WIDTH) + pixels)
    bounds = (0, 0, _WIDTH - 1, _HEIGHT - 1)
    if lcd.call(driver.blit, _SOURCE, *bounds, 0, 0) != 1:
        raise RuntimeError("MCU framebuffer copy failed")
    if cpu.mem_read(driver.dirty, 9) != struct.pack(">4HB", 0, _WIDTH, 0, _HEIGHT, 1):
        raise RuntimeError("MCU did not mark the complete display dirty")
    cpu.mem_write(_SOURCE, bytes(len(pixels)))
    if lcd.call(driver.readback, _SOURCE, *bounds) != 1 or cpu.mem_read(_SOURCE, len(pixels)) != pixels:
        raise RuntimeError("MCU framebuffer readback mismatch")
    lcd.call(driver.flush, 0, 0)
    lcd.transfer(_FULL)
    return bytes(lcd.panel)
