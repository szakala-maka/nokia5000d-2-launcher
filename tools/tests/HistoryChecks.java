package org.retro.nokia;

/** Desktop JVM checks for keypad search and the provider-independent paging contract. */
public final class HistoryChecks {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static void browse(int count) {
        int expected = 0;
        for (int page = 0; ; page++) {
            HistoryQuery<Integer> results = new HistoryQuery<>(page, "match");
            check(results.takeOffset() == 0);
            for (int n = 0; n < count * 2; n++) {
                int index = n;
                if (results.matches("", n % 2 == 0 ? "Match" : "Other")
                        && !results.add(() -> index)) break;
            }
            check(results.rows.size() <= HistoryQuery.SIZE);
            for (int row : results.rows) check(row == expected++ * 2);
            check(results.more == (expected < count));
            if (!results.more) break;
        }
        check(expected == count);
    }

    public static void main(String[] args) {
        for (int size : new int[]{0, 1, 23, 24, 25, 48, 50, 51, 101, 1000}) browse(size);
        HistoryQuery<Integer> next = new HistoryQuery<>(3, "");
        check(next.takeOffset() == 3 * HistoryQuery.SIZE);
        check(next.add(() -> 72) && next.rows.get(0) == 72);
        check(new HistoryQuery<>(0, "25423").person("", "Alice"));
        check(new HistoryQuery<>(0, "963").person("", "Zoë"));
        check(new HistoryQuery<>(0, "Mihai").matches("", "Hello MIHAI!"));
        check(new HistoryQuery<>(0, "Ștefan").person("", "Stefan"));
        check(new HistoryQuery<>(0, "1234").matches("+40 (12) 34-56", ""));
        check(!new HistoryQuery<>(0, "25423").matches("", "Alice"));
        check(!new HistoryQuery<>(0, "555123").person("", "Private number"));
        check(!new HistoryQuery<>(0, "%").matches("123", "test"));
        check(new HistoryQuery<>(0, "   ").matches("", ""));
        check(new HistoryQuery<>(0,"AD",true).prefix("555","Ad Tggm"));
        check(!new HistoryQuery<>(0,"T",true).prefix("555","Ad Tggm"));
        check(new HistoryQuery<>(0,"55",true).prefix("555",""));
        System.out.println("History checks passed");
    }
}
