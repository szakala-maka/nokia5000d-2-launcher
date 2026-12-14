package org.retro.nokia;

import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import java.io.*;
import java.util.*;
import java.util.function.Consumer;
import static android.view.KeyEvent.*;

/** Native offline start page for the 4.0.10 preload. Android loads all live pages. */
final class OperaMini implements Ui.Panel {
    private static final String[] ENGINES={"Google","Wikipedia","Dictionary.com"};
    private static final String[] ICONS={"google","wikipedia","dictionary"};
    private static final String BOOKS="opera.bookmarks", ENGINE="opera.engine", SAVE="opera.history.enabled";
    private static final int URI=InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI;
    private static final int RED=0xffac1614, LINK=0xff224787;
    private final Ui ui;
    private final Consumer<String> browser;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private final Paint pen=new Paint();
    private final Bitmap skin;
    private int step, row, engine;
    private boolean prefix;

    OperaMini(Ui ui,Consumer<String> browser) {
        this.ui=ui;
        this.browser=browser;
        engine=Math.floorMod(ui.prefs().getInt(ENGINE,0),3);
        try (InputStream stream=ui.activity().getAssets().open("opera/skin.png")) {
            skin=BitmapFactory.decodeStream(stream);
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    void open() {
        ui.panel(this);
        timer.postDelayed(this::load,720);
    }
    private void load() {
        step++;
        ui.refresh();
        if (step<6) timer.postDelayed(this::load,240);
    }
    public void close() { timer.removeCallbacksAndMessages(null); }
    public String title() { return "Opera Mini"; }
    public boolean fullScreen() { return true; }
    public String[] keys() { return new String[]{"Menu","Select","Exit"}; }
    private void rect(Canvas c,int x,int y,int w,int h,int color) {
        pen.setColor(color);
        c.drawRect(x,y,x+w,y+h,pen);
    }
    private void bar(Canvas c,int y) {
        c.drawBitmap(skin,new Rect(0,0,1,21),new Rect(0,y,240,y+21),pen);
        c.drawBitmap(skin,new Rect(0,0,42,21),new Rect(0,y,42,y+21),pen);
    }
    private void label(Canvas c,String s,int x,int y,int color,Paint.Align align) {
        ui.lcd(c,s,MenuType.TIME,x,y,205,color,align);
    }
    public void draw(Canvas c,int w,int h) {
        c.drawColor(Color.WHITE);
        if (step<6) {
            ui.art(c,"opera/splash.png",71,h/2-12,98,24);
            int y=h-35;
            rect(c,24,y,193,11,Color.BLACK);
            rect(c,25,y+1,191,9,Color.WHITE);
            rect(c,25,y+1,Math.max(0,192*step/5-1),9,RED);
            label(c,"Loading",120,h-6,Color.BLACK,Paint.Align.CENTER);
            return;
        }
        bar(c,0);
        label(c,"Start Page",120,16,Color.WHITE,Paint.Align.CENTER);
        String[] names={"Enter address",ENGINES[engine],"Speed Dial","Bookmarks","History","Nokia","Settings","Help"};
        String[] icons={"page",ICONS[engine],"speed_dial","folder","page","nokia","controls","zoom"};
        for (int i=0;i<names.length;i++) {
            int y=26+i*30+(i>=2?8:0);
            if (i==2) rect(c,0,y-5,w,1,0xffcccccc);
            boolean selected=row==i;
            if (i<2 || selected) {
                rect(c,4,y,232,26,selected?0xff193268:0xff8899aa);
                rect(c,5,y+1,230,24,selected?0xff2e5cbb:0xfff0f0f0);
            }
            if (i!=6) ui.art(c,"opera/"+icons[i]+".png",10,y+5,16,16);
            label(c,names[i],32,y+18,selected?Color.WHITE:LINK,Paint.Align.LEFT);
            if (i==1) label(c,"<  >",227,y+18,selected?Color.WHITE:LINK,Paint.Align.RIGHT);
        }
        bar(c,h-21);
        label(c,"Menu",5,h-5,Color.WHITE,Paint.Align.LEFT);
        label(c,prefix?"#":"Select",120,h-5,Color.WHITE,Paint.Align.CENTER);
        label(c,"Exit",235,h-5,Color.WHITE,Paint.Align.RIGHT);
    }

    public boolean key(int k) {
        if (step<6) {
            close(); step=6;
            return k!=KEYCODE_SOFT_RIGHT;
        }
        int digit=k-KEYCODE_0;
        if (prefix) {
            prefix=false;
            switch (digit) {
                case 1 -> address();
                case 2 -> search();
                case 4 -> row=0;
                case 5 -> bookmarks();
                case 6 -> history();
                case 8 -> settings();
                default -> { if (k==KEYCODE_SOFT_RIGHT) return true; }
            }
        } else if (digit>=1 && digit<=9) speed(digit);
        else switch (k) {
            case KEYCODE_POUND -> prefix=true;
            case KEYCODE_DPAD_DOWN,KEYCODE_DPAD_UP -> row=Math.floorMod(row+(k==KEYCODE_DPAD_DOWN?1:-1),8);
            case KEYCODE_DPAD_LEFT,KEYCODE_DPAD_RIGHT -> {
                if (row==1) {
                    engine=Math.floorMod(engine+(k==KEYCODE_DPAD_RIGHT?1:-1),3);
                    ui.prefs().edit().putInt(ENGINE,engine).apply();
                }
            }
            case KEYCODE_SOFT_LEFT -> ui.options(()->{
                option("Enter Address",this::address);
                option("Search",this::search);
                option("Bookmarks",this::bookmarks);
                option("History",this::history);
                option("Settings",this::settings);
                option("Help",this::help);
                option("Exit",ui::back);
            });
            case KEYCODE_DPAD_CENTER -> {
                switch(row) {
                    case 0 -> address();
                    case 1 -> search();
                    case 2 -> speedList();
                    case 3 -> bookmarks();
                    case 4 -> history();
                    case 5 -> visit("www.nokia.com");
                    case 6 -> settings();
                    case 7 -> help();
                }
            }
            default -> { return false; }
        }
        return true;
    }
    private void option(String name,Runnable action) {
        ui.item(name,()->{ui.back();action.run();});
    }
    private void address() { ui.edit("Enter address","",URI,this::visit); }
    private void search() {
        ui.edit(ENGINES[engine],"",InputType.TYPE_CLASS_TEXT,s->{
            String url=WebAddress.search(engine,s);
            if (url!=null) visit(url);
        });
    }
    private List<String> recent() {
        String data=ui.prefs().getString("opera.history","");
        return data.isEmpty()?new ArrayList<>():new ArrayList<>(Arrays.asList(data.split("\n")));
    }
    private void visit(String input) {
        String url=WebAddress.normalize(input);
        if (url==null) { ui.note("Invalid address"); return; }
        if (ui.prefs().getBoolean(SAVE,false)) {
            List<String> items=recent();
            items.remove(url); items.add(0,url);
            ui.prefs().edit().putString("opera.history",String.join("\n",items.subList(0,Math.min(items.size(),30)))).apply();
        }
        browser.accept(url);
    }
    private void history() {
        ui.compact("History",()->{
            List<String> items=recent();
            for(String url:items) ui.item(url,()->visit(url));
            if (items.isEmpty()) ui.item("No history",this::settings);
            else ui.soft("Clear",()->ui.confirm("Clear History?",()->{
                ui.prefs().edit().remove("opera.history").apply();
                ui.refresh();
            }),"Open");
        });
    }
    private void bookmarks() {
        ui.compact("Bookmarks",()->{
            Set<String> saved=new TreeSet<>(ui.prefs().getStringSet(BOOKS,Collections.emptySet()));
            ui.item("Nokia",()->visit("www.nokia.com"));
            for(String url:saved) ui.item(url,()->visit(url));
            ui.item("Add Bookmark",()->ui.edit("Address","",URI,input->{
                String url=WebAddress.normalize(input);
                if (url==null) { ui.note("Invalid address"); return; }
                saved.add(url);
                ui.prefs().edit().putStringSet(BOOKS,saved).apply();
                ui.refresh();
            }));
            ui.soft("Delete",()->{
                int index=ui.selection()-1;
                if(index<0 || index>=saved.size()) { ui.note("Select a saved bookmark"); return; }
                ui.confirm("Delete bookmark?",()->{
                    saved.remove(new ArrayList<>(saved).get(index));
                    ui.prefs().edit().putStringSet(BOOKS,saved).apply();
                    ui.refresh();
                });
            },"Open");
        });
    }
    private void speedList() {
        ui.compact("Speed Dial",()->{
            for(int i=1;i<=9;i++) {
                int n=i;
                ui.item(n+" "+ui.prefs().getString("opera.speed."+n,"empty"),()->speed(n));
            }
            ui.soft("Edit",()->editSpeed(ui.selection()+1),"Open");
        });
    }
    private void speed(int n) {
        String url=ui.prefs().getString("opera.speed."+n,"");
        if (url.isEmpty()) editSpeed(n); else visit(url);
    }
    private void editSpeed(int n) {
        String key="opera.speed."+n;
        ui.edit("Speed Dial "+n,ui.prefs().getString(key,""),URI,input->{
            String url=WebAddress.normalize(input);
            if (input.trim().isEmpty()) ui.prefs().edit().remove(key).apply();
            else if (url!=null) ui.prefs().edit().putString(key,url).apply();
            else ui.note("Invalid address");
            ui.refresh();
        });
    }
    private void settings() {
        ui.compact("Settings",()->{
            boolean save=ui.prefs().getBoolean(SAVE,false);
            ui.item("Save history "+(save?"On":"Off"),()->{
                if(save) ui.prefs().edit().putBoolean(SAVE,false).remove("opera.history").apply();
                else ui.prefs().edit().putBoolean(SAVE,true).apply();
                ui.refresh();
            });
            ui.item("Speed Dial",this::speedList);
            ui.item("About",this::help);
        });
    }
    private void help() {
        ui.info("Opera Mini","Opera Mini 4.0.10\nNative start page. Web pages open in Android. The original proxy and synchronisation are unavailable.\n\n1-9 Speed Dial\n#1 Enter address\n#2 Search\n#4 Start Page\n#5 Bookmarks\n#6 History\n#8 Settings\nLeft/right changes search engine.");
    }
}
