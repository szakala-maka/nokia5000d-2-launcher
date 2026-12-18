package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.InputType;
import java.util.function.Consumer;
import static android.view.KeyEvent.*;

/** Folder and template naming prompt. */
final class MessageName extends NokiaForm implements Comms.Composer {
    private final HandsetText input;
    private final String label;
    private final Consumer<String> done;

    MessageName(Ui ui,String title,String label,String initial,Consumer<String> done) {
        super(ui,title);
        this.label=label;
        this.done=done;
        input=new HandsetText((Home)ui,title,initial,InputType.TYPE_CLASS_TEXT,s->{},null);
    }
    public void clearField() { input.clear(); }
    public boolean type(int c) { return input.type(c); }
    public void close() { input.close(); }
    public String inputMode() { return input.modeName(); }
    public String[] keys() {
        return new String[]{"Options",input.value().isEmpty()?"":"OK",input.value().isEmpty()?"Back":"Clear"};
    }
    void render(Canvas c) {
        ui.popup(c,h-136,134);
        ui.lcd(c,label,MenuType.ROW,10,h-104,218,0xff000000,Paint.Align.LEFT);
        input.inline(c,h-94,82,0xff000000,true);
    }
    public boolean key(int key) {
        if (key==KEYCODE_SOFT_LEFT) ui.options(()->{
            ui.item("Insert symbol",()->{ui.back();input.symbols();});
            ui.item("Clear field",()->{ui.back();input.clear();});
            ui.item("Exit editor",()->{ui.back();ui.back();});
        });
        else if (accept(key)) {
            String name=input.value().trim();
            if (name.isEmpty() || name.length()>40) ui.note("Enter 1 to 40 characters");
            else { ui.back();done.accept(name); }
        } else return input.key(key);
        return true;
    }
}
