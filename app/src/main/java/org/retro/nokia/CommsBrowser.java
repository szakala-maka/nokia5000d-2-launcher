package org.retro.nokia;

import android.Manifest;
import android.content.ContentValues;
import android.content.ContentUris;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.provider.CallLog.Calls;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.GroupMembership;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.Data;
import android.provider.ContactsContract.Groups;
import android.provider.Telephony.Sms;
import android.text.InputType;
import android.view.KeyEvent;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.HashMap;
import static org.retro.nokia.Ui.Layout;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Provider reads are scoped to a menu. Only an explicit selection leaves the browser. */
final class CommsBrowser {
    private int contactRevision, smsRevision;
    static final String SURNAME_FIRST = "comms.surnameFirst";
    private final Ui ui;
    private final Comms comms;
    private final ContactActions contacts;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private CancellationSignal active;

    CommsBrowser(Ui ui, Comms comms) {
        this.ui = ui;
        this.comms = comms;
        contacts = new ContactActions(ui, comms, () -> contactRevision++);
    }

    private android.database.ContentObserver observer;
    private CancellationSignal countToken;

    void monitor(boolean enabled) {
        if (countToken!=null) countToken.cancel();
        if (observer!=null) {
            ui.activity().getContentResolver().unregisterContentObserver(observer);
            observer=null;
        }
        if (!enabled || !granted(Manifest.permission.READ_SMS)) {
            comms.unread=0;
            return;
        }
        smsRevision++; // Reload messages that changed while the observer was paused.
        observer=new android.database.ContentObserver(new Handler(Looper.getMainLooper())) {
            @Override public void onChange(boolean selfChange) {
                if (observer!=this) return;
                smsRevision++;
                countUnread();
            }
        };
        try {
            ui.activity().getContentResolver().registerContentObserver(Sms.CONTENT_URI,true,observer);
        } catch (RuntimeException unavailable) { observer=null; }
        countUnread();
    }

    private void countUnread() {
        if (worker.isShutdown()) return;
        if (countToken!=null) countToken.cancel();
        CancellationSignal token=countToken=new CancellationSignal();
        Handler main=new Handler(Looper.getMainLooper());
        Runnable timeout=token::cancel;
        main.postDelayed(timeout,8000);
        worker.execute(()->{
            int total=0;
            try (Cursor c=ui.activity().getContentResolver().query(Sms.Inbox.CONTENT_URI,
                    new String[]{Sms._ID},Sms.READ+" = 0",null,null,token)) {
                if (c!=null) total=c.getCount();
            } catch (RuntimeException unavailable) { /* revoked or no provider */ }
            main.removeCallbacks(timeout);
            int unread=total;
            main.post(()->{
                if (worker.isShutdown() || token.isCanceled() || countToken!=token) return;
                comms.unread=unread;
                ui.refreshMenu("Messaging");
                ui.refreshMenu("Inbox");
                ui.repaint();
            });
        });
    }

    void close() {
        monitor(false);
        if (active != null) active.cancel();
        worker.shutdownNow();
    }

    private static String value(Cursor cursor, int index) {
        return cursor.isNull(index) ? "" : cursor.getString(index);
    }

    private String date(long millis) {
        return CallHistory.date(ui,millis);
    }

    void saveContact(String number) {
        edit(new ContactEditor.Entry(number == null ? "" : number, 0, 0, 0, null));
    }

    private void edit(ContactEditor.Entry entry) {
        new ContactEditor(ui, worker, () -> contactRevision++, entry).open();
    }

    void contactNumber(ContactActions.Contact contact,Consumer<String> open) {
        if (!(ui instanceof Home home) || worker.isShutdown() || !granted(Manifest.permission.READ_CONTACTS)) {
            ui.note("Contact unavailable"); return;
        }
        Home.Page source=home.page();
        if (active!=null) active.cancel();
        CancellationSignal token=active=new CancellationSignal();
        Handler main=new Handler(Looper.getMainLooper());
        Runnable timeout=()->{
            token.cancel();
            if (source==home.page()) ui.note("Contact unavailable");
        };
        main.postDelayed(timeout,8000);
        worker.execute(()->{
            SmsRecipient result=new SmsRecipient(contact.name);
            try {
                scan(token,Phone.CONTENT_URI,new String[]{Phone.NUMBER,Phone.TYPE},
                        Phone.CONTACT_ID+"=? AND "+Phone.LOOKUP_KEY+"=?",new String[]{contact.id,contact.key},
                        Phone.IS_SUPER_PRIMARY+" DESC, "+Phone._ID+" ASC",c->{
                            result.add(value(c,0),phoneArt(c.getInt(1),false),phoneArt(c.getInt(1),true));
                            return true;
                        });
            } catch (RuntimeException unavailable) { result.numbers.clear(); }
            main.removeCallbacks(timeout);
            main.post(()->{
                if (token.isCanceled() || source!=home.page() || home.isDestroyed()) return;
                active=null;
                if (result.numbers.isEmpty() || !granted(Manifest.permission.READ_CONTACTS))
                    ui.note("No numbers found");
                else if (result.numbers.size()==1) open.accept(result.numbers.get(0).value());
                else ui.panel(new RecipientNumbers(ui,result,open));
            });
        });
    }

