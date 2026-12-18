package org.retro.nokia;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.AssetFileDescriptor;
import android.graphics.Canvas;
import android.graphics.Paint;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static android.view.KeyEvent.*;

final class NokiaMediaPlayer extends NokiaMediaPanel {
    private static final String EMPTY = "No content selected";
    private List<Media.Entry> songs, queue;
    private Order order;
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
    private int index, duration, position, pad, volume = 4;
    private boolean repeat, shuffle, muted, notice;
    private boolean playing, autoplay, loading, finished, focused;
    private volatile int request;
    private final Runnable clearPad = () -> { pad = 0; ui.repaint(); };
    private final Runnable clearNotice = () -> { notice = false; ui.repaint(); };
    private final Runnable tick = new Runnable() {
        public void run() {
            if (closed || !playing || player == null) return;
            try { position = player.getCurrentPosition(); }
            catch (IllegalStateException error) { failed(); return; }
            ui.repaint();
            media.main.postDelayed(this, 300);
        }
    };

    NokiaMediaPlayer(Media media, List<Media.Entry> queue, int index) {
        super(media, "Music player");
        this.queue = queue;
        this.index = index >= 0 && index < queue.size() ? index : -1;
        if (this.index < 0) songs = queue;
        order = new Order(queue.size(), this.index, false);
        audio = ui.activity().getSystemService(AudioManager.class);
    }

    // Keep the list in display order. A permutation makes Previous retrace Next
    // and lets shuffled playback reach every track once before it stops.
    static final class Order {
        private final List<Integer> tracks = new ArrayList<>();

        Order(int count, int current, boolean shuffle) {
            for (int i = 0; i < count; i++) tracks.add(i);
            if (shuffle && current >= 0) {
                Collections.swap(tracks, 0, current);
                Collections.shuffle(tracks.subList(1, count));
            }
        }

        int next(int current, int delta, boolean wrap) {
            int at = tracks.indexOf(current);
            if (at < 0) return -1;
            int next = at + delta;
            if (!wrap && (next < 0 || next >= tracks.size())) return -1;
            return tracks.get(Math.floorMod(next, tracks.size()));
        }
    }

