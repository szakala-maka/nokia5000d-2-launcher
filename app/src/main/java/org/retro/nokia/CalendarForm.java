package org.retro.nokia;

import android.graphics.Canvas;
import android.text.InputType;
import java.time.*;
import java.time.format.TextStyle;
import java.util.*;
import java.util.function.Consumer;
import static android.graphics.Paint.Align.*;
import static android.view.KeyEvent.*;
import static org.retro.nokia.CalendarEntry.*;

/** Variable-height, keypad-only form used by the six Calendar note types. */
final class CalendarForm extends NokiaForm implements Comms.Composer {
    private enum Field {
        TEXT, EXTRA, DATE, START, END, FINISH, YEAR, REPEAT, INTERVAL, DAYS,
        MONTH, DAY, FOREVER, UNTIL, ALARM, ALARM_DATE, ALARM_TIME
    }
    private final Home a;
    private final CalendarEntry e;
    private final Consumer<CalendarEntry> save;
    private final HandsetText name,extra;
    private final List<Field> rows=new ArrayList<>();
    private final boolean moving,period;
    private int index,scroll,part,count,typed,requestedDay;
    private boolean changed,realign;

    CalendarForm(Home home,String title,CalendarEntry value,boolean moving,Consumer<CalendarEntry> save) {
        super(home,title);
        a=home;
        e=value;
        this.save=save;
        this.moving=moving;
        period=title.equals("Delete notes");
        name=editor(e.text,256,false);
        extra=editor(e.extra,e.type==4?256:50,e.type==2);
        fields();
    }

    private HandsetText editor(String value,int limit,boolean phone) {
        HandsetText field=new HandsetText(a,"Calendar",value,phone?InputType.TYPE_CLASS_PHONE:InputType.TYPE_CLASS_TEXT,
                ignored->{},null);
        field.limit(limit);
        field.atStart();
        return field;
    }

    private void fields() {
        rows.clear();
        if (!moving) {
            rows.add(Field.TEXT);
            if (e.type==1 || e.type==2 || e.type==4) rows.add(Field.EXTRA);
        }
        rows.add(Field.DATE);
        if (e.annual()) rows.add(Field.YEAR);
        if (e.type==1 || e.type==2) rows.add(Field.START);
        if (e.type==1 || e.type==5) rows.add(Field.END);
        if (e.type==1) rows.add(Field.FINISH);
        if (period) return;
        if (!e.annual() && !moving) {
            rows.add(Field.REPEAT);
            if (e.repeat!=0) {
                rows.add(e.repeat==4?Field.MONTH:Field.INTERVAL);
                if (e.repeat==2) rows.add(Field.DAYS);
                if (e.repeat>=3) rows.add(Field.DAY);
                rows.add(Field.FOREVER);
                if (e.until!=null) rows.add(Field.UNTIL);
            }
        }
        rows.add(Field.ALARM);
        if (e.alarm!=0) {
            if (e.type!=0 && e.type!=2) rows.add(Field.ALARM_DATE);
            rows.add(Field.ALARM_TIME);
        }
    }

    private Field current() { return rows.get(index); }
    private HandsetText editor() { return current()==Field.TEXT?name:current()==Field.EXTRA?extra:null; }
    private String label(Field f) {
        return switch(f) {
            case TEXT -> switch(e.type) {case 0 -> "Remind about"; case 1,5 -> "Subject"; default -> "Name";};
            case EXTRA -> e.type==1?"Location":e.type==2?"Phone number":"Occasion";
            case DATE -> e.type==3?"Date of birth":(e.type==1 || e.type==5)?"Start date":"Date";
            case START -> e.type==1?"Start time":"Time";
            case END -> "End date";
            case FINISH -> "End time";
            case YEAR -> e.type==3?"Year of birth":"Year";
            case REPEAT -> "Repeat";
            case INTERVAL -> "Interval ("+(e.repeat==1?"days":e.repeat==2?"weeks":"months")+")";
            case DAYS -> "Repeat days";
            case MONTH -> "Repeat month";
            case DAY -> "Repeat date";
            case FOREVER -> "Repeat indefinitely";
            case UNTIL -> "Repeat until";
            case ALARM -> e.type==0?"Alarm":"Alarm type";
            case ALARM_DATE -> "Alarm date";
            case ALARM_TIME -> "Alarm time";
        };
    }