    // The SMS Match list has Select instead of Details and no calling shortcut.
    void matchRecipient(String typed,boolean detail,java.util.function.BiConsumer<String,String> picked) {
        boolean surname=ui.prefs().getBoolean(SURNAME_FIRST,false);
        new Page("Names",Manifest.permission.READ_CONTACTS,"Contacts",null) {
            boolean initial=true, single;
            @Override Layout layout() { return Layout.NAMES; }
            @Override String center() { return "Select"; }
            @Override boolean picker() { return true; }
            @Override void filterChanged() { initial=false; }

            void choose(SmsRecipient recipient) {
                if (!granted(permission)) { ui.note("Access unavailable"); return; }
                Consumer<String> finish=value->{ui.back();picked.accept(recipient.name,value);};
                if (detail) {
                    ui.menu("Contact details",()->{
                        ui.layout(Layout.CARD,recipient.name,null);
                        ui.soft("",null,"Select");
                        int idx=0;
                        for (SmsRecipient.Number n:recipient.numbers) {
                            ui.icon(idx++==0?n.primaryIcon():n.icon(),n.value(),"",()->{ui.back();finish.accept(n.value());});
                        }
                        ui.icon("art/contact-name.png",recipient.name,"",()->{ui.back();finish.accept(recipient.name);});
                    });
                } else if (recipient.numbers.size()==1) finish.accept(recipient.numbers.get(0).value());
                else ui.panel(new RecipientNumbers(ui,recipient,finish));
            }

            @Override void configure() {
                if (!initial || result==null) return;
                initial=false;
                if (single && result.rows.size()==1 && ui instanceof Home home) {
                    Home.Page list=home.page();
                    Row only=result.rows.get(0);
                    home.screen.post(()->{
                        if (home.page()==list && !home.isDestroyed() && !inline && result!=null
                                && result.rows.size()==1 && result.rows.get(0)==only) only.open.run();
                    });
                }
            }

            @Override void query(CancellationSignal token,HistoryQuery<Row> page) {
                String display=surname?Phone.DISPLAY_NAME_ALTERNATIVE:Phone.DISPLAY_NAME_PRIMARY;
                String sort=surname?Phone.SORT_KEY_ALTERNATIVE:Phone.SORT_KEY_PRIMARY;
                // Keep one page of potential matches and one fallback page for a miss.
                int limit=(this.page+1)*HistoryQuery.SIZE+1;
                var directory=new java.util.LinkedHashMap<Long,SmsRecipient>();
                var matches=new java.util.LinkedHashMap<Long,SmsRecipient>();
                HistoryQuery<String> prefix=initial?SmsRecipient.prefix(typed):null;
                boolean match=prefix!=null;
                scan(token,Phone.CONTENT_URI,new String[]{display,Phone.NUMBER,Phone.TYPE,Phone.CONTACT_ID},
                        null,null,sort+" ASC, "+Phone.IS_SUPER_PRIMARY+" DESC, "+Phone._ID+" ASC",c->{
                    String name=value(c,0);
                    if (page.prefixOnly && !page.prefix(value(c,1),name)) return true;
                    boolean found=match && prefix.prefix("",name);
                    var candidates=found?matches:directory;
                    long id=c.getLong(3);
                    if (candidates.size()>=limit && !candidates.containsKey(id)) return match && !found;
                    SmsRecipient item=candidates.computeIfAbsent(id,key->new SmsRecipient(name));
                    item.add(value(c,1),phoneArt(c.getInt(2),false),phoneArt(c.getInt(2),true));
                    if (item.numbers.isEmpty()) candidates.remove(id);
                    return true;
                });
                single=matches.size()==1 && matches.values().iterator().next().numbers.size()==1;
                if (!matches.isEmpty() && !single) page.initialSearch=typed;
                for (SmsRecipient r:(matches.isEmpty()?directory:matches).values()) {
                    if (r.numbers.isEmpty()) continue;
                    String name=r.name.isEmpty()?r.numbers.get(0).value():r.name;
                    if (!page.add(()->new Row(name,"",()->choose(r)))) break;
                }
            }
        }.open();
    }

    void names(String filter, Consumer<String> picked) {
        phones("Names", filter, picked, null);
    }

    private void phones(String title, String filter, Consumer<String> picked, String contactId) {
        boolean surname = ui.prefs().getBoolean(SURNAME_FIRST, false);
        new Page(title, Manifest.permission.READ_CONTACTS, "Contacts", "Find contact") {
            { search = filter == null ? "" : filter; }
            boolean starred;
            final boolean directory=contactId==null && picked==null;
            final ContactActions.Marks marks = new ContactActions.Marks();
            @Override void filterChanged() { marks.setAll(false); }
            @Override String icon(Row row) {
                return directory ? marks.icon(row.contact.markKey()) : row.icon;
            }
            @Override Layout layout() { return directory?Layout.NAMES:Layout.MESSAGES; }
            @Override String center() { return directory?"Details":"Select"; }
            @Override void toolsForRow(Row row) {
                if (!directory) return;
                contacts.names(this::option, row == null ? null : row.contact, marks);
                if (row != null) option("Call",row.call);
            }

            @Override void tools() {
                if (contactId == null) {
                    option(starred ? "All names" : "Favourites", () -> {
                        starred = !starred;
                        filterChanged();
                        go(0);
                    });
                }
            }

            @Override void query(CancellationSignal token, HistoryQuery<Row> page) {
                String name = surname ? Phone.DISPLAY_NAME_ALTERNATIVE : Phone.DISPLAY_NAME_PRIMARY;
                String sort = surname ? Phone.SORT_KEY_ALTERNATIVE : Phone.SORT_KEY_PRIMARY;
                HashSet<String> seen=new HashSet<>();
                scan(token, Phone.CONTENT_URI, new String[]{name, Phone.NUMBER, Phone._ID, Phone.TYPE,
                        Phone.LABEL, Phone.CONTACT_ID, Phone.LOOKUP_KEY}, contactId != null ? Phone.CONTACT_ID + " = ?" :
                        starred ? Phone.STARRED + " = 1" : null, contactId == null ? null : new String[]{contactId},
                        sort + " ASC, " + Phone.IS_SUPER_PRIMARY+" DESC, "+Phone._ID + " ASC", directory?0:page.takeOffset(), c -> {
                    String number = value(c, 1), display = value(c, 0);
                    if (directory && page.prefixOnly ? !page.prefix(number,display) : !page.person(number, display)) return true;
                    String owner=value(c,5);
                    if (directory && !seen.add(owner)) return true;
                    return page.add(() -> {
                        String label = display.isEmpty() ? number : display;
                        Row row = new Row(directory?null:phoneArt(c.getInt(3),false),label,number,
                                ()->comms.call(CommsDial.normalize(number)), () -> {
                            if (picked == null) person(owner,number);
                            else if (Comms.smsNumber(CommsDial.normalize(number))) {
                                ui.back();
                                picked.accept(number);
                            } else ui.note("Invalid phone number");
                        });
                        if (directory) {
                            String key = value(c,6);
                            row.contact = new ContactActions.Contact(label,number,key,owner,
                                    ContactsContract.Contacts.getLookupUri(c.getLong(5),key));
                        }
                        return row;
                    });
                });
            }
        }.open();
    }

