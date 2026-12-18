package org.retro.nokia;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.retro.nokia.CalendarAlerts.Plan;

/** Java 17 with the app classes and Android SDK stubs. No device or live alarms required. */
public final class CalendarAlertChecks {
    private static final ZoneId UTC=ZoneId.of("UTC");

    private static long at(String time) {
        return Instant.parse(time).toEpochMilli();
    }

    private static CalendarEntry once(String text,int mode,String when) {
        LocalDateTime time=LocalDateTime.parse(when);
        CalendarEntry e=new CalendarEntry(time.toLocalDate(),0,time.getHour());
        e.text=text;
        e.alarm=mode;
        e.alarmTime=time.getHour()*60+time.getMinute();
        return e;
    }

    private static CalendarEntry daily(String text,int mode,int hour,int minute) {
        CalendarEntry e=once(text,mode,"2026-01-01T00:00");
        e.repeat=1;
        e.alarmTime=hour*60+minute;
        return e;
    }

    private static void check(boolean ok,String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        long ten=at("2026-03-19T10:00:00Z"), late=at("2026-03-19T10:25:00Z");
        Plan fresh=new Plan(ten,UTC,0);
        fresh.add(once("old",1,"2026-03-19T09:00"));
        fresh.add(once("off",0,"2026-03-19T10:01"));
        CalendarEntry ended=daily("ended",2,10,1);
        ended.until=ended.date;
        fresh.add(ended);
        fresh.add(daily("later",1,12,0));
        fresh.add(once("first",2,"2026-03-19T10:05"));
        check(fresh.next==ten+300_000 && fresh.tone.isEmpty() && fresh.silent.isEmpty(),"fresh save");

        Plan due=new Plan(late,UTC,ten);
        due.add(once("before",1,"2026-03-19T09:59"));
        due.add(daily("meeting",1,10,0));
        due.add(once("second",1,"2026-03-19T10:00"));
        due.add(once("quiet",2,"2026-03-19T10:02"));
        due.add(once("now",2,"2026-03-19T10:25"));
        check(due.tone.equals(List.of("meeting","second")) && due.silent.equals(List.of("quiet","now")),
                "delayed window, boundaries and overlaps");
        check(due.next==at("2026-03-20T10:00:00Z"),"recurrence after delivery");

        Plan replay=new Plan(late,UTC,due.next);
        replay.add(daily("meeting",1,10,0));
        check(replay.tone.isEmpty() && replay.next==due.next,"stale broadcast");
        Plan deleted=new Plan(late,UTC,ten);
        deleted.add(daily("disabled",0,10,0));
        check(deleted.next==0 && deleted.tone.isEmpty(),"cancel last alarm");
        Plan expired=new Plan(late,UTC,ten-86_400_000);
        expired.add(once("yesterday",1,"2026-03-18T10:00"));
        expired.add(daily("today",2,10,0));
        check(expired.tone.isEmpty() && expired.silent.equals(List.of("today")),"bounded catch-up");

        Plan midnight=new Plan(at("2026-03-20T00:05:00Z"),UTC,at("2026-03-19T23:55:00Z"));
        CalendarEntry early=once("advance reminder",1,"2026-03-20T00:10");
        early.alarmDate=early.date.minusDays(1);
        early.alarmTime=23*60+55;
        early.repeat=1;
        midnight.add(early);
        check(midnight.tone.equals(List.of("advance reminder")) && midnight.next==at("2026-03-20T23:55:00Z"),
                "advance alarm delivered across midnight");

        ZoneId zone=ZoneId.of("Europe/Bucharest");
        Plan travel=new Plan(ten,zone,0);
        travel.add(daily("wall time",1,12,30));
        check(travel.next==at("2026-03-19T10:30:00Z"),"zone change");
        long spring=at("2026-03-29T01:30:00Z");
        Plan gap=new Plan(spring+1,zone,spring);
        gap.add(daily("gap",1,3,30));
        check(gap.tone.equals(List.of("gap")) && gap.next==at("2026-03-30T00:30:00Z"),"spring gap");
        long fall=at("2026-10-25T00:30:00Z");
        Plan overlap=new Plan(fall+3_600_000,zone,fall);
        overlap.add(daily("repeat hour",1,3,30));
        check(overlap.tone.equals(List.of("repeat hour")) && overlap.next==at("2026-10-26T01:30:00Z"),
                "fall overlap fires once");
        System.out.println("Calendar alert scheduling, catch-up, recurrence, cancellation and DST passed");
    }
}