    private String mask(Field f) {
        return switch(f) {
            case DATE,END,UNTIL,ALARM_DATE -> e.annual()?"DD-MM":"DD-MM-YYYY";
            case START,FINISH,ALARM_TIME -> "HH:MM";
            case YEAR -> "YYYY";
            default -> "";
        };
    }
    private int height(Field f) { return mask(f).isEmpty()?38:63; }
    private boolean choice(Field f) {
        return switch(f) {
            case DAYS,MONTH,FOREVER,REPEAT,ALARM -> true;
            default -> false;
        };
    }
    private LocalDate date(Field f) {
        return switch(f) { case END -> e.end; case UNTIL -> e.until; case ALARM_DATE -> e.alarmDate; default -> e.date; };
    }
    private int time(Field f) {
        return switch(f) { case FINISH -> e.endMinutes; case ALARM_TIME -> e.alarmTime; default -> e.minutes; };
    }
    private static String pad(int n,int width) { return String.format(Locale.ROOT,"%0"+width+"d",n); }
    private String value(Field f) {
        return switch(f) {
            case DATE,END,UNTIL,ALARM_DATE -> OrgCalendar.DAY.format(date(f)).substring(0,e.annual()?5:10);
            case START,FINISH,ALARM_TIME -> OrgTimePicker.clock(Math.max(0,time(f)));
            case YEAR -> e.year==0?"":pad(e.year,4);
            case INTERVAL -> pad(e.interval,e.repeat==1?3:2);
            case REPEAT -> REPEATS[e.repeat];
            case MONTH -> Month.of(e.month).getDisplayName(TextStyle.FULL,Locale.UK);
            case DAY -> pad(e.day,2);
            case FOREVER -> e.until==null?"Yes":"No";
            case ALARM -> e.type==0?(e.alarm==0?"Alarm off":"Alarm on"):ALARMS[e.alarm];
            case DAYS -> e.days==0?"None":e.days==127?"Every day":Integer.bitCount(e.days)==1?
                    DayOfWeek.of(Integer.numberOfTrailingZeros(e.days)+1).getDisplayName(TextStyle.FULL,Locale.UK):"Several selected";
            default -> "";
        };
    }

    public String counter() {
        HandsetText t=editor();
        return t==null?"":Integer.toString(t.limit()-t.value().length());
    }
    public String inputMode() {
        HandsetText t=editor();
        return t!=null?t.modeName():choice(current())?"":"123";
    }
    public String[] keys() {
        Field f=current();
        boolean options=editor()!=null || choice(f) || mask(f).equals("DD-MM-YYYY");
        return new String[]{options?"Options":"",period?"Delete":"Save",
                editor()!=null && !editor().value().isEmpty()?"Clear":dirty() && !period?"Cancel":"Back"};
    }

