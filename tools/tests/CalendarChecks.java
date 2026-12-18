package org.retro.nokia;

import android.content.SharedPreferences;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.time.*;
import java.util.*;
import org.json.JSONArray;

public final class CalendarChecks {
    private static void check(boolean value,String what) {
        if (!value) throw new AssertionError(what);
    }
    private static LocalDate d(String date) { return LocalDate.parse(date); }
    private static final Map<String,String> values=new HashMap<>();
    private static SharedPreferences memory() {
        ClassLoader loader=CalendarChecks.class.getClassLoader();
        SharedPreferences.Editor editor=(SharedPreferences.Editor)Proxy.newProxyInstance(loader,
                new Class[]{SharedPreferences.Editor.class},(p,m,a)->{
            switch(m.getName()) {
                case "putString" -> values.put((String)a[0],(String)a[1]);
                case "remove" -> values.remove(a[0]);
                case "apply" -> {return null;}
                default -> throw new AssertionError(m);
            }
            return p;
        });
        return (SharedPreferences)Proxy.newProxyInstance(loader,new Class[]{SharedPreferences.class},
                (p,m,a)->switch(m.getName()) {
                    case "getAll" -> new HashMap<>(values);
                    case "getString" -> values.getOrDefault(a[0],(String)a[1]);
                    case "edit" -> editor;
                    default -> throw new AssertionError(m);
                });
    }

    public static void main(String[] args) throws Exception {
        LocalDate sat=d("2008-03-01");
        CalendarEntry e=new CalendarEntry(sat,1,9);
        e.text="Ada"; e.extra="Map";
        check(e.timeLabel().equals("09:00-09:30") && e.alarmTime==525,"future meeting");
        e.repeat=2; e.days=33; e.until=d("2008-03-10");
        for (int i=0;i<60;i++) check(e.includes(sat.plusDays(i))==(i==0 || i==2 || i==7 || i==9),"week "+i);
        CalendarEntry shifted=e.copy();
        shifted.move(sat.plusDays(2));
        check(shifted.days==5 && shifted.includes(sat.plusDays(4)) &&
                shifted.until.equals(d("2008-03-12")),"shift two weekdays");
        shifted.move(sat);
        check(shifted.days==33 && shifted.until.equals(e.until),"reverse move");
        check(CalendarEntry.enteredDate(2025,2,29,false).equals(d("2025-02-28")) &&
                CalendarEntry.enteredDate(2024,2,29,false).equals(d("2024-02-29")) &&
                CalendarEntry.enteredDate(2025,2,29,true).equals(d("2028-02-29")),"date segments");
        e.interval=2; e.until=null;
        check(e.next(sat.plusDays(1)).equals(sat.plusDays(9)),"two weeks");
        e.alarmDate=sat.minusDays(1);
        check(e.nextAlarm(sat.atStartOfDay()).equals(sat.plusDays(8).atTime(8,45)),"prior day");
        e.alarm=0;
        check(e.nextAlarm(sat.atStartOfDay())==null,"alarm off");
        e.move(d("2024-01-31")); e.repeat=3; e.interval=1;
        check(e.next(d("2024-02-01")).equals(d("2024-03-31")),"skip February");
        e.repeat=4; e.month=2; e.day=29;
        check(e.next(d("2097-01-01")).equals(d("2104-02-29")),"century");
        e.repeat=1; e.interval=4; e.end=e.date.plusDays(2);
        check(e.includes(e.date.plusDays(2)) && !e.includes(e.date.plusDays(3)) &&
                e.includes(e.date.plusDays(5)),"multi-day span");
        for (int i=0;i<6;i++) {
            CalendarEntry x=new CalendarEntry(d("2024-02-29"),i,-1);
            x.text="a"; x.extra="b";
            check(x.copy().row().toString().equals(x.row().toString()),"round trip "+i);
            if (i==3 || i==4) check(x.next(d("2025-01-01")).equals(d("2028-02-29")),"leap birthday");
        }
        SharedPreferences prefs=memory();
        values.put("org.day.2008-03-01","[[\"old\",-1],[\"typed\",540,2]]");
        List<CalendarEntry> old=CalendarEntry.on(prefs,sat);
        check(old.size()==2 && old.get(0).alarm==0 && old.get(1).type==2,"legacy data");
        check(CalendarEntry.change(prefs,null,e),"insert");
        CalendarEntry stale=e;
        CalendarEntry moved=e.copy();
        moved.move(sat);
        check(CalendarEntry.change(prefs,e,moved) && !values.containsKey("org.day.2024-01-31"),"move");
        check(!CalendarEntry.change(prefs,stale,null),"stale delete");
        CalendarEntry other=moved.copy();
        other.extra="Elsewhere";
        check(CalendarEntry.change(prefs,null,other),"distinct location");
        byte[] file=OrganiserTransfer.encode(values,true,false);
        var plan=OrganiserTransfer.prepare(new ByteArrayInputStream(file),Map.of(),true,false);
        check(plan.count==4 && plan.after.equals(values),"portable calendar");
        check(OrganiserTransfer.prepare(new ByteArrayInputStream(file),values,true,false).count==0,"dedup");
        JSONArray invalid=new JSONArray(new String(file,java.nio.charset.StandardCharsets.UTF_8));
        invalid.getJSONArray(3).put(8,0);
        try {
            OrganiserTransfer.prepare(new ByteArrayInputStream(invalid.toString().getBytes()),Map.of(),true,false);
            throw new AssertionError("zero interval accepted");
        } catch (IOException expected) {}
        check(CalendarEntry.removeRange(prefs,old),"range");
        check(CalendarEntry.all(prefs).size()==2,"unrelated preserved");
        System.out.println("Calendar series, dates, alarms, legacy migration, changes and transfer passed");
    }
}
