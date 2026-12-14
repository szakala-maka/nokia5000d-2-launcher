package org.retro.nokia;

import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import static android.view.KeyEvent.*;

/** JVM checks with the API 36 stub jar. Stop at the permission boundary. */
public final class ContactChecks {
    private static ContactForm form;
    private static String question, note, permission;
    private static Runnable yes;
    private static final Map<String, Runnable> options = new LinkedHashMap<>();
    private static final List<String> drawing = new ArrayList<>();
    private static final Ui ui = (Ui) Proxy.newProxyInstance(Ui.class.getClassLoader(),
            new Class<?>[]{Ui.class}, (self, method, args) -> {
                switch (method.getName()) {
                    case "prefs" -> {
                        return Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),
                                new Class<?>[]{SharedPreferences.class}, (p, m, a) -> a[1]);
                    }
                    case "ink" -> { return 0xffffffff; }
                    case "art" -> drawing.add(args[1] + " " + args[2] + " " + args[3] + " " + args[4] + " " + args[5]);
                    case "lcd" -> drawing.add(args[1] + " " + args[3] + " " + args[4]);
                    case "panel" -> form = (ContactForm) args[0];
                    case "options" -> { options.clear(); ((Runnable) args[0]).run(); }
                    case "item" -> options.put((String) args[0], (Runnable) args[1]);
                    case "note" -> note = (String) args[0];
                    case "confirm" -> { question = (String) args[0]; yes = (Runnable) args[1]; }
                    case "permit" -> permission = (String) args[0];
                    case "refresh", "back" -> { }
                    default -> throw new AssertionError(method);
                }
                return null;
            });

    private static void open(ContactEditor.Entry entry) {
        question = note = permission = null;
        yes = null;
        new ContactEditor(ui, null, null, entry).open();
    }

    private static void press(int... keys) {
        for (int k : keys) if (!form.key(k)) throw new AssertionError(k);
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) {
        int down = KEYCODE_DPAD_DOWN, ok = KEYCODE_DPAD_CENTER, clear = KEYCODE_SOFT_RIGHT;
        open(new ContactEditor.Entry("", 0, 0, 0, null));
        check(form.title().equals("New contact") && form.inputMode().equals("Abc"));
        check(form.counter().equals("50") && form.keys()[2].equals("Back"));
        form.h = 248;
        form.render(null);
        check(drawing.contains("Last name: 31 27") && drawing.contains("First name: 31 98"));
        check(drawing.contains("Mobile number: 31 169") && drawing.contains("Home number: 31 240"));
        check(drawing.contains("themes/Blue Impressions/bar.png 2 35 222 38"));
        check(drawing.contains("art/contact-mobile.png 5 151 22 22"));
        press(KEYCODE_DPAD_UP);
        drawing.clear();
        form.render(null);
        check(drawing.contains("themes/Blue Impressions/bar.png 2 208 222 38"));
        press(down);
        press(KEYCODE_6, KEYCODE_DPAD_RIGHT, KEYCODE_6);
        check(form.last().equals("Mm") && form.keys()[2].equals("Clear"));
        check(form.counter().equals("48") && form.inputMode().equals("abc"));
        press(down);
        check(form.inputMode().equals("Abc") && form.keys()[2].equals("Cancel"));
        press(KEYCODE_2, KEYCODE_2, down);
        check(form.first().equals("B") && form.inputMode().equals("123"));
        press(KEYCODE_1, KEYCODE_2, KEYCODE_3, KEYCODE_DPAD_LEFT, clear, KEYCODE_STAR, down);
        check(form.number().equals("+13") && form.home().isEmpty());
        press(KEYCODE_STAR, ok);
        check(note.equals("Invalid home number") && question == null);
        press(clear, KEYCODE_4, KEYCODE_4, ok);
        check(question.equals("Save new contact?\nB Mm\nMobile: +13\nHome: 44") && permission == null);
        yes.run();
        check(permission.equals(android.Manifest.permission.WRITE_CONTACTS));

        open(new ContactEditor.Entry("", 0, 0, 0, null));
        press(ok);
        check(note.equals("Enter a number") && question == null);
        press(down, KEYCODE_9, ok);
        check(question.equals("Save new contact?\nHome: 9"));
        press(down, KEYCODE_SOFT_LEFT);
        check(options.containsKey("Android editor"));
        options.get("Cancel").run();
        check(question.equals("Discard changes?"));
        for (int i = 0; i < 51; i++) form.type('x');
        check(form.last().length() == 50 && note.equals("Text full"));
        form.clearField();
        form.type(0x1f642);
        check(form.counter().equals("49"));
        press(clear);
        check(form.last().isEmpty());

        ContactEditor.Entry existing = new ContactEditor.Entry("123", 1, 2, 3, null);
        existing.last = "x".repeat(55);
        existing.first = " A ";
        open(existing);
        press(ok);
        check(note.equals("No changes") && question == null);
        press(down, down, clear, KEYCODE_4, down);
        check(form.last().equals(existing.last) && form.first().equals(existing.first));
        check(form.number().equals("124") && form.home().isEmpty() && form.inputMode().equals("abc"));
        existing.nameEditable = false;
        open(existing);
        press(down, KEYCODE_5, ok);
        check(form.inputMode().equals("123") && form.number().equals("1235"));
        check(question.startsWith("Update contact?") && question.endsWith("\n1235"));
        check(!form.type('Z') && form.last().equals(existing.last));
        System.out.println("Contact keypad, limits, validation, confirmation and edit scope passed");
    }
}