    void render(Canvas c) {
        int top=35;
        for (int i=0;i<index;i++) top+=height(rows.get(i))+33;
        scroll=Math.max(top+height(current())-(h-2), Math.min(scroll,top-35));
        if (realign) {
            // When a choice inserts fields the LCD snaps the first complete
            // label to the top. Removing the last fields anchors the bottom.
            int y=0,first=0;
            for (Field f:rows) {
                y+=height(f)+33;
                if (first<scroll) first=y;
            }
            scroll=Math.min(first,Math.max(0,35+y-33-(h-2)));
            realign=false;
        }
        c.save();
        c.clipRect(0,2,w,h-2);
        top=35-scroll;
        for (int i=0;i<rows.size();i++) {
            Field f=rows.get(i);
            boolean focus=i==index;
            int color=fieldColor(focus),size=height(f);
            if (top+size>=0 && top-35<h) {
                ui.lcd(c,label(f)+":",MenuType.DETAIL,3,top-8,219,ui.ink(),LEFT);
                fieldBackground(c,top,size,focus);
                if (f==Field.TEXT || f==Field.EXTRA) {
                    (f==Field.TEXT?name:extra).inline(c,top,size,color,focus);
                } else {
                    if (choice(f)) {
                        ui.art(c,"art/30.png",6,top+11,10,15);
                        ui.art(c,"art/31.png",209,top+11,10,15);
                    }
                    if (size==63) ui.lcd(c,mask(f),MenuType.DETAIL,113,top+21,210,color,CENTER);
                    String text=value(f);
                    int base=top+(size==63?55:27);
                    if (focus && !choice(f)) {
                        String[] segments=text.split("[-:]");
                        if (count>0) segments[part]=Integer.toString(typed);
                        text=String.join(mask(f).contains(":")?":":"-",segments);
                        int left=113-a.screen.type.measure(text,MenuType.ROW)/2;
                        for (int j=0;j<part;j++) left+=a.screen.type.measure(segments[j]+(mask(f).contains(":")?":":"-"),MenuType.ROW);
                        int span=a.screen.type.measure(segments[part],MenuType.ROW);
                        if (span>0) box(c,left,base-23,left+span,base+4,0xff6bcfff);
                    }
                    ui.lcd(c,text,MenuType.ROW,113,base,210,color,CENTER);
                }
            }
            top+=size+33;
        }
        c.restore();
        scrollbar(c,index,rows.size());
    }

    private void setDate(Field f,LocalDate d) {
        switch(f) {
            case END -> e.end=d;
            case UNTIL -> e.until=d;
            case ALARM_DATE -> e.alarmDate=d;
            default -> {
                if (period) e.date=d;
                else e.move(d);
            }
        }
        changed=true;
    }
    private void setTime(Field f,int minutes) {
        if (f==Field.FINISH) e.endMinutes=minutes;
        else if (f==Field.ALARM_TIME) e.alarmTime=minutes;
        else {
            e.minutes=minutes;
            if (e.type==1) {
                e.end=e.date.plusDays((minutes+30)/1440);
                e.endMinutes=(minutes+30)%1440;
                e.alarmDate=minutes<15?e.date.minusDays(1):e.date;
            }
            e.alarmTime=e.type==2?Math.max(0,minutes-15):Math.floorMod(minutes-15,1440);
        }
        changed=true;
    }
    private int parts() {
        return switch(mask(current())) { case "DD-MM-YYYY" -> 3; case "DD-MM","HH:MM" -> 2; default -> 1; };
    }
    private void commit() {
        if (count==0) return;
        Field f=current();
        int n=Math.max(1,typed);
        count=0;
        switch(f) {
            case START,FINISH,ALARM_TIME -> {
                int old=Math.max(0,time(f));
                setTime(f,part==0?Math.min(23,typed)*60+old%60:old/60*60+Math.min(59,typed));
            }
            case YEAR -> e.year=typed;
            case DAY -> e.day=Math.min(31,n);
            case INTERVAL -> e.interval=n;
            default -> {
                LocalDate d=date(f);
                if (part==0) requestedDay=Math.min(31,n);
                setDate(f,CalendarEntry.enteredDate(part==2?n:d.getYear(),
                        part==1?Math.min(12,n):d.getMonthValue(),
                        requestedDay==0?d.getDayOfMonth():requestedDay,e.annual()));
            }
        }
        changed=true;
    }
    private void number(int digit) {
        Field f=current();
        int length=f==Field.YEAR || part==2?4:f==Field.INTERVAL && e.repeat==1?3:2;
        typed=count==0?digit:typed*10+digit;
        if (++count==length) {
            commit();
            part=(part+1)%parts();
        }
    }

