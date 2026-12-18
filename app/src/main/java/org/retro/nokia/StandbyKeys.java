package org.retro.nokia;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static android.view.KeyEvent.*;

/** RM-362 EJ, Settings > My shortcuts. A direction can be empty, a softkey cannot. */
final class StandbyKeys {
    private static final String[] LABELS={"Left selection key","Right selection key",
            "Navigation key up","Navigation key down","Navigation key left","Navigation key right"};
    private static final String[] DEFAULTS={"Go to","Names","Camera","Names","Create message","Calendar"};
    private static final String[] IDS={"left","right","up","down","west","east"};
    private static final int[] ARROWS={362,363,365,364};
    private final Home a;
    private final Map<String,Runnable> functions;

    StandbyKeys(Home a,Map<String,Runnable> functions) {
        this.a=a;
        this.functions=functions;
    }

    static List<String> choices(boolean direction) {
        ArrayList<String> items=new ArrayList<>(Arrays.asList(
            "Add new","Alarm clock","Application list","Applications","Auto-keyguard","Backup",
            "Bluetooth menu","Bookmarks","BT temp. visible","Calculator","Calendar","Call divert",
            "Call log","Camera","Change outgoing","Countd. timer","Create e-mail","Create message",
            "Data transfer","Gallery","General","Go to","Home","IM","Last web addr.","Lock keypad",
            "Make a to-do","Meeting","Message inbox","Msg. recipients","Music player","My style 1",
            "My style 2","Names","New audio msg.","Outdoor","Phone switch","Profiles","Radio",
            "Screen saver","Security level","Set the time","Silent","Station list","Stopwatch",
            "To-do list","Video recorder","View notes","Voice mailbox","Voice recorder","Volume","Wallpaper"));
        if (direction) {
            items.remove("Go to");
            items.add(0,"(empty)");
        }
        return items;
    }

    static int slot(int code) {
        return switch(code) {
            case KEYCODE_SOFT_LEFT -> 0;
            case KEYCODE_BACK,KEYCODE_SOFT_RIGHT -> 1;
            case KEYCODE_DPAD_UP -> 2;
            case KEYCODE_DPAD_DOWN -> 3;
            case KEYCODE_DPAD_LEFT -> 4;
            case KEYCODE_DPAD_RIGHT -> 5;
            default -> -1;
        };
    }

    String function(int index) {
        return a.get("standby."+IDS[index],DEFAULTS[index]);
    }

    String label(int index) {
        return switch(function(index)) {
            case "Application list" -> "Apps.";
            case "Create message" -> "Message";
            case "Message inbox" -> "Inbox";
            case "Voice recorder" -> "Recorder";
            case "Lock keypad" -> "Lock";
            default -> function(index);
        };
    }

    String icon(int index) {
        String name=function(index);
        return switch(name) {
            case "(empty)" -> null;
            case "Application list" -> "art/414.png";
            case "Call log" -> "art/432.png";
            case "Countd. timer" -> "art/294.png";
            case "Video recorder" -> "art/468.png";
            case "Voice mailbox" -> "art/336.png";
            case "View notes" -> "art/264.png";
            case "Make a to-do" -> "art/334.png";
            case "Bookmarks" -> "art/268.png";
            case "Bluetooth menu","BT temp. visible" -> "art/411.png";
            case "Station list" -> "art/320.png";
            case "Wallpaper" -> "art/341.png";
            case "Volume" -> "art/335.png";
            case "Lock keypad","Auto-keyguard" -> "art/641.png";
            default -> Menus.art(name)==null?"art/323.png":Menus.art(name);
        };
    }

    void press(int code) {
        String name=function(slot(code));
        if (name.equals("(empty)")) return;
        Runnable action=functions.get(name);
        if (action!=null) action.run();
        else a.note("Function unavailable");
    }

    void open() {
        a.menu("Shortcuts",()->{
            a.layout(Ui.Layout.FOLDERS,"",null);
            a.icon(null,LABELS[0],function(0),()->choose(0));
            a.icon(null,LABELS[1],function(1),()->choose(1));
            a.icon(null,"Navigation key","",this::navigation);
        });
    }

    private void navigation() {
        a.compact("Navigation key",()->{
            for (int i=0;i<4;i++) {
                int slot=i+2;
                a.icon("art/"+ARROWS[i]+".png",function(slot),"",()->choose(slot));
            }
            a.soft("",null,"Change");
        });
    }

    private void choose(int index) {
        List<String> names=choices(index>=2);
        a.compact(LABELS[index],()->{
            for (String name:names) a.icon(null,name,"",()->{
                a.prefs().edit().putString("standby."+IDS[index],name).apply();
                a.back();
                a.note(index<2?"Selection key set":name.equals("(empty)")?
                        "Function removed":"Function assigned");
            });
        });
        a.page().selected=Math.max(0,names.indexOf(function(index)));
    }
}
