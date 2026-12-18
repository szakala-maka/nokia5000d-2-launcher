"""Replay Calendar > Options > Make a note on the offline 03.50 EJ LCD.

Run from the root with build/arm-tools and tools/rm362 on PYTHONPATH.
Each line of keys.tsv lists the keys since the previous frame, after boot.
The guest starts at 09:00 on 1 March 2008. Discard all edits in the guest.
"""
from pathlib import Path

from PIL import Image

from call_lcd import CallLab


OUT = Path("build/fields21")
FORMS = {
    "reminder": "remind-about date repeat alarm alarm-time",
    "meeting": "subject location start-date start-time end-date end-time repeat alarm-type alarm-date alarm-time",
    "call": "name phone-number date time repeat alarm-type alarm-time",
    "birthday": "name date-of-birth year-of-birth alarm-type alarm-date alarm-time",
    "anniversary": "name occasion date year alarm-type alarm-date alarm-time",
    "memo": "subject start-date end-date repeat alarm-type alarm-date alarm-time",
}


def collect(shot):
    shot("calendar", "Right")
    shot("options", "F1")
    shot("new-note", "Return")
    for index, (kind, fields) in enumerate(FORMS.items()):
        if index:
            shot(kind + "-selected", "Down")
        for i, field in enumerate(fields.split()):
            shot(kind + "-" + field, "Down" if i else "Return")
        shot(kind + "-wrap", "Down")
        shot(kind + "-empty-options", "F1")
        shot(kind + "-text", "F2", "2", "3")
        if kind == "reminder":
            shot("text-options", "F1")
            shot("clear-character", "F2", "F2")
            shot("clear-last", "F2")
        else:
            if kind in ("meeting", "call", "anniversary"):
                shot(kind + "-second-options", "Down", "F1")
                keys = "555" if kind == "call" else "45"
                shot(kind + "-second-text", "F2", *keys)
            shot(kind + "-edited", "Down")
        shot(kind + "-cancel", "F2")
        shot(kind + "-discard", "F1")

    shot("memo-last", "Return", "Up")
    shot("memo-tone", "Up", "Up")
    for label in ("off", "silent", "restored"):
        shot("memo-alarm-" + label, "Right")
    shot("memo-exit", "F2", "F1", "F2", "F2")
    shot("tomorrow", "Right")
    shot("tomorrow-reminder", "F1", "Return", "Return", "Up")
    shot("reminder-alarm-off", "Up", "Right")
    shot("reminder-off-wrap", "Down")
    shot("tomorrow-meeting", "F2", "F1", "Down", "Return", "Down", "Down", "Down")
    shot("tomorrow-meeting-end", "Down", "Down")
    shot("tomorrow-meeting-alarm", "Down", "Down", "Down", "Down")
    shot("tomorrow-call-alarm", "F2", "Down", "Return", "Up")
    shot("alarm-options", "Up", "F1")
    shot("alarm-choices", "Return")
    shot("tomorrow-call-time", "F2", "F2", "Up", "Up")
    shot("call-minute", "Right")
    shot("call-2020", "Right", *"2020")
    shot("call-adjusted-alarm", "Down", "Down", "Down")
    shot("date-options", *(["Up"] * 4), "F1")
    shot("call-number-options", "F2", "Up", *"555", "F1")
    shot("call-name-case", "F2", "Up", *"203#3")
    shot("call-filled-options", "F1")
    shot("call-final-discard", "F2", "Down", "Down", "F2", "F1")
    shot("reminder-first-key", "Up", "Up", "Return", "2")
    shot("reminder-second-key", "2")
    shot("reminder-third-key", "3")
    shot("done", "Down", "F2", "F1", "F2", "F2")


def main():
    lab = CallLab("build/0350/rm362__03.50.mcusw", OUT / "lcd")
    lab.boot()
    OUT.mkdir(parents=True, exist_ok=True)
    with (OUT / "keys.tsv").open("w", encoding="ascii") as log:
        def shot(name, *keys):
            lab.press(*keys)
            lab.capture(name)
            with Image.open(lab.output / (name + ".png")) as image:
                if (image.format != "PNG" or image.size != (240, 320)
                        or image.mode != "RGB" or image.tobytes() != bytes(lab.machine.panel.pixels)):
                    raise ValueError(f"LCD readback failed for {name}")
            print(name, " ".join(keys), sep="\t", file=log, flush=True)

        collect(shot)


if __name__ == "__main__":
    main()
