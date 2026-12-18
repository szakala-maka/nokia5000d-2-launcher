package org.retro.nokia;

import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import java.io.IOException;
import java.util.*;

final class Menus {
    final Comms comms;
    final Media media;
    final Organiser org;
    final Profiles profiles;
    final StandbyKeys standby;
    final PhoneSettings phone;
    private final Home a;
    private final LinkedHashMap<String,Runnable> shortcuts=new LinkedHashMap<>();
    private final LinkedHashMap<String,Runnable> actions=new LinkedHashMap<>();
    private static final String[] THEMES={"Blue Impressions","Green Impressions","Purple Impressions",
        "Electro equalizer","Tinted rhythm","White impressions","Equalizer","Lights","Neon Grid"};
    private static final int[] GRID={732,736,722,742,724,728,734,730,740};
    private static final int[] LIST={426,317,432,323,413,435,434,414,354};
    private final MenuEditor editor;

    Menus(Home home) {
        a=home;
        comms=new Comms(a); media=new Media(a,()->a.page().selected,this::themes); org=new Organiser(a);
        editor=new MenuEditor(a);
        profiles=new Profiles(a,media,editor);
        actions.put("Messaging",comms::messaging);
        actions.put("Contacts",comms::contacts);
        actions.put("Log",comms::log);
        actions.put("Settings",this::settings);
        actions.put("Gallery",media::gallery);
        actions.put("Media",media::media);
        actions.put("Organiser",org::open);
        actions.put("Applications",this::applications);
        actions.put("Web",this::web);
        shortcuts.put("Alarm clock",org::alarm);
        shortcuts.put("Message inbox",comms::inbox);
        shortcuts.put("Camera",media::camera);
        shortcuts.put("Radio",media::radio);
        shortcuts.put("Bluetooth menu",()->system(Settings.ACTION_BLUETOOTH_SETTINGS));
        shortcuts.put("Gallery",media::gallery);
        shortcuts.put("Create message",comms::compose);
        shortcuts.put("Create e-mail",()->a.launch(new Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:"))));
        shortcuts.put("Voice recorder",media::recorder);
        shortcuts.put("Music player",media::player);
        shortcuts.put("Add new",()->comms.saveContact(""));
        shortcuts.put("Application list",this::apps);
        shortcuts.put("Applications",this::applications);
        shortcuts.put("Calculator",org::calculator);
        shortcuts.put("Calendar",org::calendar);
        shortcuts.put("Contacts",comms::contacts);
        shortcuts.put("Enter number",()->comms.dial(""));
        shortcuts.put("Games",this::games);
        shortcuts.put("Log",comms::log);
        shortcuts.put("Messaging",comms::messaging);
        shortcuts.put("Profiles",this::profiles);
        shortcuts.put("Settings",this::settings);
        shortcuts.put("Themes",this::themes);
        shortcuts.put("Web",this::web);
        phone=new PhoneSettings(a);
        standby=new StandbyKeys(a,functions());
    }

    private Map<String,Runnable> functions() {
        Map<String,Runnable> map=new LinkedHashMap<>(shortcuts);
        WebMenu web=new WebMenu(a,this::browse);
        map.put("Auto-keyguard",phone::automatic);
        map.put("Backup",()->system("android.settings.BACKUP_SETTINGS"));
        map.put("Bookmarks",web::bookmarks);
        map.put("BT temp. visible",()->a.launch(new Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)));
        map.put("Call divert",()->new CallSettings(a).network());
        map.put("Call log",comms::log);
        map.put("Change outgoing",()->system(android.telecom.TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS));
        map.put("Countd. timer",org::countdown);
        map.put("Data transfer",()->system(Settings.ACTION_SYNC_SETTINGS));
        map.put("Go to",this::goTo);
        map.put("Home",web::homepage);
        map.put("IM",comms::instantMessages);
        map.put("Last web addr.",web::last);
        map.put("Lock keypad",()->a.guard.lock());
        map.put("Make a to-do",org::newTask);
        map.put("Msg. recipients",comms::recipients);
        map.put("Names",comms::names);
        map.put("New audio msg.",media::recorder);
        map.put("Phone switch",()->system(Settings.ACTION_SYNC_SETTINGS));
        map.put("Screen saver",new DisplaySettings(a)::saver);
        map.put("Security level",()->system(Settings.ACTION_SECURITY_SETTINGS));
        map.put("Set the time",()->system(Settings.ACTION_DATE_SETTINGS));
        map.put("Station list",media::stations);
        map.put("Stopwatch",org::stopwatch);
        map.put("To-do list",org::tasks);
        map.put("Video recorder",()->media.capture(true));
        map.put("View notes",org::notes);
        map.put("Voice mailbox",comms::voiceMessages);
        map.put("Volume",()->system(Settings.ACTION_SOUND_SETTINGS));
        map.put("Wallpaper",this::wallpapers);
        profiles.shortcuts(map);
        return map;
    }

    void close() { org.close(); media.close(); comms.close(); profiles.close(); }
    void main() {
        a.menu("Menu",()->{
            a.page().main=true;
            List<String> original=new ArrayList<>(actions.keySet());
            if (a.get("netMonitor","Off").equals("On")) original.add("Net monitor");
            for (String name:editor.order("mainOrder",original)) {
                int i=original.indexOf(name);
                if (i==GRID.length) a.icon(path(316),name,"",this::network);
                else a.icon(path((a.get("view","").equals("List")?LIST:GRID)[i]),name,"",actions.get(name));
            }
            a.soft("Options",this::options,"Select");
        });
        a.page().selected=4;
        Home.Page main=a.page();
        main.number="...";
        a.screen.postDelayed(()->{ if ("...".equals(main.number)) { main.number=null; a.screen.invalidate(); } },650);
    }
    void shortcut(int index) {
        Runnable[] keys={org::calendar,comms::compose,media::player,media::camera,this::apps};
        keys[index].run();
    }
    private void options() {
        editor.options("Main menu view",this::views,"Organise",()->editor.organise("mainOrder"));
    }
    private void views() {
        List<String> choices=Arrays.asList("List","Grid","Grid with labels");
        a.menu("Main menu view",()->{
            a.page().compact=true;
            for (String name:choices) a.item(name,()->{a.save("view",name);a.back();});
        });
        int index=choices.indexOf(a.get("view","Grid with labels"));
        a.page().selected=index<0?2:index;
    }
    void goTo() {
        a.menu("Go to",()->{
            for (String label:editor.shortcuts(shortcuts.keySet())) {
                String icon=switch(label) {
                    case "Create message" -> path(415);
                    case "Create e-mail" -> path(553);
                    case "Application list" -> path(414);
                    default -> art(label);
                };
                a.icon(icon,label,"",shortcuts.get(label));
            }
            a.page().right="Exit";
            a.soft("Options",()->editor.options("Select options",()->editor.mark(shortcuts.keySet()),
                    "Organise",()->editor.organise("goOrder")),"Select");
        });
    }

    void apps() { appList(""); }
    private void appList(String search) {
        PackageManager pm=a.getPackageManager();
        a.menu("Android Apps",()->{
            List<ResolveInfo> apps=new ArrayList<>(pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER),0));
            apps.sort(new ResolveInfo.DisplayNameComparator(pm));
            for (ResolveInfo r:apps) {
                ActivityInfo info=r.activityInfo;
                if (a.getPackageName().equals(info.packageName) || !info.exported) continue;
                String name=r.loadLabel(pm).toString();
                if (!name.toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))) continue;
                ComponentName cn=new ComponentName(info.packageName,info.name);
                a.icon("app:"+cn.flattenToString(),name,"",()->a.launch(Intent.makeMainActivity(cn)));
            }
            if (a.page().rows.isEmpty()) a.item("No matches",a::back);
            a.soft("Search",()->a.edit("Find application",search,1,s->{a.back();appList(s.trim());}),"Open");
        });
    }

    private void applications() {
        // Original installed suite sizes shown by RM-362 EJ, including suite data.
        a.menu("Applications",()->{
            a.icon(path(250),"Games","685 kB",()->openFolder("Games",this::games));
            a.icon(path(250),"Collection","677 kB",()->openFolder("Collection",this::collection));
            a.icon(path(250),"Android Apps","",()->openFolder("Android Apps",this::apps));
            a.soft("Options",()->a.menu("Options",()->{
                a.item("Android Apps",this::apps);
                a.item("Downloads",()->system("android.intent.action.VIEW_DOWNLOADS"));
            }),"Open");
        });
    }
    private void openFolder(String title,Runnable open) {
        Home.Page parent=a.page();
        open.run();
        a.screen.opening(parent,title);
    }
    private void games() {
        a.menu("Games",()->{
            suiteOptions();
            game("Backgammon II","gammon","265 kB");
            game("City Bloxx","bloxx","177 kB");
            game("Snake III","snake","244 kB");
        });
    }
    private void game(String title,String id,String size) {
        a.icon("icons/"+title+".png",title,size,()->play(id));
    }
    private void play(String id) {
        a.launch(new Intent(a,org.retro.nokia.jme.JmeActivity.class).putExtra("app",id)
                .putExtra("tones",profiles.applicationTones()));
    }
    private void openSuite(String name) {
        Home.Page parent=a.page();
        switch(name) {
            case "Backgammon II" -> play("gammon");
            case "City Bloxx" -> play("bloxx");
            case "Snake III" -> play("snake");
            case "Calculator" -> org.calculator();
            case "Converter" -> new Converter(a).open();
            case "Opera Mini" -> new OperaMini(a,this::browse).open();
            case "Download!" -> new DownloadApp(a,()->system("android.intent.action.VIEW_DOWNLOADS"),
                    ()->a.launch(new Intent(Intent.ACTION_VIEW,Uri.parse("market://apps"))),this::openSuite).open();
            default -> a.note("Application not available");
        }
        if (parent!=null && parent.title.equals("Collection") && a.page()!=parent)
            a.screen.opening(parent,name);
    }
    private void suiteOptions() {
        a.icon(path(268),"Nokia.com","",()->browse("www.nokia.com"));
        a.soft("Options",()->{
            Home.Row row=a.page().rows.get(a.page().selected);
            editor.options("Open",row.action,"Details",()->a.info(row.label,
                    row.detail.isEmpty()?"www.nokia.com":"01-01-07\n"+row.detail));
        },"Select");
    }
    private void collection() {
        a.menu("Collection",()->{
            suiteOptions();
            for (String name:new String[]{"Converter","Download!","Opera Mini"}) {
                String size=switch(name) {
                    case "Converter" -> "87.0 kB";
                    case "Download!" -> "387 kB";
                    default -> "203 kB";
                };
                a.icon("icons/"+name+".png",name,size,()->openSuite(name));
            }
        });
    }
    private void web() { new WebMenu(a,this::browse).open(); }

    private void browse(String s) {
        String url=WebAddress.normalize(s);
        if (url==null) { a.note("Invalid address"); return; }
        a.launch(new Intent(Intent.ACTION_VIEW,Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));
    }

    private void system(String action) { a.launch(new Intent(action)); }
    private void settings() {
        a.menu("Settings",()->{
            a.item("Profiles",this::profiles);
            a.item("Themes",a.get("theme",THEMES[0])+".nth",()->a.compact("Themes",()->{
                a.item("Select theme",this::themes);
                a.item("Theme downloads",()->system("android.intent.action.VIEW_DOWNLOADS"));
            }));
            a.item("Tones",profiles::tones);
            a.item("Display",this::display);
            a.item("Date and time",()->new DisplaySettings(a).dateTime());
            a.item("My shortcuts",standby::open);
            a.icon(path(616),"Sync and backup","",()->a.menu("Sync and backup",()->{
                a.item("Synchronise all",()->system(Settings.ACTION_SYNC_SETTINGS));
                a.item("Backup",()->system("android.settings.BACKUP_SETTINGS"));
            }));
            a.item("Connectivity",this::connectivity);
            a.item("Call",()->new CallSettings(a).open());
            a.item("Phone",this::phone);
            a.icon(path(301),"Enhancements","",()->system(Settings.ACTION_SOUND_SETTINGS));
            a.icon(path(323),"Configuration","",()->system(Settings.ACTION_WIRELESS_SETTINGS));
            a.item("Security",()->system(Settings.ACTION_SECURITY_SETTINGS));
            a.icon(path(302),"Rest. factory sett.","",()->a.confirm("Reset launcher settings?",this::resetSettings));
        });
    }
    private void resetSettings() {
        SharedPreferences.Editor change=a.prefs().edit();
        for (String key:new String[]{"mainOrder","goOrder","goSelected","theme","profile","view","netMonitor",
                "active","date","clock","operator","wall","url"}) change.remove(key);
        for (String key:a.prefs().getAll().keySet()) if (key.startsWith("profiles.") || key.startsWith("display.") ||
                key.startsWith("phone.") || key.startsWith("standby.") || key.startsWith("call.")) change.remove(key);
        change.apply();
        a.home(); a.note("Settings restored");
    }
    private void network() {
        android.telephony.TelephonyManager tm=a.getSystemService(android.telephony.TelephonyManager.class);
        String operator=tm==null?"":tm.getNetworkOperatorName();
        a.info("Net monitor",(operator.isEmpty()?"No service":operator)+"\n"+
                (tm==null?"":tm.getNetworkOperator())+"\nMobile data\n"+
                android.text.format.Formatter.formatFileSize(a,Math.max(0,android.net.TrafficStats.getMobileRxBytes()))+
                " received\n"+android.text.format.Formatter.formatFileSize(a,Math.max(0,android.net.TrafficStats.getMobileTxBytes()))+
                " sent since boot");
    }
    private void phone() {
        a.menu("Phone settings",()->{
            phone.rows();
            a.item("Net monitor",a.get("netMonitor","Off"),()->choose("Net monitor","netMonitor","Off","On"));
            a.item("Android settings",()->system(Settings.ACTION_SETTINGS));
            a.item("Default home app",()->system(Settings.ACTION_HOME_SETTINGS));
            a.item("Default phone app",()->HandsetRoles.settings(a,true));
            a.item("Default SMS app",()->HandsetRoles.settings(a,false));
            a.item("Android Apps",this::apps);
            a.item("Phone details",()->a.info("Nokia 5000d-2","V 03.50 EJ\n11-04-08\nRM-362\n\nNative Android launcher with additional V 05.45 themes and media"));
        });
    }
    private void profiles() { profiles.open(); }
    private void connectivity() {
        a.menu("Connectivity",()->{
            a.item("Bluetooth",()->system(Settings.ACTION_BLUETOOTH_SETTINGS));
            a.item("Packet data",()->system(Settings.ACTION_DATA_ROAMING_SETTINGS));
            a.item("Wi-Fi",()->system(Settings.ACTION_WIFI_SETTINGS));
            a.item("Data transfer",()->system(Settings.ACTION_SYNC_SETTINGS));
        });
    }
    private void display() {
        new DisplaySettings(a).open(this::wallpapers,()->a.compact("Options",()->{
            a.item("Active standby",()->choose("Active standby","active","Off","On"));
            a.item("Operator name",()->a.edit("Operator name",a.get("operator",""),1,s->a.save("operator",s.isEmpty()?null:s)));
            a.item("Main menu view",this::views);
            a.item("Brightness",()->system(Settings.ACTION_DISPLAY_SETTINGS));
        }));
    }
    private void choose(String title,String key,String... choices) {
        a.menu(title,()->{
            for (String s:choices) a.item(s,a.get(key,choices[0]).equals(s)?"Selected":"",()->{
                a.save(key,s); a.back();
            });
        });
    }
    private void themes() {
        a.menu("Themes",()->{
            for (String s:THEMES) a.icon("themes/"+s+"/wall.png",s,a.get("theme",THEMES[0]).equals(s)?"Active":"",()->{
                a.prefs().edit().remove("wall").putString("theme",s).apply();
                a.back(); a.note("Theme applied");
            });
            a.soft("Preview",()->{
                String theme=THEMES[a.page().selected];
                a.panel(new ThemePreview(a,theme));
            },"Apply");
        });
    }
    private void wallpapers() {
        a.menu("Wallpaper",()->{
            a.item("Theme default",()->{a.save("wall","themes/"+a.get("theme",THEMES[0])+"/wall.png");a.back();});
            a.item("Dots on black",()->{a.save("wall","dots");a.back();});
            a.item("Open Gallery",media::gallery);
            a.item("Choose image",()->a.pick("image/*",a::wallpaper));
            try {
                for (String file:a.getAssets().list("pictures")) if (file.endsWith(".jpg"))
                    a.icon("pictures/"+file,file.replace(".jpg",""),"",()->{
                        a.save("wall","pictures/"+file); a.back(); a.note("Wallpaper set");
                    });
            } catch (IOException e) { a.note("Cannot load pictures"); }
        });
    }
    private static String path(int id) { return "art/"+id+".png"; }
    static String art(String label) {
        int n=switch(label) {
            case "Alarm clock" -> 283; case "Calculator" -> 284; case "Calendar" -> 285;
            case "Call" -> 286; case "Dialled numbers" -> 288; case "Missed calls" -> 290;
            case "Received calls" -> 291; case "Camera" -> 292; case "Connectivity" -> 293;
            case "Countdown timer" -> 294; case "Create message" -> 295; case "Date and time" -> 296;
            case "Display","Brightness" -> 299; case "Create e-mail" -> 300; case "Go to address" -> 303;
            case "Home","Default home app" -> 306; case "Inbox" -> 308; case "Music player" -> 312;
            case "Phone","Phone details" -> 316; case "Names","Contacts" -> 317; case "Add new" -> 624;
            case "Message inbox" -> 308; case "Bluetooth menu" -> 411; case "Applications" -> 414;
            case "Log" -> 432; case "Messaging" -> 426; case "Web" -> 354;
            case "Profiles" -> 319; case "Radio" -> 320; case "Security" -> 321; case "Settings" -> 323;
            case "My shortcuts","Go to" -> 324; case "Notes" -> 264; case "Templates" -> 326; case "Sent items" -> 327;
            case "Stopwatch" -> 331; case "Themes" -> 333; case "To-do list" -> 334; case "Tones" -> 335;
            case "Voice recorder","Recordings" -> 337; case "Collection","Games" -> 340;
            case "Graphics","Wallpaper" -> 341; case "Images" -> 342; case "Music files" -> 344;
            case "Video clips" -> 345; case "Screen saver" -> 409; case "Bluetooth" -> 411;
            case "Gallery" -> 413; case "Android Apps" -> 414; case "General" -> 420;
            case "Silent" -> 421; case "Meeting" -> 422; case "Outdoor" -> 423;
            case "Active standby" -> 429; case "All calls" -> 432; case "Drafts" -> 437;
            case "Video" -> 468; case "My files","Downloads" -> 250; default -> 0;
        };
        return n==0?null:path(n);
    }
}
