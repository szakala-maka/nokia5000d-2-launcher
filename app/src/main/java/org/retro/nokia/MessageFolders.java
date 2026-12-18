package org.retro.nokia;

import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Consumer;
import java.util.regex.*;

/** The SIM-free Saved items tree and Drafts are local, separate from Android's SMS database. */
final class MessageFolders {
    static final String SAVED="Saved messages", TEMPLATES="Templates", DRAFTS="Drafts";
    private static final String ITEMS="comms.saved", FOLDERS="comms.folders", DRAFT_KEY="comms.drafts";
    private final Ui ui;
    private final Comms comms;

    MessageFolders(Ui ui,Comms comms) { this.ui=ui; this.comms=comms; }

    private JSONArray read(String key) {
        try { return new JSONArray(ui.prefs().getString(key,"[]")); }
        catch (JSONException bad) { return new JSONArray(); }
    }

    private List<String> folders() {
        List<String> result=new ArrayList<>(Arrays.asList(SAVED,TEMPLATES));
        JSONArray names=read(FOLDERS);
        for (int i=0;i<names.length();i++) result.add(names.optString(i));
        return result;
    }

    // The first three fields are the v0.12-0.16 arrays, whose layout differs by folder.
    private record Mail(String id,String name,String text,String folder,long time,boolean outgoing,
                        String number,boolean original,String legacyDate) {
        JSONArray array() {
            if (DRAFTS.equals(folder)) return new JSONArray().put(id).put(name).put(text).put(time);
            return new JSONArray().put(name).put(legacyDate).put(text).put(folder).put(time).put(outgoing).put(number).put(id);
        }
        Mail move(String target) { return new Mail(id,name,text,target,time,outgoing,number,false,legacyDate); }
        String title() { return name.isEmpty()?Comms.preview(text):name; }
        String icon() { return TEMPLATES.equals(folder)?"art/590.png":outgoing?"art/472.png":"art/470.png"; }
    }

    private List<Mail> rows(String folder) {
        boolean drafts=DRAFTS.equals(folder);
        JSONArray array=read(drafts?DRAFT_KEY:ITEMS);
        ArrayList<Mail> rows=new ArrayList<>();
        for (int i=array.length()-1;i>=0;i--) {
            JSONArray r=array.optJSONArray(i);
            if (r==null) continue;
            if (drafts) rows.add(new Mail(r.optString(0),r.optString(1),r.optString(2),DRAFTS,
                    r.optLong(3,0),true,r.optString(1),false,""));
            else if (folder.equals(r.optString(3,SAVED))) rows.add(new Mail(r.optString(7,"old-"+i),
                    r.optString(0),r.optString(2),folder,r.optLong(4,0),r.optBoolean(5,false),
                    r.optString(6,r.optString(0)),false,r.optString(1)));
        }
        if (TEMPLATES.equals(folder)) for (String text:Comms.TEMPLATES)
            rows.add(new Mail("original-"+text,text,text,TEMPLATES,0,false,"",true,""));
        return rows;
    }
    int savedCount() { return read(ITEMS).length()+Comms.TEMPLATES.length; }
    int draftsCount() { return read(DRAFT_KEY).length(); }

    private static String count(int n) { return n==0?"":n+(n==1?" message":" messages"); }
    private void choice(String name,Runnable action) { ui.item(name,()->{ui.back();action.run();}); }

    void open() {
        ui.menu("Saved items",()->{
            ui.layout(Ui.Layout.FOLDERS,"",null);
            List<String> names=folders();
            for (String name:names) ui.icon("art/250.png",name,count(rows(name).size()),
                    ()->list(name,comms::forward));
            ui.soft("Options",()->folderMenu(names.get(ui.selection())),"Select");
        });
    }

    private void folderMenu(String name) {
        ui.compact(name,()->{
            choice("New message",comms::compose);
            ui.item("Folder details",()->{
                List<Mail> messages=rows(name);
                long bytes=messages.stream().filter(m->!m.original).mapToLong(m->m.text.getBytes(
                        java.nio.charset.StandardCharsets.UTF_8).length).sum();
                MessageInfo.folder(ui,name,messages.size(),bytes);
            });
            choice("Add folder",()->folderName(null));
            if (!name.equals(SAVED) && !name.equals(TEMPLATES)) {
                choice("Rename folder",()->folderName(name));
                choice("Delete folder",()->ui.confirm("Delete "+name+" and its "+rows(name).size()+" messages?",
                        ()->changeFolder(name,null)));
            }
        });
    }

    private void folderName(String old) {
        prompt(old==null?"Add folder":"Rename folder","Folder name:",old==null?"":old,name->{
            if (DRAFTS.equalsIgnoreCase(name) || folders().stream().anyMatch(n->n.equalsIgnoreCase(name))) {
                ui.note("Folder already exists"); return;
            }
            changeFolder(old,name);
        });
    }

