package org.retro.nokia;

import android.Manifest;
import android.content.ContentProviderOperation;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.CommonDataKinds.StructuredName;
import android.provider.ContactsContract.Data;
import android.provider.ContactsContract.RawContacts;
import android.text.InputType;

import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/** A single phone row and its own raw contact. Never edit another linked account's fields. */
final class ContactEditor {
    static final class Entry {
        final long phoneId, rawId, version;
        final String number;
        final Uri lookup;
        long nameId, nameVersion;
        String first = "", last = "";
        boolean nameEditable = true;

        Entry(String number, long phoneId, long rawId, long version, Uri lookup) {
            this.number = number;
            this.phoneId = phoneId;
            this.rawId = rawId;
            this.version = version;
            this.lookup = lookup;
        }

        void loadName(ContentResolver resolver, CancellationSignal token) {
            try (Cursor c = resolver.query(Data.CONTENT_URI, new String[]{Data._ID, Data.DATA_VERSION,
                    StructuredName.GIVEN_NAME, StructuredName.FAMILY_NAME, StructuredName.DISPLAY_NAME},
                    Data.RAW_CONTACT_ID + " = ? AND " + Data.MIMETYPE + " = ?",
                    new String[]{Long.toString(rawId), StructuredName.CONTENT_ITEM_TYPE}, null, token)) {
                if (c == null) { nameEditable = false; return; }
                if (!c.moveToFirst()) return;
                nameId = c.getLong(0);
                nameVersion = c.getLong(1);
                first = c.isNull(2) ? "" : c.getString(2);
                last = c.isNull(3) ? "" : c.getString(3);
                // Leave ambiguous or display-only names to the Android editor.
                nameEditable = !(first.isEmpty() && last.isEmpty() && !c.isNull(4)) && !c.moveToNext();
            }
        }
    }

    private final Ui ui;
    private final ExecutorService worker;
    private final Runnable changed;
    private final Entry original;
    private final boolean create;
    private String first, last, number;
    private boolean saving, saved;

    ContactEditor(Ui ui, ExecutorService worker, Runnable changed, Entry entry) {
        this.ui = ui;
        this.worker = worker;
        this.changed = changed;
        original = entry;
        create = entry.phoneId == 0;
        first = entry.first;
        last = entry.last;
        number = entry.number;
    }

    void open() {
        ui.menu(create ? "Add new" : "Edit contact", () -> {
            if (saved) { ui.item("Contact saved", "Done", ui::back); return; }
            if (saving) { ui.disabled("Saving..."); return; }
            if (original.nameEditable) {
                field("First name", first, InputType.TYPE_CLASS_TEXT, value -> first = value);
                field("Last name", last, InputType.TYPE_CLASS_TEXT, value -> last = value);
            }
            field("Phone number", number, InputType.TYPE_CLASS_PHONE, value -> number = value);
            ui.item("Save", create ? "New Android contact" : "Update this contact", this::confirm);
            ui.soft("Save", this::confirm, "Select");
            if (create || original.lookup != null) ui.item("Android editor", this::external);
        });
    }

    private void field(String label, String value, int type, Consumer<String> set) {
        ui.icon(null, label, value.isEmpty() ? "(empty)" : value, () ->
                ui.edit(label, value, type, input -> {
                    set.accept(input.trim());
                    ui.refresh();
                }));
    }

