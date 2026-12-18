package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.function.Consumer;
import static android.view.KeyEvent.*;

/** Two-line popup in the 03.50 Mat Ad capture, extended to scroll long lists. */
final class RecipientNumbers extends NokiaForm {
    private final SmsRecipient person;
    private final Consumer<String> done;
    private int selected,first;

    RecipientNumbers(Ui ui,SmsRecipient person,Consumer<String> done) {
        super(ui,person.name);
        this.person=person;
        this.done=done;
    }
    public boolean overlay() { return true; }
    public String[] keys() { return new String[]{"","Select","Back"}; }
    void render(Canvas c) {
        int count=Math.min(6,person.numbers.size()), top=h-count*32-44;
        box(c,2,top,238,top+36,0xff848284);
        ui.lcd(c,person.name,MenuType.ROW,5,top+28,230,WHITE,Paint.Align.LEFT);
        ui.popup(c,top+35,count*32+7);
        first=Math.min(selected,Math.max(first,selected-count+1));
        for (int i=0;i<count;i++) {
            SmsRecipient.Number n=person.numbers.get(first+i);
            int y=top+38+32*i;
            boolean active=first+i==selected;
            if (active) highlight(c,6,y,219,y+32);
            ui.art(c,i+first==0?n.primaryIcon():n.icon(),9,y+3,24,24);
            ui.lcd(c,n.value(),MenuType.ROW,36,y+22,182,active?WHITE:ui.ink(),Paint.Align.LEFT);
        }
    }
    public boolean key(int key) {
        int n=person.numbers.size();
        if (exit(key)) ui.back();
        else if (key==KEYCODE_DPAD_UP) selected=Math.floorMod(selected-1,n);
        else if (key==KEYCODE_DPAD_DOWN) selected=(selected+1)%n;
        else if (accept(key)) { ui.back();done.accept(person.numbers.get(selected).value()); }
        return true;
    }
}
