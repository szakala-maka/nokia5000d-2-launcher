package org.retro.nokia;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import java.io.IOException;
import java.io.InputStream;
import static android.view.KeyEvent.*;

/** Drawing in the launcher's 240-pixel content coordinates. */
abstract class OrgPanel implements Ui.Panel {
    final Ui ui;
    private final String title;
    private Paint paint;
    private Bitmap bar;
    private NokiaFont digits;
    int ink, muted, line, sunday;
    static final int WHITE = 0xffffffff;
    int w, h;

    OrgPanel(Ui ui, String title) {
        this.ui = ui;
        this.title = title;
    }

    public String title() { return title; }

    public final void draw(Canvas c, int width, int height) {
        if (paint == null) {
            // Screen already drew the theme's list background under this panel.
            paint = new Paint();
            String theme = ui.prefs().getString("theme", "Blue Impressions");
            boolean pale = theme.startsWith("Green") || theme.startsWith("Purple");
            ink = pale ? 0xff000000 : 0xffe6f0ff;
            muted = pale ? 0xff515151 : 0xffc0c6ce;
            line = pale ? 0x40000000 : 0x55ffffff;
            sunday = pale ? 0xffa02020 : 0xffffaaaa;
            try (InputStream in = ui.activity().getAssets().open("themes/" + theme + "/bar.png")) {
                bar = BitmapFactory.decodeStream(in);
            } catch (IOException missing) {
                bar = null;
            }
        }
        w = width;
        h = height;
        render(c);
    }

    abstract void render(Canvas c);

    void highlight(Canvas c, int left, int top, int right, int bottom) {
        if (bar == null) box(c, left, top, right, bottom, 0xff226589);
        else c.drawBitmap(bar, null, new Rect(left, top, right, bottom), null);
    }

    void digital(Canvas c, String text, int x, int y, int size, int maxWidth, int color) {
        if (digits == null) digits = new NokiaFont(ui.activity());
        while (size > 10 && digits.clockWidth(text, size) > maxWidth) size--;
        digits.drawClock(c, text, Math.round(x - digits.clockWidth(text, size) / 2),
                Math.round(y + size * .42f), size, color);
    }

    void box(Canvas c, float x, float y, float right, float bottom, int color) {
        paint.setColor(color);
        c.drawRect(x, y, right, bottom, paint);
    }

    void center(Canvas c, String text, float x, float y, int size, boolean bold, int color) {
        ui.text(c, text, Math.round(x - ui.width(text, size, bold) / 2),
                Math.round(y + size * .34f), size, bold, color);
    }

    int fit(String s, int preferred, int maxWidth, boolean bold) {
        while (preferred > 10 && ui.width(s, preferred, bold) > maxWidth) preferred--;
        return preferred;
    }

    static int digit(int k) {
        if (k >= KEYCODE_0 && k <= KEYCODE_9) return k - KEYCODE_0;
        if (k >= KEYCODE_NUMPAD_0 && k <= KEYCODE_NUMPAD_9) return k - KEYCODE_NUMPAD_0;
        return -1;
    }

    static boolean accept(int k) {
        return k == KEYCODE_DPAD_CENTER || k == KEYCODE_ENTER || k == KEYCODE_NUMPAD_ENTER;
    }

    static boolean exit(int k) {
        return k == KEYCODE_BACK || k == KEYCODE_SOFT_RIGHT || k == KEYCODE_ESCAPE;
    }
}
