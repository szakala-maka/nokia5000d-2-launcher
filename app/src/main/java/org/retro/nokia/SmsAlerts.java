package org.retro.nokia;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

/** No sender, address, text or WAP data in the notification. */
final class SmsAlerts {
    private static final String CHANNEL = "messages";

    static void inbox(Context context) {
        post(context, 1, "New text message", "Open Inbox", openInbox(context));
    }

    static void status(Context context, String detail) {
        post(context, 2, "Text messages", detail, openInbox(context));
    }

    static void multimedia(Context context, boolean saved) {
        post(context, 3, "MMS download unsupported",
                saved ? "Notice saved privately on this phone" : "Could not save MMS notice",
                openInbox(context));
    }

    static boolean review(Context context, Intent compose) {
        return post(context, 4, "Reply pending", "Tap to review before sending", compose);
    }

    private static Intent openInbox(Context context) {
        return new Intent(context, Home.class).setAction("org.retro.nokia.INBOX");
    }

    private static boolean post(Context context, int id, String title, String detail, Intent open) {
        try {
            if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) return false;
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager == null || !manager.areNotificationsEnabled()) return false;
            manager.createNotificationChannel(new NotificationChannel(CHANNEL, "Messages",
                    NotificationManager.IMPORTANCE_DEFAULT));
            if (manager.getNotificationChannel(CHANNEL).getImportance() == NotificationManager.IMPORTANCE_NONE)
                return false;
            PendingIntent tap = PendingIntent.getActivity(context, id, open,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            manager.notify(id, new Notification.Builder(context, CHANNEL)
                    .setSmallIcon(android.R.drawable.stat_notify_chat)
                    .setCategory(Notification.CATEGORY_MESSAGE)
                    .setVisibility(Notification.VISIBILITY_PRIVATE)
                    .setContentTitle(title).setContentText(detail)
                    .setAutoCancel(true).setContentIntent(tap).build());
            return true;
        } catch (RuntimeException unavailable) {
            return false; // Notification settings must not interfere with persistence.
        }
    }
}
