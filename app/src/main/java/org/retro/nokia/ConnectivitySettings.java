package org.retro.nokia;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.provider.Settings;
import android.text.InputType;
import static android.view.KeyEvent.*;

/** RM-362 EJ connectivity menus. Android owns the radios and carrier settings. */
final class ConnectivitySettings {
    private static final String PREFIX="connectivity.", MODE=PREFIX+"mode", ACTIVE=PREFIX+"active";
    private static final int SLOTS=10, ALIAS_LIMIT=20, APN_LIMIT=100;
    private final Home a;

    ConnectivitySettings(Home home) { a=home; }

    void open() {
        a.compact("Connectivity",()->{
            a.icon(null,"Bluetooth","",this::bluetooth);
            a.icon(null,"Packet data","",this::packet);
            a.soft("Options",()->a.options(()->{
                option("Wi-Fi",()->system(Settings.ACTION_WIFI_SETTINGS));
                option("Data transfer",()->new SyncBackup(a).transfer());
            }),"Select");
        });
    }

    private void option(String title,Runnable run) {
        a.item(title,()->{ a.back(); run.run(); });
    }

    private void system(String action) {
        try { a.startActivity(new Intent(action)); }
        catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            a.launch(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void settings(String title,Runnable rows) {
        a.menu(title,()->{
            a.layout(Ui.Layout.FOLDERS,"",null);
            rows.run();
        });
    }

    private String global(String key) {
        try {
            String value=Settings.Global.getString(a.getContentResolver(),key);
            return value==null?"":value;
        } catch (SecurityException unavailable) { return ""; }
    }

    private void androidBluetooth() { system(Settings.ACTION_BLUETOOTH_SETTINGS); }

    void bluetooth() {
        settings("Bluetooth",()->{
            String power=switch(global("bluetooth_on")) {
                case "1" -> "On";
                case "0" -> "Off";
                default -> "";
            };
            a.icon(null,"Bluetooth",power,()->{
                a.compact("Bluetooth",()->{
                    a.item("On",this::androidBluetooth);
                    a.item("Off",this::androidBluetooth);
                });
                if (power.equals("Off")) a.page().selected=1;
            });
            a.icon(null,"Connect audio enhan.","",this::androidBluetooth);
            a.icon(null,"Paired devices","",this::paired);
            a.icon(null,"Active devices","",this::androidBluetooth);
            // Reading scan mode or enumerating devices requires Bluetooth permissions.
            a.icon(null,"My phone's visibility","",()->visibility(2));
            a.icon(null,"My phone's name",global(Settings.Global.DEVICE_NAME),
                    ()->system(Settings.ACTION_DEVICE_INFO_SETTINGS));
        });
    }

    private void paired() {
        a.compact("Paired devices",()->{
            a.layout(Ui.Layout.SONGS,"",null);
            a.icon("art/646.png","Add new device","",()->a.panel(new PairPrompt()));
            a.soft("Options",()->a.options(()->option("Android Bluetooth",this::androidBluetooth)),"Select");
        });
    }

    private final class PairPrompt implements Ui.Panel {
        public String title() { return "Paired devices"; }
        public boolean overlay() { return true; }
        public String[] keys() { return new String[]{"","Yes","No"}; }
        public void draw(Canvas c,int w,int h) {
            a.popup(c,h-131,129);
            a.lcd(c,"Set phone visible to",MenuType.ROW,10,h-103,220,0xff000000,Paint.Align.LEFT);
            a.lcd(c,"all searching",MenuType.ROW,10,h-75,220,0xff000000,Paint.Align.LEFT);
            a.lcd(c,"devices?",MenuType.ROW,10,h-47,220,0xff000000,Paint.Align.LEFT);
        }
        public boolean key(int key) {
            if (key!=KEYCODE_DPAD_CENTER) return false;
            a.back();
            androidBluetooth();
            return true;
        }
    }

    void visible() { visibility(1); }

    private void visibility(int focus) {
        a.compact("Visibility",()->{
            for (String value:new String[]{"Permanent visibility","Temporary visibility","Hidden"})
                a.item(value,this::androidBluetooth);
        });
        a.page().selected=focus;
    }

    // The ten modem profiles and connection policy belong only to the launcher.
    private void networkOptions() {
        a.soft("Options",()->a.options(()->{
            option("Mobile network",()->system(Settings.ACTION_DATA_ROAMING_SETTINGS));
            option("Android APNs",()->system(Settings.ACTION_APN_SETTINGS));
            option("About profiles",()->a.info("Packet data","The launcher stores these profiles locally. "
                    +"Use Mobile network or Android APNs to change the phone's connection."));
        }),"Select");
    }

    private void save(String key,String value) {
        a.save(key,value);
        a.back();
        a.note("Saved in launcher only");
    }

    private void packet() {
        settings("Packet data",()->{
            String mode=a.get(MODE,"When needed");
            a.icon(null,"Packet data conn.",mode,()->{
                a.compact("Packet data connection",()->{
                    for (String value:new String[]{"When needed","Always online"})
                        a.item(value,()->save(MODE,value));
                });
                if (mode.equals("Always online")) a.page().selected=1;
            });
            a.icon(null,"Packet data settings","",this::modem);
            networkOptions();
        });
    }

    private String alias(int slot) { return a.get(PREFIX+"alias."+slot,"Access point "+slot); }

    static int activeSlot(String saved) {
        try {
            int slot=Integer.parseInt(saved);
            return slot>=1 && slot<=SLOTS?slot:1;
        } catch (NumberFormatException invalid) { return 1; }
    }

    private void modem() {
        settings("GPRS modem",()->{
            int slot=activeSlot(a.get(ACTIVE,"1"));
            a.icon(null,"Active access point",alias(slot),()->accessPoints(slot));
            a.icon(null,"Edit active access pt.","",()->edit(slot));
            networkOptions();
        });
    }

    private void accessPoints(int active) {
        a.compact("Access points",()->{
            for (int i=1;i<=SLOTS;i++) {
                int slot=i;
                a.icon(null,alias(slot),"",()->save(ACTIVE,Integer.toString(slot)));
            }
            a.soft("",null,"Activate");
        });
        a.page().selected=active-1;
    }

    private void edit(int slot) {
        settings("Settings",()->{
            String alias=alias(slot), key=PREFIX+"apn."+slot, apn=a.get(key,"");
            a.icon(null,"Alias for access point",alias,()->a.panel(
                    new Field("New alias:",PREFIX+"alias."+slot,alias,ALIAS_LIMIT)));
            a.icon(null,"Packet data acc. pt.",apn,()->a.panel(new Field("Access point:",key,apn,APN_LIMIT)));
        });
    }

    private final class Field extends NokiaForm implements Comms.Composer {
        private final String prompt, preference;
        private final int limit;
        private final HandsetText input;

        Field(String prompt,String preference,String initial,int limit) {
            super(ConnectivitySettings.this.a,"Settings");
            this.prompt=prompt;
            this.preference=preference;
            this.limit=limit;
            input=new HandsetText(a,"Settings",initial,
                    InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI,v->{},null);
        }

        public void close() { input.close(); }
        public void clearField() { input.clear(); }
        private boolean room(int length) {
            if (input.value().length()-input.marked().length()+length<=limit) return true;
            a.note("Text full");
            return false;
        }
        public boolean type(int c) { return !room(Character.charCount(c)) || input.type(c); }
        private void symbols() { if (room(1)) input.symbols(); }
        public String inputMode() { return input.modeName(); }
        public String counter() { return Integer.toString(Math.max(0,limit-input.value().length())); }
        public String[] keys() { return new String[]{"Options","OK",input.value().isEmpty()?"Back":"Clear"}; }
        void render(Canvas c) {
            a.popup(c,h-136,134);
            a.lcd(c,prompt,MenuType.ROW,10,h-104,218,0xff000000,Paint.Align.LEFT);
            c.save();
            c.translate(4,0);
            input.inline(c,h-73,62,0xff000000,true);
            c.restore();
        }
        private void options() {
            input.close();
            a.options(()->{
                if (input.marking()) {
                    option("Cut marked",input::cutMarked);
                    option("Exit marking",input::unmark);
                    return;
                }
                option("Insert character",this::symbols);
                if (!input.value().isEmpty()) {
                    option("Mark text",input::startMark);
                    option("Mark all",input::markAll);
                }
                if (limit==ALIAS_LIMIT) option("Writing language",()->a.compact("Writing language",()->{
                    for (String name:new String[]{"English","Russian","Ukrainian"})
                        option(name,()->input.language(name));
                }));
            });
        }
        public boolean key(int key) {
            if (key==KEYCODE_SOFT_LEFT) options();
            else if (key==KEYCODE_STAR) symbols();
            else if (input.marking() && exit(key)) input.unmark();
            else if (accept(key)) {
                String value=input.value().trim();
                if (value.length()>limit) a.note("Text full");
                else if (limit==ALIAS_LIMIT && value.isEmpty()) a.note("Enter alias");
                else save(preference,value);
            } else {
                // Allow a multi-tap cycle on the last letter, rejecting only a new character.
                if (!input.key(key)) return false;
                if (input.value().length()>limit) {
                    input.key(KEYCODE_DEL);
                    a.note("Text full");
                }
            }
            return true;
        }
    }
}
