package org.retro.nokia;

import java.util.Locale;
import static android.telecom.Call.*;
import static android.view.KeyEvent.*;

/** Pure rules. The Android SDK integer constants are inlined for JVM tests. */
final class PhoneState {
    static boolean outgoing(int state) {
        return state==STATE_DIALING || state==STATE_CONNECTING || state==STATE_NEW ||
                state==STATE_PULLING_CALL;
    }

    static boolean ringing(int state) {
        return state==STATE_RINGING || state==STATE_SIMULATED_RINGING;
    }

    static String[] keys(int state,boolean waiting,boolean silenced,boolean muted,boolean speaker) {
        if (ringing(state)) return waiting ? new String[]{"","Answer","Ignore"} :
                new String[]{"Options","Answer",silenced?"Reject":"Silence"};
        if (outgoing(state)) return new String[]{"","","End call"};
        String right=state==STATE_HOLDING?"Unhold":muted?"Unmute":speaker?"Handset":"Loudsp.";
        return new String[]{"Options","Menu",right};
    }

    // Restrict Anykey to the handset keypad and navigation keys. Answer, End,
    // softkeys and system controls keep their normal behaviour.
    static boolean anykey(int state,int key,boolean repeat) {
        return ringing(state) && !repeat && (
                key>=KEYCODE_0 && key<=KEYCODE_9 ||
                key>=KEYCODE_NUMPAD_0 && key<=KEYCODE_NUMPAD_9 ||
                key==KEYCODE_STAR || key==KEYCODE_POUND || key==KEYCODE_NUMPAD_MULTIPLY ||
                key==KEYCODE_DPAD_UP || key==KEYCODE_DPAD_DOWN ||
                key==KEYCODE_DPAD_LEFT || key==KEYCODE_DPAD_RIGHT);
    }

    /** One displayed line. Anchor Telecom's wall time once, then include sleep
     * and hold time without letting a clock adjustment change the duration. */
    static final class Timer {
        private boolean connected;
        private long start;

        void observe(int state,long connectTime,long now,long elapsed) {
            if (connected || (state!=STATE_ACTIVE && state!=STATE_HOLDING)) return;
            connected=true;
            start=elapsed-(connectTime>0 ? Math.max(0,now-connectTime) : 0);
        }

        long durationMillis(long elapsed) {
            return connected ? Math.max(0,elapsed-start) : -1;
        }

        boolean summarize(int state,boolean foreground,boolean enabled) {
            return connected && state==STATE_DISCONNECTED && foreground && enabled;
        }
    }

    static int priority(int state) {
        if (ringing(state)) return 0;
        return switch (state) {
            case STATE_SELECT_PHONE_ACCOUNT -> 1;
            case STATE_NEW, STATE_DIALING, STATE_CONNECTING, STATE_PULLING_CALL -> 2;
            case STATE_ACTIVE -> 3;
            case STATE_HOLDING -> 4;
            case STATE_DISCONNECTING -> 5;
            default -> 6;
        };
    }

    static boolean visible(int state) {
        return state!=STATE_DISCONNECTED && state!=STATE_AUDIO_PROCESSING;
    }

    static String label(int state) {
        if (ringing(state)) return "Incoming call";
        return switch (state) {
            case STATE_SELECT_PHONE_ACCOUNT -> "Select SIM";
            case STATE_DIALING -> "Calling...";
            case STATE_ACTIVE -> "Call in progress";
            case STATE_HOLDING -> "On hold";
            case STATE_DISCONNECTING -> "Ending call...";
            case STATE_DISCONNECTED -> "Call ended";
            default -> "Connecting...";
        };
    }

    // A delayed notification action must never end an already answered call
    // or act on a different call when the foreground changes.
    static boolean accepts(String token,String target,int state,String action) {
        if (token==null || !token.equals(target) || !visible(state)) return false;
        if (ringing(state)) return "answer".equals(action) || "reject".equals(action);
        return "end".equals(action) && state!=STATE_DISCONNECTING;
    }

    static String duration(long millis) {
        long seconds=Math.max(0,millis/1000);
        return seconds<3600 ? String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60)
                : String.format(Locale.ROOT,"%d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60);
    }

    static String number(String raw) {
        if (raw==null) return "";
        // Keep post-dial extensions / passcodes out of the lock screen.
        int i=0;
        while (i<raw.length() && raw.charAt(i)!=',' && raw.charAt(i)!=';') i++;
        return raw.substring(0,i);
    }
}
