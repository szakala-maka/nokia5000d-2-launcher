"""Replay Games and Collection menus on the offline 03.50 EJ LCD.

Run from the repository root with build/arm-tools and tools/rm362 on
PYTHONPATH. Entering a suite, following links and changing permissions
are deliberately excluded. All marks are in guest RAM.
"""
from pathlib import Path

from call_lcd import CallLab


def access(shot, name):
    """From the highlighted Details option, inspect each permission and back out."""
    shot(name + "-access", "Up Return")
    for group, children in (("communication", ("network", "messaging", "connectivity")),
                            ("data", ("read", "edit", "smart-card"))):
        shot(name + "-" + group, "Return" if group == "communication" else "Down Return")
        for i, child in enumerate(children):
            shot(name + "-" + child, "Down Return" if i else "Return")
            shot(name + "-" + child + "-back", "F2")
        shot(name + "-" + group + "-back", "F2")
    shot(name + "-auto-start", "Down Return")
    shot(name + "-auto-last", "Up")
    shot(name + "-auto-disabled", "Up")
    shot(name + "-access-back", "F2 F2")


def folder(shot, name, suites):
    # Nokia.com is a bookmark. Use its Options key, never the centre key.
    for item, pages in (("nokia", 1), *suites):
        label = f"{name}-{item}"
        shot(label, "" if item == "nokia" else "Down")
        shot(label + "-options", "F1")
        shot(label + "-last", "Up")
        shot(label + "-details-row", "Down " * 7)
        shot(label + "-1", "Return")
        for page in range(2, pages + 1):
            shot(f"{label}-{page}", "Down")
        shot(label + "-wrap", "Down")
        shot(label + "-back", "F2")
        if item in ("backgammon", "converter"):
            access(shot, label)
        if item == "opera":
            return  # Keep Options open for the remaining probes.
        shot(label + "-close", "F2")


def replay(lab):
    def shot(name, keys):
        lab.press(*keys.split())
        lab.capture(name)

    lab.boot()
    shot("standby", "")
    shot("applications", "Return Down Return")
    shot("games", "Return")
    folder(shot, "games", (("backgammon", 2), ("city", 2), ("snake", 2)))
    shot("collection", "F2 Down Return")
    folder(shot, "collection", (("converter", 2), ("download", 2), ("opera", 3)))

    shot("access-disabled", "Up")
    shot("access-note", "Return")
    shot("access-dismiss", "F2")
    shot("view", "Down Down Return")
    shot("sort", "F2 Down Return")
    shot("memory-1", "F2 Down Down Return")
    for row in range(2, 7):
        shot(f"memory-{row}", "Down")
    shot("memory-wrap", "Down")
    shot("search", "F2 Down Return")
    shot("search-d", "3")
    shot("search-clear", "F2")
    shot("search-close", "F2")
    shot("mark-row", "F1 Up Up")
    shot("marked", "Return")
    shot("marked-options", "F1")
    shot("marked-last", "Up")
    shot("marked-view", "Up Up Up Up Up Return")
    shot("marked-back", "F2")
    shot("mark-all", "F1 Down Down Down Down Return")
    shot("mark-all-dismiss", "F1")
    shot("marked-nokia", "Up Up")
    shot("marked-nokia-options", "F1")
    shot("marked-nokia-last", "Up")


if __name__ == "__main__":
    replay(CallLab("build/0350/rm362__03.50.mcusw", Path("build/suite22/replay")))
