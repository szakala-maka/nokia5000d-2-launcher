package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import static android.view.KeyEvent.*;

/** Nokia's pale message paper, used for both Preview and opened messages. */
final class MessageView extends NokiaForm {
    private final String sender, stamp, body, primary;
    private final Runnable action, options, call;
    private List<String> lines;
    private int first, visible=1;
    boolean closed;

    MessageView(Ui ui,String title,String sender,String stamp,String body,String primary,
                Runnable action,Runnable options,Runnable call) {
        super(ui,title);
        this.sender=sender;
        this.stamp=stamp;
        this.body=body;
        this.primary=primary;
        this.action=action;
        this.options=options;
        this.call=call;
    }

    public String[] keys() { return new String[]{options==null?"":"Options",primary,"Back"}; }
    public void close() { closed=true; }

    static List<String> wrap(String text,int width,ToIntFunction<String> measure) {
        List<String> out=new ArrayList<>();
        for (String paragraph:text.replace("\r\n","\n").replace('\r','\n').split("\n",-1)) {
            if (paragraph.isEmpty()) out.add("");
            for (int start=0;start<paragraph.length();) {
                int end=start,space=-1;
                while (end<paragraph.length()) {
                    int cp=paragraph.codePointAt(end),next=end+Character.charCount(cp);
                    if (cp==' ') space=end;
                    if (end>start && measure.applyAsInt(paragraph.substring(start,next))>width) break;
                    end=next;
                }
                boolean split=end<paragraph.length() && space>start;
                if (split) end=space;
                out.add(paragraph.substring(start,end));
                start=end+(split?1:0);
            }
        }
        return out;
    }

    void render(Canvas c) {
        int top=9, bottom=h-2;
        if (lines==null) {
            lines=new ArrayList<>();
            if (!sender.isEmpty()) {
                lines.addAll(wrap(sender,211,this::measure));
                lines.add(stamp);
                lines.add("");
            }
            lines.addAll(wrap(body,202,this::measure));
        }
        visible=Math.max(1,(bottom-top-6)/21);
        first=Math.min(first,Math.max(0,lines.size()-visible));
        int shown=Math.min(visible,lines.size()-first);
        int band=Math.min(bottom,top+Math.max(3,shown+1)*21);
        box(c,2,top+3,224,bottom-3,0xffdeebeb);
        box(c,5,bottom-3,221,bottom,0xffdeebeb);
        box(c,5,top,221,top+3,0xffd6e7e7);
        box(c,2,top+3,224,band,0xffd6e7e7);
        for (int i=0;i<shown;i++)
            ui.lcd(c,lines.get(first+i),MenuType.DETAIL,7,32+21*i,211,0xff000000,Paint.Align.LEFT);
        if (title().equals("Text template") && lines.size()<=visible) return;
        int steps=Math.max(2,lines.size()-visible+1);
        int height=Math.max(12,(h-4)/steps),y=2+first*(h-4-height)/(steps-1);
        ui.art(c,"art/25.png",225,2,15,h-6);
        ui.art(c,"art/26.png",225,h-4,15,2);
        ui.art(c,"art/24.png",225,y,15,3);
        ui.art(c,"art/22.png",225,y+3,15,height-6);
        ui.art(c,"art/23.png",225,y+height-3,15,3);
    }

    private int measure(String s) {
        if (ui instanceof Home home) return home.screen.type.measure(s,MenuType.DETAIL);
        return (int)Math.ceil(ui.width(s,20,false));
    }

    public boolean key(int key) {
        if (exit(key)) ui.back();
        else if (key==KEYCODE_SOFT_LEFT && options!=null) options.run();
        else if (accept(key) && action!=null) action.run();
        else if (key==KEYCODE_CALL && call!=null) call.run();
        else {
            int move=switch(key) {
                case KEYCODE_DPAD_UP -> -1;
                case KEYCODE_DPAD_DOWN -> 1;
                case KEYCODE_DPAD_LEFT -> -visible;
                case KEYCODE_DPAD_RIGHT -> visible;
                default -> 0;
            };
            if (lines!=null) first=Math.max(0,Math.min(lines.size()-visible,first+move));
        }
        return true;
    }
}