    private void external() {
        if (!create) {
            ui.launch(new Intent(Intent.ACTION_EDIT, original.lookup));
            return;
        }
        Intent add = new Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI);
        add.putExtra(ContactsContract.Intents.Insert.NAME, (first + " " + last).trim());
        add.putExtra(ContactsContract.Intents.Insert.PHONE, number);
        ui.launch(add);
    }

    private boolean rename() {
        return !first.equals(original.first) || !last.equals(original.last);
    }

    private void confirm() {
        if (saving || saved) return;
        if (!create && !rename() && number.equals(original.number)) { ui.note("No changes"); return; }
        if (rename() && first.isEmpty() && last.isEmpty()) { ui.note("Enter a name"); return; }
        if ((create || !number.equals(original.number)) && !Comms.smsNumber(CommsDial.normalize(number))) {
            ui.note("Invalid phone number");
            return;
        }
        String name = (first + " " + last).trim();
        ui.confirm((create ? "Save new contact?" : "Update contact?") + "\n" + name + "\n" + number,
                () -> ui.permit(Manifest.permission.WRITE_CONTACTS, this::save));
    }

    private ContentProviderOperation.Builder insert(String mime) {
        ContentProviderOperation.Builder row = ContentProviderOperation.newInsert(Data.CONTENT_URI)
                .withValue(Data.MIMETYPE, mime);
        return create ? row.withValueBackReference(Data.RAW_CONTACT_ID, 0)
                : row.withValue(Data.RAW_CONTACT_ID, original.rawId);
    }

    private ContentProviderOperation.Builder update(long id, long version, String mime) {
        return ContentProviderOperation.newUpdate(Data.CONTENT_URI)
                .withSelection(Data._ID + "=? AND " + Data.RAW_CONTACT_ID + "=? AND "
                        + Data.DATA_VERSION + "=? AND " + Data.MIMETYPE + "=?",
                        new String[]{Long.toString(id), Long.toString(original.rawId),
                                Long.toString(version), mime})
                .withExpectedCount(1);
    }

    private ArrayList<ContentProviderOperation> operations() {
        ArrayList<ContentProviderOperation> ops = new ArrayList<>();
        if (create) {
            ops.add(ContentProviderOperation.newInsert(RawContacts.CONTENT_URI)
                    .withValue(RawContacts.ACCOUNT_TYPE, null)
                    .withValue(RawContacts.ACCOUNT_NAME, null).build());
        }
        if (rename()) {
            if (!create && original.nameId == 0) {
                ops.add(ContentProviderOperation.newAssertQuery(Data.CONTENT_URI)
                        .withSelection(Data.RAW_CONTACT_ID + "=? AND " + Data.MIMETYPE + "=?",
                                new String[]{Long.toString(original.rawId), StructuredName.CONTENT_ITEM_TYPE})
                        .withExpectedCount(0).build());
            }
            ContentProviderOperation.Builder name = original.nameId == 0 ? insert(StructuredName.CONTENT_ITEM_TYPE)
                    : update(original.nameId, original.nameVersion, StructuredName.CONTENT_ITEM_TYPE);
            ops.add(name.withValue(StructuredName.GIVEN_NAME, first)
                    .withValue(StructuredName.FAMILY_NAME, last).build());
        }
        if (create || !original.number.equals(number)) {
            ContentProviderOperation.Builder phone = create
                    ? insert(Phone.CONTENT_ITEM_TYPE).withValue(Phone.TYPE, Phone.TYPE_MOBILE)
                    : update(original.phoneId, original.version, Phone.CONTENT_ITEM_TYPE);
            ops.add(phone.withValue(Phone.NUMBER, number).build());
        }
        return ops;
    }

    private void save() {
        if (saving || saved || worker.isShutdown()) return;
        if (!create && ui.activity().checkSelfPermission(Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) { ui.note("Access not granted"); return; }
        ArrayList<ContentProviderOperation> ops = operations();
        saving = true;
        ui.refresh();
        Handler main = new Handler(Looper.getMainLooper());
        worker.execute(() -> {
            boolean ok;
            try {
                ui.activity().getContentResolver().applyBatch(ContactsContract.AUTHORITY, ops);
                ok = true;
            } catch (android.os.RemoteException | android.content.OperationApplicationException | RuntimeException e) {
                ok = false;
            }
            boolean success = ok;
            main.post(() -> {
                if (worker.isShutdown()) return;
                saving = false;
                saved = success;
                if (success) changed.run();
                ui.refresh();
                ui.note(success ? "Contact saved" : "Contact not saved");
            });
        });
    }
}
