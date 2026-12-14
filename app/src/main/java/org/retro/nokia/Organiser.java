package org.retro.nokia;

import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.AlarmClock;
import android.text.InputType;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;
import org.json.JSONArray;
import org.json.JSONException;

final class Organiser {
    private static final String ALARM_TIME = "org.alarm.time", ALARM_LABEL = "org.alarm.label",
            ALARM_REPEAT = "org.alarm.repeat";
    private static final String[] REPEAT = {"Once", "Every day", "Mon – Fri", "Sat – Sun"};
    private static final int TEXT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
    private final Ui ui;
    private final SharedPreferences prefs;
    private final OrgTimers timers;

    Organiser(Ui ui) {
        this.ui = ui;
        prefs = ui.prefs();
        timers = new OrgTimers(ui);
    }

    void open() {
        ui.menu("Organiser", () -> {
            ui.item("Alarm clock", nextAlarm(), this::alarm);
            ui.item("Calendar", this::calendar);
            ui.item("To-do list", () -> new Entries(Kind.TASK, null).open());
            ui.item("Notes", () -> new Entries(Kind.NOTE, null).open());
            ui.item("Calculator", this::calculator);
            ui.item("Countdown timer", timers::countdown);
            ui.item("Stopwatch", timers::stopwatch);
        });
    }

    private String nextAlarm() {
        android.app.AlarmManager manager=ui.activity().getSystemService(android.app.AlarmManager.class);
        android.app.AlarmManager.AlarmClockInfo next=manager==null?null:manager.getNextAlarmClock();
        if (next==null) return "Off";
        Calendar alarm=Calendar.getInstance();
        alarm.setTimeInMillis(next.getTriggerTime());
        return OrgTimePicker.clock(alarm.get(Calendar.HOUR_OF_DAY)*60+alarm.get(Calendar.MINUTE));
    }

    void calendar() {
        ui.panel(new OrgCalendar(ui, date -> new Entries(Kind.EVENT, date).open()));
    }

    void calculator() { ui.panel(new OrgCalculator(ui)); }

    void close() { timers.close(); }

    void alarm() {
        ui.menu("Alarm clock", () -> {
            int time = prefs.getInt(ALARM_TIME, 420);
            String label = prefs.getString(ALARM_LABEL, "");
            int repeat = prefs.getInt(ALARM_REPEAT, 0);
            Runnable set = () -> setAlarm(time, label, repeat);
            ui.item("Alarm time", OrgTimePicker.clock(time), () ->
                    ui.panel(new OrgTimePicker(ui, "Alarm time", time, false, value -> {
                        prefs.edit().putInt(ALARM_TIME, value).apply();
                        ui.refresh();
                    })));
            ui.item("Repeat", REPEAT[repeat], () -> ui.menu("Repeat", () -> {
                for (int i = 0; i < REPEAT.length; i++) {
                    int choice = i;
                    ui.item(REPEAT[i], () -> {
                        prefs.edit().putInt(ALARM_REPEAT, choice).apply();
                        ui.back();
                    });
                }
            }));
            ui.item("Alarm name", label.isEmpty() ? "None" : label,
                    () -> ui.edit("Alarm name", label, TEXT, value -> {
                        prefs.edit().putString(ALARM_LABEL, value.trim()).apply();
                        ui.refresh();
                    }));
            ui.item("Set alarm", "Open in Clock", set);
            ui.item("View alarms", () -> ui.launch(new Intent(AlarmClock.ACTION_SHOW_ALARMS)));
            ui.soft("Set", set, "Select");
        });
    }

