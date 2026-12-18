"""Replay Settings > Sync and backup on an offline RM-362 EJ without a network."""
from pathlib import Path
from call_lcd import CallLab


def main():
    lab = CallLab("build/0350/rm362__03.50.mcusw", Path("build/sync19/replay"))
    lab.boot()
    for name, keys in [
        ("settings", "Return Left Return"),
        ("focus", "Down Down Down Down Down Down"),
        ("sync", "Return"),
        ("switch", "Return"),
        ("switchBottom", "Up"),
        ("first", "Down Return"),
        ("options", "F1"),
        ("uncheck", "F2 Return"),
        ("op2", "F1"),
        ("done", "F2 F2"),
        ("cancel", "F2"),
        ("unmarkAll", "Down Return F1 Down Return"),
        ("empty", "F2"),
        ("copyTo", "Down Return"),
        ("copyUn", "F1 Return"),
        ("copyBack", "F2"),
        ("copyFrom", "Down Return"),
        ("copyNone", "F1 Return"),
        ("switch3", "F2"),
        ("transfer", "F2 Down Return"),
        ("transferEnd", "Up"),
        ("transferOptions", "F1"),
        ("pcEdit", "Return"),
        ("serverRow", "F2"),
        ("serverOptions", "F1"),
        ("serverSettings", "Return"),
        ("serverSub", "Return"),
    ]:
        lab.press(*keys.split())
        lab.capture(name)


if __name__ == "__main__":
    main()
