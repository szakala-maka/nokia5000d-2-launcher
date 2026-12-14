package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import org.retro.nokia.DownloadApp.Entry;
import org.retro.nokia.DownloadApp.Tab;
import org.retro.nokia.DownloadApp.View;

/** The suite uses a full-screen splash, then a canvas between the phone's title and softkeys. */
final class DownloadFace implements Ui.Panel {
    private static final int BLUE = 0xff011d63;
    private static final int TOP = 83, ROW = 42;
    private final Ui ui;
    private final DownloadApp app;
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final Runnable dismiss;
    private boolean started;
    private int first;

    DownloadFace(Ui ui, DownloadApp app) {
        this.ui = ui;
        this.app = app;
        dismiss = () -> {
            key(android.view.KeyEvent.KEYCODE_DPAD_CENTER);
            ui.refresh();
        };
    }

    public String title() {
        return switch (app.view) {
            case DISCLAIMER -> "Disclaimer";
            case DETAILS -> "Item details";
            default -> "Download!";
        };
    }

    public boolean fullScreen() { return app.view == View.SPLASH; }
    public String[] keys() { return app.keys(); }
    public void close() { timer.removeCallbacksAndMessages(null); }

    public boolean key(int key) {
        if (fullScreen()) timer.removeCallbacks(dismiss);
        return app.key(key);
    }

    private void art(Canvas c, String name, int x, int y, int w, int h) {
        ui.art(c, "download/" + name + ".png", x, y, w, h);
    }

    private void heading(Canvas c, String label, int y) {
        ui.lcd(c, label, MenuType.DETAIL, 120, y, 232, BLUE, Paint.Align.CENTER);
    }

    private void text(Canvas c, String label, int x, int y, int color) {
        ui.lcd(c, label, MenuType.GRID, x, y, 235 - x, color, Paint.Align.LEFT);
    }

    private void notice(Canvas c, int h) {
        art(c, "skin_dialog_bg", 0, 0, 240, h);
        if (app.view == View.WELCOME) {
            heading(c, "Welcome to Download!", 32);
            ui.art(c, "icons/Download!.png", 98, 50, 43, 43);
            text(c, "Browse the games and", 10, 124, Color.BLACK);
            text(c, "applications in your phone.", 10, 145, Color.BLACK);
            text(c, "Scroll left or right to view", 10, 182, Color.BLACK);
            text(c, "the content categories.", 10, 203, Color.BLACK);
        } else if (app.view == View.DISCLAIMER) {
            heading(c, "Download!", 32);
            text(c, "Nokia's online catalogue is", 10, 67, Color.BLACK);
            text(c, "not connected. Only bundled", 10, 88, Color.BLACK);
            text(c, "content is available.", 10, 109, Color.BLACK);
            text(c, "Downloads and the Android", 10, 146, Color.BLACK);
            text(c, "store open separately.", 10, 167, Color.BLACK);
            text(c, "Continue?", 10, 213, BLUE);
        } else {
            heading(c, "Download latest content?", h / 2 - 25);
            text(c, "Nokia's online catalogue is", 10, h / 2 + 11, Color.BLACK);
            text(c, "not connected.", 10, h / 2 + 32, Color.BLACK);
            text(c, "Select No to browse offline.", 10, h / 2 + 69, BLUE);
        }
    }

    private void details(Canvas c, int h) {
        Entry row = app.selected();
        art(c, "skin_dialog_bg", 0, 0, 240, h);
        ui.art(c, row.icon, 98, 14, 43, 43);
        heading(c, row.label, 84);
        String[] labels = {"Content type", "Size", "Version", "Vendor"};
        String[] values = {row.category.label, row.detail, row.version, row.vendor};
        for (int i = 0; i < labels.length; i++) {
            int y = 114 + i * 26;
            text(c, labels[i], 6, y, Color.BLACK);
            ui.lcd(c, values[i], MenuType.GRID, 234, y, 142, Color.BLACK, Paint.Align.RIGHT);
        }
        text(c, app.favourite(row) ? "In phone / Favourite" : "In phone", 6, 228, BLUE);
    }

    private void tabs(Canvas c, int h) {
        art(c, "tabs", 0, 0, 240, TOP);
        art(c, "list", 0, TOP, 240, h - TOP);
        if (app.view == View.TABS) {
            art(c, "skin_left_arrow", 3, 17, 12, 14);
            art(c, "skin_right_arrow", 225, 17, 12, 14);
        }
        for (Tab tab : Tab.values()) {
            int x = 20 + tab.ordinal() * 50;
            if (tab == app.tab) art(c, "skin_tab_hilight", x, 3, 50, 39);
            ui.art(c, tab.icon, x + 10, 8, 30, 30);
        }
        heading(c, app.heading(), 68);
        int count = app.rows.size();
        if (count == 0) {
            ui.lcd(c, "(empty)", MenuType.DETAIL, 120, TOP + 44, 220, Color.BLACK, Paint.Align.CENTER);
            return;
        }
        int visible = Math.max(1, (h - TOP) / ROW);
        int selected = app.position();
        first = Math.min(Math.max(0, count - visible), Math.min(selected, Math.max(first, selected - visible + 1)));
        for (int i = first; i < Math.min(first + visible, count); i++) {
            Entry row = app.rows.get(i);
            int y = TOP + (i - first) * ROW;
            if (i == selected) art(c, "skin_selection_highlight", 0, y, 234, ROW);
            int height = row == Entry.SEARCH ? 32 : 30;
            ui.art(c, row.icon, 6, y + (ROW - height) / 2, 30, height);
            ui.lcd(c, row.label, MenuType.DETAIL, 42, y + 19, 186,
                    i == selected ? BLUE : Color.BLACK, Paint.Align.LEFT);
            text(c, row.detail, 42, y + 36, Color.BLACK);
            if (row.category != null && app.favourite(row))
                art(c, "icon_my_favourites", 208, y + 21, 17, 17);
        }
        if (count > visible) {
            int length = h - TOP;
            int bar = Math.max(30, length * visible / count);
            art(c, "skin_scrollbar", 234, TOP + first * (length - bar) / (count - visible), 6, bar);
        }
    }

    public void draw(Canvas c, int w, int h) {
        switch (app.view) {
            case SPLASH -> {
                if (!started) {
                    // NCD_Skin_4.2 property 170. Start after the launcher's opening animation.
                    timer.postDelayed(dismiss, 3000);
                    started = true;
                }
                c.drawColor(Color.WHITE);
                art(c, "Splash", 0, (h - 320) / 2, 240, 320);
            }
            case WELCOME, DISCLAIMER, LATEST -> notice(c, h);
            case DETAILS -> details(c, h);
            default -> tabs(c, h);
        }
    }
}
