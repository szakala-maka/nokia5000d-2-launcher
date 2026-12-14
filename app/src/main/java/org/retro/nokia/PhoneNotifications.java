package org.retro.nokia;

import android.app.*;
import android.content.Intent;
import android.net.Uri;
import android.telecom.Call;
import static android.os.Build.VERSION.SDK_INT;

final class PhoneNotifications {
    private static final String RING="phone.incoming", LINE="phone.ongoing";
    private static final int INCOMING=5011, ONGOING=5012;
    private static final int FLAGS=PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
    private final PhoneService service;
    private final NotificationManager manager;
    private String previous, ringing;

    PhoneNotifications(PhoneService service) {
        this.service=service;
        manager=service.getSystemService(NotificationManager.class);
        channel(RING,"Incoming calls",NotificationManager.IMPORTANCE_HIGH);
        channel(LINE,"Ongoing calls",NotificationManager.IMPORTANCE_LOW);
    }

    private void channel(String id,String title,int importance) {
        NotificationChannel channel=new NotificationChannel(id,title,importance);
        // Telecom handles ringer volume, silence, vibration and Do Not Disturb.
        channel.setSound(null,null);
        channel.enableVibration(false);
        manager.createNotificationChannel(channel);
    }

    void clear() {
        manager.cancel(INCOMING);
        manager.cancel(ONGOING);
        previous=ringing=null;
    }

    private PendingIntent show(String action,String token) {
        Intent intent=new Intent(service,PhoneActivity.class).setAction(action)
                .setData(Uri.parse(token)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(service,0,intent,FLAGS);
    }

    void update(Call c,String token) {
        int state=PhoneService.state(c);
        boolean incoming=PhoneState.ringing(state);
        String name=PhoneService.name(c);
        long connected=c.getDetails().getConnectTimeMillis();
        String key=token+"/"+state+"/"+connected+"/"+name;
        if (key.equals(previous)) return;
        previous=key;
        boolean first=incoming && !token.equals(ringing);
        ringing=incoming?token:null;
        manager.cancel(incoming?ONGOING:INCOMING);
        if (first) manager.cancel(INCOMING);

        Intent stop=new Intent(service,PhoneReceiver.class).setAction(incoming?"reject":"end")
                .setData(Uri.parse(token));
        PendingIntent end=PendingIntent.getBroadcast(service,0,stop,FLAGS);
        PendingIntent open=show("show",token);
        PendingIntent answer=incoming?show("answer",token):null;
        String channel=incoming?RING:LINE;
        Notification.Builder b=new Notification.Builder(service,channel)
                .setSmallIcon(incoming?android.R.drawable.sym_call_incoming:android.R.drawable.sym_action_call)
                .setContentTitle(name).setContentText(PhoneState.label(state))
                .setCategory(Notification.CATEGORY_CALL).setContentIntent(open)
                .setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true)
                .setOnlyAlertOnce(!first).setShowWhen(false);
        if (incoming) {
            // When full-screen access is denied Android presents an expanded heads-up instead.
            b.setFullScreenIntent(open,true);
        } else if (connected>0 && state==Call.STATE_ACTIVE) {
            b.setWhen(connected).setShowWhen(true).setUsesChronometer(true);
        }
        if (SDK_INT>=31) {
            Person person=new Person.Builder().setName(name).setImportant(true).build();
            b.setStyle(incoming?Notification.CallStyle.forIncomingCall(person,end,answer)
                    :Notification.CallStyle.forOngoingCall(person,end));
        } else basicActions(b,end,answer);

        boolean allowed=manager.areNotificationsEnabled()
                && manager.getNotificationChannel(channel).getImportance()!=NotificationManager.IMPORTANCE_NONE;
        if (allowed) {
            int id=incoming?INCOMING:ONGOING;
            try { manager.notify(id,b.build()); }
            catch (SecurityException | IllegalArgumentException denied) {
                // Some builds restrict CallStyle or full-screen intents on bound services.
                b.setStyle(null).setFullScreenIntent(null,false);
                basicActions(b,end,answer);
                try { manager.notify(id,b.build()); }
                catch (SecurityException | IllegalArgumentException blocked) { allowed=false; }
            }
        }
        if (!allowed && first) service.open(false);
    }

    private static void basicActions(Notification.Builder b,PendingIntent end,PendingIntent answer) {
        b.setActions(new Notification.Action.Builder(null,answer!=null?"Reject":"End call",end).build());
        if (answer!=null) b.addAction(new Notification.Action.Builder(null,"Answer",answer).build());
    }
}
