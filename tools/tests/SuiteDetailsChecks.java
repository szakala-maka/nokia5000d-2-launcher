package org.retro.nokia;

import android.view.KeyEvent;
import java.io.DataInputStream;
import java.io.FileInputStream;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Offline Details checks using the 03.50 row advances, without an Android runtime. */
public final class SuiteDetailsChecks {
    private static final int[] advance = new int[65536];
    private static final List<String> lines = new ArrayList<>();
    private static int backs;

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError(lines);
    }

    private static final Ui ui = (Ui) Proxy.newProxyInstance(Ui.class.getClassLoader(),
            new Class<?>[]{Ui.class}, (self, method, args) -> {
                switch (method.getName()) {
                    case "ink" -> { return 0xffcecfce; }
                    case "lcd" -> {
                        check(args[2].equals(MenuType.ROW) && args[3].equals(2));
                        check(args[4].equals(24 + lines.size() * 28));
                        lines.add((String) args[1]);
                    }
                    case "art" -> {}
                    case "back" -> backs++;
                    default -> throw new AssertionError(method);
                }
                return null;
            });

    private static void page(SuiteDetails panel, String text) {
        lines.clear();
        panel.render(null);
        check(String.join("|", lines).equals(text));
    }

    private static void verify(String name, String size, String title, String... pages) {
        SuiteDetails panel = new SuiteDetails(ui, name, size, s -> s.chars().map(c -> advance[c]).sum());
        panel.h = 248;
        check(panel.title().equals(title) && Arrays.equals(panel.keys(), new String[]{"", "", "Back"}));
        int before = backs;
        for (String text : pages) {
            page(panel, text);
            panel.key(KeyEvent.KEYCODE_DPAD_DOWN);
        }
        page(panel, pages[0]);
        panel.key(KeyEvent.KEYCODE_DPAD_UP);
        page(panel, pages[pages.length - 1]);
        panel.key(KeyEvent.KEYCODE_DPAD_CENTER);
        check(backs == before);
        panel.key(KeyEvent.KEYCODE_SOFT_RIGHT);
        check(backs == before + 1);
    }

    private static void suite(String name, String kb, String version, String... more) {
        String[] pages = new String[1 + more.length];
        pages[0] = "Name:|" + name + "|Size:|" + kb + " kB|Created:|01-01-2007 12:00|Version:|" + version;
        System.arraycopy(more, 0, pages, 1, more.length);
        verify(name, null, name, pages);
    }

    public static void main(String[] args) throws Exception {
        try (DataInputStream in = new DataInputStream(new FileInputStream("app/src/main/assets/font/menu.bin"))) {
            check(in.readInt() == 0x4c434431);
            for (int face = 0; face < MenuType.ROW; face++) in.skipNBytes(11L * in.readUnsignedShort());
            for (int n = in.readUnsignedShort(); n > 0; n--) {
                char ch = in.readChar();
                in.skipNBytes(8);
                advance[ch] = in.readUnsignedByte();
            }
        }
        String unsigned = "Vendor:|Nokia|Certificate:|No";
        String signed = "Vendor:|Nokia|Certificate:|Yes|Organisation:|Nokia|Country code:|Not available";
        suite("Backgammon II", "264", "2.57", "Description:|Backgammon board|game|" + unsigned);
        suite("City Bloxx", "176", "1.0.25", unsigned);
        suite("Snake III", "243", "1.5", signed);
        suite("Converter", "86.3", "1.41", unsigned);
        suite("Download!", "386", "3.2.8", signed);
        suite("Opera Mini", "202", "4.0.10",
                "Description:|Opera Mini|Vendor:|Opera Software ASA|Certificate:|Yes|Organisation:|Nokia",
                "Country code:|Not available");
        verify("Games", "683 kB", "Games", "Name:|Games|Size:|683 kB|Created:|01-01-2007 00:00");
        verify("Collection", "675 kB", "Collection", "Name:|Collection|Size:|675 kB|Created:|01-01-2007 00:00");
        verify("New folder", "0 kB", "New folder", "Name:|New folder|Size:|0 kB|Created:|01-01-2007 00:00");
        String bookmark = "Title:|Nokia.com|Address:|http://ea.mobile.noki|a.com/ea/";
        verify("Nokia.com", "http://ea.mobile.nokia.com/ea/games", "Game downloads", bookmark + "games");
        verify("Nokia.com", "http://ea.mobile.nokia.com/ea/apps", "Application downloads", bookmark + "apps");
    }
}
