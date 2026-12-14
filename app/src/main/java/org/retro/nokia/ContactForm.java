package org.retro.nokia;

import android.graphics.Canvas;
import java.util.Arrays;
import static android.graphics.Paint.Align.LEFT;
import static android.view.KeyEvent.*;

/** Inline RM-362 contact fields. An existing entry owns only its selected phone row. */
final class ContactForm extends NokiaForm implements Comms.Composer {
    private static final int LAST = 0, FIRST = 1, NUMBER = 2, HOME = 3, LIMIT = 50;
    private static final String[] LABEL = {"Last name:", "First name:", "Mobile number:", "Home number:"};
    private static final String[] ICON = {"name", "name", "mobile", "home"};
    private static final String[] LETTERS = {" 0", ".,?!'-1", "abc2", "def3", "ghi4", "jkl5",
            "mno6", "pqrs7", "tuv8", "wxyz9"};
    private static final String[] MODES = {"Abc", "abc", "ABC", "123"};
    private final String[] initial, fields;
    private final Runnable save, external;
    private final int start, end;
    private int row, cursor, mode, lastDigit = -1, cycle;
    private boolean upper;
    private long lastTime;
    boolean saving, saved;

    ContactForm(Ui ui, ContactEditor.Entry entry, Runnable save, Runnable external) {
        super(ui, entry.phoneId == 0 ? "New contact" : "Edit contact");
        initial = new String[]{entry.last, entry.first, entry.number, ""};
        fields = initial.clone();
        start = entry.nameEditable ? LAST : NUMBER;
        end = entry.phoneId == 0 ? HOME : NUMBER;
        this.save = save;
        this.external = entry.phoneId == 0 || entry.lookup != null ? external : null;
        focus(start);
    }

    // Preserve untouched Android values, including whitespace and names over the handset limit.
    private String value(int i) {
        return fields[i].equals(initial[i]) ? initial[i] : fields[i].trim();
    }
    String first() { return value(FIRST); }
    String last() { return value(LAST); }
    String name() { return (first() + " " + last()).trim(); }
    String number() { return value(NUMBER); }
    String home() { return value(HOME); }
    private boolean changed() { return !Arrays.equals(initial, fields); }

    void focusNumber(boolean home) { focus(home ? HOME : NUMBER); }
    private void focus(int i) {
        row = i;
        cursor = fields[i].length();
        mode = i >= NUMBER ? 3 : 0;
        lastDigit = -1;
    }

    private int remaining() {
        String s = fields[row];
        return Math.max(0, LIMIT - s.codePointCount(0, s.length()));
    }

    public String counter() { return saved || saving ? "" : Integer.toString(remaining()); }
    public String inputMode() {
        if (saved || saving) return "";
        if (mode == 0 && cursor > 0 && fields[row].charAt(cursor - 1) != ' ') return "abc";
        return MODES[mode];
    }
    public String[] keys() {
        if (saved || saving) return new String[]{"", saved ? "Done" : "", saved ? "Back" : ""};
        return new String[]{"Options", "Save", !fields[row].isEmpty() ? "Clear" : changed() ? "Cancel" : "Back"};
    }

    void render(Canvas c) {
        if (saving || saved) {
            center(c, saved ? "Contact saved" : "Saving...", w / 2f, h / 2f, 20, false, ui.ink());
            return;
        }
        int shift = Math.max(0, 35 + (row - start) * 71 + 38 - (h - 2));
        for (int i = start; i <= end; i++) {
            int y = 35 + (i - start) * 71 - shift;
            boolean selected = i == row;
            ui.art(c, "art/contact-" + ICON[i] + ".png", 5, y - 26, 22, 22);
            String label = i == NUMBER && end == NUMBER ? "Phone number:" : LABEL[i];
            ui.lcd(c, label, MenuType.DETAIL, 31, y - 8, 193, ui.ink(), LEFT);
            fieldBackground(c, y, 38, selected);
            String s = fields[i];
            if (s.isEmpty()) continue;
            int color = fieldColor(selected);
            if (!selected) {
                ui.lcd(c, s, MenuType.ROW, 6, y + 27, 214, color, LEFT);
                continue;
            }
            float before = ui.width(s.substring(0, cursor), 24, false);
            float x = Math.min(6, 219 - before);
            c.save();
            c.clipRect(5, y, 221, y + 38);
            if (ui.width(s, 24, false) <= 210) ui.lcd(c, s, MenuType.ROW, 6, y + 27, 214, color, LEFT);
            else ui.text(c, s, x, y + 27, 24, false, color);
            box(c, x + before, y + 9, x + before + 1, y + 32, color);
            c.restore();
        }
        // The guest uses a six-position thumb. Home is the last supported field.
        if (end == HOME) scrollbar(c, row == HOME ? 5 : row, 6);
        else if (start != end) scrollbar(c, row - start, end - start + 1);
    }

