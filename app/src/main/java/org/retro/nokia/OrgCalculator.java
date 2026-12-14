package org.retro.nokia;

import android.graphics.Canvas;
import java.util.ArrayList;
import static android.view.KeyEvent.*;
import static android.graphics.Paint.Align.*;

/** Calculator 1.7. The firmware keeps the three screens alive across mode changes. */
final class OrgCalculator extends OrgPanel {
    private enum Mode { STANDARD, SCIENTIFIC, LOAN, INTRO }
    private static final String[] EXTRA = {"1/x", "%", "x²", "√", "±", "MS", "MR", "C"};
    private static final String[] SCI = {
            "+", "-", "x", "/", ".", "±", "C", "=", "1/x", "%", "MS", "↑", "x²", "√", "MR", "↓",
            "(", ")", "^", "π", "SIN", "COS", "TAN", "=", "ASIN", "ACOS", "ATAN", "↑", "LN", "LOG", "n!", "↓"};
    private static final String[] INTRO = {
            "The loan calculator", "can calculate either", "the loan amount, the",
            "interest rate, the", "loan period, or the", "monthly installment",
            "of a loan. Define 3 of", "the parameters,", "move the highlight",
            "to the 4th one, and", "select 'Calculate' to", "display the result."};
    private static final int BLACK = 0xff000000;
    final OrgArithmetic math = new OrgArithmetic();
    final OrgCalcScientific sci = new OrgCalcScientific();
    final OrgCalcLoan loan = new OrgCalcLoan();
    private Mode mode, beforeIntro;
    private boolean extra;
    private int function, button, introLine, scroll;
    private OrgCalcSkin skin;
    private String pressed = "";
    private long release;

    OrgCalculator(Ui ui) {
        super(ui, "Calculator");
        mode = ui.prefs().getBoolean("calc.scientific", false) ? Mode.SCIENTIFIC : Mode.STANDARD;
    }

    public String title() {
        return switch (mode) {
            case LOAN -> "Loan calculator";
            case INTRO -> "Instructions";
            default -> "Calculator";
        };
    }

    public String counter() {
        return mode == Mode.LOAN ? Integer.toString(loan.remaining()) : "";
    }

    public String inputMode() { return mode == Mode.LOAN ? "123" : ""; }

    private boolean canClear() {
        return switch (mode) {
            case STANDARD -> math.canClear();
            case SCIENTIFIC -> !sci.term.isEmpty();
            case LOAN -> loan.cursor > 0;
            default -> false;
        };
    }

    public String[] keys() {
        if (extra) return new String[]{"", "Select", "Back"};
        if (mode == Mode.INTRO) return new String[]{"", "OK", "Back"};
        String center = mode == Mode.SCIENTIFIC ? "Select" :
                mode == Mode.LOAN && loan.ready() ? "Calculate" : "";
        return new String[]{"Options", center, canClear() ? "Clear" : "Exit"};
    }

    private void switchTo(Mode next) {
        if (next == Mode.LOAN && !ui.prefs().getBoolean("calc.loanHelpRead", false)) {
            beforeIntro = mode;
            introLine = 0;
            mode = Mode.INTRO;
        } else {
            mode = next;
            if (next != Mode.LOAN)
                ui.prefs().edit().putBoolean("calc.scientific", next == Mode.SCIENTIFIC).apply();
        }
        ui.back();
    }

    private void options() {
        ui.options(() -> {
            if (mode == Mode.SCIENTIFIC)
                ui.item(sci.degrees ? "Display in radians" : "Display in degrees", () -> {
                    sci.degrees = !sci.degrees;
                    ui.back();
                });
            if (mode != Mode.STANDARD) ui.item("Standard calculator", () -> switchTo(Mode.STANDARD));
            if (mode != Mode.SCIENTIFIC) ui.item("Scientific calculator", () -> switchTo(Mode.SCIENTIFIC));
            if (mode != Mode.LOAN) ui.item("Loan calculator", () -> switchTo(Mode.LOAN));
            ui.item("Instructions", () -> {
                ui.back();
                ui.info("Instructions", switch (mode) {
                    case LOAN -> String.join(" ", INTRO);
                    case SCIENTIFIC -> "Use the navigation key to move the highlight from one button to another. "
                            + "Select the highlighted button to execute the functionality. Press the \"=\" button "
                            + "to calculate the result. Press the asterisk key (*) to display the next page of buttons.";
                    default -> "Use the navigation key to perform the basic Add, Subtract, Multiply and Divide operations. "
                            + "Press the middle selection key to calculate the result. Press the hash key (#) to insert "
                            + "a decimal separator. Press the asterisk key (*) to display a list of additional functions. "
                            + "In the additional functions list, use the navigation key to move the highlight from one "
                            + "button to another. Select the highlighted button to execute the functionality.";
                });
            });
            if (canClear()) ui.item("Exit", () -> { ui.back(); ui.back(); });
        });
    }

