package org.retro.nokia;

import java.util.*;
import org.json.JSONArray;
import org.json.JSONException;

/** Folders contain launch references only. No operation modifies the packaged programs or their saves. */
final class SuiteStore {
    static final String ROOT="", GAMES="Games", COLLECTION="Collection", ANDROID="Android Apps";
    static final String[] NAMES={"Backgammon II","City Bloxx","Snake III","Converter","Download!","Opera Mini"};
    private static final int[] SIZES={2650,1770,2440,870,3870,2030}; // Tenths of a kB, installed list.
    enum Kind { SYSTEM, ANDROID_APPS, LINK, FOLDER, PROGRAM }
    static final class Item {
        final String id;
        String parent,name;
        final Kind kind;
        final long created;
        Item(String id,String parent,String name,Kind kind,long created) {
            this.id=id;
            this.parent=parent;
            this.name=name;
            this.kind=kind;
            this.created=created;
        }
        boolean folder() { return kind==Kind.SYSTEM || kind==Kind.FOLDER; }
        boolean program() { return kind==Kind.PROGRAM; }
        boolean fixed() { return !program() && kind!=Kind.FOLDER; }
        boolean link() { return kind==Kind.LINK; }
        String url() { return "http://ea.mobile.nokia.com/ea/"+(parent.equals(GAMES)?"games":"apps"); }
        String icon() { return program()?"icons/"+name+".png":link()?"art/268.png":"art/250.png"; }
        boolean signed() { return name.equals("Snake III") || name.equals("Download!") || name.equals("Opera Mini"); }
    }

    private final Map<String,Item> items=new LinkedHashMap<>();
    private void add(Item item) { items.put(item.id,item); }

    SuiteStore(String json) {
        for (String folder:new String[]{GAMES,COLLECTION}) {
            add(new Item(folder,ROOT,folder,Kind.SYSTEM,0));
            add(new Item("link:"+folder,folder,"Nokia.com",Kind.LINK,0));
        }
        add(new Item(ANDROID,ROOT,ANDROID,Kind.ANDROID_APPS,0));
        if (json.isEmpty()) {
            for (int i=0;i<NAMES.length;i++) add(new Item(NAMES[i],i<3?GAMES:COLLECTION,NAMES[i],Kind.PROGRAM,0));
            return;
        }
        try {
            JSONArray rows=new JSONArray(json);
            for (int i=0;i<rows.length();i++) {
                JSONArray row=rows.getJSONArray(i);
                boolean folder=row.getBoolean(3);
                String id=row.getString(0),name=row.getString(2);
                if (items.containsKey(id) || id.isEmpty() || name.trim().isEmpty() ||
                        (!folder && !Arrays.asList(NAMES).contains(name))) throw new IllegalArgumentException("Invalid entry");
                add(new Item(id,row.getString(1),name,folder?Kind.FOLDER:Kind.PROGRAM,row.getLong(4)));
            }
            for (Item item:items.values()) if (!validParent(item,item.parent))
                throw new IllegalArgumentException("Invalid folder");
        } catch (JSONException bad) { throw new IllegalArgumentException(bad); }
    }

    String encode() {
        JSONArray rows=new JSONArray();
        for (Item i:items.values()) if (!i.fixed())
            rows.put(new JSONArray().put(i.id).put(i.parent).put(i.name).put(i.folder()).put(i.created));
        return rows.toString();
    }
    private boolean validParent(Item source,String target) {
        for (int depth=0;!target.isEmpty();depth++) {
            Item p=items.get(target);
            if (p==null || !p.folder() || p==source || depth>=items.size()) return false;
            target=p.parent;
        }
        return true;
    }
    List<Item> children(String parent,String filter,int order,boolean descending) {
        List<Item> result=new ArrayList<>();
        for (Item item:items.values()) if (item.parent.equals(parent) &&
                item.name.regionMatches(true,0,filter,0,filter.length())) result.add(item);
        Comparator<Item> comparison=switch(order) {
            case 1 -> Comparator.comparingLong(x->x.created);
            case 2 -> Comparator.comparing(x->x.kind);
            case 3 -> Comparator.comparingInt(this::size);
            default -> Comparator.comparing(x->x.name,String.CASE_INSENSITIVE_ORDER);
        };
        // System folders and download links stay pinned when the sort order changes.
        Comparator<Item> sorted=descending?comparison.reversed():comparison;
        result.sort((x,y)->x.fixed() || y.fixed()?Boolean.compare(y.fixed(),x.fixed()):sorted.compare(x,y));
        return result;
    }
    int size(Item entry) {
        if (entry.program()) return SIZES[Arrays.asList(NAMES).indexOf(entry.name)];
        if (!entry.folder()) return 0;
        int total=0;
        for (Item child:items.values()) if (child.parent.equals(entry.id)) total+=size(child);
        if (entry.kind==Kind.SYSTEM) total=Math.max(0,total-(entry.id.equals(GAMES)?10:0));
        return total;
    }
    String sizeLabel(Item entry,boolean details) {
        if (entry.link()) return entry.url();
        if (entry.kind==Kind.ANDROID_APPS) return "";
        int n=size(entry);
        if (details && entry.kind==Kind.SYSTEM) n=Math.max(0,n-20);
        return (n<1000?String.format(Locale.ROOT,"%.1f",n/10.0):Integer.toString(n/10))+" kB";
    }

