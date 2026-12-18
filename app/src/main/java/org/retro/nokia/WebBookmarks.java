package org.retro.nokia;

import android.content.Intent;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import static android.text.InputType.TYPE_CLASS_TEXT;

/** Keep the existing set of addresses intact. Only filed bookmarks need a folder preference. */
final class WebBookmarks {
    private static final String SAVED="bookmarks", FOLDERS="bookmarks.folders", FOLDER="bookmarks.folder.";
    private final Home a;
    private final Consumer<String> visit;

    WebBookmarks(Home home,Consumer<String> visit) {
        a=home;
        this.visit=visit;
    }

    private Set<String> entries(String key) {
        return new TreeSet<>(a.prefs().getStringSet(key,Collections.emptySet()));
    }

    void open() { show(""); }

    private void show(String folder) {
        a.compact(folder.isEmpty()?"Bookmarks":"Folder: "+folder,()->{
            List<Runnable> options=new ArrayList<>();
            if (folder.isEmpty()) {
                a.icon("art/267.png","Nokia.com","",()->visit.accept(WebMenu.NOKIA));
                options.add(()->bookmarkOptions(folder,null));
                for (String name:entries(FOLDERS)) {
                    a.icon("art/250.png",name,"",()->show(name));
                    options.add(()->folderOptions(name));
                }
            }
            for (String address:entries(SAVED)) {
                if (!folder.equals(a.get(FOLDER+address,""))) continue;
                a.icon("art/267.png",address,"",()->visit.accept(address));
                options.add(()->bookmarkOptions(folder,address));
            }
            if (options.isEmpty()) a.item("Add bookmark",()->edit(folder,null));
            else a.soft("Options",()->options.get(a.selection()).run(),"Select");
        });
    }

    private void option(String label,Runnable action) {
        a.item(label,action==null?null:()->{ a.back(); action.run(); });
    }

    // The factory Nokia.com link has disabled Delete, Move and Edit commands.
    private void bookmarkOptions(String folder,String address) {
        boolean fixed=address==null;
        String target=fixed?WebMenu.NOKIA:address;
        a.options(()->{
            option("Delete",fixed?null:()->a.confirm("Delete bookmark?",()->{
                Set<String> saved=entries(SAVED);
                saved.remove(address);
                a.prefs().edit().putStringSet(SAVED,saved).remove(FOLDER+address).apply();
                a.refresh();
            }));
            option("Send",()->send(target));
            option("Move",fixed?null:()->move(folder,address));
            option("Edit",fixed?null:()->edit(folder,address));
            option("Details",()->a.info("Details",fixed?"Nokia.com\n"+target:target));
            if (folder.isEmpty()) option("Add folder",this::addFolder);
            option("Memory status",this::status);
            option("Add bookmark",()->edit(folder,null));
        });
    }

    private void send(String address) {
        String url=WebAddress.normalize(address);
        if (url==null) { a.note("Invalid address"); return; }
        Intent share=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,url);
        a.launch(Intent.createChooser(share,"Send bookmark"));
    }

    private void edit(String folder,String old) {
        a.edit("Enter address",old==null?"":old,WebMenu.URI,input->{
            String url=WebAddress.normalize(input);
            if (url==null) { a.note("Invalid address"); return; }
            Set<String> saved=entries(SAVED);
            if (old!=null) saved.remove(old);
            for (String other:saved) {
                if (url.equals(WebAddress.normalize(other))) { a.note("Bookmark already exists"); return; }
            }
            saved.add(url);
            SharedPreferences.Editor change=a.prefs().edit().putStringSet(SAVED,saved);
            if (old!=null) change.remove(FOLDER+old);
            if (!folder.isEmpty()) change.putString(FOLDER+url,folder);
            change.apply();
            a.refresh();
            a.note("Bookmark saved");
        });
    }

    void create() { edit("",null); }

    void addFolder() {
        a.edit("Folder name","",TYPE_CLASS_TEXT,input->{
            String name=input.trim();
            if (name.isEmpty()) { a.note("Enter folder name"); return; }
            Set<String> folders=entries(FOLDERS);
            if (!folders.add(name)) { a.note("Folder already exists"); return; }
            a.prefs().edit().putStringSet(FOLDERS,folders).apply();
            a.refresh();
        });
    }

    private void folderOptions(String name) {
        a.options(()->{
            option("Open",()->show(name));
            option("Add bookmark",()->edit(name,null));
            option("Delete",()->{
                for (String address:entries(SAVED)) {
                    if (name.equals(a.get(FOLDER+address,""))) { a.note("Folder not empty"); return; }
                }
                a.confirm("Delete folder?",()->{
                    Set<String> folders=entries(FOLDERS);
                    folders.remove(name);
                    a.prefs().edit().putStringSet(FOLDERS,folders).apply();
                    a.refresh();
                });
            });
            option("Add folder",this::addFolder);
            option("Memory status",this::status);
        });
    }

    private void move(String folder,String address) {
        Set<String> folders=entries(FOLDERS);
        if (folders.isEmpty()) { a.note("Add a folder first"); return; }
        a.compact("Move to",()->{
            if (!folder.isEmpty()) a.item("Bookmarks",()->{
                a.prefs().edit().remove(FOLDER+address).apply();
                a.back();
            });
            for (String name:folders) if (!name.equals(folder)) a.item(name,()->{
                a.prefs().edit().putString(FOLDER+address,name).apply();
                a.back();
            });
        });
    }

    private void status() {
        a.info("Memory status","Saved bookmarks: "+entries(SAVED).size()+"\nFolders: "+entries(FOLDERS).size());
    }
}
