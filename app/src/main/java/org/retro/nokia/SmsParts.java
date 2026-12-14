package org.retro.nokia;

/** Only the indices still awaiting a successful sent callback need to survive process death. */
final class SmsParts {
    static final String SENT = "";
    static final String FAILED = "failed";

    static boolean valid(String recipient, String body) {
        return recipient != null && recipient.matches("\\+?[0-9]{1,64}")
                && body != null && body.length() <= 4000 && !body.trim().isEmpty();
    }

    static String pending(int count) {
        if (count < 1 || count > 255) throw new IllegalArgumentException();
        StringBuilder all = new StringBuilder(count);
        for (int i = 0; i < count; i++) all.append('1');
        return all.toString();
    }

    static String accept(String state, int part, boolean success) {
        if (part < 0 || part >= state.length() || state.charAt(part) != '1') return state;
        if (!success) return FAILED;
        StringBuilder next = new StringBuilder(state);
        next.setCharAt(part, '0');
        return next.indexOf("1") == -1 ? SENT : next.toString();
    }
}
