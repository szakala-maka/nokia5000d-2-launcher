package org.retro.nokia;

import android.content.Intent;
import android.net.Uri;
import android.provider.CallLog.Calls;
import android.provider.ContactsContract;
import android.text.InputType;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.UUID;
import java.util.function.Consumer;

/** Series 40 communication menus. Android handles all outgoing actions. */
final class Comms {
    private static final String DRAFTS = "comms.drafts";
    private static final int MAX_DRAFTS = 30;
    private static final int MAX_TEXT = 4000;
    private static final String[] TEMPLATES = {
        "Please call me.", "I'm on my way.", "I'm running late.",
        "I can't talk now. I'll call you back.", "Where are you?", "Thank you!"
    };
    private final Ui ui;
    private final CommsBrowser browser;

    Comms(Ui ui) {
        this.ui = ui;
        browser = new CommsBrowser(ui, this);
    }

    void close() { browser.close(); }

    void dial(String initial) {
        String number = CommsDial.normalize(initial);
        if (initial != null && !initial.isEmpty() && number.isEmpty()) {
            ui.note("Invalid number");
            return;
        }
        ui.panel(new CommsDial(ui, this, number));
    }

    void call(String number) {
        if (number.isEmpty() || number.equals("+")) {
            ui.note("Enter a number");
            return;
        }
        ui.launch(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
    }

    void saveContact(String number) {
        Intent add = new Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI);
        if (!number.isEmpty()) add.putExtra(ContactsContract.Intents.Insert.PHONE, number);
        ui.launch(add);
    }

    void contacts() {
        ui.menu("Contacts", () -> {
            ui.item("Names", this::names);
            ui.item("Add new", () -> saveContact(""));
            ui.item("Search", () -> ui.edit("Find contact", "", InputType.TYPE_CLASS_TEXT,
                    text -> browser.names(text.trim(), null)));
            ui.item("Enter number", () -> dial(""));
            ui.item("Android contacts", this::openContacts);
        });
    }

    void names() { browser.names("", null); }

    void openContacts() {
        ui.launch(new Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI));
    }

    void log() {
        ui.menu("Log", () -> {
            history("Missed calls", Calls.MISSED_TYPE);
            history("Received calls", Calls.INCOMING_TYPE);
            history("Dialled numbers", Calls.OUTGOING_TYPE);
            history("All calls", 0);
            ui.item("Android call log", this::openLog);
        });
    }

    private void history(String title, int type) {
        ui.item(title, () -> browser.history(title, type));
    }

    void openLog() { ui.launch(new Intent(Intent.ACTION_VIEW).setType(Calls.CONTENT_TYPE)); }

    void messaging() {
        ui.menu("Messaging", () -> {
            ui.item("Create message", this::compose);
            ui.item("Inbox", () -> browser.messages(false));
            ui.item("Drafts", Integer.toString(drafts().length()), this::showDrafts);
            ui.item("Sent items", () -> browser.messages(true));
            ui.item("Templates", () -> templates(body -> new Message("", "", body).open()));
            ui.item("Android messages", this::openMessages);
        });
    }

    void openMessages() {
        ui.launch(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING));
    }

    void inbox() { browser.messages(false); }
    void compose() { write(""); }

    static boolean smsNumber(String value) { return value.matches("\\+?[0-9]{1,64}"); }

    void write(String number) {
        if (number.isEmpty() || smsNumber(number)) new Message("", number, "").open();
        else ui.note("Invalid SMS number");
    }

    void forward(String text) { new Message("", "", text).open(); }

    private void templates(Consumer<String> use) {
        ui.menu("Templates", () -> {
            for (String text : TEMPLATES) ui.item(text, () -> {
                ui.back();
                use.accept(text);
            });
        });
    }

    private JSONArray drafts() {
        try {
            return new JSONArray(ui.prefs().getString(DRAFTS, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private void showDrafts() {
        ui.menu("Drafts", () -> {
            JSONArray drafts = drafts();
            if (drafts.length() == 0) ui.item("No drafts", "Create message", this::compose);
            for (int i = drafts.length() - 1; i >= 0; i--) {
                JSONArray row = drafts.optJSONArray(i);
                if (row == null) continue;
                String to = row.optString(1), text = row.optString(2);
                ui.item(to.isEmpty() ? "No recipient" : to, preview(text),
                    () -> new Message(row.optString(0), to, text).open());
            }
        });
    }

    static String preview(String text) {
        String line = text.replace('\n', ' ').replace('\r', ' ').trim();
        return line.length() > 80 ? line.substring(0, 80) + "..." : line;
    }

    private final class Message {
        final String id;
        String to, body;

        Message(String id, String to, String body) {
            this.id = id;
            this.to = to;
            this.body = body;
        }

        void open() {
            ui.menu("Text message", () -> {
                ui.item("To", to.isEmpty() ? "Enter number" : to, this::recipient);
                ui.item("Message", body.isEmpty() ? "Write text" : preview(body), this::edit);
                ui.item("Add from contacts", () -> browser.names("", this::setNumber));
                ui.item("Send", "Confirm in Android", this::send);
                ui.item("Save draft", "On this device", () -> store(false));
                ui.item("Insert template", () -> templates(t -> {
                    body = body.isEmpty() ? t : body + " " + t;
                    ui.refresh();
                }));
                if (!body.isEmpty()) ui.item("Preview", body.length() + " characters",
                    () -> ui.info("Text message", body));
                if (!id.isEmpty()) ui.item("Delete draft",
                    () -> ui.confirm("Delete draft?", () -> store(true)));
            });
        }

        void recipient() {
            ui.edit("Phone number", to, InputType.TYPE_CLASS_PHONE, this::setNumber);
        }

        void setNumber(String value) {
            String result = CommsDial.normalize(value);
            if (!value.trim().isEmpty() && !smsNumber(result)) ui.note("Invalid SMS number");
            else to = result;
            ui.refresh();
        }

        void edit() {
            ui.edit("Message", body, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    | InputType.TYPE_TEXT_FLAG_MULTI_LINE, value -> {
                body = value;
                ui.refresh();
            });
        }

        void send() {
            if (!smsNumber(to)) { recipient(); return; }
            if (body.trim().isEmpty()) { edit(); return; }
            if (body.length() > MAX_TEXT) { ui.note("Maximum " + MAX_TEXT + " characters"); return; }
            // Returning from Android does not establish that the text was sent.
            ui.launch(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", to, null))
                    .putExtra("sms_body", body));
        }

        void store(boolean delete) {
            if (!delete && to.isEmpty() && body.trim().isEmpty()) { ui.note("Empty message"); return; }
            if (!delete && body.length() > MAX_TEXT) { ui.note("Maximum " + MAX_TEXT + " characters"); return; }
            JSONArray list = drafts();
            for (int i = 0; i < list.length(); i++) {
                JSONArray row = list.optJSONArray(i);
                if (row != null && id.equals(row.optString(0))) {
                    list.remove(i);
                    break;
                }
            }
            if (!delete) {
                if (list.length() >= MAX_DRAFTS) { ui.note("Drafts full"); return; }
                String key = id.isEmpty() ? UUID.randomUUID().toString() : id;
                list.put(new JSONArray().put(key).put(to).put(body));
            }
            ui.prefs().edit().putString(DRAFTS, list.toString()).apply();
            ui.back();
            ui.note(delete ? "Draft deleted" : "Draft saved");
        }
    }
}
