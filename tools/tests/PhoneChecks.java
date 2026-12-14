package org.retro.nokia;

import static android.telecom.Call.*;
import static org.retro.nokia.PhoneState.*;

/** Compile with android.jar, run without it. No device or Telecom connection. */
public final class PhoneChecks {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    public static void main(String[] args) {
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
