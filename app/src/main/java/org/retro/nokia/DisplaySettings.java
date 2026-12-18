package org.retro.nokia;

import android.content.Intent;
import android.graphics.Canvas;
import android.provider.Settings;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;
import static android.view.KeyEvent.*;

final class DisplaySettings {
    private final Home a;
    private static final String[] DATES={"DD MM YYYY","MM DD YYYY","YYYY MM DD"};
    private static final String[] SEPARATORS={"-",".","/"," "};
    private static final String DATE_DEFAULT="On";

    DisplaySettings(Home home) { a=home; }

    private void row(String name,String value,Runnable open) { a.icon(null,name,value,open); }
    private void choose(String name,String key,String fallback,String... choices) {
        a.compact(name,()->{
            for (String item:choices) a.item(item.equals(" ")?"Space":key.equals("display.delay")?item+" seconds":item,()->{a.save(key,item);a.back();});
        });
        a.page().selected=Math.max(0,Arrays.asList(choices).indexOf(a.get(key,fallback)));
    }

    private void system(String action) { a.launch(new Intent(action)); }
    void open(Runnable wallpapers,Runnable extras) {
        a.menu("Display settings",()->{
            row("Wallpaper",a.prefs().contains("wall")?"Image":"Set by theme",wallpapers);
            row("Standby font colour","",()->a.panel(new Palette(a)));
            row("Navigation key icons",a.get("display.nav","Off"),
                    ()->choose("Navigation key icons","display.nav","Off","On","Off"));
            row("Notification details","Android",()->system(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS));
            row("Screen saver",a.get("display.saver","Off"),this::saver);
            row("Sleep mode","Android",()->system(Settings.ACTION_DISPLAY_SETTINGS));
            row("Font size","",()->a.menu("Font size",()->{
                for (String name:new String[]{"Messaging","Contacts","Web"}) {
                    String key="display.font."+name;
                    row(name,a.get(key,"Normal font"),()->choose(name,key,"Normal font",
                            "Small font","Normal font","Large font"));
                }
            }));
            row("Operator logo","Off",null);
            a.soft("Options",extras,"Select");
        });
    }

    void saver() {
        a.compact("Screen saver",()->{
            for (String type:new String[]{"Image","Slide set","Video clip","Analogue clock","Digital clock",
                    "Graphic downloads","Time-out","Off"}) {
                a.item(type,()->{
                    switch(type) {
                        case "Time-out" -> choose(type,"display.delay","30","10","20","30","60","120","300");
                        case "Graphic downloads" -> system("android.intent.action.VIEW_DOWNLOADS");
                        case "Video clip" -> system(Settings.ACTION_DREAM_SETTINGS);
                        default -> {
                            a.save("display.saver",type);
                            a.back();
                            if (!type.equals("Off")) a.screen.preview();
                        }
                    }
                });
            }
        });
    }

    static boolean showDate(Home a) {
        return a.get("date",DATE_DEFAULT).equals("On");
    }

    static String formatDate(LocalDate day,String order,String separator,boolean standby) {
        String pattern=order.replace("DD","dd").replace("YYYY","uuuu").replace(" ",separator);
        return day.format(DateTimeFormatter.ofPattern(standby?"EEE "+pattern:pattern,Locale.UK));
    }

    static String date(Home a,boolean standby) {
        return formatDate(LocalDate.now(),a.get("display.order",DATES[0]),a.get("display.separator","-"),standby);
    }

    static String time(Home a) {
        return LocalTime.now().format(DateTimeFormatter.ofPattern(a.get("clock","24 h").equals("12 h")?"hh:mm":"HH:mm",Locale.US));
    }

    void dateTime() {
        a.menu("Date and time",()->{
            row("Date & time settings",date(a,false)+", "+time(a),()->system(Settings.ACTION_DATE_SETTINGS));
            row("Date and time format","",()->a.menu("Change format",()->{
                row("Date",date(a,false),()->a.menu("Date",()->{
                    row("Date on standby scr.",showDate(a)?"Shown":"Hidden",
                            ()->choose("Date on standby scr.","date",DATE_DEFAULT,"On","Off"));
                    row("Date format",a.get("display.order",DATES[0]),()->choose("Date format","display.order",DATES[0],DATES));
                    row("Date separator",a.get("display.separator","-"),
                            ()->choose("Date separator","display.separator","-",SEPARATORS));
                }));
                row("Time",time(a),()->a.menu("Time",()->{
                    row("Clock",a.get("display.clock","Shown"),()->choose("Clock","display.clock","Shown","Shown","Hidden"));
                    row("Time format",a.get("clock","24 h").equals("12 h")?"12-hour":"24-hour",
                            ()->choose("Time format","clock","24 h","12 h","24 h"));
                }));
            }));
            boolean automatic=Settings.Global.getInt(a.getContentResolver(),Settings.Global.AUTO_TIME,0)!=0;
            row("Auto-update of time",automatic?"On":"Off",()->system(Settings.ACTION_DATE_SETTINGS));
        });
    }

    static final class Palette extends NokiaForm {
        // Samples from inside the 7 by 7 swatches of the 03.50 LCD.
        private static final int[] COLOURS={
            0xff000000,0xff313031,0xff636565,0xff9c9a9c,0xffcecfcf,0xff00009c,0xff0000cb,
            0xff630000,0xff633000,0xff003000,0xff636500,0xff316565,0xff0000ff,0xff009acb,
            0xff9c0000,0xff9c3000,0xff9c6534,0xff006500,0xff319a9a,0xff9c9aff,0xff00cfff,
            0xff63009a,0xff9c3063,0xffce9a61,0xff00cf63,0xff00ff04,0xff00ffce,0xff00ffff,
            0xffce009a,0xffce00ff,0xffff9a9a,0xffceff00,0xff9cff9e,0xff9cffce,0xff9cffff,
            0xffff009a,0xffff659c,0xffff9acb,0xffffcf9c,0xffceff9e,0xffceffce,0xffceffff,
            0xffff0000,0xffff3063,0xffff9a00,0xffffcf00,0xffffff04,0xffffff9c,0xffffffff
        };
        private int index;
        Palette(Ui ui) {
            super(ui,"Select colour");
            index=Math.max(0,ui.prefs().getInt("display.colour",0));
        }
        static int ink(Home a,int fallback) {
            return ink(a.prefs(),fallback);
        }
        static int ink(android.content.SharedPreferences prefs,int fallback) {
            int i=prefs.getInt("display.colour",-1);
            return i<0?fallback:COLOURS[i];
        }
        public String[] keys() { return new String[]{"Default","Select","Back"}; }
        void render(Canvas c) {
            box(c,4,5,222,244,WHITE);
            for (int i=0;i<49;i++) {
                int x=4+i%7*31,y=5+i/7*34;
                if (index==i) box(c,x,y,x+32,y+35,0xff000000);
                box(c,x+1,y+1,x+31,y+34,COLOURS[i]);
            }
            scrollbar(c,index/7,7);
        }
        public boolean key(int k) {
            if (exit(k)) ui.back();
            else if (accept(k) || k==KEYCODE_SOFT_LEFT) {
                ui.prefs().edit().putInt("display.colour",accept(k)?index:-1).apply();
                ui.back();
            } else {
                int step=switch(k) {
                    case KEYCODE_DPAD_LEFT -> -1;
                    case KEYCODE_DPAD_RIGHT -> 1;
                    case KEYCODE_DPAD_UP -> -7;
                    case KEYCODE_DPAD_DOWN -> 7;
                    default -> 0;
                };
                if (step==0) return false;
                index=Math.floorMod(index+step,49);
            }
            return true;
        }
    }
}
