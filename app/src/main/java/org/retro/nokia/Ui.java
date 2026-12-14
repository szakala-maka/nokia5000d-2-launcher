package org.retro.nokia;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.net.Uri;
import java.util.function.Consumer;

interface Ui {
    Activity activity();
    SharedPreferences prefs();
    // Calls push a page. run() builds its contents again on resume and return.
    void menu(String title, Runnable build);
    void item(String label, Runnable action);
    void item(String label, String detail, Runnable action);
    default void disabled(String label) { item(label, null); }
    void icon(String path, String label, String detail, Runnable action);
    void soft(String left, Runnable options, String center);
    void refresh();
    void back();
    void home();
    void note(String text);
    void info(String title, String text);
    void confirm(String question, Runnable yes);
    // Input type uses android.text.InputType constants. Callback after editor closes.
    void edit(String title, String initial, int inputType, Consumer<String> done);
    void launch(Intent intent);
    void permit(String permission, Runnable granted);
    void pick(String mime, Consumer<Uri> done);
    void wallpaper(Uri uri);
    void panel(Panel custom);
    interface Panel {
        String title();
        String[] keys(); // left, middle, right
        void draw(Canvas canvas, int width, int height); // below title and above keys, width 240
        boolean key(int keyCode); // Android keycodes, incl SOFT_LEFT, DPAD_CENTER, SOFT_RIGHT
        default void close() {}
    }
    int ink();
    void text(Canvas c,String s,float x,float baseline,int size,boolean bold,int color);
    float width(String s,int size,boolean bold);
}
