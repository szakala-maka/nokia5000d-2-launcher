"""Replay Add or Names > Send message on an offline RM-362 03.50 guest."""
import argparse
from pathlib import Path

from call_lcd import CallLab


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--names", action="store_true", help="choose the home number via Names")
    args = parser.parse_args()
    lab = CallLab("build/0350/rm362__03.50.mcusw", Path("build/source18"))
    lab.boot()
    # Contacts > Add new. Enter Mat Ad, mobile 5550 and home 5551.
    lab.press(*"Return Up Return Down Return 6 2 8 Down 2 3 Down 5 5 5 0 Down 5 5 5 1 Return".split())
    lab.capture("saved")
    names = [
        ("contactmenu", "F1"),
        ("contact2", "Down"),
        ("contact3", "Down"),
        ("contact4", "Down"),
        ("names", "F2 F2 Up Return"),
        ("namesopts", "F1"),
        ("namesmsg", "Down"),
        ("viaNames", "Return"),
        ("normal", "Return"),
        ("home", "Down"),
        ("resolved", "Return"),
        ("resolvedup", "Up"),
        ("resolvedopts", "F1"),
        ("resolvedend", "Up"),
        ("resolvedmid", "Up Up Up Up Up"),
        ("resolvedadd", "F2 Return"),
        ("tokenright", "Right"),
        ("tokenleft", "Left"),
        ("tokenclear", "F2"),
        ("afterclear", "Return"),
    ]
    standby = [
        ("standby", "F2 F2 F2"),
        ("compose", "Left"),
        ("add", "Return"),
        ("opts", "F1"),
        ("optsend", "Up"),
        ("recipient", "Down Down Down"),
        ("src", "Return"),
    ]
    for label, sequence in names if args.names else standby:
        lab.press(*sequence.split())
        if label in ("add", "src"):
            lab.machine.run(300)
        lab.capture(label)


if __name__ == "__main__":
    main()
