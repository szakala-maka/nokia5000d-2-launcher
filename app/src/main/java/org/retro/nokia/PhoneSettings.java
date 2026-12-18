package org.retro.nokia;

import android.app.KeyguardManager;
import android.content.Intent;
import android.provider.Settings;

final class PhoneSettings {
    private static final String AUTO="phone.auto", DELAY="phone.delay",
            HELP="phone.help", STARTUP="phone.startup";
    private final Home a;
    private Runnable pendingHelp;

    PhoneSettings(Home a) { this.a=a; }

    void rows() {
        a.layout(Ui.Layout.FOLDERS,"",null);
        a.icon(null,"Language settings","",this::language);
        a.icon(null,"Memory status","",()->new PhoneMemory(a).open());
        a.icon(null,"Automatic keyguard",a.get(AUTO,"Off"),this::automatic);
        KeyguardManager keyguard=a.getSystemService(KeyguardManager.class);
        a.icon(null,"Security keyguard",keyguard!=null && keyguard.isDeviceSecure()?"On":"Off",
                ()->a.launch(new Intent(Settings.ACTION_SECURITY_SETTINGS)));
        a.icon(null,"Help text activation",a.get(HELP,"On"),()->toggle("Help texts",HELP));
        a.icon(null,"Start-up tone",a.get(STARTUP,"On"),()->toggle("Start-up tone",STARTUP));
        a.icon(null,"Prepaid tracker","",()->a.info("Prepaid tracker","Prepaid tracking is not supported."));
    }

    private void language() {
        a.menu("Language settings",()->{
            a.layout(Ui.Layout.FOLDERS,"",null);
            a.icon(null,"Phone language","English",()->a.compact("Phone language",()->
                    a.icon(null,"English","",a::back)));
        });
    }

    private void toggle(String title,String key) {
        a.compact(title,()->{
            for (String value:new String[]{"On","Off"})
                a.icon(null,value,"",()->{ a.save(key,value); a.back(); });
            if (key.equals(STARTUP)) a.soft("Preview",a.menus.profiles::previewStartup,"Select");
        });
        a.page().selected=a.get(key,"On").equals("On")?0:1;
    }

    void automatic() {
        a.compact("Automatic keyguard",()->{
            a.icon(null,"On","",()->{
                int seconds=a.prefs().getInt(DELAY,60);
                a.panel(new OrgTimePicker(a,"Set delay:",seconds,false,delay->{
                    a.prefs().edit().putInt(DELAY,delay).putString(AUTO,"On").apply();
                    a.back();
                },null,true));
            });
            a.icon(null,"Off","",()->{ a.save(AUTO,"Off"); a.back(); });
        });
        a.page().selected=a.get(AUTO,"Off").equals("On")?0:1;
    }

    void pause() {
        if (pendingHelp!=null) a.screen.removeCallbacks(pendingHelp);
        pendingHelp=null;
    }

    void idle() {
        pause();
        Home.Page page=a.page();
        if (page==null || page.layout!=Ui.Layout.FOLDERS || !a.get(HELP,"On").equals("On")) return;
        int index=page.selected;
        if (index<0 || index>=page.rows.size()) return;
        String label=page.rows.get(index).label;
        String text=help(page.title,label);
        if (text==null) return;
        pendingHelp=()->{
            pendingHelp=null;
            if (a.page()==page && page.selected==index && index<page.rows.size()
                    && label.equals(page.rows.get(index).label) && a.get(HELP,"On").equals("On"))
                a.info(label,text);
        };
        a.screen.postDelayed(pendingHelp,14_000);
    }

    // RM-362 EJ 03.50 English menu help. Slot 7965 specifies the idle interval.
    private static String help(String title,String label) {
        return switch (title) {
            case "Phone settings" -> switch (label) {
                case "Language settings" -> "Includes settings related to phone language and writing language.";
                case "Memory status" -> "Lets you view the memory status of features that contain user data.";
                case "Automatic keyguard" -> "Lets you select whether the keypad of the phone is locked automatically after a defined time.";
                case "Security keyguard" -> "Lets you activate the security code request to prevent unauthorised use of the phone. Security code must be entered to unlock the keyguard.";
                case "Help text activation" -> "Lets you select whether help texts for menu items are shown. When activated, the help texts appear automatically after 14 seconds.";
                case "Start-up tone" -> "Lets you turn the tone played during start-up animations on or off.";
                case "Prepaid tracker" -> "Lets you change the way credit information is displayed and view prepaid credit related information.";
                default -> null;
            };
            case "Shortcuts" -> switch (label) {
                case "Left selection key" -> "Lets you assign a function as a shortcut to the left selection key.";
                case "Right selection key" -> "Lets you assign a function as a shortcut to the right selection key.";
                case "Navigation key" -> "Lets you assign functions as shortcuts to the navigation key.";
                default -> null;
            };
            case "Call settings" -> switch (label) {
                case "Call divert" -> "Includes options for diverting incoming calls to other phone numbers.";
                case "Anykey answer" -> "Lets you select whether a call can be answered by pressing any key.";
                case "Automatic redial" -> "Lets you select whether the phone repeats a call when the number is busy or there is no answer.";
                case "Speed dialling" -> "Lets you select whether number keys can be used for one-touch dialling, i.e. calling a number by pressing and holding down a key.";
                case "Call waiting" -> "Requests the network to send a beep during a call, when another call is coming.";
                case "Call duration display" -> "Lets you select whether the call duration is displayed during each call.";
                case "Summary after call" -> "Lets you select whether the information on the call duration is displayed after each call.";
                case "Send my caller ID" -> "Lets you select whether your identity is shown to the phone you are calling. This service must first be activated by the network operator, and its functionality may vary depending on the network.";
                case "Outgoing call line" -> "Lets you select the phone line for outgoing calls. This service must first be activated by the network operator.";
                default -> null;
            };
            default -> null;
        };
    }
}
