package org.retro.nokia;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.media.AudioManager;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.provider.Settings;
import android.text.InputType;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;
import static android.graphics.Paint.Align.*;
import static android.view.KeyEvent.*;

/** Profile slots keep stable identities when the user edits a display name. */
final class Profiles {
    static final String[] NAMES={"General","Silent","Meeting","Outdoor","My style 1","My style 2"};
    private static final String[] LABELS={"Incoming call alert","Ringing tone","Ringing volume",
            "Vibrating alert","Message alert tone","E-mail alert tone","IM alert tone",
            "Keypad tones","End of list tone","Other tones","Application tones","Alert for","Profile name"};
    private static final String[] CALL={"Ringing","Ascending","Ring once","Beep once","Off"};
    private static final String[] ALERT={"Standard","Special","Beep once","Ascending","Tone downloads","Open Gallery","Off"};
    private static final String[] SWITCH={"Off","On"};
    private static final String PREVIOUS="profiles.previous", UNTIL="profiles.until";
    private final Home a;
    private final Media media;
    private final MenuEditor editor;
    private final SoundPool pool;
    private final int keyTone, endTone;

    Profiles(Home a,Media media,MenuEditor editor) {
        this.a=a;
        this.media=media;
        this.editor=editor;
        pool=new SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        keyTone=pool.load(a,R.raw.keypad,1);
        endTone=pool.load(a,R.raw.list_end,1);
    }

    // Only the first HOME launch following device boot. Never play on app
    // starts, on return from a call, or when Android is in a quiet mode.
    private int startupStream;
    void stopStartup() {
        if (startupStream!=0) pool.stop(startupStream);
        startupStream=0;
    }
    void startup(Intent intent) {
        if (intent==null || !intent.hasCategory(Intent.CATEGORY_HOME) ||
                android.os.SystemClock.elapsedRealtime()>120000) return;
        int boot=Settings.Global.getInt(a.getContentResolver(),Settings.Global.BOOT_COUNT,-1);
        if (boot<0 || a.prefs().getInt("startupBoot",-1)==boot) return;
        a.prefs().edit().putInt("startupBoot",boot).apply();
        if (!"On".equals(a.get("phone.startup","On")) || !"On".equals(value(current(),9))) return;
        try (android.content.res.AssetFileDescriptor file=a.getAssets().openFd("tones/Nokia tune.aac")) {
            pool.setOnLoadCompleteListener((player,id,status)->{
                if (status!=0 || id==keyTone || id==endTone || a.isDestroyed() || !Home.foreground ||
                        a.page()!=null || !a.hasWindowFocus()) return;
                AudioManager audio=a.getSystemService(AudioManager.class);
                if (audio!=null && audio.getRingerMode()==AudioManager.RINGER_MODE_NORMAL &&
                        audio.getMode()==AudioManager.MODE_NORMAL)
                    startupStream=player.play(id,.28f,.28f,0,0,1f);
            });
            pool.load(file,0);
        } catch (java.io.IOException ignored) {}
    }

    void close() { pool.release(); }

    private static String key(int slot,int row) { return "profiles."+slot+"."+row; }
    private static String initial(int slot,int row) {
        boolean silent=slot==1, meeting=slot==2, outdoor=slot==3;
        return switch(row) {
            case 0 -> silent?"Off":meeting?"Beep once":"Ringing";
            case 1 -> "Nokia tune";
            case 2 -> silent || meeting?"1":outdoor?"5":"4";
            case 3,9,10 -> silent || meeting?"Off":"On";
            case 4,5,6 -> silent || meeting && row==6?"Off":meeting?"Beep once":
                    outdoor && row==4?"Special":"Standard";
            case 7 -> silent || meeting?"0":outdoor?"3":"2";
            case 8 -> "Off";
            case 11 -> "All calls";
            default -> NAMES[slot];
        };
    }

    private int current() {
        SharedPreferences p=a.prefs();
        if (p.getLong(UNTIL,Long.MAX_VALUE)<=System.currentTimeMillis())
            p.edit().putString("profile",p.getString(PREVIOUS,NAMES[0])).remove(UNTIL).remove(PREVIOUS).apply();
        return a.menus.enhancements.profile(Math.max(0,Arrays.asList(NAMES).indexOf(a.get("profile",NAMES[0]))));
    }

