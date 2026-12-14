package org.retro.nokia;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.provider.Settings;
import android.text.InputType;
import java.time.*;
import java.time.format.*;
import java.time.temporal.WeekFields;
import java.util.Locale;
import java.util.function.*;
import org.json.JSONArray;
import static android.view.KeyEvent.*;
import static android.graphics.Paint.Align.*;

final class OrgCalendar extends OrgPanel {
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM uuuu",Locale.UK);
    static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd-MM-uuuu",Locale.UK);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("ddMMuuuu",Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    private static final String[] DAYS={"Mo","Tu","W","Th","Fr","Sa","Su"};
    private final Consumer<LocalDate> open;
    private final BiConsumer<LocalDate,Integer> create;
    private final Runnable todo;
    private LocalDate selected=LocalDate.now();
    private int hour=LocalTime.now().getHour(), firstHour=Math.min(hour,18);
    private boolean week;

    OrgCalendar(Ui ui, Consumer<LocalDate> open, BiConsumer<LocalDate,Integer> create,Runnable todo) {
        super(ui,"Calendar");
        this.open=open;
        this.create=create;
        this.todo=todo;
        week=ui.prefs().getBoolean("org.week",false);
    }

    static String keyFor(LocalDate day) { return "org.day."+day; }
    private DayOfWeek start() { return DayOfWeek.of(ui.prefs().getInt("org.firstDay",1)); }
    private LocalDate startOfWeek(LocalDate day) {
        return day.minusDays(Math.floorMod(day.getDayOfWeek().getValue()-start().getValue(),7));
    }
    public String title() { return (week?DAY:MONTH).format(selected); }
    public String counter() { return "wk "+selected.get(WeekFields.of(start(),4).weekOfWeekBasedYear()); }
    public String background() { return "themes/"+ui.prefs().getString("theme","Blue Impressions")+"/calendar.png"; }
    public String[] keys() { return new String[]{"Options","View","Back"}; }
    private void label(Canvas c,String s,int x,int y,int width,int color) {
        ui.lcd(c,s,MenuType.DETAIL,x,y,width,color,CENTER);
    }

    void render(Canvas c) {
        ui.art(c,"art/779.png",0,2,240,26);
        LocalDate today=LocalDate.now();
        LocalDate first=startOfWeek(week?selected:selected.withDayOfMonth(1));
        int preview=h-76;
        if (week) preview+=2;
        int cell=week?27:34, left=week?51:2;
        for (int col=0;col<7;col++) {
            int x=left+col*cell;
            LocalDate day=first.plusDays(col);
            if (week && day.equals(today)) ui.art(c,"art/833.png",x,3,cell,24);
            label(c,DAYS[day.getDayOfWeek().getValue()-1],x+cell/2,21,cell,0xff000000);
        }
        if (week) week(c,first,preview);
        else month(c,first,preview,today);
        ui.art(c,"art/780.png",0,preview,240,h-6-preview);
        JSONArray entries=Organiser.read(ui.prefs(),keyFor(selected));
        if (entries.length()==0) label(c,"(no notes)",120,preview+43,230,0xff000000);
        for (int i=0;i<Math.min(3,entries.length());i++) {
            JSONArray entry=entries.optJSONArray(i);
            if (entry==null) continue;
            int minutes=entry.optInt(1,-1);
            String prefix=minutes<0?"":OrgTimePicker.clock(minutes)+" ";
            ui.lcd(c,prefix+entry.optString(0).replace('\n',' '),MenuType.DETAIL,
                    4,preview+20+22*i,232,0xff000000,LEFT);
        }
    }

    private void month(Canvas c,LocalDate first,int bottom,LocalDate today) {
        for (int i=0;i<42;i++) {
            LocalDate day=first.plusDays(i);
            int x=2+i%7*34, y=28+(i/7)*(bottom-28)/6, end=28+(i/7+1)*(bottom-28)/6;
            int color=day.getMonth()!=selected.getMonth()?0xffbdbabd:
                    day.getDayOfWeek()==DayOfWeek.SUNDAY?0xffff0000:WHITE;
            if (day.equals(today)) border(c,x,y,34,end-y,0xff000000);
            if (day.equals(selected)) {
                if (day.equals(today)) border(c,x+1,y+1,32,end-y-2,WHITE);
                else ui.art(c,"art/835.png",x,y,34,end-y);
                color=WHITE;
            }
            ui.lcd(c,Integer.toString(day.getDayOfMonth()),MenuType.ROW,x+28,(y+end)/2+8,31,color,RIGHT);
            if (ui.prefs().contains(keyFor(day))) box(c,x+5,end-4,x+28,end-2,color);
        }
    }
    private void border(Canvas c,int x,int y,int width,int height,int color) {
        box(c,x,y,x+width,y+1,color); box(c,x,y+height-1,x+width,y+height,color);
        box(c,x,y,x+1,y+height,color); box(c,x+width-1,y,x+width,y+height,color);
    }

