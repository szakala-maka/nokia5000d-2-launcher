package org.retro.nokia;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.provider.Settings;
import android.view.KeyEvent;

import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import javax.security.auth.x500.X500Principal;

/** RM-362 EJ Security, Configuration and Restore. Android owns credentials and provisioning. */
final class SecuritySettings {
    private final Home a;
    private final CallSettings calls;

    SecuritySettings(Home home) {
        a=home;
        calls=new CallSettings(home);
    }

    private void system(String action) { a.launch(new Intent(action)); }

    private void folders(String title,Runnable rows) {
        a.menu(title,()->{
            a.layout(Ui.Layout.FOLDERS,"",null);
            rows.run();
        });
    }

    private void row(String label,String detail,boolean dimmed,Runnable select) {
        a.icon(null,label,detail,select);
        Home.Page page=a.page();
        page.rows.get(page.rows.size()-1).dimmed=dimmed;
    }

    void security() {
        folders("Security settings",()->{
            boolean absent=calls.noSim();
            String sim=absent?"No SIM":"Android";
            row("PIN code request",sim,absent,this::simSecurity);
            row("PIN2 code request",sim,absent,this::simSecurity);
            a.item("Call barring service",this::barring);
            a.item("Closed user group",this::group);
            row("Security level",sim,absent,this::simSecurity);
            a.item("Access codes",this::accessCodes);
            row("Code in use",sim,absent,this::simSecurity);
            a.item("Authority certificates",this::authorities);
            a.item("User certificates",this::userCertificates);
            row("Security module sett.","",true,()->notice(false,"Security module","unavailable"));

            // The offline firmware omits item 4 but keeps numbers 5..11.
            Home.Page page=a.page();
            for (int i=3;i<page.rows.size();i++) page.rows.get(i).number=Integer.toString(i+2);
            page.handle=key->{
                int digit=key-KeyEvent.KEYCODE_0;
                if (digit<4 || digit>9) return false;
                if (digit>4) {
                    page.selected=digit-2;
                    page.rows.get(page.selected).action.run();
                }
                return true;
            };
        });
    }

    // The assignable shortcut remains available even on a phone without a SIM.
    void level() { system(Settings.ACTION_SECURITY_SETTINGS); }

    private void simSecurity() {
        if (calls.noSim()) calls.simNotice();
        else level();
    }

    private void accessCodes() {
        a.compact("Access codes",()->{
            boolean absent=calls.noSim();
            a.item("Create security code",this::level);
            row("Change PIN code","",absent,this::simSecurity);
            row("Change PIN2 code","",absent,this::simSecurity);
            a.item("Change barring pass.",calls::network);
        });
    }

    private void barring() {
        a.compact("Call barring",()->{
            for (String type:new String[]{"Outgoing calls","International calls","Intl. except to home",
                    "Incoming calls","Incoming if abroad"}) {
                a.item(type,()->a.compact(type,()->{
                    a.item("Activate",calls::network);
                    a.item("Cancel",calls::network);
                    a.item("Check status",()->{
                        a.back();
                        if (calls.noSim()) notice(true,"Request not","completed");
                        else calls.network();
                    });
                }));
            }
            a.item("Cancel all barrings",calls::network);
        });
    }

    private void group() {
        a.compact("Closed user group",()->{
            for (String label:new String[]{"Default","On","Off"})
                a.item(label,()->a.info("Closed user group","Ask your operator about closed user groups."));
        });
    }

    void configuration() {
        folders("Configuration settings",()->{
            a.item("Default config. sett.",()->empty("Configurations",Settings.ACTION_WIRELESS_SETTINGS));
            row("Act. def. in all apps.","",true,()->notice(false,"No default","configuration","settings","available"));
            a.item("Preferred access pt.",()->empty("Access points",Settings.ACTION_APN_SETTINGS));
            row("Connect to support","",true,()->{
                if (calls.noSim()) calls.simNotice();
                else a.info("Connect to support","Contact your operator for configuration settings.");
            });
            a.item("Device manager sett.",this::manager);
            a.item("Personal config. sett.",this::personal);
        });
    }

    // Empty lists describe only the launcher's S40 profiles. Android's are managed separately.
    private void empty(String title,String action) {
        folders(title,()->{
            a.icon(null,"(empty)","",()->a.info(title,"No launcher profiles. Use Android to view your device settings."));
            a.soft("Android",()->system(action),"");
        });
    }

    private void manager() {
        folders("Device manager",()->a.icon(null,"Serv. softw. updates","Android",()->{
            a.compact("Software updates",()->{
                for (String label:new String[]{"Always allow","Always reject","Confirm first"})
                    row(label,"",true,()->a.info("Software updates",
                            "Android manages system updates. Check your device settings for update options."));
                a.soft("Android",()->system(Settings.ACTION_DEVICE_INFO_SETTINGS),"Select");
            });
            a.page().selected=2;
        }));
    }

