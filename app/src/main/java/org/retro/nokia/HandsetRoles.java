package org.retro.nokia;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.provider.Telephony.Sms;
import android.telecom.TelecomManager;

/** Only an explicit system choice makes this app responsible for calls or SMS. */
final class HandsetRoles {
    static final int PHONE=41, TEXT=42;
    private static boolean dialler(Activity a) {
        TelecomManager t=a.getSystemService(TelecomManager.class);
        return t!=null && a.getPackageName().equals(t.getDefaultDialerPackage());
    }
    static void settings(Ui ui,boolean phone) {
        Activity a=ui.activity();
        ui.menu(phone?"Default phone app":"Default SMS app",()->{
            boolean active=phone?dialler(a):SmsTransport.isDefault(a);
            ui.item("Nokia 5000",active?"Active":"Activate",()->{
                if (active) { notifications(ui); return; }
                ui.confirm(phone?"Use Nokia 5000 for calls? Android handles emergency calls.":
                        "Use Nokia 5000 for SMS? MMS content and RCS are unavailable. Carrier charges may apply.",()->request(ui,phone));
            });
            ui.item("Default apps",()->ui.launch(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)));
            ui.item("Notifications",()->ui.launch(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE,a.getPackageName())));
            if (phone && Build.VERSION.SDK_INT>=34)
                ui.item("Full-screen alerts",()->ui.launch(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:"+a.getPackageName()))));
        });
    }

    @SuppressWarnings("deprecation")
    private static void request(Ui ui,boolean phone) {
        Activity a=ui.activity();
        try {
            Intent i;
            if (Build.VERSION.SDK_INT>=29) {
                RoleManager rm=a.getSystemService(RoleManager.class);
                String role=phone?RoleManager.ROLE_DIALER:RoleManager.ROLE_SMS;
                if (rm==null || !rm.isRoleAvailable(role)) { ui.note("Role unavailable"); return; }
                i=rm.createRequestRoleIntent(role);
            } else if (phone) i=new Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER)
                    .putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME,a.getPackageName());
            else i=new Intent(Sms.Intents.ACTION_CHANGE_DEFAULT).putExtra(Sms.Intents.EXTRA_PACKAGE_NAME,a.getPackageName());
            a.startActivityForResult(i,phone?PHONE:TEXT);
        } catch (RuntimeException unavailable) { ui.note("Check Android default apps"); }
    }

    static void notifications(Ui ui) {
        if (Build.VERSION.SDK_INT>=33) ui.permit(Manifest.permission.POST_NOTIFICATIONS,ui::refresh);
        else ui.refresh();
    }

    // Always target another package on fallback. Home also accepts DIAL and SENDTO.
    private static void external(Ui ui,Intent intent,String preferred) {
        Activity a=ui.activity();
        if (preferred!=null && !preferred.equals(a.getPackageName())) {
            ui.launch(intent.setPackage(preferred)); return;
        }
        ui.launch(Intent.createChooser(intent,"Choose an app").putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS,
                new android.content.ComponentName[]{new android.content.ComponentName(a,Home.class)}));
    }

    static void call(Ui ui,String number) {
        Activity a=ui.activity();
        Uri tel=Uri.fromParts("tel",number,null);
        TelecomManager t=a.getSystemService(TelecomManager.class);
        if (!dialler(a)) {
            external(ui,new Intent(Intent.ACTION_DIAL,tel),t==null?null:t.getDefaultDialerPackage());
            return;
        }
        ui.confirm("Call "+number+"?",()->ui.permit(Manifest.permission.CALL_PHONE,()->{
            if (!dialler(a)) { ui.note("Default dialler changed"); return; }
            try { t.placeCall(tel,new Bundle()); }
            catch (RuntimeException e) { ui.note("Call unavailable"); }
        }));
    }

    static void send(Ui ui,String to,String body,Runnable queued) {
        if (!SmsTransport.isDefault(ui.activity())) {
            external(ui,new Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",to,null))
                    .putExtra("sms_body",body),Sms.getDefaultSmsPackage(ui.activity()));
            return;
        }
        int count=android.telephony.SmsMessage.calculateLength(body,false)[0];
        ui.confirm("Send "+count+" SMS to "+to+"? Carrier charges may apply.",
                ()->ui.permit(Manifest.permission.SEND_SMS,()->SmsTransport.send(ui,to,body,queued)));
    }

    static void open(Home home,Intent i) {
        if (i==null || (i.getFlags()&Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)!=0) return;
        String action=i.getAction();
        Comms comms=home.menus.comms;
        Uri uri=i.getData();
        if ("org.retro.nokia.CALL_MENU".equals(action)) {
            PhoneService phone=PhoneService.current();
            if (phone==null || phone.primary()==null) return;
            PhoneService.Transfer transfer=phone.take(i.getStringExtra("transfer"));
            if (transfer==null) return;
            String screen=transfer.target();
            String input=transfer.number();
            Home.Page prior=home.page();
            switch (screen) {
                case "menu" -> home.menus.main();
                case "contacts" -> comms.contacts();
                case "dial" -> comms.dial(input);
                case "save" -> comms.saveContact(input);
                case "add" -> home.launch(new Intent(Intent.ACTION_INSERT_OR_EDIT)
                        .setType(android.provider.ContactsContract.Contacts.CONTENT_ITEM_TYPE)
                        .putExtra(android.provider.ContactsContract.Intents.Insert.PHONE,input));
                case "write" -> comms.write(input);
                case "newCall" -> comms.call(input);
                case "countdown" -> home.menus.org.countdown();
                case "findTone" -> {
                    String[] result={""};
                    comms.pickNumber(number->{
                        String normalized=CommsDial.normalize(number);
                        result[0]=normalized.startsWith("+")?normalized.substring(1):normalized;
                    });
                    home.page().returnToTones=()->PhoneService.returnTones(transfer.line(),result[0]);
                }
                case "calendar" -> home.menus.org.calendar();
                case "compose" -> comms.compose();
                case "lock" -> home.guard.lock();
                case "message" -> { if (Comms.smsNumber(input)) comms.write(input); }
            }
            if (home.page()!=prior) home.returnFromCall=home.page();
        } else if (Intent.ACTION_DIAL.equals(action) || (Intent.ACTION_VIEW.equals(action) && "tel".equals(i.getScheme()))) {
            if (uri!=null && !"tel".equals(i.getScheme())) return;
            if (uri==null && PhoneService.showCall()) return;
            if (uri==null && home.page()!=null && home.page().panel instanceof CommsDial) return;
            comms.dial(uri==null?"":uri.getSchemeSpecificPart());
        } else if (Intent.ACTION_SENDTO.equals(action) && uri!=null) {
            if (!"sms".equals(i.getScheme()) && !"smsto".equals(i.getScheme())) {
                home.info("Messaging","Only SMS text is supported. For MMS choose a compatible Android app.");
                return;
            }
            String[] parts=uri.getEncodedSchemeSpecificPart().split("\\?",2);
            String address=Uri.decode(parts[0]), number=CommsDial.normalize(address);
            if (!address.isEmpty() && !Comms.smsNumber(number)) { home.note("Invalid SMS number"); return; }
            String body=i.getStringExtra("sms_body");
            if (body==null && parts.length>1) body=Uri.parse("https://sms.invalid/?"+parts[1]).getQueryParameter("body");
            if (body!=null && body.length()>4000) { home.note("Text too long"); return; }
            comms.compose(number,body==null?"":body);
        } else if ("org.retro.nokia.INBOX".equals(action)) comms.inbox();
    }
}
