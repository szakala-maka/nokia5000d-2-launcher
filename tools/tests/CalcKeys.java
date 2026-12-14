package org.retro.nokia;

import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import static android.view.KeyEvent.*;

/** Exercise the panel with Android keycodes on a JVM using the API 36 stub jar. */
public final class CalcKeys {
    private static final ArrayList<Runnable> actions = new ArrayList<>();
    private static <T> T stub(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (self, method, args) -> switch (method.getName()) {
                    case "prefs" -> stub(SharedPreferences.class);
                    case "getBoolean" -> false;
                    case "edit" -> stub(SharedPreferences.Editor.class);
                    case "putBoolean" -> self;
                    case "options" -> {
                        actions.clear();
                        ((Runnable)args[0]).run();
                        yield null;
                    }
                    case "item" -> { actions.add((Runnable)args[1]); yield null; }
                    case "info" -> throw new AssertionError(args[1]);
                    default -> null;
                }));
    }

    private static void press(OrgCalculator c, int... keys) {
        for (int k : keys) if (!c.key(k)) throw new AssertionError(k);
    }

    private static void check(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }

    public static void main(String[] args) {
        OrgCalculator c = new OrgCalculator(stub(Ui.class));
        int ok = KEYCODE_DPAD_CENTER, down = KEYCODE_DPAD_DOWN, right = KEYCODE_DPAD_RIGHT;
        press(c, KEYCODE_2, KEYCODE_DPAD_UP, KEYCODE_3, ok);
        check("5", c.math.result);
        press(c, KEYCODE_STAR, down, right, ok);
        check("5", c.math.memory);
        press(c, KEYCODE_SOFT_LEFT);
        actions.get(0).run();
        press(c, KEYCODE_STAR, down, ok, KEYCODE_3, KEYCODE_0, KEYCODE_DPAD_UP, right, ok,
                down, right, right, ok);
        check("0.5", c.sci.result);
        press(c, KEYCODE_SOFT_LEFT);
        actions.get(1).run();
        check("5", c.math.result);
        press(c, KEYCODE_SOFT_LEFT);
        actions.get(1).run();
        check("Instructions", c.title());
        press(c, ok, KEYCODE_1, KEYCODE_0, KEYCODE_0, KEYCODE_0, down, KEYCODE_1, KEYCODE_2,
                down, KEYCODE_1, down);
        check("Calculate", c.keys()[1]);
        press(c, ok);
        check("1010", c.loan.values[3]);
        System.out.println("Standard, memory, scientific, mode switching and loan keypad checks passed");
    }
}