    private void changeFolder(String old,String name) {
        JSONArray folders=read(FOLDERS), saved=read(ITEMS);
        try {
            if (old==null) folders.put(name);
            else {
                for (int i=0;i<folders.length();i++) if (old.equals(folders.optString(i))) {
                    if (name==null) folders.remove(i); else folders.put(i,name);
                    break;
                }
                for (int i=saved.length()-1;i>=0;i--) {
                    JSONArray r=saved.optJSONArray(i);
                    if (r!=null && old.equals(r.optString(3))) {
                        if (name==null) saved.remove(i); else r.put(3,name);
                    }
                }
            }
        } catch (JSONException invalid) { ui.note("Folder unavailable"); return; }
        ui.prefs().edit().putString(FOLDERS,folders.toString()).putString(ITEMS,saved.toString()).apply();
        ui.refresh();
        if (old==null && ui instanceof Home home && home.page().title.equals("Saved items")) home.page().selected=folders.length()+1;
    }

    private void prompt(String title,String label,String initial,Consumer<String> done) {
        ui.panel(new MessageName(ui,title,label,initial,done));
    }

    void pickFolder(String title,String except,Consumer<String> done) {
        ui.menu(title,()->{
            ui.layout(Ui.Layout.FOLDERS,"",null);
            int options=0;
            for (String name:folders()) if (!name.equals(TEMPLATES) && !name.equals(except)) {
                options++;
                ui.icon("art/250.png",name,count(rows(name).size()),()->{ui.back();done.accept(name);});
            }
            if (options==0) ui.item("Add folder",()->folderName(null));
        });
    }

    void saveCopies(String folder,List<Copy> copies) {
        JSONArray saved=read(ITEMS);
        if (saved.length()+copies.size()>100) { ui.note("Folder full"); return; }
        for (Copy c:copies) saved.put(new Mail(UUID.randomUUID().toString(),c.name,c.text,folder,
                c.time,c.outgoing,c.number,false,"").array());
        ui.prefs().edit().putString(ITEMS,saved.toString()).apply();
        ui.refresh();
        ui.note(copies.size()==1?"Message saved":"Messages saved");
    }
    record Copy(String name,String number,String text,long time,boolean outgoing) {}

    void save(String folder,String name,String number,String text,long time,boolean outgoing) {
        if (text.trim().isEmpty() && name.isEmpty()) { ui.note("Empty message"); return; }
        saveCopies(folder,Collections.singletonList(new Copy(name,number,text,time,outgoing)));
    }
    void template(String text) {
        if (text.trim().isEmpty()) { ui.note("Empty message"); return; }
        prompt("Template name","Template name:","",name->save(TEMPLATES,name,"",text,System.currentTimeMillis(),false));
    }

    private void update(List<Mail> batch,String target) {
        if (batch.isEmpty()) return;
        String folder=batch.get(0).folder;
        boolean draft=folder.equals(DRAFTS);
        String key=draft?DRAFT_KEY:ITEMS;
        JSONArray array=read(key);
        JSONArray dest=draft?read(ITEMS):array;
        if (draft && target!=null && dest.length()+batch.size()>100) { ui.note("Folder full"); return; }
        Map<String,Mail> selected=new HashMap<>();
        for (Mail mail:batch) if (!mail.original) selected.put(mail.id,mail);
        for (int i=array.length()-1;i>=0;i--) {
            JSONArray r=array.optJSONArray(i);
            if (r==null) continue;
            String id=draft?r.optString(0):r.optString(7,"old-"+i);
            Mail mail=selected.get(id);
            if (mail==null || !r.optString(2).equals(mail.text) || !r.optString(draft?1:0).equals(mail.name)) continue;
            array.remove(i);
            if (target!=null) dest.put(mail.move(target).array());
        }
        SharedPreferences.Editor edit=ui.prefs().edit().putString(key,array.toString());
        if (draft && target!=null) edit.putString(ITEMS,dest.toString());
        edit.apply();
        ui.refresh();
    }

