package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Paint;
import static android.view.KeyEvent.*;

/** A log entry keeps the number and timing visible while Options is open. */
final class CallDetails extends NokiaForm {
    private final String who,number,time,duration;
    private final Runnable call,options;
    private final int icon;

    CallDetails(Ui ui,String title,String who,String number,String time,String duration,
                int icon,Runnable call,Runnable options) {
        super(ui,title);
        this.who=who;
        this.number=number;
        this.time=time;
        this.duration=duration;
        this.icon=icon;
        this.call=call;
        this.options=options;
    }

    public String[] keys() { return new String[]{"Options",call==null?"":"Call","Back"}; }

    void render(Canvas c) {
        int color=ui.ink();
        ui.art(c,"art/"+icon+".png",0,6,24,24);
        ui.lcd(c,who,MenuType.ROW,29,26,207,color,Paint.Align.LEFT);
        if (!number.isEmpty() && !number.equals(who))
            ui.lcd(c,number,MenuType.DETAIL,29,51,207,color,Paint.Align.LEFT);
        ui.lcd(c,"Call time:",MenuType.DETAIL,4,80,224,color,Paint.Align.LEFT);
        ui.lcd(c,time,MenuType.ROW,4,107,232,color,Paint.Align.LEFT);
        ui.lcd(c,"Duration:",MenuType.DETAIL,4,141,224,color,Paint.Align.LEFT);
        ui.lcd(c,duration,MenuType.ROW,4,168,232,color,Paint.Align.LEFT);
    }

    public boolean key(int key) {
        if (exit(key)) ui.back();
        else if (key==KEYCODE_SOFT_LEFT) options.run();
        else if ((accept(key) || key==KEYCODE_CALL) && call!=null) call.run();
        return true;
    }
}
