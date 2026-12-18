"""Offline 03.50 EJ LCD experiment. Change a single guest save request."""
from pathlib import Path
import unicorn.arm_const as arm
from call_lcd import CallLab


def inbox(lab):
    seen = []

    def storage(cpu, addr, size, data):
        sp = cpu.reg_read(arm.UC_ARM_REG_SP)
        code = int.from_bytes(cpu.mem_read(sp,4), "big")
        if code == 0xaa02:
            ptr = cpu.reg_read(arm.UC_ARM_REG_R3)
            assert not seen and cpu.mem_read(ptr+12,5) == bytes.fromhex("0205020106")
            cpu.mem_write(ptr+13, b"\x01")
            cpu.mem_write(ptr+16, b"\x04")
            seen.append(code)
        elif code == 0xaa0e:
            seen.append(code)

    lab.hook(0x017cf880, storage)
    lab.machine.cpu.ctl_flush_tb()
    lab.press("Left")
    for _ in range(3):
        lab.machine.press("5",80)
    lab.press(*"Down 8 2 7 0 6 2 7 F1 Up Up Up Return".split())
    lab.press(*"Return Down Down Return Return Up Left Return".split())
    lab.capture("messagesd")
    lab.press("Down","Return")
    lab.capture("inboxd")
    lab.press("Return")
    lab.capture("openD")
    lab.press("F1")
    lab.capture("viewerD")
    lab.press("Up")
    lab.capture("viewerBottom")
    lab.press("F2")
    lab.press("F2")
    lab.capture("readD")
    lab.press("F1")
    lab.capture("optionsD")
    lab.press("Up")
    lab.capture("listBottom")
    assert seen == [0xaa02,0xaa0e], seen


def drafts(lab):
    # Guest keypad only. Durations are in guest timer events.
    for name, sequence in [
        ("new", "Left"),
        ("body", "5 5 5 Down 4 4 Right 4 4 4"),
        ("opts", "F1"),
        ("savewhere", "Up Up Up Return"),
        ("saved", "Return"),
        ("drafts", "Down Down Return Return Up Left Return Down Down Down Return"),
        ("draftopts", "F1"),
        ("meta", "Up Up Up Up Return"),
        ("view", "F2 Up Up Up Up Up Return"),
        ("move", "F2 Down Down Return"),
        ("empty", "Return"),
        ("saveitems", "F2 Down Down Down Return"),
        ("stored", "Return"),
        ("opened", "Return"),
        ("openedopts", "F1"),
        ("mark", "F2 F2 F1 Up Return"),
        ("templates", "Return F2 Down Return"),
        ("tmo", "F1"),
    ]:
        lab.press(*sequence.split())
        lab.capture(name)


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("scene", choices=["inbox", "drafts"])
    args = parser.parse_args()
    lab = CallLab("build/0350/rm362__03.50.mcusw", Path("build/mail-lcd"))
    lab.boot()
    (inbox if args.scene == "inbox" else drafts)(lab)
