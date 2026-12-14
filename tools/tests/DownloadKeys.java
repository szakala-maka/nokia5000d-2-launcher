package org.retro.nokia;

import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import static android.view.KeyEvent.*;
import static org.retro.nokia.DownloadApp.View.*;

/** Exercise the actual controller with the API 36 stubs, no Android runtime or handoffs. */
public final class DownloadKeys {
    private static final Map<String, Boolean> prefs = new HashMap<>();
    private static final Map<String, Runnable> actions = new LinkedHashMap<>();
    private static final List<String> opened = new ArrayList<>();
    private static Runnable confirm;
    private static Consumer<String> edit;
    private static String info;
    private static int backs;
    private static DownloadApp app;
    private static final int OK = KEYCODE_DPAD_CENTER, BACK = KEYCODE_SOFT_RIGHT,
            LEFT = KEYCODE_DPAD_LEFT, RIGHT = KEYCODE_DPAD_RIGHT, DOWN = KEYCODE_DPAD_DOWN;

    @SuppressWarnings("unchecked")
    private static <T> T stub(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (self, method, args) -> switch (method.getName()) {
                    case "prefs" -> stub(SharedPreferences.class);
                    case "getBoolean" -> prefs.getOrDefault((String)args[0], (Boolean)args[1]);
                    case "edit" -> {
                        if (args == null) yield stub(SharedPreferences.Editor.class);
                        edit = (Consumer<String>)args[3];
                        yield null;
                    }
                    case "putBoolean" -> { prefs.put((String)args[0], (Boolean)args[1]); yield self; }
                    case "options", "menu" -> {
                        actions.clear();
                        ((Runnable)args[args.length - 1]).run();
                        yield null;
                    }
                    case "item" -> { actions.put((String)args[0], (Runnable)args[args.length - 1]); yield null; }
                    case "info" -> { info = (String)args[1]; yield null; }
                    case "confirm" -> { confirm = (Runnable)args[1]; yield null; }
                    case "back" -> { backs++; yield null; }
                    case "apply", "refresh", "note", "soft" -> null;
                    default -> throw new AssertionError(method);
                }));
    }

    private static DownloadApp create() {
        return new DownloadApp(stub(Ui.class), () -> opened.add("Downloads"),
                () -> opened.add("Store"), opened::add);
    }

    private static void press(int... keys) {
        for (int k : keys) if (!app.key(k)) throw new AssertionError(k);
    }

    private static void option(String label) {
        press(KEYCODE_SOFT_LEFT);
        if (!actions.containsKey(label)) throw new AssertionError(actions.keySet());
        actions.get(label).run();
    }

    private static void check(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }

    public static void main(String[] args) {
        app = create();
        press(OK, OK);
        check(DISCLAIMER, app.view);
        press(BACK);
        check(1, backs);
        app = create();
        press(OK);
        check(WELCOME, app.view);
        press(OK, OK, OK);
        check(DownloadApp.OFFLINE, info);
        check(TABS, app.view);
        check(0, opened.size());
        app = create();
        press(OK);
        check(LATEST, app.view);
        press(BACK, OK);
        edit.accept("  ");
        check("Fill in at least one keyword", info);
        press(OK);
        edit.accept("nothing");
        check("No matches found. Try again.", info);
        press(OK);
        edit.accept("NOKia");
        check(5, app.rows.size());
        press(KEYCODE_DPAD_UP);
        check(4, app.position());
        option("Search");
        edit.accept("no match");
        check(4, app.position());
        check(5, app.rows.size());
        option("Search");
        edit.accept("sNAke games");
        check(RESULTS, app.view);
        check(1, app.rows.size());
        press(OK);
        check(DETAILS, app.view);
        check("Open", app.keys()[1]);
        option("Add to My favourites");
        check(false, app.favourite(app.selected()));
        confirm.run();
        check(true, app.favourite(app.selected()));
        press(BACK, BACK, LEFT, OK);
        check("Downloads", opened.get(0));
        app = create();
        press(OK, BACK, LEFT, DOWN, OK);
        check(FAVOURITES, app.view);
        check("Snake III", app.selected().label);
        press(OK, OK);
        check("Snake III", opened.get(1));
        option("Remove favourite");
        confirm.run();
        check(FAVOURITES, app.view);
        check(0, app.rows.size());
        press(OK, DOWN, BACK, DOWN, OK);
        check(true, info.contains(DownloadApp.OFFLINE));
        press(RIGHT, RIGHT);
        opened.clear();
        for (int tab = 0; tab < 2; tab++) {
            for (int i = 0; i < 3; i++) press(OK, OK, BACK, DOWN);
            press(RIGHT);
        }
        check(List.of("Backgammon II", "City Bloxx", "Snake III", "Calculator", "Converter", "Opera Mini"), opened);
        option("Refresh");
        check(DownloadApp.OFFLINE, info);
        check(6, opened.size());
        option("Android store");
        check("Store", opened.get(6));
        confirm = null;
        press(BACK);
        if (confirm == null) throw new AssertionError("Missing exit confirmation");
        option("Settings");
        actions.get("Ask before exiting").run();
        int before = backs;
        press(BACK);
        check(before + 1, backs);
        System.out.println("Download! launch, tabs, search, favourites, details, callbacks and exit passed");
    }
}
