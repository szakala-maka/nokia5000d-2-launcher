package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import static android.view.KeyEvent.*;

/** RM-362 message and folder details, separate from the message paper. */
final class MessageInfo extends NokiaForm {
    private final String[] fields;
    private List<String> lines;
    private int first;

    private MessageInfo(Ui ui,String title,String... fields) {
        super(ui,title);
        this.fields=fields;
    }
    static String size(long bytes) {
        return String.format(Locale.UK,"%.1f kB",bytes/1024.0);
    }
    static String day(Ui ui,long millis) {
        LocalDate date=Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate();
        if (date.equals(LocalDate.now())) return "Today";
        if (date.equals(LocalDate.now().minusDays(1))) return "Yesterday";
        return DisplaySettings.formatDate(date,ui.prefs().getString("display.order","DD MM YYYY"),
                ui.prefs().getString("display.separator","-"),false);
    }
    static void message(Ui ui,String address,boolean received,String status,long millis,String text,String legacyDate) {
        String time=legacyDate;
        if (millis>0) {
            var date=Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault());
            String format="12 h".equals(ui.prefs().getString("clock","24 h"))?"hh:mm:ss a":"HH:mm:ss";
            time=date.format(DateTimeFormatter.ofPattern(format,Locale.UK))+"\n"+day(ui,millis);
        }
        ui.panel(new MessageInfo(ui,"Message details",received?"Sender:":"To:",address.isEmpty()?"(no address)":address,"",
                status+":",time,"","Size:",size(text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length)));
    }
    static void folder(Ui ui,String name,int count,long bytes) {
        ui.panel(new MessageInfo(ui,"Folder details","Name:",name,"","Size:",size(bytes),"",
                "Number of messages in folder:",Integer.toString(count)));
    }

    public String[] keys() { return new String[]{"","","Back"}; }
    void render(Canvas c) {
        if (lines==null) {
            lines=new ArrayList<>();
            for (String text:fields) lines.addAll(MessageView.wrap(text,222,s->
                    ui instanceof Home home?home.screen.type.measure(s,MenuType.ROW):(int)ui.width(s,24,false)));
        }
        int visible=(h-4)/28;
        int scroll=Math.max(0,lines.size()-visible);
        first=Math.min(first,scroll);
        for (int i=0;i<visible && i+first<lines.size();i++)
            ui.lcd(c,lines.get(i+first),MenuType.ROW,2,24+i*28,222,ui.ink(),Paint.Align.LEFT);
        scrollbar(c,first,Math.max(1,scroll+1));
    }
    public boolean key(int key) {
        if (exit(key)) ui.back();
        if (key==KEYCODE_DPAD_UP) first=Math.max(0,first-1);
        if (key==KEYCODE_DPAD_DOWN) first++;
        return true;
    }
}
