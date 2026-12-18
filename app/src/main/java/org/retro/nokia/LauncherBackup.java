package org.retro.nokia;

import android.content.SharedPreferences;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Single app-private checkpoint. Only keys the launcher owns can be restored. */
final class LauncherBackup {
    private static final String WHEN="_created", GROUPS="_groups";
    private static final AtomicBoolean busy=new AtomicBoolean();
    private final Home a;
    private final SharedPreferences store;

    LauncherBackup(Home home) {
        a=home;
        store=a.getSharedPreferences("launcher-backup",0);
    }

    static boolean setting(String key) {
        return switch(key) {
            case "mainOrder","goOrder","goSelected","theme","profile","view","netMonitor",
                 "active","date","clock","operator","wall","url","sms.language" -> true;
            default -> key.startsWith("profiles.") || key.startsWith("display.") ||
                    key.startsWith("phone.") || key.startsWith("standby.") || key.startsWith("call.") ||
                    key.startsWith("enhancements.") || key.startsWith("connectivity.") || key.startsWith("suites.");
        };
    }

    enum Group {
        SETTINGS("Settings"), CALENDAR("Calendar"), NOTES("Notes"),
        MESSAGES("Texts and drafts"), BOOKMARKS("Bookmarks");
        final String label;
        Group(String label) { this.label=label; }
        boolean contains(String key) {
            return switch(this) {
                case SETTINGS -> setting(key);
                case CALENDAR -> key.startsWith("org.day.") || key.equals("org.TASK") ||
                        key.equals("org.firstDay") || key.equals("org.week");
                case NOTES -> key.equals("org.NOTE");
                case MESSAGES -> key.equals("comms.saved") || key.equals("comms.folders") || key.equals("comms.drafts");
                case BOOKMARKS -> key.equals("bookmarks") || key.startsWith("bookmarks.");
            };
        }
    }

    private static boolean included(Set<Group> groups,String key) {
        for (Group group:groups) if (group.contains(key)) return true;
        return false;
    }

    @SuppressWarnings("unchecked")
    static void copy(SharedPreferences.Editor editor,Map<String,?> from,Set<Group> groups) {
        for (var entry:from.entrySet()) {
            String key=entry.getKey();
            if (!included(groups,key)) continue;
            Object value=entry.getValue();
            if (value instanceof String s) editor.putString(key,s);
            else if (value instanceof Integer i) editor.putInt(key,i);
            else if (value instanceof Long l) editor.putLong(key,l);
            else if (value instanceof Float f) editor.putFloat(key,f);
            else if (value instanceof Boolean b) editor.putBoolean(key,b);
            else if (value instanceof Set<?> set) editor.putStringSet(key,new HashSet<>((Set<String>)set));
            else throw new IllegalArgumentException(key);
        }
    }

    static void replace(SharedPreferences.Editor editor,Map<String,?> current,Map<String,?> from,Set<Group> groups) {
        for (String key:current.keySet()) if (included(groups,key)) editor.remove(key);
        copy(editor,from,groups);
    }

    private EnumSet<Group> saved() {
        EnumSet<Group> available=EnumSet.noneOf(Group.class);
        Set<String> names=store.getStringSet(GROUPS,Collections.emptySet());
        for (Group g:Group.values()) if (names.contains(g.name())) available.add(g);
        return available;
    }

    void open() {
        a.menu("Launcher backup",()->{
            a.layout(Ui.Layout.FOLDERS,"",null);
            boolean exists=store.contains(WHEN);
            a.icon(null,"Create backup","",()->choose(false));
            String date=exists?DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm",Locale.UK)
                    .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(store.getLong(WHEN,0))):"No backup";
            a.icon(null,"Restore backup",date,exists?()->choose(true):null);
            a.icon(null,"Delete backup","",exists?()->a.confirm("Delete the private backup?",()->write(store.edit().clear(),"Backup deleted")):null);
            a.icon(null,"Backup details","",()->a.info("Backup details",
                    "One copy inside this app. Removing the app removes the backup. Calendar includes tasks. Saved texts include folders and drafts. No Android inbox, contacts, media or wallpaper files are copied."));
        });
    }

    private void choose(boolean restore) {
        EnumSet<Group> available=restore?saved():EnumSet.allOf(Group.class);
        EnumSet<Group> selected=restore?available.clone():EnumSet.of(Group.SETTINGS);
        a.compact(restore?"Restore backup":"Create backup",()->{
            a.markable();
            for (Group g:available) a.icon(selected.contains(g)?"art/227.png":"art/228.png",g.label,"",()->{
                if (!selected.remove(g)) selected.add(g);
                a.refresh();
            });
            a.soft(selected.isEmpty()?"":"Done",selected.isEmpty()?null:()->{
                String ask=restore?"Replace selected launcher data with the backup?":
                        store.contains(WHEN)?"Replace the private backup?":"Save inside this app only?";
                a.confirm(ask,()->{
                    a.back();
                    if (restore) restore(selected); else create(selected);
                });
            },"Mark");
        });
    }

    private void create(Set<Group> selected) {
        Set<String> names=new HashSet<>();
        for (Group g:selected) names.add(g.name());
        SharedPreferences.Editor editor=store.edit().clear().putLong(WHEN,System.currentTimeMillis()).putStringSet(GROUPS,names);
        copy(editor,a.prefs().getAll(),selected);
        write(editor,"Backup created");
    }

    private void restore(Set<Group> selected) {
        if (busy.get() || !saved().containsAll(selected)) { a.note("Backup unavailable"); return; }
        SharedPreferences.Editor editor=a.prefs().edit();
        replace(editor,a.prefs().getAll(),store.getAll(),selected);
        editor.apply();
        if (selected.contains(Group.CALENDAR)) CalendarAlerts.schedule(a);
        if (selected.contains(Group.SETTINGS)) a.menus.enhancements.reset();
        a.home();
        a.note("Backup restored");
    }

    private void write(SharedPreferences.Editor editor,String message) {
        if (!busy.compareAndSet(false,true)) { a.note("Backup in progress"); return; }
        new Thread(()->{
            boolean ok=false;
            try { ok=editor.commit(); }
            catch (RuntimeException failed) { ok=false; }
            finally {
                busy.set(false);
                String result=ok?message:"Could not save backup";
                a.runOnUiThread(()->{
                    if (!a.isDestroyed()) { a.refreshMenu("Launcher backup"); a.note(result); }
                });
            }
        },"Launcher backup").start();
    }
}
