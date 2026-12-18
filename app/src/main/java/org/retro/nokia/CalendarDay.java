package org.retro.nokia;

import android.graphics.Canvas;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import static android.graphics.Paint.Align.*;
import static android.view.KeyEvent.*;

/** Calendar's day list and the View page for one occurrence. */
final class CalendarDay extends OrgPanel {
    interface Actions {
        void add();
        void edit(CalendarEntry item);
        void options(CalendarEntry item,boolean detail);
        void moveDay(int delta);
    }

    private static final int ROW_HEIGHT=80;
    private final Actions actions;
    private LocalDate day;
    private int selected,first;
    private boolean empty;

    CalendarDay(Ui ui,LocalDate day,Actions actions) {
        super(ui,"Calendar");
        this.actions=actions;
        date(day);
    }

    public String title() { return OrgCalendar.DAY.format(day); }
    public String background() {
        return "themes/"+ui.prefs().getString("theme","Blue Impressions")+"/calendar.png";
    }
    public String[] keys() { return new String[]{"Options",empty?"Add":"View","Back"}; }

    void date(LocalDate day) {
        this.day=day;
        selected=first=0;
        entries();
    }

    private List<CalendarEntry> entries() {
        List<CalendarEntry> items=CalendarEntry.on(ui.prefs(),day);
        empty=items.isEmpty();
        selected=empty?0:Math.min(selected,items.size()-1);
        return items;
    }

    void select(CalendarEntry item) {
        List<CalendarEntry> items=entries();
        if (item==null) return;
        // The freshly decoded rows are distinct objects, including after an edit.
        String row=item.row().toString();
        for (int i=0;i<items.size();i++) {
            CalendarEntry candidate=items.get(i);
            if (candidate.date.equals(item.date) && candidate.row().toString().equals(row)) {
                selected=i;
                break;
            }
        }
    }

    void render(Canvas c) {
        List<CalendarEntry> items=entries();
        int visible=Math.max(1,(h-4)/ROW_HEIGHT);
        first=Math.min(first,Math.max(0,items.size()-visible));
        first=Math.max(selected-visible+1,Math.min(first,selected));
        if (empty) ui.lcd(c,"(no notes)",MenuType.ROW,112,25,224,ui.ink(),CENTER);
        for (int i=first;i<Math.min(items.size(),first+visible);i++) {
            int y=2+(i-first)*ROW_HEIGHT;
            CalendarEntry item=items.get(i);
            boolean focus=i==selected;
            if (focus) {
                // Keep the theme bar's bright top edge one LCD pixel tall after scaling.
                c.save();
                c.clipRect(0,y,224,y+ROW_HEIGHT);
                highlight(c,0,y-1,224,y+ROW_HEIGHT);
                c.restore();
            }
            int color=focus && ui.ink()!=0xff000000?WHITE:ui.ink();
            ui.art(c,item.icon(),1,y+4,24,24);
            ui.lcd(c,heading(item),MenuType.ROW,26,y+22,196,color,LEFT);
            int baseline=y+48;
            if (!item.extra.isEmpty()) {
                ui.lcd(c,item.extra,MenuType.DETAIL,26,baseline,196,color,LEFT);
                baseline+=23;
            }
            ui.lcd(c,item.text.replace('\n',' '),MenuType.DETAIL,26,baseline,196,color,LEFT);
        }
        scroll(c,225,h,selected,Math.max(1,items.size()));
    }

    private String heading(CalendarEntry item) {
        String time=item.timeLabel();
        if (!time.isEmpty()) return time;
        if (item.type==0) return OrgCalendar.DAY.format(day);
        String type=CalendarEntry.TYPES[item.type];
        return item.year==0?type:type+" ("+item.year+")";
    }

    private void scroll(Canvas c,int x,int height,int index,int count) {
        int span=height-4, thumb=Math.max(12,span/count);
        int y=2+(count==1?0:index*(span-thumb)/(count-1));
        ui.art(c,"art/25.png",x,2,15,span-2);
        ui.art(c,"art/26.png",x,span,15,2);
        ui.art(c,"art/24.png",x,y,15,3);
        ui.art(c,"art/22.png",x,y+3,15,thumb-6);
        ui.art(c,"art/23.png",x,y+thumb-3,15,3);
    }

