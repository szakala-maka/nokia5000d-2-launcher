package org.retro.nokia;

import android.graphics.Canvas;
import static android.view.KeyEvent.*;

final class OrgCalculator extends OrgPanel {
    private final OrgArithmetic math = new OrgArithmetic();

    OrgCalculator(Ui ui) { super(ui, "Calculator"); }

    public String[] keys() { return new String[]{"Options", "=", math.canClear() ? "Clear" : "Back"}; }

    void render(Canvas c) {
        int base = h / 2 - 12;
        String pending = math.pending().replace('x', '×').replace('/', '÷');
        if (!math.waitingForOperand()) right(c, pending, base - 45, 22, false, muted);
        right(c, math.waitingForOperand() ? pending : math.display(), base, 43, true, ink);
        box(c, 8, base + 14, w - 8, base + 15, line);
        center(c, "↑ +     ↓ -     ← ×     → ÷", w / 2, base + 48, 21, true, ink);
        center(c, "* Functions     # Decimal", w / 2, h - 26, 17, false, muted);
    }

    private void right(Canvas c, String text, int baseline, int size, boolean bold, int color) {
        size = fit(text, size, w - 16, bold);
        ui.text(c, text, w - 8 - ui.width(text, size, bold), baseline, size, bold, color);
    }

    private void choose(String command) {
        math.press(command);
        ui.back();
    }

    private void functions() {
        ui.menu("Functions", () -> {
            ui.item("Change sign", () -> choose("+/-"));
            ui.item("Percentage", () -> choose("%"));
        });
    }

    private void options() {
        ui.menu("Calculator", () -> {
            ui.item("Clear all", () -> choose("C"));
            ui.item("Functions", () -> { ui.back(); functions(); });
            ui.item("Instructions", () -> ui.info("Calculator",
                    "Up adds, down subtracts, left multiplies and right divides. "
                    + "Press the centre key for the result. Use # for decimals and * for functions."));
            ui.item("Exit", () -> { ui.back(); ui.back(); });
        });
    }

    public boolean key(int k) {
        if (k == KEYCODE_SOFT_RIGHT && math.canClear()) k = KEYCODE_DEL;
        if (exit(k)) { ui.back(); return true; }
        int n = digit(k);
        if (n >= 0) math.press(Integer.toString(n));
        else if (accept(k)) math.press("=");
        else switch (k) {
            case KEYCODE_SOFT_LEFT -> { options(); return true; }
            case KEYCODE_STAR -> { functions(); return true; }
            case KEYCODE_CLEAR, KEYCODE_C -> math.press("C");
            case KEYCODE_DEL, KEYCODE_FORWARD_DEL -> math.press("Del");
            case KEYCODE_DPAD_UP, KEYCODE_PLUS, KEYCODE_NUMPAD_ADD -> math.press("+");
            case KEYCODE_DPAD_DOWN, KEYCODE_MINUS, KEYCODE_NUMPAD_SUBTRACT -> math.press("-");
            case KEYCODE_DPAD_LEFT, KEYCODE_NUMPAD_MULTIPLY, KEYCODE_X -> math.press("x");
            case KEYCODE_DPAD_RIGHT, KEYCODE_SLASH, KEYCODE_NUMPAD_DIVIDE -> math.press("/");
            case KEYCODE_PERIOD, KEYCODE_NUMPAD_DOT, KEYCODE_POUND, KEYCODE_COMMA -> math.press(".");
            case KEYCODE_EQUALS, KEYCODE_NUMPAD_EQUALS -> math.press("=");
            default -> { return false; }
        }
        ui.refresh();
        return true;
    }
}
