package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.text.InputType;
import android.view.KeyEvent;

/** Number entry uses the same logical coordinates as the Series 40 display. */
final class CommsDial implements Ui.Panel {
    private static final String DIGITS = "123456789*0#";
    private static final String[] LETTERS = {
        "", "abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz", "", "", ""
    };
    private static final int LIMIT = 64;
    private static final int INK = 0xff0c375a;
    private final Ui ui;
    private final Comms comms;
    private Paint paint;
    private final Shader[] backgrounds = new Shader[8];
    private String number;
    private int selected = -1;
    private int width, height, top;

    CommsDial(Ui ui, Comms comms, String number) {
        this.ui = ui;
        this.comms = comms;
        this.number = number;
    }

    // Reject invalid addresses in full. Never dial the numeric prefix of a sender ID.
    static String normalize(String value) {
        StringBuilder out = new StringBuilder();
        if (value == null) return "";
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            int digit = Character.digit(c, 10);
            if (digit >= 0) out.append(digit);
            else if (c == '*' || c == '#' || (c == '+' && out.length() == 0)) out.append(c);
            else if (!Character.isSpaceChar(c) && "-().".indexOf(c) < 0) return "";
            if (out.length() > LIMIT) return "";
        }
        return out.toString();
    }

    @Override public String title() { return "Enter number"; }
    @Override public String[] keys() {
        return new String[]{"Options", selected < 0 ? "Call" : "Insert",
            number.isEmpty() ? "Back" : "Clear"};
    }

    private void layout(int w, int h) {
        width = w;
        height = h;
        top = h / 4;
    }

    @Override public void draw(Canvas c, int w, int h) {
        if (paint == null) paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (height != h || width != w) {
            layout(w, h);
            float rowHeight = (h - top) / 4f;
            for (int i = 0; i < backgrounds.length; i++) {
                float y = top + (i % 4) * rowHeight;
                backgrounds[i] = new LinearGradient(0, y, 0, y + rowHeight,
                        i < 4 ? 0xffffffff : 0xff479fd4, i < 4 ? 0xffcee4f8 : 0xff0757a2,
                        Shader.TileMode.CLAMP);
            }
        }
        c.drawColor(0xffecf6ff);
        String shown = number;
        int size = 27;
        while (size > 16 && ui.width(shown, size, true) > w - 48) size--;
        if (ui.width(shown, size, true) > w - 48) {
            int start = 1;
            while (start < number.length() &&
                    ui.width("..." + number.substring(start), size, true) > w - 48) start++;
            shown = "..." + number.substring(start);
        }
        ui.text(c, "+", 11, top / 2f + 7, 22, true, 0xff16659d);
        ui.text(c, shown, w - 10 - ui.width(shown, size, true), top / 2f + size / 3f, size, true, INK);
        paint.setColor(0xff24608e);
        c.drawRect(w - 7, top / 2f - 13, w - 5, top / 2f + 13, paint);
        float cell = (h - top) / 4f;
        for (int i = 0; i < DIGITS.length(); i++) {
            float left = (i % 3) * w / 3f, y = top + (i / 3) * cell;
            float right = left + w / 3f;
            boolean focus = selected == i;
            paint.setColor(0xff82a9c5);
            c.drawRoundRect(left + 2, y + 1, right - 2, y + cell - 1, 5, 5, paint);
            paint.setShader(backgrounds[i / 3 + (focus ? 4 : 0)]);
            c.drawRoundRect(left + 3, y + 2, right - 3, y + cell - 2, 4, 4, paint);
            paint.setShader(null);
            String key = DIGITS.substring(i, i + 1);
            String letters = LETTERS[i];
            float x = (left + right - ui.width(key, 22, true)) / 2;
            if (!letters.isEmpty()) x -= (ui.width(letters, 12, false) + 4) / 2;
            float baseline = y + cell / 2 + 7;
            ui.text(c, key, x, baseline, 22, true, focus ? 0xffffffff : INK);
            ui.text(c, letters, x + ui.width(key, 22, true) + 4, baseline, 12, false,
                    focus ? 0xffffffff : 0xff275a85);
        }
    }

    private void insert(char ch) {
        if (number.length() >= LIMIT) ui.note("Number too long");
        else if (ch == '+') {
            if (!number.startsWith("+")) number = "+" + number;
        } else number += ch;
        ui.refresh();
    }

    private void edit() {
        ui.edit("Phone number", number, InputType.TYPE_CLASS_PHONE, value -> {
            String result = normalize(value);
            if (!value.trim().isEmpty() && result.isEmpty()) ui.note("Invalid number");
            else number = result;
            ui.refresh();
        });
    }

    private void options() {
        ui.menu("Options", () -> {
            ui.item("Call", () -> comms.call(number));
            ui.item("Write message", () -> comms.write(number));
            ui.item("Save contact", () -> comms.saveContact(number));
            ui.item("Edit number", () -> { ui.back(); edit(); });
            ui.item("Insert +", () -> { ui.back(); insert('+'); });
            ui.item("Clear all", () -> { number = ""; ui.back(); });
        });
    }

    @Override public void tap(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return;
        selected = -1;
        if (y >= top) insert(DIGITS.charAt((y - top) * 4 / (height - top) * 3 + x * 3 / width));
        else if (x < 34) insert('+');
        else edit();
    }

    @Override public boolean key(int key) {
        if (key >= KeyEvent.KEYCODE_0 && key <= KeyEvent.KEYCODE_9) {
            selected = -1;
            insert((char) ('0' + key - KeyEvent.KEYCODE_0));
            return true;
        }
        if (key >= KeyEvent.KEYCODE_NUMPAD_0 && key <= KeyEvent.KEYCODE_NUMPAD_9)
            return key(KeyEvent.KEYCODE_0 + key - KeyEvent.KEYCODE_NUMPAD_0);
        switch (key) {
            case KeyEvent.KEYCODE_SOFT_LEFT: options(); break;
            case KeyEvent.KEYCODE_SOFT_RIGHT:
            case KeyEvent.KEYCODE_DEL:
                if (number.isEmpty()) ui.back();
                else {
                    number = number.substring(0, number.length() - 1);
                    ui.refresh();
                }
                break;
            case KeyEvent.KEYCODE_BACK: ui.back(); break;
            case KeyEvent.KEYCODE_STAR:
            case KeyEvent.KEYCODE_NUMPAD_MULTIPLY: selected = -1; insert('*'); break;
            case KeyEvent.KEYCODE_POUND: selected = -1; insert('#'); break;
            case KeyEvent.KEYCODE_PLUS:
            case KeyEvent.KEYCODE_NUMPAD_ADD: selected = -1; insert('+'); break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
                if (selected >= 0) insert(DIGITS.charAt(selected));
                else comms.call(number);
                break;
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_CALL: comms.call(number); break;
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (selected < 0) selected = key == KeyEvent.KEYCODE_DPAD_UP ? 10 : 0;
                else if (key == KeyEvent.KEYCODE_DPAD_UP) selected = selected < 3 ? -1 : selected - 3;
                else if (key == KeyEvent.KEYCODE_DPAD_DOWN) selected = selected > 8 ? -1 : selected + 3;
                else selected = (selected + (key == KeyEvent.KEYCODE_DPAD_LEFT ? 11 : 1)) % 12;
                ui.refresh();
                break;
            default: return false;
        }
        return true;
    }
}
