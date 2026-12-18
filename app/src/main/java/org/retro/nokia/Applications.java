package org.retro.nokia;

import android.content.Intent;
import java.util.*;
import java.util.function.Consumer;
import static android.view.KeyEvent.*;
import static org.retro.nokia.SuiteStore.*;

/** Application manager. Every folder owns its selection, filter and marks. */
final class Applications {
    private static final String STORE="applicationFolders", VIEW="suites.view",
            ORDER="suites.order", DESC="suites.desc";
    private static final String[] VIEWS={"List with details","List","Grid"};
    private static final String[] SORT={"By name","By date","By format","By size"};
    private final Home a;
    private final Consumer<String> launch,visit;
    private final Runnable androidApps,downloads;
    private final SuiteStore store;

    Applications(Home home,Consumer<String> launch,Consumer<String> visit,Runnable androidApps,Runnable downloads) {
        this.a=home;
        this.launch=launch;
        this.visit=visit;
        this.androidApps=androidApps;
        this.downloads=downloads;
        SuiteStore data;
        try { data=new SuiteStore(a.get(STORE,"")); }
        catch (IllegalArgumentException bad) {
            data=new SuiteStore("");
            a.note("Cannot read folders");
        }
        store=data;
    }

    void open(String id) { new Folder(id).open(); }

