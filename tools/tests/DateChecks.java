package org.retro.nokia;

import java.time.LocalDate;

public final class DateChecks {
    public static void main(String[] args) {
        LocalDate day=LocalDate.of(2008,3,1);
        check("Sat 01-03-2008",DisplaySettings.formatDate(day,"DD MM YYYY","-",true));
        check("01-03-2008",DisplaySettings.formatDate(day,"DD MM YYYY","-",false));
        check("Fri 02/29/2008",DisplaySettings.formatDate(day.minusDays(1),"MM DD YYYY","/",true));
        check("Sun 2008.03.02",DisplaySettings.formatDate(day.plusDays(1),"YYYY MM DD",".",true));
        check("Fri 01 01 2021",DisplaySettings.formatDate(LocalDate.of(2021,1,1),"DD MM YYYY"," ",true));
        System.out.println("Standby weekday, leap day, year boundary and numeric settings dates passed");
    }

    private static void check(String expected,String actual) {
        if (!expected.equals(actual)) throw new AssertionError(actual);
    }
}
