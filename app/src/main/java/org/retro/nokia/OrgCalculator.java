package org.retro.nokia;

import android.graphics.Canvas;
import static android.view.KeyEvent.*;

final class OrgCalculator extends OrgPanel {
    private static final String[] KEYS = {
            "C", "+/-", "%", "/",
            "7", "8", "9", "x",
            "4", "5", "6", "-",
            "1", "2", "3", "+",
            "0", ".", "Del", "="
    };
    private final OrgArithmetic math = new OrgArithmetic();
    private int focus = KEYS.length - 1;

    OrgCalculator(Ui ui) { super(ui, "Calculator"); }

    public String[] keys() { return new String[]{"Clear", KEYS[focus], "Back"}; }

    void render(Canvas c) {
        int top = h / 4;
        box(c, 0, 0, w, top, WHITE);
        String previous = math.pending();
        ui.text(c, previous, 7, top * .32f, fit(previous, 15, w - 14, false), false, MUTED);
        String number = math.display();
        int size = fit(number, 28, w - 14, true);
        ui.text(c, number, w - 7 - ui.width(number, size, true), top * .85f, size, true, INK);
        box(c, 0, top, w, h, LINE);
        for (int i = 0; i < KEYS.length; i++) {
            int x = i % 4 * w / 4, right = (i % 4 + 1) * w / 4;
            int y = top + i / 4 * (h - top) / 5, end = top + (i / 4 + 1) * (h - top) / 5;
            boolean function = i < 4 || i % 4 == 3 || i == 18;
            box(c, x + 1, y + 1, right, end, focus == i ? BLUE : function ? ICE : PAPER);
            center(c, KEYS[i], (x + right) / 2, (y + end) / 2, KEYS[i].length() > 1 ? 16 : 20,
                    true, focus == i ? WHITE : i == 0 ? RED : INK);
        }
    }

    public boolean key(int k) {
        if (exit(k)) { ui.back(); return true; }
        int n = digit(k);
        if (n >= 0) math.press(Integer.toString(n));
        else if (accept(k)) math.press(KEYS[focus]);
        else switch (k) {
            case KEYCODE_DPAD_LEFT -> focus = focus / 4 * 4 + (focus + 3) % 4;
            case KEYCODE_DPAD_RIGHT -> focus = focus / 4 * 4 + (focus + 1) % 4;
            case KEYCODE_DPAD_UP -> focus = (focus + 16) % 20;
            case KEYCODE_DPAD_DOWN -> focus = (focus + 4) % 20;
            case KEYCODE_SOFT_LEFT, KEYCODE_CLEAR, KEYCODE_C -> math.press("C");
            case KEYCODE_DEL, KEYCODE_FORWARD_DEL -> math.press("Del");
            case KEYCODE_PLUS, KEYCODE_NUMPAD_ADD -> math.press("+");
            case KEYCODE_MINUS, KEYCODE_NUMPAD_SUBTRACT -> math.press("-");
            case KEYCODE_STAR, KEYCODE_NUMPAD_MULTIPLY, KEYCODE_X -> math.press("x");
            case KEYCODE_SLASH, KEYCODE_NUMPAD_DIVIDE -> math.press("/");
            case KEYCODE_PERIOD, KEYCODE_NUMPAD_DOT, KEYCODE_POUND, KEYCODE_COMMA -> math.press(".");
            case KEYCODE_EQUALS, KEYCODE_NUMPAD_EQUALS -> math.press("=");
            default -> { return false; }
        }
        ui.refresh();
        return true;
    }

    public void tap(int x, int y) {
        int top = h / 4;
        if (y < top || y >= h || x < 0 || x >= w) return;
        focus = (((y - top + 1) * 5 - 1) / (h - top)) * 4 + x * 4 / w;
        key(KEYCODE_DPAD_CENTER);
    }
}
