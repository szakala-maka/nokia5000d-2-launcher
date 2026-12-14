package org.retro.nokia;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.AssetFileDescriptor;
import android.graphics.Canvas;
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
        audioArtwork("art/335.png");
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
                    boolean song = entry.bundledSong() || "content".equals(entry.uri.getScheme());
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

    private void seek(long target) {
        if (player == null || duration <= 0) return;
        finished = false;
        position = (int) Math.max(0, Math.min(target, duration - 1));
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
            case KEYCODE_1:
            case KEYCODE_MEDIA_PREVIOUS:
            case KEYCODE_DPAD_LEFT: load(index - 1); break;
            case KEYCODE_3:
            case KEYCODE_MEDIA_NEXT:
            case KEYCODE_DPAD_RIGHT: load(index + 1); break;
            case KEYCODE_2:
            case KEYCODE_DPAD_UP: volume(true); break;
            case KEYCODE_8:
            case KEYCODE_DPAD_DOWN: volume(false); break;
            case KEYCODE_MEDIA_REWIND:
            case KEYCODE_4: seek(position - seekStep()); break;
            case KEYCODE_MEDIA_FAST_FORWARD:
            case KEYCODE_6: seek(position + seekStep()); break;
            case KEYCODE_MEDIA_PAUSE: pause(); break;
            case KEYCODE_MEDIA_PLAY:
            case KEYCODE_MEDIA_PLAY_PAUSE:
            case KEYCODE_DPAD_CENTER:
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

    // A fixed ten-second step would skip over most of a ringtone.
    private long seekStep() {
        return Math.max(1, Math.min(10000, duration / 10));
    }

    void render(Canvas c) {
        ui.text(c, (index + 1) + "/" + queue.size(), 9, 21, 16, true, ink);
        ui.text(c, "Vol.", w - 119, 21, 16, false, ink);
        int level = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        int max = Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        for (int i = 0; i < 10; i++) {
            int x = w - 87 + i * 8;
            box(c, x, 17 - i, x + 6, 21, i * max < level * 10 ? ink : line);
        }

        int y = h / 2;
        String state = loading ? "Opening..." : player == null ? "Cannot play" : finished ? "Stopped"
                : playing ? "Playing" : "Paused";
        status(c, state, y - 70);
        label(c, queue.get(index).title(), y - 32, 20, true, ink);
        elapsed(c, position, y + 15);

        float progress = Math.min(1f, position / (float) Math.max(1, duration));
        box(c, 12, y + 28, w - 12, y + 34, line);
        box(c, 12, y + 28, 12 + Math.round((w - 24) * progress), y + 34, ink);
        String total = time(duration);
        ui.text(c, total, w - 12 - ui.width(total, 16, false), y + 55, 16, false, ink);
        ui.text(c, repeat == 0 ? "Repeat off" : repeat == 1 ? "Repeat all" : "Repeat one",
                12, y + 55, 16, false, ink);

        label(c, "1/3 Track     2/8 Volume", h - 32, 16, false, ink);
        label(c, "4/6 Seek", h - 11, 16, false, ink);
    }

    void backgrounded() { pause(); }

    void release() {
        ui.activity().unregisterReceiver(unplugged);
        reset();
    }
}
