package org.retro.nokia;

import java.util.ArrayList;
import java.util.List;
import static org.retro.nokia.OrgArithmetic.*;

/** Editable scientific term. Each number stays a single token as digits are typed. */
final class OrgCalcScientific {
    final ArrayList<String> term = new ArrayList<>();
    boolean degrees = true;
    String result = "", memory = "";

    int unmatched() {
        int depth = 0;
        for (String token : term) {
            if (token.endsWith("(")) depth++;
            if (token.equals(")")) depth--;
        }
        return depth;
    }

    private static boolean number(String s) {
        return !s.isEmpty() && (Character.isDigit(s.charAt(0)) || s.equals("π")
                || (s.startsWith("-") && s.length() > 1));
    }

    private static double value(String s) {
        return s.equals("π") ? Math.PI : s.equals("-π") ? -Math.PI : Double.parseDouble(s);
    }

    private String last() { return term.isEmpty() ? "" : term.get(term.size() - 1); }
    private String pop() { return term.remove(term.size() - 1); }

    private void clear() {
        result = "";
        term.clear();
    }

    private boolean operand() {
        return number(last()) || last().equals(")") || last().equals("!");
    }

    private void del() {
        if (!result.isEmpty()) { result = ""; return; }
        if (term.isEmpty()) return;
        String token = pop();
        if (number(token) && token.length() > (token.startsWith("-") ? 2 : 1))
            term.add(token.substring(0, token.length() - 1));
    }

    void press(String key) {
        if (key.equals("C")) { clear(); return; }
        if (key.equals("Del")) { del(); return; }
        if (key.equals("MS")) {
            String s = result.isEmpty() ? last() : result;
            if (s.equals(")") && term.size() >= 3 && term.get(term.size() - 3).equals("("))
                s = term.get(term.size() - 2);
            if (number(s)) memory = value(s) == 0 ? "" : s;
            return;
        }
        if (key.equals("MR") && memory.isEmpty()) return;
        if (key.equals("=")) {
            if (term.isEmpty() || !result.isEmpty()) return;
            if (unmatched() != 0) throw new ArithmeticException("Term contains unmatched parentheses");
            result = format(new Parser(term, degrees).evaluate(), 15);
            return;
        }
        // Reserve space for closing parentheses, including ones implicit in functions.
        ArrayList<String> previous = new ArrayList<>(term);
        String oldResult = result;
        try {
            edit(key);
            if (term.size() + unmatched() > 100)
                throw new ArithmeticException("Maximum term length reached. Delete some of the term to continue calculation.");
        } catch (ArithmeticException error) {
            term.clear();
            term.addAll(previous);
            result = oldResult;
            throw error;
        }
    }

    private void edit(String key) {
        boolean digit = key.length() == 1 && Character.isDigit(key.charAt(0));
        boolean function = switch (key) {
            case "√", "SIN", "COS", "TAN", "ASIN", "ACOS", "ATAN", "LN", "LOG" -> true;
            default -> false;
        };
        if (!result.isEmpty()) {
            String answer = result;
            clear();
            if (function || key.equals("(") || key.equals(")")) {
                term.add(function ? key + "(" : "(");
                term.add(answer);
                if (!key.equals("(")) term.add(")");
                return;
            }
            if (!digit && !key.equals("π") && !key.equals("MR")) term.add(answer);
        }
        if (function) {
            term.add(key + "(");
        } else if (digit || key.equals(".")) {
            if (last().endsWith("π")) return;
            String current = number(last()) ? pop() : "";
            term.add(append(current, key, 15));
        } else switch (key) {
            case "MR" -> {
                if (number(last())) pop();
                term.add(memory);
            }
            case "π" -> {
                if (last().equals("0")) pop();
                else if (number(last())) term.add("x");
                term.add("π");
            }
            case "(" -> term.add(key);
            case ")" -> { if (unmatched() > 0) term.add(key); }
            case "n!" -> { if (operand() && !last().equals("!")) term.add("!"); }
            case "±", "%" -> {
                if (!number(last()) || value(last()) == 0) return;
                String n = pop();
                if (key.equals("%")) n = format(value(n) / 100, 15);
                else n = n.startsWith("-") ? n.substring(1) : "-" + n;
                if (n.length() > 15) throw overflow(15);
                term.add(n);
            }
            case "1/x" -> {
                int i = term.size() - 5;
                if (i >= 0 && term.get(i).equals("(") && term.get(i + 1).equals("1")
                        && term.get(i + 2).equals("/") && number(term.get(i + 3)) && last().equals(")")) {
                    String n = term.get(i + 3);
                    term.subList(i, term.size()).clear();
                    term.add(n);
                } else if (number(last())) {
                    String n = pop();
                    term.add("("); term.add("1"); term.add("/"); term.add(n); term.add(")");
                } else {
                    term.add("1"); term.add("/");
                }
            }
            case "+", "-", "x", "/", "^", "x²" -> {
                if (!last().isEmpty() && !operand() && !last().endsWith("(")) pop();
                if (operand()) {
                    term.add(key.equals("x²") ? "^" : key);
                    if (key.equals("x²")) term.add("2");
                } else if (last().endsWith("(") && key.equals("-")) term.add("-");
            }
        }
    }