    private int view() { return a.prefs().getInt(VIEW,0); }
    private int order() { return a.prefs().getInt(ORDER,0); }
    private boolean descending() { return a.prefs().getBoolean(DESC,false); }
    private void save() { a.prefs().edit().putString(STORE,store.encode()).apply(); }
    private void option(String label,Runnable action) { a.item(label,action); }
    private void dim(String label,String reason) {
        option(label,()->a.note(reason));
        a.page().rows.get(a.page().rows.size()-1).dimmed=true;
    }
    private void share(String body) {
        a.launch(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT,body),"Send"));
    }
    private void memory() { new PhoneMemory(a).open(); }
    private void choose(String title,String[] names,int selected,java.util.function.IntConsumer done) {
        a.compact(title,()->{
            for (int i=0;i<names.length;i++) {
                int index=i;
                a.icon(null,names[i],"",()->done.accept(index));
            }
        });
        a.page().selected=selected;
    }

    private final class Folder {
        final String id;
        final Set<String> marks=new LinkedHashSet<>();
        List<Item> rows;
        Home.Page page;
        HandsetText filter;
        Folder(String id) { this.id=id; }
        void open() { a.menu(store.label(id),this::build); }

        void build() {
            page=a.page();
            String query=filter==null?"":filter.value().toUpperCase(Locale.ROOT);
            rows=store.children(id,query,order(),descending());
            page.layout=view()==2?Ui.Layout.SUITE_GRID:view()==1?Ui.Layout.SUITE_LIST:Ui.Layout.SUITES;
            a.directory(filter==null?null:query,this::key,-1);
            page.selected=Math.min(page.selected,Math.max(0,rows.size()-1));
            if (rows.isEmpty()) {
                boolean search=filter!=null;
                a.icon(null,search?"(no matches)":"(empty)","",search?()->search(false):this::addFolder);
                a.soft("Options",this::options,search?"View all":"Add");
                return;
            }
            for (Item item:rows) {
                a.icon(item.icon(),item.name,item.link()?"":store.sizeLabel(item,false),()->activate(item));
                Home.Row row=page.rows.get(page.rows.size()-1);
                row.center=!marks.isEmpty()?(marks.contains(item.id)?"Unmark":"Mark"):item.link()?"Select":"Open";
                if (marks.contains(item.id)) row.checked=true;
            }
            a.soft("Options",this::options,"Open");
        }
        void restore() {
            while (a.page()!=null && a.page()!=page) a.back();
            a.refresh();
        }
        void focus(String target) {
            for (int i=0;i<rows.size();i++) if (rows.get(i).id.equals(target)) page.selected=i;
            a.repaint();
        }
        void search(boolean enabled) {
            if (filter!=null) filter.close();
            filter=enabled?new HandsetText(a,"Search","",android.text.InputType.TYPE_CLASS_TEXT,s->{},null):null;
            page.selected=page.first=0;
            restore();
        }
        boolean key(int k) {
            if (filter!=null && k==KEYCODE_SOFT_RIGHT) {
                String keep=rows.isEmpty()?null:rows.get(page.selected).id;
                if (filter.value().isEmpty()) search(false);
                else { filter.key(k); a.refresh(); }
                focus(keep);
                return true;
            }
            int digit=k-KEYCODE_0;
            // Keep the launcher's numbered shortcuts. Once Search is open all digits type.
            if (view()!=2 && digit>=0 && digit<=9 && (filter!=null || digit==0 || digit>rows.size())) {
                if (filter==null) search(true);
                filter.key(k);
                page.selected=page.first=0;
                a.refresh();
                return true;
            }
            if (view()==2) {
                if (!rows.isEmpty() && (k==KEYCODE_DPAD_UP || k==KEYCODE_DPAD_DOWN)) {
                    int n=rows.size(),i=page.selected;
                    if (k==KEYCODE_DPAD_UP) i=i<3?Math.min(n-1,i+3*((n-1)/3)):i-3;
                    else i=i/3==(n-1)/3?i%3:Math.min(n-1,i+3);
                    page.selected=i;
                    return true;
                }
            } else {
                if (k==KEYCODE_DPAD_LEFT) {
                    if (!id.isEmpty()) a.back();
                    return true;
                }
                if (k==KEYCODE_DPAD_RIGHT) {
                    if (!rows.isEmpty() && rows.get(page.selected).folder()) enter(rows.get(page.selected));
                    return true;
                }
            }
            return false;
        }
        void activate(Item item) {
            if (!marks.isEmpty()) { mark(item); return; }
            enter(item);
        }
        void enter(Item item) {
            if (filter!=null) { search(false); focus(item.id); }
            if (item.folder()) Applications.this.open(item.id);
            else if (item.link()) visit.accept(item.url());
            else if (item.program()) launch.accept(item.name);
            else androidApps.run();
        }
        void mark(Item item) {
            if (item.fixed()) { a.note(item.link()?"Unable to mark bookmark":"Unable to mark system folder"); return; }
            if (!marks.remove(item.id)) marks.add(item.id);
            a.refresh();
        }
        List<Item> selection() {
            List<Item> result=new ArrayList<>();
            for (Item item:store.children(id,"",order(),descending())) if (marks.contains(item.id)) result.add(item);
            return result;
        }
        void markAll() {
            boolean skipped=false;
            for (Item item:rows) {
                if (item.fixed()) skipped=true;
                else marks.add(item.id);
            }
            restore();
            if (marks.isEmpty()) a.note("No items marked");
            else if (skipped) a.note("Unable to mark some items");
        }
        void review(boolean marked) {
            restore();
            a.menu(marked?"Marked items":"Unmarked items",()->{
                a.layout(Ui.Layout.SUITES,"",null);
                for (Item item:store.children(id,"",order(),descending())) {
                    if (marks.contains(item.id)==marked)
                        a.icon(item.icon(),item.name,item.link()?"":store.sizeLabel(item,false),()->{});
                }
                if (a.page().rows.isEmpty()) a.icon(null,"(empty)","",()->{});
                a.soft("",null,"");
            });
        }
        void details(Item item) {
            if (item.kind==Kind.ANDROID_APPS) { androidApps.run(); return; }
            SuiteDetails.show(a,item.name,store.sizeLabel(item,true),item.created);
        }
        void options() {
            Item item=rows.isEmpty()?null:rows.get(page.selected);
            a.options(()->{
                boolean marking=!marks.isEmpty();
                if (marking) {
                    if (item!=null && item.folder()) option("Open folder",()->{restore();enter(item);});
                    option("Delete marked",()->remove(selection()));
                    option("Send marked",()->{
                        StringBuilder text=new StringBuilder();
                        for (Item i:selection()) text.append(i.name).append('\n');
                        share(text.toString());
                    });
                    option("Move marked",()->transfer(selection(),false));
                    option("Copy marked",()->transfer(selection(),true));
                    option("Mark all",this::markAll);
                    option("Unmark all",()->{marks.clear();restore();});
                    option("View marked",()->review(true));
                    option("View unmarked",()->review(false));
                } else if (item==null) option("Downloads",Applications.this::downloadMenu);
                else if (item.program()) {
                    operations(item,"");
                    dim("Update version","No update service");
                    dim("Web page","No web page");
                    if (item.signed()) dim("Application access","Not available for this application");
                    else option("Application access",()->SuiteAccess.show(a,item.name));
                } else if (item.link()) {
                    option("Downloads",Applications.this::downloadMenu);
                    dim("Delete","System bookmark");
                    option("Send",()->share(item.url()));
                    for (String op:new String[]{"Move","Copy","Edit"}) dim(op,"System bookmark");
                } else {
                    option("Downloads",Applications.this::downloadMenu);
                    operations(item," folder");
                    if (item.fixed()) dim("Rename folder","Not available for system folder");
                    else option("Rename folder",()->rename(item));
                }
                if (item!=null) option("Details",()->details(item));
                option("Type of view",()->choose("Select view",VIEWS,view(),i->{
                    a.prefs().edit().putInt(VIEW,i).apply();
                    if (i==2 && filter!=null) search(false);
                    else restore();
                    if (item!=null) focus(item.id);
                }));
                option("Sort",this::sort);
                if (item==null && filter==null || item!=null && !item.program() && !item.link())
                    option("Application settings",Applications.this::settings);
                if (!marking) option("Add folder",this::addFolder);
                if (!marking) option("Memory status",Applications.this::memory);
                if (item!=null && view()!=2) option(filter==null?"Search":"View all",()->search(filter==null));
                if (!marking && item!=null) {
                    if (item.fixed()) dim("Mark",item.link()?"Unable to mark bookmark":"Unable to mark system folder");
                    else option("Mark",()->{restore();mark(item);});
                }
                if (!marking && (item!=null || filter!=null))
                    option("Mark all"+(filter==null?"":" '"+page.search+"'"),this::markAll);
            });
        }
        void operations(Item item,String suffix) {
            if (item.fixed()) {
                for (String op:new String[]{"Delete","Move","Copy"}) dim(op+suffix,"Not available for system folder");
            } else {
                option("Delete"+suffix,()->remove(Collections.singletonList(item)));
                option("Move"+suffix,()->transfer(Collections.singletonList(item),false));
                option("Copy"+suffix,()->transfer(Collections.singletonList(item),true));
            }
        }
        void sort() {
            choose("Sort",SORT,order(),criterion->choose("Sort",new String[]{"Ascending","Descending"},
                    descending()?1:0,direction->{
                boolean changed=order()!=criterion || descending()!=(direction==1);
                a.prefs().edit().putInt(ORDER,criterion).putBoolean(DESC,direction==1).apply();
                if (changed) page.selected=page.first=0;
                restore();
                if (changed) a.note("Sorted");
            }));
        }
        void remove(List<Item> targets) {
            String what=targets.size()==1?targets.get(0).name:targets.size()+" marked items";
            a.confirm("Delete "+what+" and any contents from this list? Saved games stay on the phone.",()->{
                store.remove(targets);
                save(); marks.clear(); restore();
            });
        }
        void transfer(List<Item> targets,boolean copy) {
            List<String> destinations=store.destinations(targets);
            if (destinations.isEmpty()) { a.note("Add a folder first"); return; }
            a.compact(copy?"Copy to":"Move to",()->{
                a.layout(Ui.Layout.SONGS,"",null);
                for (String target:destinations) a.icon("art/250.png",store.path(target),"",()->{
                    try {
                        store.transfer(targets,target,copy);
                        save(); marks.clear(); restore();
                        a.note(copy?"Copied":"Moved");
                    } catch (IllegalArgumentException bad) { a.note(bad.getMessage()); }
                });
            });
        }
        void addFolder() { rename(null); }
        void rename(Item item) {
            a.panel(new FolderName(a,item==null?"":item.name,text->{
                try {
                    Item target=item;
                    if (target==null) target=store.folder(id,text,System.currentTimeMillis());
                    else store.rename(target,text);
                    save(); search(false); focus(target.id);
                } catch (IllegalArgumentException invalid) { a.note(invalid.getMessage()); }
            }));
        }
    }

    private void downloadMenu() {
        a.compact("Application downloads",()->{
            option("Game downloads",()->bookmarks(true));
            option("App. downloads",()->bookmarks(false));
            // Keep the Android-specific actions after the original two entries.
            option("Android Downloads",downloads);
            if (!store.missing().isEmpty()) option("Restore applications",()->a.compact("Restore applications",()->{
                for (String name:store.missing()) option(name,()->{
                    try {
                        store.restore(name);
                        save(); a.back(); a.note("Restored");
                    } catch (IllegalArgumentException bad) { a.note(bad.getMessage()); }
                });
            }));
        });
    }
    private void bookmarks(boolean game) {
        String title=game?"Game downloads":"Application downloads";
        String link="http://ea.mobile.nokia.com/ea/"+(game?"games":"apps");
        WebBookmarks web=new WebBookmarks(a,visit);
        a.compact(title,()->{
            a.layout(Ui.Layout.SONGS,"",null);
            a.icon("art/267.png","Nokia.com","",()->visit.accept(link));
            a.soft("Options",()->a.options(()->{
                dim("Delete","System bookmark");
                option("Send",()->share(link));
                dim("Move","System bookmark");
                dim("Edit","System bookmark");
                option("Details",()->SuiteDetails.show(a,"Nokia.com",link));
                option("Add folder",web::addFolder);
                option("Memory status",this::memory);
                option("Search",web::open);
                dim("Mark","Unable to mark bookmark");
                option("Mark all",()->a.note("No items marked"));
                option("New bookmark",web::create);
            }),"Select");
        });
    }

    private void settings() {
        Profiles p=a.menus.profiles;
        a.menu("Application settings",()->{
            a.layout(Ui.Layout.FOLDERS,"",null);
            a.icon(null,"Application tones",p.applicationTones()?"On":"Off",()->
                    choose("Application tones",new String[]{"On","Off"},p.applicationTones()?0:1,i->{
                        p.applicationTones(i==0?"On":"Off");
                        a.back();
                    }));
            setting("Application lights","suites.lights","Application defined","Default");
            setting("Application vibration","suites.vibration","Follows profile","On","Off");
            optionVersion();
            // The firmware locks access choices for signed suites. Android handoffs
            // are an independent preference accessible from the settings softkey.
            a.soft("Options",()->a.options(()->{
                for (String name:new String[]{"Opera Mini","Download!"})
                    option(name,()->SuiteAccess.show(a,name));
            }),"Select");
        });
    }
    private void optionVersion() {
        a.icon(null,"Version details","",()->a.panel(new NokiaForm(a,"Version details") {
            public String[] keys() { return new String[]{"","","Back"}; }
            void render(android.graphics.Canvas c) {
                int y=24;
                for (String line:new String[]{"Profile:","MIDP-2.1","Configuration:","CLDC-1.1"}) {
                    a.lcd(c,line,MenuType.ROW,2,y,220,a.ink(),android.graphics.Paint.Align.LEFT);
                    y+=28;
                }
                scrollbar(c,0,1);
            }
            public boolean key(int key) { if (exit(key)) a.back(); return true; }
        }));
    }
    private void setting(String title,String key,String... values) {
        int selected=a.prefs().getInt(key,0);
        a.icon(null,title,values[selected],()->choose(title,values,selected,i->{
            a.prefs().edit().putInt(key,i).apply();
            a.back();
        }));
    }
}
