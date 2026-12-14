package org.retro.nokia;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.InputType;
import java.io.IOException;
import java.io.InputStream;
import org.json.JSONArray;
import static android.view.KeyEvent.*;
import static org.retro.nokia.OrgWatchRun.time;

final class OrgStopwatch {
    private static final String TITLE = "Stopwatch", WATCH = "org.watch", SAVED = WATCH + ".saved";
    private final Ui ui;
    private final SharedPreferences prefs;
    private final int boot;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick;
    private final JSONArray saved;
    private OrgWatchRun current;

    OrgStopwatch(Ui ui) {
        this.ui = ui;
        tick = ui::refresh;
        prefs = ui.prefs();
        boot = Settings.Global.getInt(ui.activity().getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        long start = prefs.getLong(WATCH + ".start", -1);
        boolean valid = boot >= 0 && prefs.getInt(WATCH + ".boot", -1) == boot
                && start <= SystemClock.elapsedRealtime();
        current = new OrgWatchRun(prefs.getBoolean(WATCH + ".lap", true),
                prefs.getLong(WATCH, 0), start, valid);
        readMarks(current, Organiser.read(prefs, WATCH + ".splits"));
        saved = Organiser.read(prefs, SAVED);
    }

    private static void readMarks(OrgWatchRun run, JSONArray marks) {
        if (marks == null) return;
        long previous = 0, total = run.clock.elapsed(SystemClock.elapsedRealtime());
        for (int i = 0; i < marks.length(); i++) {
            long mark = marks.optLong(i, -1);
            if (mark >= previous && mark <= total) {
                run.marks.add(mark);
                previous = mark;
            }
        }
    }

    private SharedPreferences.Editor checkpoint() {
        long now = SystemClock.elapsedRealtime();
        return prefs.edit().putInt(WATCH + ".boot", boot)
                .putLong(WATCH, current.clock.elapsed(now))
                .putLong(WATCH + ".start", current.clock.running() ? now : -1)
                .putBoolean(WATCH + ".lap", current.lap)
                .putString(WATCH + ".splits", new JSONArray(current.marks).toString());
    }

    void close() {
        handler.removeCallbacks(tick);
        checkpoint().apply();
    }

    void open() {
        ui.compact(TITLE, () -> {
            if (!current.empty()) ui.item(current.clock.running() ? "Continue" : "Show last",
                    () -> ui.panel(new Face(current, null)));
            if (!current.clock.running()) {
                ui.item("Split timing", () -> ui.panel(new Face(new OrgWatchRun(false), null)));
                ui.item("Lap timing", () -> ui.panel(new Face(new OrgWatchRun(true), null)));
            }
            if (saved.length() > 0) {
                ui.item("View times", () -> times(false));
                ui.item("Delete times", () -> ui.compact("Delete times", () -> {
                    ui.item("One by one", () -> times(true));
                    ui.item("Delete all", () -> ui.confirm("Delete all times?", () -> {
                        while (saved.length() > 0) saved.remove(saved.length() - 1);
                        prefs.edit().putString(SAVED, "[]").apply();
                        ui.back();
                        ui.note("Times deleted");
                    }));
                }));
            }
        });
    }

    private void times(boolean delete) {
        ui.compact(delete ? "Delete times" : "View times", () -> {
            for (int i = saved.length() - 1; i >= 0; i--) {
                int index = i;
                JSONArray entry = saved.optJSONArray(i);
                if (entry == null) continue;
                String name = entry.optString(0);
                ui.item(name, () -> {
                    if (delete) {
                        ui.confirm("Delete " + name + "?", () -> {
                            saved.remove(index);
                            prefs.edit().putString(SAVED, saved.toString()).apply();
                            if (saved.length() == 0) { ui.back(); ui.back(); }
                            else ui.refresh();
                            ui.note("Time deleted");
                        });
                    } else {
                        OrgWatchRun result = new OrgWatchRun(entry.optBoolean(1), entry.optLong(2), -1, false);
                        readMarks(result, entry.optJSONArray(3));
                        ui.panel(new Face(result, name));
                    }
                });
            }
        });
    }

    private final class Face extends OrgPanel {
        private final OrgWatchRun run;
        private final boolean archived;
        private int selected, first;
        private Bitmap[] scroll;

        Face(OrgWatchRun run, String name) {
            super(OrgStopwatch.this.ui, name == null ? TITLE : name);
            this.run = run;
            archived = name != null;
        }

        public String counter() { return Integer.toString(selected + 1); }

        public String[] keys() {
            if (archived) return new String[]{"", "", "Back"};
            if (run.clock.running()) return new String[]{"", run.lap ? "Lap" : "Split", "Stop"};
            if (run.empty()) return new String[]{"", "Start", "Back"};
            return new String[]{"Options", "Save", "Back"};
        }

        public void close() { handler.removeCallbacks(tick); }

        void render(Canvas c) {
            // 03.50, 240 x 320. The panel origin is 46 pixels below the status area.
            box(c, 0, 4, 224, 48, 0xff6bcff7);
            String reading = time(run.reading(SystemClock.elapsedRealtime()));
            int size = fit(reading, 28, 220, false);
            ui.text(c, reading, Math.round(112 - ui.width(reading, size, false) / 2), 34, size, false, WHITE);
            int count = run.marks.size(), visible = Math.max(1, (h - 48) / 34);
            first = Math.max(0, Math.min(selected, Math.max(first, selected - visible + 1)));
            for (int i = first; i < Math.min(count, first + visible); i++) {
                int y = 48 + (i - first) * 34;
                if (i == selected) highlight(c, 0, y, 224, y + 34);
                int color = i == selected && ui.ink() != 0xff000000 ? WHITE : ui.ink();
                ui.lcd(c, (i + 1) + ".", MenuType.ROW, 58, y + 24, 58, color, Paint.Align.RIGHT);
                ui.lcd(c, time(run.markTime(i)), MenuType.ROW, 70, y + 24, 152, color, Paint.Align.LEFT);
            }
            scrollbar(c, Math.max(1, count));
            handler.removeCallbacks(tick);
            if (run.clock.running()) handler.postDelayed(tick, 10);
        }

        private void scrollbar(Canvas c, int count) {
            int span = h - 6, thumb = Math.max(12, span / count);
            int y = 2 + (count == 1 ? 0 : (span - thumb) * selected / (count - 1));
            if (scroll == null) {
                scroll = new Bitmap[5];
                for (int i = 0; i < scroll.length; i++) {
                    try (InputStream in = ui.activity().getAssets().open("art/" + (22 + i) + ".png")) {
                        scroll[i] = BitmapFactory.decodeStream(in);
                    } catch (IOException missing) { break; }
                }
            }
            if (scroll[4] == null || ui.ink() == 0xff000000) {
                box(c, 232, 2, 234, 2 + span, line);
                box(c, 231, y, 235, y + thumb, ui.ink());
                return;
            }
            c.drawBitmap(scroll[3], null, new Rect(224, 2, 239, span), null);
            c.drawBitmap(scroll[4], 224, span, null);
            c.drawBitmap(scroll[2], 224, y, null);
            c.drawBitmap(scroll[0], null, new Rect(224, y + 3, 239, y + thumb - 3), null);
            c.drawBitmap(scroll[1], 224, y + thumb - 3, null);
        }

        private void start() {
            // Merely opening a fresh face and backing out must preserve Show last.
            current = run;
            run.clock.toggle(SystemClock.elapsedRealtime());
            checkpoint().apply();
            ui.refresh();
        }

        private void save() {
            ui.edit("Time name", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, text -> {
                long total = run.clock.elapsed(0);
                String name = text.trim();
                saved.put(new JSONArray().put(name.isEmpty() ? time(total) : name)
                        .put(run.lap).put(total).put(new JSONArray(run.marks)));
                current = new OrgWatchRun(run.lap);
                checkpoint().putString(SAVED, saved.toString()).apply();
                ui.back();
                ui.note("Time saved");
            });
        }

        private void options() {
            ui.options(() -> {
                ui.item("Start", () -> { ui.back(); start(); });
                ui.item("Save", () -> { ui.back(); save(); });
                ui.item("Reset", () -> {
                    ui.back();
                    ui.confirm("Reset stopwatch?", () -> {
                        run.clock.reset();
                        run.marks.clear();
                        first = selected = 0;
                        checkpoint().apply();
                        ui.refresh();
                    });
                });
            });
        }

        public boolean key(int k) {
            if (k == KEYCODE_DPAD_UP || k == KEYCODE_DPAD_DOWN) {
                if (!run.marks.isEmpty()) {
                    selected = Math.floorMod(selected + (k == KEYCODE_DPAD_UP ? -1 : 1), run.marks.size());
                    ui.refresh();
                }
            } else if (exit(k)) {
                if (run.clock.running()) {
                    run.clock.toggle(SystemClock.elapsedRealtime());
                    checkpoint().apply();
                    ui.refresh();
                } else ui.back();
            } else if (archived) return false;
            else if (accept(k) || k == KEYCODE_SPACE) {
                if (run.clock.running()) {
                    if (run.marks.size() >= 999) { ui.note("List full"); return true; }
                    selected = run.marks.size();
                    run.marks.add(run.clock.elapsed(SystemClock.elapsedRealtime()));
                    checkpoint().apply();
                    ui.refresh();
                } else if (run.empty()) start();
                else save();
            } else if (k == KEYCODE_SOFT_LEFT) {
                if (!run.clock.running() && !run.empty()) options();
            } else return false;
            return true;
        }
    }
}
