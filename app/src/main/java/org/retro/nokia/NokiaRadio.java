package org.retro.nokia;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.InputType;
import java.util.ArrayList;

import static android.view.KeyEvent.*;

/** Series 40 dial and local presets. Only the phone's radio app can receive FM. */
final class NokiaRadio extends NokiaMediaPanel {
    private static final String FREQUENCY = "radio.frequency", VOLUME = "radio.volume";
    private static final String ASKED = "radio.asked", EXPLAINED = "radio.explained";
    private static final String SLOT = "radio.slot.", NAME = "radio.name.";
    private static final int BLACK = 0xff000000;
    private final SharedPreferences prefs;
    private final RadioDial dial;
    private boolean on = true;
    private int pad;
    private final Runnable idle = () -> {
        pad = 0;
        if (!closed) ui.repaint();
    };

    NokiaRadio(Media media) {
        super(media, "Radio");
        prefs = ui.prefs();
        dial = new RadioDial(prefs.getInt(FREQUENCY, RadioDial.LOW), prefs.getInt(VOLUME, 4));
        for (int i = 1; i <= RadioDial.SLOTS; i++) dial.setStation(i, prefs.getInt(SLOT + i, 0));
    }

    public boolean fullScreen() { return true; }
    public String[] keys() { return new String[]{"Options", "", "Back"}; }

    boolean openStations;
    void begin() {
        if (openStations) { stationList(); return; }
        if (!prefs.getBoolean(ASKED, false)) ui.panel(new Search());
    }

    void release() { media.main.removeCallbacks(idle); }

    private void explain() {
        if (prefs.getBoolean(EXPLAINED, false)) return;
        prefs.edit().putBoolean(EXPLAINED, true).apply();
        ui.note("Use the phone's FM app to listen");
    }

    private void apps() {
        media.radioApps();
        explain();
    }

    private void tune(int value) {
        on = true;
        dial.frequency = value;
        prefs.edit().putInt(FREQUENCY, value).apply();
        explain();
        ui.repaint();
    }

    boolean handle(int key) {
        switch (key) {
            case KEYCODE_SOFT_LEFT -> {
                options();
                return true;
            }
            case KEYCODE_DPAD_CENTER -> {
                on = !on;
                pad = MediaFace.CENTRE;
            }
            case KEYCODE_DPAD_LEFT, KEYCODE_DPAD_RIGHT -> {
                boolean right = key == KEYCODE_DPAD_RIGHT;
                pad = right ? MediaFace.RIGHT : MediaFace.LEFT;
                dial.step(right ? 1 : -1);
                tune(dial.frequency);
            }
            case KEYCODE_DPAD_UP, KEYCODE_DPAD_DOWN -> {
                boolean up = key == KEYCODE_DPAD_UP;
                pad = up ? MediaFace.UP : MediaFace.DOWN;
                dial.adjust(up ? 1 : -1);
                prefs.edit().putInt(VOLUME, dial.volume).apply();
            }
            default -> { return false; }
        }
        media.main.removeCallbacks(idle);
        media.main.postDelayed(idle, 160);
        ui.repaint();
        return true;
    }

    private void options() {
        ui.compact("Radio", () -> {
            ui.item("Switch off", () -> { ui.back(); ui.back(); });
            if (!on) return; // Only Switch off is available on the paused guest screen.
            if (dial.empty()) ui.item("Save station", this::save);
            else ui.item("Stations", this::stations);
            ui.item("Search all stations", () -> { ui.back(); apps(); });
            ui.item("Set frequency", () -> { ui.back(); ui.panel(new Frequency()); });
            ui.item("Settings", this::apps);
        });
    }

    private String name(int slot) { return prefs.getString(NAME + slot, "Station"); }

    private static String number(int slot) { return slot < 10 ? "0" + slot : Integer.toString(slot); }

    private void save() {
        int slot = dial.find(0);
        if (slot == 0) {
            ui.note("Station list full");
            return;
        }
        dial.setStation(slot, dial.frequency);
        prefs.edit().putInt(SLOT + slot, dial.frequency).apply();
        ui.back();
    }

    private void stations() {
        ui.back();
        stationList();
    }

    private void stationList() {
        ui.compact("Stations", () -> {
            ArrayList<Integer> slots = new ArrayList<>();
            for (int i = 1; i <= RadioDial.SLOTS; i++) {
                int value = dial.station(i);
                if (value == 0) continue;
                slots.add(i);
                ui.item(number(i) + "  " + RadioDial.mhz(value) + "  " + name(i), () -> {
                    ui.back();
                    tune(value);
                });
            }
            if (dial.find(dial.frequency) == 0) ui.item("Save station", this::save);
            ui.soft("Options", () -> {
                int row = ui.selection();
                stationOptions(row < slots.size() ? slots.get(row) : 0);
            }, "Select");
        });
    }

