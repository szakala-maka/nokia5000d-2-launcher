package org.retro.nokia;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import static org.retro.nokia.ConverterModel.Category.*;
import org.retro.nokia.ConverterModel.Category;
import org.retro.nokia.ConverterModel.Pair;

public final class ConverterTest {
    private static final ConverterModel m = new ConverterModel();
    private static int checks;

    private static void equal(Object expected, Object actual) {
        checks++;
        if (!expected.equals(actual))
            throw new AssertionError(m.active.label() + ": expected " + expected + ", got " + actual);
    }

    private static void type(String input) {
        for (char key : input.toCharArray()) m.input(key);
    }

    private static void check(Category c, int index, String input, String expected) {
        m.select(m.pairs(c).get(index));
        type(input);
        equal(expected, m.values[1]);
    }

    private static void imperial(Category c, String metric, String large, String mid, String small) {
        List<Pair> pairs = m.pairs(c);
        m.select(pairs.get(pairs.size()-1));
        type(metric);
        equal(large, m.values[1]);
        equal(mid, m.values[2]);
        equal(small, m.values[3]);
        m.move(1);
        type("*#" + large);
        equal(large, m.values[1]);
        m.move(1);
        type(mid);
        m.move(1);
        type(small.replace('.', '#'));
        equal(ConverterModel.format(Double.parseDouble(metric.replace('#', '.')), 5), m.values[0]);
    }

    public static void main(String[] args) {
        equal("Fahrenheit ↔ Celsius", m.active.label());
        int[] counts = {3,12,9,9,7,7,11,0};
        int total = 0;
        for (Category category : Category.values()) {
            equal(counts[category.ordinal()], m.pairs(category).size());
            for (Pair p : m.pairs(category)) {
                total++;
                equal(category == CURRENCY, p.changed != null);
                if (p.imperial()) continue;
                m.select(p);
                type("1");
                equal(ConverterModel.format(p.factor + p.shift, 5), m.values[1]);
                m.move(-1);
                equal("", m.values[0]);
                type("1");
                equal(ConverterModel.format((1 - p.shift) / p.factor, 5), m.values[0]);
            }
        }
        equal(58, total);
        check(TEMPERATURE, 0, "32", "0");
        check(TEMPERATURE, 0, "212", "100");
        check(TEMPERATURE, 0, "*40", "-40");
        check(TEMPERATURE, 0, "*459#67", "-273.15");
        type("1");
        equal("-----", m.values[1]);
        m.move(1);
        type("*273#15");
        equal("-459.67", m.values[0]);
        type("1");
        equal("-----", m.values[0]);
        check(TEMPERATURE, 1, "0", "-459.67");
        check(TEMPERATURE, 2, "273#15", "0");
        check(TEMPERATURE, 2, "*1", "-----");
        check(CURRENCY, 0, "100", "80.828");
        equal("12:00 17/06/2005", m.active.changed);
        check(COOKING, 4, "2", "4.73037");
        check(WEIGHT, 2, "10", "4.53592");
        check(LENGTH, 0, "1#5", "3.81");
        type("#");
        equal("1.5", m.values[0]);
        type("\b\b");
        equal("1", m.values[0]);
        type("**\b*");
        equal("", m.values[1]);
        type("#5");
        equal("-0.5", m.values[0]);
        equal("-1.27", m.values[1]);
        m.move(-1);
        type("2#54");
        equal("1", m.values[0]);
        check(LENGTH, 3, "10", "16.09344");
        check(AREA, 4, "10", "0.0386");
        check(VOLUME, 4, "1", "3.78541");
        check(VOLUME, 5, "1", "4.54609");
        check(WEIGHT, 0, "999999999999", "-----");
        equal(11, m.values[0].length());
        imperial(LENGTH, "0#3048", "0", "1", "0");
        imperial(LENGTH, "1#27", "1", "1", "2");
        imperial(VOLUME, "4#54609", "1", "0", "0");
        imperial(WEIGHT, "6#35029318", "1", "0", "0");
        check(WEIGHT, 8, "6#35029", "0");
        equal("15.99", m.values[3]); // truncated to fit the 98 px Imperial field
        m.select(m.pairs(LENGTH).get(6));
        m.move(-1);
        type("49#5");
        m.move(-1);
        equal("1", m.values[1]);
        equal("1", m.values[2]);
        equal("1.5", m.values[3]);
        equal("1.2573", m.values[0]);
        m.move(1);
        m.move(1);
        equal("[, , , ]", Arrays.toString(m.values));
        m.select(new Pair(LIFESTYLE, "A", "B", 2.5, "test"));
        type("5");
        equal("12.5", m.values[1]);
        m.move(1);
        type("5");
        equal("2", m.values[0]);

        Random random = new Random(362);
        String keys = "0123456789*#\b";
        for (Category c : Category.values()) {
            for (Pair p : m.pairs(c)) {
                m.select(p);
                for (int i = 0; i < 500; i++) {
                    int k = random.nextInt(keys.length()+2);
                    if (k < keys.length()) m.input(keys.charAt(k));
                    else m.move(k == keys.length() ? -1 : 1);
                    for (String value : m.values) {
                        if (value.isEmpty() || value.equals("-") || value.equals("-----")) continue;
                        equal(true, Double.isFinite(Double.parseDouble(value)));
                    }
                }
            }
        }
        System.out.println("Converter PASS: " + total + " pairs, " + checks + " checks");
    }
}
