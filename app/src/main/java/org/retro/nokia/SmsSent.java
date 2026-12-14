package org.retro.nokia;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Telephony.Sms;

import java.util.ArrayList;

/** Private, one-shot modem callbacks. A sent result is not proof of delivery. */
public final class SmsSent extends BroadcastReceiver {
    private static SharedPreferences progress(Context context) {
        return context.getSharedPreferences("sms.parts", Context.MODE_PRIVATE);
    }

    private static String key(long id, long date) {
        return "org.retro.nokia.SENT." + id + "." + date;
    }

    static ArrayList<PendingIntent> prepare(Context context, long id, long date, int count) {
        String key = key(id, date);
        if (!progress(context).edit().putString(key, SmsParts.pending(count)).commit())
            throw new IllegalStateException("Cannot track SMS");
        ArrayList<PendingIntent> results = new ArrayList<>(count);
        for (int part = 0; part < count; part++) {
            Intent result = new Intent(context, SmsSent.class).setAction(key)
                    .putExtra("id", id).putExtra("date", date).putExtra("part", part);
            results.add(PendingIntent.getBroadcast(context, part, result,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_ONE_SHOT));
        }
        return results;
    }

    @Override public void onReceive(Context context, Intent intent) {
        long id = intent.getLongExtra("id", -1);
        long date = intent.getLongExtra("date", -1);
        int part = intent.getIntExtra("part", -1);
        if (id <= 0 || date <= 0 || !key(id, date).equals(intent.getAction())) return;
        int result = getResultCode();
        PendingResult pending = goAsync();
        SmsTransport.OUTGOING.execute(() -> {
            try {
                record(context, id, date, part, result);
            } catch (RuntimeException unavailable) {
                SmsAlerts.status(context, "Could not update SMS status");
            } finally {
                pending.finish();
            }
        });
    }

    private static void record(Context context, long id, long date, int part, int result) {
        String key = key(id, date);
        SharedPreferences store = progress(context);
        String state = store.getString(key, "");
        String next = SmsParts.accept(state, part, result == Activity.RESULT_OK);
        if (state.equals(next)) return; // duplicate or already terminal
        if (SmsParts.FAILED.equals(next) || SmsParts.SENT.equals(next)) {
            finishRow(context, id, date, result);
            if (result != Activity.RESULT_OK) SmsAlerts.status(context, "Sending failed. Check Outbox");
        } else if (!store.edit().putString(key, next).commit()) {
            SmsAlerts.status(context, "Could not save multipart SMS status");
        }
    }

    static void finishRow(Context context, long id, long date, int result) {
        try {
            // A failure closes the entire message immediately, even if other parts are in flight.
            progress(context).edit().remove(key(id, date)).commit();
            if (!SmsTransport.isDefault(context)) return;
            ContentValues row = new ContentValues();
            boolean ok = result == Activity.RESULT_OK;
            row.put(Sms.TYPE, ok ? Sms.MESSAGE_TYPE_SENT : Sms.MESSAGE_TYPE_FAILED);
            if (ok) row.put(Sms.DATE_SENT, System.currentTimeMillis());
            else row.put(Sms.ERROR_CODE, result);
            int changed = context.getContentResolver().update(ContentUris.withAppendedId(Sms.CONTENT_URI, id),
                    row, Sms.TYPE + "=? AND " + Sms.DATE + "=?",
                    new String[]{Integer.toString(Sms.MESSAGE_TYPE_OUTBOX), Long.toString(date)});
            if (changed == 0) SmsAlerts.status(context, "Could not update SMS status");
        } catch (RuntimeException unavailable) {
            SmsAlerts.status(context, "Could not update SMS status");
        }
    }
}
