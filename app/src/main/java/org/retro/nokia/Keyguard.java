package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Paint;
import static android.view.KeyEvent.*;

/** Accidental keypress protection on standby. Android owns the device lock. */
final class Keyguard {
    private final Home a;
    private enum Notice { NONE, HELP, STAR, UNLOCKED }
    private Notice notice=Notice.NONE;
    private boolean locked;
    private final Runnable timeout=this::lockIfIdle;
    private final Runnable clear=this::dismiss;

    Keyguard(Home home) { a=home; }
    boolean locked() { return locked; }

    void arm() {
        a.screen.removeCallbacks(timeout);
        if (!locked && a.page()==null && a.shortcut<0 && "On".equals(a.get("phone.auto","Off")))
            a.screen.postDelayed(timeout,1000L*a.prefs().getInt("phone.delay",60));
    }

    private void lockIfIdle() {
        if (a.hasWindowFocus() && a.page()==null && a.shortcut<0) lock();
    }

    void pause() {
        a.screen.removeCallbacks(timeout);
        dismiss();
    }

    private void dismiss() {
        a.screen.removeCallbacks(clear);
        notice=Notice.NONE;
        a.repaint();
    }

    void lock() {
        locked=true;
        pause();
        a.home();
    }

    boolean press(int key) {
        if (!locked) {
            if (notice!=Notice.NONE) dismiss();
            return false;
        }
        if (key==KEYCODE_CALL && PhoneService.showCall()) return true;
        if (key==KEYCODE_DPAD_CENTER) notice=Notice.STAR;
        else if (key==KEYCODE_STAR && notice==Notice.STAR) {
            locked=false;
            notice=Notice.UNLOCKED;
        } else if (StandbyKeys.slot(key)>=0 || key==KEYCODE_CALL || key==KEYCODE_CAMERA ||
                (key>=KEYCODE_0 && key<=KEYCODE_POUND)) notice=Notice.HELP;
        else return false;
        a.screen.removeCallbacks(clear);
        a.screen.postDelayed(clear,notice==Notice.STAR?3000:1600);
        a.repaint();
        return true;
    }

    String[] draw(Canvas c,int height) {
        if (notice!=Notice.NONE) {
            int y=height-158;
            c.drawColor(0x80000000);
            a.popup(c,y,130);
            boolean unlock=notice==Notice.UNLOCKED;
            String first=unlock?"Keypad":notice==Notice.STAR?"Now press *":"Press 'Unlock'";
            a.lcd(c,first,MenuType.ROW,10,y+28,210,0xff000000,Paint.Align.LEFT);
            if (notice!=Notice.STAR) {
                a.lcd(c,unlock?"unlocked":"and then *",MenuType.ROW,10,y+56,161,0xff000000,Paint.Align.LEFT);
                a.art(c,unlock?"art/693-3.png":"art/690.png",174,y+42,54,46);
            }
        }
        return new String[]{"",locked?"Unlock":"",""};
    }
    boolean visible() { return locked || notice!=Notice.NONE; }
}