    private void command(String key) {
        pressed = key;
        release = System.nanoTime() + 100_000_000L;
        if (mode == Mode.STANDARD) math.press(key);
        else if (mode == Mode.LOAN) loan.press(key);
        else if (key.equals("↑")) scroll++;
        else if (key.equals("↓")) scroll = Math.max(0, scroll - 1);
        else {
            scroll = 0;
            sci.press(key);
        }
    }

    private void navigate(int delta) {
        if (extra) function = (function + delta + EXTRA.length) % EXTRA.length;
        else if (mode == Mode.SCIENTIFIC) button = (button + delta + SCI.length) % SCI.length;
        else if (mode == Mode.LOAN) {
            if (Math.abs(delta) == 4) loan.move(delta / 4);
            else loan.cursor = Math.max(0, Math.min(loan.values[loan.row].length(), loan.cursor + delta));
        } else command(switch (delta) {
            case -4 -> "+";
            case 4 -> "-";
            case -1 -> "x";
            default -> "/";
        });
    }

    private boolean handle(int k) {
        if (mode == Mode.INTRO) {
            if (accept(k)) {
                ui.prefs().edit().putBoolean("calc.loanHelpRead", true).apply();
                mode = Mode.LOAN;
            } else if (exit(k)) mode = beforeIntro;
            else if (k == KEYCODE_DPAD_DOWN) introLine = Math.min(INTRO.length - 8, introLine + 1);
            else if (k == KEYCODE_DPAD_UP) introLine = Math.max(0, introLine - 1);
            return true;
        }
        if (exit(k)) {
            if (extra) extra = false;
            else if (k == KEYCODE_SOFT_RIGHT && canClear()) command("Del");
            else ui.back();
            return true;
        }
        int digit = digit(k);
        if (digit >= 0) {
            if (!extra) command(Integer.toString(digit));
        } else if (accept(k)) {
            if (extra) {
                extra = false;
                command(EXTRA[function]);
            } else command(mode == Mode.SCIENTIFIC ? SCI[button] : "=");
        } else switch (k) {
            case KEYCODE_SOFT_LEFT -> { if (!extra) options(); }
            case KEYCODE_STAR -> {
                if (mode == Mode.STANDARD) extra = !extra;
                else if (mode == Mode.SCIENTIFIC) button = (button + 16) % SCI.length;
            }
            case KEYCODE_DPAD_UP -> navigate(-4);
            case KEYCODE_DPAD_DOWN -> navigate(4);
            case KEYCODE_DPAD_LEFT -> navigate(-1);
            case KEYCODE_DPAD_RIGHT -> navigate(1);
            case KEYCODE_CLEAR, KEYCODE_C -> command("C");
            case KEYCODE_DEL, KEYCODE_FORWARD_DEL -> command("Del");
            case KEYCODE_PERIOD, KEYCODE_NUMPAD_DOT, KEYCODE_POUND, KEYCODE_COMMA -> command(".");
            case KEYCODE_EQUALS, KEYCODE_NUMPAD_EQUALS -> command("=");
            default -> {
                if (mode == Mode.LOAN || extra) return false;
                switch (k) {
                    case KEYCODE_PLUS, KEYCODE_NUMPAD_ADD -> command("+");
                    case KEYCODE_MINUS, KEYCODE_NUMPAD_SUBTRACT -> command("-");
                    case KEYCODE_NUMPAD_MULTIPLY, KEYCODE_X -> command("x");
                    case KEYCODE_SLASH, KEYCODE_NUMPAD_DIVIDE -> command("/");
                    default -> { return false; }
                }
            }
        }
        return true;
    }

    public boolean key(int k) {
        try {
            if (!handle(k)) return false;
        } catch (ArithmeticException error) {
            ui.info("Calculator", error.getMessage());
        }
        ui.refresh();
        return true;
    }