    private void cycle(int step) {
        switch(current()) {
            case REPEAT -> {
                e.repeat=Math.floorMod(e.repeat+step,REPEATS.length);
                e.interval=1;
                e.anchor();
                if (e.repeat==0) e.until=null;
            }
            case DAYS -> { days(); return; }
            case MONTH -> { e.month=1+Math.floorMod(e.month-1+step,12); e.day=Math.min(e.day,Month.of(e.month).maxLength()); }
            case FOREVER -> e.until=e.until==null?e.date:null;
            case ALARM -> e.alarm=e.type==0?(e.alarm==0?1:0):Math.floorMod(e.alarm-step,3);
            default -> { part=Math.floorMod(part+step,parts()); return; }
        }
        changed=true;
        int before=rows.size();
        fields();
        if (rows.size()!=before) realign=true;
    }

    private void days() {
        int initial=e.days;
        a.compact("Repeat days",()->{
            for (DayOfWeek d:DayOfWeek.values()) {
                int bit=1<<(d.getValue()-1);
                a.icon("art/"+((e.days&bit)==0?228:227)+".png",d.getDisplayName(TextStyle.FULL,Locale.UK),"",()->{
                    e.days^=bit; changed=true; a.refresh();
                });
            }
            a.markable();
            a.page().right=e.days==initial?"Back":"Done";
            a.soft("Options",()->a.options(()->{
                option("Mark all",()->{ e.days=127; changed=true; a.refresh(); });
                option("Unmark all",()->{ e.days=0; changed=true; a.refresh(); });
                option("Undo selections",()->{ e.days=initial; a.refresh(); });
            }),"Mark");
        });
    }
    private void option(String title,Runnable run) {
        a.item(title,()->{a.back();run.run();});
    }
    private void choose(Field f) {
        if (f==Field.DAYS) { days(); return; }
        String[] list=switch(f) {
            case ALARM -> e.type==0?new String[]{"Alarm off","Alarm on"}:new String[]{"No alarm","Silent","With tone"};
            case REPEAT -> REPEATS;
            case MONTH -> java.util.Arrays.stream(Month.values()).map(m->m.getDisplayName(TextStyle.FULL,Locale.UK)).toArray(String[]::new);
            default -> new String[]{"Yes","No"};
        };
        a.compact(label(f),()->{
            for (String item:list) option(item,()->{
                for (int i=0;i<list.length && !item.equals(value(f));i++) cycle(1);
            });
        });
        a.page().selected=Math.max(0,Arrays.asList(list).indexOf(value(f)));
    }
    private void options() {
        Field f=current();
        HandsetText t=editor();
        if (keys()[0].isEmpty()) return;
        a.options(()->{
            if (choice(f)) option("Change",()->choose(f));
            else if (t==null) option("Select day",()->a.panel(new OrgCalendar(a,date(f),d->setDate(f,d))));
            else {
                boolean phone=t==extra && e.type==2;
                if (t.marking()) {
                    option("Cut marked",()->{
                        android.content.ClipboardManager cb=a.getSystemService(android.content.ClipboardManager.class);
                        cb.setPrimaryClip(android.content.ClipData.newPlainText("Calendar",t.marked()));
                        t.cutMarked(); changed=true;
                    });
                    option("Exit marking",t::unmark);
                    return;
                }
                if (t.value().isEmpty() && !(t==extra && e.type==4))
                    option("Search",()->a.menus.comms.pickCalendar((person,number)->{
                        t.replace(phone?number:person.isEmpty()?number:person);
                        if (t==name && e.type==2) extra.replace(number);
                        changed=true;
                    }));
                option("Clear field",this::clearField);
                if (!phone) option("Insert symbol",t::symbols);
                if (!t.value().isEmpty()) {
                    option("Mark text",t::startMark);
                    option("Mark all",t::markAll);
                }
                if (!phone) {
                    option("Writing language",()->a.compact("Writing language",()->{
                        for (String lang:new String[]{"English","Russian","Ukrainian"})
                            option(lang,()->{name.language(lang);extra.language(lang);});
                    }));
                    option("Prediction options",()->a.note("Prediction unavailable"));
                }
                if (!t.value().isEmpty()) option("Cancel",this::cancel);
            }
        });
    }
    private boolean dirty() { return changed || !e.text.equals(name.value()) || !e.extra.equals(extra.value()); }
    public void clearField() {
        if (editor()!=null) { editor().clear(); changed=true; }
    }
    public boolean type(int c) {
        if (editor()==null || editor()==extra && e.type==2) return false;
        if (!editor().type(c)) return false;
        changed=true;
        return true;
    }
    public boolean acceptsHold(int k) { return editor()!=null && digit(k)>=0; }
    public void hold(int key) { editor().heldDigit(digit(key)); changed=true; }
    public void close() { name.close(); extra.close(); }

