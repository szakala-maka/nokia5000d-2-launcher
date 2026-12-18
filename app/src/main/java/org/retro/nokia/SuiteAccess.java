package org.retro.nokia;

import android.content.SharedPreferences;
import java.util.EnumSet;
import static android.view.KeyEvent.KEYCODE_SOFT_RIGHT;
import static org.retro.nokia.SuiteAccess.Choice.*;

/** Per-suite settings. Only the launcher's browser and store handoffs use Network access. */
final class SuiteAccess {
    private SuiteAccess() {}

    enum Choice {
        EVERY("Ask every time"), FIRST("Ask first time only"),
        ALWAYS("Always allowed"), NEVER("Not allowed");

        final String label;
        Choice(String label) { this.label=label; }
    }

    private enum Access {
        NETWORK("Network access",EVERY,FIRST,NEVER),
        MESSAGING("Messaging",EVERY,NEVER),
        CONNECTIVITY("Connectivity",EVERY,FIRST,ALWAYS,NEVER),
        READ("Read user data",EVERY,NEVER),
        EDIT("Add and edit",EVERY,NEVER),
        SMART("Smart card",NEVER),
        AUTO("Auto-start",EVERY,FIRST,NEVER);

        final String title;
        final Choice initial;
        final EnumSet<Choice> enabled;
        Access(String title,Choice initial,Choice... others) {
            this.title=title;
            this.initial=initial;
            enabled=EnumSet.of(initial,others);
        }
        String key(String suite) { return "suites.access."+suite+"."+name(); }
        Choice saved(Home a,String suite) {
            String value=a.get(key(suite),initial.name());
            for (Choice choice:enabled) if (choice.name().equals(value)) return choice;
            return initial;
        }
    }

    static void show(Home a,String name) {
        a.compact("Application access",()->{
            a.item("Communication",()->a.compact("Communication",()->{
                item(a,name,Access.NETWORK);
                item(a,name,Access.MESSAGING);
                item(a,name,Access.CONNECTIVITY);
            }));
            a.item("Data access",()->a.compact("Data access",()->{
                item(a,name,Access.READ);
                item(a,name,Access.EDIT);
                item(a,name,Access.SMART);
            }));
            item(a,name,Access.AUTO);
        });
    }

    private static void item(Home a,String name,Access access) {
        a.item(access==Access.EDIT?"Add and edit data":access.title,()->{
            a.compact(access.title,()->{
                for (Choice choice:Choice.values()) {
                    boolean enabled=access.enabled.contains(choice);
                    a.item(choice.label,enabled?()->save(a,name,access,choice):null);
                    if (!enabled) a.page().rows.get(choice.ordinal()).dimmed=true;
                }
            });
            a.page().selected=access.saved(a,name).ordinal();
        });
    }

    private static void save(Home a,String name,Access access,Choice choice) {
        String key=access.key(name);
        SharedPreferences.Editor edit=a.prefs().edit().putString(key,choice.name());
        if (access==Access.NETWORK && choice!=access.saved(a,name)) edit.remove(key+".answer");
        edit.apply();
        a.back();
        boolean used=access==Access.NETWORK && (name.equals("Opera Mini") || name.equals("Download!"));
        a.note(used?"Saved":"Saved locally only");
    }

    static void network(Home a,String name,Runnable action) {
        Choice choice=Access.NETWORK.saved(a,name);
        String key=Access.NETWORK.key(name)+".answer";
        String answer=choice==FIRST?a.get(key,""):"";
        if (choice==NEVER || answer.equals("no")) {
            a.note("Access not allowed");
        } else if (answer.equals("yes")) {
            action.run();
        } else {
            String target=name.equals("Download!")?"the app store":"the browser";
            String question="Allow "+name+" to open "+target+"?";
            if (choice==FIRST) question+="\nYour answer applies until you change Network access.";
            a.confirm(question,()->{
                if (choice==FIRST) a.prefs().edit().putString(key,"yes").apply();
                action.run();
            });
            // Home.confirm handles Yes. Let its No softkey close the prompt as usual.
            if (choice==FIRST) a.page().handle=k->{
                if (k==KEYCODE_SOFT_RIGHT) a.prefs().edit().putString(key,"no").apply();
                return false;
            };
        }
    }
}