    void render(Canvas c) {
        if (mode == Mode.INTRO) {
            for (int i = introLine; i < INTRO.length; i++)
                ui.lcd(c, INTRO[i], MenuType.ROW, 1, 25 + (i - introLine) * 28, 228, ink, LEFT);
            box(c, 231, 0, 237, 248, BLACK);
            int start = 1 + introLine * 17;
            box(c, 232, start, 236, start + 179, WHITE);
            return;
        }
        if (mode == Mode.LOAN) { drawLoan(c); return; }
        if (skin == null) skin = new OrgCalcSkin(ui);
        long left = release - System.nanoTime();
        if (left > 0) ui.activity().getWindow().getDecorView().postDelayed(ui::refresh, left / 1_000_000 + 1);
        else pressed = "";
        boolean scientific = mode == Mode.SCIENTIFIC;
        int bottom = scientific ? 124 : 125;
        box(c, 2, 2, 238, bottom, BLACK);
        box(c, 3, 3, 237, bottom - 1, WHITE);
        for (int x = 4; x < 237; x += 2) box(c, x, 21, x + 1, 22, BLACK);
        if (scientific) drawScientific(c);
        else drawStandard(c);
    }

    private void number(Canvas c, String text, int y, int color) {
        ui.lcd(c, text, MenuType.ROW, 227, y, 195, color, RIGHT);
    }

    private void drawStandard(Canvas c) {
        if (!math.memory.isEmpty()) ui.lcd(c, "M", MenuType.DETAIL, 8, 18, 30, BLACK, LEFT);
        boolean done = !math.result.isEmpty();
        if (!math.op.isEmpty()) {
            number(c, math.left, done ? 50 : 82, BLACK);
            ui.lcd(c, math.op.equals("/") ? "÷" : math.op, MenuType.ROW, 19, done ? 82 : 114, 22, BLACK, CENTER);
        }
        if (!math.canClear()) number(c, "0", 114, 0xff888888);
        else number(c, math.entry, done ? 82 : 114, BLACK);
        if (done) {
            box(c, 10, 90, 231, 91, BLACK);
            ui.lcd(c, "=", MenuType.ROW, 19, 114, 22, BLACK, CENTER);
            number(c, math.result, 114, BLACK);
        }
        if (extra) skin.grid(c, EXTRA, function, 4, 180, pressed);
        else skin.pad(c, pressed);
    }

    private void drawScientific(Canvas c) {
        ui.lcd(c, sci.degrees ? "DEG" : "RAD", MenuType.DETAIL, 9, 18, 48, BLACK, LEFT);
        if (!sci.memory.isEmpty()) ui.lcd(c, "M", MenuType.DETAIL, 60, 18, 24, BLACK, LEFT);
        if (sci.unmatched() > 0) ui.lcd(c, "()", MenuType.DETAIL, 94, 18, 24, BLACK, LEFT);
        ArrayList<String> lines = new ArrayList<>();
        String line = "";
        for (String token : sci.term) {
            if (!line.isEmpty() && ui.width(line + token, 24, false) > 226) {
                lines.add(line);
                line = "";
            }
            line += token;
        }
        lines.add(line);
        boolean done = !sci.result.isEmpty();
        int count = done ? 3 : 4;
        scroll = done ? 0 : Math.min(scroll, Math.max(0, lines.size() - count));
        int start = Math.max(0, lines.size() - count - scroll);
        if (!done && start > 0) skin.status(c, false);
        if (scroll > 0) skin.status(c, true);
        for (int i = start; i < lines.size() - scroll; i++)
            ui.lcd(c, lines.get(i), MenuType.ROW, 6, 43 + (i - start) * 24, 230, BLACK, LEFT);
        if (done) {
            box(c, 7, 100, 233, 101, BLACK);
            ui.lcd(c, "=", MenuType.ROW, 8, 120, 22, BLACK, LEFT);
            number(c, sci.result, 120, BLACK);
        }
        skin.grid(c, SCI, button, 2, 126, pressed);
        box(c, 234, 126, 238, 246, WHITE);
        int y = button < 16 ? 126 : 202;
        box(c, 234, y, 238, y + 44, BLACK);
    }

    private void drawLoan(Canvas c) {
        String theme = ui.prefs().getString("theme", "Blue Impressions");
        for (int i = 0; i < 4; i++) {
            int y = i * 62;
            ui.lcd(c, OrgCalcLoan.LABELS[i] + ":", MenuType.DETAIL, 1, y + 22, 234, ui.ink(), LEFT);
            ui.art(c, "themes/" + theme + "/form.png", 1, y + 27, 223, 34);
            String value = loan.values[i];
            ui.lcd(c, value, MenuType.ROW, 5, y + 52, 214, ui.ink(), LEFT);
            if (i == loan.row) {
                int cursor = Math.round(ui.width(value.substring(0, loan.cursor), 24, false)) + 4;
                box(c, cursor, y + 30, cursor + 2, y + 57, BLACK);
            }
        }
    }
}
