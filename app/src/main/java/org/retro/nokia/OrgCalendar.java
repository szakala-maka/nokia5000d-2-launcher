package org.retro.nokia;

import android.graphics.Canvas;
import android.text.InputType;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.function.Consumer;
import org.json.JSONArray;
import static android.view.KeyEvent.*;

final class OrgCalendar extends OrgPanel {
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.ENGLISH);
    static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM uuuu", Locale.ENGLISH);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("ddMMuuuu", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    private static final String[] DAYS = {"Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"};
    private static final int TOP = 49;
    private final Consumer<LocalDate> open;
    private LocalDate selected = LocalDate.now();

    OrgCalendar(Ui ui, Consumer<LocalDate> open) {
        super(ui, "Calendar");
        this.open = open;
    }

    static String keyFor(LocalDate day) { return "org.day." + day; }

    private LocalDate firstCell() {
        LocalDate first = selected.withDayOfMonth(1);
        return first.minusDays(first.getDayOfWeek().getValue() - 1);
    }

    public String[] keys() { return new String[]{"Options", "View", "Back"}; }

    void render(Canvas c) {
        int bottom = h - 43;
        center(c, MONTH.format(selected), w / 2, 14, 20, true, ink);
        for (int i = 0; i < 7; i++)
            center(c, DAYS[i], (i + .5f) * w / 7, 38, 15, true, i == 6 ? sunday : ink);
        box(c, 2, TOP - 1, w - 2, TOP, line);

        LocalDate today = LocalDate.now();
        LocalDate first = firstCell();
        for (int i = 0; i < 42; i++) {
            LocalDate day = first.plusDays(i);
            boolean focus = selected.equals(day);
            int x = (i % 7) * w / 7, right = (i % 7 + 1) * w / 7;
            int y = TOP + (i / 7) * (bottom - TOP) / 6;
            int end = TOP + (i / 7 + 1) * (bottom - TOP) / 6;
            int color = day.getMonth() != selected.getMonth() ? muted : i % 7 == 6 ? sunday : ink;
            if (focus) highlight(c, x, y, right, end);
            boolean event = ui.prefs().contains(keyFor(day));
            center(c, Integer.toString(day.getDayOfMonth()), (x + right) / 2, (y + end) / 2 - 1,
                    17, focus || event || day.equals(today), focus ? WHITE : color);
            if (event) box(c, x + 9, end - 4, right - 9, end - 2, focus ? WHITE : ink);
            if (day.equals(today)) box(c, x + 3, y + 1, right - 3, y + 3, focus ? WHITE : ink);
        }

        box(c, 2, bottom, w - 2, bottom + 1, line);
        center(c, DAY.format(selected), w / 2, bottom + 11, 17, true, ink);
        JSONArray entries = Organiser.read(ui.prefs(), keyFor(selected));
        JSONArray firstEvent = entries.optJSONArray(0);
        String caption = "No events";
        if (firstEvent != null) {
            int time = firstEvent.optInt(1, -1);
            caption = (time < 0 ? "" : OrgTimePicker.clock(time) + "  ")
                    + firstEvent.optString(0).replace('\n', ' ');
            if (caption.length() > 25) caption = caption.substring(0, 22) + "...";
            if (entries.length() > 1) caption = entries.length() + " events";
        }
        center(c, caption, w / 2, bottom + 31, fit(caption, 16, w - 6, false), false, muted);
    }

    private void select(LocalDate day) {
        if (day.getYear() < 1 || day.getYear() > 9999) { ui.note("Date out of range"); return; }
        selected = day;
        ui.refresh();
    }

    private void options() {
        ui.menu("Calendar options", () -> {
            ui.item("Today", () -> { ui.back(); select(LocalDate.now()); });
            ui.item("Go to date", () -> {
                ui.back();
                ui.edit("Date (DDMMYYYY)", DATE.format(selected), InputType.TYPE_CLASS_NUMBER, s -> {
                    try { select(LocalDate.parse(s.trim(), DATE)); }
                    catch (DateTimeParseException bad) { ui.note("Invalid date"); }
                });
            });
            ui.item("Next month", () -> { ui.back(); select(selected.plusMonths(1)); });
            ui.item("Previous month", () -> { ui.back(); select(selected.minusMonths(1)); });
        });
    }

    public boolean key(int k) {
        if (exit(k)) ui.back();
        else if (accept(k)) open.accept(selected);
        else switch (k) {
            case KEYCODE_DPAD_LEFT -> select(selected.minusDays(1));
            case KEYCODE_DPAD_RIGHT -> select(selected.plusDays(1));
            case KEYCODE_DPAD_UP -> select(selected.minusWeeks(1));
            case KEYCODE_DPAD_DOWN -> select(selected.plusWeeks(1));
            case KEYCODE_STAR, KEYCODE_PAGE_UP -> select(selected.minusMonths(1));
            case KEYCODE_POUND, KEYCODE_PAGE_DOWN -> select(selected.plusMonths(1));
            case KEYCODE_0, KEYCODE_NUMPAD_0 -> select(LocalDate.now());
            case KEYCODE_SOFT_LEFT -> options();
            default -> { return false; }
        }
        return true;
    }
}
