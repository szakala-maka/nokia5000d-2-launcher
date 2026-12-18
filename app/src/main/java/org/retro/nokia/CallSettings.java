package org.retro.nokia;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.telecom.TelecomManager;
import android.telephony.TelephonyManager;

/** Settings > Call. Only options implemented by this dialler are saved locally. */
final class CallSettings {
    private static final String ANYKEY="call.anykey", SPEED="call.speed",
            DURATION="call.duration", SUMMARY="call.summary";
    private final Home a;

    CallSettings(Home home) { a=home; }

    private static boolean enabled(Context context,String key) {
        return "On".equals(context.getSharedPreferences("s40",0).getString(key,"Off"));
    }

    static boolean speed(Context context) { return enabled(context,SPEED); }
    static boolean anykey(Context context) { return enabled(context,ANYKEY); }
    static boolean duration(Context context) { return enabled(context,DURATION); }
    static boolean summary(Context context) { return enabled(context,SUMMARY); }

    void open() {
        a.menu("Call settings",()->{
            a.layout(Ui.Layout.FOLDERS,"",null);
            a.icon(null,"Call divert","",this::network);
            toggle("Anykey answer",ANYKEY);
            a.icon(null,"Automatic redial","Off",()->a.info("Automatic redial",
                    "Automatic redial is unavailable. Use the call log to try again."));
            toggle("Speed dialling",SPEED);
            a.icon(null,"Call waiting","",this::network);
            toggle("Call duration display",DURATION);
            toggle("Summary after call",SUMMARY);
            a.icon(null,"Send my caller ID","Set by network",this::network);
            a.icon(null,"Outgoing call line","Line 1",()->network(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS));
        });
    }

    private void toggle(String title,String key) {
        a.icon(null,title,enabled(a,key)?"On":"Off",()->{
            a.compact(title,()->{
                for (String value:new String[]{"On","Off"})
                    a.item(value,()->{ a.save(key,value); a.back(); });
            });
            a.page().selected=enabled(a,key)?0:1;
        });
    }

    void network() { network(TelecomManager.ACTION_SHOW_CALL_SETTINGS); }

    private void network(String action) {
        if (noSim()) a.panel(new SimNotice());
        else a.launch(new Intent(action));
    }

    // A missing default SIM doesn't rule out a card in the second slot.
    void simNotice() { a.panel(new SimNotice()); }

    @SuppressWarnings("deprecation")
    boolean noSim() {
        TelephonyManager tm=a.getSystemService(TelephonyManager.class);
        if (tm==null) return true;
        try {
            int slots=tm.getPhoneCount();
            for (int i=0;i<slots;i++)
                if (tm.getSimState(i)!=TelephonyManager.SIM_STATE_ABSENT) return false;
            return true;
        } catch (SecurityException | UnsupportedOperationException unavailable) {
            return false; // Let Android determine which accounts are available.
        }
    }

    private final class SimNotice implements Ui.Panel {
        private final Runnable dismiss=()->{
            if (a.page()!=null && a.page().panel==this) a.back();
        };
        SimNotice() { a.screen.postDelayed(dismiss,1900); }
        public String title() { return "Call settings"; }
        public boolean overlay() { return true; }
        public String[] keys() { return new String[]{"","",""}; }
        public void draw(Canvas c,int w,int h) {
            a.popup(c,h-132,130);
            a.lcd(c,"Operation",MenuType.ROW,10,h-104,164,0xff000000,Paint.Align.LEFT);
            a.lcd(c,"requires SIM",MenuType.ROW,10,h-76,164,0xff000000,Paint.Align.LEFT);
            a.lcd(c,"card",MenuType.ROW,10,h-48,164,0xff000000,Paint.Align.LEFT);
            a.art(c,"art/690-1.png",174,h-90,54,46);
        }
        public boolean key(int key) { dismiss.run(); return true; }
        public void close() { a.screen.removeCallbacks(dismiss); }
    }
}
