package org.retro.nokia;

import android.app.Activity;
import android.app.Application;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import java.util.Locale;

import static android.view.KeyEvent.*;

abstract class NokiaMediaPanel implements Ui.Panel, Application.ActivityLifecycleCallbacks {
    static final int PAPER = 0xfff6fbff, INK = 0xff072649, BLUE = 0xff075ca5;
    static final int ICE = 0xffd5ecff, LINE = 0xff94bddf, WHITE = 0xffffffff;
    final Media media;
    final Ui ui;
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    int w, h;
    volatile boolean closed;
    private final String title;

    NokiaMediaPanel(Media media, String title) {
        this.media = media;
        this.ui = media.ui;
        this.title = title;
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
        if (key == KEYCODE_BACK || key == KEYCODE_SOFT_RIGHT) {
            close();
            ui.back();
            return true;
        }
        if (key == KEYCODE_ENTER || key == KEYCODE_NUMPAD_ENTER) key = KEYCODE_DPAD_CENTER;
        return !closed && handle(key);
    }

    public final void draw(Canvas c, int width, int height) {
        w = width;
        h = height;
        box(c, 0, 0, w, h, PAPER);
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
