package org.retro.nokia;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Calc2 standard display. Keep the two operands for Clear after an equals. */
final class OrgArithmetic {
    String left = "", op = "", entry = "", result = "", memory = "";

    String display() { return !result.isEmpty() ? result : entry.isEmpty() ? "0" : entry; }
    boolean waitingForOperand() { return !op.isEmpty() && entry.isEmpty(); }
    boolean canClear() { return !op.isEmpty() || !entry.isEmpty(); }
    String pending() { return op.isEmpty() ? "" : left + " " + op; }

    static String format(double value, int width) {
        if (!Double.isFinite(value)) throw overflow(width);
        BigDecimal n = BigDecimal.valueOf(value);
        int whole = Math.max(1, n.precision() - n.scale()) + (value < 0 ? 1 : 0);
        String s = n.setScale(Math.max(0, width - whole - 1), RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
        if (s.length() > width) throw overflow(width);
        return s;
    }

    static ArithmeticException overflow(int width) {
        return new ArithmeticException("Maximum result is " + width + " digits");
    }

    static double divide(double x, double y) {
        if (y == 0) throw new ArithmeticException("Cannot divide by zero");
        return x / y;
    }

    static double root(double x) {
        if (x < 0) throw new ArithmeticException("Number must be positive");
        return Math.sqrt(x);
    }

    static String append(String value, String digit, int limit) {
        if (value.length() >= limit) return value;
        if (digit.equals(".")) {
            if (value.contains(".") || value.length() + 1 == limit) return value;
            return value.isEmpty() ? "0." : value + ".";
        }
        return value.equals("0") ? digit : value + digit;
    }

    private void reset(String next) {
        left = op = result = "";
        entry = next;
    }

    private String evaluate() {
        double a = Double.parseDouble(left), b = Double.parseDouble(entry);
        return format(switch (op) {
            case "+" -> a + b;
            case "-" -> a - b;
            case "x" -> a * b;
            case "/" -> divide(a, b);
            default -> throw new IllegalStateException(op);
        }, 10);
    }

    void press(String key) {
        switch (key) {
            case "C" -> reset("");
            case "Del" -> {
                if (!result.isEmpty()) result = "";
                else if (waitingForOperand()) reset(left);
                else if (!entry.isEmpty()) {
                    entry = entry.substring(0, entry.length() - 1);
                    if (entry.equals("-")) entry = "";
                }
            }
            case "MS" -> {
                if (!entry.isEmpty()) memory = Double.parseDouble(display()) == 0 ? "" : display();
            }
            case "MR" -> {
                if (memory.isEmpty()) return;
                if (!result.isEmpty()) reset(memory);
                else entry = memory;
            }
            case "=" -> {
                if (!op.isEmpty() && !entry.isEmpty() && result.isEmpty()) {
                    result = evaluate();
                    entry = format(Double.parseDouble(entry), 10);
                }
            }
            case "+", "-", "x", "/" -> {
                if (!canClear()) return;
                if (!result.isEmpty()) left = result;
                else if (op.isEmpty()) left = format(Double.parseDouble(entry), 10);
                else if (!entry.isEmpty()) left = evaluate();
                op = key;
                entry = result = "";
            }
            case "±", "+/-", "%", "x²", "√", "1/x" -> {
                if (entry.isEmpty()) return;
                String value = display();
                double n = Double.parseDouble(value);
                String next = switch (key) {
                    case "%" -> format(n / 100, 10);
                    case "x²" -> format(n * n, 10);
                    case "√" -> format(root(n), 10);
                    case "1/x" -> format(divide(1, n), 10);
                    default -> n == 0 ? "0" : value.startsWith("-") ? value.substring(1) : "-" + value;
                };
                if (next.length() > 10) throw overflow(10);
                if (!result.isEmpty()) reset(next);
                else entry = next;
            }
            default -> {
                if (!result.isEmpty()) reset("");
                entry = append(entry, key, 10);
            }
        }
    }
}
