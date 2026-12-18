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
    default void compact(String title, Runnable build) { menu(title,build); }
    default void options(Runnable build) { compact("Options",build); }
    enum Layout { NORMAL, SONGS, NAMES, CARD, MESSAGES, CALLS, FOLDERS, SUITES, SUITE_LIST, SUITE_GRID }
    default void layout(Layout layout, String heading, Runnable call) {}
    default void directory(String query,java.util.function.IntPredicate handle,int selection) {}
    default void markable() {}
    default int selection() { return 0; }
    void item(String label, Runnable action);
    void item(String label, String detail, Runnable action);
    default void disabled(String label) { item(label, null); }
    void icon(String path, String label, String detail, Runnable action);
    void soft(String left, Runnable options, String center);
    void refresh();
    default void repaint() { refresh(); }
    default void mediaStatus(Canvas c,int color) {}
    default void popup(Canvas c,int y,int height) {}
    default void refreshMenu(String title) { refresh(); }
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
        default String counter() { return ""; }
        default String inputMode() { return ""; }
        default String background() { return ""; }
        default boolean overlay() { return false; }
        default boolean fullScreen() { return false; }
        String[] keys(); // left, middle, right
        void draw(Canvas canvas, int width, int height); // below title and above keys, width 240
        boolean key(int keyCode); // Android keycodes, incl SOFT_LEFT, DPAD_CENTER, SOFT_RIGHT
        default void close() {}
    }
    int ink();
    default void art(Canvas c,String path,int x,int y,int w,int h) {}
    default void lcd(Canvas c,String s,int face,int x,int baseline,int width,int color,android.graphics.Paint.Align align) {
        text(c,s,x,baseline,18,false,color);
    }
    void text(Canvas c,String s,float x,float baseline,int size,boolean bold,int color);
    float width(String s,int size,boolean bold);
}
