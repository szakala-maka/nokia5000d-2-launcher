package org.retro.nokia;

import android.graphics.Canvas;
import java.util.Locale;
import java.util.function.IntConsumer;
import static android.view.KeyEvent.*;

/** A clock time in minutes, or a duration in seconds. */
final class OrgTimePicker extends OrgPanel {
    private final int[] values, limits;
    private final IntConsumer save, system;
    private int field;
    private boolean typing;
    private final boolean delay;

    OrgTimePicker(Ui ui, String title, int value, boolean duration, IntConsumer save) {
        this(ui,title,value,duration,save,null);
    }

    OrgTimePicker(Ui ui,String title,int value,boolean duration,IntConsumer save,IntConsumer system) {
        this(ui,title,value,duration,save,system,false);
    }

    OrgTimePicker(Ui ui,String title,int value,boolean duration,IntConsumer save,IntConsumer system,boolean delay) {
        super(ui, title);
        this.delay=delay;
        this.system=system;
        this.save = save;
        limits = duration ? new int[]{100, 60, 60} : new int[]{delay?60:24, 60};
        values = new int[limits.length];
        for (int i = values.length - 1; i >= 0; i--) {
            values[i] = value % limits[i];
            value /= 60;
        }
    }

    static String clock(int minutes) {
        return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    static String duration(long seconds) {
        return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }

    public boolean overlay() { return true; }
    public String[] keys() { return new String[]{system!=null?"Clock":"", "OK", "Back"}; }

    void render(Canvas c) {
        int y=h-133;
        String dir="themes/"+ui.prefs().getString("theme","Blue Impressions")+"/";
        ui.art(c,dir+"popup.png",0,y,240,131);
        ui.lcd(c,title(),MenuType.ROW,10,y+29,218,0xff000000,android.graphics.Paint.Align.LEFT);
        ui.lcd(c,values.length==3?"HH:MM:SS":delay?"MM:SS":"HH:MM",MenuType.DETAIL,120,y+85,220,
                0xff000000,android.graphics.Paint.Align.CENTER);
        for (int i=0;i<values.length;i++) {
            int x=(values.length==3?70:88)+i*35;
            boolean selected=field==i;
            if (selected) box(c,x,y+98,x+(typing?15:27),y+125,0xff69ceff);
            String number=selected && typing?Integer.toString(values[i]):String.format(Locale.ROOT,"%02d",values[i]);
            ui.lcd(c,number,MenuType.ROW,x+1,y+121,30,selected?WHITE:0xff000000,android.graphics.Paint.Align.LEFT);
            if (i<values.length-1) ui.lcd(c,":",MenuType.ROW,x+28,y+121,10,0xff000000,android.graphics.Paint.Align.LEFT);
        }
    }

    public boolean key(int k) {
        if (exit(k)) { ui.back(); return true; }
        boolean clock=k==KEYCODE_SOFT_LEFT && system!=null;
        if (accept(k) || clock) {
            int result = 0;
            for (int v : values) result = result * 60 + v;
            if ((values.length == 3 || delay) && result == 0) {
                ui.note("Enter a duration");
                return true;
            }
            if (clock && result>86400) { ui.note("Clock limit is 24 hours"); return true; }
            ui.back();
            (clock?system:save).accept(result);
            return true;
        }
        int n = digit(k);
        if (n >= 0) {
            int next = typing ? values[field] * 10 + n : n;
            if (next >= limits[field]) {
                typing = false;
                ui.note("Out of range");
                return true;
            }
            values[field] = next;
            typing = !typing && n * 10 < limits[field];
            if (!typing) field=(field+1)%values.length;
        } else {
            typing = false;
            switch (k) {
                case KEYCODE_DPAD_LEFT -> field = (field + values.length - 1) % values.length;
                case KEYCODE_DPAD_RIGHT -> field = (field + 1) % values.length;
                case KEYCODE_DPAD_UP, KEYCODE_DPAD_DOWN -> values[field] = Math.floorMod(
                        values[field] + (k == KEYCODE_DPAD_UP ? 1 : -1), limits[field]);
                case KEYCODE_DEL, KEYCODE_CLEAR -> values[field] = 0;
                default -> { return false; }
            }
        }
        ui.refresh();
        return true;
    }
}