    private void week(Canvas c,LocalDate first,int bottom) {
        int span=bottom-30;
        for (int i=0;i<6;i++) {
            int y=28+i*span/6;
            ui.lcd(c,(firstHour+i)+":00",MenuType.DETAIL,49,y+19,50,WHITE,RIGHT);
            box(c,50,y,240,y+1,WHITE);
        }
        box(c,50,28+span,240,29+span,WHITE);
        for (int col=0;col<7;col++) {
            LocalDate date=first.plusDays(col);
            int x=50+27*col;
            if (date.getDayOfWeek()==DayOfWeek.SUNDAY) box(c,x,28,x+27,28+span,0xffff0000);
            box(c,x,28,x+1,29+span,WHITE);
            JSONArray entries=Organiser.read(ui.prefs(),keyFor(date));
            for (int i=0;i<entries.length();i++) {
                JSONArray note=entries.optJSONArray(i);
                if (note==null) continue;
                int minutes=note.optInt(1,-1);
                int y=28+(minutes/60-firstHour)*span/6;
                if (minutes<0) box(c,x+2,29,x+5,28+span,0xffffcf00);
                else if (y>=28 && y<28+span) box(c,x+2,y+2,x+25,y+span/6-1,0xff26809f);
            }
            if (date.equals(selected)) {
                int y=28+(hour-firstHour)*span/6;
                box(c,x+1,y+1,x+27,y+span/6,0x446ecdf0);
                border(c,x+1,y+1,26,span/6-1,0xff6ecdf0);
            }
        }
        box(c,239,28,240,29+span,WHITE);
    }

    private void select(LocalDate day) {
        if (day.getYear()<1 || day.getYear()>9999) { ui.note("Date out of range"); return; }
        selected=day;
        ui.refresh();
    }
    private void changeHour(int delta) {
        int next=hour+delta;
        if (next<0 || next>23) select(selected.plusDays(delta));
        hour=Math.floorMod(next,24);
        firstHour=Math.min(hour,Math.max(firstHour,hour-5));
        ui.refresh();
    }

    private void settings() {
        ui.menu("Settings",()->{
            ui.icon(null,"Date & time settings",DAY.format(LocalDate.now())+", "+LocalTime.now().format(
                    DateTimeFormatter.ofPattern("HH:mm")),()->ui.launch(new Intent(Settings.ACTION_DATE_SETTINGS)));
            boolean weekly=ui.prefs().getBoolean("org.week",false);
            ui.icon(null,"Default view",weekly?"Week view":"Month view",()->{
                ui.prefs().edit().putBoolean("org.week",!weekly).apply(); ui.refresh();
            });
            ui.icon(null,"Week starts on",start().getDisplayName(TextStyle.FULL,Locale.UK),()->
                    ui.compact("Week starts on",()->{
                        for (DayOfWeek d:DayOfWeek.values()) ui.item(d.getDisplayName(TextStyle.FULL,Locale.UK),()->{
                            ui.prefs().edit().putInt("org.firstDay",d.getValue()).apply(); ui.back();
                        });
                    }));
            ui.icon(null,"Calendar tone","Android",()->ui.launch(new Intent(Settings.ACTION_SOUND_SETTINGS)));
        });
    }
    private void options() {
        ui.options(()->{
            ui.item("Make a note",()->{ui.back();create.accept(selected,week?hour:-1);});
            ui.item(week?"Month view":"Week view",()->{week=!week;ui.back();});
            ui.item("Go to date",()->{
                ui.back();
                ui.edit("Date (DDMMYYYY)",DATE.format(selected),InputType.TYPE_CLASS_NUMBER,s->{
                    try {select(LocalDate.parse(s.trim(),DATE));}
                    catch(DateTimeParseException bad) { ui.note("Invalid date"); }
                });
            });
            ui.item("Go to today",()->{ui.back();select(LocalDate.now());});
            ui.item("Settings",()->{ui.back();settings();});
            ui.item("Go to to-do list",()->{ui.back();todo.run();});
        });
    }

    public boolean key(int k) {
        if (exit(k)) ui.back();
        else if (accept(k)) open.accept(selected);
        else switch (k) {
            case KEYCODE_DPAD_LEFT -> select(selected.minusDays(1));
            case KEYCODE_DPAD_RIGHT -> select(selected.plusDays(1));
            case KEYCODE_DPAD_UP -> {if (week) changeHour(-1); else select(selected.minusWeeks(1));}
            case KEYCODE_DPAD_DOWN -> {if (week) changeHour(1); else select(selected.plusWeeks(1));}
            case KEYCODE_STAR,KEYCODE_PAGE_UP -> select(week?selected.minusWeeks(1):selected.minusMonths(1));
            case KEYCODE_POUND,KEYCODE_PAGE_DOWN -> select(week?selected.plusWeeks(1):selected.plusMonths(1));
            case KEYCODE_0,KEYCODE_NUMPAD_0 -> select(LocalDate.now());
            case KEYCODE_SOFT_LEFT -> options();
            default -> {return false;}
        }
        return true;
    }
}
