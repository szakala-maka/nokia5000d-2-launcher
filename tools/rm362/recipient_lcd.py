"""Replay 03.50 To-field editing in an offline guest, without sending."""
from pathlib import Path

from call_lcd import CallLab


def replay(lab):
    # As in names_lcd.py, save fictional Ad Tggm (555) through Contacts.
    # + holds a key for 80 guest events. ~ waits without pressing a key.
    for label, sequence in [
        ("saved", "Return Up Return Down Return 2 3 Down 8 4 4 6 Down 5 5 5 Return"),
        ("standby", "F2 F2 F2"),
        ("new", "Left"),
        ("a", "2"),
        ("ad", "3"),
        ("typed", "~110"),
        ("match", "Return"),
        ("matched", "~180"),
        ("up", "Up"),
        ("lft", "Left"),
        ("clear", "F2"),
        ("sel", "Right"),
        ("removed", "F2"),
        ("missed", "9"),
        ("miss", "Return"),
        ("misswait", "~180"),
        ("missback", "F2"),
        ("missclear", "F2"),
        ("hash1", "#"),
        ("hash2", "#"),
        ("hash3", "#"),
        ("hash4", "#"),
        ("held", "+5"),
        ("number", "+5 +5"),
        ("ready", "~100"),
        ("body", "Down"),
        ("again", "Up"),
        ("edit", "F1"),
        ("numback", "F2"),
        ("nummatch", "Return"),
        ("numwait", "~140"),
        ("chosen", "Return"),
        ("chosenup", "Up"),
        ("replace", "9"),
        ("replace2", "3"),
        ("replaceclear", "F2"),
        ("blank", "F2"),
        ("heldhash", "+#"),
        ("direct", "Return"),
        ("numdigit", "5"),
        ("numdigits", "5 5"),
        ("directmatch", "Return"),
        ("settled", "~110"),
        ("numcancel", "F2"),
        ("numhold", "+#"),
        ("numempty", "F2 F2 F2"),
        ("closed", "F2"),
        # Mat Ad has both mobile and home numbers. Match opens a picker.
        ("add2", "Return Up Return Down Return"),
        ("saved2", "6 2 8 Down 2 3 Down 5 5 5 0 Down 5 5 5 1 Return"),
        ("home2", "F2 F2 F2"),
        ("to2", "Left"),
        ("ad2", "2 3"),
        ("ambiguous", "Return"),
        ("ma", "Up 6 2"),
        ("mamat", "Return"),
        ("matwait", "~110"),
        ("pick", "Return"),
        ("pickhome", "Down"),
        ("homechosen", "Return"),
        ("homeup", "Up"),
        ("miss2", "9 Return"),
        ("back2", "F2"),
        ("first", "F2 8"),
        ("firstmatch", "Return"),
        ("prefix", "F2 F2 2"),
        ("prefixmatch", "Return"),
    ]:
        for key in sequence.split():
            if key.startswith("+"):
                lab.machine.press(key[1:], 80)
            elif key.startswith("~"):
                lab.machine.run(int(key[1:]))
            else:
                lab.press(key)
        lab.capture(label)


if __name__ == "__main__":
    lab = CallLab("build/0350/rm362__03.50.mcusw", Path("build/recipient18/replay"))
    lab.boot()
    replay(lab)