    private void setAlarm(int time, String label, int repeat) {
        Intent intent = new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, time / 60)
                .putExtra(AlarmClock.EXTRA_MINUTES, time % 60)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false);
        if (!label.isEmpty()) intent.putExtra(AlarmClock.EXTRA_MESSAGE, label);
        if (repeat != 0) {
            ArrayList<Integer> days = new ArrayList<>();
            for (int d = Calendar.SUNDAY; d <= Calendar.SATURDAY; d++) {
                boolean weekend = d == Calendar.SUNDAY || d == Calendar.SATURDAY;
                if (repeat == 1 || (repeat == 2 && !weekend) || (repeat == 3 && weekend)) days.add(d);
            }
            intent.putIntegerArrayListExtra(AlarmClock.EXTRA_DAYS, days);
        }
        ui.launch(intent);
    }

    private enum Kind {
        NOTE("Notes", "note"), TASK("To-do list", "task"), EVENT("Calendar", "event");
        final String title, noun;
        Kind(String title, String noun) { this.title = title; this.noun = noun; }
    }

    // One array per list or calendar day. Each row is [text, status],
    // where status is minutes since midnight (-1 for all day) or a completion flag.
    private final class Entries {
        final Kind kind;
        final String key, title;
        final JSONArray rows;

        Entries(Kind kind, LocalDate day) {
            this.kind = kind;
            key = day == null ? "org." + kind.name() : OrgCalendar.keyFor(day);
            title = day == null ? kind.title : OrgCalendar.DAY.format(day);
            rows = read(prefs, key);
        }

        void open() {
            ui.menu(title, () -> {
                ui.item("Add " + kind.noun, () -> edit(null));
                for (int i = 0; i < rows.length(); i++) {
                    JSONArray row = rows.optJSONArray(i);
                    if (row == null) continue;
                    String summary = row.optString(0).replace('\n', ' ');
                    if (kind == Kind.NOTE) ui.item(summary, () -> details(row));
                    else ui.item(summary, status(row), () -> details(row));
                }
                ui.soft("Add", () -> edit(null), "Select");
            });
        }

        String status(JSONArray row) {
            int value = row.optInt(1, -1);
            if (kind == Kind.TASK) return value == 1 ? "Done" : "To do";
            return value < 0 ? "All day" : OrgTimePicker.clock(value);
        }

        void save() {
            SharedPreferences.Editor change = prefs.edit();
            if (rows.length() == 0) change.remove(key);
            else change.putString(key, rows.toString());
            change.apply();
            ui.refresh();
        }

        void edit(JSONArray old) {
            String prompt = (old == null ? "Add " : "Edit ") + kind.noun;
            ui.edit(prompt, old == null ? "" : old.optString(0),
                    TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, value -> {
                        String s = value.trim();
                        if (s.isEmpty()) { ui.note("Enter text"); return; }
                        if (old == null) rows.put(new JSONArray().put(s).put(kind == Kind.EVENT ? -1 : 0));
                        else replace(old, s, old.optInt(1));
                        save();
                    });
        }

        void replace(JSONArray row, String text, int value) {
            row.remove(1);
            row.remove(0);
            row.put(text).put(value);
        }

        void details(JSONArray row) {
            ui.menu(title, () -> {
                String text = row.optString(0);
                int value = row.optInt(1, -1);
                ui.item("View " + kind.noun, text.replace('\n', ' '), () -> ui.info(title, text));
                if (kind == Kind.TASK) {
                    ui.item(value == 1 ? "Mark as not done" : "Mark as done", () -> {
                        replace(row, text, value == 1 ? 0 : 1);
                        save();
                        ui.back();
                    });
                } else if (kind == Kind.EVENT) {
                    ui.item("Time", status(row), () -> ui.panel(new OrgTimePicker(ui, "Event time",
                            value < 0 ? 540 : value, false, time -> {
                                replace(row, text, time);
                                save();
                            })));
                    if (value >= 0) ui.item("Make all day", () -> {
                        replace(row, text, -1);
                        save();
                    });
                }
                ui.item("Edit", () -> edit(row));
                ui.item("Delete", () -> ui.confirm("Delete " + kind.noun + "?", () -> {
                    for (int i = 0; i < rows.length(); i++)
                        if (rows.optJSONArray(i) == row) { rows.remove(i); break; }
                    save();
                    ui.back();
                }));
            });
        }
    }

    static JSONArray read(SharedPreferences prefs, String key) {
        try {
            return new JSONArray(prefs.getString(key, "[]"));
        } catch (JSONException invalid) {
            return new JSONArray();
        }
    }
}