    private String phoneLabel(Cursor c, int type, int label) {
        return Phone.getTypeLabel(ui.activity().getResources(), c.getInt(type), value(c, label)).toString();
    }

    void groups() {
        new Page("Groups", Manifest.permission.READ_CONTACTS, "Contacts", "Find group") {
            @Override void query(CancellationSignal token, HistoryQuery<Row> page) {
                scan(token, Groups.CONTENT_URI, new String[]{Groups._ID, Groups.TITLE},
                        Groups.DELETED + " = 0", null, Groups.TITLE + " ASC, " + Groups._ID + " ASC", c -> {
                    String id = value(c, 0), title = value(c, 1);
                    return !page.person("", title) || page.add(() ->
                            new Row(title, "", () -> members(id, title)));
                });
            }
        }.open();
    }

    private void members(String id, String group) {
        boolean surname = ui.prefs().getBoolean(SURNAME_FIRST, false);
        new Page(group, Manifest.permission.READ_CONTACTS, "Contacts", "Find contact") {
            @Override void query(CancellationSignal token, HistoryQuery<Row> page) {
                String display = surname ? Data.DISPLAY_NAME_ALTERNATIVE : Data.DISPLAY_NAME_PRIMARY;
                HashSet<String> seen = new HashSet<>();
                scan(token, Data.CONTENT_URI, new String[]{display, Data.CONTACT_ID},
                        Data.MIMETYPE + " = ? AND " + GroupMembership.GROUP_ROW_ID + " = ?",
                        new String[]{GroupMembership.CONTENT_ITEM_TYPE, id},
                        display + " ASC, " + Data.CONTACT_ID + " ASC", c -> {
                    String name = value(c, 0), contactId = value(c, 1);
                    return !seen.add(contactId) || !page.person("", name) || page.add(() ->
                            new Row(name, "Phone numbers", () -> phones(name, "", null, contactId)));
                });
            }
        }.open();
    }

    private static String phoneArt(int type,boolean primary) {
        int base=switch(type) {
            case Phone.TYPE_HOME -> 660;
            case Phone.TYPE_WORK -> 667;
            case Phone.TYPE_MOBILE -> 662;
            default -> 665;
        };
        return "art/"+(base+(primary?1:0))+".png";
    }

    private void person(String id,String preferred) {
        boolean surname=ui.prefs().getBoolean(SURNAME_FIRST,false);
        new Page("Contact details", Manifest.permission.READ_CONTACTS, "Contacts", null) {
            final java.util.ArrayList<ContactEditor.Entry> entries=new java.util.ArrayList<>();
            String heading="";
            @Override Layout layout() { return Layout.CARD; }
            @Override String center() { return "Call"; }
            @Override String heading() { return heading; }
            @Override void toolsForRow(Row row) {
                if (entries.isEmpty() || row==null) return;
                int at=result.rows.indexOf(row);
                if (at < 0) return;
                boolean name = at == entries.size();
                int index = name ? 0 : at;
                ContactEditor.Entry entry = entries.get(index);
                contacts.details(this::option, result.rows.get(index).contact, name, () -> edit(entry), row.view);
            }

            @Override void query(CancellationSignal token, HistoryQuery<Row> page) {
                entries.clear();
                String display=surname?Phone.DISPLAY_NAME_ALTERNATIVE:Phone.DISPLAY_NAME_PRIMARY;
                scan(token, Phone.CONTENT_URI, new String[]{display, Phone.NUMBER,
                        Phone.CONTACT_ID, Phone.LOOKUP_KEY, Phone.TYPE, Phone.LABEL, Phone._ID,
                        Phone.RAW_CONTACT_ID, Phone.DATA_VERSION}, Phone.CONTACT_ID + " = ?", new String[]{id},
                        Phone.IS_SUPER_PRIMARY+" DESC, "+Phone._ID+" ASC", c -> {
                    String name=value(c,0),number=value(c,1);
                    if (page.rows.isEmpty()) heading=name.isEmpty()?number:name;
                    Uri uri=ContactsContract.Contacts.getLookupUri(c.getLong(2),value(c,3));
                    ContactEditor.Entry entry=new ContactEditor.Entry(number,c.getLong(6),c.getLong(7),c.getLong(8),uri);
                    entry.loadName(ui.activity().getContentResolver(),token);
                    Runnable call=()->comms.call(CommsDial.normalize(number));
                    boolean primary=number.equals(preferred);
                    int at=primary?0:entries.size();
                    entries.add(at,entry);
                    Row row = new Row(phoneArt(c.getInt(4),primary),number,phoneLabel(c,4,5),call,call);
                    row.contact = new ContactActions.Contact(heading,number,value(c,3),id,uri);
                    row.view = () -> view(row.icon,number);
                    page.rows.add(at,row);
                    return true;
                });
                if (!page.rows.isEmpty()) {
                    Row name = new Row("art/contact-name.png",heading,"",page.rows.get(0).call,
                            () -> view("art/contact-name.png",heading));
                    name.view = name.open;
                    page.rows.add(name);
                }
            }
            void view(String icon, String label) {
                ui.compact(heading, () -> {
                    ui.layout(Layout.NAMES,"",null);
                    ui.icon(icon,label,"",ui::back);
                    ui.soft("",null,"");
                });
            }
        }.open();
    }

