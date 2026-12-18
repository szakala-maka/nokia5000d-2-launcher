package org.retro.nokia;

import java.util.Locale;

/** Local dial and preset slots. Frequencies are integer tenths of a MHz. */
final class RadioDial {
    static final int LOW = 875, HIGH = 1080, SLOTS = 20;
    private final int[] stations = new int[SLOTS + 1]; // Slots 01..20, zero means unsaved.
    int frequency, volume;

    RadioDial(int frequency, int volume) {
        this.frequency = valid(frequency) ? frequency : LOW;
        this.volume = Math.max(0, Math.min(10, volume));
    }

    static boolean valid(int value) { return value >= LOW && value <= HIGH; }

    static String mhz(int value) { return value / 10 + "." + value % 10; }

    void step(int direction) {
        frequency = LOW + Math.floorMod(frequency - LOW + direction, HIGH - LOW + 1);
    }

    void adjust(int direction) { volume = Math.max(0, Math.min(10, volume + direction)); }

    int slider() { return 9 + Math.round(215f * (frequency - LOW) / (HIGH - LOW)); }

    int station(int slot) { return stations[slot]; }

    void setStation(int slot, int value) { stations[slot] = valid(value) ? value : 0; }

    int find(int value) {
        for (int i = 1; i <= SLOTS; i++) if (stations[i] == value) return i;
        return 0;
    }

    boolean empty() {
        for (int i = 1; i <= SLOTS; i++) if (stations[i] != 0) return false;
        return true;
    }

    /** The popup edits a copy. Both 995 and 0995 enter 99.5 MHz. */
    static final class Entry {
        private int whole, tenth, digits;
        boolean fraction;

        Entry(int value) {
            whole = value / 10;
            tenth = value % 10;
        }

        int value() { return whole * 10 + tenth; }

        String integerText() {
            return digits > 0 ? Integer.toString(whole) : String.format(Locale.ROOT, "%03d", whole);
        }

        String decimalText() { return Integer.toString(tenth); }

        void select(boolean decimal) {
            fraction = decimal;
            digits = 0;
        }

        void digit(int n) {
            // The guest keeps the whole part highlighted after typing 99 or 108.
            if (fraction || digits == 3 || (digits > 0 && whole >= 87)) {
                tenth = n;
                select(false);
                return;
            }
            whole = digits == 0 ? n : whole * 10 + n;
            digits++;
            if (whole == 108) tenth = 0;
        }

        void adjust(int direction) {
            if (fraction && whole == 87) tenth = 5 + Math.floorMod(tenth - 5 + direction, 5);
            else if (fraction) tenth = Math.floorMod(tenth + direction, 10);
            else whole = 87 + Math.floorMod(whole - 87 + direction, 22);
            if (whole == 108) tenth = 0;
            if (whole == 87) tenth = Math.max(5, tenth);
            digits = 0;
        }
    }
}
