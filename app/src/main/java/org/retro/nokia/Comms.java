package org.retro.nokia;

import android.content.Intent;
import static android.view.KeyEvent.*;
import android.net.TrafficStats;
import android.net.Uri;
import android.os.Build;
import android.provider.CallLog.Calls;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.provider.Telephony.Sms;
import android.telephony.TelephonyManager;
import android.text.InputType;
import android.text.format.Formatter;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.UUID;
import java.util.function.Consumer;

/** Series 40 communication menus. The system roles are optional. */
final class Comms {
    private static final String DRAFTS = "comms.drafts";
    private static final int MAX_DRAFTS = 30;
    private static final int MAX_TEXT = 4000;
    // RM-362 03.50 English text slots 3536-3769.
    static final String[] TEMPLATES = {
        "I am late. I will be there at", "I'm in a meeting, call me later at",
        "I'm busy right now. I'll call you later.", "I will be arriving at",
        "Meeting is cancelled.", "See you at", "See you in", "Please call",
        "I love you too", "Happy birthday", "Thank you"
    };
    private final Ui ui;
    private final CommsBrowser browser;
    final MessageFolders mail;
    int unread;
    void monitor(boolean enabled) { browser.monitor(enabled); }
    void recentCalls() { browser.history("Recent calls",0); }

    Comms(Ui ui) {
        this.ui = ui;
        mail=new MessageFolders(ui,this);
        browser = new CommsBrowser(ui, this);
    }

    void close() { browser.close(); }

    void dial(String initial) {
        String number = CommsDial.normalize(initial);
        if (initial != null && !initial.isEmpty() && number.isEmpty()) {
            ui.note("Invalid number");
            return;
        }
        ui.panel(new CommsDial(ui, this, number));
    }

    void call(String number) {
        if (number.isEmpty() || number.equals("+")) {
            ui.note("Enter a number");
            return;
        }
        HandsetRoles.call(ui,number);
    }

    void saveContact(String number) {
        browser.saveContact(number);
    }

    void contacts() {
        ui.menu("Contacts", () -> {
            ui.icon("art/317.png", "Names", "", this::names);
            ui.icon("art/624.png", "Add new", "", () -> saveContact(""));
            ui.icon("art/346.png", "Synchronise all", "", () -> sync("Synchronise all"));
            ui.icon("art/323.png", "Settings", "", this::contactSettings);
            ui.icon("art/287.png", "Groups", "", browser::groups);
            ui.icon("art/330.png", "Speed dials", "", this::speedDials);
            ui.icon("art/297.png", "Del. all contacts", "", null);
            ui.icon("art/517.png", "Move contacts", "", () -> manageContacts(false));
            ui.icon("art/516.png", "Copy contacts", "", () -> manageContacts(true));
        });
    }

    private void sync(String title) {
        ui.menu(title, () -> ui.item("Accounts and sync", "Manage in Android",
                () -> ui.launch(new Intent(Settings.ACTION_SYNC_SETTINGS))));
    }

    private void manageContacts(boolean copy) {
        ui.menu(copy ? "Copy contacts" : "Move contacts", () -> {
            if (copy) {
                ui.item("Copy phone number", "New Android contact",
                        () -> browser.names("", this::saveContact));
            }
            ui.item("Android contacts", "Manage accounts there", this::openContacts);
        });
    }

    private void contactSettings() {
        ui.menu("Contacts settings", () -> {
            boolean surname = ui.prefs().getBoolean(CommsBrowser.SURNAME_FIRST, false);
            ui.item("Name display", surname ? "Last name first" : "First name first", () -> {
                ui.prefs().edit().putBoolean(CommsBrowser.SURNAME_FIRST, !surname).apply();
                ui.refresh();
            });
            ui.item("Enter number", () -> dial(""));
            ui.item("Android contacts", this::openContacts);
        });
    }

    private void speedDials() {
        ui.menu("Speed dials", () -> {
            ui.item("1", "Voice messages", this::voiceMessages);
            for (int i = 2; i <= 9; i++) {
                String key = Integer.toString(i);
                String number = ui.prefs().getString("comms.speed." + key, "");
                ui.item(key, number.isEmpty() ? "Assign" : number, () -> speedDial(key));
            }
        });
    }

