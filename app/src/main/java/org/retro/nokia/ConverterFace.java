package org.retro.nokia;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import static android.view.KeyEvent.*;

final class ConverterFace implements Ui.Panel {
    private static final int[] STANDARD = {68, 168};
    private static final int[] IMPERIAL = {68, 168, 205, 240};
    private final Ui ui;
    private final ConverterModel model;
    private final Runnable options, categories;
    private final Map<String, Bitmap> images = new HashMap<>();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Handler timer = new Handler(Looper.getMainLooper());
    private boolean splash = true;
    private long blinkStart;

    ConverterFace(Ui ui, ConverterModel model, Runnable options, Runnable categories) {
        this.ui = ui;
        this.model = model;
        this.options = options;
        this.categories = categories;
        timer.postDelayed(this::dismiss, 3000);
    }

    private void dismiss() {
        splash = false;
        timer.removeCallbacksAndMessages(null);
        images.remove("splash");
        blinkStart = SystemClock.uptimeMillis();
        ui.refresh();
    }

    public void close() {
        timer.removeCallbacksAndMessages(null);
        images.clear();
    }

    public String title() { return "Converter"; }
    public boolean fullScreen() { return true; }
    public String[] keys() {
        if (splash) return new String[]{"", "", ""};
        return new String[]{"Options", "Select", model.values[model.row].isEmpty() ? "Exit" : "Clear"};
    }

    static char character(int key) {
        if (key >= KEYCODE_0 && key <= KEYCODE_9) return (char)('0' + key - KEYCODE_0);
        return switch (key) {
            case KEYCODE_STAR, KEYCODE_PLUS, KEYCODE_MINUS -> '*';
            case KEYCODE_POUND, KEYCODE_PERIOD, KEYCODE_COMMA -> '#';
            case KEYCODE_SOFT_RIGHT, KEYCODE_DEL -> '\b';
            default -> 0;
        };
    }

    public boolean key(int key) {
        if (splash) {
            dismiss();
            return true;
        }
        blinkStart = SystemClock.uptimeMillis();
        switch (key) {
            case KEYCODE_SOFT_LEFT -> options.run();
            case KEYCODE_DPAD_CENTER -> categories.run();
            case KEYCODE_DPAD_UP -> model.move(-1);
            case KEYCODE_DPAD_DOWN -> model.move(1);
            default -> {
                if (key == KEYCODE_SOFT_RIGHT && model.values[model.row].isEmpty()) return false;
                char ch = character(key);
                if (ch == 0) return false;
                model.input(ch);
            }
        }
        return true;
    }

    private Bitmap image(String name) {
        return images.computeIfAbsent(name, key -> {
            try (InputStream stream = ui.activity().getAssets().open("converter/" + key + ".png")) {
                return BitmapFactory.decodeStream(stream);
            } catch (IOException ignored) {
                return null;
            }
        });
    }

    public void draw(Canvas c, int w, int h) {
        c.drawColor(Color.WHITE);
        if (splash) {
            Bitmap logo = image("splash");
            if (logo != null) c.drawBitmap(logo, 0, (h - logo.getHeight()) / 2f, null);
            return;
        }

        // Keep the 240x320 coordinates and extend only blank space on taller screens.
        Bitmap background = image("background");
        if (background != null) {
            c.drawBitmap(background, new Rect(0,0,240,290), new Rect(0,0,w,290), null);
            c.drawBitmap(background, new Rect(0,290,240,320), new Rect(0,h-30,w,h), null);
        } else {
            paint.setColor(0xff002596);
            c.drawRect(0, 0, w, 105, paint);
        }
        boolean imperial = model.active.imperial();
        String art = model.active.category.image;
        if (!imperial && art != null) {
            Bitmap icon = image("categories/" + art);
            if (icon != null) c.drawBitmap(icon, 120, h-156, null);
        }
        long elapsed = SystemClock.uptimeMillis() - blinkStart;
        int[] positions = imperial ? IMPERIAL : STANDARD;
        for (int i = 0; i < positions.length; i++) {
            boolean compact = imperial && i != 0;
            int color = i == 0 ? Color.WHITE : Color.BLACK;
            int bottom = positions[i];
            String label = model.active.units[i] + ":";
            int available = compact ? 114 : 224;
            ui.lcd(c, label, MenuType.DETAIL, compact ? 118 : 10, bottom - (compact ? 8 : 36),
                    available, color, compact ? Paint.Align.RIGHT : Paint.Align.LEFT);

            int end = digits(c, model.values[i], compact ? 124 : 13, bottom, i == 0);
            if (i == model.row && elapsed % 1000 < 500) {
                paint.setColor(color);
                c.drawRect(end, bottom-7, end+15, bottom-4, paint);
            }
        }
        ui.lcd(c, "Options", MenuType.DETAIL, 5, h-7, 75, 0xff4cb113, Paint.Align.LEFT);
        ui.lcd(c, "Select", MenuType.DETAIL, 119, h-7, 80, 0xff2c9103, Paint.Align.CENTER);
        ui.lcd(c, keys()[2], MenuType.DETAIL, 235, h-7, 75, Color.WHITE, Paint.Align.RIGHT);
        // Only a visible panel schedules the next cursor frame.
        timer.removeCallbacksAndMessages(null);
        timer.postDelayed(ui::refresh, 500 - elapsed % 500);
    }

    private int digits(Canvas c, String text, int x, int bottom, boolean top) {
        String prefix = top ? "fonts/blue-" : "fonts/black-";
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            String name = ch == '-' ? "dash" : ch == '.' ? "dot" : String.valueOf(ch);
            Bitmap digit = image(prefix + name);
            if (digit != null) {
                // The original LCD's bottom anchor includes the last pixel row.
                c.drawBitmap(digit, x, bottom+1-digit.getHeight(), null);
                x += digit.getWidth();
            } else {
                ui.text(c, String.valueOf(ch), x, bottom, 26, true, top ? Color.WHITE : Color.BLACK);
                x += ConverterModel.width(String.valueOf(ch));
            }
        }
        return x;
    }
}