    private void stationOptions(int slot) {
        ui.options(() -> {
            if (dial.find(dial.frequency) == 0) ui.item("Save station", () -> { ui.back(); save(); });
            if (slot == 0) return;
            ui.item("Rename", () -> {
                ui.back();
                ui.edit("Station name", name(slot), InputType.TYPE_CLASS_TEXT, text -> {
                    String value = text.trim();
                    if (value.isEmpty() || value.codePointCount(0, value.length()) > 20) {
                        ui.note("Enter 1 to 20 characters");
                        return;
                    }
                    prefs.edit().putString(NAME + slot, value).apply();
                    ui.refresh();
                });
            });
            ui.item("Delete", () -> {
                ui.back();
                ui.confirm("Delete station " + number(slot) + "?", () -> {
                    dial.setStation(slot, 0);
                    prefs.edit().remove(SLOT + slot).remove(NAME + slot).apply();
                    if (dial.empty()) ui.back();
                    else ui.refresh();
                });
            });
        });
    }

    void render(Canvas c) {
        MediaFace.draw(ui, c, h, true, on, dial.volume == 0, dial.volume, pad);
        int slot = dial.find(dial.frequency);
        String label = !on ? "Radio off" : slot == 0 ? "Station" : name(slot);
        if (on && slot != 0) ui.lcd(c, number(slot), MenuType.DETAIL, 9, 76, 33, WHITE, Paint.Align.LEFT);
        int x = on && slot != 0 ? 44 : 9;
        MediaFace.detail(ui, c, label, x, 76, 231 - x, Paint.Align.LEFT);
        // The scale itself is in the screen bitmap. Only the 5 x 15 marker moves.
        int marker = dial.slider(), top = h - 130;
        for (int i = 0; i < 15; i++) {
            int gray = Math.max(156, 255 - 13 * i);
            box(c, marker, top + i, marker + 5, top + i + 1, BLACK | gray * 0x010101);
        }
        ui.lcd(c, "87.5", MenuType.TIME, 9, h - 94, 60, MediaFace.BLUE, Paint.Align.LEFT);
        ui.lcd(c, "108.0", MenuType.TIME, 231, h - 94, 60, MediaFace.BLUE, Paint.Align.RIGHT);
        MediaFace.detail(ui, c, RadioDial.mhz(dial.frequency), 120, h - 93, 90, Paint.Align.CENTER);
    }

    private abstract class Popup implements Ui.Panel {
        public String title() { return "Radio"; }
        public boolean overlay() { return true; }
        void line(Canvas c, String text, int baseline) {
            ui.lcd(c, text, MenuType.ROW, 10, baseline, 220, BLACK, Paint.Align.LEFT);
        }
    }

    private final class Search extends Popup {
        public String[] keys() { return new String[]{"", "Yes", "No"}; }

        public void draw(Canvas c, int width, int height) {
            int y = height - 131;
            ui.popup(c, y, 129);
            line(c, "Search automatically", y + 29);
            line(c, "for all available", y + 57);
            line(c, "stations?", y + 85);
        }

        public boolean key(int key) {
            boolean yes = OrgPanel.accept(key);
            if (!yes && !OrgPanel.exit(key)) return false;
            prefs.edit().putBoolean(ASKED, true).apply();
            ui.back();
            if (yes) apps();
            return true;
        }
    }

    private final class Frequency extends Popup {
        private final RadioDial.Entry entry = new RadioDial.Entry(dial.frequency);

        public String[] keys() { return new String[]{"", "OK", "Back"}; }

        public void draw(Canvas c, int width, int height) {
            int y = height - 133;
            ui.popup(c, y, 131);
            line(c, "Frequency:", y + 29);
            String whole = entry.integerText();
            int span = 13 * whole.length(), x = 89 + (39 - span) / 2;
            int left = entry.fraction ? x + span + 5 : x;
            box(c, left - 1, y + 98, left + (entry.fraction ? 13 : span), y + 125, 0xff69ceff);
            ui.lcd(c, whole, MenuType.ROW, x, y + 121, span, entry.fraction ? BLACK : WHITE, Paint.Align.LEFT);
            ui.lcd(c, ".", MenuType.ROW, x + span, y + 121, 5, BLACK, Paint.Align.LEFT);
            ui.lcd(c, entry.decimalText(), MenuType.ROW, x + span + 5, y + 121, 13,
                    entry.fraction ? WHITE : BLACK, Paint.Align.LEFT);
        }

        public boolean key(int key) {
            if (OrgPanel.exit(key)) {
                ui.back();
            } else if (OrgPanel.accept(key)) {
                if (!RadioDial.valid(entry.value())) {
                    entry.select(false);
                    ui.note("Enter 87.5 to 108.0 MHz");
                } else {
                    ui.back();
                    tune(entry.value());
                }
            } else {
                int digit = OrgPanel.digit(key);
                if (digit >= 0) entry.digit(digit);
                else switch (key) {
                    case KEYCODE_DPAD_LEFT, KEYCODE_DPAD_RIGHT -> entry.select(!entry.fraction);
                    case KEYCODE_PERIOD, KEYCODE_STAR, KEYCODE_POUND -> entry.select(true);
                    case KEYCODE_DPAD_UP, KEYCODE_DPAD_DOWN -> entry.adjust(key == KEYCODE_DPAD_UP ? 1 : -1);
                    default -> { return false; }
                }
                ui.repaint();
            }
            return true;
        }
    }
}