    void recipients() { browser.recipients(); }

    void holdSpeed(String key) {
        String number=ui.prefs().getString("comms.speed."+key,"");
        if (number.isEmpty()) { speedDial(key); return; }
        if (CallSettings.speed(ui.activity())) call(number);
        else ui.confirm("Speed dialling off. Activate it now?",()->{
            ui.prefs().edit().putString("call.speed","On").apply();
            call(number);
        });
    }

    void speedDial(String key) {
        ui.menu("Speed dial " + key, () -> {
            String pref = "comms.speed." + key;
            String number = ui.prefs().getString(pref, "");
            if (!number.isEmpty()) {
                ui.item("Call", number, () -> call(number));
                ui.item("Write message", () -> write(number));
            }
            Consumer<String> assign = input -> {
                String value = CommsDial.normalize(input);
                if (!smsNumber(value)) { ui.note("Invalid phone number"); return; }
                ui.confirm("Assign " + value + " to key " + key + "?", () -> {
                    ui.prefs().edit().putString(pref, value).apply();
                    ui.back();
                });
            };
            ui.item("Enter number", () -> ui.edit("Phone number", number, InputType.TYPE_CLASS_PHONE, assign));
            ui.item("Add from contacts", () -> browser.names("", assign));
            if (!number.isEmpty()) ui.item("Unassign", () -> ui.confirm("Unassign key " + key + "?", () -> {
                ui.prefs().edit().remove(pref).apply();
                ui.back();
            }));
        });
    }

    void pickCalendar(java.util.function.BiConsumer<String,String> picked) { browser.matchRecipient("",false,picked); }
    void pickNumber(Consumer<String> picked) { browser.names("",picked); }

    void names() { browser.names("", null); }

