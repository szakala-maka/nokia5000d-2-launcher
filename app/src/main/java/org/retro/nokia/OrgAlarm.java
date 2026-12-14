package org.retro.nokia;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.provider.AlarmClock;
import android.text.InputType;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Calendar;
import static android.graphics.Paint.Align.*;
import static android.view.KeyEvent.*;

/** RM-362 alarm form. The Android Clock app owns alarm delivery. */
final class OrgAlarm extends OrgPanel {
    private static final String P="org.alarm.";
    private static final String[] LABEL={"Alarm:", "Alarm time:", "Repeat:", "Repeat days:", "Alarm tone:", "Snooze time-out:"};
    private static final String[] DAYS={"Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday"};
    private final String theme;
    private int row=1, field, days, time;
    private String label;
    private boolean enabled=true, repeat, silent, typing, changed;

    OrgAlarm(Ui ui) {
        super(ui,"Alarm clock");
        SharedPreferences p=ui.prefs();
        theme="themes/"+p.getString("theme","Blue Impressions")+"/";
        time=p.getInt(P+"time",LocalTime.now().toSecondOfDay()/60);
        label=p.getString(P+"label","");
        int old=p.getInt(P+"repeat",0);
        days=p.getInt(P+"days",switch(old) {
            case 1 -> 127;
            case 2 -> 31;
            case 3 -> 96;
            default -> 1<<Math.floorMod(Calendar.getInstance().get(Calendar.DAY_OF_WEEK)-2,7);
        });
        repeat=p.getBoolean(P+"enabledDays",old!=0);
        silent=p.getBoolean(P+"silent",false);
    }

    public String inputMode() { return row==1?"123":""; }
    public String[] keys() { return new String[]{row==1?"":"Options",enabled?"Save":"Open",changed?"Cancel":"Back"}; }

    private String daysText() {
        if (days==127) return "Every day";
        if (days==31) return "Mon - Fri";
        if (days==96) return "Sat - Sun";
        if (days==0) return "None";
        if (Integer.bitCount(days)==1) return DAYS[Integer.numberOfTrailingZeros(days)];
        StringBuilder text=new StringBuilder();
        for (int i=0;i<7;i++) if ((days&(1<<i))!=0) text.append(DAYS[i],0,2).append(' ');
        return text.toString().trim();
    }

    void render(Canvas c) {
        int n=repeat?6:5, index=row-(!repeat && row>3?1:0);
        int shift=Math.max(0,35+71*index+(row>=1?25:0)+(row==5?25:0)+38-(h-2));
        int top=9-shift;
        for (int i=0;i<6;i++) {
            if (i==3 && !repeat) continue;
            boolean selected=i==row;
            int color=selected?WHITE:switch(theme) {
                case "themes/Lights/" -> 0xff999999;
                case "themes/Neon Grid/" -> 0xff333333;
                case "themes/Equalizer/" -> 0xffcccccc;
                case "themes/Tinted rhythm/" -> WHITE;
                case "themes/Electro equalizer/", "themes/White impressions/" -> 0xff909090;
                default -> 0xff000000;
            };
            int height=i==1 || i==5?63:38;
            ui.lcd(c,LABEL[i],MenuType.DETAIL,3,top+18,222,ui.ink(),LEFT);
            top+=26;
            String focus=switch(theme) {
                case "themes/Electro equalizer/","themes/White impressions/","themes/Tinted rhythm/" -> "selected.png";
                case "themes/Lights/" -> "popup.png";
                default -> "bar.png";
            };
            ui.art(c,theme+(selected?focus:"form.png"),2,top,222,height);
            if (i==1) {
                ui.lcd(c,"HH:MM",MenuType.DETAIL,113,top+21,170,color,CENTER);
                if (selected) {
                    int x=81+field*34;
                    box(c,x,top+32,x+27,top+59,0xff69ceff);
                }
                ui.lcd(c,OrgTimePicker.clock(time),MenuType.ROW,112,top+55,190,color,CENTER);
            } else {
                String value=switch(i) {
                    case 0 -> enabled?"On":"Off";
                    case 2 -> repeat?"On":"Off";
                    case 3 -> daysText();
                    case 4 -> silent?"Silent":"Standard";
                    default -> "Android Clock";
                };
                if (i==5) ui.lcd(c,"Set in",MenuType.DETAIL,113,top+21,190,color,CENTER);
                else {
                    ui.art(c,"art/30.png",6,top+11,10,15);
                    ui.art(c,"art/31.png",209,top+11,10,15);
                }
                ui.lcd(c,value,MenuType.ROW,113,top+(i==5?55:27),190,color,CENTER);
            }
            top+=height+7;
        }
        int y=2+index*(h-4)/n, height=(h-4)/n;
        ui.art(c,"art/25.png",225,2,15,h-6);
        ui.art(c,"art/26.png",225,h-4,15,2);
        ui.art(c,"art/24.png",225,y,15,3);
        ui.art(c,"art/22.png",225,y+3,15,height-6);
        ui.art(c,"art/23.png",225,y+height-3,15,3);
    }

