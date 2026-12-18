package org.retro.nokia;

import android.content.Intent;
import android.provider.Settings;
import java.util.EnumSet;
import static android.view.KeyEvent.*;

/** RM-362 Phone switch selection followed by supported local or Android transfer actions. */
final class SyncBackup {
    private final Home a;
    SyncBackup(Home home) { a=home; }

    void open() {
        a.menu("Sync and backup",()->{
            a.layout(Ui.Layout.FOLDERS,"",null);
            a.icon("art/613.png","Phone switch","",this::phoneSwitch);
            a.icon("art/617.png","Data transfer","",this::transfer);
            a.soft("Options",()->a.options(()->{
                a.item("Launcher backup",()->{ a.back(); new LauncherBackup(a).open(); });
                a.item("Android backup",()->{ a.back(); system("android.settings.BACKUP_SETTINGS"); });
            }),"Select");
        });
    }

    private enum Data {
        CONTACTS("Contacts"), CALENDAR("Calendar"), TEXTS("Text messages"), MMS("Multimedia msg."), NOTES("Notes");
        final String label;
        Data(String label) { this.label=label; }
    }

    private enum Operation {
        SYNC("Synchronise",613), IMPORT("Copy to this",614), EXPORT("Copy from this",615);
        final String label;
        final int art;
        Operation(String label,int art) { this.label=label; this.art=art; }
    }

    void phoneSwitch() {
        a.compact("Phone switch",()->{
            for (Operation op:Operation.values()) a.icon("art/"+op.art+".png",op.label,"",()->select(op));
        });
    }

    private void select(Operation op) {
        EnumSet<Data> selected=EnumSet.allOf(Data.class);
        a.compact(op==Operation.SYNC?"Select data to synchronise":"Select data to copy",()->{
            a.markable();
            for (Data data:Data.values()) {
                a.icon(selected.contains(data)?"art/227.png":"art/228.png",data.label,"",()->{
                    if (!selected.remove(data)) selected.add(data);
                    a.refresh();
                });
            }
            a.soft("Options",()->a.options(()->{
                if (selected.size()<Data.values().length) a.item("Mark all",()->{
                    selected.addAll(EnumSet.allOf(Data.class)); a.back();
                });
                if (!selected.isEmpty()) a.item("Unmark all",()->{ selected.clear(); a.back(); });
                a.item("Undo selections",()->{ selected.addAll(EnumSet.allOf(Data.class)); a.back(); });
            }),"Mark");
            a.page().right=selected.isEmpty()?"Back":"Done";
            a.page().handle=k->{
                if (!selected.isEmpty() && (k==KEYCODE_SOFT_RIGHT || k==KEYCODE_BACK)) {
                    destinations(op,selected.clone());
                    return true;
                }
                return false;
            };
        });
    }

    private void destinations(Operation op,EnumSet<Data> selected) {
        boolean calendar=selected.contains(Data.CALENDAR),notes=selected.contains(Data.NOTES);
        a.compact(op.label,()->{
            if (calendar || notes) {
                OrganiserTransfer files=new OrganiserTransfer(a);
                if (op!=Operation.IMPORT) a.item("Save organiser file",()->files.exportFile(calendar,notes));
                if (op!=Operation.EXPORT) a.item("Merge organiser file",()->files.importFile(calendar,notes));
            }
            if (selected.contains(Data.CONTACTS)) a.item("Contacts",()->a.confirm(
                    "Manage contact sync and copies in Android accounts?",()->system(Settings.ACTION_SYNC_SETTINGS)));
            if (selected.contains(Data.TEXTS)) a.item("Text messages",()->a.compact("Text messages",()->{
                a.item("Saved texts & drafts",()->new LauncherBackup(a).open());
                a.item("Android backup",()->system("android.settings.BACKUP_SETTINGS"));
            }));
            if (selected.contains(Data.MMS)) a.item("Multimedia msg.",()->a.info("Multimedia msg.",
                    "MMS transfer is unavailable. Use your Android messaging app."));
            a.item("Transfer help",()->a.info("Phone switch",
                    "Choose a transfer method for each item. Use an organiser file on both phones to merge calendar entries, tasks and notes. Android handles contacts and system backups. Nokia Bluetooth synchronisation is unavailable."));
        });
    }

    void transfer() {
        a.compact("Data transfer",()->{
            a.icon("art/356.png","Server sync","",()->{
                CallSettings call=new CallSettings(a);
                if (call.noSim()) call.simNotice(); else accounts();
            });
            a.icon("art/242.png","PC synchronisation","",this::pc);
            a.soft("Options",()->{
                int index=a.selection();
                a.options(()->a.item("Edit",()->{
                    a.back();
                    a.page().selected=0;
                    if (index==0) server(); else pc();
                }));
            },"Select");
        });
    }

    private void pc() {
        a.menu("PC sync settings",()->{
            a.layout(Ui.Layout.FOLDERS,"",null);
            Runnable help=()->a.info("PC synchronisation",
                    "PC Suite sign-in is unavailable. Use Options to save or merge a Calendar and Notes file. No password is needed.");
            a.icon(null,"User name","",help);
            a.icon(null,"Password","",help);
            a.soft("Options",()->destinations(Operation.SYNC,EnumSet.of(Data.CALENDAR,Data.NOTES)),"Select");
        });
    }

    private void server() {
        a.menu("Server synchronisation",()->{
            a.layout(Ui.Layout.FOLDERS,"",null);
            a.icon(null,"Synchronised data","",this::accounts);
            a.icon(null,"Sync settings","",this::accounts);
            a.icon(null,"Automatic sync","Android",this::accounts);
            a.icon(null,"Rules for incom. sync","Confirm first",()->a.info("Incoming sync",
                    "The launcher asks before merging organiser files. Android controls account sync."));
        });
    }

    private void accounts() { a.confirm("Open Android sync settings?",()->system(Settings.ACTION_SYNC_SETTINGS)); }
    private void system(String action) { a.launch(new Intent(action)); }
}
