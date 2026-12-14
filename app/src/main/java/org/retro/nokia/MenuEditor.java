package org.retro.nokia;

import java.util.*;
import static android.view.KeyEvent.*;

/** Nokia menu editing. Moves stay local until the user accepts Save changes. */
final class MenuEditor {
    private final Home a;
    MenuEditor(Home home) { a=home; }

    List<String> order(String key,Collection<String> available) {
        Set<String> names=new LinkedHashSet<>(Arrays.asList(a.get(key,"").split("\\n")));
        names.retainAll(available);
        names.addAll(available);
        return new ArrayList<>(names);
    }

    List<String> shortcuts(Collection<String> available) {
        List<String> original=new ArrayList<>(available);
        Set<String> selected=new LinkedHashSet<>(a.prefs().getStringSet("goSelected",
                new LinkedHashSet<>(original.subList(0,10))));
        selected.retainAll(available);
        if (selected.isEmpty()) selected.add(original.get(0));
        original.retainAll(selected);
        return order("goOrder",original);
    }

    void options(String first,Runnable one,String second,Runnable two) {
        a.menu("Options",()->{
            a.page().overlay=true;
            a.item(first,()->{a.back(); one.run();});
            a.item(second,()->{a.back(); two.run();});
        });
    }

    void mark(Collection<String> available) {
        Set<String> chosen=new LinkedHashSet<>(shortcuts(available));
        List<String> sorted=new ArrayList<>(available);
        sorted.sort(String.CASE_INSENSITIVE_ORDER);
        a.menu("Options",()->{
            Home.Page page=a.page();
            page.compact=page.markable=true;
            for (String name:sorted) {
                boolean marked=chosen.contains(name);
                a.icon(marked?"art/227.png":"art/228.png",name,"",()->{
                    if (marked && chosen.size()==1) { a.note("Select at least one shortcut"); return; }
                    if (marked) chosen.remove(name); else chosen.add(name);
                    a.prefs().edit().putStringSet("goSelected",new LinkedHashSet<>(chosen)).apply();
                    a.refresh();
                });
            }
        });
    }

    void organise(String key) {
        Home.Page parent=a.page();
        ArrayList<Home.Row> rows=new ArrayList<>(parent.rows);
        a.menu("Organise",()->{
            Home.Page page=a.page();
            page.main=parent.main;
            page.rows.addAll(rows);
            page.center="Move";
            page.right=rows.equals(parent.rows)?"Back":"Done";
        });
        Home.Page page=a.page();
        page.selected=parent.selected;
        int[] from={-1};
        page.handle=k->{
            boolean back=k==KEYCODE_SOFT_RIGHT || k==KEYCODE_BACK;
            if (page.moving) {
                if (back || k==KEYCODE_DPAD_CENTER) {
                    if (back) {
                        rows.add(from[0],rows.remove(page.selected));
                        page.selected=from[0];
                    }
                    page.moving=false;
                    a.refresh();
                } else {
                    int step=a.screen.columns(page);
                    int delta=switch(k) {
                        case KEYCODE_DPAD_UP -> -step;
                        case KEYCODE_DPAD_DOWN -> step;
                        case KEYCODE_DPAD_LEFT -> -1;
                        case KEYCODE_DPAD_RIGHT -> 1;
                        default -> 0;
                    };
                    int dest=Math.floorMod(page.selected+delta,rows.size());
                    rows.add(dest,rows.remove(page.selected));
                    page.selected=dest;
                    a.refresh();
                    page.center="OK"; page.right="Cancel";
                }
                return true;
            }
            if (back) {
                if (rows.equals(parent.rows)) a.back();
                else saveQuestion(()->{
                    ArrayList<String> names=new ArrayList<>();
                    for (Home.Row row:rows) names.add(row.label);
                    parent.selected=page.selected;
                    a.save(key,String.join("\n",names));
                });
                return true;
            }
            if (k==KEYCODE_DPAD_CENTER) {
                from[0]=page.selected;
                page.moving=true;
                page.center="OK"; page.right="Cancel";
                return true;
            }
            return k>=KEYCODE_0 && k<=KEYCODE_9;
        };
    }

    private void saveQuestion(Runnable save) {
        a.menu("Confirm",()->{
            Home.Page page=a.page();
            page.overlay=true;
            page.question="Save changes?";
            a.soft("No",()->{a.back(); a.back();},"Yes");
            a.item("Yes",()->{a.back(); save.run(); a.back();});
        });
    }
}
