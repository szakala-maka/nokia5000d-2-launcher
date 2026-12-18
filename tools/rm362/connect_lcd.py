"""Capture Settings > Connectivity on the offline 03.50 EJ guest.

Run with the project venv and build/arm-tools;tools/rm362 on PYTHONPATH.
Only the guest receives key presses. No hardware radios or Android needed.
"""
import argparse
from pathlib import Path

from call_lcd import CallLab


def capture(lab, name, *keys):
    lab.press(*keys)
    lab.capture(name)


def connectivity(lab):
    lab.boot()
    lab.press("Return", "Left", "Return")
    capture(lab, "settings-connectivity", *(["Down"] * 7))
    capture(lab, "connectivity", "Return")


def packet(lab):
    capture(lab, "packet-data", "Down", "Return")
    capture(lab, "connection", "Return")
    capture(lab, "gprs-modem", "F2", "Down", "Return")
    capture(lab, "access-points", "Return")
    capture(lab, "last-access-point", "Up")
    capture(lab, "edit-active", "F2", "Down", "Return")
    capture(lab, "alias", "Return")
    capture(lab, "alias-options", "F1")
    capture(lab, "access-point", "F2", "Return", "Down", "Return")
    capture(lab, "empty-options", "F1")
    capture(lab, "access-point-entry", "F2", "2", "3")
    capture(lab, "access-point-options", "F1")
    capture(lab, "saved", "F2", "Return")
    capture(lab, "activated", "F2", "Up", "Return", "Down", "Return")
    capture(lab, "always-online", "F2", "Up", "Return", "Down", "Return")
    lab.press("F2", "Up")


def bluetooth(lab, pairing):
    capture(lab, "bluetooth", "Return")
    capture(lab, "power", "Return")
    capture(lab, "audio", "F2", "Down", "Return")
    capture(lab, "paired", "F2", "Down", "Return")
    if pairing:
        capture(lab, "add-device", "Return")
        capture(lab, "search", "F2")
        return
    capture(lab, "active", "F2", "Down", "Return")
    capture(lab, "bluetooth-visibility", "F2", "Down")
    capture(lab, "bluetooth-name", "Down")
    capture(lab, "name", "Return")
    capture(lab, "name-options", "F1")
    lab.press("F2", "Return", "Up")
    capture(lab, "visibility", "Return")
    capture(lab, "shown", "Down", "Return")
    # The guest has no Bluetooth controller. End here while the spinner
    # is still on the LCD, without synthesising a radio response.
    capture(lab, "temporary", "Return", "Down", "Return")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mcu", default="build/0350/rm362__03.50.mcusw")
    parser.add_argument("--output", type=Path, default=Path("build/connect19/lcd"))
    parser.add_argument("--pairing", action="store_true", help="Separate boot for Add new device")
    args = parser.parse_args()
    guest = CallLab(args.mcu, args.output)
    connectivity(guest)
    if not args.pairing:
        packet(guest)
    bluetooth(guest, args.pairing)
