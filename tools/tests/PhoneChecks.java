package org.retro.nokia;

import static android.telecom.Call.*;
import static android.view.KeyEvent.*;
import static org.retro.nokia.PhoneState.*;

/** Compile with android.jar, run without it. No device or Telecom connection. */
public final class PhoneChecks {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static void answerKeys() {
        for (int key:new int[]{KEYCODE_0,KEYCODE_5,KEYCODE_9,KEYCODE_STAR,KEYCODE_POUND,
                KEYCODE_NUMPAD_0,KEYCODE_NUMPAD_9,KEYCODE_NUMPAD_MULTIPLY,
                KEYCODE_DPAD_UP,KEYCODE_DPAD_DOWN,KEYCODE_DPAD_LEFT,KEYCODE_DPAD_RIGHT}) {
            check(anykey(STATE_RINGING,key,false));
            check(anykey(STATE_SIMULATED_RINGING,key,false));
            check(!anykey(STATE_RINGING,key,true));
            check(!anykey(STATE_ACTIVE,key,false));
            check(!anykey(STATE_HOLDING,key,false));
        }
        for (int key:new int[]{KEYCODE_ENDCALL,KEYCODE_BACK,KEYCODE_ESCAPE,KEYCODE_POWER,
                KEYCODE_SOFT_LEFT,KEYCODE_SOFT_RIGHT,KEYCODE_F1,KEYCODE_F2,KEYCODE_MENU,
                KEYCODE_HOME,KEYCODE_VOLUME_UP,KEYCODE_VOLUME_DOWN,KEYCODE_VOLUME_MUTE,
                KEYCODE_CAMERA,KEYCODE_HEADSETHOOK,KEYCODE_UNKNOWN})
            check(!anykey(STATE_RINGING,key,false));
    }

    private static void callTimer() {
        Timer timer=new Timer();
        timer.observe(STATE_RINGING,9000,10000,3000);
        timer.observe(STATE_DIALING,9000,10000,3000);
        check(timer.durationMillis(3000)==-1);
        check(!timer.summarize(STATE_DISCONNECTED,true,true));
        timer.observe(STATE_ACTIVE,9000,10000,3000);
        check(timer.durationMillis(3000)==1000);
        // A wall-clock correction while on hold must not change elapsed time.
        timer.observe(STATE_HOLDING,9000,9999999,5000);
        check(timer.durationMillis(5000)==3000);
        check(!timer.summarize(STATE_DISCONNECTING,true,true));
        check(!timer.summarize(STATE_DISCONNECTED,false,true));
        check(!timer.summarize(STATE_DISCONNECTED,true,false));
        check(timer.summarize(STATE_DISCONNECTED,true,true));
        Timer missing=new Timer();
        missing.observe(STATE_ACTIVE,0,50000,3000);
        check(missing.durationMillis(3500)==500);
        Timer held=new Timer();
        held.observe(STATE_HOLDING,5000,10000,6000);
        check(held.durationMillis(7000)==6000);
    }

    public static void main(String[] args) {
        answerKeys();
        check(String.join("/",keys(STATE_RINGING,false,false,false,false)).equals("Options/Answer/Silence"));
        check(keys(STATE_RINGING,false,true,false,false)[2].equals("Reject"));
        check(keys(STATE_RINGING,true,false,false,false)[2].equals("Ignore"));
        check(String.join("/",keys(STATE_ACTIVE,false,false,false,false)).equals("Options/Menu/Loudsp."));
        check(keys(STATE_ACTIVE,false,false,true,true)[2].equals("Unmute"));
        check(keys(STATE_HOLDING,false,false,true,true)[2].equals("Unhold"));
        check(keys(STATE_DIALING,false,false,false,false)[2].equals("End call"));
        callTimer();
        check(ringing(STATE_RINGING) && ringing(STATE_SIMULATED_RINGING));
        check(!ringing(STATE_DIALING) && !ringing(STATE_ACTIVE));
        int[] order={STATE_RINGING, STATE_SELECT_PHONE_ACCOUNT, STATE_DIALING,
                STATE_ACTIVE, STATE_HOLDING, STATE_DISCONNECTING};
        for (int i=1;i<order.length;i++) check(priority(order[i-1])<priority(order[i]));
        check(!visible(STATE_AUDIO_PROCESSING) && !visible(STATE_DISCONNECTED));
        check(visible(STATE_CONNECTING) && visible(STATE_HOLDING));
        check(accepts("a","a",STATE_RINGING,"answer"));
        check(accepts("a","a",STATE_SIMULATED_RINGING,"reject"));
        check(!accepts("a","a",STATE_RINGING,"end"));
        check(!accepts("a","b",STATE_RINGING,"answer"));
        check(!accepts("a","b",STATE_ACTIVE,"end"));
        check(!accepts("a","a",STATE_ACTIVE,"reject"));
        check(!accepts("a","a",STATE_ACTIVE,"answer"));
        check(!accepts("a","a",STATE_DISCONNECTED,"end"));
        check(!accepts("a","a",STATE_DISCONNECTING,"end"));
        check(!accepts(null,null,STATE_ACTIVE,"end"));
        check(accepts("a","a",STATE_ACTIVE,"end"));
        check(accepts("a","a",STATE_HOLDING,"end"));
        check(accepts("a","a",STATE_DIALING,"end"));
        check("00:00".equals(duration(-1000)));
        check("59:59".equals(duration(3599999)));
        check("1:00:00".equals(duration(3600000)));
        check("25:10:01".equals(duration(90601000)));
        check("".equals(number(null)));
        check("+123".equals(number("+123,,456;789")));
        check("123".equals(number("123;456,789")));
        check("*123#".equals(number("*123#")));
        System.out.println("Phone checks passed");
    }
}
