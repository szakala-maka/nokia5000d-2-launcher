package org.retro.nokia;

import android.content.SharedPreferences;
import android.text.InputType;
import org.json.JSONArray;
import org.json.JSONException;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import org.retro.nokia.ConverterModel.Category;
import org.retro.nokia.ConverterModel.Pair;
import static org.retro.nokia.ConverterModel.Category.*;

final class Converter {
    private static final String PREF = "converter.";
    private static final String INSTRUCTIONS =
            "Switch the conversion direction with the up and down keys. Press the * key for the " +
            "minus sign or the # key for the decimal point. Choose another conversion with 'Select'. " +
            "Add or edit conversions with 'Manage conversions' and adjust exchange rates with 'Set exchange rates'.";
    private final Ui ui;
    private final ConverterModel model = new ConverterModel();

    Converter(Ui ui) { this.ui = ui; }

    void open() {
        restore();
        ui.panel(new ConverterFace(ui, model, this::options, () -> categories(false)));
    }

    private void options() {
        ui.compact("Options", () -> {
            ui.item("Set exchange rates", () -> list(CURRENCY, false, true));
            ui.item("New currency conv.", () -> names(CURRENCY, null, true));
            ui.item("Manage conversions", () -> categories(true));
            ui.item("Instructions", () -> ui.info("Instructions", INSTRUCTIONS));
        });
    }

    private void categories(boolean manage) {
        ui.compact("Categories", () -> {
            for (Category category : Category.values()) {
                ui.icon("", category.label, "", () -> list(category, manage, false));
            }
        });
    }

    private void list(Category category, boolean manage, boolean rates) {
        ui.compact(category.label, () -> {
            Runnable add = () -> {
                if (rates) ui.back();
                names(category, null, rates);
            };
            boolean empty = true;
            for (Pair pair : model.pairs(category)) {
                if (manage && pair.changed == null) continue;
                empty = false;
                ui.icon("", pair.label(), "", () -> {
                    if (manage) actions(pair);
                    else if (rates) factor(category, pair, pair.units, true, false);
                    else {
                        model.select(pair);
                        save(null);
                        ui.back(); // pair list
                        ui.back(); // categories
                    }
                });
            }
            if (empty) ui.item("Add", add);
            else if (manage) ui.soft("Add", add, "Options");
        });
    }

    private void actions(Pair pair) {
        ui.options(() -> {
            ui.item("Edit", () -> {
                ui.back();
                names(pair.category, pair, false);
            });
            ui.item("Delete", () -> {
                ui.back();
                ui.confirm("Delete conversion\n" + pair.label() + "?", () -> {
                    List<Pair> pairs = model.pairs(pair.category);
                    pairs.remove(pair);
                    if (pair == model.active)
                        model.select((pairs.isEmpty() ? model.pairs(TEMPERATURE) : pairs).get(0));
                    save(pair.category);
                    ui.refresh();
                    ui.note("Conversion deleted");
                });
            });
        });
    }

    private void names(Category category, Pair original, boolean currency) {
        String title = currency ? "New currency conv." : original == null ? "Add conversion" : "Edit conversion";
        String[] units = original == null ? new String[]{"", ""} : original.units.clone();
        ui.menu(title, () -> {
            for (int i = 0; i < 2; i++) {
                int row = i;
                String label = (currency ? "Currency " : "Unit ") + (i + 1) + " name";
                ui.icon("", label, units[i], () -> ui.edit(label, units[row], InputType.TYPE_CLASS_TEXT, value -> {
                    String name = value.replace('\n', ' ').trim();
                    if (name.length() <= 20) units[row] = name;
                    else ui.note("Maximum 20 characters");
                    ui.refresh();
                }));
            }
            if (original != null) ui.icon("", "Last changed:", original.changed, null);
            if (!units[0].isEmpty() && !units[1].isEmpty()) {
                Runnable next = () -> factor(category, original, units, currency, true);
                ui.soft("OK", next, "Edit");
                ui.item("OK", next);
            } else ui.soft("", null, "Edit");
        });
    }

    private void factor(Category category, Pair original, String[] units, boolean currency, boolean namesPage) {
        ui.panel(new ConverterRate(ui, currency, units, original, rate -> {
            String date = new SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.US).format(new Date());
            Pair pair = new Pair(category, units[0], units[1], rate, date);
            List<Pair> pairs = model.pairs(category);
            if (original == null) pairs.add(pair);
            else pairs.set(pairs.indexOf(original), pair);
            boolean newCurrency = currency && original == null;
            if (newCurrency || original == model.active) model.select(pair);
            save(category);
            ui.back(); // factor
            if (namesPage) ui.back();
            if (newCurrency) ui.back(); // options
            ui.note(currency ? (newCurrency ? "New currency conversion created" : "Exchange rate changed")
                    : (original == null ? "New conversion created" : "Conversion saved"));
        }));
    }

    // Only editable entries need storage. An explicitly empty array means all rates were deleted.
    private void save(Category changed) {
        SharedPreferences.Editor editor = ui.prefs().edit();
        if (changed != null) {
            JSONArray entries = new JSONArray();
            for (Pair pair : model.pairs(changed)) {
                if (pair.changed == null) continue;
                entries.put(new JSONArray().put(pair.units[0]).put(pair.units[1])
                        .put(Double.toString(pair.factor)).put(pair.changed));
            }
            editor.putString(PREF + changed.name(), entries.toString());
        }
        Category category = model.active.category;
        editor.putString(PREF + "category", category.name())
                .putInt(PREF + "index", model.pairs(category).indexOf(model.active)).apply();
    }

    private void restore() {
        SharedPreferences prefs = ui.prefs();
        String selected = prefs.getString(PREF + "category", TEMPERATURE.name());
        int index = prefs.getInt(PREF + "index", 0);
        for (Category category : Category.values()) {
            List<Pair> pairs = model.pairs(category);
            String data = prefs.getString(PREF + category.name(), null);
            if (data != null) {
                try {
                    JSONArray entries = new JSONArray(data);
                    List<Pair> loaded = new ArrayList<>();
                    for (int i = 0; i < entries.length(); i++) {
                        JSONArray item = entries.getJSONArray(i);
                        double rate = item.getDouble(2);
                        if (!Double.isFinite(rate)) continue;
                        loaded.add(new Pair(category, item.getString(0), item.getString(1),
                                rate, item.getString(3)));
                    }
                    pairs.removeIf(pair -> pair.changed != null);
                    pairs.addAll(loaded);
                } catch (JSONException ignored) {
                    // A corrupt category falls back to its bundled defaults.
                }
            }
            if (category.name().equals(selected) && index >= 0 && index < pairs.size())
                model.select(pairs.get(index));
        }
    }
}
