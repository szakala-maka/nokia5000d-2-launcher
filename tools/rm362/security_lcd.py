"""Replay Configuration, Restore and Security in the offline 03.50 guest.

The guest has no SIM or modem. Never enter digits, open credential editors,
submit settings or select either restore action.
"""
import argparse
from pathlib import Path

from call_lcd import CallLab


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mcu", default="build/0350/rm362__03.50.mcusw")
    parser.add_argument("--output", type=Path, default=Path("build/security19/lcd"))
    args = parser.parse_args()
    lab = CallLab(args.mcu, args.output)
    lab.boot()

    def show(name, keys):
        lab.press(*keys.split())
        lab.capture(name)

    def notice(name, keys):
        show(name, keys)
        lab.machine.run(300)  # let the transient overlay close

    show("settings", "Return Left Return")
    show("configuration-row", "Up Up Up")
    show("configuration", "Return")
    show("configurations", "Return")
    show("activate", "F2 Down")
    notice("no-default", "Return")
    show("access-points", "Down Return")
    notice("support", "F2 Down Return")
    show("manager", "Down Return")
    show("updates", "Return")
    show("personal", "F2 F2 Down Return")
    show("add", "Return")
    show("add-end", "Up")
    show("restore-row", "F2 F2 F2 Down Down")
    show("restore", "Return")
    show("restore-end", "Down")
    show("security-row", "F2 Up")
    show("security", "Return")
    notice("sim", "Return")
    show("pin2", "Down")
    show("barring", "Down Return")
    show("outgoing", "Return")
    notice("status", "Up Return")  # Check status returns to Call barring
    show("group-row", "F2 Down")  # Guest skips item 4 without a SIM
    show("group", "Return")
    show("level", "F2 Down")
    notice("level-sim", "Return")
    show("codes", "Down Return")
    show("codes-end", "Up")
    notice("in-use", "F2 Down Return")
    show("authority", "Down Return")
    show("authority-end", "Up")
    show("details", "Down Return")
    show("options", "F2 F1")
    show("use", "Return")
    show("users", "F2 F2 F2 Down Return")
    show("module", "F2 Down")
    notice("module-info", "Return")


if __name__ == "__main__":
    main()
