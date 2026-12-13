package org.retro.nokia;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** Four-function pocket calculator with immediate execution. */
final class OrgArithmetic {
    private static final MathContext PRECISION = new MathContext(12, RoundingMode.HALF_UP);
    private BigDecimal left;
    private String operator = "";
    private String entry = "0";
    private boolean fresh = true, error;

    String display() { return entry; }

    boolean waitingForOperand() { return fresh && !operator.isEmpty(); }

    boolean canClear() { return !operator.isEmpty() || !entry.equals("0"); }

    String pending() {
        return operator.isEmpty() ? "" : format(left) + " " + operator;
    }

    private static String format(BigDecimal value) {
        BigDecimal stripped = value.stripTrailingZeros();
        if (Math.abs(stripped.scale()) > 999) throw new ArithmeticException();
        String plain = stripped.toPlainString();
        return plain.length() <= 15 ? plain : stripped.toString();
    }

    private void clear() {
        entry = "0";
        operator = "";
        fresh = true;
        error = false;
    }

    void press(String key) {
        if (error || key.equals("C")) clear();
        try {
            switch (key) {
                case "C" -> { }
                case "Del" -> {
                    if (waitingForOperand()) {
                        operator = "";
                        break;
                    }
                    entry = fresh ? "" : entry.substring(0, entry.length() - 1);
                    fresh = entry.isEmpty() || entry.equals("-");
                    if (fresh) entry = operator.isEmpty() ? "0" : format(left);
                }
                case "+/-" -> {
                    if (fresh && !operator.isEmpty()) entry = "0";
                    entry = entry.startsWith("-") ? entry.substring(1) : "-" + entry;
                    fresh = entry.contains("E");
                }
                case "%" -> {
                    BigDecimal part = new BigDecimal(entry).movePointLeft(2);
                    if (operator.equals("+") || operator.equals("-")) part = left.multiply(part, PRECISION);
                    entry = format(part);
                    if (!operator.isEmpty()) calculate(part);
                    operator = "";
                    fresh = true;
                }
                case "+", "-", "x", "/", "=" -> {
                    if (!operator.isEmpty() && !fresh) calculate(new BigDecimal(entry));
                    left = new BigDecimal(entry);
                    operator = key.equals("=") ? "" : key;
                    fresh = true;
                }
                default -> {
                    if (fresh) entry = "0";
                    fresh = false;
                    if (key.equals(".")) {
                        if (!entry.contains(".")) entry += ".";
                    } else if (entry.replace("-", "").replace(".", "").length() < 12) {
                        if (entry.equals("0") || entry.equals("-0")) entry = entry.replace("0", "");
                        entry += key;
                    }
                }
            }
        } catch (ArithmeticException bad) {
            clear();
            entry = "Error";
            error = true;
        }
    }

    private void calculate(BigDecimal right) {
        entry = format(switch (operator) {
            case "+" -> left.add(right, PRECISION);
            case "-" -> left.subtract(right, PRECISION);
            case "x" -> left.multiply(right, PRECISION);
            case "/" -> left.divide(right, PRECISION);
            default -> right;
        });
    }
}