    private void checkName(String parent,String name,Item self) {
        if (name.isEmpty() || name.length()>246 || name.matches(".*[\\\\/:*?\"<>|\\p{Cntrl}].*") ||
                name.equals(".") || name.equals("..")) throw new IllegalArgumentException("Invalid name");
        for (Item item:items.values()) if (item!=self && item.parent.equals(parent) && item.name.equalsIgnoreCase(name))
            throw new IllegalArgumentException("Name already in use");
    }
    Item folder(String parent,String name,long created) {
        checkName(parent,name,null);
        Item item=new Item(UUID.randomUUID().toString(),parent,name,Kind.FOLDER,created);
        if (!validParent(item,parent)) throw new IllegalArgumentException("Invalid folder");
        add(item);
        return item;
    }
    void rename(Item item,String name) {
        if (item.kind!=Kind.FOLDER) throw new IllegalArgumentException("System folder");
        checkName(item.parent,name,item);
        item.name=name;
    }

    List<String> destinations(List<Item> from) {
        List<String> result=new ArrayList<>();
        result.add(ROOT);
        for (Item item:items.values()) if (item.folder()) result.add(item.id);
        for (Item item:from) result.removeIf(id->id.equals(item.parent) || !validParent(item,id));
        return result;
    }
    String label(String id) { return id.isEmpty()?"Applications":items.get(id).name; }
    String path(String id) {
        String path=label(id);
        while (!id.isEmpty()) {
            id=items.get(id).parent;
            if (!id.isEmpty()) path=label(id)+"/"+path;
        }
        return path;
    }
    private List<Item> branch(List<Item> roots) {
        List<Item> tree=new ArrayList<>(roots);
        for (int n=0;n<tree.size();n++) {
            Item item=tree.get(n);
            if (item.fixed() || items.get(item.id)!=item) throw new IllegalArgumentException("Item unavailable");
            if (item.folder()) tree.addAll(children(item.id,"",0,false));
        }
        return tree;
    }
    void remove(List<Item> selected) {
        for (Item item:branch(selected)) items.remove(item.id);
    }
    void transfer(List<Item> selected,String target,boolean copy) {
        if (!destinations(selected).contains(target)) throw new IllegalArgumentException("Invalid folder");
        for (Item item:selected) checkName(target,item.name,null);
        List<Item> tree=branch(selected);
        if (!copy) {
            for (Item item:selected) item.parent=target;
            return;
        }
        Map<String,String> ids=new HashMap<>();
        for (Item item:tree) {
            String id=UUID.randomUUID().toString();
            add(new Item(id,ids.getOrDefault(item.parent,target),item.name,item.kind,item.created));
            ids.put(item.id,id);
        }
    }
    List<String> missing() {
        List<String> names=new ArrayList<>(Arrays.asList(NAMES));
        for (Item item:items.values()) if (item.program()) names.remove(item.name);
        return names;
    }
    void restore(String name) {
        if (!missing().contains(name)) return;
        String parent=Arrays.asList(NAMES).indexOf(name)<3?GAMES:COLLECTION;
        checkName(parent,name,null);
        add(new Item(UUID.randomUUID().toString(),parent,name,Kind.PROGRAM,0));
    }
}