    /** Sum, product (including implicit multiplication), right-associative power, atom. */
    private static final class Parser {
        private final List<String> tokens;
        private final boolean degrees;
        private int index;

        Parser(List<String> tokens, boolean degrees) {
            this.tokens = tokens;
            this.degrees = degrees;
        }

        private String peek() { return index == tokens.size() ? "" : tokens.get(index); }
        private boolean take(String s) {
            if (!peek().equals(s)) return false;
            index++;
            return true;
        }

        double evaluate() {
            double n = sum();
            if (index != tokens.size()) throw new ArithmeticException("Unexpected symbol");
            return n;
        }

        private double sum() {
            double n = product();
            while (true) {
                if (take("+")) n += product();
                else if (take("-")) n -= product();
                else return n;
            }
        }

        private double product() {
            double n = power();
            while (true) {
                if (take("/")) n = divide(n, power());
                else if (take("x") || peek().endsWith("(") || number(peek())) n *= power();
                else return n;
            }
        }

        private double power() {
            if (take("-")) return -power();
            String s = peek();
            if (s.isEmpty()) throw new ArithmeticException("Unexpected end of term");
            index++;
            double n;
            if (number(s)) n = value(s);
            else if (s.endsWith("(")) {
                n = sum();
                if (!take(")")) throw new ArithmeticException("Term contains unmatched parentheses");
                n = apply(s.substring(0, s.length() - 1), n);
            } else throw new ArithmeticException("Unexpected symbol");
            if (take("!")) {
                if (n < 0 || n != Math.floor(n)) throw invalid("n!");
                if (n > 170) throw overflow(15);
                double factorial = 1;
                for (int i = 2; i <= n; i++) factorial *= i;
                n = factorial;
            }
            if (take("^")) {
                n = Math.pow(n, power());
                if (Double.isNaN(n)) throw invalid("^");
            }
            return n;
        }

        private ArithmeticException invalid(String name) {
            return new ArithmeticException("Invalid argument for function " + name);
        }

        private double apply(String name, double n) {
            double angle = degrees ? Math.toRadians(n) : n;
            double output = switch (name) {
                case "" -> n;
                case "√" -> root(n);
                case "SIN" -> Math.sin(angle);
                case "COS" -> Math.cos(angle);
                case "TAN" -> {
                    if (Math.abs(Math.cos(angle)) < 1e-15) throw invalid(name);
                    yield Math.tan(angle);
                }
                case "ASIN" -> Math.asin(n);
                case "ACOS" -> Math.acos(n);
                case "ATAN" -> Math.atan(n);
                case "LOG" -> Math.log10(n);
                case "LN" -> Math.log(n);
                default -> throw invalid(name);
            };
            if (!Double.isFinite(output)) throw invalid(name);
            return degrees && name.startsWith("A") ? Math.toDegrees(output) : output;
        }
    }
}
