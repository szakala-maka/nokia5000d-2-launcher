package org.retro.nokia;

import android.content.Intent;
import android.content.SharedPreferences;
import android.text.InputType;
import java.time.LocalDate;
import java.util.Calendar;
import org.json.JSONArray;
import org.json.JSONException;

final class Organiser {
    private final OrgStopwatch watch;
    private static final int TEXT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
    private final Ui ui;
    private final SharedPreferences prefs;
    private final OrgTimers timers;

    Organiser(Ui ui) {
        this.ui = ui;
        prefs = ui.prefs();
        timers = new OrgTimers(ui);
        watch = new OrgStopwatch(ui);
    }

    void open() {
        ui.menu("Organiser", () -> {
            ui.item("Alarm clock", nextAlarm(), this::alarm);
            ui.item("Calendar", this::calendar);
            ui.item("To-do list", () -> new Entries(Kind.TASK, null).open());
            ui.item("Notes", () -> new Entries(Kind.NOTE, null).open());
            ui.item("Calculator", this::calculator);
            ui.icon("art/294.png","Countd. timer", timers.status(), timers::countdown);
            ui.item("Stopwatch", watch::open);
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

    void stopwatch() { watch.open(); }
    void tasks() { new Entries(Kind.TASK,null).open(); }
    void newTask() { new Entries(Kind.TASK,null).edit(null); }
    void notes() { new Entries(Kind.NOTE,null).open(); }
    void calendar() {
        ui.panel(new OrgCalendar(ui, date -> new Entries(Kind.EVENT, date).open(),
                (date,hour) -> new Entries(Kind.EVENT,date).makeNote(hour),
                () -> new Entries(Kind.TASK,null).open()));
    }

    void calculator() { ui.panel(new OrgCalculator(ui)); }

    void close() { timers.close(); watch.close(); }

    void alarm() { ui.panel(new OrgAlarm(ui)); }
    void countdown() { timers.countdown(); }

    private static final String[] TYPES={"Reminder","Meeting","Call","Birthday","Anniversary","Memo"};
    private static final String[] ICONS={"reminder","18","665","75","anniversary","664"};

    private enum Kind {
        NOTE("Notes", "note"), TASK("To-do list", "task"), EVENT("Calendar", "event");
        final String title, noun;
        Kind(String title, String noun) { this.title = title; this.noun = noun; }
    }

    // One array per list or calendar day. Each row is [text, status, optional event type],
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
            Runnable build=()->{
                Runnable add=()->{ if (kind==Kind.EVENT) makeNote(-1); else edit(null); };
                if (rows.length()==0) {
                    ui.icon(null,"(no notes)","",add);
                    if (kind==Kind.NOTE) ui.soft("",null,"Add");
                    else ui.soft("Options",()->ui.options(()->ui.item("Make a note",()->{
                        ui.back(); add.run();
                    })),"Add");
                    return;
                }
                for (int i=0;i<rows.length();i++) {
                    JSONArray row=rows.optJSONArray(i);
                    if (row==null) continue;
                    String summary=row.optString(0).replace('\n',' ');
                    if (kind==Kind.NOTE) ui.icon("",summary,"",()->ui.info(title,row.optString(0)));
                    else ui.icon(kind==Kind.EVENT?icon(row.optInt(2,0)):null,summary,status(row),()->details(row));
                }
                if (kind==Kind.NOTE) ui.soft("Options",()->noteOptions(rows.optJSONArray(ui.selection())),"View");
                else ui.soft("Add",add,"Select");
            };
            if (kind==Kind.NOTE) ui.compact(title,build);
            else ui.menu(title,build);
        }

        String icon(int type) { return "art/"+ICONS[type]+".png"; }

        void makeNote(int hour) {
            ui.compact("New note",()->{
                for (int i=0;i<TYPES.length;i++) {
                    int type=i;
                    ui.icon(icon(i),TYPES[i],"",()->{
                        ui.back();
                        ui.edit(TYPES[type],"",TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE,value->{
                            if (value.trim().isEmpty()) { ui.note("Enter text"); return; }
                            rows.put(new JSONArray().put(value.trim()).put(hour<0?-1:hour*60).put(type));
                            save();
                        });
                    });
                }
            });
        }

        void noteOptions(JSONArray row) {
            if (row==null) return;
            String value=row.optString(0);
            ui.options(()->{
                ui.item("Make a note",()->{ ui.back(); edit(null); });
                ui.item("Delete",()->{ ui.back(); ui.confirm("Delete note?",()->remove(row)); });
                ui.item("Edit",()->{ ui.back(); edit(row); });
                ui.item("Use detail",()->{
                    ui.back();
                    android.content.ClipboardManager cb=ui.activity().getSystemService(android.content.ClipboardManager.class);
                    cb.setPrimaryClip(android.content.ClipData.newPlainText("Note",value));
                    ui.note("Note copied");
                });
                ui.item("Send note",()->{
                    ui.back();
                    ui.launch(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT,value),"Send note"));
                });
                ui.item("Delete all notes",()->{ ui.back(); ui.confirm("Delete all notes?",()->{
                    while (rows.length()>0) rows.remove(rows.length()-1);
                    save();
                }); });
            });
        }

        void remove(JSONArray row) {
            for (int i=0;i<rows.length();i++)
                if (rows.optJSONArray(i)==row) { rows.remove(i); break; }
            save();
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
            ui.edit(kind==Kind.NOTE?"Notes":prompt, old == null ? "" : old.optString(0),
                    TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, value -> {
                        String s = value.trim();
                        if (s.isEmpty()) { ui.note("Enter text"); return; }
                        if (old == null) rows.put(new JSONArray().put(s).put(kind == Kind.EVENT ? -1 : 0));
                        else replace(old, s, old.optInt(1));
                        save();
                    });
        }

        void replace(JSONArray row, String text, int value) {
            int type=row.optInt(2,-1);
            row.remove(2);
            row.remove(1);
            row.remove(0);
            row.put(text).put(value);
            if (type>=0) row.put(type);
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
                    remove(row);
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