    private void actions(List<Row> rows, String address, boolean save) {
        String number = CommsDial.normalize(address);
        if (number.isEmpty() || number.equals("+")) return;
        rows.add(new Row("Call", number, () -> comms.call(number)));
        if (Comms.smsNumber(number)) rows.add(new Row("Write message", number, () -> comms.write(number)));
        rows.add(new Row("Edit number", number, () -> comms.dial(number)));
        if (save && Comms.smsNumber(number)) {
            rows.add(new Row("Save contact", number, () -> saveContact(number)));
            rows.add(new Row("Find in contacts", number, () -> names(number, null)));
        }
    }

    private void actions(String address) {
        List<Row> rows = new java.util.ArrayList<>();
        actions(rows, address, true);
        for (Row row : rows) ui.item(row.label, row.detail, row.open);
    }

    void messages(boolean sent) {
        messages(sent ? "Sent items" : "Inbox", sent ? Sms.Sent.CONTENT_URI : Sms.Inbox.CONTENT_URI, null, false);
    }

    void outbox() {
        messages("Outbox", Sms.CONTENT_URI, Sms.TYPE + " IN (" + Sms.MESSAGE_TYPE_OUTBOX + ","
                + Sms.MESSAGE_TYPE_QUEUED + "," + Sms.MESSAGE_TYPE_FAILED + ")", false);
    }

    void reports() {
        messages("Delivery reports", Sms.Sent.CONTENT_URI, Sms.STATUS + " >= 0", true);
    }

    private static String smsType(int type) {
        return switch (type) {
            case Sms.MESSAGE_TYPE_INBOX -> "Received";
            case Sms.MESSAGE_TYPE_SENT -> "Sent";
            case Sms.MESSAGE_TYPE_QUEUED -> "Queued";
            case Sms.MESSAGE_TYPE_FAILED -> "Failed";
            default -> "Outbox";
        };
    }

    private static String delivery(int status) {
        if (status == Sms.STATUS_COMPLETE) return "Delivered";
        if (status == Sms.STATUS_PENDING) return "Pending";
        if (status == Sms.STATUS_FAILED) return "Failed";
        return "Status " + status;
    }

    private void messages(String title, Uri uri, String selection, boolean reports) {
        boolean inbox = uri.equals(Sms.Inbox.CONTENT_URI);
        new Page(title, Manifest.permission.READ_SMS, "Messages", "Find message") {
            boolean unread;
            // Keep selection scoped to the current provider page. Never batch-delete device SMS.
            final HashSet<Long> marked=new HashSet<>();
            Long restoreId;
            @Override void go(int index) { restoreId=null; marked.clear(); super.go(index); }
            @Override void beforeReload() {
                Row current=selected();
                if (current!=null) restoreId=current.message.id;
            }
            @Override void configure() {
                if (result==null) return;
                marked.removeIf(id->result.rows.stream().noneMatch(r->r.message.id==id));
                if (restoreId!=null && ui instanceof Home home) {
                    for (int i=0;i<result.rows.size();i++) {
                        if (result.rows.get(i).message.id==restoreId) {
                            home.page().selected=i;
                            break;
                        }
                    }
                    restoreId=null;
                }
            }
            @Override void drawRow(Row row) {
                if (marked.isEmpty()) { super.drawRow(row); return; }
                long id=row.message.id;
                ui.icon(row.icon,row.label,row.detail,()->{
                    if (!marked.add(id)) marked.remove(id);
                    ui.refresh();
                });
                if (ui instanceof Home h) h.page().rows.get(h.page().rows.size()-1).checked=marked.contains(id);
            }
            @Override boolean selectionActions(Row row) {
                if (row==null || marked.isEmpty()) return false;
                option("View message",row.open);
                option("Save marked",()->{
                    if (!granted(permission) || result==null) { ui.note("Access unavailable"); return; }
                    List<MessageFolders.Copy> copies=new java.util.ArrayList<>();
                    for (Row r:result.rows) {
                        Message m=r.message;
                        if (marked.contains(m.id)) copies.add(new MessageFolders.Copy(m.who,m.address,
                                m.body,m.timestamp,!"Received".equals(m.state)));
                    }
                    comms.mail.pickFolder("Save to folder","",name->{
                        if (granted(permission)) comms.mail.saveCopies(name,copies);
                    });
                });
                option("Unmark all",()->{marked.clear();ui.refresh();});
                return true;
            }
            @Override void trailingActions(Row row) {
                if (row==null) return;
                option("Mark",()->{marked.add(row.message.id);ui.refresh();});
                option("Mark all",()->{
                    if (result!=null) for (Row r:result.rows) marked.add(r.message.id);
                    ui.refresh();
                });
            }
            @Override Layout layout() { return Layout.MESSAGES; }
            @Override String center() { return "Open"; }
            @Override void toolsForRow(Row row) {
                if (row!=null && row.message!=null) row.message.actions(false);
                if (row!=null) option("Open",row.open);
            }

            @Override void tools() {
                if (inbox) option(unread ? "All messages" : "Unread only", () -> {
                    unread = !unread;
                    go(0);
                });
                option("Create message", () -> comms.write(""));
            }

            @Override void query(CancellationSignal token, HistoryQuery<Row> page) {
                HashMap<String,String> names=new HashMap<>();
                scan(token, uri, new String[]{Sms.ADDRESS, Sms.BODY, Sms.DATE, Sms.TYPE, Sms.STATUS,
                        Sms._ID, Sms.READ}, unread ? Sms.READ + " = 0" : selection, null,
                        Sms.DATE + " DESC, " + Sms._ID + " DESC", page.takeOffset(), c -> {
                    String address = value(c, 0), body = value(c, 1);
                    if (!page.matches(address, body)) return true;
                    return page.add(() -> {
                        long timestamp = c.getLong(2);
                        String time = date(timestamp);
                        int status = c.isNull(4) ? Sms.STATUS_NONE : c.getInt(4);
                        String state = reports ? delivery(status) : smsType(c.getInt(3));
                        String detail = selection == null ? Comms.preview(body) : state + "  " + time;
                        Message message = new Message(c.getLong(5), address, body, timestamp, state,
                                inbox && c.getInt(6) == 0);
                        int icon=reports?505:switch(c.getInt(3)) {
                            case Sms.MESSAGE_TYPE_INBOX -> message.unread?469:470;
                            case Sms.MESSAGE_TYPE_SENT -> 471;
                            case Sms.MESSAGE_TYPE_FAILED -> 473;
                            default -> 472;
                        };
                        message.who=names.computeIfAbsent(message.who,key->contactName(key,token));
                        String label=address.isEmpty()?MessageInfo.day(ui,timestamp):message.who;
                        Row row=new Row("art/"+icon+".png",label,detail,message.call(),message::open);
                        row.message=message;
                        return row;
                    });
                });
            }
        }.open();
    }

