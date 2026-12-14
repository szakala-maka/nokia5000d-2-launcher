package org.retro.nokia;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;

import static org.retro.nokia.ConverterModel.Category.*;

/** RM-362 03.50 Converter 1.41. Each row is an ordered conversion, not a base unit. */
final class ConverterModel {
    enum Category {
        TEMPERATURE("Temperature", "temp"), CURRENCY("Currency", "currency"),
        COOKING("Cooking", null), WEIGHT("Weight", "weight"), LENGTH("Length", "length"),
        AREA("Area", "area"), VOLUME("Volume", "volume"), LIFESTYLE("Lifestyle", null);

        final String label, image;
        Category(String label, String image) {
            this.label = label;
            this.image = image;
        }
    }

    static final class Pair {
        final Category category;
        final String[] units;
        final double factor, shift, minimum;
        final int middle, small;
        final String changed; // Only user-defined pairs and currencies are editable.

        Pair(Category category, String from, String to, double factor, String changed) {
            this(category, new String[]{from, to}, factor, 0, -1e12, 0, 0, changed);
        }

        private Pair(Category category, String[] units, double factor, double shift,
                     double minimum, int middle, int small, String changed) {
            this.category = category;
            this.units = units;
            this.factor = factor;
            this.shift = shift;
            this.minimum = minimum;
            this.middle = middle;
            this.small = small;
            this.changed = changed;
        }

        boolean imperial() { return units.length == 4; }
        String label() {
            return imperial() ? "Imperial ↔ " + units[0] : units[0] + " ↔ " + units[1];
        }
    }

    private final EnumMap<Category,List<Pair>> catalog = new EnumMap<>(Category.class);
    Pair active;
    int row;
    final String[] values = new String[4];
    static final String OVERFLOW = "-----";

