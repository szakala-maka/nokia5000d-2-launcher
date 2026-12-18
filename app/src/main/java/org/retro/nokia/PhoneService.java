package org.retro.nokia;

import android.app.role.RoleManager;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.telecom.*;
import android.widget.Toast;
import java.util.*;

import static android.telecom.Call.*;
import static android.telecom.CallAudioState.*;
import static android.os.Build.VERSION.SDK_INT;

/** Telecom owns the connections. All access, including notification taps, is on the main thread. */
@SuppressWarnings("deprecation")
public final class PhoneService extends InCallService {
    private static PhoneService current;
    static PhoneService current() { return current; }
    private final Map<Call,String> tracked=new LinkedHashMap<>();
    private final ArrayList<Call> visible=new ArrayList<>();
    private final Set<Call> waiting=new HashSet<>();
    private PhoneNotifications notifications;
    private Call tone;
    private boolean muted;
    private int route, supported;
    private List<CallEndpoint> endpoints=Collections.emptyList();
    PhoneActivity screen;

    // Home is exported. Only accept one-shot transfers initiated by our private
    // call UI, tied to the same live line. No numbers in launcher intents.
    record Transfer(String token,String line,String target,String number) {}
    private Transfer transfer;

    String prepare(Call call,String target,String number) {
        String line=tracked.get(call);
        if (line==null) return null;
        transfer=new Transfer(UUID.randomUUID().toString(),line,target,number);
        return transfer.token();
    }

    Transfer take(String token) {
        if (transfer==null || !transfer.token().equals(token)) return null;
        Transfer value=transfer;
        transfer=null;
        return tracked.containsValue(value.line())?value:null;
    }

    static void returnTones(String line,String digits) {
        PhoneService s=current;
        if (s==null || s.primary()==null || !s.isDialler()) return;
        Call call=s.primary();
        if (!line.equals(s.tracked.get(call)) || state(call)!=STATE_ACTIVE) { s.open(false); return; }
        s.open(true,s.prepare(call,"tones",digits));
    }

    /** Optional launcher integration when the user has left the call screen. */
    static boolean showCall() {
        PhoneService s=current;
        if (s==null || s.primary()==null || !s.isDialler()) return false;
        s.open(false);
        return true;
    }

    private final BroadcastReceiver roleChange=new BroadcastReceiver() {
        @Override public void onReceive(Context context,Intent intent) {
            if (!isDialler()) release();
        }
    };

    private boolean isDialler() {
        if (SDK_INT>=29) {
            RoleManager roles=getSystemService(RoleManager.class);
            return roles!=null && roles.isRoleHeld(RoleManager.ROLE_DIALER);
        }
        TelecomManager tm=getSystemService(TelecomManager.class);
        return tm!=null && getPackageName().equals(tm.getDefaultDialerPackage());
    }

    @Override public void onCreate() {
        super.onCreate();
        notifications=new PhoneNotifications(this);
        IntentFilter filter=new IntentFilter(TelecomManager.ACTION_DEFAULT_DIALER_CHANGED);
        if (SDK_INT>=33) registerReceiver(roleChange,filter,RECEIVER_NOT_EXPORTED);
        else registerReceiver(roleChange,filter);
    }

    @Override public boolean onUnbind(Intent intent) {
        release();
        return super.onUnbind(intent);
    }
    @Override public void onDestroy() {
        unregisterReceiver(roleChange);
        release();
        super.onDestroy();
    }

    private void release() {
        stopTone();
        for (Call c:tracked.keySet()) c.unregisterCallback(callback);
        transfer=null;
        tracked.clear();
        waiting.clear();
        visible.clear();
        muted=false;
        route=supported=0;
        endpoints=Collections.emptyList();
        if (current==this) {
            current=null;
            notifications.clear();
            // Normal Telecom unbind can precede dismissal of an already visible,
            // duration-only summary. Losing the dialler role still closes it.
            if (screen!=null) {
                if (screen.page!=PhoneActivity.Page.SUMMARY || !isDialler()) screen.finish();
                else screen.service=null;
            }
            screen=null;
        }
    }

