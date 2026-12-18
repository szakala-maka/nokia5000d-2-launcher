"""Replay the Calendar of an offline RM-362 EJ 03.50 guest using only its keypad.

From the repository root in PowerShell, set $env:PYTHONPATH='build/arm-tools;tools/rm362'
and run .venv/Scripts/python.exe -B tools/rm362/calendar_entries_lcd.py.
The guest starts on 1 March 2008. Integer steps wait for guest idle events.
"""
import argparse
from pathlib import Path

from call_lcd import CallLab


STEPS = [
    # Standby shortcut, then a reminder named Mat.
    ("month", "Right"),
    ("empty", "Return"),
    ("make", "Return"),
    ("reminder", "Return"),
    ("named", "6 2 8"),
    ("saved", "Return"),
    ("after_save", 300),
    ("day_options", "F1"),
    ("day_last", "Up"),
    ("one_month", "F2 F2"),
    ("month_opts", "F1"),
    ("month_last", "Up"),
    ("adjacent", "F2 Right"),
    ("one_day", "Left Return"),

    # Edit from details. The caret starts before Mat.
    ("details", "Return"),
    ("detail_opts", "F1"),
    ("detail_last", "Up"),
    ("edit", "F2 Return"),
    ("edit_type", "4"),
    ("edit_save", "Return"),
    ("edit_day", "F2"),
    ("day_middle", "F1 Down Down Down Down Down Down Down"),

    # Add Ada at Map, a meeting with the same start time.
    ("second_make", "F2 F1 Return"),
    ("meeting", "Down Return"),
    ("meeting_filled", "2 3 2 Down 6 2 7"),
    ("two_saved", "Return"),
    ("two_down", "Down"),
    ("two_month", "F2"),
    ("week", "F1 Down Return"),
    ("two_day", "Return"),
    ("meeting_detail", "Return"),
    ("meeting_opts", "F1"),
    ("meeting_opts_last", "Up"),

    # Inspect the meeting actions without sending anything.
    ("use_detail", "Down Down Return"),
    ("use_wait", 300),
    ("move", "Down Return"),
    ("move_cancel", "F2"),
    ("send_note", "Down Return"),
    ("send_cancel", "F2"),
    ("copy", "Down Return"),
    ("copy_cancel", "F2"),

    # Cancel once, then delete the meeting and edit from the day list.
    ("delete_detail", "F2 F1 Return"),
    ("delete_back", "F2"),
    ("delete_yes", "Return Return"),
    ("after_delete", 300),
    ("day_remaining", "F1"),
    ("day_remaining_last", "Up"),
    ("day_edit", "Down Down Down Return"),
    ("day_edit_save", "Return"),
    ("day_next", "Right"),
    ("day_previous", "Left"),

    # Copy to March 2, then move the copy to March 3 with its alarm off.
    ("day_copy", "F1 Down Down Down Down Down Down Return"),
    ("copy_date", "0 2"),
    ("copy_alarm_switch", "Down"),
    ("copy_alarm_time", "Down"),
    ("copy_wrap", "Down"),
    ("copy_saved", "Return"),
    ("copy_settled", 300),
    ("copy_source", "Left"),
    ("copy_target", "Right"),
    ("day_move", "F1 Down Down Down Down Return"),
    ("move_date", "0 3 Down Right"),
    ("move_saved", "Return"),
    ("move_source", "Left"),
    ("move_target", "Right"),
    ("no_alarm_detail", "Return"),
    ("no_alarm_week", "F2 F2"),
    ("no_alarm_month", "F1 Down Return"),

    # Delete the moved reminder, leaving the original on March 1.
    ("delete_day", "Return F1 Down Return"),
    ("delete_day_yes", "Return"),
    ("delete_day_after", 300),
    ("month_after", "F2"),
    ("return_today", "0"),

    # Inspect bulk deletion and leave the date range unconfirmed.
    ("delete_notes", "F1 Up Up Up Return"),
    ("delete_until", "Return"),
    ("until_settled", 300),
    ("delete_period", "F2 Down Return"),
    ("period_next", "Return"),
    ("period_back", "F2 F2"),

    # Visit the adjacent menu items, then reopen Calendar via Organiser.
    ("settings", "Down Return"),
    ("todo_add", "F2 Down Return Return"),
    ("todo_wait", 300),
    ("todo_back", "F2"),
    ("organiser", "F2"),
    ("reopen", "Up Return"),

    # Confirm All until today, including the remaining reminder.
    ("bulk_menu", "F1 Up Up Up Return"),
    ("all_prompt", "Up Return"),
    ("until_prompt", "F2 Down Return"),
    ("until_yes", "Return"),
    ("until_after", 300),
    ("empty_options", "F1"),
    ("empty_today", "Up Up Up Return"),
    ("empty_day_options", "Return F1"),
    ("empty_day_last", "Up"),
    ("done", "F2 F2 F2"),
]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=Path("build/entries21"))
    lab = CallLab("build/0350/rm362__03.50.mcusw", parser.parse_args().output)
    lab.boot()
    for name, action in STEPS:
        if isinstance(action, int):
            lab.machine.run(action)
        else:
            lab.press(*action.split())
        lab.capture(name)


if __name__ == "__main__":
    main()
