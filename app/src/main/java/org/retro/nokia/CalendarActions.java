package org.retro.nokia;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import java.time.*;
import java.util.List;
import static org.retro.nokia.CalendarEntry.*;

/** Day, detail and Options navigation shared by Calendar and the standby shortcut. */
final class CalendarActions implements CalendarDay.Actions {
    private final Home a;
    private final OrgCalendar grid;
    private final CalendarDay day;
    private final Runnable todo;

    CalendarActions(Home a,OrgCalendar grid,Runnable todo) {
        this.a=a;
        this.grid=grid;
        this.todo=todo;
        day=new CalendarDay(a,grid.selected,this);
    }

    void open() {
        day.date(grid.selected);
        a.panel(day);
    }
    public void moveDay(int delta) {
        grid.select(grid.selected.plusDays(delta));
        day.date(grid.selected);
    }
    public void add() { create(-1); }
    void create(int hour) {
        a.compact("New note",()->{
            for (int i=0;i<TYPES.length;i++) {
                int type=i;
                CalendarEntry value=new CalendarEntry(grid.selected,i,hour);
                a.icon(value.icon(),TYPES[i],"",()->{
                    CalendarEntry draft=new CalendarEntry(grid.selected,type,hour);
                    a.panel(new CalendarForm(a,TYPES[type],draft,false,e->store(null,e,false)));
                });
            }
        });
    }
    private void unwind() {
        while (a.page()!=null && a.page().panel!=grid && a.page().panel!=day) a.back();
    }
    private void store(CalendarEntry old,CalendarEntry value,boolean detail) {
        if (!CalendarEntry.change(a.prefs(),old,value)) { a.note("Cannot save note"); return; }
        unwind();
        LocalDate target=value.next(value.date);
        grid.select(target==null?value.date:target);
        if (a.page().panel!=day) open();
        else day.date(grid.selected);
        day.select(value);
        if (detail) a.panel(day.new Detail(value));
        CalendarAlerts.schedule(a);
        if (value.alarm!=0 && value.nextAlarm(LocalDateTime.now())!=null && !CalendarAlerts.enabled(a)) {
            if (Build.VERSION.SDK_INT>=33 && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    !=android.content.pm.PackageManager.PERMISSION_GRANTED)
                a.permit(Manifest.permission.POST_NOTIFICATIONS,()->CalendarAlerts.schedule(a));
            else a.note("Calendar alerts disabled");
        }
    }
    public void edit(CalendarEntry item) {
        boolean detail=a.page().panel instanceof CalendarDay.Detail;
        showForm(item,TYPES[item.type],false,detail);
    }

    private void showForm(CalendarEntry old,String title,boolean move,boolean detail) {
        CalendarEntry draft=old.copy();
        boolean copy=title.equals("Copy note");
        if (draft.type==0 && draft.minutes<0 && draft.alarm==0) draft.alarmTime=540;
        if ((draft.type==1 || draft.type==2) && draft.minutes<0) draft.minutes=540;
        if (draft.type==1 && draft.endMinutes<0) draft.endMinutes=Math.min(1439,draft.minutes+30);
        a.panel(new CalendarForm(a,title,draft,move,value->{
            Runnable run=()->store(copy?null:old,value,detail && !move);
            if (!copy && old.repeat!=0) a.confirm("Change entire series?",run);
            else run.run();
        }));
    }

    private void option(String label,Runnable action) { a.item(label,()->{a.back();action.run();}); }
    private void remove(CalendarEntry item) {
        a.confirm(item.repeat==0?"Delete?":"Delete entire series?",()->{
            if (!CalendarEntry.change(a.prefs(),item,null)) { a.note("Note changed"); return; }
            unwind();
            day.date(grid.selected);
            CalendarAlerts.schedule(a);
        });
    }
    private void use(CalendarEntry entry) {
        if (entry.type==2 && !entry.extra.isEmpty()) {
            a.options(()->{
                option("Call",()->a.menus.comms.call(entry.extra));
                option("Send message",()->a.menus.comms.compose(entry.extra,""));
                option("Copy number",()->{
                    a.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Number",entry.extra));
                    a.note("Number copied");
                });
            });
        } else a.note("No details found");
    }

    private void send(CalendarEntry e) {
        String body=OrgCalendar.DAY.format(grid.selected)+" "+e.timeLabel()+"\n"+e.text+
                (e.extra.isEmpty()?"":"\n"+e.extra);
        a.compact("Send note",()->{
            a.item("Send as message",()->a.menus.comms.compose("",body));
            a.disabled("Via calendar");
            a.item("Via Bluetooth",()->a.launch(Intent.createChooser(new Intent(Intent.ACTION_SEND)
                    .setType("text/plain").putExtra(Intent.EXTRA_TEXT,body),"Send note")));
        });
    }

    private void view(boolean weekly) {
        unwind();
        if (a.page().panel==day) a.back();
        grid.week=weekly;
        a.refresh();
    }

    public void options(CalendarEntry item,boolean detail) {
        a.options(()->{
            if (item!=null) {
                if (!detail) option("Make a note",this::add);
                option("Delete",()->remove(item));
                if (!detail) option("Edit",()->edit(item));
                option("Use detail",()->use(item));
                option("Move",()->showForm(item,"Move note",true,false));
                option("Send note",()->send(item));
                option("Copy",()->showForm(item,"Copy note",true,false));
            }
            if (!detail) {
                option("Month view",()->view(false));
                option("Week view",()->view(true));
                option("Go to date",()->grid.goTo(d->{ grid.select(d); day.date(grid.selected); }));
                option("Go to today",()->{ grid.select(LocalDate.now()); day.date(grid.selected); });
                deleteOption();
            }
            option("Settings",grid::settings);
            option("Go to to-do list",todo);
        });
    }

    void deleteOption() {
        if (CalendarEntry.all(a.prefs()).isEmpty()) return;
        option("Delete notes",()->a.compact("Delete notes",()->{
            a.item("All until today",()->deleteRange(LocalDate.of(1,1,1),LocalDate.now()));
            a.item("All in time period",()->{
                CalendarEntry range=new CalendarEntry(LocalDate.of(1980,1,1),5,-1);
                range.end=LocalDate.now();
                a.panel(new CalendarForm(a,"Delete notes",range,true,e->deleteRange(e.date,e.end)));
            });
            a.item("All notes",()->deleteRange(LocalDate.of(1,1,1),LocalDate.of(9999,12,31)));
        }));
    }
    // Date filters operate on complete series. Never silently remove later
    // occurrences of a repeating note when deleting a range.
    private void deleteRange(LocalDate from,LocalDate to) {
        SharedPreferences prefs=a.prefs();
        List<CalendarEntry> rows=CalendarEntry.all(prefs);
        rows.removeIf(e->e.date.isBefore(from) || e.date.isAfter(to));
        if (rows.isEmpty()) { a.note("No notes"); return; }
        boolean series=rows.stream().anyMatch(e->e.repeat!=0);
        String prompt="Delete "+rows.size()+" notes starting in range?"+(series?" Includes entire series.":"");
        a.confirm(prompt,()->{
            if (!CalendarEntry.removeRange(prefs,rows)) { a.note("Notes changed"); return; }
            unwind();
            day.date(grid.selected);
            CalendarAlerts.schedule(a);
        });
    }
}
