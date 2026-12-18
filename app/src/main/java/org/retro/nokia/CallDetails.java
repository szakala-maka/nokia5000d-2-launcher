package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Paint;
import static android.view.KeyEvent.*;

/** The log's View page shows the number under the name, with only Back labelled. */
final class CallDetails extends NokiaForm {
    static final String PHONE = "art/665.png";
    private final String number;
    private final Runnable call;

    CallDetails(Ui ui, String title, String number, Runnable call) {
        super(ui, title);
        this.number = number;
        this.call = call;
    }

    public String[] keys() { return new String[]{"", "", "Back"}; }

    void render(Canvas c) {
        ui.art(c, PHONE, 3, 2, 24, 24);
        // The 24 px menu font advances 13 pixels per digit.
        for (int start = 0, y = 24; start < number.length() && y < h; start += 15, y += 28) {
            String line = number.substring(start, Math.min(start + 15, number.length()));
            ui.lcd(c, line, MenuType.ROW, 30, y, 195, ui.ink(), Paint.Align.LEFT);
        }
        scrollbar(c, 0, 1);
    }

    public boolean key(int key) {
        if (exit(key)) ui.back();
        else if (key == KEYCODE_CALL && call != null) call.run();
        return true;
    }
}
