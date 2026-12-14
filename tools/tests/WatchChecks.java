package org.retro.nokia;

/** Run with OrgElapsed and OrgWatchRun on a desktop JVM. */
public final class WatchChecks {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) {
        check(OrgWatchRun.time(0).equals("00:00:00.00"));
        check(OrgWatchRun.time(3599999).equals("00:59:59.99"));
        check(OrgWatchRun.time(3600000).equals("01:00:00.00"));
        check(OrgWatchRun.time(360000000).equals("100:00:00.00"));
        for (boolean lap : new boolean[]{false, true}) {
            OrgWatchRun run = new OrgWatchRun(lap);
            check(run.empty());
            run.clock.toggle(100);
            check(!run.empty());
            run.marks.add(run.clock.elapsed(5330));
            check(OrgWatchRun.time(run.markTime(0)).equals("00:00:05.23"));
            check(run.reading(6580) == (lap ? 1250 : 6480));
            run.clock.toggle(6600);
            check(OrgWatchRun.time(run.reading(8000)).equals("00:00:06.50"));
            run.clock.toggle(9000);
            run.marks.add(run.clock.elapsed(10000));
            check(run.markTime(1) == (lap ? 2270 : 7500));
            check(run.reading(10010) == (lap ? 10 : 7510));
        }
        check(new OrgWatchRun(true, 6500, 100, true).reading(400) == 6800);
        check(new OrgWatchRun(true, 6500, 100, false).reading(400) == 6500);
        System.out.println("Watch timing checks passed");
    }
}
