package org.retro.nokia;

import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Match the original Names, number and name overlays. Stop before Android writes or launches. */
public final class ContactActionsChecks {
    private static String prompt;
    private static final Map<String,Runnable> items = new LinkedHashMap<>();

    private static void expect(String... labels) {
        if (!new ArrayList<>(items.keySet()).equals(List.of(labels))) throw new AssertionError(items.keySet());
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) {
        Ui ui = (Ui) Proxy.newProxyInstance(Ui.class.getClassLoader(), new Class<?>[]{Ui.class},
                (self, method, values) -> {
                    switch (method.getName()) {
                        case "confirm", "note" -> prompt = (String) values[0];
                        case "refresh" -> {}
                        case "menu", "compact" -> { items.clear(); ((Runnable) values[1]).run(); }
                        case "item" -> items.put((String) values[0], (Runnable) values[values.length - 1]);
                        case "prefs" -> {
                            return Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),
                                    new Class<?>[]{SharedPreferences.class}, (p, m, a) -> {
                                        if (!m.getName().equals("getString")) throw new AssertionError(m);
                                        return "5550";
                                    });
                        }
                        default -> throw new AssertionError(method);
                    }
                    return null;
                });
        ContactActions actions = new ContactActions(ui, new Comms(ui), () -> { throw new AssertionError(); });
        ContactActions.Contact contact = new ContactActions.Contact("Test", "5551", "key", "1", null);
        ContactActions.Marks marks = new ContactActions.Marks();
        actions.names(items::put, contact, marks);
        expect("Send message","Add new contact","Add new group","Edit contact","Delete contact",
                "Move contact","Copy contact","Mark","Mark all");
        items.get("Delete contact").run();
        check(prompt.equals("Contact unavailable"));
        items.get("Mark").run();
        check(marks.marked("key") && !marks.marked("other"));
        items.get("Mark all").run();
        check(marks.full() && marks.marked("other"));
        marks.toggle("other");
        check(!marks.full() && !marks.marked("other") && marks.marked("key"));
        marks.setAll(false);
        check(marks.icon("key") == null);
        items.clear();
        actions.names(items::put, null, marks);
        expect("Add new contact","Add new group");
        items.clear();
        actions.details(items::put, contact, true, () -> {}, () -> {});
        expect("Add detail","Add image","Edit","Delete contact","Send business card");
        items.get("Send business card").run();
        check(prompt.contains("Test"));
        items.get("Add detail").run();
        expect("Number","E-mail address","Web address","Company","Job title","Formal name",
                "Nickname","Postal address","User ID","Birthday","Note","Image");
        items.clear();
        actions.details(items::put, contact, false, () -> {}, () -> {});
        expect("Add detail","Send message","Add image","Edit","Delete","View","Set as default",
                "Change type","Copy number","Send business card","Use number","Speed dial","Edit number");
        items.get("Speed dial").run();
        expect("2","3","4","5","6","7","8","9");
        items.get("5").run();
        check(prompt.equals("Replace 5550 with 5551 on key 5?"));
        System.out.println("Contact actions passed");
    }
}
