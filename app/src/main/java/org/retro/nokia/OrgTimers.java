package org.retro.nokia;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.AlarmClock;
import android.provider.Settings;
import java.util.Locale;
import org.json.JSONArray;
import static android.view.KeyEvent.*;

final class OrgTimers {
    private static final String TIMER = "org.timer", WATCH = "org.watch";
    private static final String DURATION = TIMER + ".duration", SPLITS = WATCH + ".splits";
    private final Ui ui;
    private final SharedPreferences prefs;
    private final int boot;
    private final OrgElapsed timer, watch;
    private int seconds;
    private JSONArray splits;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable expiry = this::checkTimer;
    private ToneGenerator tone;

    OrgTimers(Ui ui) {
        this.ui = ui;
        prefs = ui.prefs();
        boot = Settings.Global.getInt(ui.activity().getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        timer = restore(TIMER);
        watch = restore(WATCH);
        seconds = prefs.getInt(DURATION, 60);
        splits = Organiser.read(prefs, SPLITS);
        if (timer.running()) handler.post(expiry);
    }

    private OrgElapsed restore(String key) {
        long start = prefs.getLong(key + ".start", -1);
        boolean valid = boot >= 0 && prefs.getInt(key + ".boot", -1) == boot
                && start <= SystemClock.elapsedRealtime();
        return new OrgElapsed(prefs.getLong(key, 0), start, valid);
    }

    private void save(OrgElapsed clock) {
        long now = SystemClock.elapsedRealtime();
        String key = clock == timer ? TIMER : WATCH;
        SharedPreferences.Editor change = prefs.edit().putInt(key + ".boot", boot)
                .putLong(key, clock.elapsed(now)).putLong(key + ".start", clock.running() ? now : -1);
        if (clock == timer) change.putInt(DURATION, seconds);
        else change.putString(SPLITS, splits.toString());
        change.apply();
    }

    void countdown() { ui.panel(new Face(true)); }
    void stopwatch() { ui.panel(new Face(false)); }

    private long remaining() { return seconds * 1000L - timer.elapsed(SystemClock.elapsedRealtime()); }

    private void checkTimer() {
        handler.removeCallbacks(expiry);
        if (!timer.running()) return;
        long left = remaining();
        if (left > 0) {
            handler.postDelayed(expiry, left);
            return;
        }
        timer.toggle(SystemClock.elapsedRealtime());
        save(timer);
        ui.refresh();
        ui.note("Countdown finished");
        // Don't sound an old alert after the process is restarted much later.
        if (left < -60000) return;
        try {
            releaseTone();
            tone = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80);
            tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1500);
            handler.postDelayed(this::releaseTone, 1700);
        } catch (RuntimeException unavailable) {
            releaseTone();
        }
    }

    private void releaseTone() {
        if (tone != null) tone.release();
        tone = null;
    }

    void close() {
        handler.removeCallbacksAndMessages(null);
        releaseTone();
        save(timer);
        save(watch);
    }

    private static String time(long millis) {
        return OrgTimePicker.duration(millis / 1000) + String.format(Locale.ROOT, ".%02d", millis / 10 % 100);
    }

    private final class Face extends OrgPanel {
        private final boolean down;
        private final OrgElapsed clock;
        private final Runnable tick;
        private int offset;

        Face(boolean down) {
            super(OrgTimers.this.ui, down ? "Countdown timer" : "Stopwatch");
            this.down = down;
            clock = down ? timer : watch;
            tick = ui::refresh;
        }

        public void close() { handler.removeCallbacks(tick); }

        private boolean finished() { return down && remaining() <= 0; }

        private String action() {
            if (finished()) return "Restart";
            if (clock.running()) return "Stop";
            return clock.elapsed(SystemClock.elapsedRealtime()) == 0 ? "Start" : "Continue";
        }

        private String secondary() {
            if (clock.running()) return down ? "Reset" : "Lap";
            return down && clock.elapsed(SystemClock.elapsedRealtime()) == 0 ? "Set time" : "Reset";
        }

        public String[] keys() { return new String[]{down ? "Options" : secondary(), action(), "Back"}; }

        void render(Canvas c) {
            long elapsed = clock.elapsed(SystemClock.elapsedRealtime());
            String status = finished() ? "Time is up" : clock.running() ? "Running"
                    : elapsed == 0 ? "Ready" : "Stopped";
            String number = down ? OrgTimePicker.duration(Math.max(0, remaining() + 999) / 1000) : time(elapsed);
            box(c, 0, 0, w, 82, ICE);
            center(c, status, w / 2, 18, 15, true, BLUE);
            center(c, number, w / 2, 52, fit(number, 33, w - 12, true), true, INK);
            int controls = h - 43;
            if (down) {
                box(c, 10, 86, w - 10, 96, LINE);
                float fraction = (float) Math.max(0, remaining()) / (seconds * 1000L);
                box(c, 10, 86, 10 + (w - 20) * fraction, 96, BLUE);
                center(c, "Duration  " + OrgTimePicker.duration(seconds), w / 2, 121, 16, true, INK);
                center(c, "Keep launcher open for alert", w / 2, 151, 14, false, MUTED);
                if (!clock.running()) center(c, "Options for Clock timer", w / 2, 172, 14, false, MUTED);
            } else if (splits.length() == 0) {
                center(c, "No laps", w / 2, (82 + controls) / 2, 16, false, MUTED);
            } else {
                for (int i = splits.length() - 1 - offset, y = 96; i >= 0 && y + 11 < controls; i--, y += 24) {
                    long lap = splits.optLong(i) - (i == 0 ? 0 : splits.optLong(i - 1));
                    ui.text(c, "Lap " + (i + 1), 9, y + 5, 15, true, BLUE);
                    String value = time(lap);
                    ui.text(c, value, w - 9 - ui.width(value, 16, true), y + 5, 16, true, INK);
                    box(c, 8, y + 11, w - 8, y + 12, LINE);
                }
            }
            box(c, 4, controls, w / 2 - 2, h - 4, BLUE);
            box(c, w / 2 + 2, controls, w - 4, h - 4, ICE);
            center(c, action(), w / 4, controls + 19, 17, true, WHITE);
            center(c, secondary(), 3 * w / 4, controls + 19, 17, true, BLUE);
            handler.removeCallbacks(tick);
            if (clock.running()) {
                if (finished()) handler.post(expiry);
                else handler.postDelayed(tick, down ? 200 : 50);
            }
        }

        private void toggle() {
            if (finished()) clock.reset();
            clock.toggle(SystemClock.elapsedRealtime());
            save(clock);
            if (down) checkTimer();
            ui.refresh();
        }

        private void reset() {
            clock.reset();
            if (down) handler.removeCallbacks(expiry);
            else { splits = new JSONArray(); offset = 0; }
            save(clock);
            ui.refresh();
        }

        private void setTime() {
            ui.panel(new OrgTimePicker(ui, "Countdown time", seconds, true, value -> {
                seconds = value;
                reset();
            }));
        }

        private void secondAction() {
            if (!down && watch.running()) {
                if (splits.length() >= 999) { ui.note("Lap list full"); return; }
                splits.put(watch.elapsed(SystemClock.elapsedRealtime()));
                offset = 0;
                save(watch);
                ui.refresh();
            } else if (down && !timer.running() && timer.elapsed(SystemClock.elapsedRealtime()) == 0) {
                setTime();
            } else if (clock.running() || clock.elapsed(SystemClock.elapsedRealtime()) > 0) {
                ui.confirm(down ? "Reset timer?" : "Reset stopwatch?", this::reset);
            }
        }

        private void options() {
            ui.menu("Timer options", () -> {
                if (!timer.running()) {
                    ui.item("Set time", () -> { ui.back(); setTime(); });
                    if (seconds <= 86400) ui.item("Start in Clock", OrgTimePicker.duration(seconds), () ->
                            ui.launch(new Intent(AlarmClock.ACTION_SET_TIMER)
                                    .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                                    .putExtra(AlarmClock.EXTRA_SKIP_UI, false)));
                }
                ui.item("Reset timer", () -> { ui.back(); reset(); });
            });
        }

        public boolean key(int k) {
            if (exit(k)) ui.back();
            else if (accept(k) || k == KEYCODE_SPACE) toggle();
            else if (down && k == KEYCODE_SOFT_LEFT) options();
            else if (k == KEYCODE_SOFT_LEFT || k == KEYCODE_DPAD_RIGHT) secondAction();
            else if (!down && (k == KEYCODE_DPAD_UP || k == KEYCODE_DPAD_DOWN)) {
                offset = Math.max(0, Math.min(splits.length() - 1, offset + (k == KEYCODE_DPAD_UP ? 1 : -1)));
                ui.refresh();
            } else return false;
            return true;
        }

        public void tap(int x, int y) {
            if (y >= h - 43) {
                if (x < w / 2) toggle();
                else secondAction();
            } else if (down && !timer.running()) setTime();
            else if (!down && splits.length() > 0) key(y < h / 2 ? KEYCODE_DPAD_UP : KEYCODE_DPAD_DOWN);
        }
    }
}
