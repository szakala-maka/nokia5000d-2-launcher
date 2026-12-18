package org.retro.nokia;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.StatFs;
import java.util.concurrent.CompletableFuture;

final class PhoneMemory {
    private final Home ui;
    private StorageTotals totals;

    PhoneMemory(Home ui) { this.ui = ui; }

    void open() {
        ui.menu("Phone memory", this::rows);
        Home.Page page = ui.page();
        Context context = ui.getApplicationContext();
        SharedPreferences prefs = ui.prefs();
        CompletableFuture.supplyAsync(() -> measure(context, prefs)).thenAcceptAsync(result -> {
            if (ui.isFinishing() || ui.isDestroyed() || ui.page() != page) return;
            totals = result;
            ui.refresh();
        }, ui::runOnUiThread);
    }

    private static StorageTotals measure(Context context, SharedPreferences prefs) {
        StorageTotals result = new StorageTotals();
        try {
            result.free = new StatFs(context.getDataDir().getPath()).getAvailableBytes();
        } catch (RuntimeException ignored) { }
        try {
            result.readFiles(context.getFilesDir(), context.getPackageCodePath());
        } catch (RuntimeException ignored) { }
        try {
            result.readPreferences(prefs.getAll());
        } catch (RuntimeException ignored) { }
        return result;
    }

    private void rows() {
        ui.layout(Ui.Layout.FOLDERS, "", null);
        ui.icon("art/316.png", "Free memory", totals == null ? "..." : StorageTotals.size(totals.free), () -> {});
        ui.icon("art/413.png", "Gallery", totals == null ? "..." : StorageTotals.size(totals.gallery), () -> {});
        ui.icon("art/426.png", "Messaging", totals == null ? "..." : StorageTotals.size(totals.messaging), () -> {});
        ui.icon("art/414.png", "Applications", totals == null ? "..." : StorageTotals.size(totals.applications), () -> {});
        ui.icon("art/434.png", "Organiser", totals == null ? "..." : StorageTotals.size(totals.organiser), () -> {});
        ui.icon("art/268.png","Bookmarks",totals==null?"...":StorageTotals.size(totals.bookmarks),()->{});
        ui.soft("", null, "");
    }
}
