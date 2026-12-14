package org.retro.nokia;

import android.content.Intent;
import android.net.TrafficStats;
import android.net.Uri;
import android.os.Build;
import android.provider.CallLog.Calls;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.provider.Telephony.Sms;
import android.telephony.TelephonyManager;
import android.text.InputType;
import android.text.format.Formatter;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.UUID;
import java.util.function.Consumer;

/** Series 40 communication menus. Android handles all outgoing actions. */
final class Comms {
    private static final String DRAFTS = "comms.drafts";
    private static final int MAX_DRAFTS = 30;
    private static final int MAX_TEXT = 4000;
    // RM-362 03.50 English text slots 3536-3769.
    private static final String[] TEMPLATES = {
        "Please call", "Meeting is cancelled.", "I love you too", "I will be arriving at",
        "See you at", "Thank you", "Happy birthday", "See you in",
        "I'm in a meeting, call me later at", "I am late. I will be there at",
        "I'm busy right now. I'll call you later."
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
            ui.icon("art/317.png", "Names", "", this::names);
            ui.icon("art/624.png", "Add new", "", () -> saveContact(""));
            ui.icon("art/346.png", "Synchronise all", "", () -> sync("Synchronise all"));
            ui.icon("art/323.png", "Settings", "", this::contactSettings);
            ui.icon("art/287.png", "Groups", "", browser::groups);
            ui.icon("art/330.png", "Speed dials", "", this::speedDials);
            ui.icon("art/297.png", "Del. all contacts", "", null);
            ui.icon("art/517.png", "Move contacts", "", () -> manageContacts(false));
            ui.icon("art/516.png", "Copy contacts", "", () -> manageContacts(true));
        });
    }

    private void sync(String title) {
        ui.menu(title, () -> ui.item("Accounts and sync", "Manage in Android",
                () -> ui.launch(new Intent(Settings.ACTION_SYNC_SETTINGS))));
    }

    private void manageContacts(boolean copy) {
        ui.menu(copy ? "Copy contacts" : "Move contacts", () -> {
            if (copy) {
                ui.item("Copy phone number", "New Android contact",
                        () -> browser.names("", this::saveContact));
            }
            ui.item("Android contacts", "Manage accounts there", this::openContacts);
        });
    }

    private void contactSettings() {
        ui.menu("Contacts settings", () -> {
            boolean surname = ui.prefs().getBoolean(CommsBrowser.SURNAME_FIRST, false);
            ui.item("Name display", surname ? "Last name first" : "First name first", () -> {
                ui.prefs().edit().putBoolean(CommsBrowser.SURNAME_FIRST, !surname).apply();
                ui.refresh();
            });
            ui.item("Enter number", () -> dial(""));
            ui.item("Android contacts", this::openContacts);
        });
    }

    private void speedDials() {
        ui.menu("Speed dials", () -> {
            ui.item("1", "Voice messages", this::voiceMessages);
            for (int i = 2; i <= 9; i++) {
                String key = Integer.toString(i);
                String number = ui.prefs().getString("comms.speed." + key, "");
                ui.item(key, number.isEmpty() ? "Assign" : number, () -> speedDial(key));
            }
        });
    }

    void speedDial(String key) {
        ui.menu("Speed dial " + key, () -> {
            String pref = "comms.speed." + key;
            String number = ui.prefs().getString(pref, "");
            if (!number.isEmpty()) {
                ui.item("Call", number, () -> call(number));
                ui.item("Write message", () -> write(number));
            }
            Consumer<String> assign = input -> {
                String value = CommsDial.normalize(input);
                if (!smsNumber(value)) { ui.note("Invalid phone number"); return; }
                ui.confirm("Assign " + value + " to key " + key + "?", () -> {
                    ui.prefs().edit().putString(pref, value).apply();
                    ui.back();
                });
            };
            ui.item("Enter number", () -> ui.edit("Phone number", number, InputType.TYPE_CLASS_PHONE, assign));
            ui.item("Add from contacts", () -> browser.names("", assign));
            if (!number.isEmpty()) ui.item("Unassign", () -> ui.confirm("Unassign key " + key + "?", () -> {
                ui.prefs().edit().remove(pref).apply();
                ui.back();
            }));
        });
    }

    void names() { browser.names("", null); }

    void openContacts() {
        ui.launch(new Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI));
    }

    void log() {
        ui.menu("All calls", () -> {
            ui.icon("art/432.png", "All calls", "", () -> browser.history("Call log", 0));
            ui.icon("art/290.png", "Missed calls", "", () -> browser.history("Missed calls", Calls.MISSED_TYPE));
            ui.icon("art/291.png", "Received calls", "", () -> browser.history("Received calls", Calls.INCOMING_TYPE));
            ui.icon("art/288.png", "Dialled numbers", "", () -> browser.history("Dialled numbers", Calls.OUTGOING_TYPE));
            ui.icon("art/327.png", "Msg. recipients", "", browser::recipients);
            ui.icon("art/297.png", "Clear log lists", "", () -> ui.menu("Clear log lists",
                    () -> ui.item("Android call log", "Manage entries there", this::openLog)));
            ui.icon("art/289.png", "Call duration", "", browser::duration);
            ui.icon("art/304.png", "Data counter", "", this::dataCounter);
            ui.icon("art/305.png", "Pack. data timer", "", () -> ui.menu("Pack. data timer", () -> {
                dataSettings();
                ui.disabled("Timer unavailable");
            }));
            ui.icon("art/325.png", "Message log", "", browser::messageLog);
            ui.icon("art/347.png", "Positioning", "", () -> ui.launch(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
            ui.icon("art/346.png", "Sync log", "", () -> sync("Sync log"));
        });
    }

    private void dataCounter() {
        ui.menu("Data counter", () -> {
            long rx = TrafficStats.getMobileRxBytes(), tx = TrafficStats.getMobileTxBytes();
            if (rx < 0 || tx < 0) ui.disabled("Counters unavailable");
            else {
                String received = Formatter.formatFileSize(ui.activity(), rx);
                String sent = Formatter.formatFileSize(ui.activity(), tx);
                ui.item("Mobile data", "Since last restart", () -> ui.info("Mobile data",
                        "Since last restart\nReceived: " + received + "\nSent: " + sent));
                ui.item("Received", received, ui::refresh);
                ui.item("Sent", sent, ui::refresh);
            }
            dataSettings();
        });
    }

    private void dataSettings() {
        ui.item("Android data usage", () -> ui.launch(new Intent(Build.VERSION.SDK_INT >= 28
                ? Settings.ACTION_DATA_USAGE_SETTINGS : Settings.ACTION_WIRELESS_SETTINGS)));
    }

    void openLog() { ui.launch(new Intent(Intent.ACTION_VIEW).setType(Calls.CONTENT_TYPE)); }

    void messaging() {
        ui.menu("Messaging", () -> {
            ui.soft("Options", this::messageOptions, "Select");
            ui.icon("art/295.png", "Create message", "", this::compose);
            ui.icon("art/308.png", "Inbox", "", this::inbox);
            ui.icon("art/300.png", "E-mail", "", this::email);
            int count = ui.prefs().contains(DRAFTS) ? drafts().length() : 0;
            ui.icon("art/437.png", "Drafts", count == 0 ? "" : messageCount(count), this::showDrafts);
            ui.icon("art/315.png", "Outbox", "", browser::outbox);
            ui.icon("art/327.png", "Sent items", "", () -> browser.messages(true));
            ui.icon("art/326.png", "Saved items", messageCount(TEMPLATES.length), () ->
                    ui.menu("Saved items", () -> ui.item("Templates", messageCount(TEMPLATES.length),
                            () -> templates(this::forward))));
            ui.icon("art/436.png", "Delivery reports", "", browser::reports);
            ui.icon("art/307.png", "IMs", "", this::instantMessages);
            ui.icon("art/336.png", "Voice messages", "", this::voiceMessages);
            ui.icon("art/309.png", "Info messages", "", null);
            ui.icon("art/322.png", "Serv. commands", "", () -> dial(""));
            ui.icon("art/368.png", "Delete messages", "", () -> ui.menu("Delete messages", () -> {
                ui.item("Android messages", "Manage messages there", this::openMessages);
                ui.item("Drafts", "Select a local draft", this::showDrafts);
            }));
            ui.icon("art/328.png", "Message settings", "", this::messageSettings);
        });
    }

    private static String messageCount(int n) { return n + (n == 1 ? " message" : " messages"); }

    private void messageOptions() {
        ui.menu("Options", () -> {
            ui.item("Create message", this::compose);
            ui.item("Templates", () -> templates(this::forward));
            ui.item("Android messages", this::openMessages);
            ui.item("Message settings", this::messageSettings);
        });
    }

    private void email() {
        ui.menu("E-mail", () -> {
            ui.item("Open mailbox", "Android e-mail", () -> ui.launch(
                    Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL)));
            ui.item("Create e-mail", "Confirm in Android",
                    () -> ui.launch(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))));
        });
    }

    private void instantMessages() {
        ui.menu("IMs", () -> {
            ui.item("Android messages", this::openMessages);
            ui.item("Share text", "Choose an app", () -> ui.edit("Message", "", InputType.TYPE_CLASS_TEXT,
                    text -> {
                        if (text.trim().isEmpty()) { ui.note("Empty message"); return; }
                        if (text.length() > MAX_TEXT) { ui.note("Maximum " + MAX_TEXT + " characters"); return; }
                        ui.launch(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, text), "Share text"));
                    }));
        });
    }

    private void voiceMessages() {
        ui.menu("Voice messages", () -> {
            ui.item("Open dialler", "Hold 1 for voicemail", () -> ui.launch(new Intent(Intent.ACTION_DIAL)));
            ui.item("Voice mailbox no.", () -> dial(""));
            ui.item("Voicemail settings", () -> ui.launch(new Intent(TelephonyManager.ACTION_CONFIGURE_VOICEMAIL)));
        });
    }

    private void messageSettings() {
        ui.menu("Message settings", () -> {
            ui.item("Default SMS app", () -> ui.launch(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)));
            String pkg = Sms.getDefaultSmsPackage(ui.activity());
            if (pkg != null) ui.item("Notifications", () -> ui.launch(
                    new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)));
            ui.item("Android messages", "Manage in app", this::openMessages);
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
