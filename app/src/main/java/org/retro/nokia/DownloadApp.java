package org.retro.nokia;

import android.content.SharedPreferences;
import android.text.InputType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static android.view.KeyEvent.*;
import static org.retro.nokia.DownloadApp.Entry.*;

/** Offline counterpart of Download! 3.2.8. The only handoffs are supplied by Menus. */
final class DownloadApp {
    private static final String SEEN = "download.welcomeSeen";
    private static final String ASK = "download.askExit";
    private static final String FAV = "download.favourite.";
    static final String OFFLINE = "Nokia's online catalogue is not connected. Only bundled content is available.";
    private static final String HELP =
            "Press left or right to browse categories. Scroll up or down and press the centre key for details.\n\n" +
            "Select Search to find bundled content by name, category or vendor. Use Options to add a favourite. " +
            "Open My items to view My favourites or Android Downloads.\n\n" + OFFLINE;

    // EJ manifests and installed sizes. Calculator is outside Collection, so use its JAR size.
    enum Entry {
        SEARCH("Search", "Bundled content", "icon_search"),
        GAMES("Games", "3 in phone", "art/250.png"),
        COLLECTIONS("Collections", "3 in phone", "art/340.png"),
        DOWNLOADS("My downloads", "Android Downloads", "icon_my_downloads"),
        FAVOURITES("My favourites", "Bookmarks", "icon_my_favourites"),
        SUBSCRIPTIONS("My subscriptions", "Service unavailable", "icon_my_subscriptions"),
        BACKGAMMON("Backgammon II", "265 kB", GAMES, "2.57", "Nokia"),
        BLOXX("City Bloxx", "177 kB", GAMES, "1.0.25", "Nokia"),
        SNAKE("Snake III", "244 kB", GAMES, "1.5", "Nokia"),
        CALCULATOR("Calculator", "72.3 kB", COLLECTIONS, "1.7", "Nokia"),
        CONVERTER("Converter", "87.0 kB", COLLECTIONS, "1.41", "Nokia"),
        OPERA("Opera Mini", "203 kB", COLLECTIONS, "4.0.10", "Opera Software ASA");

        final String label, detail, icon, version, vendor;
        final Entry category;

        Entry(String label, String detail, String image) {
            this.label = label;
            this.detail = detail;
            icon = image.startsWith("art/") ? image : "download/" + image + ".png";
            version = vendor = "";
            category = null;
        }

        Entry(String label, String size, Entry category, String version, String vendor) {
            this.label = label;
            this.category = category;
            this.version = version;
            this.vendor = vendor;
            detail = size;
            icon = "icons/" + label + ".png";
        }

        boolean matches(String[] terms) {
            String text = (label + " " + category.label + " " + vendor).toLowerCase(Locale.ROOT);
            for (String term : terms) if (!text.contains(term)) return false;
            return true;
        }
    }

    enum Tab {
        MAIN("Welcome to Download!", "download/icon_main.png", SEARCH, GAMES, COLLECTIONS),
        PLAY("Games", GAMES.icon, BACKGAMMON, BLOXX, SNAKE),
        APPS("Collections", COLLECTIONS.icon, CALCULATOR, CONVERTER, OPERA),
        ITEMS("My items", "download/icon_my_items.png", DOWNLOADS, FAVOURITES, SUBSCRIPTIONS);

        final String label, icon;
        final List<Entry> rows;

        Tab(String label, String icon, Entry... entries) {
            this.label = label;
            this.icon = icon;
            rows = Arrays.asList(entries);
        }
    }

    enum View { SPLASH, WELCOME, DISCLAIMER, LATEST, TABS, FAVOURITES, RESULTS, DETAILS }

    private final Ui ui;
    private final SharedPreferences prefs;
    private final Runnable downloads, store;
    private final Consumer<String> openSuite;
    View view = View.SPLASH;
    Tab tab = Tab.MAIN;
    private View list = View.TABS;
    private final int[] positions = new int[Tab.values().length];
    private int subPosition;
    private String keywords = "";
    List<Entry> rows = tab.rows;

    DownloadApp(Ui ui, Runnable downloads, Runnable store, Consumer<String> openSuite) {
        this.ui = ui;
        prefs = ui.prefs();
        this.downloads = downloads;
        this.store = store;
        this.openSuite = openSuite;
    }

    void open() { ui.panel(new DownloadFace(ui, this)); }

    String heading() {
        return switch (list) {
            case FAVOURITES -> "My favourites";
            case RESULTS -> "Search results";
            default -> tab.label;
        };
    }

    int position() { return list == View.TABS ? positions[tab.ordinal()] : subPosition; }
    Entry selected() { return rows.isEmpty() ? null : rows.get(position()); }
    boolean favourite(Entry entry) { return prefs.getBoolean(FAV + entry.name(), false); }

    String[] keys() {
        return switch (view) {
            case SPLASH -> new String[]{"", "", ""};
            case WELCOME -> new String[]{"", "OK", ""};
            case DISCLAIMER, LATEST -> new String[]{"", "Yes", "No"};
            case DETAILS -> new String[]{"Options", "Open", "Back"};
            default -> {
                Entry row = selected();
                String key = row == null ? "" : row == SEARCH ? "Search" : row.category == null ? "Open" : "Details";
                yield new String[]{"Options", key, view == View.TABS ? "Exit" : "Back"};
            }
        };
    }

    private void switchTab(Tab next) {
        tab = next;
        view = list = View.TABS;
        rows = tab.rows;
    }

