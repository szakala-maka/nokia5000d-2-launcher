package org.retro.nokia;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import java.util.*;
import java.util.function.Consumer;
import static android.view.KeyEvent.*;

public final class Home extends Activity implements Ui {
    static boolean foreground;
    static final class Row {
        final String icon, label, detail;
        final Runnable action;
        Boolean checked;
        String center, number;
        boolean dimmed;
        Row(String i, String l, String d, Runnable a) { icon=i; label=l; detail=d; action=a; }
    }

    static final class Page {
        final String title;
        final ArrayList<Row> rows = new ArrayList<>();
        Runnable build, options;
        Panel panel;
        Layout layout=Layout.NORMAL;
        String heading="";
        Runnable call,returnToTones;
        int selected, first;
        String left="", center="Select";
        boolean main, overlay, moving, compact, markable;
        java.util.function.IntPredicate handle;
        String question, number, search;
        String right="Back";
        boolean isSuiteFolder() {
            return layout==Layout.SUITES || layout==Layout.SUITE_LIST || layout==Layout.SUITE_GRID;
        }
        Page(String name) { title=name; }
        void close() { if (panel!=null) panel.close(); }
    }

    final Deque<Page> pages = new ArrayDeque<>();
    NokiaFont font;
    Screen screen;
    Menus menus;
    Keyguard guard;
    private int speedKey=-1;
    private Runnable speedHold;
    private void cancelSpeed() {
        if (speedHold!=null) screen.removeCallbacks(speedHold);
        speedHold=null;
        speedKey=-1;
    }
    private void speed(int code,int digit) {
        Page dial=page();
        String key=Integer.toString(digit);
        speedKey=code;
        speedHold=()->{
            cancelSpeed();
            if (page()==dial && dial.panel instanceof CommsDial d && d.only(key)) {
                back();
                menus.comms.holdSpeed(key);
            }
        };
        screen.postDelayed(speedHold,ViewConfiguration.getLongPressTimeout());
    }
    private SharedPreferences prefs;
    private Consumer<Uri> picked;
    private Runnable granted;
    int shortcut=-1;
    Page returnFromCall;
    private int rightKey=-1;
    private boolean held;
    private Runnable pendingDigit;
    private void cancelDigit() {
        if (pendingDigit!=null) screen.removeCallbacks(pendingDigit);
        pendingDigit=null;
        if (page()!=null) page().number=null;
    }
    private final Runnable holdRight=()->{
        held=true;
        Page p=page();
        if (p!=null && p.panel instanceof HandsetText editor && editor.editing()) editor.clear();
        else if (p!=null && p.panel instanceof CommsDial dial) dial.clear();
        else if (p!=null && p.panel instanceof Comms.Composer composer) composer.clearField();
        else home();
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("s40",MODE_PRIVATE);
        font=new NokiaFont(this);
        guard=new Keyguard(this);
        menus=new Menus(this);
        screen=new Screen(this);
        setContentView(screen);
        if (Build.VERSION.SDK_INT>=30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController control=getWindow().getInsetsController();
            if (control!=null) {
                control.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                control.hide(WindowInsets.Type.systemBars());
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(5894);
        }
        screen.setOnApplyWindowInsetsListener((v,i)->{
            if (Build.VERSION.SDK_INT>=28 && i.getDisplayCutout()!=null) {
                DisplayCutout d=i.getDisplayCutout();
                v.setPadding(d.getSafeInsetLeft(),d.getSafeInsetTop(),d.getSafeInsetRight(),d.getSafeInsetBottom());
            } else v.setPadding(0,0,0,0);
            return i;
        });
        CalendarAlerts.schedule(this);
        if (state==null) openIntent(getIntent());
    }
    private void openIntent(Intent intent) {
        if ("org.retro.nokia.OPEN_CALENDAR".equals(intent.getAction())) menus.org.calendar();
        else HandsetRoles.open(this,intent);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.hasCategory(Intent.CATEGORY_HOME)) home();
        else openIntent(intent);
    }
    @Override protected void onResume() { super.onResume(); foreground=true; menus.comms.monitor(true); screen.resume(); refresh(); idle(); }
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (screen!=null) {
            if (!focused) { cancelRight(); cancelSpeed(); menus.phone.pause(); guard.pause(); }
            else {
                idle();
                menus.profiles.startup(getIntent());
            }
        }
    }
    @Override protected void onPause() { foreground=false; menus.comms.monitor(false); menus.profiles.stopStartup(); guard.pause(); menus.phone.pause(); cancelTyping(); cancelSpeed(); cancelRight(); cancelDigit(); screen.pause(); super.onPause(); }
    @Override protected void onDestroy() {
        while (!pages.isEmpty()) pages.pop().close();
        menus.close();
        super.onDestroy();
    }
    public Activity activity() { return this; }
    public SharedPreferences prefs() { return prefs; }
    String get(String key,String def) { return prefs.getString(key,def); }
    void save(String key,String value) { prefs.edit().putString(key,value).apply(); refresh(); }
    Page page() { return pages.peek(); }
    public void menu(String title,Runnable build) {
        Page p=new Page(title);
        p.build=build;
        pages.push(p);
        refresh();
    }
    public void panel(Panel custom) {
        Page p=new Page(custom.title());
        p.panel=custom;
        p.overlay=custom.overlay();
        pages.push(p);
        refresh();
    }
    public void compact(String title,Runnable build) {
        menu(title,build);
        page().compact=true;
    }
    public void layout(Layout layout,String heading,Runnable call) {
        Page p=page();
        p.layout=layout; p.heading=heading; p.call=call;
    }
    public void directory(String query,java.util.function.IntPredicate handle,int selection) {
        Page p=page();
        p.search=query;
        p.handle=handle;
        if (selection>=0) p.selected=selection;
        p.right=query!=null && !query.isEmpty()?"Clear":"Back";
    }
    public void markable() { page().markable=true; }
    public int selection() { return page().selected; }
    public void options(Runnable build) {
        compact("Options",build);
        page().overlay=true;
    }
    public void lcd(Canvas c,String s,int face,int x,int baseline,int width,int color,Paint.Align align) {
        screen.type.draw(c,s,face,x,baseline,width,color,align);
    }
    public void art(Canvas c,String path,int x,int y,int w,int h) { screen.image(c,path,x,y,w,h); }
    public void item(String label,Runnable action) { item(label,"",action); }
    public void item(String label,String detail,Runnable action) {
        icon(Menus.art(label),label,detail,action);
    }
    public void icon(String path,String label,String detail,Runnable action) {
        page().rows.add(new Row(path,label,detail==null?"":detail,action));
    }
    public void soft(String left,Runnable options,String center) {
        Page p=page(); p.left=left; p.options=options; p.center=center;
    }
    public void refreshMenu(String title) {
        if (page()!=null && page().title.equals(title)) refresh();
    }
    public void repaint() { screen.invalidate(); }
    public void mediaStatus(Canvas c,int color) { screen.status(c,false,color); }
    public void popup(Canvas c,int y,int height) { screen.popup(c,y,height); }
    public void refresh() {
        if (Looper.myLooper()!=Looper.getMainLooper()) { screen.post(this::refresh); return; }
        if (isDestroyed()) return;
        Page p=page();
        if (p!=null && p.build!=null) {
            p.rows.clear();
            layout(Layout.NORMAL,"",null);
            p.left=""; p.center="Select"; p.options=null;
            p.build.run();
            p.selected=Math.max(0,Math.min(p.selected,p.rows.size()-1));
        }
        screen.invalidate();
    }
    public void home() {
        returnFromCall=null;
        cancelDigit();
        shortcut=-1;
        screen.wake(); screen.finishOpening();
        while (!pages.isEmpty()) pages.pop().close();
        screen.armSaver();
        refresh();
        idle();
    }
    public void back() {
        if (pages.isEmpty()) return;
        cancelDigit();
        Page p=pages.pop();
        p.close();
        if (returnFromCall==p) {
            returnFromCall=null;
            if (p.returnToTones==null) PhoneService.showCall();
            else screen.post(p.returnToTones);
        }
        screen.armSaver();
        refresh();
        idle();
    }
    @Override public void onBackPressed() { key(KEYCODE_SOFT_RIGHT); }
    public void note(String text) { screen.note(text); }
    public int ink() { return screen.ink(); }
    public void text(Canvas c,String s,float x,float y,int size,boolean bold,int color) {
        font.draw(c,s,x,y,size,bold,color);
    }
    public float width(String s,int size,boolean bold) { return font.width(s,size,bold); }

    public void info(String title,String text) {
        panel(new HandsetText(this,title,text,0,null,null));
    }
    public void confirm(String question,Runnable yes) {
        panel(new HandsetText(this,"Confirm",question,0,null,yes));
    }
    public void edit(String title,String initial,int inputType,Consumer<String> done) {
        panel(new HandsetText(this,title,initial,inputType,done,null));
    }
    public void launch(Intent i) {
        try { startActivity(i); }
        catch (RuntimeException e) { note("Application not available"); }
    }
    public void permit(String permission,Runnable action) {
        if (checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED) { action.run(); return; }
        granted=action;
        requestPermissions(new String[]{permission},1);
    }
    @Override public void onRequestPermissionsResult(int code,String[] perms,int[] results) {
        super.onRequestPermissionsResult(code,perms,results);
        Runnable run=granted; granted=null;
        if (run!=null && results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED) run.run();
        else note("Access not granted");
    }
    void createDocument(String name,String mime,Consumer<Uri> callback) {
        picked=callback;
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(mime).putExtra(Intent.EXTRA_TITLE,name);
        try { startActivityForResult(intent,3); }
        catch (RuntimeException e) { picked=null; note("File picker unavailable"); }
    }
    void readDocument(Consumer<Uri> callback) {
        picked=callback;
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
                .addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivityForResult(intent,4); }
        catch (RuntimeException e) { picked=null; note("File picker unavailable"); }
    }
    public void pick(String mime,Consumer<Uri> callback) {
        picked=callback;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(i,2); }
        catch (RuntimeException e) { picked=null; note("File picker unavailable"); }
    }
    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if (code==HandsetRoles.PHONE || code==HandsetRoles.TEXT) {
            if (result==RESULT_OK) HandsetRoles.notifications(this);
            return;
        }
        Consumer<Uri> callback=picked; picked=null;
        if ((code==3 || code==4) && result==RESULT_OK && data!=null && callback!=null && data.getData()!=null
                && "content".equals(data.getData().getScheme())) callback.accept(data.getData());
        if (code==2 && result==RESULT_OK && data!=null && data.getData()!=null && callback!=null) {
            Uri uri=data.getData();
            try { getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION); }
            catch (RuntimeException ignored) {}
            callback.accept(uri);
        }
    }
    public void wallpaper(Uri uri) { screen.setWallpaper(uri); }

    // Distinguish a tap from a hold before changing the pending multi-tap letter.
    private int typingCode=-1, typingKey;
    private Comms.Composer typing;
    private final Runnable heldInput=()->finishTyping(true);

    private void cancelTyping() {
        screen.removeCallbacks(heldInput);
        typingCode=-1;
        typing=null;
    }
    private void finishTyping(boolean held) {
        Comms.Composer target=typing;
        int k=typingKey;
        cancelTyping();
        if (target==null || page()==null || page().panel!=target) return;
        if (held) {
            menus.profiles.keySound(false);
            target.hold(k);
            screen.invalidate();
            idle();
        } else key(k);
    }

    private void cancelRight() {
        screen.removeCallbacks(holdRight);
        rightKey=-1;
    }
    @Override public boolean onKeyUp(int code,KeyEvent e) {
        if (code==typingCode) {
            if (e.isCanceled()) cancelTyping();
            else finishTyping(e.getEventTime()-e.getDownTime()>=ViewConfiguration.getLongPressTimeout());
            return true;
        }
        if (code==speedKey) { cancelSpeed(); return true; }
        if (code==rightKey) {
            cancelRight();
            if (!held && !e.isCanceled()) key(KEYCODE_SOFT_RIGHT);
            return true;
        }
        return super.onKeyUp(code,e);
    }
    @Override public boolean onKeyDown(int code,KeyEvent e) {
        if (typing!=null) {
            if (typingCode==code && e.getRepeatCount()>0) {
                if (e.isLongPress()) finishTyping(true);
                return true;
            }
            finishTyping(false);
        }
        if (speedKey>=0) {
            if (speedKey==code && e.getRepeatCount()>0) {
                if (e.isLongPress()) speedHold.run();
                return true;
            }
            cancelSpeed();
        }
        if (code==KEYCODE_BACK || code==KEYCODE_F2 || code==KEYCODE_SOFT_RIGHT) {
            if (e.getRepeatCount()==0 && rightKey<0) {
                rightKey=code;
                held=false;
                screen.postDelayed(holdRight,ViewConfiguration.getLongPressTimeout());
            } else if (code==rightKey && e.isLongPress() && !held) {
                screen.removeCallbacks(holdRight);
                holdRight.run();
            }
            return true;
        }
        int k=switch(code) {
            case KEYCODE_MENU,KEYCODE_F1 -> KEYCODE_SOFT_LEFT;
            case KEYCODE_ENTER,KEYCODE_NUMPAD_ENTER -> KEYCODE_DPAD_CENTER;
            case KEYCODE_NUMPAD_MULTIPLY -> KEYCODE_STAR;
            case KEYCODE_NUMPAD_ADD -> KEYCODE_PLUS;
            case KEYCODE_NUMPAD_DOT -> KEYCODE_PERIOD;
            case KEYCODE_NUMPAD_SUBTRACT -> KEYCODE_MINUS;
            default -> code>=KEYCODE_NUMPAD_0 && code<=KEYCODE_NUMPAD_9?
                KEYCODE_0+code-KEYCODE_NUMPAD_0:code;
        };
        if (e.isShiftPressed() && e.getUnicodeChar()=='#') k=KEYCODE_POUND;
        if (e.isShiftPressed() && e.getUnicodeChar()=='*') k=KEYCODE_STAR;
        if (code==KEYCODE_NUMPAD_MULTIPLY && page()!=null && page().panel instanceof OrgCalculator)
            k=KEYCODE_NUMPAD_MULTIPLY;
        if (k==KEYCODE_ENDCALL) { home(); return true; }
        if (k==KEYCODE_ESCAPE) {
            if (e.getRepeatCount()==0 && !screen.wake()) {
                screen.finishOpening();
                if (page()!=null) back();
                else { shortcut=-1; screen.invalidate(); }
            }
            return true;
        }
        if (e.getRepeatCount()>0 && (k==KEYCODE_DPAD_CENTER || k==KEYCODE_SOFT_LEFT ||
            k==KEYCODE_CALL || (k>=KEYCODE_0 && k<=KEYCODE_9) || k==KEYCODE_STAR || k==KEYCODE_POUND)) return true;
        if (page()!=null && page().panel instanceof Comms.Composer input && input.acceptsHold(k)) {
            if (screen.wake()) return true;
            typing=input;
            typingKey=k;
            typingCode=code;
            screen.postDelayed(heldInput,ViewConfiguration.getLongPressTimeout());
            return true;
        }
        boolean hold=page()==null && k>=KEYCODE_2 && k<=KEYCODE_9 && e.getRepeatCount()==0;
        if (key(k)) {
            if (hold && page()!=null && page().panel instanceof CommsDial) speed(code,k-KEYCODE_0);
            return true;
        }
        Page page=page();
        if (page!=null && page.panel instanceof Comms.Composer composer && e.isPrintingKey()
                && !e.isAltPressed() && !e.isCtrlPressed() && composer.type(e.getUnicodeChar())) return true;
        if (page!=null && page.panel instanceof HandsetText editor && e.isPrintingKey()
                && !e.isAltPressed() && !e.isCtrlPressed() && editor.type(e.getUnicodeChar())) return true;
        return super.onKeyDown(code,e);
    }
    private void idle() {
        guard.arm();
        menus.phone.idle();
    }
    boolean key(int k) {
        try { return handleKey(k); }
        finally { idle(); }
    }
    private boolean handleKey(int k) {
        menus.profiles.stopStartup();
        if (screen.wake()) return true;
        if (screen.skipOpening(k)) return true;
        Page p=page();
        if (p==null && guard.press(k)) return true;
        if (p!=null && p.main && k==KEYCODE_STAR && pendingDigit==null) { guard.lock(); return true; }
        boolean wrap=p!=null && p.panel==null && !p.rows.isEmpty() &&
                ((k==KEYCODE_DPAD_UP && p.selected==0) ||
                 (k==KEYCODE_DPAD_DOWN && p.selected==p.rows.size()-1));
        if (k==KEYCODE_DPAD_CENTER || k==KEYCODE_SOFT_LEFT || k==KEYCODE_SOFT_RIGHT ||
                (k>=KEYCODE_DPAD_UP && k<=KEYCODE_DPAD_RIGHT) ||
                (k>=KEYCODE_0 && k<=KEYCODE_POUND)) {
            if (!menus.profiles.adjustingKeyTone(k)) menus.profiles.keySound(wrap);
        }
        if (pendingDigit!=null) {
            if (k!=KEYCODE_SOFT_RIGHT && k!=KEYCODE_DPAD_CENTER) {
                pendingDigit.run();
                p=page();
            } else {
                cancelDigit();
                if (k==KEYCODE_SOFT_RIGHT) { screen.invalidate(); return true; }
            }
        }
        if (p!=null && k==KEYCODE_CALL && p.call!=null) { p.call.run(); return true; }
        if (p!=null && p.handle!=null && p.handle.test(k)) { screen.invalidate(); return true; }
        if (p==null && shortcut>=0) {
            int index=shortcut;
            if (k==KEYCODE_DPAD_LEFT || k==KEYCODE_DPAD_RIGHT) {
                shortcut=(index+(k==KEYCODE_DPAD_RIGHT?1:4))%5;
                screen.invalidate();
                return true;
            }
            shortcut=-1;
            screen.invalidate();
            if (k==KEYCODE_DPAD_CENTER) { menus.shortcut(index); return true; }
            if (k==KEYCODE_SOFT_RIGHT || k==KEYCODE_DPAD_DOWN || k==KEYCODE_DPAD_UP || k==KEYCODE_SOFT_LEFT) return true;
        }
        if (k==KEYCODE_SOFT_RIGHT && p!=null && p.main) {
            if (p==returnFromCall) back(); else home();
            return true;
        }
        if (k==KEYCODE_SOFT_RIGHT && (p==null || p.panel==null)) k=KEYCODE_BACK;
        int digit=k-KEYCODE_0;
        if (p==null) {
            if (digit>=0 && digit<=9) menus.comms.dial(""+digit);
            else if (k==KEYCODE_DPAD_DOWN && get("active","Off").equals("On")) shortcut=0;
            else if (StandbyKeys.slot(k)>=0) menus.standby.press(k);
            else switch (k) {
                case KEYCODE_DPAD_CENTER: menus.main(); break;
                case KEYCODE_CAMERA: menus.media.camera(); break;
                case KEYCODE_CALL: if (!PhoneService.showCall()) menus.comms.recentCalls(); break;
                case KEYCODE_STAR: menus.comms.dial("*"); break;
                case KEYCODE_POUND: menus.comms.dial("#"); break;
                default: return false;
            }
        } else if (p.panel!=null) {
            if (!p.panel.key(k)) {
                if (k==KEYCODE_BACK || k==KEYCODE_SOFT_RIGHT) back(); else return false;
            }
        } else if (k==KEYCODE_BACK) back();
        else if (k==KEYCODE_SOFT_LEFT) { if (p.options!=null) p.options.run(); }
        else if (!p.rows.isEmpty()) {
            int n=p.rows.size(), step=screen.columns(p);
            if (digit>0 && digit<=Math.min(9,n)) {
                p.selected=digit-1;
                if (p.main) {
                    Page menu=p;
                    p.number=digit+"...";
                    pendingDigit=()->{
                        cancelDigit();
                        if (page()==menu) key(KEYCODE_DPAD_CENTER);
                    };
                    screen.postDelayed(pendingDigit,550);
                    screen.invalidate();
                    return true;
                }
                k=KEYCODE_DPAD_CENTER;
            }
            switch(k) {
                case KEYCODE_DPAD_CENTER:
                    Runnable action=p.rows.get(p.selected).action;
                    if (action!=null) action.run();
                    else note("Not available");
                    break;
                case KEYCODE_DPAD_UP: p.selected=Math.floorMod(p.selected-step,n); break;
                case KEYCODE_DPAD_DOWN: p.selected=(p.selected+step)%n; break;
                case KEYCODE_DPAD_RIGHT: p.selected=(p.selected+1)%n; break;
                case KEYCODE_DPAD_LEFT: p.selected=(p.selected+n-1)%n; break;
                default:return false;
            }
            if (p.overlay) p.first=Math.max(p.selected-6,Math.min(p.first,p.selected));
        } else return false;
        screen.invalidate();
        return true;
    }
}
