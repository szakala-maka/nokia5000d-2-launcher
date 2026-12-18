package org.retro.nokia;

import android.content.SharedPreferences;
import android.provider.CallLog.Calls;
import android.view.KeyEvent;
import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Offline keypad checks. Never run call, send, save or Android handoff callbacks. */
public final class CallHistoryChecks {
    private static final Map<String,Runnable> items = new LinkedHashMap<>();
    private static final List<String> lines = new ArrayList<>();
    private static Ui.Panel panel;
    private static String prompt, clock = "24 h";
    private static int backs;

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static void expect(CallHistory.Entry entry, String... labels) {
        items.clear();
        entry.options();
        if (!new ArrayList<>(items.keySet()).equals(List.of(labels))) throw new AssertionError(items.keySet());
    }

    public static void main(String[] args) {
        SharedPreferences prefs = (SharedPreferences) Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),
                new Class<?>[]{SharedPreferences.class}, (self, method, values) -> {
                    if (!method.getName().equals("getString")) throw new AssertionError(method);
                    return switch ((String) values[0]) {
                        case "clock" -> clock;
                        case "display.order" -> "YYYY MM DD";
                        case "display.separator" -> "/";
                        default -> values[1];
                    };
                });
        Ui ui = (Ui) Proxy.newProxyInstance(Ui.class.getClassLoader(), new Class<?>[]{Ui.class},
                (self, method, values) -> {
                    switch (method.getName()) {
                        case "prefs" -> { return prefs; }
                        case "panel" -> panel = (Ui.Panel) values[0];
                        case "ink" -> { return 0xffcecfce; }
                        case "art" -> {
                            if (values[1].equals("art/665.png")) check(values[2].equals(3) && values[3].equals(2));
                        }
                        case "lcd" -> {
                            check(values[3].equals(30) && values[4].equals(24 + lines.size() * 28));
                            lines.add((String) values[1]);
                        }
                        case "item" -> items.put((String) values[0], (Runnable) values[1]);
                        case "note", "confirm" -> prompt = (String) values[0];
                        case "info" -> prompt = values[0] + "\n" + values[1];
                        case "back" -> backs++;
                        default -> throw new AssertionError(method);
                    }
                    return null;
                });
        Comms comms = new Comms(ui);
        CallHistory history = new CallHistory(ui, comms);
        CallHistory.Entry out = history.entry(Calls.OUTGOING_TYPE, "555", "555", 0, 0, false);
        check(out.icon().equals("art/459.png") && out.icon(true).equals("art/665.png"));
        check(out.label().equals("555") && out.detail().isEmpty());
        check(out.call() != null && out.open() == out.call());
        expect(out, "Call duration", "Send message", "View", "Edit number", "Save", "Add to contact", "Delete", "Call");
        items.get("Call duration").run();
        check(prompt.equals("Time of call not available") && backs == 0);
        items.get("View").run();
        check(panel.title().equals("Unnamed") && Arrays.equals(panel.keys(), new String[]{"", "", "Back"}));
        panel.key(KeyEvent.KEYCODE_DPAD_CENTER);
        panel.key(KeyEvent.KEYCODE_SOFT_LEFT);
        check(backs == 0);
        panel.key(KeyEvent.KEYCODE_SOFT_RIGHT);
        check(backs == 1);
        items.get("Add to contact").run();
        check(backs == 2 && prompt.contains("555") && prompt.contains("Android Contacts"));
        items.get("Delete").run();
        check(backs == 3 && prompt.contains("Android call history"));

        CallHistory.Entry missed = history.entry(Calls.MISSED_TYPE, "Timo", "55 51", 0, 0, true);
        check(missed.icon().equals("art/458.png") && missed.label().equals("Timo"));
        expect(missed, "Send message", "View", "Edit number", "Save", "Delete", "Call");
        items.get("View").run();
        check(panel.title().equals("Timo") && backs == 3);
        CallDetails view = (CallDetails) panel;
        view.h = 248;
        view.render(null);
        check(lines.equals(List.of("55 51")));
        items.get("Edit number").run();
        check(panel instanceof CommsDial dial && dial.only("5551") && backs == 4);

        long date = LocalDateTime.of(2026, 12, 18, 14, 5).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        CallHistory.Entry in = history.entry(Calls.INCOMING_TYPE, "5552", "5552", date, 3723, false);
        check(in.icon().equals("art/460.png") && in.detail().equals("2026/12/18 14:05"));
        expect(in, "Call duration", "Send message", "View", "Edit number", "Save", "Add to contact", "Delete", "Call");
        items.get("Call duration").run();
        check(prompt.equals("Call duration\n2026/12/18 14:05\n01:02:03") && backs == 4);
        clock = "12 h";
        check(CallHistory.date(ui, date).equalsIgnoreCase("2026/12/18 02:05 pm"));

        lines.clear();
        view = new CallDetails(ui, "Unnamed", "+123456789012345", null);
        view.h = 248;
        view.render(null);
        check(lines.equals(List.of("+12345678901234", "5")));

        for (String number : new String[]{null, "", "+", "-1", "-2", "-3", "555sender"}) {
            CallHistory.Entry hidden = history.entry(Calls.MISSED_TYPE, "Private number", number, 0, 0, false);
            check(hidden.call() == null);
            expect(hidden, "View", "Delete");
            hidden.open().run();
            check(panel instanceof CallDetails);
            panel.key(KeyEvent.KEYCODE_CALL);
        }
        comms.close();
        System.out.println("Call history passed");
    }
}
