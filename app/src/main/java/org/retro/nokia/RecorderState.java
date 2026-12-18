package org.retro.nokia;

import java.util.Locale;

/** Transport, permission request lifetime and unpaused running time. */
final class RecorderState {
    static final int LIMIT = 60 * 60 * 1000;
    enum Action { RECORD, NONE, STOP, PAUSE, RESUME }

    private boolean stop, active, paused;
    private long since, elapsed;
    private int request;
    private boolean granted;

    boolean active() { return active; }
    boolean paused() { return paused; }
    boolean stopSelected() { return stop; }

    Action selection() {
        if (stop) return active ? Action.STOP : Action.NONE;
        if (!active) return Action.RECORD;
        return paused ? Action.RESUME : Action.PAUSE;
    }

    void move() {
        cancelRequest();
        stop = !stop;
    }

    int requestPermission() {
        cancelRequest();
        return request;
    }

    void cancelRequest() {
        granted = false;
        request++;
    }

    void grant(int id) {
        if (id == request && selection() == Action.RECORD) granted = true;
    }

    boolean takeGrant() {
        if (!granted) return false;
        cancelRequest();
        return true;
    }

    void start(long now) {
        active = stop = true;
        since = now;
    }

    long duration(long now) {
        return elapsed + (active && !paused ? now - since : 0);
    }

    void togglePause(long now) {
        elapsed = duration(now);
        since = now;
        paused = !paused;
    }

    void reset() {
        cancelRequest();
        active = paused = stop = false;
        elapsed = 0;
    }

    String timer(long now) {
        long seconds = Math.min(LIMIT, duration(now)) / 1000;
        return String.format(Locale.ROOT, "%02d:%02d:%02d/ 01:00:00",
                seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}
