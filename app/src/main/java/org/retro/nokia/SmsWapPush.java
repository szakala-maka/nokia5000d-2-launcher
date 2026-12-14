package org.retro.nokia;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony.Sms;

import java.io.IOException;

/** Opaque carrier notices only. Never open a URL or treat an MMS as a text message. */
public final class SmsWapPush extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (!Sms.Intents.WAP_PUSH_DELIVER_ACTION.equals(intent.getAction())
                || !"application/vnd.wap.mms-message".equals(intent.getType())) return;
        PendingResult result = goAsync();
        SmsDelivery.INCOMING.execute(() -> {
            try {
                if (!SmsTransport.isDefault(context)) return;
                byte[] pdu = intent.getByteArrayExtra("data");
                if (!SmsNotices.isNotice(pdu)) return;
                SmsNotices.save(context.getNoBackupFilesDir().toPath(), SmsDelivery.subscription(intent), pdu);
                SmsAlerts.multimedia(context, true);
            } catch (IOException | RuntimeException unavailable) {
                SmsAlerts.multimedia(context, false);
            } finally {
                result.finish();
            }
        });
    }
}