    public boolean key(int k) {
        if (exit(k)) ui.back();
        else if (k==KEYCODE_DPAD_LEFT || k==KEYCODE_DPAD_RIGHT)
            actions.moveDay(k==KEYCODE_DPAD_LEFT?-1:1);
        else {
            List<CalendarEntry> items=entries();
            CalendarEntry item=empty?null:items.get(selected);
            if (k==KEYCODE_SOFT_LEFT || k==KEYCODE_F1) actions.options(item,false);
            else if (accept(k)) {
                if (empty) actions.add();
                else ui.panel(new Detail(item));
            } else if (k==KEYCODE_DPAD_UP || k==KEYCODE_DPAD_DOWN) {
                if (!empty) selected=Math.floorMod(selected+(k==KEYCODE_DPAD_UP?-1:1),items.size());
            } else return false;
        }
        return true;
    }

    final class Detail extends OrgPanel {
        private final CalendarEntry item;
        private int offset;

        Detail(CalendarEntry item) {
            super(CalendarDay.this.ui,"Calendar");
            this.item=item;
        }

        public String title() { return CalendarDay.this.title(); }
        public String background() { return CalendarDay.this.background(); }
        public String[] keys() { return new String[]{"Options","Edit","Back"}; }

        void render(Canvas c) {
            String top=item.type==0 && item.minutes<0?"":heading(item),second="";
            int split=top.indexOf('-');
            if (split>=0) {
                second=top.substring(split+1);
                top=top.substring(0,split+1);
            } else if (item.year!=0) {
                top=CalendarEntry.TYPES[item.type];
                second=Integer.toString(item.year);
            }
            String body=item.extra.isEmpty()?item.text:item.extra+"\n"+item.text;
            if (item.end.isAfter(item.date)) {
                long days=ChronoUnit.DAYS.between(item.date,item.end);
                LocalDate start=item.next(day.minusDays(days));
                if (start!=null) body=OrgCalendar.DAY.format(start)+"-\n"
                        +OrgCalendar.DAY.format(start.plusDays(days))+"\n"+body;
            }
            List<String> lines=MessageView.wrap(body,216,s->ui instanceof Home home
                    ?home.screen.type.measure(s,MenuType.ROW):(int)ui.width(s,24,false));
            int baseline=second.isEmpty()?62:92;
            int visible=Math.max(1,(h-8-baseline)/28+1);
            int limit=Math.max(0,lines.size()-visible);
            offset=Math.min(offset,limit);
            int color=ui.ink();
            ui.art(c,item.icon(),2,2,24,24);
            boolean paired=second.isEmpty() && item.alarm!=0 && item.repeat!=0;
            ui.lcd(c,top,MenuType.ROW,28,24,paired?146:170,color,LEFT);
            if (!second.isEmpty()) ui.lcd(c,second,MenuType.ROW,28,54,170,color,LEFT);
            if (item.alarm!=0) ui.art(c,"art/calendar-bell.png",200,2,24,24);
            if (item.repeat!=0) ui.art(c,"art/calendar-repeat.png",paired?176:200,second.isEmpty()?2:32,24,24);
            for (int i=offset;i<Math.min(lines.size(),offset+visible);i++)
                ui.lcd(c,lines.get(i),MenuType.ROW,6,baseline+28*(i-offset),216,color,LEFT);
            // The reminder viewer's track sits one pixel left of the meeting viewer's.
            scroll(c,item.type==0?224:225,h,offset,limit+1);
        }

        public boolean key(int k) {
            if (exit(k)) ui.back();
            else if (accept(k)) actions.edit(item);
            else if (k==KEYCODE_SOFT_LEFT || k==KEYCODE_F1) actions.options(item,true);
            else if (k==KEYCODE_DPAD_UP) offset=Math.max(0,offset-1);
            else if (k==KEYCODE_DPAD_DOWN) offset++;
            else return false;
            return true;
        }
    }
}
