"""Replay Applications on the offline RM-362 03.50 EJ guest.

Only guest keypad events. The temporary folder and preferences live in the
emulated flash for this run. No host browser, modem or persistent writes to
the input firmware. Run from the repository root with the desktop dependencies.
"""
import argparse
from pathlib import Path

from call_lcd import CallLab


def applications(lab):
    def shot(name, *keys, wait=0):
        lab.press(*keys)
        if wait:
            lab.machine.run(wait)
        lab.capture(name)

    shot("standby")
    shot("focus", "Return", "Down")
    shot("root", "Return")
    shot("options", "F1")
    # Scroll past the grey rows. The fifteenth position wraps to Downloads.
    for index in range(2, 16):
        shot(f"opt{index}", "Down")

    shot("downloads", "Return")
    shot("game-downloads", "Return")
    shot("link-menu", "F1")
    shot("link-last", "Up")
    shot("bookmark-details", *["Down"] * 5, "Return")
    shot("bookmark-select", "F2", "F2", "Return")
    shot("bookmark-stable", wait=300)
    shot("downloads2", "F2", "Down")
    shot("app-downloads", "Return")
    shot("app-link-details", "F1", *["Down"] * 4, "Return")
    shot("download-close", "F2", "F2", "F2", "F2")
    shot("games-details", *["Down"] * 5, "Return")
    shot("games-details-back", "F2")
    shot("collection", "F2", "Down")
    shot("collection-options", "F1")
    shot("collection-details", *["Down"] * 5, "Return")
    shot("collection-back", "F2")

    # The view is shared with the folder contents and survives reopening.
    shot("type", "Down", "Return")
    shot("type2", "Down")
    shot("list", "Return")
    shot("list-down", "Down")
    shot("list-right", "Right")
    shot("list-left", "Left")
    shot("list-type", "F1", *["Down"] * 6, "Return")
    shot("type3", "Down")
    shot("grid", "Return")
    shot("grid-right", "Right")
    shot("grid-down", "Down")
    shot("grid-left", "Left")
    shot("grid-open", "Return")
    shot("grid-close", "F2", "F2")
    shot("grid-reopen", "Return")
    # Search is absent in Grid, leaving thirteen Options rows.
    shot("grid-last", "F1", "Up")
    shot("settings", *["Up"] * 4, "Return")
    shot("version", "Up", "Return")
    shot("tones", "F2", "Down", "Return")
    shot("tones-set", "Down", "Return")
    shot("lights", "Down", "Return")
    shot("lights-set", "Down", "Return")
    shot("vibration", "Down", "Return")
    shot("vibration-off", "Up", "Return")
    shot("settings-back", "F2")
    shot("memory", "Down", "Down", "Return")
    for index in range(2, 7):
        shot(f"memory{index}", "Down")
    shot("mark-disabled", "F2", "Down", "Return")
    shot("mark-disabled-idle", wait=300)
    shot("mark-all", "Down", "Return")
    shot("mark-all-idle", wait=300)
    shot("view-again", *["Up"] * 6, "Return")
    shot("details-restored", "Down", "Return")

    shot("search", "F1", "Up", "Up", "Up", "Return")
    shot("search-test", "4")
    shot("search-options", "F1", "Up")
    shot("search-confirm", "F2", "Return")
    shot("search-back", "F2")
    shot("unmatched", "9")
    shot("unmatched-options", "F1")
    shot("view-all", "F2", "Return")

    shot("sort-by", "F1", *["Down"] * 7, "Return")
    shot("by-name", "Return")
    for criterion in ("date", "format", "size"):
        shot("by-" + criterion, "F2", "Down", "Return")
    shot("size-desc", "Down")
    shot("size-sorted", "Return")
    shot("sorted", wait=300)
    shot("collection-inside", "Down", "Return")
    shot("size-root", "F2")
    shot("size-reopen", "F1", *["Down"] * 7, "Return")
    shot("size-direction", "Return")
    shot("settings-again", "F2", "F2", "Down", "Return")

    # Add one disposable folder to expose the writable and marked states.
    shot("add-folder", "F2", "Down", "Return")
    shot("add-menu", "F1")
    shot("new-typed", "F2", "2")
    shot("new-opt", "F1")
    shot("new-saved", "F2", "Return")
    shot("new-options", "F1")
    shot("new-options-last", "Up")
    shot("new-mark", "Up", "Return")
    shot("new-mark-menu", "F1")
    shot("new-mark-last", "Up")
    shot("new-unmark", "F2", "Return")
    shot("new-open", "Return")
    shot("new-empty-options", "F1")
    shot("new-empty-back", "F2", "F2")
    shot("custom-details", "F1", *["Down"] * 5, "Return")
    shot("custom-rename", "F2", "Up", "Return")
    shot("custom-renamed", "F2", "3", "Return")
    shot("exit", "F2", "F2")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mcu", default="build/0350/rm362__03.50.mcusw")
    parser.add_argument("--output", type=Path, default=Path("build/apps22/reference"))
    args = parser.parse_args()
    lab = CallLab(args.mcu, args.output)
    lab.boot()
    applications(lab)
