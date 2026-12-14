package org.retro.nokia;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import java.io.IOException;
import java.io.InputStream;

/** Original 240-wide MIDlet sprite sheets, unscaled and without density conversion. */
final class OrgCalcSkin {
    private final Ui ui;
    private final Bitmap key, middle, small, arrow, status, math;
    private final Rect src = new Rect(), dst = new Rect();

    OrgCalcSkin(Ui ui) {
        this.ui = ui;
        key = load("standard_button");
        middle = load("middle_button");
        small = load("arrow_small");
        arrow = load("arrow_large");
        status = load("arrow_large_status");
        math = load("math");
    }

    private Bitmap load(String name) {
        try (InputStream stream = ui.activity().getAssets().open("calc/" + name + ".png")) {
            Bitmap bitmap = BitmapFactory.decodeStream(stream);
            if (!name.endsWith("_button")) return bitmap;
            // Approximate the grey bands measured on the 03.50 calculator.
            // Preserve the alpha channel on shadows and translucent edges.
            int[] ramp = {0x000000,0x101010,0x212021,0x292c29,0x394139,0x4a514a,0x5a5d5a,0x6b6d6b,
                    0x8c8a8c,0x9c9a9c,0xadaaad,0xbdbabd,0xcecfce,0xdedfde,0xefefef,0xffffff};
            int w=bitmap.getWidth(), h=bitmap.getHeight();
            int[] pixels = new int[w*h];
            bitmap.getPixels(pixels,0,w,0,0,w,h);
            for (int i=0;i<pixels.length;i++) {
                if ((pixels[i]>>>24)>=224) pixels[i]=0xff000000 | ramp[(pixels[i]>>20)&15];
            }
            return Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void sprite(Canvas c, Bitmap image, int width, int frame, int x, int y, int angle) {
        int height = image.getHeight();
        src.set(frame * width, 0, (frame + 1) * width, height);
        dst.set(x, y, x + width, y + height);
        if (angle != 0) {
            c.save();
            c.rotate(angle, x + width / 2f, y + height / 2f);
        }
        c.drawBitmap(image, src, dst, null);
        if (angle != 0) c.restore();
    }

    private void label(Canvas c, String text, int x, int y) {
        ui.lcd(c, text, MenuType.DETAIL, x, y, 54, 0xffffffff, Paint.Align.CENTER);
    }

    void status(Canvas c, boolean down) {
        sprite(c, status, 8, 0, down ? 210 : 222, 9, down ? 180 : 0);
    }

    void pad(Canvas c, String pressed) {
        sprite(c, key, 58, 0, 2, 170, 0);
        label(c, "*", 19, 192);
        sprite(c, small, 5, 0, 40, 175, 0);
        sprite(c, small, 5, 0, 40, 184, 180);
        sprite(c, key, 58, pressed.equals(".") ? 1 : 0, 180, 170, 0);
        label(c, "#", 199, 190);
        ui.text(c, ".", 217, 189, 24, true, 0xffffffff);
        sprite(c, middle, 100, 0, 70, 136, 0);
        if (pressed.equals("=")) sprite(c, middle, 100, 1, 70, 136, 0);
        int angle = switch (pressed) {
            case "+" -> 0;
            case "-" -> 180;
            case "x" -> 270;
            case "/" -> 90;
            default -> -1;
        };
        if (angle >= 0) sprite(c, middle, 100, 2, angle == 90 ? 65 : 70, angle == 180 ? 131 : 136, angle);
        label(c, "+", 117, 163);
        label(c, "=", 117, 190);
        label(c, "-", 117, 218);
        label(c, "x", 89, 188);
        ui.text(c, "÷", 140, 191, 24, true, 0xffffffff);
    }

    void grid(Canvas c, String[] buttons, int selection, int left, int top, String pressed) {
        int page = selection / 16 * 16;
        for (int i = 0; i < Math.min(16, buttons.length); i++) {
            String name = buttons[page + i];
            int x = left + i % 4 * 58, y = top + i / 4 * 30;
            int frame = page + i != selection ? 0 : name.equals(pressed) ? 1 : 2;
            sprite(c, key, 58, frame, x, y, 0);
            x += frame == 1 ? 29 : 27;
            y += frame == 1 ? 14 : 13;
            switch (name) {
                case "↑", "↓" -> sprite(c, arrow, 8, 0, x - 4, y - 3, name.equals("↑") ? 0 : 180);
                case "ASIN", "ACOS", "ATAN", "^" -> sprite(c, math, 42,
                        switch (name) { case "ASIN" -> 0; case "ACOS" -> 1; case "ATAN" -> 2; default -> 3; },
                        x - 21, y - 8, 0);
                case "/", "." -> ui.text(c, name.equals("/") ? "÷" : ".", x - (name.equals("/") ? 6 : 2),
                        y + 7, 24, true, 0xffffffff);
                default -> label(c, name, x, y + 6);
            }
        }
    }
}
