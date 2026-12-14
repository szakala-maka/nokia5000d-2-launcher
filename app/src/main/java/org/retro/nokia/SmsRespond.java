package org.retro.nokia;

import android.app.Service;
import android.content.Intent;
import android.net.Uri;
import android.os.IBinder;
import android.telephony.TelephonyManager;
import android.widget.Toast;

/** Telecom quick replies require review in Home. No background sending or activity launch. */
public final class SmsRespond extends Service {
    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            if (intent != null && TelephonyManager.ACTION_RESPOND_VIA_MESSAGE.equals(intent.getAction())
                    && SmsTransport.isDefault(this) && !offer(intent)) {
                Toast.makeText(this, "Reply not sent. Open Messaging", Toast.LENGTH_LONG).show();
            }
        } finally {
            stopSelf(startId);
        }
        return START_NOT_STICKY;
    }

    private boolean offer(Intent intent) {
        Uri data = intent.getData();
        if (data == null || !data.isOpaque() || data.getFragment() != null
                || !("smsto".equals(data.getScheme()) || "sms".equals(data.getScheme()))) return false;
        String address = CommsDial.normalize(data.getSchemeSpecificPart());
        CharSequence value = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
        String body = value == null ? "" : value.toString();
        if (!SmsParts.valid(address, body)) return false;
        Intent compose = new Intent(this, Home.class).setAction(Intent.ACTION_SENDTO)
                .setData(Uri.fromParts("smsto", address, null)).putExtra("sms_body", body);
        return SmsAlerts.review(this, compose);
    }
}
