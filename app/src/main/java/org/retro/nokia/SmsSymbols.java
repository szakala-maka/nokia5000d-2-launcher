package org.retro.nokia;

import android.graphics.Canvas;
import java.util.function.Consumer;
import static android.view.KeyEvent.*;

/** RM-362 03.50 SMS character and smiley pages, in firmware table order. */
final class SmsSymbols implements Ui.Panel {
    private static final String SYMBOLS=".,'?!\"-()@/:_;+&%*=<>£€$¥¤[]{}\\~^`¡¿§#| \n";
    private static final String[] FACES={
        ":-)",":-D",";-)",":-(",":-P",";-(",":-|",":-/",
        ":-O",":-*",":-x",":->","B-)","%-)",":-@",";->"
    };
    private final Ui ui;
    private final Consumer<String> insert;
    private boolean smileys;
    private int selected;

    SmsSymbols(Ui ui,Consumer<String> insert) {
        this.ui=ui;
        this.insert=insert;
    }

    static int face(String text,int offset) {
        if (offset<0 || offset>text.length()-3 || text.charAt(offset+1)!='-') return -1;
        for (int i=0;i<FACES.length;i++) if (text.startsWith(FACES[i],offset)) return i;
        return -1;
    }

    static String art(int index) { return "sms/face"+index+".png"; }

    public String title() { return ""; }
    public boolean overlay() { return true; }
    public String[] keys() { return new String[]{"","Use","Back"}; }

    public boolean key(int key) {
        int cols=smileys?4:9;
        int last=smileys?FACES.length-1:SYMBOLS.length()-1;
        switch (key) {
            case KEYCODE_BACK,KEYCODE_SOFT_RIGHT -> { ui.back(); return true; }
            case KEYCODE_DPAD_CENTER,KEYCODE_5 -> {
                String value=smileys?FACES[selected]:String.valueOf(SYMBOLS.charAt(selected));
                ui.back();
                insert.accept(value);
                return true;
            }
            case KEYCODE_STAR -> { smileys=!smileys; selected=0; }
            case KEYCODE_DPAD_LEFT,KEYCODE_4 -> selected--;
            case KEYCODE_DPAD_RIGHT,KEYCODE_6 -> selected++;
            case KEYCODE_DPAD_UP,KEYCODE_2 -> selected-=cols;
            case KEYCODE_DPAD_DOWN,KEYCODE_8 ->
                selected=selected/cols==last/cols?last+1:Math.min(last,selected+cols);
            default -> { return false; }
        }
        if (selected<0 || selected>last) {
            smileys=!smileys;
            selected=selected<0?(smileys?FACES.length:SYMBOLS.length())-1:0;
        }
        ui.repaint();
        return true;
    }

    public void draw(Canvas c,int width,int height) {
        // Panel coordinates start at LCD y=46. The popup occupies y=120..291.
        ui.popup(c,74,172);
        int cols=smileys?4:9, w=smileys?51:22, h=smileys?40:26;
        int row=selected/cols, x=10+selected%cols*w, y=80+row*h;
        if (!smileys) ui.art(c,"sms/symbols.png",10,80,198,130);
        c.save();
        c.clipRect(x,y,x+w,y+h);
        c.drawColor(0xff6bcff7);
        if (!smileys) ui.art(c,"sms/selected.png",10,80,198,130);
        c.restore();
        if (smileys) {
            for (int i=0;i<FACES.length;i++)
                ui.art(c,art(i),21+i%cols*w,81+i/cols*h,30,30);
        }
        // One 17-pixel thumb travels over all nine rows on both pages.
        int top=80+143*(row+(smileys?5:0))/8;
        ui.art(c,"art/25.png",216,80,15,158);
        ui.art(c,"art/26.png",216,238,15,2);
        ui.art(c,"art/24.png",216,top,15,3);
        ui.art(c,"art/22.png",216,top+3,15,11);
        ui.art(c,"art/23.png",216,top+14,15,3);
    }
}
