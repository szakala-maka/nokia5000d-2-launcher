package org.retro.nokia;

import android.content.SharedPreferences;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONException;

/** One series per row. An occurrence never creates extra stored copies. */
final class CalendarEntry {
    static final String[] TYPES={"Reminder","Meeting","Call","Birthday","Anniversary","Memo"};
    private static final String[] ICONS={"reminder","18","665","75","anniversary","664"};
    static final String[] REPEATS={"Never","Daily","Weekly","Monthly","Yearly"};
    static final String[] ALARMS={"No alarm","With tone","Silent"};
    static final int COLUMNS=16;
    static final String PREFIX="org.day.";

    LocalDate date,end,until,alarmDate;
    int type,minutes,endMinutes=-1,year,alarm,alarmTime,repeat,interval=1,days,month,day;
    String text="",extra="";
    private int index=-1;
    private String original;

    CalendarEntry(LocalDate date,int type,int hour) {
        this.type=type;
        this.date=end=alarmDate=date;
        anchor();
        alarm=1;
        LocalTime now=LocalTime.now();
        int start=hour>=0?hour*60:date.equals(LocalDate.now())?(now.toSecondOfDay()/1800+1)*30:540;
        start=Math.min(1439,start);
        minutes=type<3?start:-1;
        if (type==1) {
            endMinutes=(start+30)%1440;
            if (endMinutes<start && date.getYear()<9999) end=date.plusDays(1);
        }
        if (annual()) repeat=4;
        alarmTime=type==0?start:type<3?Math.max(0,start-15):540;
    }

    private CalendarEntry() {}
    String icon() { return "art/"+ICONS[type]+".png"; }
    boolean annual() { return type==3 || type==4; }
    String timeLabel() {
        return minutes<0?"":OrgTimePicker.clock(minutes)+(endMinutes<0?"":"-"+OrgTimePicker.clock(endMinutes));
    }
    void anchor() {
        month=date.getMonthValue();
        day=date.getDayOfMonth();
        days=1<<(date.getDayOfWeek().getValue()-1);
    }
    void move(LocalDate target) {
        long offset=ChronoUnit.DAYS.between(date,target);
        if (offset==0) return;
        end=end.plusDays(offset);
        alarmDate=alarmDate.plusDays(offset);
        if (until!=null) until=until.plusDays(offset);
        int selected=days;
        date=target;
        anchor();
        if (repeat==2) {
            // Shift every selected weekday with the first occurrence.
            int shift=(int)Math.floorMod(offset,7L);
            days=((selected<<shift)|(selected>>(7-shift)))&127;
        }
    }

    // DD comes before MM and YYYY. Keep the requested day while the keypad
    // advances through short months or a non-leap placeholder year.
    static LocalDate enteredDate(int year,int month,int day,boolean annual) {
        if (annual && month==2 && day==29)
            while (year<9999 && !Year.isLeap(year)) year++;
        YearMonth target=YearMonth.of(year,month);
        return target.atDay(Math.min(day,target.lengthOfMonth()));
    }

    private static boolean validDate(LocalDate value) {
        return value.getYear()>=1 && value.getYear()<=9999;
    }
    String error() {
        if (text.trim().isEmpty()) return "Enter text";
        if (!validDate(date) || !validDate(end) || !validDate(alarmDate)) return "Invalid date";
        if (end.isBefore(date) || (end.equals(date) && endMinutes>=0 && endMinutes<minutes))
            return "Check end time";
        if (repeat!=0 && (interval<1 || interval>(repeat==1?999:99))) return "Check interval";
        if (repeat==2 && days==0) return "Select days";
        if (repeat==4 && day>Month.of(month).maxLength()) return "Invalid date";
        if (until!=null && (!validDate(until) || until.isBefore(date))) return "Check repeat date";
        if (repeat!=0 && next(date)==null) return "Check repeat date";
        return null;
    }

