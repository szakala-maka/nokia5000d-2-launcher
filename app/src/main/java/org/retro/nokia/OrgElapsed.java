package org.retro.nokia;

/** Elapsed durations are in milliseconds. Timestamps refer to the current boot only. */
final class OrgElapsed {
    private long accumulated;
    private long started;

    OrgElapsed(long elapsed, long start, boolean sameBoot) {
        accumulated = elapsed;
        started = sameBoot ? start : -1;
    }

    boolean running() { return started >= 0; }

    long elapsed(long now) { return accumulated + (running() ? now - started : 0); }

    void toggle(long now) {
        accumulated = elapsed(now);
        started = running() ? -1 : now;
    }

    void reset() {
        started = -1;
        accumulated = 0;
    }
}