    private void personal() {
        folders("Personal accounts",()->{
            a.icon(null,"(empty)","",()->a.compact("Application types",()->{
                a.icon("art/233.png","Web","",()->system(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
                a.icon("art/269.png","Multimedia msg.","",()->system(Settings.ACTION_APN_SETTINGS));
                a.icon("art/359.png","Synchronisation","",()->system(Settings.ACTION_SYNC_SETTINGS));
                a.icon("art/360.png","Instant messaging","",()->system(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));
                a.icon("art/369.png","Access point","",()->system(Settings.ACTION_APN_SETTINGS));
                a.soft("",null,"Android");
            }));
            a.soft("",null,"Add");
        });
    }

    void restore(Runnable confirmReset) {
        folders("Restore factory settings",()->{
            a.item("Restore settings only",confirmReset);
            a.item("Restore all",()->a.info("Restore all",
                    "Only launcher settings can be restored. Choose Restore settings only. Your phone and personal data are unaffected."));
        });
    }

    private void notice(boolean stop,String... lines) {
        a.panel(new Ui.Panel() {
            private final Runnable dismiss=()->{
                if (a.page()!=null && a.page().panel==this) a.back();
            };
            { a.screen.postDelayed(dismiss,1900); }
            public String title() { return ""; }
            public boolean overlay() { return true; }
            public String[] keys() { return new String[]{"","",""}; }
            public void draw(Canvas c,int w,int h) {
                a.popup(c,h-132,130);
                for (int i=0;i<lines.length;i++)
                    a.lcd(c,lines[i],MenuType.ROW,10,h-104+i*28,164,0xff000000,Paint.Align.LEFT);
                a.art(c,stop?"art/stop.png":"art/690-1.png",174,h-90,54,46);
            }
            public boolean key(int key) { dismiss.run(); return true; }
            public void close() { a.screen.removeCallbacks(dismiss); }
        });
    }

    private void userCertificates() {
        // There is no launcher credential store. Leave client identities entirely to Android.
        a.compact("User certificates",()->{
            a.icon(null,"(no certificates)","",()->a.info("User certificates",
                    "The launcher stores no user certificates. Use Android to manage credentials."));
            a.soft("Android",this::level,"");
        });
    }

    private void authorities() {
        a.compact("Authority certificates",()->{
            a.icon(null,"Reading certificates","",null);
            a.soft("",null,"");
        });
        Home.Page page=a.page();
        new Thread(()->{
            Runnable build;
            try {
                ArrayList<Authority> roots=Authority.read();
                build=()->authorityRows(roots);
            } catch (GeneralSecurityException | RuntimeException unavailable) {
                build=()->a.item("Android settings",this::level);
            }
            Runnable rows=build;
            a.runOnUiThread(()->{
                if (a.page()!=page || a.isDestroyed()) return;
                page.build=rows;
                a.refresh();
            });
        },"Trusted authorities").start();
    }

    private void authorityRows(ArrayList<Authority> roots) {
        if (roots.isEmpty()) {
            a.icon(null,"(no certificates)","",this::level);
            a.soft("Android",this::level,"");
            return;
        }
        for (Authority root:roots)
            a.icon(null,root.name,"",()->a.info(root.name,root.details()));
        a.soft("Options",()->a.options(()->{
            a.item("Select use",()->{
                a.back();
                a.info("Select use","Android manages trust for secure connections. This list shows the authorities trusted by this app.");
            });
            row("Delete","",true,()->{
                a.back();
                a.info("Delete","Only Android can manage trusted certificates.");
            });
            a.item("Android settings",()->{ a.back(); level(); });
        }),"View");
    }

    /** Read only the public issuers of this application's default TLS trust manager. */
    static final class Authority {
        private static final Pattern NAME=Pattern.compile("(?:^|(?<!\\\\),)CN=((?:\\\\.|[^,])*)");
        final String name;
        private final X509Certificate cert;

        private Authority(X509Certificate cert) {
            this.cert=cert;
            String subject=cert.getSubjectX500Principal().getName();
            Matcher match=NAME.matcher(subject);
            name=match.find()?match.group(1).replace("\\,",","):subject;
        }

        static ArrayList<Authority> read() throws GeneralSecurityException {
            TrustManagerFactory factory=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            factory.init((KeyStore)null);
            ArrayList<Authority> roots=new ArrayList<>();
            for (TrustManager manager:factory.getTrustManagers()) {
                if (manager instanceof X509TrustManager trust)
                    for (X509Certificate cert:trust.getAcceptedIssuers()) roots.add(new Authority(cert));
            }
            roots.sort(Comparator.comparing(root->root.name,String.CASE_INSENSITIVE_ORDER));
            return roots;
        }

        String details() {
            SimpleDateFormat date=new SimpleDateFormat("dd-MM-yyyy",Locale.US);
            String fingerprint;
            try {
                byte[] digest=MessageDigest.getInstance("SHA-256").digest(cert.getEncoded());
                StringBuilder hex=new StringBuilder();
                for (byte b:digest) hex.append(String.format(Locale.US,"%02X ",b));
                fingerprint=hex.toString().trim();
            } catch (GeneralSecurityException error) { fingerprint="Unavailable"; }
            return "Issuer:\n"+cert.getIssuerX500Principal().getName(X500Principal.RFC2253)
                    +"\nOwner:\n"+cert.getSubjectX500Principal().getName(X500Principal.RFC2253)
                    +"\nValid from:\n"+date.format(cert.getNotBefore())
                    +"\nValid until:\n"+date.format(cert.getNotAfter())
                    +"\nSerial number:\n"+cert.getSerialNumber().toString(16).toUpperCase(Locale.US)
                    +"\nSHA-256:\n"+fingerprint;
        }
    }
}