    private final Call.Callback callback=new Call.Callback() {
        @Override public void onStateChanged(Call c,int state) { refresh(); }
        @Override public void onDetailsChanged(Call c,Call.Details d) { refresh(); }
        @Override public void onParentChanged(Call c,Call parent) { refresh(); }
        @Override public void onChildrenChanged(Call c,List<Call> children) { refresh(); }
        @Override public void onPostDialWait(Call c,String remaining) {
            if (tracked.containsKey(c)) { waiting.add(c); refresh(); open(true); }
        }
        @Override public void onCallDestroyed(Call c) { onCallRemoved(c); }
    };

    @Override public void onCallAdded(Call c) {
        if (tracked.containsKey(c) || !isDialler()) return;
        current=this;
        tracked.put(c,UUID.randomUUID().toString());
        c.registerCallback(callback);
        CallAudioState audio=getCallAudioState();
        if (audio!=null) onCallAudioStateChanged(audio);
        refresh();
        if (primary()==c && (Home.foreground || !PhoneState.ringing(state(c)))) open(false);
    }

    @Override public void onCallRemoved(Call c) {
        String line=tracked.remove(c);
        if (line==null) return;
        if (transfer!=null && line.equals(transfer.line())) transfer=null;
        c.unregisterCallback(callback);
        waiting.remove(c);
        refresh();
    }
    @Override public void onBringToForeground(boolean showDialpad) { open(showDialpad); }

    void open(boolean keypad) { open(keypad,null); }

