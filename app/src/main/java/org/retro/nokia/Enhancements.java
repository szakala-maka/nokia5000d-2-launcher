package org.retro.nokia;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import java.util.Arrays;

/** The two accessories offered by the 03.50 guest. Effects are local to Home. */
final class Enhancements {
    private static final String LIGHTS="enhancements.charger.lights";
    private final Home a;
    private final Accessory charger=new Accessory("Charger","enhancements.charger.profile");
    private final Accessory headphones=new Accessory("Headphones","enhancements.headphones.profile");
    private boolean resumed;

    // Applying a default never overwrites the user's regular or timed profile.
    // Explicit activation takes precedence until that accessory reconnects.
    private static final class Accessory {
        final String title,key;
        private boolean connected,manual;

        Accessory(String title,String key) { this.title=title; this.key=key; }

        void connect(boolean present) {
            if (present!=connected) manual=false;
            connected=present;
        }

        void manual() { manual=connected; }
        void useDefault() { manual=false; }
        boolean active() { return connected && !manual; }
    }

    Enhancements(Home home) { a=home; }

    private final BroadcastReceiver battery=new BroadcastReceiver() {
        @Override public void onReceive(Context context,Intent intent) { power(intent); }
    };

    private void power(Intent intent) {
        charger.connect(intent!=null && intent.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0);
        updateLights();
        a.screen.invalidate();
    }

    void resume() {
        if (resumed) return;
        // ACTION_BATTERY_CHANGED is a sticky, protected system broadcast.
        resumed=true;
        power(a.registerReceiver(battery,new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
    }

    void pause() {
        if (resumed) a.unregisterReceiver(battery);
        resumed=false;
        a.screen.setKeepScreenOn(false);
    }

    void headset(boolean connected) { headphones.connect(connected); }

    void manual() {
        charger.manual();
        headphones.manual();
    }

    void reset() {
        charger.useDefault();
        headphones.useDefault();
        updateLights();
    }

    private boolean lightsOn() { return "On".equals(a.get(LIGHTS,"Automatic")); }
    private void updateLights() { a.screen.setKeepScreenOn(resumed && charger.connected && lightsOn()); }

    private int slot(Accessory device) {
        return Arrays.asList(Profiles.NAMES).indexOf(a.get(device.key,""));
    }

    int profile(int current) {
        int selected=headphones.active()?slot(headphones):-1;
        if (selected<0 && charger.active()) selected=slot(charger);
        return selected<0?current:selected;
    }

    void open() {
        a.compact("Enhancement settings",()->{
            a.item(charger.title,()->settings(charger));
            a.item(headphones.title,()->settings(headphones));
        });
        a.page().selected=headphones.connected?1:0;
    }

    private String name(int slot) {
        return slot<0?"Current profile":a.menus.profiles.name(slot);
    }

    private void settings(Accessory device) {
        a.menu(device.title,()->{
            a.layout(Ui.Layout.FOLDERS,"",null);
            a.icon(null,"Default profile",name(slot(device)),()->profiles(device));
            if (device==charger) a.icon(null,"Lights",lightsOn()?"On":"Automatic",this::lights);
        });
    }

    private void profiles(Accessory device) {
        a.compact("Default profile",()->{
            for (int i=-1;i<Profiles.NAMES.length;i++) {
                int slot=i;
                a.icon(null,name(slot),"",()->{
                    device.useDefault();
                    a.save(device.key,slot<0?"":Profiles.NAMES[slot]);
                    a.back();
                });
            }
        });
        a.page().selected=slot(device)+1;
    }

    private void lights() {
        a.compact("Lights",()->{
            for (String value:new String[]{"On","Automatic"})
                a.item(value,()->{ a.save(LIGHTS,value); updateLights(); a.back(); });
        });
        a.page().selected=lightsOn()?0:1;
    }
}
