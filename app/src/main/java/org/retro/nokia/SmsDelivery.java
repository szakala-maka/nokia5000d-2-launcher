package org.retro.nokia;

import android.content.BroadcastReceiver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Telephony.Sms;
import android.telephony.SmsMessage;
import android.telephony.SubscriptionManager;

import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Only the protected SMS_DELIVER broadcast, never the secondary SMS_RECEIVED broadcast. */
public final class SmsDelivery extends BroadcastReceiver {
    static final ExecutorService INCOMING = Executors.newSingleThreadExecutor();

    @Override public void onReceive(Context context, Intent intent) {
        if (!Sms.Intents.SMS_DELIVER_ACTION.equals(intent.getAction())) return;
        boolean ordered = isOrderedBroadcast();
        PendingResult result = goAsync();
        INCOMING.execute(() -> {
            try {
                if (!SmsTransport.isDefault(context)) return;
                save(context, intent);
                SmsAlerts.inbox(context);
            } catch (RuntimeException unavailable) {
                if (ordered) result.setResultCode(Sms.Intents.RESULT_SMS_GENERIC_ERROR);
                SmsAlerts.status(context, "Could not save incoming SMS");
            } finally {
                result.finish();
            }
        });
    }

    static int subscription(Intent intent) {
        return intent.getIntExtra(SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX,
                intent.getIntExtra("subscription", -1));
    }

    private static void save(Context context, Intent intent) {
        SmsMessage[] parts = Sms.Intents.getMessagesFromIntent(intent);
        if (parts == null || parts.length == 0 || parts[0] == null) throw new IllegalArgumentException();
        SmsMessage first = parts[0];
        String sender = first.getOriginatingAddress();
        StringBuilder text = new StringBuilder();
        for (SmsMessage part : parts) {
            if (part == null || !Objects.equals(sender, part.getOriginatingAddress())
                    || part.getMessageBody() == null) throw new IllegalArgumentException();
            text.append(part.getMessageBody());
        }
        ContentValues row = new ContentValues();
        row.put(Sms.ADDRESS, sender == null ? "Unknown" : sender);
        row.put(Sms.BODY, text.toString());
        row.put(Sms.DATE, System.currentTimeMillis());
        row.put(Sms.DATE_SENT, first.getTimestampMillis());
        row.put(Sms.PROTOCOL, first.getProtocolIdentifier());
        row.put(Sms.SERVICE_CENTER, first.getServiceCenterAddress());
        row.put(Sms.REPLY_PATH_PRESENT, first.isReplyPathPresent() ? 1 : 0);
        row.put(Sms.READ, 0);
        row.put(Sms.SEEN, 0);
        int sub = subscription(intent);
        if (sub >= 0) row.put(Sms.SUBSCRIPTION_ID, sub);
        Uri uri = context.getContentResolver().insert(Sms.Inbox.CONTENT_URI, row);
        if (uri == null || ContentUris.parseId(uri) <= 0) throw new IllegalStateException();
    }
}
