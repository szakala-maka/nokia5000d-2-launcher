package org.retro.nokia;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.provider.ContactsContract.Contacts;

import java.util.HashSet;
import java.util.function.BiConsumer;

/** RM-362 03.50 menus. Each handoff keeps the selected contact's lookup URI. */
final class ContactActions {
    private final Ui ui;
    private final Comms comms;
    private final Runnable changed;

    ContactActions(Ui ui, Comms comms, Runnable changed) {
        this.ui = ui;
        this.comms = comms;
        this.changed = changed;
    }

    static final class Contact {
        final String name, number, key, id;
        final Uri lookup;

        Contact(String name, String number, String key, String id, Uri lookup) {
            this.name = name;
            this.number = number;
            this.key = key;
            this.id = id;
            this.lookup = lookup;
        }

        String markKey() { return key.isEmpty() ? "id:" + id : key; }
    }

    // All matching pages share the same selection, without loading every phone row.
    static final class Marks {
        private final HashSet<String> exceptions = new HashSet<>();
        private boolean all;

        boolean marked(String key) { return all != exceptions.contains(key); }
        void toggle(String key) { if (!exceptions.add(key)) exceptions.remove(key); }
        void setAll(boolean value) { exceptions.clear(); all = value; }
        boolean full() { return all && exceptions.isEmpty(); }
        String icon(String key) {
            if (!all && exceptions.isEmpty()) return null;
            return marked(key) ? "art/227.png" : "art/228.png";
        }
    }

    void names(BiConsumer<String,Runnable> add, Contact c, Marks marks) {
        if (c != null) add.accept("Send message", () -> message(c,true));
        add.accept("Add new contact", () -> comms.saveContact(""));
        add.accept("Add new group", () -> ui.confirm(
                "Open Android Contacts? Choose Create label or New group if available.", comms::openContacts));
        if (c == null) return;
        add.accept("Edit contact", () -> android(c, "Edit this contact", true));
        add.accept("Delete contact", () -> delete(c, true));
        add.accept("Move contact", () -> android(c, "Choose Move to another account if available", false));
        add.accept("Copy contact", () -> android(c, "Choose Copy to another account if available", false));
        add.accept(marks.marked(c.markKey()) ? "Unmark" : "Mark", () -> {
            marks.toggle(c.markKey());
            ui.refresh();
        });
        add.accept(marks.full() ? "Unmark all" : "Mark all", () -> {
            marks.setAll(!marks.full());
            ui.refresh();
        });
    }

    void details(BiConsumer<String,Runnable> add, Contact c, boolean name, Runnable edit, Runnable view) {
        String dial = CommsDial.normalize(c.number);
        add.accept("Add detail", () -> addDetail(c));
        if (!name) add.accept("Send message", () -> message(c,false));
        add.accept("Add image", () -> android(c, "Choose Add photo", true));
        add.accept("Edit", edit);
        add.accept(name ? "Delete contact" : "Delete", () -> delete(c, name));
        if (!name) {
            add.accept("View", view);
            add.accept("Set as default", () -> android(c, "Hold " + c.number + " and choose Set default if available", false));
            add.accept("Change type", () -> android(c, "Change the label for " + c.number, true));
            add.accept("Copy number", () -> copy(c.number));
        }
        add.accept("Send business card", () -> share(c));
        if (!name) {
            add.accept("Use number", () -> comms.dial(c.number));
            add.accept("Speed dial", () -> speed(dial));
            add.accept("Edit number", () -> comms.dial(c.number));
            if (c.lookup != null) add.accept("View in Android", () -> open(c, false));
        }
    }

    private void message(Contact c,boolean allNumbers) {
        String number = CommsDial.normalize(c.number);
        if (allNumbers || Comms.smsNumber(number)) comms.fromContact(c,allNumbers);
        else ui.note("Invalid phone number");
    }

    private void addDetail(Contact c) {
        ui.compact(c.name, () -> {
            for (String field : new String[]{"Number", "E-mail address", "Web address", "Company",
                    "Job title", "Formal name", "Nickname", "Postal address", "User ID", "Birthday", "Note", "Image"}) {
                ui.item(field, () -> android(c, "Add " + field + " if available", true));
            }
        });
    }

    private void delete(Contact c, boolean whole) {
        android(c, whole ? "Choose Delete contact in the menu and confirm there"
                : "Remove only " + c.number + " and save", true);
    }

    private void android(Contact c, String instruction, boolean edit) {
        if (c.lookup == null) { ui.note("Contact unavailable"); return; }
        ui.confirm("Open " + c.name + " in Android Contacts?\n" + instruction + ".", () -> open(c, edit));
    }

    private void open(Contact c, boolean edit) {
        try {
            ui.activity().startActivity(new Intent(edit ? Intent.ACTION_EDIT : Intent.ACTION_VIEW, c.lookup));
            changed.run();
        } catch (RuntimeException unavailable) {
            if (edit) open(c, false);
            else ui.note("Android contact unavailable");
        }
    }

    private void copy(String number) {
        try {
            ClipboardManager clipboard = ui.activity().getSystemService(ClipboardManager.class);
            clipboard.setPrimaryClip(ClipData.newPlainText("Phone number", number));
            ui.note("Number copied");
        } catch (RuntimeException unavailable) {
            ui.note("Clipboard unavailable");
        }
    }

    private void share(Contact c) {
        if (c.key.isEmpty()) { ui.note("Business card unavailable"); return; }
        ui.confirm("Share the full contact card for " + c.name + "?", () -> {
            Uri card = Uri.withAppendedPath(Contacts.CONTENT_VCARD_URI, c.key);
            Intent send = new Intent(Intent.ACTION_SEND).setType(Contacts.CONTENT_VCARD_TYPE)
                    .putExtra(Intent.EXTRA_STREAM, card).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newRawUri("Business card", card));
            ui.launch(Intent.createChooser(send, "Send business card"));
        });
    }

    private void speed(String number) {
        if (!Comms.smsNumber(number)) { ui.note("Invalid phone number"); return; }
        ui.menu("Speed dial", () -> {
            for (int i = 2; i <= 9; i++) {
                String key = Integer.toString(i), pref = "comms.speed." + key;
                String old = ui.prefs().getString(pref, "");
                String question = old.isEmpty() ? "Assign " + number : "Replace " + old + " with " + number;
                ui.item(key, old.isEmpty() ? "Assign" : old, () ->
                        ui.confirm(question + " on key " + key + "?", () -> {
                            ui.prefs().edit().putString(pref, number).apply();
                            ui.back();
                        }));
            }
        });
    }
}
