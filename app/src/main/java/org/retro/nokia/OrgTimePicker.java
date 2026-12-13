package org.retro.nokia;

import android.graphics.Canvas;
import java.util.Locale;
import java.util.function.IntConsumer;
import static android.view.KeyEvent.*;

/** A clock time in minutes, or a duration in seconds. */
final class OrgTimePicker extends OrgPanel {
    private final int[] values, limits;
    private final IntConsumer save;
    private int field;
    private boolean typing;

    OrgTimePicker(Ui ui, String title, int value, boolean duration, IntConsumer save) {
        super(ui, title);
        this.save = save;
        limits = duration ? new int[]{100, 60, 60} : new int[]{24, 60};
        values = new int[limits.length];
        for (int i = values.length - 1; i >= 0; i--) {
            values[i] = value % 60;
            value /= 60;
        }
    }

    static String clock(int minutes) {
        return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    static String duration(long seconds) {
        return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }

    public String[] keys() { return new String[]{"Clear", "OK", "Back"}; }

    void render(Canvas c) {
        int mid = h / 2;
        String[] labels = {"Hours", "Minutes", "Seconds"};
        int cell = w / values.length;
        for (int i = 0; i < values.length; i++) {
            int x = i * cell + cell / 2;
            boolean selected = i == field;
            center(c, labels[i], x, mid - 75, 14, selected, INK);
            box(c, x - 33, mid - 56, x + 33, mid + 56, ICE);
            box(c, x - 33, mid - 23, x + 33, mid + 23, selected ? BLUE : WHITE);
            for (int j = 0; j < 6; j++) {
                box(c, x - j, mid - 43 + j, x + j + 1, mid - 42 + j, BLUE);
                box(c, x - j, mid + 43 - j, x + j + 1, mid + 44 - j, BLUE);
            }
            String number = String.format(Locale.ROOT, "%02d", values[i]);
            center(c, number, x, mid, fit(number, 31, 62, true), true, selected ? WHITE : INK);
            if (selected && typing) box(c, x + 1, mid + 18, x + 18, mid + 20, WHITE);
            if (i > 0) center(c, ":", i * cell, mid, 21, true, INK);
        }
        center(c, "Type digits or use arrows", w / 2, mid + 82, 14, false, MUTED);
    }

    public boolean key(int k) {
        if (exit(k)) { ui.back(); return true; }
        if (accept(k)) {
            int result = 0;
            for (int v : values) result = result * 60 + v;
            if (values.length == 3 && result == 0) {
                ui.note("Enter a duration");
                return true;
            }
            ui.back();
            save.accept(result);
            return true;
        }
        int n = digit(k);
        if (n >= 0) {
            int next = typing ? values[field] * 10 + n : n;
            if (next >= limits[field]) {
                typing = false;
                ui.note("Out of range");
                return true;
            }
            values[field] = next;
            typing = !typing && n * 10 < limits[field];
            if (!typing && field + 1 < values.length) field++;
        } else {
            typing = false;
            switch (k) {
                case KEYCODE_DPAD_LEFT -> field = (field + values.length - 1) % values.length;
                case KEYCODE_DPAD_RIGHT -> field = (field + 1) % values.length;
                case KEYCODE_DPAD_UP, KEYCODE_DPAD_DOWN -> values[field] = Math.floorMod(
                        values[field] + (k == KEYCODE_DPAD_UP ? 1 : -1), limits[field]);
                case KEYCODE_SOFT_LEFT, KEYCODE_DEL, KEYCODE_CLEAR -> values[field] = 0;
                default -> { return false; }
            }
        }
        ui.refresh();
        return true;
    }

    public void tap(int x, int y) {
        if (w == 0) return;
        field = Math.min(values.length - 1, x * values.length / w);
        typing = false;
        int offset = y - h / 2;
        if (Math.abs(offset) > 23 && Math.abs(offset) <= 64)
            key(offset < 0 ? KEYCODE_DPAD_UP : KEYCODE_DPAD_DOWN);
        else ui.refresh();
    }
}
