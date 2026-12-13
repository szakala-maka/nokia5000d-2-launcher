package org.retro.nokia;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.provider.CallLog.Calls;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.Telephony.Sms;
import android.text.InputType;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;

/** Snapshots are scoped to a menu. Provider data is never written to preferences. */
final class CommsBrowser {
    private static final int LIMIT = 50;
    private final Ui ui;
    private final Comms comms;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private CancellationSignal active;

    CommsBrowser(Ui ui, Comms comms) {
        this.ui = ui;
        this.comms = comms;
    }

    void close() {
        if (active != null) active.cancel();
        worker.shutdownNow();
    }

    private static String value(Cursor cursor, int index) {
        return cursor.isNull(index) ? "" : cursor.getString(index);
    }

    private static String date(long millis) {
        return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(millis));
    }

    void names(String filter, Consumer<String> picked) {
        new Page("Names", Manifest.permission.READ_CONTACTS, "Contacts", comms::openContacts) {
            volatile String search = filter;

            @Override void tools() {
                ui.item("Search", search, () -> ui.edit("Find contact", search, InputType.TYPE_CLASS_TEXT, input -> {
                    search = input.trim();
                    reload();
                }));
                if (!search.isEmpty()) ui.item("Show all", () -> { search = ""; reload(); });
            }

            @Override List<Row> query(CancellationSignal token) {
                String term = search;
                Uri uri = term.isEmpty() ? Phone.CONTENT_URI : Uri.withAppendedPath(
                        Phone.CONTENT_FILTER_URI, Uri.encode(term));
                uri = uri.buildUpon().appendQueryParameter(ContactsContract.LIMIT_PARAM_KEY,
                        Integer.toString(LIMIT)).build();
                return read(token, uri, new String[]{Phone.DISPLAY_NAME, Phone.NUMBER,
                        Phone.CONTACT_ID, Phone.LOOKUP_KEY}, null, null, Phone.SORT_KEY_PRIMARY + " ASC", c -> {
                    String number = value(c, 1);
                    String name = c.isNull(0) ? number : c.getString(0);
                    Uri contact = ContactsContract.Contacts.getLookupUri(c.getLong(2), value(c, 3));
                    return new Row(name, number, () -> {
                        if (picked == null) person(name, number, contact);
                        else if (Comms.smsNumber(CommsDial.normalize(number))) {
                            ui.back();
                            picked.accept(number);
                        } else ui.note("Invalid SMS number");
                    });
                });
            }
        }.open();
    }

    private void person(String name, String number, Uri contact) {
        ui.menu(name, () -> {
            ui.item("Phone number", number, () -> ui.info(name, number));
            actions(number, false);
            if (contact != null) {
                ui.item("View contact", () -> ui.launch(new Intent(Intent.ACTION_VIEW, contact)));
                ui.item("Edit contact", () -> ui.launch(new Intent(Intent.ACTION_EDIT, contact)));
            }
        });
    }

    private void actions(String address, boolean save) {
        String number = CommsDial.normalize(address);
        if (number.isEmpty() || number.equals("+")) return;
        ui.item("Call", () -> comms.call(number));
        if (Comms.smsNumber(number)) ui.item("Write message", () -> comms.write(number));
        ui.item("Edit number", () -> comms.dial(number));
        if (save) ui.item("Save contact", () -> comms.saveContact(number));
    }

    void messages(boolean sent) {
        new Page(sent ? "Sent items" : "Inbox", Manifest.permission.READ_SMS,
                "Messages", comms::openMessages) {
            @Override List<Row> query(CancellationSignal token) {
                return read(token, sent ? Sms.Sent.CONTENT_URI : Sms.Inbox.CONTENT_URI,
                        new String[]{Sms.ADDRESS, Sms.BODY, Sms.DATE}, null, null, Sms.DATE + " DESC", c -> {
                    String address = value(c, 0), body = value(c, 1), time = date(c.getLong(2));
                    String who = address.isEmpty() ? "Unknown" : address;
                    return new Row(who, Comms.preview(body), () -> ui.menu("Text message", () -> {
                        ui.item("Read", who, () -> ui.info(who, time + "\n\n" + body));
                        ui.item(sent ? "Sent" : "Received", time,
                                () -> ui.info("Details", who + "\n" + time));
                        actions(address, true);
                        ui.item("Forward", () -> comms.forward(body));
                    }));
                });
            }
        }.open();
    }

    private static String direction(int type) {
        switch (type) {
            case Calls.MISSED_TYPE: return "Missed";
            case Calls.OUTGOING_TYPE: return "Dialled";
            case Calls.INCOMING_TYPE: return "Received";
            case Calls.REJECTED_TYPE: return "Rejected";
            case Calls.BLOCKED_TYPE: return "Blocked";
            default: return "Call";
        }
    }

    void history(String title, int filter) {
        new Page(title, Manifest.permission.READ_CALL_LOG, "Call log", comms::openLog) {
            @Override List<Row> query(CancellationSignal token) {
                Uri uri = Calls.CONTENT_URI.buildUpon().appendQueryParameter(Calls.LIMIT_PARAM_KEY,
                        Integer.toString(LIMIT)).build();
                return read(token, uri, new String[]{Calls.NUMBER, Calls.NUMBER_PRESENTATION,
                        Calls.DATE, Calls.DURATION, Calls.TYPE}, filter == 0 ? null : Calls.TYPE + " = ?",
                        filter == 0 ? null : new String[]{Integer.toString(filter)}, Calls.DATE + " DESC", c -> {
                    int presentation = c.getInt(1);
                    String number = presentation == Calls.PRESENTATION_ALLOWED ? value(c, 0) : "";
                    String who = presentation == Calls.PRESENTATION_RESTRICTED ? "Private number"
                            : number.isEmpty() ? "Unknown" : number;
                    String time = date(c.getLong(2)), kind = direction(c.getInt(4));
                    long seconds = c.getLong(3);
                    String duration = seconds / 60 + " min " + seconds % 60 + " sec";
                    return new Row(who, kind + "  " + time, () -> ui.menu(kind, () -> {
                        ui.item("Details", who, () -> ui.info(kind, who + "\n" + time + "\n" + duration));
                        actions(number, true);
                    }));
                });
            }
        }.open();
    }

    private static final class Row {
        final String label, detail;
        final Runnable open;

        Row(String label, String detail, Runnable open) {
            this.label = label;
            this.detail = detail;
            this.open = open;
        }
    }

    private List<Row> read(CancellationSignal token, Uri uri, String[] fields, String selection,
                           String[] args, String order, Function<Cursor, Row> map) {
        Bundle query = new Bundle();
        query.putInt(ContentResolver.QUERY_ARG_LIMIT, LIMIT);
        query.putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, order);
        if (selection != null) {
            query.putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection);
            query.putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, args);
        }
        try (Cursor cursor = ui.activity().getContentResolver().query(uri, fields, query, token)) {
            if (cursor == null) return null;
            List<Row> result = new ArrayList<>();
            // Older providers can ignore the requested limit.
            while (result.size() < LIMIT && cursor.moveToNext()) {
                token.throwIfCanceled();
                result.add(map.apply(cursor));
            }
            return result;
        }
    }

    private abstract class Page implements Runnable {
        final String title, permission, source;
        final Runnable fallback;
        List<Row> rows;
        CancellationSignal pending;
        boolean failed;

        Page(String title, String permission, String source, Runnable fallback) {
            this.title = title;
            this.permission = permission;
            this.source = source;
            this.fallback = fallback;
        }

        abstract List<Row> query(CancellationSignal token);
        void tools() {}
        void open() { ui.menu(title, this); }

        boolean granted() {
            return ui.activity().checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
        }

        void reload() {
            if (pending != null) pending.cancel();
            rows = null;
            failed = false;
            ui.refresh();
        }

        @Override public void run() {
            if (!granted()) {
                if (pending != null) pending.cancel();
                rows = null;
                ui.item("Allow access", "Read " + source.toLowerCase() + " here",
                        () -> ui.permit(permission, this::reload));
            } else {
                tools();
                if (failed) ui.item("Access unavailable", "Try again", this::reload);
                else if (rows == null) {
                    ui.item("Loading...", "Cancel", () -> {
                        if (pending != null) pending.cancel();
                        ui.back();
                    });
                    if (pending == null || pending.isCanceled()) load();
                } else {
                    if (rows.isEmpty()) ui.item("No entries", "Refresh", this::reload);
                    for (Row row : rows) ui.item(row.label, row.detail, row.open);
                    if (!rows.isEmpty()) ui.item("Refresh", rows.size() + " shown", this::reload);
                }
            }
            ui.item("Open in Android", source, fallback);
        }

        private void load() {
            if (worker.isShutdown()) return;
            if (active != null) active.cancel();
            CancellationSignal token = new CancellationSignal();
            active = pending = token;
            Handler main = new Handler(Looper.getMainLooper());
            Runnable timeout = () -> {
                if (token.isCanceled() || pending != token || worker.isShutdown()) return;
                token.cancel();
                active = pending = null;
                failed = true;
                ui.refresh();
            };
            main.postDelayed(timeout, 8000);
            worker.execute(() -> {
                List<Row> result;
                try {
                    if (token.isCanceled()) return;
                    result = query(token);
                } catch (RuntimeException unavailable) {
                    // Providers may be missing, restricted by role, or revoked during a read.
                    result = null;
                } finally {
                    main.removeCallbacks(timeout);
                }
                List<Row> snapshot = result;
                main.post(() -> {
                    if (worker.isShutdown() || token.isCanceled()) return;
                    active = pending = null;
                    if (granted()) {
                        rows = snapshot;
                        failed = rows == null;
                    }
                    ui.refresh();
                });
            });
        }
    }
}
