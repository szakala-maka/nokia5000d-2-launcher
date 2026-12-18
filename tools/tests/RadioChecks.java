package org.retro.nokia;

import java.util.Locale;

/** Plain JDK regression checks for RadioDial and the Set frequency fields. */
public final class RadioChecks {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static RadioDial.Entry enter(String keys) {
        RadioDial.Entry e = new RadioDial.Entry(875);
        for (char key : keys.toCharArray()) {
            if (key == '.') e.select(true);
            else e.digit(key - '0');
        }
        return e;
    }

    private static void tuning() {
        RadioDial dial = new RadioDial(-1, 21);
        check(dial.frequency == 875 && dial.slider() == 9 && dial.volume == 10);
        dial.step(-1);
        check(dial.frequency == 1080 && dial.slider() == 224);
        dial.step(1);
        check(dial.frequency == 875);
        int last = 8;
        for (int f = 875; f <= 1080; f++) {
            check(dial.frequency == f && dial.slider() > last);
            last = dial.slider();
            check(enter(Integer.toString(f)).value() == f);
            check(enter(String.format(Locale.ROOT, "%04d", f)).value() == f);
            check(enter(RadioDial.mhz(f)).value() == f);
            dial.step(1);
        }
        check(dial.frequency == 875);
        for (int i = 0; i < 12; i++) dial.adjust(-1);
        check(dial.volume == 0);
        for (int i = 0; i < 12; i++) dial.adjust(1);
        check(dial.volume == 10);
    }

    private static void entry() {
        check(enter("").integerText().equals("087"));
        check(enter("9").integerText().equals("9"));
        check(enter("99").integerText().equals("99"));
        check(enter("99").value() == 995);
        check(enter("108").value() == 1080);
        check(RadioDial.mhz(1080).equals("108.0"));
        for (String keys : new String[]{"0", "86", "874", "0874", "1081", "1090", "9999"})
            check(!RadioDial.valid(enter(keys).value()));
        RadioDial.Entry e = enter("");
        e.select(true);
        e.adjust(-1);
        check(e.value() == 879);
        e.adjust(1);
        check(e.value() == 875);
        e.select(false);
        e.adjust(-1);
        check(e.value() == 1080);
        e.adjust(1);
        check(e.value() == 875);
    }

    private static void presets() {
        RadioDial dial = new RadioDial(987, 4);
        check(dial.empty() && dial.find(987) == 0);
        dial.setStation(1, 1081);
        check(dial.empty());
        for (int i = 1; i <= RadioDial.SLOTS; i++) {
            check(dial.find(0) == i);
            dial.setStation(i, 900 + i);
            check(dial.find(900 + i) == i);
        }
        check(dial.find(0) == 0 && !dial.empty());
        dial.setStation(2, 0);
        check(dial.find(0) == 2 && dial.find(902) == 0 && dial.station(3) == 903);
        dial.setStation(2, dial.frequency);
        check(dial.find(987) == 2);
    }

    public static void main(String[] args) {
        tuning();
        entry();
        presets();
        System.out.println("Radio dial, keypad and preset checks passed");
    }
}