    private void cancel() {
        if (period || !dirty()) { a.back(); return; }
        a.panel(new Ui.Panel() {
            public String title() { return ""; }
            public boolean overlay() { return true; }
            public String[] keys() { return new String[]{"No","Yes","Back"}; }
            public void draw(Canvas c,int w,int h) {
                a.popup(c,h-131,129);
                a.lcd(c,"Save changes?",MenuType.ROW,10,h-102,220,0xff000000,LEFT);
            }
            public boolean key(int key) {
                if (accept(key)) { a.back(); submit(); }
                else if (key==KEYCODE_SOFT_LEFT) { a.back(); a.back(); }
                else return false;
                return true;
            }
        });
    }
    private void submit() {
        e.text=name.value().trim();
        e.extra=extra.value().trim();
        if (period) {
            if (e.date.isAfter(e.end)) { a.note("Check end date"); return; }
        } else {
            if (e.type==0) e.minutes=e.alarm==0?-1:e.alarmTime;
            if (e.type==0 || e.type==2) e.alarmDate=e.date;
            if (e.annual()) {
                e.anchor();
                e.repeat=4;
                if (e.alarmDate.isAfter(e.date)) e.alarmDate=e.alarmDate.minusYears(1);
            }
            String error=e.error();
            if (error!=null) { a.note(error); return; }
            if (e.until!=null) {
                LocalDate first=e.next(e.date);
                if (first!=null && e.next(first.plusDays(1))==null) {
                    if (rows.contains(Field.UNTIL)) index=rows.indexOf(Field.UNTIL);
                    a.note("Note occurs only once. No repeat set.");
                    return;
                }
            }
        }
        save.accept(e);
    }

    public boolean key(int k) {
        HandsetText t=editor();
        if (k==KEYCODE_DPAD_DOWN || k==KEYCODE_DPAD_UP) {
            close();
            commit();
            part=requestedDay=0;
            index=Math.floorMod(index+(k==KEYCODE_DPAD_DOWN?1:-1),rows.size());
        } else if (k==KEYCODE_SOFT_LEFT) { commit(); requestedDay=0; close(); options(); }
        else if (accept(k)) { commit(); close(); submit(); }
        else if (exit(k) && (t==null || t.value().isEmpty())) { commit(); close(); cancel(); }
        else if (t!=null) {
            String before=t.value();
            if (!t.key(k)) return false;
            if (!before.equals(t.value())) changed=true;
        } else if (k==KEYCODE_DPAD_LEFT || k==KEYCODE_DPAD_RIGHT) {
            commit(); cycle(k==KEYCODE_DPAD_RIGHT?1:-1);
        } else if (digit(k)>=0 && !choice(current())) number(digit(k));
        else return false;
        return true;
    }
}