    public void clearField() {
        if (saving || saved) return;
        fields[row] = "";
        cursor = 0;
        lastDigit = -1;
        ui.refresh();
    }

    private void insert(String text) {
        String s = fields[row];
        fields[row] = s.substring(0, cursor) + text + s.substring(cursor);
        cursor += text.length();
    }
    private void erase() {
        if (cursor == 0) return;
        String s = fields[row];
        int prev = s.offsetByCodePoints(cursor, -1);
        fields[row] = s.substring(0, prev) + s.substring(cursor);
        cursor = prev;
    }
    public boolean type(int c) {
        if (saving || saved || row >= NUMBER || c < 32 || !Character.isValidCodePoint(c)) return false;
        lastDigit = -1;
        if (remaining() == 0) ui.note("Text full");
        else insert(new String(Character.toChars(c)));
        ui.refresh();
        return true;
    }

    private void tap(int digit) {
        long now = System.nanoTime();
        if (digit == lastDigit && now - lastTime < 850_000_000L) {
            erase();
            cycle = (cycle + 1) % LETTERS[digit].length();
        } else {
            if (remaining() == 0) { ui.note("Text full"); return; }
            if (mode == 3) { insert(Integer.toString(digit)); return; }
            cycle = 0;
            upper = mode == 2 || inputMode().equals("Abc");
        }
        char ch = LETTERS[digit].charAt(cycle);
        insert(String.valueOf(upper ? Character.toUpperCase(ch) : ch));
        lastDigit = digit;
        lastTime = now;
    }

    private void cancel() {
        if (changed()) ui.confirm("Discard changes?", ui::back);
        else ui.back();
    }

    private void option(String label, Runnable action) {
        ui.item(label, () -> { ui.back(); action.run(); });
    }

    private void options() {
        ui.options(() -> {
            option("Save", save);
            option("Clear field", this::clearField);
            if (external != null) option("Android editor", external);
            option("Cancel", this::cancel);
        });
    }

    public boolean key(int k) {
        if (saving) return true;
        if (saved) {
            if (accept(k) || exit(k)) ui.back();
            return true;
        }
        int d = digit(k);
        if (d >= 0) { tap(d); return true; }
        lastDigit = -1;
        String s = fields[row];
        if (accept(k)) save.run();
        else if (k == KEYCODE_SOFT_LEFT) options();
        else if (k == KEYCODE_DPAD_UP) focus(row == start ? end : row - 1);
        else if (k == KEYCODE_DPAD_DOWN) focus(row == end ? start : row + 1);
        else if (k == KEYCODE_DPAD_LEFT) {
            if (cursor > 0) cursor = s.offsetByCodePoints(cursor, -1);
        } else if (k == KEYCODE_DPAD_RIGHT) {
            if (cursor < s.length()) cursor = s.offsetByCodePoints(cursor, 1);
        } else if (exit(k) && s.isEmpty()) cancel();
        else if (exit(k) || k == KEYCODE_DEL) erase();
        else if (k == KEYCODE_POUND && row < NUMBER) {
            mode = inputMode().equals("abc") ? 2 : (mode + 1) % MODES.length;
        }
        else if (k == KEYCODE_STAR && row < NUMBER) {
            ui.options(() -> {
                for (char ch : "-'.,&/()".toCharArray()) option(String.valueOf(ch), () -> type(ch));
            });
        } else if ((k == KEYCODE_STAR || k == KEYCODE_PLUS) && row >= NUMBER) {
            if (!s.startsWith("+") && remaining() > 0) { fields[row] = "+" + s; cursor++; }
        } else return false;
        return true;
    }
}
