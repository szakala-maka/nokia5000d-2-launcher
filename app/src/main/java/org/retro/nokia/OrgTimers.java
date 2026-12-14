package org.retro.nokia;

import android.content.Intent;
import android.content.SharedPreferences;
import android.text.InputType;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.AlarmClock;
import android.provider.Settings;

final class OrgTimers {
    private static final String TIMER = "org.timer", DURATION = TIMER + ".duration";
    private final Ui ui;
    private final SharedPreferences prefs;
    private final int boot;
    private final OrgElapsed timer;
    private int seconds;
    private String note;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable expiry = this::checkTimer;
    private ToneGenerator tone;

    OrgTimers(Ui ui) {
        this.ui = ui;
        prefs = ui.prefs();
        boot = Settings.Global.getInt(ui.activity().getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        timer = restore(TIMER);
        seconds = prefs.getInt(DURATION, 0);
        note=prefs.getString(TIMER+".note","");
        if (timer.running()) handler.post(expiry);
    }

    private OrgElapsed restore(String key) {
        long start = prefs.getLong(key + ".start", -1);
        boolean valid = boot >= 0 && prefs.getInt(key + ".boot", -1) == boot
                && start <= SystemClock.elapsedRealtime();
        return new OrgElapsed(prefs.getLong(key, 0), start, valid);
    }

    private void save() {
        long now=SystemClock.elapsedRealtime();
        prefs.edit().putInt(TIMER+".boot",boot).putLong(TIMER,timer.elapsed(now))
                .putLong(TIMER+".start",timer.running()?now:-1).putInt(DURATION,seconds)
                .putString(TIMER+".note",note).apply();
    }

    String status() {
        return timer.running()?OrgTimePicker.duration(Math.max(0,remaining()+999)/1000):"Off";
    }

    void countdown() {
        if (!timer.running()) { set(false); return; }
        ui.compact("Countdown timer",()->{
            ui.item("Change time",()->{ui.back();set(true);});
            ui.item("Stop timer",()->{
                timer.reset();
                handler.removeCallbacks(expiry);
                save();
                ui.back();
            });
        });
    }

    private void set(boolean changing) {
        ui.panel(new OrgTimePicker(ui,"Set timer:",seconds,true,value->{
            if (changing && timer.running()) start(value,note);
            else ui.edit("Countdown timer","",InputType.TYPE_CLASS_TEXT,text->start(value,text));
        },value->ui.launch(new Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH,value).putExtra(AlarmClock.EXTRA_SKIP_UI,false))));
    }

    private void start(int value,String text) {
        seconds=value;
        note=text.trim();
        timer.reset();
        timer.toggle(SystemClock.elapsedRealtime());
        save();
        checkTimer();
    }

    private long remaining() { return seconds * 1000L - timer.elapsed(SystemClock.elapsedRealtime()); }

    private void checkTimer() {
        handler.removeCallbacks(expiry);
        if (!timer.running()) return;
        long left = remaining();
        if (left > 0) {
            ui.refreshMenu("Organiser");
            handler.postDelayed(expiry, Math.min(1000,left));
            return;
        }
        timer.toggle(SystemClock.elapsedRealtime());
        save();
        ui.refresh();
        ui.note(note.isEmpty()?"Countdown finished":note);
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
        save();
    }
}