    String name(int slot) { return value(slot,12); }
    private String value(int slot,int row) { return a.get(key(slot,row),initial(slot,row)); }
    String standby() {
        int i=current();
        return i==0?"":value(i,12);
    }
    boolean applicationTones() { return value(current(),10).equals("On"); }
    boolean adjustingKeyTone(int key) {
        return (key==KEYCODE_DPAD_LEFT || key==KEYCODE_DPAD_RIGHT) && a.page()!=null &&
                a.page().panel instanceof Form form && form.row==7;
    }

    void keySound(boolean end) {
        int slot=current();
        int level=Integer.parseInt(value(slot,7));
        play(level,end && value(slot,8).equals("On"));
    }

    private void play(int level,boolean end) {
        if (!end && level==0) return;
        AudioManager audio=a.getSystemService(AudioManager.class);
        if (audio==null || audio.getRingerMode()!=AudioManager.RINGER_MODE_NORMAL ||
                audio.getMode()!=AudioManager.MODE_NORMAL) return;
        float volume=end?.42f:level==1?.16f:level==2?.36f:.68f;
        pool.play(end?endTone:keyTone,volume,volume,1,0,1f);
    }

    void shortcuts(java.util.Map<String,Runnable> map) {
        for (int i=0;i<NAMES.length;i++) {
            int slot=i;
            map.put(NAMES[i],()->activate(slot,0));
        }
    }

    void open() {
        a.compact("Profiles",()->{
            for (int i=0;i<NAMES.length;i++) {
                int slot=i;
                a.icon(null,value(slot,12),"",()->actions(slot));
            }
        });
        a.page().selected=current();
    }

    void tones() { a.panel(new Form(current(),true)); }

    private void actions(int slot) {
        a.compact(value(slot,12),()->{
            a.item("Activate",()->activate(slot,0));
            a.item("Personalise",()->a.panel(new Form(slot,false)));
            a.item("Timed",()->{
                ZonedDateTime now=ZonedDateTime.now();
                a.panel(new OrgTimePicker(a,"Profile expires:",now.getHour()*60+now.getMinute(),false,
                        time->activate(slot,expiry(ZonedDateTime.now(),time))));
            });
        });
    }

    static long expiry(ZonedDateTime now,int minutes) {
        ZonedDateTime target=now.withHour(minutes/60).withMinute(minutes%60).withSecond(0).withNano(0);
        if (!target.isAfter(now)) target=target.plusDays(1);
        return target.toInstant().toEpochMilli();
    }

    private void activate(int slot,long until) {
        current();
        SharedPreferences.Editor change=a.prefs().edit();
        if (until==0) change.remove(UNTIL).remove(PREVIOUS);
        else change.putLong(UNTIL,until).putString(PREVIOUS,a.get(PREVIOUS,a.get("profile",NAMES[0])));
        change.putString("profile",NAMES[slot]).apply();
        a.menus.enhancements.manual();
        a.home();
        a.note(value(slot,12)+" activated");
    }

    private final class Form extends NokiaForm {
        private final int slot;
        private final String[] fields, original;
        private int row,scroll;

        Form(int id,boolean tones) {
            super(a,tones?"Tone settings":value(id,12));
            slot=id;
            fields=new String[tones || slot==0?12:13];
            for (int i=0;i<fields.length;i++) fields[i]=value(slot,i);
            original=fields.clone();
        }

        private boolean volume(int i) { return i==2 || i==7; }
        private int top(int i) { return 35+i*71-(i>2?4:0)-(i>7?4:0); }
        private boolean changed() { return !Arrays.equals(fields,original); }
        private boolean picker() { return fields[row].equals("Open Gallery") || fields[row].equals("Tone downloads"); }

        public String inputMode() { return row==12?"Abc":""; }
        public String[] keys() {
            return new String[]{volume(row)?"":"Options",picker()?"Select":"Save",changed()?"Cancel":"Back"};
        }

        void render(Canvas c) {
            scroll=Math.max(0,Math.min(scroll,top(row)-35));
            scroll=Math.max(scroll,top(row)+(volume(row)?34:38)-(h-2));
            for (int i=0;i<fields.length;i++) {
                int y=top(i)-scroll;
                if (y+38<2 || y-26>=h-2) continue;
                boolean focus=i==row;
                ui.lcd(c,LABELS[i]+":",MenuType.DETAIL,3,y-8,222,ui.ink(),LEFT);
                fieldBackground(c,y,volume(i)?34:38,focus);
                if (i!=12) {
                    int arrow=y+(volume(i)?9:11);
                    ui.art(c,"art/30.png",6,arrow,10,15);
                    ui.art(c,"art/31.png",209,arrow,10,15);
                }
                if (volume(i)) {
                    int n=i==2?5:3, level=Integer.parseInt(fields[i]);
                    box(c,18,y+4,208,y+31,0xffa5a2bd);
                    box(c,18,y+3,208,y+29,WHITE);
                    if (level>0) box(c,21,y+6,21+186*level/n,y+26,0xff31005a);
                    for (int j=1;j<n;j++) {
                        int x=20+187*j/n;
                        box(c,x,y+6,x+1,y+26,0xff999999);
                    }
                } else ui.lcd(c,fields[i],MenuType.ROW,i==12?5:113,y+27,190,fieldColor(focus),i==12?LEFT:CENTER);
            }
            scrollbar(c,row,fields.length);
        }

