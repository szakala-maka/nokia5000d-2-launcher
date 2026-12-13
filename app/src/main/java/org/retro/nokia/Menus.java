package org.retro.nokia;

import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import android.text.InputType;
import java.io.IOException;
import java.util.*;

final class Menus {
    final Comms comms;
    final Media media;
    final Organiser org;
    private final Home a;
    private final LinkedHashMap<String,Runnable> shortcuts=new LinkedHashMap<>();
    private final LinkedHashMap<String,Runnable> actions=new LinkedHashMap<>();
    private static final String[] THEMES={"Blue Impressions","Green Impressions","Purple Impressions",
        "Electro equalizer","Tinted rhythm","White impressions","Equalizer","Lights","Neon Grid"};
    private static final int[] GRID={732,736,722,742,724,728,734,730,740};
    private static final String[] SINGLE={"MESSAGING","PHONEBOOK","CALLS","SETTINGS","GALLERY",
        "MEDIA","ORGANIZER","APPLICATIONS","SERVICE"};

    Menus(Home home) {
        a=home;
        comms=new Comms(a); media=new Media(a); org=new Organiser(a);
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
        shortcuts.put("Inbox",comms::inbox);
        shortcuts.put("Camera",media::camera);
        shortcuts.put("Radio",media::radio);
        shortcuts.put("Bluetooth",()->system(Settings.ACTION_BLUETOOTH_SETTINGS));
        shortcuts.put("Gallery",media::gallery);
        shortcuts.put("Create message",comms::compose);
        shortcuts.put("Create e-mail",()->a.launch(new Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:"))));
        shortcuts.put("Voice recorder",media::recorder);
        shortcuts.put("Music player",media::player);
    }

    void close() { org.close(); media.close(); comms.close(); }
    void main() {
        a.menu("Menu",()->{
            a.page().main=true;
            int i=0;
            for (Map.Entry<String,Runnable> e:actions.entrySet()) {
                String image=a.get("view","").equals("Single")?"single/"+SINGLE[i]+".png":path(GRID[i]);
                a.icon(image,e.getKey(),"",e.getValue());
                i++;
            }
            a.soft("Options",this::options,"Select");
        });
        a.page().selected=4;
    }
    void shortcut(int index) {
        Runnable[] keys={org::calendar,comms::compose,media::player,media::camera,this::apps};
        keys[index].run();
    }
    private void options() {
        a.menu("Options",()->{
            a.item("Main menu view",this::views);
            a.item("Go to",this::goTo);
            a.item("Android apps",this::apps);
            a.item("Default home app",()->system(Settings.ACTION_HOME_SETTINGS));
        });
    }
    private void views() { choose("Main menu view","view","Grid with labels","Grid","List","Single"); }
    void goTo() {
        a.menu("Go to",()->{
            shortcuts.forEach(a::item);
            a.item("Enter number",()->comms.dial(""));
            a.item("Android apps",this::apps);
            a.soft("Apps",this::apps,"Select");
        });
    }

    void apps() { appList(""); }
    private void appList(String search) {
        PackageManager pm=a.getPackageManager();
        a.menu("Android apps",()->{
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
        a.menu("Applications",()->{
            a.icon(path(250),"Games",folderSize("jme"),()->openFolder("Games",this::games));
            a.icon(path(250),"Collection",folderSize("icons"),()->openFolder("Collection",this::collection));
            a.soft("Options",()->a.menu("Options",()->{
                a.item("Android apps",this::apps);
                a.item("Downloads",()->system("android.intent.action.VIEW_DOWNLOADS"));
            }),"Open");
        });
    }
    private String folderSize(String dir) {
        int bytes=0;
        try {
            for (String file:a.getAssets().list(dir)) {
                if (dir.equals("icons") && !file.matches("(Converter|Download!|Opera Mini|Calculator)[.]png")) continue;
                String path=dir+"/"+file+(dir.equals("jme")?"/suite.jar":"");
                try (java.io.InputStream in=a.getAssets().open(path)) { bytes+=in.available(); }
            }
        } catch (IOException e) { return ""; }
        return Math.round(bytes/1024f)+" kB";
    }
    private void openFolder(String title,Runnable open) {
        Home.Page parent=a.page();
        open.run();
        a.screen.opening(parent,title);
    }
    private void games() {
        a.menu("Games",()->{
            game("Backgammon II","gammon");
            game("City Bloxx","bloxx");
            game("Snake III","snake");
        });
    }
    private void game(String title,String id) {
        midlet(title,()->a.launch(new Intent(a,org.retro.nokia.jme.JmeActivity.class).putExtra("app",id)));
    }
    private void collection() {
        a.menu("Collection",()->{
            midlet("Converter",()->new Converter(a).open());
            midlet("Download!",()->a.launch(new Intent(Intent.ACTION_VIEW,Uri.parse("market://apps"))));
            midlet("Opera Mini",this::web);
            midlet("Calculator",org::calculator);
            a.item("Android apps",this::apps);
        });
    }
    private void midlet(String name,Runnable action) { a.icon("icons/"+name+".png",name,"",action); }
    private void web() {
        a.menu("Web",()->{
            a.item("Home",a.get("url","www.nokia.com"),()->browse(a.get("url","www.nokia.com")));
            a.item("Go to address",()->a.edit("Go to address","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI,this::browse));
            a.item("Bookmarks",this::bookmarks);
            a.item("Settings",()->a.edit("Home page",a.get("url","www.nokia.com"),1,u->a.save("url",u.trim())));
        });
    }
    private void bookmarks() {
        a.menu("Bookmarks",()->{
            Set<String> saved=a.prefs().getStringSet("bookmarks",Collections.emptySet());
            for (String url:new TreeSet<>(saved)) a.item(url,()->browse(url));
            a.item("Add bookmark",()->a.edit("Address","",1,s->{
                Set<String> copy=new HashSet<>(saved);
                if (!s.trim().isEmpty()) copy.add(s.trim());
                a.prefs().edit().putStringSet("bookmarks",copy).apply(); a.refresh();
            }));
            if (!saved.isEmpty()) a.soft("Delete",()->{
                int i=a.page().selected;
                if (i>=saved.size()) return;
                String url=a.page().rows.get(i).label;
                a.confirm("Delete bookmark?",()->{
                    Set<String> copy=new HashSet<>(saved); copy.remove(url);
                    a.prefs().edit().putStringSet("bookmarks",copy).apply(); a.refresh();
                });
            },"Open");
        });
    }
    private void browse(String s) {
        String url=s.trim();
        if (!url.contains("://")) url="https://"+url;
        Uri uri=Uri.parse(url);
        if (!("http".equals(uri.getScheme())||"https".equals(uri.getScheme())) || uri.getHost()==null || uri.getHost().isEmpty()) {
            a.note("Invalid address"); return;
        }
        a.launch(new Intent(Intent.ACTION_VIEW,uri));
    }

    private void system(String action) { a.launch(new Intent(action)); }
    private void settings() {
        a.menu("Settings",()->{
            a.item("Profiles",a.get("profile","General"),this::profiles);
            a.item("Themes",a.get("theme",THEMES[0]),this::themes);
            a.item("Tones",()->system(Settings.ACTION_SOUND_SETTINGS));
            a.item("Display",this::display);
            a.item("Date and time",()->system(Settings.ACTION_DATE_SETTINGS));
            a.item("My shortcuts",this::goTo);
            a.item("Connectivity",this::connectivity);
            a.item("Call",()->system("android.telecom.action.SHOW_CALL_SETTINGS"));
            a.item("Phone",()->system(Settings.ACTION_SETTINGS));
            a.item("Security",()->system(Settings.ACTION_SECURITY_SETTINGS));
            a.item("Default home app",()->system(Settings.ACTION_HOME_SETTINGS));
            a.item("Android apps",this::apps);
            a.item("Phone details",()->a.info("Nokia 5000d-2","V 03.50 EJ\n11-04-08\nRM-362\n\nNative Android launcher with additional V 05.45 themes and media"));
        });
    }
    private void profiles() {
        a.menu("Profiles",()->{
            for (String name:new String[]{"General","Silent","Meeting","Outdoor","My style 1","My style 2"}) {
                a.icon(null,name,"",()->a.menu(name,()->{
                    a.item("Activate",()->{ a.save("profile",name); a.home(); a.note(name+" activated"); });
                    a.item("Personalise",()->system(Settings.ACTION_SOUND_SETTINGS));
                }));
            }
        });
    }
    private void connectivity() {
        a.menu("Connectivity",()->{
            a.item("Bluetooth",()->system(Settings.ACTION_BLUETOOTH_SETTINGS));
            a.item("Packet data",()->system(Settings.ACTION_DATA_ROAMING_SETTINGS));
            a.item("Wi-Fi",()->system(Settings.ACTION_WIFI_SETTINGS));
            a.item("Data transfer",()->system(Settings.ACTION_SYNC_SETTINGS));
        });
    }
    private void display() {
        a.menu("Display",()->{
            a.item("Wallpaper",this::wallpapers);
            a.item("Active standby",a.get("active","Off"),()->choose("Active standby","active","Off","On"));
            a.item("Screen saver","Preview",a.screen::preview);
            a.item("Show date",a.get("date","On"),()->choose("Show date","date","On","Off"));
            a.item("Clock format",a.get("clock","24 h"),()->choose("Clock format","clock","24 h","12 h"));
            a.item("Operator name",()->a.edit("Operator name",a.get("operator",""),1,s->a.save("operator",s.isEmpty()?null:s)));
            a.item("Main menu view",this::views);
            a.item("Brightness",()->system(Settings.ACTION_DISPLAY_SETTINGS));
        });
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
            case "Phone","Phone details" -> 316; case "Names","Contacts","Add new" -> 317;
            case "Profiles" -> 319; case "Radio" -> 320; case "Security" -> 321; case "Settings" -> 323;
            case "My shortcuts","Go to" -> 324; case "Notes","Templates" -> 326; case "Sent items" -> 327;
            case "Stopwatch" -> 331; case "Themes" -> 333; case "To-do list" -> 334; case "Tones" -> 335;
            case "Voice recorder","Recordings" -> 337; case "Collection","Games" -> 340;
            case "Graphics","Wallpaper" -> 341; case "Images" -> 342; case "Music files" -> 344;
            case "Video clips" -> 345; case "Screen saver" -> 409; case "Bluetooth" -> 411;
            case "Gallery" -> 413; case "Android apps" -> 414; case "General" -> 420;
            case "Silent" -> 421; case "Meeting" -> 422; case "Outdoor" -> 423;
            case "Active standby" -> 429; case "All calls" -> 432; case "Drafts" -> 437;
            case "Video" -> 468; case "My files","Downloads" -> 250; default -> 0;
        };
        return n==0?null:path(n);
    }
}
