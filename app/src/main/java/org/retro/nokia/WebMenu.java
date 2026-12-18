package org.retro.nokia;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import static android.text.InputType.*;

/** Series 40 Web menus. Android handles all page loads and browser data. */
final class WebMenu {
    static final String NOKIA="www.nokia.com";
    static final int URI=TYPE_CLASS_TEXT|TYPE_TEXT_VARIATION_URI;
    private static final String FONT="display.font.Web";
    // Menus creates a new WebMenu on each visit. Keep only the last handoff in this process.
    private static String lastAddress;
    private final Home a;
    private final Consumer<String> browse;

    WebMenu(Home home,Consumer<String> browse) {
        a=home;
        this.browse=browse;
    }

    void open() {
        a.menu("Web",()->{
            a.icon("art/314.png","Nokia.com","",()->visit(NOKIA));
            a.icon("art/306.png","Home","",this::homepage);
            a.icon("art/268.png","Bookmarks","",this::bookmarks);
            a.icon("art/303.png","Go to address","",()->a.edit("Enter address","",URI,this::visit));
            a.icon("art/311.png","Last web addr.","",this::last);
            a.icon("art/323.png","Web settings","",this::settings);
            a.icon("art/297.png","Clear the cache","",()->a.info("Clear the cache",
                    "Open your Android browser's privacy settings to clear cached files. The launcher has no web cache."));
        });
    }

    void homepage() { visit(a.get("url",NOKIA)); }
    void bookmarks() { new WebBookmarks(a,this::visit).open(); }
    void last() {
        if (lastAddress==null) a.note("Web address not available");
        else visit(lastAddress);
    }

    private void visit(String input) {
        String url=WebAddress.normalize(input);
        if (url==null) { a.note("Invalid address"); return; }
        lastAddress=url;
        browse.accept(url);
    }

    private void settings() {
        a.compact("Web settings",()->{
            a.item("Display",()->a.menu("Display",()->{
                a.icon(null,"Font size",a.get(FONT,"Normal font"),this::fontSize);
                browserSetting("Show images");
                browserSetting("Show page title");
                browserSetting("Text wrapping");
            }));
            a.item("General",()->a.menu("General",()->{
                browserSetting("Auto-fill");
                browserSetting("Unicode (UTF-8) addr.");
                browserSetting("Content encoding");
            }));
            a.item("Security",()->a.menu("Security",()->{
                browserSetting("Cookies");
                browserSetting("Alert for unsecure");
                a.icon(null,"WMLscript","Unavailable",()->a.info("WMLscript",
                        "This launcher has no WAP browser and cannot run WMLScript."));
            }));
            a.item("Configuration sett.",()->a.menu("Configuration sett.",()->{
                String home=a.get("url",NOKIA);
                a.icon(null,"Home page",home,()->a.edit("Home page",home,URI,input->{
                    String url=WebAddress.normalize(input);
                    if (url==null) a.note("Invalid address");
                    else a.save("url",url);
                }));
                a.icon(null,"Connection","Android",()->a.info("Connection",
                        "Android manages the network connection. Operator WAP profiles are unavailable."));
            }));
        });
    }

    private void browserSetting(String name) {
        a.icon(null,name,"Android browser",()->a.info(name,
                "Your Android browser controls this feature. Check its settings for available options."));
    }

    private void fontSize() {
        List<String> sizes=Arrays.asList("Small font","Normal font","Large font");
        a.compact("Web menu font",()->{
            for (String size:sizes) a.item(size,()->{ a.save(FONT,size); a.back(); });
        });
        a.page().selected=Math.max(0,sizes.indexOf(a.get(FONT,"Normal font")));
    }
}