    ConverterModel() {
        for (Category category : Category.values()) catalog.put(category, new ArrayList<>());
        // Original ordering, English labels and constants, including the historical rates.
        add(TEMPERATURE, "Fahrenheit", "Celsius", 0.5555555555555556, -17.77777777777778, -459.67);
        add(TEMPERATURE, "Kelvin", "Fahrenheit", 1.8, -459.67, 0.0);
        add(TEMPERATURE, "Kelvin", "Celsius", 1.0, -273.15, 0.0);

        add(CURRENCY, "Dollar (US)", "Euro", 0.80828);
        add(CURRENCY, "Pound (GB)", "Dollar (US)", 1.7936);
        add(CURRENCY, "Franc (CH)", "Dollar (US)", 0.79529);
        add(CURRENCY, "Yen", "Dollar (US)", 0.00903);
        add(CURRENCY, "Franc (CH)", "Euro", 0.64276);
        add(CURRENCY, "Franc (CH)", "Pound (GB)", 0.43526);
        add(CURRENCY, "Pound (GB)", "Euro", 1.45033);
        add(CURRENCY, "Yen", "Euro", 0.0073);
        add(CURRENCY, "Yen", "Pound (GB)", 0.00504);
        add(CURRENCY, "Dollar (US)", "Renminbi", 7.65403);
        add(CURRENCY, "Euro", "Renminbi", 10.2998);
        add(CURRENCY, "Yen", "Renminbi", 0.06291);

        add(COOKING, "Dram", "Millilitre", 3.696691211);
        add(COOKING, "Jigger", "Centilitre", 4.436029453);
        add(COOKING, "Gill (US)", "Decilitre", 1.1825927);
        add(COOKING, "Gill (UK)", "Decilitre", 1.420654);
        add(COOKING, "Cup (US)", "Decilitre", 2.3651854);
        add(COOKING, "Quart (US)", "Litre", 0.94635295);
        add(COOKING, "Quart (UK)", "Litre", 1.1365225);
        add(COOKING, "#2.5 can", "Litre", 0.828058831);
        add(COOKING, "#10 can", "Litre", 2.83905885);

        add(WEIGHT, "Grain", "Milligram", 64.79891);
        add(WEIGHT, "Ounce", "Gram", 28.349523125);
        add(WEIGHT, "Pound", "Kilogram", 0.45359237);
        add(WEIGHT, "Stone", "Kilogram", 6.35029318);
        add(WEIGHT, "Hundredweight (UK)", "Kilogram", 50.80234544);
        add(WEIGHT, "Hundredweight (US)", "Kilogram", 45.359237);
        add(WEIGHT, "Short ton (US)", "Ton", 0.90718474);
        add(WEIGHT, "Long ton (UK)", "Ton", 1.016046909);
        add(WEIGHT, "Kilogram", "Stone", 6.35029318, "Pound", 14, "Ounce", 16);

        add(LENGTH, "Inch", "Centimetre", 2.54);
        add(LENGTH, "Foot", "Metre", 0.3048);
        add(LENGTH, "Yard", "Metre", 0.9144);
        add(LENGTH, "Mile", "Kilometre", 1.609344);
        add(LENGTH, "Nautical mile", "Kilometre", 1.852);
        add(LENGTH, "League", "Kilometre", 4.82804417);
        add(LENGTH, "Metre", "Yard", 0.9144, "Foot", 3, "Inch", 12);

        add(AREA, "Square inch", "Square centimetre", 6.4516);
        add(AREA, "Square foot", "Square metre", 0.0929);
        add(AREA, "Square yard", "Square metre", 0.83613);
        add(AREA, "Square mile", "Square kilometre", 2.58999);
        add(AREA, "Hectare", "Square mile", 0.00386);
        add(AREA, "Acre", "Hectare", 0.40469);
        add(AREA, "Acre", "Square kilometre", 0.00405);

        add(VOLUME, "Fluid oz. (UK)", "Millilitre", 28.4130625);
        add(VOLUME, "Fluid ounce (US)", "Millilitre", 29.573529688);
        add(VOLUME, "Pint (US)", "Litre", 0.473176475);
        add(VOLUME, "Pint (UK)", "Litre", 0.56826125);
        add(VOLUME, "Gallon (US)", "Litre", 3.7854118);
        add(VOLUME, "Gallon (UK)", "Litre", 4.54609);
        add(VOLUME, "Cubic foot", "Cubic metre", 0.028316847);
        add(VOLUME, "Cubic foot", "Litre", 28.316846712);
        add(VOLUME, "Cubic inch", "Cubic centimetre", 16.387064069);
        add(VOLUME, "Cubic yard", "Cubic metre", 0.764554861);
        add(VOLUME, "Litre", "Gallon (UK)", 4.54609, "Pint (UK)", 8, "Fluid oz. (UK)", 20);
        select(pairs(TEMPERATURE).get(0));
    }

    List<Pair> pairs(Category category) { return catalog.get(category); }

    private void add(Category c, String from, String to, double factor) {
        pairs(c).add(new Pair(c, from, to, factor, c == CURRENCY ? "12:00 17/06/2005" : null));
    }

    private void add(Category c, String from, String to, double factor, double shift, double min) {
        pairs(c).add(new Pair(c, new String[]{from, to}, factor, shift, min, 0, 0, null));
    }

    private void add(Category c, String metric, String large, double factor,
                     String mid, int middle, String last, int small) {
        pairs(c).add(new Pair(c, new String[]{metric, large, mid, last},
                factor, 0, 0, middle, small, null));
    }

    void select(Pair pair) {
        active = pair;
        row = 0;
        Arrays.fill(values, "");
    }

