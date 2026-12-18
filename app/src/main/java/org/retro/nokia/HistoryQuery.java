package org.retro.nokia;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** Apply paging after filtering and deduplication, even on providers ignoring query limits. */
final class HistoryQuery<T> {
    static final int SIZE = 24;
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    final List<T> rows = new ArrayList<>();
    private int skip;
    private final String term, digits;
    boolean more;
    String initialSearch;

    final boolean prefixOnly;
    HistoryQuery(int page,String search) { this(page,search,false); }
    HistoryQuery(int page,String search,boolean prefixOnly) {
        this.prefixOnly=prefixOnly;
        skip = page * SIZE;
        term = fold(search.trim());
        digits = CommsDial.normalize(term);
    }

    // Only for one-to-one lists, never use before deduplicating recipient or group rows.
    int takeOffset() {
        if (!term.isEmpty()) return 0;
        int offset = skip;
        skip = 0;
        return offset;
    }

    // One extra match tells us whether to offer Next without reading the whole folder.
    boolean add(Supplier<T> item) {
        if (skip > 0) skip--;
        else if (rows.size() == SIZE) more = true;
        else rows.add(item.get());
        return !more;
    }

    private static String fold(String text) {
        String normalized = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return MARKS.matcher(normalized).replaceAll("");
    }

    boolean matches(String number, String text) {
        if (term.isEmpty() || number.toLowerCase(Locale.ROOT).contains(term)) return true;
        if (!digits.isEmpty() && CommsDial.normalize(number).contains(digits)) return true;
        return fold(text).contains(term);
    }

    boolean prefix(String number,String name) {
        return fold(name.isEmpty()?number:name).startsWith(term);
    }

    boolean person(String number, String name) {
        if (matches(number, name)) return true;
        if (digits.isEmpty()) return false;
        String letters = fold(name);
        StringBuilder keys = new StringBuilder();
        for (int i = 0; i < letters.length(); i++) {
            char c = letters.charAt(i);
            if (c >= 'a' && c <= 'z') keys.append("22233344455566677778889999".charAt(c - 'a'));
        }
        return keys.indexOf(digits) >= 0;
    }
}
