package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Paint;
import static android.view.KeyEvent.*;

/** Drawing in the launcher's 240-pixel content coordinates. */
abstract class OrgPanel implements Ui.Panel {
    static final int PAPER = 0xfff6fbff, INK = 0xff0a213c, MUTED = 0xff46647e;
    static final int BLUE = 0xff075aab, ICE = 0xffd5ecff, LINE = 0xffa0c4e1;
    static final int WHITE = 0xffffffff, RED = 0xffa02e24;
    final Ui ui;
    private final String title;
    private Paint paint;
    int w, h;

    OrgPanel(Ui ui, String title) {
        this.ui = ui;
        this.title = title;
    }

    public String title() { return title; }

    public final void draw(Canvas c, int width, int height) {
        if (paint == null) paint = new Paint();
        w = width;
        h = height;
        box(c, 0, 0, w, h, PAPER);
        render(c);
    }

    abstract void render(Canvas c);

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
        return k == KEYCODE_BACK || k == KEYCODE_SOFT_RIGHT;
    }
}