    private String contactName(String address,CancellationSignal token) {
        if (!granted(Manifest.permission.READ_CONTACTS) || !Comms.smsNumber(CommsDial.normalize(address)))
            return address;
        Uri uri=Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI,Uri.encode(address));
        try (Cursor c=ui.activity().getContentResolver().query(uri,
                new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME},null,null,null,token)) {
            if (c!=null && c.moveToFirst() && !value(c,0).isEmpty()) return value(c,0);
        } catch (RuntimeException unavailable) { token.throwIfCanceled(); }
        return address;
    }

    private boolean defaultSms() {
        return SmsTransport.isDefault(ui.activity());
    }

    private final class Message {
        final long id, timestamp;
        final String address, body, time, state;
        String who;
        MessageView reader;
        boolean unread, marking, deleted;

        Message(long id, String address, String body, long timestamp, String state, boolean unread) {
            this.id = id;
            this.address = address;
            this.body = body;
            this.who = address.isEmpty() ? "Unknown" : address;
            this.timestamp = timestamp;
            this.time = date(timestamp);
            this.state = state;
            this.unread = unread;
        }

        Runnable call() {
            String number=CommsDial.normalize(address);
            return Comms.smsNumber(number)?()->comms.call(number):null;
        }

        String heading() {
            return address.isEmpty() && !body.trim().isEmpty()?Comms.preview(body):who;
        }

        void open() {
            if (deleted || !granted(Manifest.permission.READ_SMS)) { ui.note("Access unavailable"); return; }
            String number=CommsDial.normalize(address);
            boolean reply="Received".equals(state) && Comms.smsNumber(number);
            reader=new MessageView(ui,heading(),"","",body,reply?"Reply":"Forward",
                    reply?()->comms.write(number):()->comms.forward(body),this::options,call());
            ui.panel(reader);
            if (unread && defaultSms()) markRead();
        }

        void option(String label,Runnable action) {
            ui.item(label,()->{ ui.back(); if (!deleted && granted(Manifest.permission.READ_SMS)) action.run(); });
        }

        void options() {
            if (deleted) { ui.note("Message deleted"); return; }
            ui.options(()->actions(true));
        }

        void actions(boolean opened) {
            String number=CommsDial.normalize(address);
            boolean incoming="Received".equals(state);
            boolean reply=Comms.smsNumber(number);
            if (incoming && reply) {
                option("Reply",()->comms.write(number));
                option("Reply as",()->ui.compact("Reply as",()->{
                    ui.item("Text message",()->{ui.back();comms.write(number);});
                    ui.disabled("Multimedia msg.");
                }));
            }
            if (defaultSms() && (incoming || "Sent".equals(state)))
                option("Delete",()->ui.confirm("Delete this SMS?\n"+who+"\n"+time,this::delete));
            else ui.disabled("Delete");
            if (call()!=null) option(incoming?"Call sender":"Call",call());
            option("Use detail",()->comms.mail.details(body));
            option("Forward",()->comms.forward(body));
            option("Edit",()->comms.compose(incoming?"":reply?number:"",body));
            option("Save message",()->comms.mail.pickFolder("Save to folder","",name->
                    comms.mail.save(name,who,address,body,timestamp,!incoming)));
            if (opened) option("Copy to Calendar",()->comms.mail.calendar(body));
            option("Copy as template",()->comms.mail.template(body));
            ui.item("Message details",()->MessageInfo.message(ui,who.equals(address)?who:who+"\n"+address,
                    incoming,state,timestamp,body,""));
            if (!opened) option("New message",comms::compose);
            if (!opened && call()!=null) {
                option("Save contact",()->saveContact(number));
                option("Edit number",()->comms.dial(number));
                option("Find in contacts",()->names(number,null));
            }
        }

        private void delete() {
            if (worker.isShutdown() || deleted) return;
            if (marking) { ui.note("Please try again"); return; }
            marking=true;
            Handler main=new Handler(Looper.getMainLooper());
            worker.execute(()->{
                boolean removed=false;
                try {
                    if (defaultSms() && granted(Manifest.permission.READ_SMS)) {
                        Uri row=ContentUris.withAppendedId(Sms.CONTENT_URI,id);
                        int folder="Received".equals(state)?Sms.MESSAGE_TYPE_INBOX:Sms.MESSAGE_TYPE_SENT;
                        removed=ui.activity().getContentResolver().delete(row,
                                Sms.DATE+"=? AND "+Sms.TYPE+"=? AND "+Sms.LOCKED+"=0",
                                new String[]{Long.toString(timestamp),Integer.toString(folder)})==1;
                    }
                } catch (RuntimeException unavailable) { /* Role or provider changed. */ }
                boolean ok=removed;
                main.post(()->{
                    if (worker.isShutdown()) return;
                    deleted=ok;
                    marking=false;
                    smsRevision++;
                    ui.refresh();
                    if (ok && ui instanceof Home home && home.page()!=null && home.page().panel==reader)
                        ui.back();
                    ui.note(ok?"Message deleted":"Message not deleted");
                });
            });
        }

        void markRead() {
            if (worker.isShutdown() || marking || !unread) return;
            marking = true;
            Handler main = new Handler(Looper.getMainLooper());
            worker.execute(() -> {
                boolean updated = false;
                try {
                    if (defaultSms() && granted(Manifest.permission.READ_SMS)) {
                        ContentValues values = new ContentValues();
                        values.put(Sms.READ, 1);
                        values.put(Sms.SEEN, 1);
                        updated = ui.activity().getContentResolver().update(
                                ContentUris.withAppendedId(Sms.CONTENT_URI, id), values,
                                Sms.TYPE + " = ? AND " + Sms.READ + " = 0 AND " + Sms.DATE + " = ?",
                                new String[]{Integer.toString(Sms.MESSAGE_TYPE_INBOX),
                                        Long.toString(timestamp)}) == 1;
                    }
                } catch (RuntimeException revoked) {
                    // Android may change the default role while this message is open.
                }
                boolean ok = updated;
                main.post(() -> {
                    if (worker.isShutdown()) return;
                    marking = false;
                    smsRevision++;
                    if (ok) unread = false;
                    else ui.note("Not marked as read");
                    ui.refresh();
                });
            });
        }
    }

    void recipients() {
        new Page("Msg. recipients", Manifest.permission.READ_SMS, "Messages", "Find recipient") {
            @Override void query(CancellationSignal token, HistoryQuery<Row> page) {
                HashSet<String> seen = new HashSet<>();
                scan(token, Sms.Sent.CONTENT_URI, new String[]{Sms.ADDRESS, Sms.DATE}, null, null,
                        Sms.DATE + " DESC, " + Sms._ID + " DESC", c -> {
                    String address = value(c, 0);
                    String number = CommsDial.normalize(address);
                    if (address.isEmpty() || !seen.add(number.isEmpty() ? address : number)
                            || !page.matches(address, "")) return true;
                    return page.add(() -> {
                        String time = date(c.getLong(1));
                        return new Row(address, time, () -> ui.menu("Recipient", () -> {
                            ui.item("Details", address, () -> ui.info("Recipient", address + "\n" + time));
                            actions(address);
                        }));
                    });
                });
            }
        }.open();
    }

    private static String direction(int type) {
        switch (type) {
            case Calls.MISSED_TYPE: return "Missed";
            case Calls.OUTGOING_TYPE: return "Dialled";
            case Calls.INCOMING_TYPE: return "Received";
            case Calls.REJECTED_TYPE: return "Rejected";
            case Calls.BLOCKED_TYPE: return "Blocked";
            default: return "Call";
        }
    }

    void messageLog() {
        new Page("Message log", Manifest.permission.READ_SMS, "Messages", null) {
            @Override void query(CancellationSignal token, HistoryQuery<Row> page) {
                int[] counts = new int[2];
                scan(token, Sms.CONTENT_URI, new String[]{Sms.TYPE},
                        Sms.TYPE + " IN (" + Sms.MESSAGE_TYPE_SENT + "," + Sms.MESSAGE_TYPE_INBOX + ")",
                        null, null, c -> {
                    counts[c.getInt(0) == Sms.MESSAGE_TYPE_SENT ? 0 : 1]++;
                    return true;
                });
                String scope = (counts[0] + counts[1]) + " SMS";
                String details = scope + "\nSent: " + counts[0] + "\nReceived: " + counts[1];
                page.rows.add(new Row("SMS counts", scope, () -> ui.info("Message log", details)));
                page.rows.add(new Row("Sent items", Integer.toString(counts[0]), () -> messages(true)));
                page.rows.add(new Row("Inbox", Integer.toString(counts[1]), comms::inbox));
            }
        }.open();
    }

    private static String durationText(long seconds) {
        return seconds / 60 + " min " + seconds % 60 + " sec";
    }

    void duration() {
        new Page("Call duration", Manifest.permission.READ_CALL_LOG, "Call log", null) {
            @Override void query(CancellationSignal token, HistoryQuery<Row> page) {
                class Totals { long total, dialled, received, last, count; }
                Totals t = new Totals();
                scan(token, Calls.CONTENT_URI, new String[]{Calls.TYPE, Calls.DURATION}, null, null,
                        Calls.DATE + " DESC, " + Calls._ID + " DESC", c -> {
                    long seconds = c.getLong(1);
                    if (t.count++ == 0) t.last = seconds;
                    t.total += seconds;
                    if (c.getInt(0) == Calls.OUTGOING_TYPE) t.dialled += seconds;
                    if (c.getInt(0) == Calls.INCOMING_TYPE) t.received += seconds;
                    return true;
                });
                if (t.count == 0) return;
                String scope = t.count + (t.count == 1 ? " call" : " calls");
                String details = scope + "\nTotal: " + durationText(t.total) + "\nDialled: "
                        + durationText(t.dialled) + "\nReceived: " + durationText(t.received);
                page.rows.add(new Row(scope, durationText(t.total), () -> ui.info("Call duration", details)));
                page.rows.add(new Row("Last call", durationText(t.last), () -> history("Call log", 0)));
                page.rows.add(new Row("Dialled numbers", durationText(t.dialled),
                        () -> history("Dialled numbers", Calls.OUTGOING_TYPE)));
                page.rows.add(new Row("Received calls", durationText(t.received),
                        () -> history("Received calls", Calls.INCOMING_TYPE)));
            }
        }.open();
    }

    void history(String title, int filter) {
        boolean recent=title.equals("Recent calls");
        CallHistory history=new CallHistory(ui,comms);
        new Page(recent || title.equals("Call log")?"All calls":title, Manifest.permission.READ_CALL_LOG, "Call log", "Find call") {
            @Override Layout layout() { return Layout.CALLS; }
            @Override String center() { return "Call"; }
            @Override void drawRow(Row row) {
                super.drawRow(row);
                if (row.call==null && ui instanceof Home h)
                    h.page().rows.get(h.page().rows.size()-1).center="View";
            }
            @Override void toolsForRow(Row row) {
                if (row!=null && row.history!=null) row.history.options();
            }
            @Override void configure() {
                if (ui instanceof Home home) {
                    home.page().right=recent?"Exit":"Back";
                    home.page().handle=k->k==KeyEvent.KEYCODE_DPAD_LEFT || k==KeyEvent.KEYCODE_DPAD_RIGHT;
                }
            }
            @Override void tools() {
                option("Filter calls", () -> ui.compact("Filter calls", () -> {
                    int[] types = {0, Calls.MISSED_TYPE, Calls.INCOMING_TYPE, Calls.OUTGOING_TYPE,
                            Calls.REJECTED_TYPE, Calls.BLOCKED_TYPE};
                    for (int type : types) {
                        String label = type == 0 ? "All calls" : direction(type);
                        ui.item(label, () -> {
                            ui.back();
                            ui.back();
                            history(type == 0 ? "Call log" : label, type);
                        });
                    }
                }));
            }

            @Override void query(CancellationSignal token, HistoryQuery<Row> page) {
                scan(token, Calls.CONTENT_URI, new String[]{Calls.NUMBER, Calls.NUMBER_PRESENTATION,
                        Calls.DATE, Calls.DURATION, Calls.TYPE, Calls.CACHED_NAME,Calls.NEW},
                        filter == 0 ? null : Calls.TYPE + " = ?",
                        filter == 0 ? null : new String[]{Integer.toString(filter)},
                        Calls.DATE + " DESC, " + Calls._ID + " DESC", page.takeOffset(), c -> {
                    int presentation = c.getInt(1);
                    String number = presentation == Calls.PRESENTATION_ALLOWED ? value(c, 0) : "";
                    String name = number.isEmpty() || !granted(Manifest.permission.READ_CONTACTS) ? "" : value(c, 5);
                    String who = presentation == Calls.PRESENTATION_RESTRICTED ? "Private number"
                            : number.isEmpty() ? "Unknown" : name.isEmpty() ? number : name;
                    if (!page.person(number, who)) return true;
                    return page.add(() -> {
                        int type=c.getInt(4);
                        CallHistory.Entry entry=history.entry(type,who,number,c.getLong(2),
                                c.isNull(3)?-1:c.getLong(3),!name.isEmpty());
                        String detail=type==Calls.MISSED_TYPE && c.getInt(6)!=0?"1":entry.detail();
                        Row row=new Row(entry.icon(filter!=0),entry.label(),detail,entry.call(),entry.open());
                        row.history=entry;
                        return row;
                    });
                });
            }
        }.open();
    }

    private static final class Row {
        final String icon, label, detail;
        final Runnable call, open;
        ContactActions.Contact contact;
        CallHistory.Entry history;
        Message message;
        Runnable view;

        Row(String label, String detail, Runnable open) {
            this(null,label,detail,null,open);
        }

        Row(String icon,String label,String detail,Runnable call,Runnable open) {
            this.icon=icon;
            this.call=call;
            this.label = label;
            this.detail = detail;
            this.open = open;
        }
    }

    private void scan(CancellationSignal token, Uri uri, String[] fields, String selection,
                      String[] args, String order, Predicate<Cursor> next) {
        scan(token, uri, fields, selection, args, order, 0, next);
    }

    private void scan(CancellationSignal token, Uri uri, String[] fields, String selection,
                      String[] args, String order, int offset, Predicate<Cursor> next) {
        try (Cursor cursor = ui.activity().getContentResolver().query(uri, fields, selection, args, order, token)) {
            if (cursor == null) throw new IllegalStateException("Provider unavailable");
            if (offset > 0 && !cursor.moveToPosition(offset - 1)) return;
            while (cursor.moveToNext()) {
                token.throwIfCanceled();
                if (!next.test(cursor)) break;
            }
        }
    }

    private boolean granted(String permission) {
        return ui.activity().checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private abstract class Page implements Runnable {
        final String title, permission, source, prompt;
        String search = "";
        int page, revision;
        HistoryQuery<Row> result;
        CancellationSignal pending;
        boolean failed,inline;
        String keepKey;
        int previousDigit=-1,cycle;
        long lastTap;
        private static final String[] LETTERS={" 0","1","ABC2","DEF3","GHI4","JKL5","MNO6","PQRS7","TUV8","WXYZ9"};

        private void searchKeypad() {
            if (inline) return;
            inline=true;
            previousDigit=-1;
            search="";
            filterChanged();
            go(0);
        }

        private boolean key(int key) {
            int digit=key-KeyEvent.KEYCODE_0;
            boolean clear=key==KeyEvent.KEYCODE_SOFT_RIGHT || key==KeyEvent.KEYCODE_BACK || key==KeyEvent.KEYCODE_DEL;
            if ((digit<0 || digit>9) && !(inline && clear)) {
                previousDigit=-1;
                return false;
            }
            Row row=selected();
            if (row!=null && row.contact!=null) keepKey=row.contact.markKey();
            if (clear) {
                previousDigit=-1;
                if (search.isEmpty()) { inline=false; ui.refresh(); return true; }
                search=search.substring(0,search.length()-1);
            } else {
                if (!inline) { inline=true; search=""; }
                long now=android.os.SystemClock.uptimeMillis();
                String alphabet=LETTERS[digit];
                if (digit==previousDigit && !search.isEmpty() && now-lastTap<850) {
                    cycle=(cycle+1)%alphabet.length();
                    search=search.substring(0,search.length()-1);
                } else cycle=0;
                if (search.length()<48) search+=alphabet.charAt(cycle);
                lastTap=now;
                previousDigit=digit;
            }
            filterChanged();
            go(0);
            return true;
        }

        private void clearSearch() {
            inline=false;
            previousDigit=-1;
            search="";
            filterChanged();
            go(0);
        }

        Page(String title, String permission, String source, String prompt) {
            this.title = title;
            this.permission = permission;
            this.source = source;
            this.prompt = prompt;
        }

        abstract void query(CancellationSignal token, HistoryQuery<Row> page);
        void tools() {}
        void configure() {}
        void beforeReload() {}
        boolean picker() { return false; }
        void filterChanged() {}
        String icon(Row row) { return row.icon; }
        Layout layout() { return Layout.NORMAL; }
        String center() { return "Select"; }
        String heading() { return ""; }
        void toolsForRow(Row row) {}
        void trailingActions(Row row) {}
        boolean selectionActions(Row row) { return false; }
        void drawRow(Row row) { ui.icon(icon(row),row.label,row.detail,row.open); }
        Row selected() {
            if (result==null || ui.selection()>=result.rows.size()) return null;
            return result.rows.get(ui.selection());
        }
        void open() { ui.menu(title, this); }

        int revision() {
            if (permission.equals(Manifest.permission.READ_CONTACTS)) return contactRevision;
            if (permission.equals(Manifest.permission.READ_SMS)) return smsRevision;
            return 0;
        }

        void go(int index) {
            if (pending != null) pending.cancel();
            page = index;
            result = null;
            failed = false;
            ui.refreshMenu(title);
        }

        void option(String label, Runnable action) {
            ui.item(label, () -> {
                ui.back();
                action.run();
            });
        }

        private void options() {
            Row row=selected();
            Runnable menu=() -> {
                if (selectionActions(row)) return;
                boolean names = layout() == Layout.NAMES;
                boolean early=layout()==Layout.CALLS || row!=null && row.message!=null;
                if (early) toolsForRow(row);
                if (names) option("Search",this::searchKeypad);
                else if (prompt != null) {
                    option("Search", () -> ui.edit(prompt, search, InputType.TYPE_CLASS_TEXT, input -> {
                        search = input.trim();
                        filterChanged();
                        go(0);
                    }));
                }
                if (names) toolsForRow(row);
                if (names && inline && row==null) return;
                if (prompt != null && !search.isEmpty()) option("Clear search", this::clearSearch);
                if (!names && !early) toolsForRow(row);
                tools();
                if (result != null && result.more) option("Next page", () -> go(page + 1));
                if (page > 0) option("Previous page", () -> go(page - 1));
                if (page > 1) option("First page", () -> go(0));
                if (layout()!=Layout.CARD) option("Refresh", () -> go(page));
                trailingActions(row);
            };
            if (row!=null && row.message!=null) ui.compact(row.message.heading(),menu);
            else ui.options(menu);
        }

        @Override public void run() {
            if (!granted(permission)) {
                if (layout()==Layout.NAMES) ui.directory(null,null,-1);
                if (pending != null) pending.cancel();
                result = null;
                ui.item("Allow access", "Read " + source.toLowerCase() + " here", () ->
                        ui.permit(permission, () -> go(0)));
                return;
            }
            if (revision != revision()) {
                beforeReload();
                revision = revision();
                if (pending != null) pending.cancel();
                result = null;
                failed = false;
            }
            if (layout()==Layout.NAMES) {
                if (result!=null && result.initialSearch!=null) {
                    inline=true;
                    search=result.initialSearch;
                    result.initialSearch=null;
                }
                int select=-1;
                if (result!=null && keepKey!=null) {
                    select=0;
                    for (int i=0;i<result.rows.size();i++) {
                        if (keepKey.equals(result.rows.get(i).contact.markKey())) { select=i; break; }
                    }
                    if (!result.rows.isEmpty()) keepKey=null;
                }
                ui.directory(inline?search:null,this::key,select);
            }
            configure();
            if (picker()) ui.soft("",null,center());
            else ui.soft("Options", this::options, center());
            if (failed) ui.item("Access unavailable", "Try again", () -> go(page));
            else if (result == null) {
                ui.item("Loading...", "Cancel", () -> {
                    if (pending != null) pending.cancel();
                    ui.back();
                });
                if (pending == null || pending.isCanceled()) load();
            } else {
                ui.layout(layout(),heading(),()->{
                    Row row=selected();
                    if (row!=null && row.call!=null) row.call.run();
                });
                if (result.rows.isEmpty()) {
                    if (search.isEmpty() && page==0 && layout()!=Layout.NORMAL) {
                        if (layout()==Layout.CARD) ui.layout(Layout.NAMES,"",null);
                        if (layout()==Layout.NAMES && title.equals("Names") && !picker()) {
                            ui.icon(null,"(empty)","",()->saveContact(""));
                            ui.soft("Options",this::options,"Add");
                        } else {
                            ui.icon(null,layout()==Layout.CALLS?"No numbers":"(empty)","",null);
                            ui.soft(picker()?"":"Options",picker()?null:this::options,"");
                        }
                    } else if (inline) {
                        ui.icon(null,"(no matches)","",this::clearSearch);
                        ui.soft(picker()?"":"Options",picker()?null:this::options,"View all");
                    } else if (search.isEmpty()) ui.item("No entries", "Refresh", () -> go(page));
                    else ui.item("No matches", "Clear search", () -> { search = ""; filterChanged(); go(0); });
                }
                for (Row row : result.rows) drawRow(row);
                if (result.more) ui.item("Next page", "Page " + (page + 2), () -> go(page + 1));
                if (page > 0) ui.item("Previous page", "Page " + page, () -> go(page - 1));
            }
        }

        private void load() {
            if (worker.isShutdown()) return;
            if (active != null) active.cancel();
            CancellationSignal token = new CancellationSignal();
            active = pending = token;
            Handler main = new Handler(Looper.getMainLooper());
            Runnable timeout = () -> {
                if (token.isCanceled() || pending != token || worker.isShutdown()) return;
                token.cancel();
                active = pending = null;
                failed = true;
                ui.refreshMenu(title);
            };
            main.postDelayed(timeout, 8000);
            HistoryQuery<Row> batch = new HistoryQuery<>(page, search,inline);
            worker.execute(() -> {
                boolean success;
                try {
                    if (token.isCanceled()) return;
                    query(token, batch);
                    success = true;
                } catch (RuntimeException unavailable) {
                    // Providers may be missing, restricted by role, or revoked during a read.
                    success = false;
                } finally {
                    main.removeCallbacks(timeout);
                }
                boolean ok = success;
                main.post(() -> {
                    if (worker.isShutdown() || token.isCanceled()) return;
                    active = pending = null;
                    if (granted(permission)) {
                        result = ok ? batch : null;
                        failed = !ok;
                    }
                    ui.refreshMenu(title);
                });
            });
        }
    }
}
