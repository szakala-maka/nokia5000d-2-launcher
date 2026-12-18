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
        face.theme();
        String number="+358 40 123 4567";
        int state=scene==0?STATE_RINGING:scene==1?STATE_DIALING:scene==6?STATE_HOLDING:STATE_ACTIVE;
        Page page=scene==4?Page.OPTIONS:scene==5?Page.KEYPAD:Page.CALL;
        String[] keys=scene==0?new String[]{"Silence","Answer","Reject"}:
                scene==4?new String[]{"","Select","Back"}:
                scene==5?new String[]{"","","Back"}:
                new String[]{"Options",scene==3?"Unmute":scene==6?"Unhold":"Mute","End call"};
        String[] rows=scene==5?new String[]{"****"}:new String[]{
                "Mute","Loudspeaker","Send DTMF tones","Hold","Audio output","End call","Hide call"};
        face.display(state,scene==1?number:"Alex",number,scene==6?"Call in progress - Sam":"",
                scene<2?0:System.currentTimeMillis()-45000,scene==3,scene==3?"Speaker":"Earpiece",
                page,rows,0,keys);
    }
}
