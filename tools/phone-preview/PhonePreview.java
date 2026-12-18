package org.retro.nokia;

import android.app.Activity;
import android.os.Bundle;
import static android.telecom.Call.*;
import static org.retro.nokia.PhoneActivity.Page;

/** Standalone visual fixture. No access to calls, contacts or dialler permissions. */
public final class PhonePreview extends Activity {
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        int scene=getIntent().getIntExtra("scene",0);
        PhoneFace face=new PhoneFace(this);
        setContentView(face);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        getSharedPreferences("s40",0).edit().putString("call.duration",scene==9?"On":"Off").apply();
        face.theme();
        if (scene==7) { face.ended("00:45"); return; }
        String number=scene==9?"+358 40 123 4567":"555";
        boolean ring=scene==0 || scene==10 || scene==11 || scene==12;
        boolean outgoing=scene==1;
        int state=ring?STATE_RINGING:outgoing?STATE_DIALING:scene==6?STATE_HOLDING:STATE_ACTIVE;
        Page page=scene==4 || scene==11?Page.OPTIONS:scene==5?Page.KEYPAD:Page.CALL;
        String[] keys=page==Page.OPTIONS?new String[]{"","Select",ring?"Back":"Exit"}:
                scene==5?new String[]{"","","Back"}:
                PhoneState.keys(state,scene==12,scene==10,scene==3,false);
        String[] rows=scene==5?new String[]{"****"}:ring?
                new String[]{"Loudspeaker","Answer","Send message","Reject"}:new String[]{
                "Hold","Mute","Contacts","New call","Menu","Lock keypad","End call","Send DTMF","Loudspeaker"};
        face.display(state,scene==9?"Alex":number,number,scene==12?"Sam":"",
                scene<2?0:System.currentTimeMillis()-45000,scene==3,ring?"Earpiece":"Headset",
                page,rows,0,keys);
    }
}
