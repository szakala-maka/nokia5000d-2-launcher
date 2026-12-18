"""Capture Applications > Options > Details on one offline RM-362 03.50 EJ guest."""
from pathlib import Path

from call_lcd import CallLab


def details(lab, stem, downs):
    lab.press("F1", *(["Down"] * downs))
    lab.capture(stem + "-options")
    lab.press("Return")
    lab.capture(stem + "-1")
    for page in (2, 3):
        lab.press("Down")
        lab.capture(f"{stem}-{page}")
    lab.press("F2")
    lab.capture(stem + "-back")
    lab.press("F2")


def main():
    lab = CallLab("build/0350/rm362__03.50.mcusw", Path("build/suitedetail22"))
    lab.boot()
    lab.press("Return", "Down", "Return")
    for folder, suites in (("games", ("backgammon", "bloxx", "snake")),
                           ("collection", ("converter", "download", "opera"))):
        if folder == "collection":
            lab.press("Down")
        details(lab, folder, 5)
        lab.press("Return")
        details(lab, folder + "-bookmark", 6)
        for suite in suites:
            lab.press("Down")
            details(lab, suite, 6)
        lab.press("F2")


if __name__ == "__main__":
    main()