    void begin() {
        IntentFilter filter = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if (Build.VERSION.SDK_INT >= 33)
            ui.activity().registerReceiver(unplugged, filter, Context.RECEIVER_NOT_EXPORTED);
        else ui.activity().registerReceiver(unplugged, filter);
        if (index >= 0) load(index);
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
        index = next;
        Media.Entry entry = queue.get(index);
        int token = ++request;
        autoplay = loading = true;
        finished = false;
        position = duration = 0;
        ui.repaint();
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
                    int following = song ? order.next(index, 1, repeat) : repeat ? index : -1;
                    if (following >= 0) load(following);
                    else {
                        playing = false;
                        finished = true;
                        position = duration;
                        pause();
                    }
                });
                try {
                    duration = Math.max(0, mp.getDuration());
                    if (!applyVolume()) return;
                    if (autoplay) play();
                    else ui.repaint();
                } catch (IllegalStateException error) { failed(); }
            });
        });
    }

    private void play() {
        if (player == null) return;
        try {
            if (!focused) focused = audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
            if (!focused) {
                ui.repaint();
                ui.note("Audio in use");
                return;
            }
            if (finished) {
                seek(0);
                if (player == null) return;
            }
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
        if (!closed) ui.repaint();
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
        ui.repaint();
    }

    private void seek(long target) {
        if (player == null || duration <= 0) return;
        finished = false;
        position = (int) Math.max(0, Math.min(target, duration - 1));
        try { player.seekTo(position); }
        catch (IllegalStateException error) { failed(); }
    }

    private boolean applyVolume() {
        if (player == null) return false;
        float gain = muted ? 0f : volume / 10f;
        try {
            player.setVolume(gain, gain);
            return true;
        } catch (IllegalStateException error) {
            failed();
            return false;
        }
    }

    private void options() {
        ui.options(() -> {
            ui.item("Now playing", () -> {
                ui.back();
                list("Now playing", index < 0 ? Collections.emptyList() : queue);
            });
            ui.item("All songs", () -> {
                ui.back();
                if (songs == null) songs = media.songs(); // Entered through a Gallery preview.
                list("All songs", songs);
            });
            ui.item(repeat ? "Repeat off" : "Repeat on", () -> {
                repeat = !repeat;
                ui.back();
            });
            ui.item(shuffle ? "Shuffle off" : "Shuffle on", () -> {
                shuffle = !shuffle;
                order = new Order(queue.size(), index, shuffle);
                ui.back();
            });
            ui.item(muted ? "Unmute audio" : "Mute audio", () -> {
                muted = !muted;
                applyVolume();
                ui.back();
            });
        });
    }

    private void list(String title, List<Media.Entry> entries) {
        ui.compact(title, () -> {
            ui.layout(Ui.Layout.SONGS, "", null);
            if (entries.isEmpty()) {
                ui.icon(null, "(empty)", "", null);
                ui.soft("", null, "");
                return;
            }
            for (int i = 0; i < entries.size(); i++) {
                int selected = i;
                ui.icon("art/540.png", entries.get(i).title(), "", () -> {
                    ui.back();
                    queue = entries;
                    order = new Order(queue.size(), selected, shuffle);
                    load(selected);
                });
            }
            ui.soft("", null, "Play");
        });
    }

    public boolean fullScreen() { return true; }

    public String[] keys() { return new String[]{"Options", "", "Back"}; }

    private void press(int direction) {
        pad = direction;
        media.main.removeCallbacks(clearPad);
        media.main.postDelayed(clearPad, 150);
    }

    private void noSelection() {
        notice = true;
        media.main.removeCallbacks(clearNotice);
        media.main.postDelayed(clearNotice, 1600);
    }

    private void skip(int delta) {
        int next = order.next(index, delta, true);
        if (next < 0) noSelection();
        else load(next);
    }

    boolean handle(int key) {
        if (notice) {
            media.main.removeCallbacks(clearNotice);
            notice = false;
        }
        switch (key) {
            case KEYCODE_SOFT_LEFT -> options();
            case KEYCODE_1, KEYCODE_MEDIA_PREVIOUS, KEYCODE_DPAD_LEFT -> {
                press(MediaFace.LEFT);
                skip(-1);
            }
            case KEYCODE_3, KEYCODE_MEDIA_NEXT, KEYCODE_DPAD_RIGHT -> {
                press(MediaFace.RIGHT);
                skip(1);
            }
            case KEYCODE_2, KEYCODE_DPAD_UP, KEYCODE_8, KEYCODE_DPAD_DOWN -> {
                boolean louder = key == KEYCODE_2 || key == KEYCODE_DPAD_UP;
                press(louder ? MediaFace.UP : MediaFace.DOWN);
                volume = Math.max(0, Math.min(10, volume + (louder ? 1 : -1)));
                applyVolume();
            }
            case KEYCODE_MEDIA_REWIND, KEYCODE_4, KEYCODE_MEDIA_FAST_FORWARD, KEYCODE_6 -> {
                boolean forward = key == KEYCODE_6 || key == KEYCODE_MEDIA_FAST_FORWARD;
                press(forward ? MediaFace.FORWARD : MediaFace.REWIND);
                if (index < 0) noSelection();
                else seek(position + (forward ? seekStep() : -seekStep()));
            }
            case KEYCODE_MEDIA_PAUSE -> pause();
            case KEYCODE_MEDIA_PLAY, KEYCODE_MEDIA_PLAY_PAUSE, KEYCODE_DPAD_CENTER -> {
                press(MediaFace.CENTRE);
                if (index < 0) noSelection();
                else if (loading) autoplay = key == KEYCODE_MEDIA_PLAY || !autoplay;
                else if (player == null) load(index);
                else if (playing && key != KEYCODE_MEDIA_PLAY) pause();
                else play();
            }
            default -> { return false; }
        }
        ui.repaint();
        return true;
    }

    // A fixed ten-second step would skip over most of a ringtone.
    private long seekStep() {
        return Math.max(1, Math.min(10000, duration / 10));
    }

    void render(Canvas c) {
        MediaFace.draw(ui, c, h, false, playing, muted, volume, pad);
        String counter = index < 0 ? "0/0" : (index + 1) + "/" + queue.size();
        ui.lcd(c, counter, MenuType.TITLE, 238, 40, 100, MediaFace.BLUE, Paint.Align.RIGHT);
        String title = index < 0 ? EMPTY : queue.get(index).title();
        c.save();
        c.clipRect(0, 46, 231, 88);
        MediaFace.detail(ui, c, title, 9, 75, 222, Paint.Align.LEFT);
        c.restore();
        if (index >= 0 && !loading && player == null)
            ui.lcd(c, "Cannot play", MenuType.DETAIL, 9, 101, 222, WHITE, Paint.Align.LEFT);

        ui.lcd(c, time(position), MenuType.TIME, 9, h - 88, 49, MediaFace.CYAN, Paint.Align.LEFT);
        if (duration > 0) {
            ui.lcd(c, time(duration), MenuType.TIME, 231, h - 88, 49, MediaFace.CYAN, Paint.Align.RIGHT);
            int progress = Math.round(122f * position / duration);
            if (progress > 0) ui.art(c, "art/118.png", 59, h - 98, Math.min(122, progress), 5);
        }
        ui.art(c, repeat ? "art/119.png" : "art/120.png", 10, h - 59, 20, 18);
        ui.art(c, shuffle ? "art/121.png" : "art/122.png", 40, h - 59, 19, 18);
        if (notice) {
            c.drawColor(0x80000000);
            ui.popup(c, h - 158, 130);
            ui.lcd(c, "No content", MenuType.ROW, 10, h - 130, 170, 0xff000000, Paint.Align.LEFT);
            ui.lcd(c, "selected", MenuType.ROW, 10, h - 102, 170, 0xff000000, Paint.Align.LEFT);
            ui.art(c, "art/690.png", 174, h - 116, 54, 46);
        }
    }

    void backgrounded() { pause(); }

    void release() {
        media.main.removeCallbacks(clearPad);
        media.main.removeCallbacks(clearNotice);
        ui.activity().unregisterReceiver(unplugged);
        reset();
    }
}
