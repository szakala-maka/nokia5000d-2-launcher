"""Exercise the 03.50 phone database with local, undated synthetic events."""
from pathlib import Path
import unicorn.arm_const as arm
from call_lcd import CallLab, DISPATCH


def replay(lab):
    machine = lab.machine
    cpu = machine.cpu
    record = 0x007FE000
    kind = 1

    def assign_type(cpu, address, size, data):
        cpu.mem_write(cpu.reg_read(arm.UC_ARM_REG_R6) + 9, bytes([kind]))

    def put(offset, data, size=4):
        cpu.mem_write(record + offset, data.to_bytes(size, "big"))

    def seed(number, direction, name=""):
        nonlocal kind
        kind = direction
        cpu.mem_write(record, bytes(0x400))
        put(0x18, record + 0x100)
        put(0x1E, 0x0101, 2)
        put(0x100, record + 0x200)
        put(0x115, 1, 1)
        cpu.mem_write(record + 0x200, number.encode("utf-16-be"))
        if name:
            put(0x110, record + 0x300)
            cpu.mem_write(record + 0x300, name.encode("utf-16-be"))
        lab.queue = [((record, 0x018973B3), bytes(4))]
        machine.run(30)
        if lab.queue:
            lab.press("Return")
        machine.run(40)
        lab.press("F2")

    lab.hook(DISPATCH, lab.dispatch)
    lab.hook(0x0189749C, assign_type)
    cpu.ctl_flush_tb()
    seed("555", 1)
    lab.press("F3")
    lab.capture("first")
    lab.press("F1")
    lab.capture("options")
    lab.press("Down", "Down", "Return")
    lab.capture("view")
    lab.press("F2", "F2", "F2")
    seed("5551", 2, "Timo")
    seed("5552", 3)
    lab.press("F3")
    lab.capture("multi")
    lab.press("Down")
    lab.capture("multidown")
    lab.press("F1")
    lab.capture("namedopts")
    lab.press("Up", "F2", "F2", "Return", "Up", "Right", "Return", "Return")
    lab.capture("logall")
    lab.press("F2", "Down", "Return")
    lab.capture("missed")
    lab.press("F2", "Down", "Return")
    lab.capture("received")


if __name__ == "__main__":
    lab = CallLab("build/0350/rm362__03.50.mcusw", Path("build/log-lcd"))
    lab.boot()
    replay(lab)
