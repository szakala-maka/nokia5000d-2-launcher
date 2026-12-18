"""Run the RM-362 EJ call UI offline, with a fictional 555 caller.

These addresses belong only to the pinned 03.50 MCU. No modem, network,
ADB, host telephone integration or writes to the input firmware.
"""
import argparse
from pathlib import Path

from PIL import Image
import unicorn
import unicorn.arm_const as arm

from flash import Firmware
from machine import Machine

# Guest object and Thumb handler. The low bit selects Thumb state.
OUTGOING = (0x03085A60, 0x01897F7F)
CONNECTED = (0x03085CC0, 0x017307ED)
INCOMING = (0x03085A9C, 0x0189B4B9)
DISPATCH = 0x014DD364
CALLER = "555".encode("utf-16-be")
STATUS = bytes.fromhex("020f01030a04080007040100030c01100003") + CALLER


class CallLab:
    def __init__(self, path, output):
        firmware = Firmware.load(path)
        if firmware.version != "03.50":
            raise ValueError("This experiment requires 03.50 EJ blue")
        self.machine = Machine(firmware)
        self.output = output
        self.queue = []
        self.state = None

    def press(self, *keys):
        for key in keys:
            self.machine.press(key)
            self.machine.run(20)

    def boot(self):
        self.machine.run(4200, 180000)
        self.press("Return")
        self.machine.run(300)
        self.press("Return", "F2", "Return")

    def capture(self, name):
        m = self.machine
        if m.reset is not None or self.queue or not m.paused:
            raise RuntimeError(f"Unsettled guest at {m.pc:08x}, reset {m.reset}")
        image = Image.frombytes("RGB", (240, 320), bytes(m.panel.pixels))
        self.output.mkdir(exist_ok=True, parents=True)
        image.save(self.output / (name + ".png"))
        print(name, hex(m.pc), flush=True)

    def dispatch(self, cpu, address, size, data):
        if not self.queue:
            return
        (obj, handler), message = self.queue.pop(0)
        # Deliver at the dispatcher's return site using guest scratch RAM.
        ptr = 0x007FF000
        cpu.mem_write(ptr, message.ljust(128, b"\0"))
        cpu.mem_write(cpu.reg_read(arm.UC_ARM_REG_SP), (0x100 + message[1]).to_bytes(4, "big"))
        for index, value in enumerate((obj, 0xC009, 0x97BBC, ptr)):
            cpu.reg_write(arm.UC_ARM_REG_R0 + index, value)
        cpu.reg_write(arm.UC_ARM_REG_LR, DISPATCH | 1)
        cpu.reg_write(arm.UC_ARM_REG_PC, handler)

    def response(self, cpu, address, size, data):
        code = int.from_bytes(cpu.mem_read(cpu.reg_read(arm.UC_ARM_REG_SP), 4), "big")
        ptr = cpu.reg_read(arm.UC_ARM_REG_R3)
        if code not in (0x10E, 0x10F):
            return
        block = cpu.mem_read(ptr + 4, 1)[0]
        # All consumers must see the same synthetic number and normal call mode.
        if code == 0x10F and block == 10:
            cpu.mem_write(ptr + 10, b"\x01")
            cpu.mem_write(ptr + 18, CALLER)
        elif code == 0x10E and block in (11, 29):
            cpu.mem_write(ptr + 7, b"\x01")
            if self.state is not None:
                cpu.mem_write(ptr + 9, bytes([self.state]))
            if block == 29:
                cpu.mem_write(ptr + 16, CALLER)

    def hook(self, address, callback):
        self.machine.cpu.hook_add(unicorn.UC_HOOK_CODE, callback, begin=address, end=address)

    def incoming(self, scene):
        self.hook(DISPATCH, self.dispatch)
        self.queue = [
            (INCOMING, bytes.fromhex("0203010207040100010c01000003") + CALLER),
            (INCOMING, bytes.fromhex("02060100" if scene == "waiting" else "02050100")),
        ]
        self.machine.cpu.ctl_flush_tb()
        self.press("Up")  # wakes dispatcher and opens camera underneath the overlay
        self.machine.run(25)
        if scene == "waiting":
            self.capture(scene)
            return
        self.capture("alert")
        self.press("F1" if scene == "answer-options" else "F2")
        self.capture(scene)

    def outgoing(self, scene):
        # The guest SIM is absent. Its offline editor permits this special
        # sequence to reach MOCall. Only this in-memory ARM model receives it.
        self.press("1", "1", "2")
        self.hook(DISPATCH, self.dispatch)
        for _, handler in (OUTGOING, CONNECTED, INCOMING):
            self.hook(handler - 1, self.response)
        self.machine.cpu.ctl_flush_tb()
        self.press("F3")
        self.capture("normal-out")
        self.status(OUTGOING, 8)
        self.capture("normal-active")
        if scene == "editors":
            self.press("5")
            self.capture("number")
            self.press("F1")
            self.capture("number-options")
            self.press("F2", "F2", "Up")
            self.capture("volume")
            self.machine.run(300)
            self.press("F1", "Up", "Up", "Return")
            self.capture("tones")
            self.press("5", "6", "7")
            self.capture("filled")
            self.press("F1")
            self.capture("mark")
        elif scene == "hold":
            self.status(CONNECTED, 12)
            self.capture("hold-ind")
        else:
            self.press("F1")
            self.capture("options")
            self.press("Down", "Return")
            self.capture("muted")
            self.machine.run(300)  # let the mute indication settle before F2
            self.press("F2")
            self.capture("unmuted")

    def status(self, target, state):
        self.state = state
        self.queue = [(target, STATUS[:6] + bytes([state]) + STATUS[7:])]
        self.machine.run(20)
        if self.queue:
            self.press("Up")
        self.machine.run(25)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("scene", choices=["outgoing", "editors", "hold", "silence", "answer-options", "waiting"])
    parser.add_argument("--mcu", default="build/0350/rm362__03.50.mcusw")
    parser.add_argument("--output", type=Path, default=Path("build/call-lcd"))
    args = parser.parse_args()
    lab = CallLab(args.mcu, args.output)
    lab.boot()
    if args.scene in ("outgoing", "editors", "hold"):
        lab.outgoing(args.scene)
    else:
        lab.incoming(args.scene)
