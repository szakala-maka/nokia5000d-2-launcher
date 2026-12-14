package org.retro.nokia;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Private target for call-specific, immutable decline and hang-up intents. */
public final class PhoneReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent) {
        PhoneService service=PhoneService.current();
        if (service!=null) service.notificationAction(intent);
    }
}
