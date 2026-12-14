package org.retro.nokia;

/** Standalone numerical regression. Compile with OrgArithmetic, OrgCalcScientific and OrgCalcLoan. */
public final class CalcRegression {
    private static int checks;
    private static void equal(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
        checks++;
    }

    private static void error(Runnable operation) {
        try { operation.run(); }
        catch (ArithmeticException expected) { checks++; return; }
        throw new AssertionError("Expected arithmetic error");
    }

    private static void science(String keys, String expected) {
        OrgCalcScientific sci = new OrgCalcScientific();
        for (String key : keys.split(" ")) sci.press(key);
        sci.press("=");
        equal(expected, sci.result);
    }

    private static void loan(int index, String amount, String rate, String months, String payment, String expected) {
        OrgCalcLoan loan = new OrgCalcLoan();
        String[] fields = {amount, rate, months, payment};
        for (int i = 0; i < fields.length; i++) loan.values[i] = fields[i];
        loan.move(index);
        loan.press("=");
        equal(expected, loan.values[index]);
    }

    public static void main(String[] args) {
        OrgArithmetic a = new OrgArithmetic();
        for (String k : "2 + 3 =".split(" ")) a.press(k);
        equal("5", a.display());
        a.press("Del");
        equal("3", a.display());
        equal("2 +", a.pending());
        for (String k : "Del 4 x 2 = MS C MR".split(" ")) a.press(k);
        equal("12", a.display());
        for (String k : "C 2 5 %".split(" ")) a.press(k);
        equal("0.25", a.display());
        for (String k : "√ 1/x x² ±".split(" ")) a.press(k);
        equal("-4", a.display());
        a.press("/");
        a.press("0");
        error(() -> a.press("="));
        equal("0", a.display());
        for (String k : "C 0 . 1 + . 2 =".split(" ")) a.press(k);
        equal("0.3", a.display());
        for (String k : "C 9 9 9 9 9 9 9 9 9 9 1".split(" ")) a.press(k);
        equal("9999999999", a.display());
        error(() -> a.press("x²"));

        science("2 + 3 x 4", "14");
        science("2 ^ 3 ^ 2", "512");
        science("2 ( 3 + 4 )", "14");
        science("SIN 3 0 )", "0.5");
        science("COS 9 0 )", "0");
        science("ASIN 1 )", "90");
        science("ATAN 1 )", "45");
        science("ACOS 0 )", "90");
        science("TAN 4 5 )", "1");
        science("5 n!", "120");
        science("LOG 1 0 0 ) + LN 1 )", "2");
        science("√ 9 ) x²", "9");
        science("2 1/x + 5 0 %", "1");
        science("2 MS + MR", "4");
        science("2 ± x²", "4");
        science("3 + 5 = x 2", "16");
        science("2 + 3 = Del Del 4", "6");
        error(() -> science("1 / 0", ""));
        error(() -> science("SIN 3 0", ""));
        error(() -> science("TAN 9 0 )", ""));
        error(() -> science("2 . 5 n!", ""));
        error(() -> science("LOG 0 )", ""));
        OrgCalcScientific rad = new OrgCalcScientific();
        rad.degrees = false;
        for (String k : "SIN π / 2 ) =".split(" ")) rad.press(k);
        equal("1", rad.result);

        loan(3, "100000", "6", "360", "", "599.55");
        loan(1, "100000", "", "360", "599.55", "6");
        loan(0, "", "12", "1", "1010", "1000");
        loan(2, "1000", "12", "", "1010", "1");
        error(() -> loan(2, "1000", "12", "", "9", ""));
        error(() -> loan(3, "1000", "0", "12", "", ""));
        System.out.println("Calculator checks passed: " + checks);
    }
}