    private void move(int delta) {
        if (rows.isEmpty()) return;
        int next = Math.floorMod(position() + delta, rows.size());
        if (list == View.TABS) positions[tab.ordinal()] = next;
        else subPosition = next;
    }

    private void filter(View destination, String query) {
        List<Entry> filtered = new ArrayList<>();
        String[] terms = query.toLowerCase(Locale.ROOT).split("\\s+");
        for (Entry entry : Entry.values()) {
            if (entry.category == null) continue;
            if (destination == View.FAVOURITES ? favourite(entry) : entry.matches(terms)) filtered.add(entry);
        }
        if (destination == View.RESULTS && filtered.isEmpty()) {
            ui.info("Search results", "No matches found. Try again.");
            return;
        }
        if (destination == View.RESULTS) keywords = query;
        subPosition = destination == View.FAVOURITES && destination == list
                ? Math.max(0, Math.min(subPosition, filtered.size() - 1)) : 0;
        view = list = destination;
        rows = filtered;
    }

    private void search() {
        ui.edit("Keywords", list == View.RESULTS ? keywords : "", InputType.TYPE_CLASS_TEXT, value -> {
            String text = value.trim();
            if (text.isEmpty()) {
                ui.info("Search", "Fill in at least one keyword");
                return;
            }
            filter(View.RESULTS, text);
            ui.refresh();
        });
    }

    private void select() {
        Entry row = selected();
        if (row == null) return;
        switch (row) {
            case SEARCH -> search();
            case GAMES -> switchTab(Tab.PLAY);
            case COLLECTIONS -> switchTab(Tab.APPS);
            case DOWNLOADS -> downloads.run();
            case FAVOURITES -> filter(View.FAVOURITES, "");
            case SUBSCRIPTIONS -> ui.info(row.label, "Service unavailable\n\n" + OFFLINE);
            default -> view = View.DETAILS;
        }
    }

    private void changeFavourite(Entry row) {
        boolean remove = favourite(row);
        String question = remove ? "Remove entry for '" + row.label + "'?" : "Add '" + row.label + "' to My favourites?";
        ui.confirm(question, () -> {
            prefs.edit().putBoolean(FAV + row.name(), !remove).apply();
            if (list == View.FAVOURITES) filter(View.FAVOURITES, "");
            ui.refresh();
            ui.note(remove ? "Entry removed" : "Added to My favourites");
        });
    }

    private void option(String label, Runnable action) {
        ui.item(label, () -> { ui.back(); action.run(); });
    }

    private void options() {
        Entry row = selected();
        ui.options(() -> {
            if (row != null && row.category != null) {
                option("Open", () -> openSuite.accept(row.label));
                option(favourite(row) ? "Remove favourite" : "Add to My favourites", () -> changeFavourite(row));
            }
            if (view == View.DETAILS) return;
            option("Search", this::search);
            option("Refresh", this::unavailable);
            option("Android store", store);
            option("Settings", this::settings);
            option("Help", () -> ui.info("Help", HELP));
            option("Application details", () -> ui.info("Application details",
                    "Download!\nVendor Nokia\nVersion 3.2.8\n387 kB\n\n" + OFFLINE));
            option("Exit", this::exit);
        });
    }

    private void settings() {
        ui.menu("Settings", () -> {
            boolean ask = prefs.getBoolean(ASK, true);
            ui.item("Ask before exiting", ask ? "Yes" : "No", () -> {
                prefs.edit().putBoolean(ASK, !ask).apply();
                ui.refresh();
            });
            ui.soft("", null, "Change");
        });
    }

    private void exit() {
        if (prefs.getBoolean(ASK, true)) ui.confirm("Exit application?\n\nDownload!", ui::back);
        else ui.back();
    }

    private void unavailable() { ui.info("Service unavailable", OFFLINE); }

    boolean key(int key) {
        boolean ok = key == KEYCODE_DPAD_CENTER;
        boolean back = key == KEYCODE_SOFT_RIGHT || key == KEYCODE_BACK;
        switch (view) {
            case SPLASH -> view = prefs.getBoolean(SEEN, false) ? View.LATEST : View.WELCOME;
            case WELCOME -> {
                if (ok) view = View.DISCLAIMER;
                else if (back) ui.back();
            }
            case DISCLAIMER -> {
                if (ok) {
                    prefs.edit().putBoolean(SEEN, true).apply();
                    view = View.LATEST;
                } else if (back) ui.back();
            }
            case LATEST -> {
                if (ok || back) view = View.TABS;
                if (ok) unavailable();
            }
            case DETAILS -> {
                if (back) view = list;
                else if (ok) openSuite.accept(selected().label);
                else if (key == KEYCODE_SOFT_LEFT) options();
            }
            default -> {
                if (ok) select();
                else if (back) {
                    if (view == View.TABS) exit();
                    else switchTab(tab);
                } else if (key == KEYCODE_SOFT_LEFT) options();
                else if (key == KEYCODE_DPAD_UP || key == KEYCODE_DPAD_DOWN)
                    move(key == KEYCODE_DPAD_UP ? -1 : 1);
                else if (view == View.TABS && (key == KEYCODE_DPAD_LEFT || key == KEYCODE_DPAD_RIGHT)) {
                    int next = tab.ordinal() + (key == KEYCODE_DPAD_LEFT ? -1 : 1);
                    switchTab(Tab.values()[Math.floorMod(next, Tab.values().length)]);
                } else return false;
            }
        }
        return true;
    }
}
