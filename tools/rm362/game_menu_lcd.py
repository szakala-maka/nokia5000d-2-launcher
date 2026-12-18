"""Capture native MIDP list and form references from the offline 03.50 guest."""
from pathlib import Path

from call_lcd import CallLab


def main():
    lab = CallLab("build/0350/rm362__03.50.mcusw", Path("build/game22"))
    lab.boot()
    lab.press("Return", "Down", "Return", "Return", "Down", "Down", "Down", "Return")
    lab.machine.run(300)
    lab.capture("main")

    def screen(name, *keys):
        lab.press(*keys)
        lab.machine.run(40)
        lab.capture(name)

    screen("modes", "Return")
    screen("settings", "F2", "Down", "Down", "Return")
    screen("option", "Return")
    screen("back", "F2")
    screen("prev", "F2")
    screen("instructions", "Down", "Return")
    screen("help", "Return")
    screen("step", "Down")
    screen("step2", "Down")
    screen("last", *(["Down"] * 6))
    screen("helpback", "F2")
    screen("controls", "Up", "Return")
    screen("controls2", "Down")
    screen("highscores", "F2", "F2", "Up", "Up", "Return")


if __name__ == "__main__":
    main()