    void list(String folder,Consumer<String> use) {
        boolean draft=folder.equals(DRAFTS),template=folder.equals(TEMPLATES);
        Set<String> marks=new HashSet<>();
        ui.menu(folder.equals(SAVED)?"Saved msgs.":folder,()->{
            List<Mail> items=rows(folder);
            ui.layout(Ui.Layout.MESSAGES,"",null);
            marks.removeIf(key->items.stream().noneMatch(m->m.id.equals(key)));
            if (items.isEmpty()) {
                ui.icon(null,"(empty)","",null);
                ui.soft("",null,"");
                return;
            }
            ui.soft("Options",()->{
                Mail mail=items.get(ui.selection());
                List<Mail> batch=new ArrayList<>();
                for (Mail m:items) if (marks.contains(m.id)) batch.add(m);
                ui.compact(template?"Text template":mail.title(),()->{
                    if (!batch.isEmpty()) {
                        ui.item("View message",()->view(mail));
                        if (batch.stream().noneMatch(m->m.original)) {
                            choice("Delete marked",()->delete(batch,false));
                            if (!template) choice("Move marked",()->move(batch,false));
                        }
                        choice("Unmark all",()->{marks.clear();ui.refresh();});
                        return;
                    }
                    if (template) {
                        ui.item("View",()->view(mail));
                        if (mail.original) {
                            for (String action:new String[]{"Delete","Use detail","Rename","Message details"}) ui.disabled(action);
                        } else {
                            choice("Delete",()->delete(Arrays.asList(mail),false));
                            ui.item("Use detail",()->details(mail.text));
                            choice("Rename",()->rename(mail));
                            ui.item("Message details",()->info(mail));
                        }
                    } else actions(mail,false);
                    choice("New message",comms::compose);
                    choice("Mark",()->{marks.add(mail.id);ui.refresh();});
                    choice("Mark all",()->{for (Mail m:items) marks.add(m.id);ui.refresh();});
                });
            },draft?"Edit":template?"Use":"Open");
            for (Mail m:items) {
                ui.icon(m.icon(),m.title(),template?"Text template":Comms.preview(m.text),()->{
                    if (!marks.isEmpty()) {
                        if (!marks.add(m.id)) marks.remove(m.id);
                        ui.refresh();
                    } else if (template) { ui.back();use.accept(m.text); }
                    else if (draft) comms.editDraft(m.id,m.number,m.text);
                    else openMessage(m);
                });
                if (!marks.isEmpty() && ui instanceof Home home)
                    home.page().rows.get(home.page().rows.size()-1).checked=marks.contains(m.id);
            }
        });
    }

    private void rename(Mail mail) {
        prompt("Rename","Template name:",mail.name,value->{
            JSONArray list=read(ITEMS);
            for (int i=0;i<list.length();i++) {
                JSONArray r=list.optJSONArray(i);
                if (r!=null && mail.id.equals(r.optString(7))) {
                    try { r.put(0,value); } catch (JSONException invalid) { return; }
                    ui.prefs().edit().putString(ITEMS,list.toString()).apply();
                    ui.refresh();
                    return;
                }
            }
        });
    }
    private void delete(List<Mail> rows,boolean opened) {
        ui.confirm(rows.size()==1?"Delete message?":"Delete "+rows.size()+" messages?",()->{
            if (opened) ui.back();
            update(rows,null);
        });
    }
    private void move(List<Mail> rows,boolean opened) {
        pickFolder("Move to folder",rows.get(0).folder,name->{
            if (opened) ui.back();
            update(rows,name);
        });
    }
    private void view(Mail mail) {
        ui.panel(new MessageView(ui,TEMPLATES.equals(mail.folder)?"Text template":mail.title(),
                "","",mail.text,"",null,null,null));
    }
    private void info(Mail mail) {
        MessageInfo.message(ui,mail.name,!mail.outgoing,"Saved",mail.time,mail.text,mail.legacyDate);
    }
    private void openMessage(Mail mail) {
        String number=CommsDial.normalize(mail.number);
        boolean reply=!mail.outgoing && Comms.smsNumber(number);
        ui.panel(new MessageView(ui,mail.title(),"","",mail.text,mail.outgoing?"Send":reply?"Reply":"Forward",
                ()->{ if (mail.outgoing) comms.compose(number,mail.text);
                      else if (reply) comms.write(number); else comms.forward(mail.text); },
                ()->ui.options(()->actions(mail,true)),null));
    }
    private void actions(Mail m,boolean opened) {
        boolean draft=DRAFTS.equals(m.folder);
        String dial=CommsDial.normalize(m.number);
        if (m.outgoing) choice("Send",()->comms.compose(dial,m.text));
        else {
            if (Comms.smsNumber(dial)) choice("Reply",()->comms.write(dial));
            choice("Forward",()->comms.forward(m.text));
        }
        if (draft) ui.item("View",()->view(m));
        choice("Delete",()->delete(Arrays.asList(m),opened));
        if (!draft) choice("Edit",()->comms.compose(m.outgoing?dial:"",m.text));
        choice("Move",()->move(Arrays.asList(m),opened));
        choice("Use detail",()->details(m.text));
        if (opened) choice("Copy to Calendar",()->calendar(m.text));
        choice("Copy as template",()->template(m.text));
        ui.item("Message details",()->info(m));
    }

    void calendar(String text) {
        ui.confirm("Copy message to today's Calendar?",()->{
            String key=OrgCalendar.keyFor(LocalDate.now());
            JSONArray list=read(key);
            list.put(new JSONArray().put(text).put(-1).put(5));
            ui.prefs().edit().putString(key,list.toString()).apply();
            ui.note("Note copied");
        });
    }

    void details(String text) {
        Set<String> numbers=new LinkedHashSet<>();
        Matcher matcher=Pattern.compile("(?<![A-Za-z0-9])\\+?[0-9][0-9 ().-]{1,61}[0-9](?![A-Za-z0-9])").matcher(text);
        while (matcher.find()) {
            String number=CommsDial.normalize(matcher.group());
            if (Comms.smsNumber(number)) numbers.add(number);
        }
        if (numbers.isEmpty()) { ui.note("No numbers found"); return; }
        ui.compact("Use detail",()->{for (String number:numbers) ui.item(number,()->comms.dial(number));});
    }
}
