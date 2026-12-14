package org.retro.nokia;

import java.util.ArrayList;

/** Marks stay cumulative, including those from the original OrgTimers lap list. */
final class OrgWatchRun {
    final boolean lap;
    final OrgElapsed clock;
    final ArrayList<Long> marks = new ArrayList<>();

    OrgWatchRun(boolean lap, long elapsed, long start, boolean sameBoot) {
        this.lap = lap;
        clock = new OrgElapsed(elapsed, start, sameBoot);
    }

    OrgWatchRun(boolean lap) {
        this(lap, 0, -1, false);
    }

    boolean empty() {
        return !clock.running() && clock.elapsed(0) == 0 && marks.isEmpty();
    }

    long reading(long now) {
        long total = clock.elapsed(now);
        return lap && clock.running() && !marks.isEmpty() ? total - marks.get(marks.size() - 1) : total;
    }

    long markTime(int index) {
        return marks.get(index) - (lap && index > 0 ? marks.get(index - 1) : 0);
    }

    static String time(long millis) {
        long seconds = millis / 1000;
        return digits(seconds / 3600) + ":" + digits(seconds / 60 % 60) + ":"
                + digits(seconds % 60) + "." + digits(millis / 10 % 100);
    }

    private static String digits(long value) {
        return value < 10 ? "0" + value : Long.toString(value);
    }
}
