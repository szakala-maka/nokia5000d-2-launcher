package org.retro.nokia;

import android.Manifest;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.SystemClock;
import java.io.File;
import java.io.IOException;

import static android.view.KeyEvent.*;

final class NokiaMediaRecorder extends NokiaMediaPanel {
    private static final String MUSIC = "recorder.music";
    private static final int BLACK = 0xff000000;
    private final File directory;
    private final RecorderState state = new RecorderState();
    private RecorderFile output;
    private MediaRecorder recorder;
    private boolean resumed = true;
    private final Runnable tick = new Runnable() {
        public void run() {
            if (closed || !state.active() || state.paused()) return;
            long elapsed = state.duration(SystemClock.elapsedRealtime());
            if (elapsed >= RecorderState.LIMIT) {
                finish();
                return;
            }
            ui.refresh();
            media.main.postDelayed(this, 1000 - elapsed % 1000);
        }
    };

    NokiaMediaRecorder(Media media, File directory) {
        super(media, "Voice recorder");
        this.directory = directory;
    }

    void begin() { } // Opening the panel never opens the microphone.

    private void options() {
        ui.options(() -> {
            ui.item("Recordings list", () -> { ui.back(); media.recordings(); });
            ui.item("Recording quality", () -> {
                ui.back();
                ui.compact("Recording quality", () -> {
                    ui.item("Voice quality", () -> quality(false));
                    ui.item("Music quality", () -> quality(true));
                });
                if (ui instanceof Home home && ui.prefs().getBoolean(MUSIC, false))
                    home.page().selected = 1;
            });
        });
    }

    private void quality(boolean music) {
        ui.prefs().edit().putBoolean(MUSIC, music).apply();
        ui.back();
        ui.note(music ? "Music quality selected" : "Voice quality selected");
    }

    public String[] keys() {
        return new String[]{state.active() ? "" : "Options", "Select", "Back"};
    }

    boolean handle(int key) {
        if (key == KEYCODE_DPAD_LEFT || key == KEYCODE_DPAD_RIGHT) {
            state.move();
        } else if (key == KEYCODE_SOFT_LEFT && !state.active()) {
            state.cancelRequest();
            options();
        } else if (key == KEYCODE_DPAD_CENTER) {
            switch (state.selection()) {
                case RECORD -> {
                    int id = state.requestPermission();
                    ui.permit(Manifest.permission.RECORD_AUDIO, () -> {
                        state.grant(id);
                        startIfGranted();
                    });
                }
                case PAUSE, RESUME -> togglePause();
                case STOP -> finish();
                case NONE -> { } // The grey Stop can receive focus while idle.
            }
        } else return false;
        return true;
    }

    // Android may deliver the permission result before the activity resumes.
    private void startIfGranted() {
        if (closed || !resumed || !state.takeGrant()) return;
        if (ui instanceof Home home && (home.page() == null || home.page().panel != this)) return;
        if (ui.activity().isFinishing() || ui.activity().isDestroyed()) return;
        record();
    }

    @SuppressWarnings("deprecation")
    private void record() {
        try {
            boolean music = ui.prefs().getBoolean(MUSIC, false);
            output = new RecorderFile(directory);
            recorder = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(ui.activity()) : new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioSamplingRate(music ? 44100 : 16000);
            recorder.setAudioEncodingBitRate(music ? 96000 : 32000);
            recorder.setOutputFile(output.part);
            recorder.setOnErrorListener((r, what, extra) -> { if (recorder == r) finish(); });
            recorder.prepare();
            recorder.start();
            state.start(SystemClock.elapsedRealtime());
            tick.run();
        } catch (IOException | RuntimeException error) {
            finish();
        }
    }

    private void togglePause() {
        try {
            if (state.paused()) recorder.resume();
            else recorder.pause();
            state.togglePause(SystemClock.elapsedRealtime());
            if (state.paused()) {
                media.main.removeCallbacks(tick);
                ui.refresh();
            } else tick.run();
        } catch (RuntimeException error) { finish(); }
    }

    private void finish() {
        media.main.removeCallbacks(tick);
        boolean saved = false;
        try {
            if (state.active()) {
                recorder.stop();
                output.save();
                saved = true;
            }
        } catch (IOException | RuntimeException ignored) {
            // A very short clip may have no encoded samples.
        } finally {
            if (recorder != null) {
                try { recorder.release(); } catch (RuntimeException ignored) { }
                recorder = null;
            }
            if (!saved && output != null) output.part.delete();
            output = null;
        }
        String result = saved ? "Saved to Recordings" : state.active() ? "Clip not saved" : "Cannot record";
        state.reset();
        if (!closed) {
            ui.refresh();
            ui.note(result);
        }
    }

    void render(Canvas c) {
        // At 240x320 the content starts at y=46 and the recorder at y=72.
        int top = (h - 180) / 2 - 8;
        box(c, 2, top, 238, top + 180, 0xffdedfdf);
        String title = state.active() ? output.target.getName() : "Record";
        ui.lcd(c, title, MenuType.ROW, 10, top + 28, 220, BLACK, Paint.Align.LEFT);
        ui.lcd(c, state.timer(SystemClock.elapsedRealtime()), MenuType.DETAIL,
                15, top + 62, 210, BLACK, Paint.Align.LEFT);
        if (state.paused())
            ui.lcd(c, "Paused", MenuType.DETAIL, 15, top + 94, 210, BLACK, Paint.Align.LEFT);
        button(c, state.active() && !state.paused() ? "pause" : "record", 75, top + 136, !state.stopSelected());
        button(c, state.active() ? "stop" : "disabled", 120, top + 136, state.stopSelected());
    }

    private void button(Canvas c, String name, int x, int y, boolean focus) {
        ui.art(c, "recorder/" + name + (focus ? "-focus.png" : ".png"), x, y, 45, 35);
    }

    public void onActivityPaused(Activity a) {
        if (a != ui.activity() || closed) return;
        resumed = false;
        if (state.active()) finish();
    }

    public void onActivityResumed(Activity a) {
        if (a != ui.activity() || closed) return;
        resumed = true;
        startIfGranted();
    }

    void backgrounded() {
        resumed = false;
        state.cancelRequest();
        if (state.active()) finish();
    }

    void release() { backgrounded(); }
}