    private void open(boolean keypad,String token) {
        if (primary()==null) return;
        try {
            startActivity(new Intent(this,PhoneActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra("keypad",keypad).putExtra("transfer",token));
        } catch (SecurityException ignored) {
            // The ongoing notification also opens the UI on restricted devices.
        }
    }

    private void refresh() {
        if (current!=this) return;
        if (!isDialler()) { release(); return; }
        visible.clear();
        for (Call c:tracked.keySet()) {
            if (c.getParent()==null && PhoneState.visible(state(c))
                    && !c.getDetails().hasProperty(Call.Details.PROPERTY_IS_EXTERNAL_CALL)) visible.add(c);
        }
        visible.sort(Comparator.comparingInt(c->PhoneState.priority(state(c))));
        if (tone!=null && (!visible.contains(tone) || state(tone)!=STATE_ACTIVE)) stopTone();
        if (primary()==null) notifications.clear();
        else notifications.update(primary(),tracked.get(primary()));
        if (screen!=null) screen.changed();
    }

    boolean matches(Call call,String line) {
        return line!=null && line.equals(tracked.get(call)) && visible.contains(call);
    }

    Call primary() { return visible.isEmpty()?null:visible.get(0); }
    List<Call> lines() { return Collections.unmodifiableList(visible); }
    boolean waiting(Call c) { return waiting.contains(c) && state(c)==STATE_ACTIVE; }
    void postDial(Call c,boolean proceed) {
        if (waiting.remove(c) && visible.contains(c)) c.postDialContinue(proceed);
    }

    static int state(Call c) { return SDK_INT>=31 ? c.getDetails().getState() : c.getState(); }
    static String number(Call c) {
        Call.Details d=c.getDetails();
        Uri h=d.getHandle();
        if (h==null || d.getHandlePresentation()!=TelecomManager.PRESENTATION_ALLOWED) return "";
        return PhoneState.number(h.getSchemeSpecificPart());
    }

    static String name(Call c) {
        Call.Details d=c.getDetails();
        if (d.hasProperty(Call.Details.PROPERTY_CONFERENCE)) return "Conference";
        if (d.getHandlePresentation()==TelecomManager.PRESENTATION_RESTRICTED) return "Private number";
        String number=number(c);
        String name=SDK_INT>=30 && !number.isEmpty()?d.getContactDisplayName():null;
        if ((name==null || name.isEmpty()) &&
                d.getCallerDisplayNamePresentation()==TelecomManager.PRESENTATION_ALLOWED)
            name=d.getCallerDisplayName();
        if (name!=null && !name.trim().isEmpty()) return name.trim();
        return number.isEmpty()?"Unknown number":number;
    }

    void notificationAction(Intent intent) {
        String action=intent.getAction();
        String target=intent.getDataString();
        if (target==null || !isDialler()) return;
        for (Call c:visible) {
            if (PhoneState.accepts(tracked.get(c),target,state(c),action)) {
                if ("answer".equals(action)) answer(c);
                else end(c);
                return;
            }
        }
    }
    void answer(Call c) {
        if (visible.contains(c) && PhoneState.ringing(state(c))) c.answer(VideoProfile.STATE_AUDIO_ONLY);
    }
    void end(Call c) {
        if (!visible.contains(c)) return;
        if (PhoneState.ringing(state(c))) c.reject(false,null);
        else if (state(c)!=STATE_DISCONNECTING) c.disconnect();
    }

    void play(Call c,char digit) {
        if (!visible.contains(c) || state(c)!=STATE_ACTIVE) return;
        stopTone();
        tone=c;
        c.playDtmfTone(digit);
    }
    void stopTone() {
        if (tone!=null) tone.stopDtmfTone();
        tone=null;
    }

    boolean muted() { return muted; }
    String audio() { return routeName(route); }
    private static String routeName(int r) {
        return switch (r) {
            case ROUTE_SPEAKER -> "Speaker";
            case ROUTE_BLUETOOTH -> "Bluetooth";
            case ROUTE_WIRED_HEADSET -> "Headset";
            case ROUTE_EARPIECE -> "Earpiece";
            default -> "Phone";
        };
    }

    @Override public void onCallAudioStateChanged(CallAudioState audio) {
        if (audio==null) return;
        muted=audio.isMuted();
        route=audio.getRoute();
        supported=audio.getSupportedRouteMask();
        if (screen!=null) screen.changed();
    }
    @Override public void onMuteStateChanged(boolean value) {
        muted=value;
        if (screen!=null) screen.changed();
    }
    @Override public void onAvailableCallEndpointsChanged(List<CallEndpoint> values) {
        endpoints=new ArrayList<>(values);
        if (screen!=null) screen.changed();
    }
    @Override public void onCallEndpointChanged(CallEndpoint value) {
        route=legacyRoute(value);
        if (screen!=null) screen.changed();
    }
    private static int legacyRoute(CallEndpoint e) {
        return switch (e.getEndpointType()) {
            case CallEndpoint.TYPE_EARPIECE -> ROUTE_EARPIECE;
            case CallEndpoint.TYPE_BLUETOOTH -> ROUTE_BLUETOOTH;
            case CallEndpoint.TYPE_WIRED_HEADSET -> ROUTE_WIRED_HEADSET;
            case CallEndpoint.TYPE_SPEAKER -> ROUTE_SPEAKER;
            default -> 0;
        };
    }
    Map<String,Runnable> routes() {
        Map<String,Runnable> result=new LinkedHashMap<>();
        if (SDK_INT>=34 && !endpoints.isEmpty()) {
            for (CallEndpoint e:endpoints) {
                String label=legacyRoute(e)==ROUTE_BLUETOOTH ? e.getEndpointName().toString()
                        : routeName(legacyRoute(e));
                if (result.containsKey(label)) label+=" "+(result.size()+1);
                result.put(label,()->change(e));
            }
        } else {
            for (int r:new int[]{ROUTE_EARPIECE,ROUTE_SPEAKER,ROUTE_WIRED_HEADSET,ROUTE_BLUETOOTH})
                if ((supported&r)!=0) result.put(routeName(r),()->setAudioRoute(r));
        }
        return result;
    }

    private void change(CallEndpoint e) {
        requestCallEndpointChange(e,getMainExecutor(),new OutcomeReceiver<Void,CallEndpointException>() {
            public void onResult(Void ignored) {}
            public void onError(CallEndpointException failure) {
                Toast.makeText(PhoneService.this,"Cannot change audio",Toast.LENGTH_SHORT).show();
            }
        });
    }
}
