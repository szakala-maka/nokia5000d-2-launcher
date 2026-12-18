"""Capture Settings > Enhancements in the offline 03.50 EJ guest.

The emulated accessory is detected as Headphones by the guest. Only
guest keypad events are used, and preference changes are volatile.
"""
import argparse
from pathlib import Path

from call_lcd import CallLab


def enhancements(lab):
    lab.press("Return", "Left", "Return", "Up", "Up", "Up", "Up")
    lab.capture("settings")
    lab.press("Return")
    lab.capture("enhancements")
    lab.press("Return")
    lab.capture("headphones")
    lab.press("Return")
    lab.capture("profiles")
    lab.press("F2", "F2", "Up")
    lab.capture("enhancements-charger")
    lab.press("Return")
    lab.capture("charger")
    lab.press("Return")
    lab.capture("charger-profiles")
    lab.press("F2", "Down")
    lab.capture("charger-lights")
    lab.press("Return")
    lab.capture("lights")
    lab.press("Up", "Return")
    lab.capture("charger-on")
    lab.press("Up", "Return", "Down", "Down", "Return")
    lab.capture("charger-silent")
    lab.press("F2", "Down", "Return", "Return", "Down", "Down", "Down", "Return")
    lab.capture("headphones-meeting")
    lab.machine.run(300)
    lab.press("F2", "F2", "F2", "F2")
    lab.capture("standby")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mcu", default="build/0350/rm362__03.50.mcusw")
    parser.add_argument("--output", type=Path, default=Path("build/enhance19/reference"))
    args = parser.parse_args()
    lab = CallLab(args.mcu, args.output)
    lab.boot()
    enhancements(lab)
