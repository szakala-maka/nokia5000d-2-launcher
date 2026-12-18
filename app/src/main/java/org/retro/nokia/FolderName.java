package org.retro.nokia;

import android.graphics.Canvas;
import android.text.InputType;
import java.util.function.Consumer;
import static android.view.KeyEvent.*;

final class FolderName extends NokiaForm implements Comms.Composer {
    private final Home a;
    private final HandsetText editor;
    private final Consumer<String> done;

    FolderName(Home home,String name,Consumer<String> done) {
        super(home,name.isEmpty()?"Save":name);
        a=home;
        this.done=done;
        editor=new HandsetText(a,"Folder name",name,InputType.TYPE_CLASS_TEXT,ignored->{},null);
        editor.limit(246);
    }
    public String[] keys() {
        boolean empty=editor.value().isEmpty();
        return new String[]{"Options",empty?"":"OK",empty?"Back":"Clear"};
    }
    public String counter() { return Integer.toString(246-editor.value().length()); }
    public String inputMode() { return editor.modeName(); }
    void render(Canvas c) {
        a.popup(c,h-136,134);
        a.lcd(c,"Folder name:",MenuType.ROW,10,h-104,220,0xff000000,android.graphics.Paint.Align.LEFT);
        c.save(); c.translate(5,0);
        editor.inline(c,h-73,60,0xff000000,a.page().panel==this);
        c.restore();
    }
    public boolean type(int c) { return editor.type(c); }
    public void clearField() { editor.clear(); }
    public boolean acceptsHold(int k) { return digit(k)>=0; }
    public void hold(int key) { editor.heldDigit(digit(key)); }
    public void close() { editor.close(); }
    private void option(String label,Runnable action) { a.item(label,()->{a.back();action.run();}); }
    public boolean key(int key) {
        if (key==KEYCODE_SOFT_LEFT) {
            editor.close();
            a.options(()->{
                option("Insert character",editor::symbols);
                if (!editor.value().isEmpty()) {
                    option("Mark text",editor::startMark);
                    option("Mark all",editor::markAll);
                }
                option("Writing language",()->a.compact("Writing language",()->{
                    for (String lang:new String[]{"English","Russian","Ukrainian"})
                        option(lang,()->editor.language(lang));
                }));
            });
        } else if (accept(key)) {
            if (!editor.value().isEmpty()) done.accept(editor.value().trim());
        } else return editor.key(key);
        return true;
    }
}
