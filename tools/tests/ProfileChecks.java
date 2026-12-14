package org.retro.nokia;

import java.time.ZonedDateTime;

/** Minute-resolution profile expiry in the handset's current time zone. */
public final class ProfileChecks {
    private static void verify(String start,int hour,int minute,String expected) {
        long result=Profiles.expiry(ZonedDateTime.parse(start),hour*60+minute);
        if (result!=ZonedDateTime.parse(expected).toInstant().toEpochMilli())
            throw new AssertionError(start+" -> "+result);
    }

    public static void main(String[] args) {
        verify("2026-01-01T10:00:51Z",10,1,"2026-01-01T10:01Z");
        verify("2026-01-01T10:00:51Z",10,0,"2026-01-02T10:00Z");
        verify("2026-12-31T23:59:51+02:00",0,0,"2027-01-01T00:00+02:00");
        verify("2026-03-28T22:00:00+02:00[Europe/Bucharest]",8,30,"2026-03-29T08:30+03:00");
        verify("2026-10-24T22:00:00+03:00[Europe/Bucharest]",8,30,"2026-10-25T08:30+02:00");
        System.out.println("Profile expiry checks passed");
    }
}