    void move(int delta) {
        int previous = row;
        row = Math.floorMod(row + delta, active.units.length);
        if (row == 0 || previous == 0) {
            Arrays.fill(values, "");
        } else {
            // Moving within the Imperial side carries e.g. 13 inches into a foot and an inch.
            double small = number(3);
            double middle = number(2) + Math.floor(small / active.small);
            if (small >= active.small) {
                values[3] = format(small % active.small, 4);
                values[2] = format(middle, 0);
            }
            if (middle >= active.middle) {
                values[2] = format(middle % active.middle, 0);
                values[1] = format(number(1) + Math.floor(middle / active.middle), 0);
            }
            combine();
        }
    }

    void input(char key) {
        String s = values[row];
        switch (key) {
            case '*' -> {
                if (active.imperial()) return;
                s = s.startsWith("-") ? s.substring(1) : "-" + s;
            }
            case '#' -> {
                if (s.contains(".") || (active.imperial() && (row == 1 || row == 2))) return;
                s += s.isEmpty() || s.equals("-") ? "0." : ".";
            }
            case '\b' -> {
                if (s.isEmpty()) return;
                s = s.substring(0, s.length() - 1);
            }
            default -> {
                if (key < '0' || key > '9') return;
                s += key;
            }
        }
        if (width(s) > limit(row)) return;
        values[row] = s;
        if (active.imperial()) {
            if (row == 0) split();
            else combine();
        } else {
            values[1-row] = s.isEmpty() || s.equals("-") ? "" : convert(number(row));
        }
    }

    private double number(int i) {
        return values[i].isEmpty() ? 0 : Double.parseDouble(values[i]);
    }

    private String convert(double value) {
        double base = row == 0 ? value : active.factor == 0 ? 0 : (value - active.shift) / active.factor;
        if (!Double.isFinite(base) || base < active.minimum - 1e-10 || base > 1e12) return OVERFLOW;
        double result = row == 0 ? base * active.factor + active.shift : base;
        if (!Double.isFinite(result) || Math.abs(result) > 1e12) return OVERFLOW;
        return fit(format(result, 5), 1-row);
    }

    private void split() {
        if (values[0].isEmpty()) {
            Arrays.fill(values, "");
            return;
        }
        // Round once at the smallest subdivision before splitting to avoid 0 ft 12 in.
        double total = number(0) / active.factor * active.middle * active.small;
        if (total >= 1e6 * active.middle * active.small) {
            Arrays.fill(values, 1, 4, OVERFLOW);
            return;
        }
        long ticks = Math.round(total * 10000);
        long middle = ticks / (active.small * 10000L);
        values[1] = fit(Long.toString(middle / active.middle), 1);
        values[2] = Long.toString(middle % active.middle);
        values[3] = fit(format(ticks % (active.small * 10000L) / 10000d, 4), 3);
        if (OVERFLOW.equals(values[1])) Arrays.fill(values, 1, 4, OVERFLOW);
    }

    private void combine() {
        if (values[1].isEmpty() && values[2].isEmpty() && values[3].isEmpty()) {
            values[0] = "";
            return;
        }
        double large = number(1) + (number(2) + number(3) / active.small) / active.middle;
        values[0] = fit(format(large * active.factor, 5), 0);
    }

    static String format(double value, int places) {
        return BigDecimal.valueOf(value).setScale(places, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
    }

    // Sprite widths in pixels. Both layouts reserve one digit for the cursor.
    private static final int[] WIDTHS = {19,18,18,17,19,17,19,17,19,19,8,12};
    static int width(String s) {
        int width = 0;
        for (int i = 0; i < s.length(); i++) width += WIDTHS["0123456789.-".indexOf(s.charAt(i))];
        return width;
    }

    private int limit(int i) { return active.imperial() && i != 0 ? 98 : 209; }

    private String fit(String s, int i) {
        while (width(s) > limit(i)) {
            if (!s.contains(".")) return OVERFLOW;
            s = s.substring(0, s.length()-1);
        }
        if (s.contains(".")) {
            while (s.endsWith("0")) s = s.substring(0, s.length()-1);
            if (s.endsWith(".")) s = s.substring(0, s.length()-1);
        }
        return s;
    }
}
