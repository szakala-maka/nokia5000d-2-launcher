package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.function.DoubleConsumer;
import static android.view.KeyEvent.*;

/** Two linked decimal fields. Keep the entered direction authoritative until the next edit. */
final class ConverterRate implements Ui.Panel {
    private final Ui ui;
    private final boolean currency;
    private final String[] units;
    private final String[] fields = {"", ""};
    private final String changed;
    private final DoubleConsumer save;
    private final Paint pen = new Paint();
    private int row;
    private double rate = Double.NaN;
    private boolean replace = true;

    ConverterRate(Ui ui, boolean currency, String[] units, ConverterModel.Pair original,
                  DoubleConsumer save) {
        this.ui = ui;
        this.currency = currency;
        this.units = units;
        this.save = save;
        changed = original == null ? null : original.changed;
        if (original != null) {
            rate = original.factor;
            fields[0] = display(rate);
            fields[1] = display(inverse(rate));
        }
    }

    private static double inverse(double value) { return value == 0 ? 0 : 1 / value; }

    private static String display(double value) {
        String text = ConverterModel.format(value, 20);
        return text.length() > 20 ? text.substring(0, 20) : text;
    }

    public String title() { return currency ? "Exchange rate" : "Conversion factor"; }

    public String[] keys() {
        return new String[]{fields[row].isEmpty() ? "" : "Clear", Double.isNaN(rate) ? "" : "OK", "Back"};
    }

    public boolean key(int key) {
        switch (key) {
            case KEYCODE_SOFT_RIGHT, KEYCODE_BACK -> { return false; }
            case KEYCODE_DPAD_CENTER -> {
                if (!Double.isNaN(rate)) save.accept(rate);
            }
            case KEYCODE_DPAD_UP, KEYCODE_DPAD_DOWN -> {
                row = 1 - row;
                replace = true;
            }
            case KEYCODE_SOFT_LEFT, KEYCODE_DEL -> {
                String s = fields[row];
                if (!s.isEmpty()) update(s.substring(0, s.length()-1));
            }
            default -> {
                char ch = ConverterFace.character(key);
                if (ch == 0) return false;
                String s = replace ? "" : fields[row];
                if (ch == '*') s = s.startsWith("-") ? s.substring(1) : "-" + s;
                else if (ch == '#') {
                    if (s.contains(".")) return true;
                    s += s.isEmpty() || s.equals("-") ? "0." : ".";
                } else s += ch;
                if (s.length() <= 20) update(s);
            }
        }
        return true;
    }

    private void update(String text) {
        replace = false;
        fields[row] = text;
        if (text.isEmpty() || text.equals("-")) {
            fields[1-row] = "";
            rate = Double.NaN;
        } else {
            double entered = Double.parseDouble(text);
            double reversed = inverse(entered);
            fields[1-row] = display(reversed);
            rate = row == 0 ? entered : reversed;
        }
    }

    public void draw(Canvas c, int w, int h) {
        int ink = ui.ink();
        pen.setColor(ink);
        for (int i = 0; i < 2; i++) {
            int top = i*94;
            String label = "1 " + units[i] + (currency ? " is worth in" : " equals in");
            line(c, label, top+19, 16, false, ink);
            line(c, units[1-i], top+39, 16, false, ink);
            String value = fields[i];
            int font = line(c, value, top+69, 21, true, ink);
            if (i == row) {
                float x = 9 + ui.width(value, font, true);
                c.drawRect(x, top+51, x+2, top+72, pen);
                c.drawRect(7, top+76, w-7, top+78, pen);
            }
        }
        if (changed != null) {
            line(c, "Last changed:", 205, 16, false, ink);
            line(c, changed, 227, 16, false, ink);
        }
    }

    private int line(Canvas c, String text, int y, int size, boolean bold, int ink) {
        while (size > 11 && ui.width(text, size, bold) > 218) size--;
        while (!text.isEmpty() && ui.width(text, size, bold) > 218)
            text = text.substring(0, text.length()-1);
        ui.text(c, text, 8, y, size, bold, ink);
        return size;
    }
}
