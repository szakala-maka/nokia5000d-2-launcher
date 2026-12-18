"""Inspect Calendar meeting repeat controls on the original EJ LCD without changing host time."""
from pathlib import Path
from call_lcd import CallLab

STEPS = [
    ("start","Return Down Left Return Down Return"),
    ("opts","F1"), ("make","Return"), ("meeting","Down Return"), ("ma","6 2"),
    ("md","Down"), *[(f"md{i}", "Down") for i in range(2,10)],
    ("repeat","Up Up Up"), *[(f"r{i}","Right") for i in range(1,10)],
    ("week","Left Left Down"), ("days","Down"), ("right","Right"), ("right2","Right"),
    ("mark","Return"), ("done","F2"), ("ind","Down Right"), ("until","Down"),
    ("alarm","Down"), ("no-alarm","Right"), ("silent","Right"), ("last","Down"),
    ("dateopt","F1"), ("dateback","F2"), ("asoff","Up Left"), ("stored","Return"),
    ("after","F2"), ("ten","1 0"), ("save","Return"), ("det","Return"),
]


if __name__ == "__main__":
    lab=CallLab("build/0350/rm362__03.50.mcusw", Path("build/repeat21/replay"))
    lab.boot()
    for name, sequence in STEPS:
        lab.press(*sequence.split())
        lab.capture(name)
