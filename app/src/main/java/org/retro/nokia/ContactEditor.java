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
import android.provider.ContactsContract.Intents.Insert;
import android.provider.ContactsContract.RawContacts;

import java.util.ArrayList;
import java.util.concurrent.ExecutorService;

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
    private final ContactForm form;

    ContactEditor(Ui ui, ExecutorService worker, Runnable changed, Entry entry) {
        this.ui = ui;
        this.worker = worker;
        this.changed = changed;
        original = entry;
        create = entry.phoneId == 0;
        form = new ContactForm(ui, entry, this::confirm, this::external);
    }

    void open() {
        ui.panel(form);
    }

    private void external() {
        if (!create) {
            ui.launch(new Intent(Intent.ACTION_EDIT, original.lookup));
            return;
        }
        Intent add = new Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI);
        add.putExtra(Insert.NAME, form.name());
        if (!form.number().isEmpty()) {
            add.putExtra(Insert.PHONE, form.number()).putExtra(Insert.PHONE_TYPE, Phone.TYPE_MOBILE);
            if (!form.home().isEmpty()) {
                add.putExtra(Insert.SECONDARY_PHONE, form.home())
                        .putExtra(Insert.SECONDARY_PHONE_TYPE, Phone.TYPE_HOME);
            }
        } else if (!form.home().isEmpty()) {
            add.putExtra(Insert.PHONE, form.home()).putExtra(Insert.PHONE_TYPE, Phone.TYPE_HOME);
        }
        ui.launch(add);
    }

    private boolean rename() {
        return original.nameEditable && (!form.first().equals(original.first) || !form.last().equals(original.last));
    }

    private static boolean valid(String number) {
        return Comms.smsNumber(CommsDial.normalize(number));
    }

    private void confirm() {
        if (form.saving || form.saved) return;
        String number = form.number(), home = form.home();
        boolean changedNumber = !number.equals(original.number);
        if (!create && !rename() && !changedNumber) { ui.note("No changes"); return; }
        if (rename() && form.name().isEmpty()) { ui.note("Enter a name"); return; }
        if (create && number.isEmpty() && home.isEmpty()) {
            form.focusNumber(false);
            ui.note("Enter a number");
            return;
        }
        if ((create ? !number.isEmpty() : changedNumber) && !valid(number)) {
            form.focusNumber(false);
            ui.note("Invalid phone number");
            return;
        }
        if (create && !home.isEmpty() && !valid(home)) {
            form.focusNumber(true);
            ui.note("Invalid home number");
            return;
        }
        String details = form.name();
        if (!number.isEmpty()) details += "\n" + (create ? "Mobile: " : "") + number;
        if (!home.isEmpty()) details += "\nHome: " + home;
        ui.confirm((create ? "Save new contact?" : "Update contact?") + "\n" + details.trim(),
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
            if (!form.first().equals(original.first)) name.withValue(StructuredName.GIVEN_NAME, form.first());
            if (!form.last().equals(original.last)) name.withValue(StructuredName.FAMILY_NAME, form.last());
            ops.add(name.build());
        }
        if (create) {
            if (!form.number().isEmpty()) ops.add(newPhone(Phone.TYPE_MOBILE, form.number()));
            if (!form.home().isEmpty()) ops.add(newPhone(Phone.TYPE_HOME, form.home()));
        } else if (!original.number.equals(form.number())) {
            ops.add(update(original.phoneId, original.version, Phone.CONTENT_ITEM_TYPE)
                    .withValue(Phone.NUMBER, form.number()).build());
        }
        return ops;
    }

    private ContentProviderOperation newPhone(int type, String number) {
        return insert(Phone.CONTENT_ITEM_TYPE).withValue(Phone.TYPE, type)
                .withValue(Phone.NUMBER, number).build();
    }

    private void save() {
        if (form.saving || form.saved || worker.isShutdown()) return;
        if (!create && ui.activity().checkSelfPermission(Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) { ui.note("Access not granted"); return; }
        ArrayList<ContentProviderOperation> ops = operations();
        form.saving = true;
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
                form.saving = false;
                form.saved = success;
                if (success) changed.run();
                ui.refresh();
                ui.note(success ? "Contact saved" : "Contact not saved");
            });
        });
    }
}