    private void repeatDays() {
        int original=days;
        ui.compact("Repeat days",()->{
            for (int i=0;i<7;i++) {
                int bit=1<<i;
                ui.icon("art/"+((days&bit)==0?228:227)+".png",DAYS[i],"",()->{
                    days^=bit; changed=true; ui.refresh();
                });
            }
            ui.soft("Options",()->ui.options(()->{
                ui.item("Mark all",()->{ days=127; changed=true; ui.back(); });
                ui.item("Unmark all",()->{ days=0; changed=true; ui.back(); });
                ui.item("Undo selections",()->{ days=original; ui.back(); });
            }),"Mark");
        });
        ui.markable();
    }

    private void showAlarms() { ui.launch(new Intent(AlarmClock.ACTION_SHOW_ALARMS)); }

    private void save() {
        if (!enabled) { showAlarms(); return; }
        if (repeat && days==0) { row=3; repeatDays(); return; }
        ui.prefs().edit().putInt(P+"time",time).putString(P+"label",label).putInt(P+"days",days)
                .putBoolean(P+"enabledDays",repeat).putBoolean(P+"silent",silent).apply();
        Intent intent=new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR,time/60).putExtra(AlarmClock.EXTRA_MINUTES,time%60)
                .putExtra(AlarmClock.EXTRA_SKIP_UI,false);
        if (!label.isEmpty()) intent.putExtra(AlarmClock.EXTRA_MESSAGE,label);
        if (silent) intent.putExtra(AlarmClock.EXTRA_RINGTONE,AlarmClock.VALUE_RINGTONE_SILENT);
        if (repeat) {
            ArrayList<Integer> selected=new ArrayList<>();
            for (int i=0;i<7;i++) if ((days&(1<<i))!=0) selected.add(i==6?Calendar.SUNDAY:Calendar.MONDAY+i);
            intent.putIntegerArrayListExtra(AlarmClock.EXTRA_DAYS,selected);
        }
        ui.back();
        ui.launch(intent);
    }

    public boolean key(int k) {
        int d=digit(k);
        if (d>=0 && row==1) {
            int value=typing?(field==0?time/60:time%60)*10+d:d;
            int max=field==0?24:60;
            if (value>=max) { typing=false; ui.note("Out of range"); return true; }
            time=field==0?value*60+time%60:time/60*60+value;
            typing=!typing && value*10<max;
            if (!typing) field^=1;
            changed=true;
            return true;
        }
        typing=false;
        if (exit(k)) ui.back();
        else if (accept(k)) save();
        else if (k==KEYCODE_SOFT_LEFT && row!=1) ui.options(()->{
            if (row==3) ui.item("Select days",()->{ui.back();repeatDays();});
            ui.item("Alarm name",()->{ui.back();ui.edit("Alarm name",label,InputType.TYPE_CLASS_TEXT,
                    value->{label=value.trim();changed=true;ui.refresh();});});
            ui.item("View alarms",()->{ui.back();showAlarms();});
        });
        else if (k==KEYCODE_DPAD_UP || k==KEYCODE_DPAD_DOWN) {
            int step=k==KEYCODE_DPAD_UP?-1:1;
            do { row=Math.floorMod(row+step,6); } while (row==3 && !repeat);
            field=0;
        } else if (k==KEYCODE_DPAD_LEFT || k==KEYCODE_DPAD_RIGHT) {
            switch(row) {
                case 0 -> enabled=!enabled;
                case 1 -> field^=1;
                case 2 -> repeat=!repeat;
                case 3 -> repeatDays();
                case 4 -> silent=!silent;
                case 5 -> showAlarms();
            }
            if (row==0 || row==2 || row==4) changed=true;
        } else return false;
        return true;
    }
}
