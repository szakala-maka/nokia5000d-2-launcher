package org.retro.nokia;

import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.*;
import static org.retro.nokia.LauncherBackup.Group.*;

/** No Android data. Record writes into maps using the SharedPreferences.Editor interface. */
public final class BackupChecks {
    static SharedPreferences.Editor edit(Map<String,Object> out) {
        return (SharedPreferences.Editor)Proxy.newProxyInstance(BackupChecks.class.getClassLoader(),
                new Class<?>[]{SharedPreferences.Editor.class},(p,m,a)->{
                    if (m.getName().equals("remove")) out.remove(a[0]);
                    else if (m.getName().startsWith("put")) out.put((String)a[0],a[1]);
                    else throw new AssertionError(m);
                    return p;
                });
    }

    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        Set<String> selected=new HashSet<>(List.of("Gallery","Camera"));
        Map<String,Object> values=new HashMap<>();
        values.put("goSelected",selected);
        values.put("enhancements.charger.profile","Meeting");
        values.put("connectivity.active",3);
        values.put("profiles.until",1000000L);
        values.put("phone.delay",5);
        values.put("display.colour",26);
        values.put("org.NOTE","A");
        values.put("org.TASK","B");
        values.put("org.day.2008-05-01","C");
        values.put("org.week",true);
        values.put("comms.drafts","D");
        values.put("bookmarks.folder.local","E");
        for (String excluded:List.of("comms.speed.2","org.watch","startupBoot","media.documents","comms.recipients")) {
            for (LauncherBackup.Group group:values()) check(!group.contains(excluded));
            values.put(excluded,"ignore");
        }
        Map<String,Object> snapshot=new HashMap<>();
        LauncherBackup.copy(edit(snapshot),values,EnumSet.of(SETTINGS,CALENDAR,BOOKMARKS));
        check(snapshot.size()==10 && snapshot.get("org.week").equals(true));
        selected.clear();
        check(snapshot.get("goSelected").equals(Set.of("Gallery","Camera")));
        Map<String,Object> live=new HashMap<>(Map.of("theme","Other","org.NOTE","Later","org.TASK","Later","org.day.2008-05-02","New","media.documents","Retain"));
        LauncherBackup.replace(edit(live),new HashMap<>(live),snapshot,EnumSet.of(SETTINGS));
        check(!live.containsKey("theme") && live.get("org.TASK").equals("Later") && live.get("profiles.until").equals(1000000L));
        LauncherBackup.replace(edit(live),new HashMap<>(live),snapshot,EnumSet.of(CALENDAR));
        check(live.get("org.TASK").equals("B") && live.get("org.day.2008-05-01").equals("C"));
        check(!live.containsKey("org.day.2008-05-02") && live.get("org.NOTE").equals("Later"));
        check(live.get("media.documents").equals("Retain") && !live.containsKey("bookmarks.folder.local"));
        check(MESSAGES.contains("comms.saved") && MESSAGES.contains("comms.folders"));
        System.out.println("Backup selection, exclusions, typed values and scoped replace passed");
    }
}