    void openContacts() {
        ui.launch(new Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI));
    }

    void log() {
        ui.menu("All calls", () -> {
            ui.soft("Options",()->ui.options(()->{
                ui.item("Enter number",()->{ui.back();dial("");});
                ui.item("Default phone app",()->{ui.back();HandsetRoles.settings(ui,true);});
            }),"Select");
            ui.icon("art/432.png", "All calls", "", () -> browser.history("Call log", 0));
            ui.icon("art/290.png", "Missed calls", "", () -> browser.history("Missed calls", Calls.MISSED_TYPE));
            ui.icon("art/291.png", "Received calls", "", () -> browser.history("Received calls", Calls.INCOMING_TYPE));
            ui.icon("art/288.png", "Dialled numbers", "", () -> browser.history("Dialled numbers", Calls.OUTGOING_TYPE));
            ui.icon("art/327.png", "Msg. recipients", "", browser::recipients);
            ui.icon("art/297.png", "Clear log lists", "", () -> ui.menu("Clear log lists",
                    () -> ui.item("Android call log", "Manage entries there", this::openLog)));
            ui.icon("art/289.png", "Call duration", "", browser::duration);
            ui.icon("art/304.png", "Data counter", "", this::dataCounter);
            ui.icon("art/305.png", "Pack. data timer", "", () -> ui.menu("Pack. data timer", () -> {
                dataSettings();
                ui.disabled("Timer unavailable");
            }));
            ui.icon("art/325.png", "Message log", "", browser::messageLog);
            ui.icon("art/347.png", "Positioning", "", () -> ui.launch(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
            ui.icon("art/346.png", "Sync log", "", () -> sync("Sync log"));
        });
    }

    private void dataCounter() {
        ui.menu("Data counter", () -> {
            long rx = TrafficStats.getMobileRxBytes(), tx = TrafficStats.getMobileTxBytes();
            if (rx < 0 || tx < 0) ui.disabled("Counters unavailable");
            else {
                String received = Formatter.formatFileSize(ui.activity(), rx);
                String sent = Formatter.formatFileSize(ui.activity(), tx);
                ui.item("Mobile data", "Since last restart", () -> ui.info("Mobile data",
                        "Since last restart\nReceived: " + received + "\nSent: " + sent));
                ui.item("Received", received, ui::refresh);
                ui.item("Sent", sent, ui::refresh);
            }
            dataSettings();
        });
    }

    private void dataSettings() {
        ui.item("Android data usage", () -> ui.launch(new Intent(Build.VERSION.SDK_INT >= 28
                ? Settings.ACTION_DATA_USAGE_SETTINGS : Settings.ACTION_WIRELESS_SETTINGS)));
    }

    void openLog() { ui.launch(new Intent(Intent.ACTION_VIEW).setType(Calls.CONTENT_TYPE)); }

    void messaging() {
        ui.menu("Messaging", () -> {
            ui.soft("Options", this::messageOptions, "Select");
            ui.icon("art/295.png", "Create message", "", this::create);
            ui.icon("art/308.png", "Inbox", unread==0?"":unread+(unread==1?" unread message":" unread messages"), this::inbox);
            ui.icon("art/300.png", "E-mail", "", this::email);
            int count = mail.draftsCount();
            ui.icon("art/437.png", "Drafts", count == 0 ? "" : messageCount(count), this::showDrafts);
            ui.icon("art/315.png", "Outbox", "", browser::outbox);
            ui.icon("art/327.png", "Sent items", "", () -> browser.messages(true));
            ui.icon("art/326.png", "Saved items", messageCount(mail.savedCount()),mail::open);
            ui.icon("art/436.png", "Delivery reports", "", browser::reports);
            ui.icon("art/307.png", "IMs", "", this::instantMessages);
            ui.icon("art/336.png", "Voice messages", "", this::voiceMessages);
            ui.icon("art/309.png", "Info messages", "", null);
            ui.icon("art/322.png", "Serv. commands", "", () -> dial(""));
            ui.icon("art/368.png", "Delete messages", "", () -> ui.menu("Delete messages", () -> {
                if (SmsTransport.isDefault(ui.activity())) {
                    ui.item("Inbox", "Select a message", this::inbox);
                    ui.item("Sent items", "Select a message", ()->browser.messages(true));
                } else ui.item("Android messages", "Manage messages there", this::openMessages);
                ui.item("Drafts", "Select a local draft", this::showDrafts);
            }));
            ui.icon("art/328.png", "Message settings", "", this::messageSettings);
        });
    }

    private static String messageCount(int n) { return n + (n == 1 ? " message" : " messages"); }

    private void messageOptions() {
        ui.menu("Options", () -> {
            ui.item("Create message", this::compose);
            ui.item("Templates", () -> templates(this::forward));
            ui.item("Android messages", this::openMessages);
            ui.item("Message settings", this::messageSettings);
        });
    }

    private void email() {
        ui.menu("E-mail", () -> {
            ui.item("Open mailbox", "Android e-mail", () -> ui.launch(
                    Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL)));
            ui.item("Create e-mail", "Confirm in Android",
                    () -> ui.launch(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))));
        });
    }

    void instantMessages() {
        ui.menu("IMs", () -> {
            ui.item("Android messages", this::openMessages);
            ui.item("Share text", "Choose an app", () -> ui.edit("Message", "", InputType.TYPE_CLASS_TEXT,
                    text -> {
                        if (text.trim().isEmpty()) { ui.note("Empty message"); return; }
                        if (text.length() > MAX_TEXT) { ui.note("Maximum " + MAX_TEXT + " characters"); return; }
                        ui.launch(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, text), "Share text"));
                    }));
        });
    }

    void voiceMessages() {
        ui.menu("Voice messages", () -> {
            ui.item("Open dialler", () -> dial(""));
            ui.item("Voice mailbox no.", () -> dial(""));
            ui.item("Voicemail settings", () -> ui.launch(new Intent(TelephonyManager.ACTION_CONFIGURE_VOICEMAIL)));
        });
    }

    private void messageSettings() {
        ui.menu("Message settings", () -> {
            ui.item("Default SMS app", () -> HandsetRoles.settings(ui,false));
            String pkg = Sms.getDefaultSmsPackage(ui.activity());
            if (pkg != null) ui.item("Notifications", () -> ui.launch(
                    new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)));
            ui.item("Android messages", "Manage in app", this::openMessages);
        });
    }

    void openMessages() {
        if (SmsTransport.isDefault(ui.activity())) inbox();
        else ui.launch(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING));
    }

    void inbox() { browser.messages(false); }
    void compose() { write(""); }
    void compose(String number,String body) { new Message("",number,body).open(); }
    void fromContact(ContactActions.Contact contact,boolean allNumbers) {
        ui.compact("Send",()->{
            ui.icon("art/589.png","Message","",()->{
                Consumer<String> open=number->{
                    ui.back();
                    Message message=new Message("",number,"");
                    message.person=contact.name;
                    message.open();
                };
                if (allNumbers) browser.contactNumber(contact,open);
                else open.accept(CommsDial.normalize(contact.number));
            });
            ui.icon("art/448.png","Flash message","",()->ui.info("Flash message","Class 0 delivery is unavailable on Android."));
            ui.icon("art/450.png","Audio message","",()->ui.info("Audio message","Audio requires MMS. Use Voice recorder in Media to save a recording."));
        });
    }

    private void create() {
        ui.compact("Create message",()->{
            ui.icon("art/589.png","Message","",this::compose);
            ui.icon("art/520.png","E-mail message","",this::email);
            ui.icon("art/448.png","Flash message","",()->ui.info("Flash message","Class 0 delivery is unavailable on Android."));
            ui.icon("art/450.png","Audio message","",()->ui.info("Audio message","Audio requires MMS. Use Voice recorder in Media to save a recording."));
            ui.icon("art/247.png","Templates","",()->templates(this::forward));
        });
    }

    static boolean smsNumber(String value) { return value.matches("\\+?[0-9]{1,64}"); }

    void write(String number) {
        if (number.isEmpty() || smsNumber(number)) new Message("", number, "").open();
        else ui.note("Invalid SMS number");
    }

    void forward(String text) { new Message("", "", text).open(); }

    void editDraft(String id,String recipient,String text) { new Message(id,recipient,text).open(); }

    private void templates(Consumer<String> use) { mail.list(MessageFolders.TEMPLATES,use); }

    private void showDrafts() { mail.list(MessageFolders.DRAFTS,this::forward); }

    private JSONArray drafts() {
        try {
            return new JSONArray(ui.prefs().getString(DRAFTS, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    static String preview(String text) {
        String line = text.replace('\n', ' ').replace('\r', ' ').trim();
        return line.length() > 80 ? line.substring(0, 80) + "..." : line;
    }

    interface Composer extends Ui.Panel {
        void clearField();
        boolean type(int c);
        default boolean acceptsHold(int key) { return false; }
        default void hold(int key) {}
    }

    private final class Message {
        String id;
        String to, body, person="";

        Message(String id, String to, String body) {
            this.id = id;
            this.to = to;
            this.body = body;
        }

        private Editor form;

        void open() {
            form=new Editor();
            ui.panel(form);
        }

        final class Editor extends NokiaForm implements Composer {
            int focus=to.isEmpty()?0:1, item=2;
            final String[] items={"Video clip","Camera","Image","Sound clip","Calendar note"};
            final HandsetText recipient=new HandsetText((Home)Comms.this.ui,"To",to,InputType.TYPE_CLASS_TEXT,v->{},null);
            final HandsetText text=new HandsetText((Home)Comms.this.ui,"Text",body,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE,v->{},null);
            String copied="";
            boolean saved, touched, selected;
            int edge;
            final boolean fromContact=!person.isEmpty();
            Editor() {
                super(Comms.this.ui,"New text message");
                String language=ui.prefs().getString("sms.language","English");
                text.language(language);
                recipient.language(language);
            }
            HandsetText field() { return focus==0?recipient:text; }
            private void clearRecipient() {
                person="";
                selected=false;
                edge=0;
                recipient.clear();
                touched=true;
            }
            public void clearField() {
                if (focus==0) clearRecipient();
                else if (focus==1) text.clear();
                sync();
            }
            public boolean type(int c) {
                if (focus==2 || c<32) return false;
                if (focus==0 && (selected || !person.isEmpty())) clearRecipient();
                boolean used=field().type(c);
                sync();
                return used;
            }
            public boolean acceptsHold(int k) {
                return focus!=2 && !(focus==1 && text.marking()) && (k==KEYCODE_POUND || (k>=KEYCODE_0 && k<=KEYCODE_9));
            }
            public void hold(int key) {
                if (key==KEYCODE_POUND) {
                    if (field().modeName().equals("123")) field().numberMode(false);
                    else ui.options(()->{
                        option("Number mode",()->field().numberMode(true));
                        option("Writing language",this::pickLanguage);
                    });
                } else {
                    if (focus==0 && (selected || !person.isEmpty())) clearRecipient();
                    field().heldDigit(key-KEYCODE_0);
                    sync();
                }
            }
            void sync() {
                if (!to.equals(recipient.value()) || !body.equals(text.value())) {
                    saved=false;
                    touched=true;
                }
                to=recipient.value();
                body=text.value();
            }
            public void close() { recipient.close(); text.close(); }
            public String inputMode() {
                return focus==0 && (selected || !person.isEmpty())?recipient.baseMode():field().modeName();
            }
            public String counter() {
                String s=text.value();
                int parts=s.isEmpty()?1:android.telephony.SmsMessage.calculateLength(s,false)[0];
                return (text.limit()-s.length())+"/"+parts;
            }
            public String[] keys() {
                if (focus==1 && text.marking()) return new String[]{"Options","Copy","Unmark"};
                String right=!field().value().isEmpty() && focus!=2?"Clear":
                        (fromContact && !touched)?"Back":saved || touched || !to.isEmpty() || !body.isEmpty()?"Close":"Exit";
                String centre=focus==0?(recipient.value().isEmpty() || !person.isEmpty()?"Add":"Match"):
                        focus==1?"Send":"Insert";
                return new String[]{"Options",centre,right};
            }
            private void drawRecipient(android.graphics.Canvas c) {
                if (!selected && person.isEmpty()) {
                    recipient.inline(c,35,38,fieldColor(focus==0),focus==0);
                    return;
                }
                String label=SmsRecipient.label(person,recipient.value());
                int width=Math.min(213,((Home)ui).screen.type.measure(label,MenuType.ROW));
                if (selected) box(c,6,40,7+width,68,0xff6bcfff);
                else if (focus==0) {
                    int x=edge<0?6:6+width;
                    box(c,x,40,x+1,67,fieldColor(true));
                }
                ui.lcd(c,label,MenuType.ROW,7,63,212,fieldColor(focus==0),android.graphics.Paint.Align.LEFT);
            }
            void render(android.graphics.Canvas c) {
                ui.lcd(c,"To:",MenuType.DETAIL,4,27,220,ui.ink(),android.graphics.Paint.Align.LEFT);
                fieldBackground(c,35,38,focus==0);
                drawRecipient(c);
                ui.lcd(c,"Text:",MenuType.DETAIL,4,98,220,ui.ink(),android.graphics.Paint.Align.LEFT);
                fieldBackground(c,106,h-162,focus==1);
                text.inline(c,106,h-162,fieldColor(focus==1),focus==1);
                fieldBackground(c,h-49,47,false);
                ui.art(c,"art/30.png",6,h-33,10,15);
                ui.art(c,"art/31.png",209,h-33,10,15);
                int[] icons={160,292,151,156,154};
                for(int i=0;i<5;i++) {
                    int x=18+38*i;
                    if (focus==2 && item==i) box(c,x,h-48,x+38,h-3,0xff000000);
                    if (i==1) ui.art(c,"art/292.png",x-3,h-47,43,43);
                    else ui.art(c,"art/"+icons[i]+".png",x,h-48,38,45);
                }
                if (focus==2) {
                    box(c,36,h-72,190,h-49,WHITE);
                    ui.lcd(c,items[item],MenuType.DETAIL,113,h-55,150,0xff000000,android.graphics.Paint.Align.CENTER);
                }
            }
            private void option(String label,Runnable action) { ui.item(label,()->{ui.back();action.run();}); }
            private void chooseNumber() {
                String query=focus==0 && person.isEmpty()?recipient.value().trim():"";
                browser.matchRecipient(query,false,(name,value)->{
                    person=name;
                    recipient.numberMode(false);
                    recipient.replace(value);
                    selected=false;
                    focus=1;
                    sync();
                    ui.repaint();
                });
            }
            private void pickLanguage() {
                ui.compact("Writing language",()->{
                    for (String name:new String[]{"English","Russian","Ukrainian"}) {
                        String label=switch(name) {
                            case "Russian" -> "\u0420\u0443\u0441\u0441\u043a\u0438\u0439";
                            case "Ukrainian" -> "\u0423\u043a\u0440\u0430\u0457\u043d\u0441\u044c\u043a\u0430";
                            default -> name;
                        };
                        option(label,()->{text.language(name);recipient.language(name);ui.prefs().edit().putString("sms.language",name).apply();});
                    }
                });
            }
            private void copy(boolean cut) {
                String part=text.marked();
                if (part.isEmpty()) ui.note("Nothing to copy");
                else {
                    copied=part;
                    if (cut) text.cutMarked();
                }
                text.unmark();sync();
            }
            private void leave() {
                sync();
                if (saved || body.isEmpty() && (to.isEmpty() || Comms.smsNumber(to))) ui.back();
                else ui.confirm("Discard changes?",ui::back);
            }
            private void saveMenu() {
                ui.options(()->{
                    option("As draft message",()->store(false));
                    option("To folder",()->mail.pickFolder("Save to folder","",name->
                            mail.save(name,to,to,body,System.currentTimeMillis(),true)));
                    option("As template",()->mail.template(body));
                });
            }
            private void sendingOptions() {
                ui.menu("Sending options",()->{
                    ui.layout(Ui.Layout.FOLDERS,"",null);
                    for (String[] row:new String[][]{{"Message priority","Normal"},{"Delivery report","No"},
                            {"Save sent message","Yes"},{"Message validity","Network default"},{"Message sent via","Text"}})
                        ui.icon(null,row[0],row[1],()->ui.info(row[0],"Android and your carrier control this setting."));
                });
            }
            private void options() {
                sync();field().close();
                ui.options(()->{
                    if (focus==1 && text.marking()) {
                        option("Cut marked",()->copy(true));
                        option("Exit marking",text::unmark);
                        return;
                    }
                    option("Send",Message.this::send);
                    if (!body.isEmpty()) ui.item("Preview",()->ui.panel(new MessageView(ui,"Preview","","",body,"Send",
                            ()->{ui.back();ui.back();Message.this.send();},null,null)));
                    if (focus!=2) option("Insert",()->templates(t->{focus=1;text.appendText(t);sync();}));
                    option("Add recipient",this::chooseNumber);
                    option("Add subject",()->ui.info("Add subject","A subject requires multimedia messaging."));
                    if (focus!=2) option("Clear field",this::clearField);
                    if (focus==1) {
                        option("Insert contact detail",()->browser.matchRecipient("",true,(name,value)->{text.appendText(value);sync();}));
                        option("Insert symbol",text::symbols);
                        if (!copied.isEmpty()) option("Paste",()->{text.appendText(copied);sync();});
                        option("Mark text",text::startMark);
                        option("Mark all",text::markAll);
                    }
                    if (focus==0) {
                        option("Insert character",()->{
                            if (selected || !person.isEmpty()) clearRecipient();
                            recipient.symbols();
                        });
                        if (!to.isEmpty()) {
                            option("Mark text",()->selected=true);
                            option("Mark all",()->selected=true);
                        }
                    }
                    if (focus!=2) option("Writing language",this::pickLanguage);
                    if (focus==1) option("Prediction options",()->ui.info("Prediction options","Multi-tap input only."));
                    option("Change to multim.",()->ui.info("Multimedia message","MMS content is unavailable."));
                    ui.item("Save message",this::saveMenu);
                    ui.item("Sending options",this::sendingOptions);
                    option("Exit editor",this::leave);
                });
            }
            public boolean key(int k) {
                sync();
                if (k==KEYCODE_SOFT_LEFT) options();
                else if (focus==1 && text.marking() && accept(k)) copy(false);
                else if (focus==1 && text.marking() && exit(k)) text.unmark();
                else if (focus==1 && text.marking()) { text.key(k); sync(); }
                else if (k==KEYCODE_DPAD_DOWN || k==KEYCODE_DPAD_UP) {
                    close();
                    focus=Math.floorMod(focus+(k==KEYCODE_DPAD_DOWN?1:-1),3);
                    selected=focus==0 && !recipient.value().isEmpty();
                    edge=0;
                } else if (k==KEYCODE_CALL) send();
                else if (focus==2) {
                    if (exit(k)) focus=1;
                    else if (k==KEYCODE_DPAD_LEFT || k==KEYCODE_DPAD_RIGHT) item=Math.floorMod(item+(k==KEYCODE_DPAD_RIGHT?1:-1),5);
                    else if (accept(k)) ui.info(items[item],"Attachments require MMS. This editor supports SMS text only.");
                } else if (accept(k)) {
                    if (focus==1) send();
                    else chooseNumber();
                } else if (exit(k) && field().value().isEmpty()) {
                    leave();
                } else {
                    if (focus==0) {
                        if ((selected || !person.isEmpty()) && k==KEYCODE_POUND) {
                            recipient.key(k);
                            return true;
                        }
                        if (selected || !person.isEmpty()) {
                            if (k==KEYCODE_DPAD_LEFT || k==KEYCODE_DPAD_RIGHT) {
                                int dir=k==KEYCODE_DPAD_LEFT?-1:1;
                                if (selected) {
                                    selected=false;
                                    edge=dir;
                                    if (dir<0) recipient.atStart();
                                } else if (dir==-edge) selected=true;
                                return true;
                            }
                            if (exit(k) || k==KEYCODE_DEL) {
                                if (selected || edge>=0) clearField();
                                return true;
                            }
                            if (k>=KEYCODE_0 && k<=KEYCODE_9 || k==KEYCODE_PLUS || k==KEYCODE_STAR)
                                clearRecipient();
                            else return false;
                        }
                        if (k==KEYCODE_STAR && recipient.modeName().equals("123")) k=KEYCODE_PLUS;
                    }
                    if(!field().key(k)) return false;
                    sync();
                }
                return true;
            }
        }

        void send() {
            form.sync();
            if (!smsNumber(to)) {
                form.focus=0;
                if (to.trim().isEmpty()) ui.note("Enter a number");
                else form.chooseNumber();
                return;
            }
            if (body.trim().isEmpty()) { form.focus=1; ui.note("Enter text"); return; }
            if (body.length() > MAX_TEXT) { ui.note("Maximum " + MAX_TEXT + " characters"); return; }
            HandsetRoles.send(ui,to,body,()->{
                if (ui instanceof Home home && home.page()!=null && home.page().panel==form) {
                    if (!id.isEmpty()) store(true);
                    else ui.back();
                }
                ui.note("SMS submitted");
            });
        }

        void store(boolean delete) {
            form.sync();
            if (!delete && to.isEmpty() && body.trim().isEmpty()) { ui.note("Empty message"); return; }
            if (!delete && body.length() > MAX_TEXT) { ui.note("Maximum " + MAX_TEXT + " characters"); return; }
            JSONArray list = drafts();
            for (int i = 0; i < list.length(); i++) {
                JSONArray row = list.optJSONArray(i);
                if (row != null && id.equals(row.optString(0))) {
                    list.remove(i);
                    break;
                }
            }
            if (!delete) {
                if (list.length() >= MAX_DRAFTS) { ui.note("Drafts full"); return; }
                String key = id.isEmpty() ? UUID.randomUUID().toString() : id;
                id=key;
                list.put(new JSONArray().put(key).put(to).put(body).put(System.currentTimeMillis()));
                form.saved=true;
            }
            ui.prefs().edit().putString(DRAFTS, list.toString()).apply();
            if (delete) ui.back();
            else ui.refresh();
        }
    }
}
