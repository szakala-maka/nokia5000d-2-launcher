package org.retro.nokia;

import android.content.Intent;
import android.provider.CallLog.Calls;
import android.provider.ContactsContract;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** One read-only result from the call log. The browser has already applied presentation rules. */
final class CallHistory {
    private final Ui ui;
    private final Comms comms;

    CallHistory(Ui ui, Comms comms) {
        this.ui = ui;
        this.comms = comms;
    }

    static String date(Ui ui, long millis) {
        var time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault());
        var prefs = ui.prefs();
        String day = DisplaySettings.formatDate(time.toLocalDate(), prefs.getString("display.order", "DD MM YYYY"),
                prefs.getString("display.separator", "-"), false);
        String pattern = "12 h".equals(prefs.getString("clock", "24 h")) ? "hh:mm a" : "HH:mm";
        return day + " " + time.format(DateTimeFormatter.ofPattern(pattern, Locale.UK));
    }

    Entry entry(int type, String who, String number, long date, long duration, boolean known) {
        return new Entry(type, who, number, date, duration, known);
    }

    final class Entry {
        private final int type;
        private final String who, number, dial, time;
        private final long duration;
        private final boolean known;
        private final Runnable call;

        private Entry(int type, String who, String number, long date, long duration, boolean known) {
            this.type = type;
            this.number = number == null ? "" : number;
            this.who = who == null || who.isEmpty() ? (this.number.isEmpty() ? "Unknown" : this.number) : who;
            this.known = known && !this.number.isEmpty();
            this.duration = duration;
            time = date > 0 ? date(ui, date) : "";
            // Legacy providers may return -1, -2 or -3 for withheld numbers.
            dial = this.number.trim().startsWith("-") ? "" : CommsDial.normalize(this.number);
            call = dial.isEmpty() || dial.equals("+") ? null : () -> comms.call(dial);
        }

        String icon() {
            return switch (type) {
                case Calls.INCOMING_TYPE -> "art/460.png";
                case Calls.OUTGOING_TYPE -> "art/459.png";
                default -> "art/458.png";
            };
        }

        String icon(boolean filtered) { return filtered ? CallDetails.PHONE : icon(); }
        String label() { return who; }
        String detail() { return time; }
        Runnable call() { return call; }
        Runnable open() { return call == null ? this::view : call; }

        private void view() {
            ui.panel(new CallDetails(ui, known ? who : "Unnamed", number.isEmpty() ? who : number, call));
        }

        private void duration() {
            if (duration < 0 || (duration == 0 && time.isEmpty())) {
                ui.note("Time of call not available");
                return;
            }
            String elapsed = String.format(Locale.ROOT, "%02d:%02d:%02d",
                    duration / 3600, duration / 60 % 60, duration % 60);
            ui.info("Call duration", time.isEmpty() ? elapsed : time + "\n" + elapsed);
        }

        private void option(String label, Runnable action) {
            ui.item(label, () -> {
                ui.back();
                action.run();
            });
        }

        void options() {
            // Back from View and Call duration restores the highlighted option.
            if (type == Calls.INCOMING_TYPE || type == Calls.OUTGOING_TYPE)
                ui.item("Call duration", this::duration);
            boolean sms = Comms.smsNumber(dial);
            if (sms) option("Send message", () -> comms.write(dial));
            ui.item("View", this::view);
            if (call != null) option("Edit number", () -> comms.dial(dial));
            if (sms) {
                option("Save", () -> comms.saveContact(dial));
                if (!known) option("Add to contact", () -> ui.confirm("Add " + dial + " in Android Contacts?",
                        () -> ui.launch(new Intent(Intent.ACTION_INSERT_OR_EDIT)
                                .setType(ContactsContract.Contacts.CONTENT_ITEM_TYPE)
                                .putExtra(ContactsContract.Intents.Insert.PHONE, dial))));
            }
            option("Delete", () -> ui.confirm("Open Android call history? Select the call and delete it there.",
                    comms::openLog));
            if (call != null) option("Call", call);
        }
    }
}