        private String[] choices() {
            return switch(row) {
                case 0 -> CALL;
                case 1 -> new String[]{original[1],"Tone downloads","Open Gallery"};
                case 4,5,6 -> ALERT;
                default -> SWITCH;
            };
        }

        private void choose(String item) {
            fields[row]=item;
            if (picker()) selectTone();
        }

        private void selectTone() {
            if (fields[row].equals("Tone downloads")) {
                fields[row]=original[row];
                a.launch(new Intent("android.intent.action.VIEW_DOWNLOADS"));
                return;
            }
            fields[row]=original[row];
            List<Media.Entry> tones=media.toneFiles();
            a.compact("Tones",()->{
                for (Media.Entry tone:tones) a.item(tone.title(),()->{
                    fields[row]=tone.title();
                    a.back();
                });
                a.soft("Play",()->media.previewTone(tones.get(a.selection())),"Select");
            });
        }

        private void rename() {
            a.edit("Profile name",fields[12],InputType.TYPE_CLASS_TEXT,text->{
                String name=text.trim();
                if (name.isEmpty() || name.length()>16) { a.note("Use 1 to 16 characters"); return; }
                fields[12]=name;
                a.refresh();
            });
        }

        private void change() {
            if (row==12) { rename(); return; }
            if (row==11) {
                a.compact("Alert for",()->{
                    boolean all=fields[11].equals("All calls");
                    a.icon(all?"art/227.png":"art/228.png","All calls","",()->{
                        fields[11]=all?"None":"All calls";
                        a.refresh();
                    });
                    a.soft("Options",()->a.options(()->{
                        a.item("Mark all",()->{fields[11]="All calls";a.back();});
                        a.item("Unmark all",()->{fields[11]="None";a.back();});
                    }),"Mark");
                });
                a.markable();
                return;
            }
            String[] options=choices();
            a.compact(LABELS[row],()->{
                for (String item:options) a.item(item,()->{a.back();choose(item);});
            });
            a.page().selected=Math.max(0,Arrays.asList(options).indexOf(fields[row]));
        }

        private void adjust(int delta) {
            if (row>=11) { change(); return; }
            if (volume(row)) {
                int min=row==2?1:0,max=row==2?5:3;
                fields[row]=Integer.toString(Math.max(min,Math.min(max,Integer.parseInt(fields[row])+delta)));
                if (row==7) play(Integer.parseInt(fields[row]),false);
            } else {
                String[] options=choices();
                int at=Arrays.asList(options).indexOf(fields[row]);
                fields[row]=options[Math.floorMod(at+delta,options.length)];
            }
        }

        private void save() {
            SharedPreferences.Editor edit=a.prefs().edit();
            for (int i=0;i<fields.length;i++) {
                if (fields[i].equals("Tone downloads") || fields[i].equals("Open Gallery")) continue;
                edit.putString(Profiles.key(slot,i),fields[i]);
            }
            edit.apply();
        }

        public boolean key(int k) {
            if (exit(k)) {
                if (changed()) editor.saveQuestion(this::save);
                else a.back();
            } else if (accept(k)) {
                if (picker()) selectTone();
                else { save(); a.back(); }
            } else if (k==KEYCODE_SOFT_LEFT && !volume(row)) {
                a.options(()->{
                    a.item("Change",()->{a.back();change();});
                    a.item("Android sound settings",()->{a.back();a.launch(new Intent(Settings.ACTION_SOUND_SETTINGS));});
                });
            } else if (k==KEYCODE_DPAD_UP || k==KEYCODE_DPAD_DOWN) {
                row=Math.floorMod(row+(k==KEYCODE_DPAD_UP?-1:1),fields.length);
            } else if (k==KEYCODE_DPAD_RIGHT || k==KEYCODE_DPAD_LEFT) {
                adjust(k==KEYCODE_DPAD_RIGHT?1:-1);
            } else return false;
            return true;
        }
    }
}