    /** First series start on or after from. Skip nonexistent dates (e.g. 31 April). */
    LocalDate next(LocalDate from) {
        if (from.isBefore(date)) from=date;
        if (until!=null && from.isAfter(until) || from.getYear()>9999) return null;
        LocalDate result=null;
        if (repeat==0) result=from.equals(date)?date:null;
        else if (repeat==1) {
            long delta=ChronoUnit.DAYS.between(date,from);
            result=from.plusDays(Math.floorMod(-delta,(long)interval));
        } else if (repeat==2) {
            LocalDate monday=date.minusDays(date.getDayOfWeek().getValue()-1);
            long week=ChronoUnit.WEEKS.between(monday,from);
            long active=week+Math.floorMod(-week,(long)interval);
            for (int j=0;j<2 && result==null;j++) {
                LocalDate start=monday.plusWeeks(active+j*interval);
                for (int i=0;i<7;i++) if ((days&(1<<i))!=0 && !start.plusDays(i).isBefore(from)) {
                    result=start.plusDays(i);
                    break;
                }
            }
        } else {
            YearMonth start=YearMonth.from(date);
            YearMonth first=YearMonth.from(from);
            int step=repeat==4?12:interval;
            if (repeat==4) start=YearMonth.of(date.getYear(),month);
            long delta=ChronoUnit.MONTHS.between(start,first);
            YearMonth current=first.plusMonths(Math.floorMod(-delta,(long)step));
            // Gregorian month lengths repeat every 400 years.
            for (int i=0;i<4800 && current.getYear()<=9999;i++,current=current.plusMonths(step)) {
                if (day<=current.lengthOfMonth() && !current.atDay(day).isBefore(from)) {
                    result=current.atDay(day);
                    break;
                }
            }
        }
        return result==null || !validDate(result) || until!=null && result.isAfter(until)?null:result;
    }

    boolean includes(LocalDate target) {
        if (target.isBefore(date)) return false;
        LocalDate occurrence=next(target.minusDays(ChronoUnit.DAYS.between(date,end)));
        return occurrence!=null && !occurrence.isAfter(target);
    }

    LocalDateTime nextAlarm(LocalDateTime inclusive) {
        if (alarm==0) return null;
        long offset=ChronoUnit.DAYS.between(date,alarmDate);
        LocalDate first=inclusive.toLocalDate().minusDays(offset);
        LocalTime time=LocalTime.of(alarmTime/60,alarmTime%60);
        if (time.isBefore(inclusive.toLocalTime())) first=first.plusDays(1);
        LocalDate occurrence=next(first);
        return occurrence==null?null:occurrence.plusDays(offset).atTime(time);
    }

    JSONArray row() {
        return new JSONArray().put(text).put(minutes).put(type).put(extra).put(end.toString())
                .put(endMinutes).put(repeat).put(interval).put(days).put(month).put(day)
                .put(until==null?"":until.toString()).put(year).put(alarm).put(alarmDate.toString()).put(alarmTime);
    }

    static CalendarEntry decode(LocalDate date,JSONArray row) {
        CalendarEntry e=new CalendarEntry();
        e.date=date;
        e.text=row.optString(0);
        e.minutes=row.optInt(1,-1);
        e.type=row.optInt(2,0);
        if (e.type<0 || e.type>=TYPES.length || e.minutes< -1 || e.minutes>1439)
            throw new IllegalArgumentException("Invalid note");
        e.anchor();
        if (row.length()<=3) {
            e.end=e.alarmDate=date;
            e.alarmTime=e.minutes<0?540:e.minutes;
            return e;
        }
        if (row.length()!=COLUMNS) throw new IllegalArgumentException("Invalid calendar row");
        e.extra=row.optString(3);
        e.end=LocalDate.parse(row.optString(4));
        e.endMinutes=row.optInt(5);
        e.repeat=row.optInt(6);
        e.interval=row.optInt(7);
        e.days=row.optInt(8);
        e.month=row.optInt(9);
        e.day=row.optInt(10);
        if (!row.optString(11).isEmpty()) e.until=LocalDate.parse(row.optString(11));
        e.year=row.optInt(12);
        e.alarm=row.optInt(13);
        e.alarmDate=LocalDate.parse(row.optString(14));
        e.alarmTime=row.optInt(15);
        if (e.endMinutes< -1 || e.endMinutes>=1440 || e.repeat<0 || e.repeat>4 ||
                e.interval<1 || e.interval>999 || e.days<0 || e.days>127 ||
                e.month<1 || e.month>12 || e.day<1 || e.day>31 || e.year<0 || e.year>9999 ||
                e.alarm<0 || e.alarm>2 || e.alarmTime<0 || e.alarmTime>=1440 ||
                e.error()!=null || !row.toString().equals(e.row().toString()))
            throw new IllegalArgumentException("Invalid calendar data");
        return e;
    }

