package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.ArrayList;
import java.util.function.ToIntFunction;
import static android.view.KeyEvent.*;

/** Applications > Options > Details on the 03.50 EJ handset. */
final class SuiteDetails extends NokiaForm {
    private static final int WIDTH = 222, LINE = 28;
    private final ArrayList<String> lines = new ArrayList<>();
    private final ToIntFunction<String> measure;
    private int page, pages = 1;

    // The guest reports different sizes in Details and the folder listing.
    private record Suite(String size, String version, String description, String vendor, boolean signed) {}

    private static Suite suite(String name) {
        return switch (name) {
            case "Backgammon II" -> new Suite("264 kB", "2.57", "Backgammon board game", "Nokia", false);
            case "City Bloxx" -> new Suite("176 kB", "1.0.25", null, "Nokia", false);
            case "Snake III" -> new Suite("243 kB", "1.5", null, "Nokia", true);
            case "Converter" -> new Suite("86.3 kB", "1.41", null, "Nokia", false);
            case "Download!" -> new Suite("386 kB", "3.2.8", null, "Nokia", true);
            case "Opera Mini" -> new Suite("202 kB", "4.0.10", "Opera Mini", "Opera Software ASA", true);
            default -> null;
        };
    }

    static void show(Home a, String name, String size) {
        a.panel(new SuiteDetails(a, name, size, s -> a.screen.type.measure(s, MenuType.ROW)));
    }

    static void show(Home a,String name,String size,long created) {
        if (created==0) { show(a,name,size); return; }
        a.panel(new SuiteDetails(a,name,size,s->a.screen.type.measure(s,MenuType.ROW),created));
    }

    SuiteDetails(Ui ui, String name, String size, ToIntFunction<String> measure) {
        this(ui,name,size,measure,0);
    }
    private SuiteDetails(Ui ui,String name,String size,ToIntFunction<String> measure,long created) {
        super(ui, created!=0 || !name.equals("Nokia.com") ? name :
                size.endsWith("/games") ? "Game downloads" : "Application downloads");
        this.measure = measure;
        if (created==0 && name.equals("Nokia.com")) {
            field("Title", name);
            field("Address", size);
            return;
        }
        Suite suite = created==0?suite(name):null;
        field("Name", name);
        field("Size", suite == null ? size : suite.size);
        field("Created", created!=0?new java.text.SimpleDateFormat("dd-MM-yyyy HH:mm",java.util.Locale.ROOT)
                .format(new java.util.Date(created)):suite == null ? "01-01-2007 00:00" : "01-01-2007 12:00");
        if (suite == null) return;
        field("Version", suite.version);
        if (suite.description != null) field("Description", suite.description);
        field("Vendor", suite.vendor);
        field("Certificate", suite.signed ? "Yes" : "No");
        if (suite.signed) {
            field("Organisation", "Nokia");
            field("Country code", "Not available");
        }
    }

    private void field(String label, String value) {
        lines.add(label + ":");
        if (measure.applyAsInt(value) <= WIDTH) {
            lines.add(value);
            return;
        }
        int start = 0;
        while (start < value.length()) {
            int end = start, space = -1;
            while (end < value.length()) {
                if (value.charAt(end) == ' ') space = end;
                int next = value.offsetByCodePoints(end, 1);
                if (end > start && measure.applyAsInt(value.substring(start, next)) > WIDTH) break;
                end = next;
            }
            if (end < value.length() && space > start) end = space;
            lines.add(value.substring(start, end));
            start = end;
            while (start < value.length() && value.charAt(start) == ' ') start++;
        }
    }

    public String[] keys() { return new String[]{"", "", "Back"}; }

    void render(Canvas c) {
        int rows = Math.max(1, h / LINE);
        pages = (lines.size() + rows - 1) / rows;
        page = Math.min(page, pages - 1);
        int start = page * rows;
        for (int i = start; i < Math.min(start + rows, lines.size()); i++)
            ui.lcd(c, lines.get(i), MenuType.ROW, 2, 24 + LINE * (i - start), WIDTH, ui.ink(), Paint.Align.LEFT);
        scrollbar(c, page, pages);
    }

    public boolean key(int key) {
        if (exit(key)) ui.back();
        else if (key == KEYCODE_DPAD_DOWN) page = (page + 1) % pages;
        else if (key == KEYCODE_DPAD_UP) page = (page + pages - 1) % pages;
        return true;
    }
}
