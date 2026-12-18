package org.retro.nokia;

import org.retro.nokia.NokiaMediaPlayer.Order;

/** Run with the compiled player classes. No Android device or audio output needed. */
public final class PlayerChecks {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static void shuffled(int count, int start) {
        Order order = new Order(count, start, true);
        boolean[] played = new boolean[count];
        int current = start;
        for (int i = 0; i < count; i++) {
            check(current >= 0 && current < count && !played[current]);
            played[current] = true;
            int next = order.next(current, 1, false);
            if (i == count - 1) {
                check(next == -1);
                check(order.next(current, 1, true) == start);
                check(order.next(start, -1, true) == current);
            } else {
                check(order.next(next, -1, true) == current);
                current = next;
            }
        }
    }

    public static void main(String[] args) {
        check(new Order(0, -1, true).next(-1, 1, true) == -1);
        Order order = new Order(3, -1, false);
        check(order.next(-1, -1, true) == -1);
        check(order.next(0, 1, false) == 1);
        check(order.next(2, 1, false) == -1);
        check(order.next(2, 1, true) == 0);
        check(order.next(0, -1, true) == 2);
        for (int n = 1; n <= 16; n++)
            for (int start = 0; start < n; start++) shuffled(n, start);
        System.out.println("Player selection, skip, shuffle and repeat checks passed");
    }
}
