package org.retro.nokia;

import android.graphics.*;
import android.view.KeyEvent;
import java.io.*;

final class ThemePreview implements Ui.Panel {
    final Home a;
    final String name;
    Bitmap wall;
    ThemePreview(Home home,String theme) {
        a=home; name=theme;
        try (InputStream stream=a.getAssets().open("themes/"+theme+"/wall.png")) {
            wall=BitmapFactory.decodeStream(stream);
        } catch (IOException ignored) {}
    }
    public String title() { return name; }
    public String[] keys() { return new String[]{"","Apply","Back"}; }
    public boolean key(int code) {
        if (code!=KeyEvent.KEYCODE_DPAD_CENTER) return false;
        a.prefs().edit().remove("wall").putString("theme",name).apply();
        a.back(); a.back(); a.note("Theme applied"); return true;
    }
    public void draw(Canvas c,int w,int h) {
        c.drawColor(Color.BLACK);
        int height=Math.min(320,h), width=height*3/4;
        if (wall!=null) c.drawBitmap(wall,null,new Rect((w-width)/2,(h-height)/2,(w+width)/2,(h+height)/2),null);
    }
}
