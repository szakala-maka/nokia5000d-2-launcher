package org.retro.nokia;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.AssetFileDescriptor;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Path;
import android.graphics.Shader;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;

import static android.view.KeyEvent.*;

final class NokiaMediaPlayer extends NokiaMediaPanel {
    private final List<Media.Entry> queue;
    private final AudioManager audio;
    private final AudioAttributes attributes = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    private final AudioFocusRequest focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes).setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(change -> { if (change < 0) pause(); }).build();
    private final BroadcastReceiver unplugged = new BroadcastReceiver() {
        public void onReceive(Context context, Intent intent) { pause(); }
    };

    private MediaPlayer player;
    private int index, duration, position, repeat;
    private boolean playing, autoplay, loading, finished, focused;
    private volatile int request;
    private final Runnable tick = new Runnable() {
        public void run() {
            if (closed || !playing || player == null) return;
            try { position = player.getCurrentPosition(); }
            catch (IllegalStateException error) { failed(); return; }
            ui.refresh();
            media.main.postDelayed(this, 300);
        }
    };

    NokiaMediaPlayer(Media media, List<Media.Entry> queue, int index) {
        super(media, "Music player");
        this.queue = queue;
        this.index = index;
        audio = ui.activity().getSystemService(AudioManager.class);
    }

    void begin() {
        IntentFilter filter = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if (Build.VERSION.SDK_INT >= 33)
            ui.activity().registerReceiver(unplugged, filter, Context.RECEIVER_NOT_EXPORTED);
        else ui.activity().registerReceiver(unplugged, filter);
        load(index);
    }

    private void source(MediaPlayer mp, Media.Entry entry) throws IOException {
        String asset = entry.asset();
        if (asset == null) {
            mp.setDataSource(ui.activity(), entry.uri);
            return;
        }
        try (AssetFileDescriptor fd = ui.activity().getAssets().openFd(asset)) {
            mp.setDataSource(fd);
        } catch (IOException compressed) {
            // Some packagers compress MIDI files, so openFd cannot expose a seekable descriptor.
            File tmp = File.createTempFile("tone", ".tmp", ui.activity().getCacheDir());
            try (InputStream input = ui.activity().getAssets().open(asset)) {
                Files.copy(input, tmp.toPath(), StandardCopyOption.REPLACE_EXISTING);
                mp.setDataSource(tmp.getPath());
            } finally { tmp.delete(); }
        }
    }

    private void load(int next) {
        reset();
        index = Math.floorMod(next, queue.size());
        Media.Entry entry = queue.get(index);
        int token = ++request;
        autoplay = loading = true;
        finished = false;
        position = duration = 0;
        ui.refresh();
        media.background(() -> {
            if (closed || token != request) return;
            MediaPlayer mp;
            try { mp = new MediaPlayer(); }
            catch (RuntimeException error) {
                media.main.post(() -> { if (!closed && token == request) failed(); });
                return;
            }
            try {
                mp.setAudioAttributes(attributes);
                source(mp, entry);
                if (closed || token != request) { mp.release(); return; }
                mp.prepare();
            } catch (IOException | RuntimeException error) {
                mp.release();
                media.main.post(() -> { if (!closed && token == request) failed(); });
                return;
            }
            media.main.post(() -> {
                if (closed || token != request) { mp.release(); return; }
                player = mp;
                loading = false;
                mp.setOnErrorListener((p, what, extra) -> {
                    if (p == player) failed();
                    return true;
                });
                mp.setOnCompletionListener(p -> {
                    if (p != player || !playing) return;
                    // A preview of one ringtone or voice memo stops at its end.
                    boolean song = "content".equals(entry.uri.getScheme());
                    if (repeat == 1 || (song && index + 1 < queue.size())) load(index + 1);
                    else {
                        playing = false;
                        finished = true;
                        position = duration;
                        pause();
                    }
                });
                duration = Math.max(0, mp.getDuration());
                mp.setLooping(repeat == 2);
                if (autoplay) play();
                else ui.refresh();
            });
        });
    }

    private void play() {
        if (player == null) return;
        try {
            if (!focused) focused = audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
            if (!focused) {
                ui.refresh();
                ui.note("Audio in use");
                return;
            }
            if (finished) seek(0);
            player.start();
            playing = true;
            media.main.removeCallbacks(tick);
            tick.run();
        } catch (RuntimeException error) { failed(); }
    }

    private void pause() {
        autoplay = false;
        if (playing && player != null) {
            try { player.pause(); } catch (IllegalStateException ignored) { }
        }
        playing = false;
        media.main.removeCallbacks(tick);
        abandon();
        if (!closed) ui.refresh();
    }

    private void abandon() {
        if (focused) audio.abandonAudioFocusRequest(focus);
        focused = false;
    }

    private void reset() {
        media.main.removeCallbacks(tick);
        playing = loading = false;
        if (player != null) {
            player.release();
            player = null;
        }
        abandon();
    }

    private void failed() {
        reset();
        ui.refresh();
    }

    private void seek(int target) {
        if (player == null || duration <= 0) return;
        finished = false;
        position = Math.max(0, Math.min(target, duration - 1));
        try { player.seekTo(position); }
        catch (IllegalStateException error) { failed(); }
    }

    private void volume(boolean louder) {
        try {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                    louder ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, 0);
        } catch (SecurityException ignored) { ui.note("Use volume keys"); }
    }

    public String[] keys() {
        return new String[]{"Repeat", loading ? "" : player == null ? "Retry" : playing ? "Pause" : "Play", "Back"};
    }

    boolean handle(int key) {
        switch (key) {
            case KEYCODE_SOFT_LEFT:
                repeat = (repeat + 1) % 3;
                if (player != null) player.setLooping(repeat == 2);
                break;
            case KEYCODE_MEDIA_PREVIOUS:
            case KEYCODE_DPAD_LEFT: load(index - 1); break;
            case KEYCODE_MEDIA_NEXT:
            case KEYCODE_DPAD_RIGHT: load(index + 1); break;
            case KEYCODE_DPAD_UP: volume(true); break;
            case KEYCODE_DPAD_DOWN: volume(false); break;
            case KEYCODE_MEDIA_REWIND:
            case KEYCODE_4: seek(position - 10000); break;
            case KEYCODE_MEDIA_FAST_FORWARD:
            case KEYCODE_6: seek(position + 10000); break;
            case KEYCODE_MEDIA_PAUSE: pause(); break;
            case KEYCODE_MEDIA_PLAY:
            case KEYCODE_MEDIA_PLAY_PAUSE:
            case KEYCODE_DPAD_CENTER:
            case KEYCODE_5:
                if (loading) break;
                if (player == null) load(index);
                else if (playing && key != KEYCODE_MEDIA_PLAY) pause();
                else play();
                break;
            default: return false;
        }
        ui.refresh();
        return true;
    }

    public void tap(int x, int y) {
        if (y < 30) volume(x > w / 2);
        else if (Math.abs(y - (h - 92)) < 14) seek(Math.round(duration * ((x - 14f) / (w - 28))));
        else key(x < w / 3 ? KEYCODE_DPAD_LEFT : x >= 2 * w / 3 ? KEYCODE_DPAD_RIGHT : KEYCODE_DPAD_CENTER);
        ui.refresh();
    }

    private void triangle(Canvas c, float x, float y, int dir) {
        Path path = new Path();
        path.moveTo(x - dir * 6, y - 8);
        path.lineTo(x + dir * 7, y);
        path.lineTo(x - dir * 6, y + 8);
        path.close();
        paint.setColor(WHITE);
        c.drawPath(path, paint);
    }

    private void artwork(Canvas c, int side) {
        c.save();
        c.translate((w - side) / 2f, (h - 104 - side) / 2f);
        c.scale(side / 80f, side / 80f);
        paint.setShader(new LinearGradient(0, 0, 80, 80, 0xff32c1eb, 0xff064583, Shader.TileMode.CLAMP));
        c.drawRoundRect(0, 0, 80, 80, 6, 6, paint);
        paint.setShader(null);
        paint.setColor(0x4437f3ff);
        c.drawCircle(30, 50, 26, paint);
        paint.setColor(0xff0663a0);
        c.drawCircle(30, 50, 18, paint);
        box(c, 29, 21, 34, 55, WHITE);
        box(c, 55, 14, 60, 48, WHITE);
        c.drawOval(16, 49, 34, 62, paint);
        c.drawOval(42, 42, 60, 55, paint);
        c.skew(0, -.26f);
        c.drawRect(29, 29, 60, 38, paint);
        c.restore();
    }

    void render(Canvas c) {
        box(c, 0, 0, w, 25, ICE);
        ui.text(c, (index + 1) + "/" + queue.size(), 8, 18, 14, true, INK);
        ui.text(c, "Vol.", w - 117, 18, 13, false, BLUE);
        int level = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        int max = Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        for (int i = 0; i < 10; i++) {
            int x = w - 86 + i * 8;
            box(c, x, 15 - i, x + 6, 19, i * max < level * 10 ? BLUE : LINE);
        }
        if (h >= 181) artwork(c, Math.min(87, h - 153));
        label(c, queue.get(index).title(), h - 111, 17, true, INK);
        box(c, 13, h - 96, w - 13, h - 89, LINE);
        float end = 14 + (w - 28) * (position / (float) Math.max(1, duration));
        box(c, 14, h - 95, end, h - 90, BLUE);
        box(c, end - 2, h - 99, end + 2, h - 86, INK);
        ui.text(c, time(position), 12, h - 71, 13, false, INK);
        String total = time(duration);
        ui.text(c, total, w - 12 - ui.width(total, 13, false), h - 71, 13, false, INK);
        String state = loading ? "Opening..." : player == null ? "Can't play" : finished ? "Stopped"
                : playing ? "Playing" : "Paused";
        label(c, state, h - 71, 13, true, BLUE);
        int y = h - 44;
        for (int i = -1; i <= 1; i++) {
            int x = w / 2 + i * 65;
            paint.setColor(i == 0 ? 0xff087ec2 : BLUE);
            c.drawRoundRect(x - 30, y - 16, x + 30, y + 16, 5, 5, paint);
            if (i != 0) {
                triangle(c, x - 5, y, i);
                triangle(c, x + 5, y, i);
            } else if (playing) {
                box(c, x - 7, y - 8, x - 2, y + 8, WHITE);
                box(c, x + 2, y - 8, x + 7, y + 8, WHITE);
            } else triangle(c, x, y, 1);
        }
        label(c, repeat == 0 ? "4 / 6  Seek     Repeat off" : repeat == 1 ? "Repeat all" : "Repeat one",
                h - 7, 13, false, BLUE);
    }

    void backgrounded() { pause(); }

    void release() {
        ui.activity().unregisterReceiver(unplugged);
        reset();
    }
}
