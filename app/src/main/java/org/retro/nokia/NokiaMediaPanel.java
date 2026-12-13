package org.retro.nokia;

import android.app.Activity;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

import static android.view.KeyEvent.*;

abstract class NokiaMediaPanel implements Ui.Panel, Application.ActivityLifecycleCallbacks {
    static final int WHITE = 0xffffffff;
    final Media media;
    final Ui ui;
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final int ink, line;
    private final int shade;
    int w, h;
    volatile boolean closed;
    private final String title;
    private Bitmap icon;

    NokiaMediaPanel(Media media, String title) {
        this.media = media;
        this.ui = media.ui;
        this.title = title;
        // Screen draws the selected theme's list background underneath the panel.
        String theme = ui.prefs().getString("theme", "Blue Impressions");
        boolean light = theme.startsWith("Green") || theme.startsWith("Purple");
        ink = light ? 0xff000000 : 0xffe6f0ff;
        line = light ? 0x49000000 : 0x59ffffff;
        // Lights has white highlights behind the pale player text.
        shade = theme.equals("Lights") ? 0x99000000 : theme.equals("Neon Grid") ? 0x55000000 : 0;
    }

    void audioArtwork(String path) {
        paint.setTypeface(Typeface.createFromAsset(ui.activity().getAssets(), "font/DIGI.ttf"));
        paint.setHinting(Paint.HINTING_ON);
        try (InputStream stream = ui.activity().getAssets().open(path)) {
            icon = BitmapFactory.decodeStream(stream);
        } catch (IOException ignored) { }
    }

    final void start() {
        ui.activity().getApplication().registerActivityLifecycleCallbacks(this);
        begin();
    }

    abstract void begin();
    abstract void render(Canvas c);
    abstract boolean handle(int key);
    abstract void release();
    void backgrounded() { }

    public String title() { return title; }

    public final void close() {
        if (closed) return;
        closed = true;
        ui.activity().getApplication().unregisterActivityLifecycleCallbacks(this);
        release();
        media.closed(this);
    }

    public final boolean key(int key) {
        if (closed) return false;
        if (key == KEYCODE_BACK || key == KEYCODE_ESCAPE || key == KEYCODE_SOFT_RIGHT) {
            close();
            ui.back();
            return true;
        }
        if (key >= KEYCODE_NUMPAD_0 && key <= KEYCODE_NUMPAD_9)
            key = KEYCODE_0 + key - KEYCODE_NUMPAD_0;
        if (key == KEYCODE_ENTER || key == KEYCODE_NUMPAD_ENTER || key == KEYCODE_5)
            key = KEYCODE_DPAD_CENTER;
        return handle(key);
    }

    public final void draw(Canvas c, int width, int height) {
        w = width;
        h = height;
        if (shade != 0) box(c, 0, 0, w, h, shade);
        render(c);
    }

    void box(Canvas c, float left, float top, float right, float bottom, int color) {
        paint.setColor(color);
        c.drawRect(left, top, right, bottom, paint);
    }

    void label(Canvas c, String text, int y, int size, boolean bold, int color) {
        String s = text.length() > 80 ? text.substring(0, 80) + "..." : text;
        if (ui.width(s, size, bold) > w - 12) {
            int end = s.length();
            while (end > 0 && ui.width(s.substring(0, end) + "...", size, bold) > w - 12)
                end = s.offsetByCodePoints(end, -1);
            s = s.substring(0, end) + "...";
        }
        ui.text(c, s, Math.round((w - ui.width(s, size, bold)) / 2), y, size, bold, color);
    }

    void status(Canvas c, String text, int y) {
        int width = Math.round(ui.width(text, 18, true));
        int x = (w - width - (icon == null ? 0 : icon.getWidth())) / 2;
        if (icon != null) {
            paint.setAlpha(255);
            c.drawBitmap(icon, x, y - icon.getHeight() / 2, paint);
            x += icon.getWidth();
        }
        ui.text(c, text, x, y + 6, 18, true, ink);
    }

    void elapsed(Canvas c, long millis, int y) {
        String digits = time(millis);
        paint.setColor(ink);
        paint.setTextSize(36);
        c.drawText(digits, Math.round((w - paint.measureText(digits)) / 2), y, paint);
    }

    static String time(long millis) {
        long seconds = Math.max(0, millis) / 1000;
        return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }

    public void onActivityStopped(Activity a) {
        if (!closed && a == ui.activity()) backgrounded();
    }
    public void onActivityDestroyed(Activity a) { if (a == ui.activity()) close(); }
    public void onActivityStarted(Activity a) { }
    public void onActivityCreated(Activity a, Bundle state) { }
    public void onActivityResumed(Activity a) { }
    public void onActivityPaused(Activity a) { }
    public void onActivitySaveInstanceState(Activity a, Bundle state) { }
}
