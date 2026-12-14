package org.retro.nokia;

import android.Manifest;
import android.app.Activity;
import android.app.PendingIntent;
import android.app.role.RoleManager;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Telephony.Sms;
import android.telephony.SmsManager;
import android.telephony.SubscriptionManager;

import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Entry point only for a confirmed, single-recipient text. No automatic retries. */
final class SmsTransport {
    // Serialize the outbox insert, modem submission and per-part result updates.
    static final ExecutorService OUTGOING = Executors.newSingleThreadExecutor();
    private static final AtomicBoolean submitting = new AtomicBoolean();

    static boolean isDefault(Context context) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                RoleManager roles = context.getSystemService(RoleManager.class);
                return roles != null && roles.isRoleHeld(RoleManager.ROLE_SMS);
            }
            return context.getPackageName().equals(Sms.getDefaultSmsPackage(context));
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    static void send(Ui ui, String recipient, String body, Runnable queued) {
        Activity activity = ui.activity();
        if (activity.isFinishing() || activity.isDestroyed()) return;
        if (!SmsParts.valid(recipient, body)) {
            ui.note("Check SMS number and text");
            return;
        }
        if (!submitting.compareAndSet(false, true)) {
            ui.note("Sending in progress");
            return;
        }
        OUTGOING.execute(() -> {
            String error = submit(activity.getApplicationContext(), recipient, body);
            activity.runOnUiThread(() -> {
                submitting.set(false);
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (error == null) queued.run();
                else ui.note(error);
            });
        });
    }

    @SuppressWarnings("deprecation")
    private static SmsManager manager(Context context, int sub) {
        if (Build.VERSION.SDK_INT >= 31) {
            return context.getSystemService(SmsManager.class).createForSubscriptionId(sub);
        }
        return SmsManager.getSmsManagerForSubscriptionId(sub);
    }

    private static String submit(Context context, String recipient, String body) {
        long id = -1;
        long date = System.currentTimeMillis();
        boolean dispatching = false;
        try {
            if (!isDefault(context) || context.checkSelfPermission(Manifest.permission.SEND_SMS)
                    != PackageManager.PERMISSION_GRANTED) return "Check default SMS app and permission";
            int sub = SubscriptionManager.getDefaultSmsSubscriptionId();
            if (sub < 0 || sub == SubscriptionManager.DEFAULT_SUBSCRIPTION_ID)
                return "Choose a default SMS SIM in Android";
            SmsManager manager = manager(context, sub);
            ArrayList<String> parts = manager.divideMessage(body);
            if (parts.isEmpty() || parts.size() > 255 || !body.equals(String.join("", parts)))
                return "Unable to split SMS";

            ContentValues row = new ContentValues();
            row.put(Sms.ADDRESS, recipient);
            row.put(Sms.BODY, body);
            row.put(Sms.DATE, date);
            row.put(Sms.SUBSCRIPTION_ID, sub);
            row.put(Sms.READ, 1);
            row.put(Sms.SEEN, 1);
            row.put(Sms.TYPE, Sms.MESSAGE_TYPE_OUTBOX);
            row.put(Sms.STATUS, Sms.STATUS_NONE);
            Uri uri = context.getContentResolver().insert(Sms.Outbox.CONTENT_URI, row);
            if (uri == null || (id = ContentUris.parseId(uri)) <= 0) return "Cannot save to Outbox";
            ArrayList<PendingIntent> callbacks = SmsSent.prepare(context, id, date, parts.size());
            if (sub != SubscriptionManager.getDefaultSmsSubscriptionId() || !isDefault(context)
                    || context.checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
                SmsSent.finishRow(context, id, date, SmsManager.RESULT_ERROR_GENERIC_FAILURE);
                return "SMS settings changed. Not sent";
            }
            dispatching = true;
            if (parts.size() == 1) {
                manager.sendTextMessage(recipient, null, body, callbacks.get(0), null);
            } else {
                manager.sendMultipartTextMessage(recipient, null, parts, callbacks, null);
            }
            return null;
        } catch (RuntimeException unavailable) {
            if (id >= 0) SmsSent.finishRow(context, id, date, SmsManager.RESULT_ERROR_GENERIC_FAILURE);
            return dispatching ? "SMS status uncertain. Check Outbox" : "Cannot queue SMS";
        }
    }
}
