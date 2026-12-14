package org.retro.nokia;

import java.util.Locale;
import static android.telecom.Call.*;

/** Pure rules. The Android SDK integer constants are inlined for JVM tests. */
final class PhoneState {
    static boolean ringing(int state) {
        return state==STATE_RINGING || state==STATE_SIMULATED_RINGING;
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
