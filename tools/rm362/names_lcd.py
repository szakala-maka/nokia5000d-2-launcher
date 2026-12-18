"""Replay the keypad-only RM-362 03.50 phonebook on a fresh offline guest."""
from pathlib import Path
from call_lcd import CallLab


def main():
    lab = CallLab("build/0350/rm362__03.50.mcusw", Path("build/names-lcd"))
    lab.boot()
    lab.press("Return")
    steps = [
        ("contacts", "Up Return"),
        ("add", "Down Return"),
        ("last", "2 3"),
        ("first", "Down 8 4 4 6"),
        ("mobile", "Down 5 5 5"),
        ("saved", "Return"),
        ("detailopts", "F1"),
        ("detailback", "F2"),
        ("detailname", "Down"),
        ("done", "F2"),
        ("names", "Up Return"),
        ("namesopts", "F1"),
        ("namesend", "Up"),
        ("namesback", "F2"),
        ("details", "Return"),
        ("opts", "F1"),
        ("optsend", "Up"),
        ("optsmid", "Up Up Up Up Up Up"),
        ("search", "F2 F2 F1 Return"),
        ("searchA", "2"),
        ("searchAd", "3"),
        ("searchMiss", "9"),
        ("missopts", "F1"),
        ("missback", "F2"),
        ("reopened", "Return"),
        ("typed", "8"),
        ("typedopts", "F1"),
        ("typedT", "F2 F2 8"),
        ("typedTw", "9"),
        ("all", "Return"),
        ("names2opt", "F1"),
        ("new2", "Down Down Return"),
        ("mobile2", "6 2 8 Down 2 3 Down 5 5 5 0"),
        ("home2", "Down 5 5 5 1"),
        ("saved2", "Return"),
        ("names2", "F2"),
        ("other", "Down"),
        ("filterM", "6"),
        ("filterclear", "F2"),
        ("filterback", "F2"),
        ("twodetails", "Return"),
        ("homefocus", "Down"),
        ("homeopts", "F1"),
        ("homeend", "Up"),
        ("namefocus", "F2 Down"),
        ("nameopts", "F1"),
        ("nameend", "Up"),
        ("nameview", "F2 Return"),
        ("viewback", "F2"),
        ("numberfocus", "Up"),
        ("numberview", "F1 Down Down Down Down Down Return"),
        ("numberback", "F2"),
        ("numberagain", "F1 Return"),
        ("addmenu", "F2 F2 F1 Return"),
        ("addend", "Up"),
    ]
    for label, sequence in steps:
        lab.press(*sequence.split())
        lab.capture(label)


if __name__ == "__main__":
    main()
