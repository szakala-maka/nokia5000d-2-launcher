package org.retro.nokia;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Four inline fields in loan.a order. Any field can be the unknown. */
final class OrgCalcLoan {
    static final String[] LABELS = {"Loan amount", "Annual interest rate (%)",
            "Loan period (months)", "Monthly installment"};
    private static final int[] LIMITS = {10, 5, 5, 10};
    final String[] values = {"", "", "", ""};
    int row, cursor;

    int remaining() { return LIMITS[row] - values[row].length(); }

    boolean ready() {
        for (int i = 0; i < 4; i++) if (i != row && values[i].isEmpty()) return false;
        return true;
    }

    void move(int delta) {
        row = (row + delta + 4) % 4;
        cursor = values[row].length();
    }

    void press(String key) {
        String s = values[row];
        switch (key) {
            case "C" -> { values[row] = ""; cursor = 0; }
            case "Del" -> {
                if (cursor > 0) {
                    values[row] = s.substring(0, cursor - 1) + s.substring(cursor);
                    cursor--;
                    if (values[row].equals(".")) values[row] = "";
                }
            }
            case "=" -> {
                if (!ready()) return;
                values[row] = solve();
                cursor = values[row].length();
            }
            default -> {
                if (key.equals(".") && s.contains(".")) return;
                if (key.equals(".") && cursor == 0) key = "0.";
                if (s.length() + key.length() > LIMITS[row]) return;
                values[row] = s.substring(0, cursor) + key + s.substring(cursor);
                cursor += key.length();
            }
        }
    }

    // Present value of a unit monthly payment. Stable at very small rates.
    private static double factor(double rate, double months) {
        return -Math.expm1(-months * Math.log1p(rate)) / rate;
    }

    private String solve() {
        double[] x = new double[4];
        for (int i = 0; i < 4; i++) {
            if (i == row) continue;
            x[i] = Double.parseDouble(values[i]);
            if (x[i] < 0) throw new ArithmeticException("Negative values not allowed");
            if (i == 1 && x[i] > 100) { x[i] = 100; values[i] = "100"; }
            if (i == 2 && x[i] < 1) { x[i] = 1; values[i] = "1"; }
            if (x[i] == 0) throw new ArithmeticException("Zero value not allowed");
        }
        double amount = x[0], rate = x[1] / 1200, months = x[2], payment = x[3];
        double result;
        switch (row) {
            case 0 -> result = payment * factor(rate, months);
            case 1 -> {
                if (payment * months < amount || payment * factor(100.0 / 1200, months) > amount)
                    throw new ArithmeticException("No interest rate between 0 and 100%");
                double lo = 0, hi = 100;
                for (int i = 0; i < 40; i++) {
                    double mid = (lo + hi) / 2;
                    if (payment * factor(mid / 1200, months) > amount) lo = mid;
                    else hi = mid;
                }
                result = (lo + hi) / 2;
            }
            case 2 -> {
                if (payment <= rate * amount)
                    throw new ArithmeticException("Monthly installment must exceed interest");
                result = -Math.log1p(-rate * amount / payment) / Math.log1p(rate);
            }
            default -> result = amount / factor(rate, months);
        }
        int places = row == 1 && result < 0.01 ? 3 : 2;
        return OrgArithmetic.format(BigDecimal.valueOf(result).setScale(places, RoundingMode.HALF_UP)
                .doubleValue(), LIMITS[row]);
    }
}