    CalendarEntry copy() { return decode(date,row()); }

    static List<CalendarEntry> all(SharedPreferences prefs) {
        List<CalendarEntry> items=new ArrayList<>();
        for (Map.Entry<String,?> p:prefs.getAll().entrySet()) {
            if (!p.getKey().startsWith(PREFIX) || !(p.getValue() instanceof String raw)) continue;
            try {
                LocalDate d=LocalDate.parse(p.getKey().substring(PREFIX.length()));
                JSONArray rows=new JSONArray(raw);
                for (int i=0;i<rows.length();i++) {
                    JSONArray r=rows.optJSONArray(i);
                    if (r==null) continue;
                    try {
                        CalendarEntry e=decode(d,r);
                        e.index=i;
                        e.original=r.toString();
                        items.add(e);
                    } catch (IllegalArgumentException | DateTimeException bad) { /* preserve malformed rows */ }
                }
            } catch (JSONException | DateTimeException bad) { /* keep other dates readable */ }
        }
        items.sort(Comparator.comparingInt((CalendarEntry e)->e.minutes)
                .thenComparing(e->e.date).thenComparingInt(e->-e.index));
        return items;
    }

    static List<CalendarEntry> on(SharedPreferences prefs,LocalDate day) {
        List<CalendarEntry> result=all(prefs);
        result.removeIf(e->!e.includes(day));
        return result;
    }

    static boolean removeRange(SharedPreferences prefs,List<CalendarEntry> items) {
        try {
            Map<String,JSONArray> dates=new HashMap<>();
            items.sort(Comparator.comparingInt((CalendarEntry e)->e.index).reversed());
            for (CalendarEntry item:items) {
                String key=PREFIX+item.date;
                JSONArray rows=dates.get(key);
                if (rows==null) {
                    rows=new JSONArray(prefs.getString(key,"[]"));
                    dates.put(key,rows);
                }
                if (!item.original.equals(rows.getJSONArray(item.index).toString())) return false;
                rows.remove(item.index);
            }
            SharedPreferences.Editor change=prefs.edit();
            dates.forEach((key,rows)->{
                if (rows.length()==0) change.remove(key);
                else change.putString(key,rows.toString());
            });
            change.apply();
            return true;
        } catch (JSONException | ClassCastException bad) { return false; }
    }

    // Apply a move across days in one preferences edit. Keep the identity held
    // by the detail panel and reject writes if that row has since changed.
    static boolean change(SharedPreferences prefs,CalendarEntry old,CalendarEntry value) {
        try {
            SharedPreferences.Editor changes=prefs.edit();
            JSONArray rows=null;
            if (old!=null) {
                String key=PREFIX+old.date;
                rows=new JSONArray(prefs.getString(key,"[]"));
                if (old.index<0 || !old.original.equals(rows.getJSONArray(old.index).toString())) return false;
                rows.remove(old.index);
                if (rows.length()==0) changes.remove(key);
                else changes.putString(key,rows.toString());
            }
            if (value!=null) {
                if (value.error()!=null) return false;
                String key=PREFIX+value.date;
                boolean same=old!=null && old.date.equals(value.date);
                if (!same) rows=new JSONArray(prefs.getString(key,"[]"));
                JSONArray data=value.row();
                value.index=same?old.index:rows.length();
                if (same) {
                    for (int i=rows.length();i>old.index;i--) rows.put(i,rows.get(i-1));
                    rows.put(old.index,data);
                } else rows.put(data);
                value.original=data.toString();
                changes.putString(key,rows.toString());
            }
            changes.apply();
            return true;
        } catch (JSONException | ClassCastException bad) { return false; }
    }
}
