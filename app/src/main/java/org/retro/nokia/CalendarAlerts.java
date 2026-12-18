package org.retro.nokia;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** One inexact wakeup for the whole calendar. A broadcast only asks us to re-read the notes.
 * The private cursor survives boot and package replacement but is excluded from s40 transfers.
 * Call schedule after any change to the saved notes, including import and restore.
 */
public final class CalendarAlerts extends BroadcastReceiver {
    private static final String FIRE="org.retro.nokia.CALENDAR_ALARM";

    @Override public void onReceive(Context context,Intent intent) {
        schedule(context);
    }

    static boolean enabled(Context context) {
        if (Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                !=PackageManager.PERMISSION_GRANTED) return false;
        NotificationManager manager=context.getSystemService(NotificationManager.class);
        return manager!=null && manager.areNotificationsEnabled();
    }

    static synchronized void schedule(Context context) {
        SharedPreferences state=context.getSharedPreferences("calendarAlarms",Context.MODE_PRIVATE);
        ZoneId zone=ZoneId.systemDefault();
        long pending=zone.getId().equals(state.getString("zone",null)) ? state.getLong("next",0) : 0;
        Plan plan=new Plan(System.currentTimeMillis(),zone,pending);
        for (CalendarEntry entry:CalendarEntry.all(context.getSharedPreferences("s40",Context.MODE_PRIVATE)))
            plan.add(entry);

        try {
            AlarmManager alarms=context.getSystemService(AlarmManager.class);
            if (alarms!=null) {
                // Reusing this PendingIntent replaces any previous wakeup without carrying note data.
                PendingIntent wake=PendingIntent.getBroadcast(context,0,
                        new Intent(context,CalendarAlerts.class).setAction(FIRE),PendingIntent.FLAG_IMMUTABLE);
                if (plan.next==0) alarms.cancel(wake);
                else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,plan.next,wake);
            }
        } catch (SecurityException | IllegalStateException unavailable) {
            // Still deliver due notes. The next startup or edit retries the wakeup.
        }
        state.edit().putString("zone",zone.getId()).putLong("next",plan.next).apply();
        post(context,plan.tone,false,plan.now);
        post(context,plan.silent,true,plan.now);
    }

    static final class Plan {
        final List<String> tone=new ArrayList<>(), silent=new ArrayList<>();
        final ZoneId zone;
        final long now, from;
        long next;

        Plan(long now,ZoneId zone,long pending) {
            this.now=now;
            this.zone=zone;
            // Catch up delayed alarms for up to six hours. Fresh imports and zone changes
            // start in the future, so old notes do not cause a burst of notifications.
            from=pending>0 && pending<=now ? Math.max(pending,now-6*60*60_000L) : now+1;
        }

        void add(CalendarEntry entry) {
            if (entry.alarm!=1 && entry.alarm!=2) return;
            // Start at midnight so an alarm inside a DST gap can still be found after the
            // jump. atZone shifts it forward and selects only the first of two repeated times.
            LocalDateTime cursor=Instant.ofEpochMilli(from).atZone(zone).toLocalDate().atStartOfDay();
            while (true) {
                LocalDateTime alarm=entry.nextAlarm(cursor);
                if (alarm==null || alarm.isBefore(cursor)) return;
                long at=alarm.atZone(zone).toInstant().toEpochMilli();
                if (at>now) {
                    if (next==0 || at<next) next=at;
                    return;
                }
                if (at>=from) (entry.alarm==1 ? tone : silent).add(entry.text);
                cursor=alarm.plusMinutes(1); // Calendar has minute precision.
            }
        }
    }

    // Coalesce simultaneous reminders per channel to avoid Android's notification rate limit.
    private static void post(Context context,List<String> notes,boolean silent,long now) {
        if (notes.isEmpty()) return;
        try {
            if (!enabled(context)) return;
            NotificationManager manager=context.getSystemService(NotificationManager.class);
            String id=silent ? "calendar_silent" : "calendar";
            NotificationChannel channel=new NotificationChannel(id,silent ? "Calendar (silent)" : "Calendar",
                    silent ? NotificationManager.IMPORTANCE_LOW : NotificationManager.IMPORTANCE_DEFAULT);
            if (silent) {
                channel.setSound(null,null);
                channel.enableVibration(false);
            }
            manager.createNotificationChannel(channel);
            if (manager.getNotificationChannel(id).getImportance()==NotificationManager.IMPORTANCE_NONE) return;
            PendingIntent open=PendingIntent.getActivity(context,0,
                    new Intent(context,Home.class).setAction("org.retro.nokia.OPEN_CALENDAR"),
                    PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder builder=new Notification.Builder(context,id)
                    .setSmallIcon(android.R.drawable.ic_menu_today)
                    .setCategory(Notification.CATEGORY_REMINDER)
                    .setVisibility(Notification.VISIBILITY_PRIVATE)
                    .setContentTitle(notes.size()==1 ? "Calendar" : "Calendar ("+notes.size()+")")
                    .setContentText(notes.get(0)).setContentIntent(open).setAutoCancel(true);
            if (notes.size()==1) builder.setStyle(new Notification.BigTextStyle().bigText(notes.get(0)));
            else {
                Notification.InboxStyle lines=new Notification.InboxStyle();
                for (int i=0;i<Math.min(6,notes.size());i++) lines.addLine(notes.get(i));
                if (notes.size()>6) lines.setSummaryText("+"+(notes.size()-6)+" more");
                builder.setStyle(lines);
            }
            manager.notify("calendar-"+now,silent ? 2 : 1,builder.build());
        } catch (RuntimeException unavailable) {
            // Notification settings or permission can change between the check and notify.
            // Scheduling the next occurrence is independent of notification delivery.
        }
    }
}
