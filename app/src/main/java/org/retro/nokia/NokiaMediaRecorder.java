package org.retro.nokia;

import android.graphics.Canvas;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.SystemClock;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import static android.view.KeyEvent.*;

final class NokiaMediaRecorder extends NokiaMediaPanel {
    private final File directory;
    private File output;
    private MediaRecorder recorder;
    private boolean paused, started;
    private long since, elapsed;
    private int level;
    private String result;
    private final Runnable tick = new Runnable() {
        public void run() {
            if (closed || paused || recorder == null) return;
            try { level = recorder.getMaxAmplitude(); }
            catch (RuntimeException error) { finish(); return; }
            ui.refresh();
            media.main.postDelayed(this, 150);
        }
    };

    NokiaMediaRecorder(Media media, File directory) {
        super(media, "Voice recorder");
        this.directory = directory;
    }

    @SuppressWarnings("deprecation")
    void begin() {
        try {
            if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException();
            String stamp = new SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.ROOT).format(new Date());
            output = new File(directory, "Clip " + stamp + ".m4a");
            for (int i = 2; output.exists(); i++)
                output = new File(directory, "Clip " + stamp + " (" + i + ").m4a");
            recorder = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(ui.activity()) : new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioSamplingRate(44100);
            recorder.setAudioEncodingBitRate(96000);
            recorder.setOutputFile(output);
            recorder.setOnErrorListener((r, what, extra) -> { if (recorder == r) finish(); });
            recorder.prepare();
            recorder.start();
            started = true;
            since = SystemClock.elapsedRealtime();
            tick.run();
        } catch (IOException | RuntimeException error) {
            finish();
        }
    }

    private long duration() {
        return elapsed + (started && !paused ? SystemClock.elapsedRealtime() - since : 0);
    }

    private void finish() {
        media.main.removeCallbacks(tick);
        elapsed = duration();
        boolean saved = false;
        if (recorder != null) {
            try {
                if (started) {
                    recorder.stop();
                    saved = output.length() > 0;
                }
            } catch (RuntimeException ignored) {
                // Very short recordings may have no encoded samples.
            } finally {
                recorder.release();
                recorder = null;
            }
        }
        if (!saved && output != null) output.delete();
        result = saved ? "Saved to Recordings" : started ? "Clip not saved" : "Cannot record";
        started = false;
        level = 0;
        if (!closed) ui.refresh();
    }

    private void toggle() {
        if (!started) {
            ui.back();
            return;
        }
        try {
            if (paused) {
                recorder.resume();
                since = SystemClock.elapsedRealtime();
                paused = false;
                tick.run();
            } else {
                recorder.pause();
                elapsed = duration();
                paused = true;
                level = 0;
                media.main.removeCallbacks(tick);
                ui.refresh();
            }
        } catch (RuntimeException error) { finish(); }
    }

    public String[] keys() {
        return new String[]{started ? "Stop" : "", !started ? "OK" : paused ? "Resume" : "Pause", "Back"};
    }

    boolean handle(int key) {
        if (key == KEYCODE_DPAD_CENTER || key == KEYCODE_MEDIA_PLAY_PAUSE) toggle();
        else if (key == KEYCODE_SOFT_LEFT && started) finish();
        else return false;
        return true;
    }

    public void tap(int x, int y) { toggle(); }

    void render(Canvas c) {
        int x = w / 2, y = h / 2;
        paint.setColor(ICE);
        c.drawCircle(x, y - 58, 31, paint);
        if (!started) box(c, x - 12, y - 70, x + 12, y - 46, BLUE);
        else if (paused) {
            box(c, x - 12, y - 71, x - 4, y - 45, BLUE);
            box(c, x + 4, y - 71, x + 12, y - 45, BLUE);
        } else {
            paint.setColor(0xffcc201b);
            c.drawCircle(x, y - 58, 16, paint);
        }
        label(c, time(duration()), y + 7, 28, true, INK);
        if (started) {
            int bars = Math.round((float) Math.sqrt(level / 32767f) * 20);
            for (int i = 0; i < 20; i++) {
                int left = x - 99 + i * 10;
                int color = i >= bars ? LINE : i < 15 ? 0xff159452 : i < 18 ? 0xffe6aa15 : 0xffc72b12;
                box(c, left, y + 22, left + 8, y + 32, color);
            }
        }
        label(c, started ? paused ? "Paused" : "Recording" : result == null ? "Opening..." : result,
                y + 59, 16, true, BLUE);
        if (started || "Saved to Recordings".equals(result))
            label(c, output.getName(), y + 80, 13, false, INK);
    }

    void backgrounded() { if (started) finish(); }
    void release() { if (started) finish(); }
}
