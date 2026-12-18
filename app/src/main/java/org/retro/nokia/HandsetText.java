package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.function.Consumer;
import static android.text.InputType.*;
import static android.view.KeyEvent.*;

/** A Series 40 text page. A pending multi-tap letter is already in the buffer. */
final class HandsetText implements Ui.Panel {
    private static final String[] LETTERS={" 0",".,?!'\"1","abc2","def3","ghi4","jkl5",
        "mno6","pqrs7","tuv8","wxyz9"};
    private static final String[] MODES={"Abc","abc","ABC","123"};
    private static final String[] RUSSIAN={LETTERS[0],LETTERS[1],"абвг2","деёжз3","ийкл4","мноп5",
        "рсту6","фхцч7","шщъы8","ьэюя9"};
    private static final String[] UKRAINIAN={LETTERS[0],LETTERS[1],"абвгґ2","деєжз3","иіїйкл4","мноп5",
        "рсту6","фхцч7","шщ8","ьюя9"};
    private static final int FIELD_WIDTH=210, FIELD_LINE=27;
    private String[] letters=LETTERS;
    private final Home a;
    private final String title;
    private final int input;
    private final Consumer<String> done;
    private final Runnable yes;
    private final StringBuilder buffer;
    private final int messageLimit;
    private final ArrayList<Integer> starts=new ArrayList<>();
    private final Paint pen=new Paint();
    private int cursor,mode,first,visible=1,last=-1,cycle;
    private int anchor=-1,scrollX;
    private long deadline,caretSince;
    private boolean upper;
    private final Runnable commit=()->{last=-1; redraw();};
    private final Runnable blink=this::redraw;

    HandsetText(Home home,String title,String value,int type,Consumer<String> done,Runnable yes) {
        this.a=home;
        this.title=title;
        this.input=type;
        this.done=done;
        this.yes=yes;
        buffer=new StringBuilder(value==null?"":value);
        messageLimit=Math.max(1000,buffer.length());
        cursor=buffer.length();
        mode=text()?((input&TYPE_MASK_VARIATION)==TYPE_TEXT_VARIATION_URI?1:0):3;
    }
    private boolean text() { return (input&TYPE_MASK_CLASS)==TYPE_CLASS_TEXT; }
    private boolean phone() { return (input&TYPE_MASK_CLASS)==TYPE_CLASS_PHONE; }
    boolean editing() { return done!=null; }
    private boolean address() { return editing() && title.equals("Enter address"); }
    public String title() { return address()?"":title; }
    private boolean timer() { return editing() && title.equals("Countdown timer"); }
    private boolean notes() { return editing() && title.equals("Notes"); }
    private int fieldLimit;
    void limit(int value) { fieldLimit=Math.max(value,buffer.length()); }
    int limit() { return fieldLimit>0?fieldLimit:timer()?12:notes()?3000:address()?512:title.equals("To")?64:title.equals("Text")?messageLimit:Integer.MAX_VALUE; }
    String value() { return buffer.toString(); }
    private boolean smsField() { return title.equals("To") || title.equals("Text"); }
    String baseMode() { return MODES[mode]; }
    String modeName() {
        if ((smsField() || fieldLimit>0) && mode==0 && cursor>0) {
            int k=cursor;
            while (k>0 && buffer.charAt(k-1)==' ') k--;
            if (k>0 && ".!?\n".indexOf(buffer.charAt(k-1))<0) return MODES[1];
        }
        return MODES[mode];
    }
    void numberMode(boolean on) { close(); mode=on?3:0; redraw(); }
    void heldDigit(int digit) { close(); add(Integer.toString(digit)); }
    void atStart() { close(); cursor=0; }
    void replace(String s) { clear(); add(s); }
    void appendText(String s) { close(); add(s); }
    void language(String name) {
        close();
        letters=switch(name) {
            case "Russian","Русский" -> RUSSIAN;
            case "Ukrainian","Українська" -> UKRAINIAN;
            default -> LETTERS;
        };
    }
    void markAll() { close(); anchor=0; cursor=buffer.length(); redraw(); }
    void startMark() { close(); anchor=cursor; redraw(); }
    boolean marking() { return anchor>=0; }
    String marked() { return marking()?buffer.substring(Math.min(anchor,cursor),Math.max(anchor,cursor)):""; }
    void unmark() { anchor=-1; redraw(); }
    void cutMarked() { close(); deleteMark(); redraw(); }
    private void deleteMark() {
        if (!marking()) return;
        buffer.delete(Math.min(anchor,cursor),Math.max(anchor,cursor));
        cursor=Math.min(anchor,cursor);
        anchor=-1;
    }
    private int fieldWidth(int start,int end) {
        String s=buffer.substring(start,end);
        if (!title.equals("Text") || s.length()<3) return a.screen.type.measure(s,MenuType.ROW);
        return faceRun(null,s,0,0,0);
    }
    // The guest stores smileys as three ordinary characters. Keep cursor and SMS length in text units.
    private int faceRun(Canvas c,String s,int x,int y,int ink) {
        int start=0,left=x;
        for (int i=0;i<s.length();) {
            int index=SmsSymbols.face(s,i);
            if (index<0 || !title.equals("Text")) { i++;continue; }
            String part=s.substring(start,i);
            if (c!=null) {
                a.lcd(c,part,MenuType.ROW,x,y,Integer.MAX_VALUE,ink,Paint.Align.LEFT);
            }
            x+=a.screen.type.measure(part,MenuType.ROW);
            if (c!=null) a.art(c,SmsSymbols.art(index),x+1,y-20,22,22);
            x+=24;
            i+=3;
            start=i;
        }
        String tail=s.substring(start);
        if (c!=null) a.lcd(c,tail,MenuType.ROW,x,y,Integer.MAX_VALUE,ink,Paint.Align.LEFT);
        return x-left+a.screen.type.measure(tail,MenuType.ROW);
    }
    private void drawMark(Canvas c,String s,int x,int y,int start,int stop) {
        int from=Math.max(start,Math.min(anchor,cursor)),to=Math.max(anchor,cursor);
        if (from>stop || from>=to) return;
        int left=x-1+fieldWidth(start,from);
        int right=x-1+fieldWidth(start,Math.min(stop,to));
        if (to>stop && stop<buffer.length() && buffer.charAt(stop)=='\n') right+=6;
        pen.setColor(0xff6bcfff);
        c.drawRect(left,y-23,right,y+4,pen);
        // Redraw the same run so mixed Latin/Cyrillic text keeps its original metrics.
        c.save(); c.clipRect(left,y-23,right,y+4);
        faceRun(c,s,x,y,0xff000000);
        c.restore();
    }
    private void drawCaret(Canvas c,int x,int y,int start,int ink) {
        int caret=x-1+fieldWidth(start,cursor);
        long now=SystemClock.uptimeMillis();
        if (caretSince==0) caretSince=now;
        long phase=(now-caretSince)%1000;
        pen.setColor(ink);
        if (phase<500) c.drawRect(caret,y-23,caret+1,y+4,pen);
        if (last>=0 && cursor>start) c.drawRect(x-1+fieldWidth(start,cursor-1),y+3,caret,y+4,pen);
        a.screen.removeCallbacks(blink);
        a.screen.postDelayed(blink,500-phase%500);
    }
    void inline(Canvas c,int top,int height,int ink,boolean selected) {
        boolean recipient=title.equals("To");
        if (!selected) stopBlink();
        if (recipient) {
            starts.clear(); starts.add(0);
            int width=fieldWidth(0,buffer.length()),caret=fieldWidth(0,cursor);
            int max=Math.max(0,width-FIELD_WIDTH);
            // Keep the viewport still until the caret crosses either edge.
            scrollX=selected?Math.min(max,Math.max(caret-FIELD_WIDTH,Math.min(scrollX,caret))):max;
        } else wrap(true);
        int current=line();
        visible=Math.max(1,height/FIELD_LINE);
        first=Math.min(Math.max(0,starts.size()-visible),Math.min(current,Math.max(first,current-visible+1)));
        c.save(); c.clipRect(6,top,219,top+height);
        for(int i=first;i<Math.min(starts.size(),first+visible);i++) {
            int y=top+28+FIELD_LINE*(i-first),start=starts.get(i),stop=end(i);
            int x=7-scrollX;
            String s=buffer.substring(start,stop);
            // Clip long recipient text at the field edge without adding an ellipsis.
            faceRun(c,recipient && !s.isEmpty()?s+";":s,x,y,ink);
            if (!selected) continue;
            if (marking() && anchor!=cursor) drawMark(c,s,x,y,start,stop);
            if (current==i) drawCaret(c,x,y,start,ink);
        }
        c.restore();
    }
    public String counter() { return timer() || notes() || address()?Integer.toString(Math.max(0,limit()-buffer.length())):""; }
    public String inputMode() { return timer() || notes() || address()?MODES[mode]:""; }
    public String[] keys() {
        if (yes!=null) return new String[]{"","Yes","No"};
        if (!editing()) return new String[]{"","OK","Back"};
        String center=timer()?"Start":notes()?(buffer.length()==0?"":"Save"):address() && buffer.length()==0?"":"OK";
        return new String[]{"Options",center,buffer.length()==0?"Back":"Clear"};
    }
    private void redraw() { a.screen.invalidate(); }
    private void stopBlink() {
        if (caretSince!=0) { a.screen.removeCallbacks(blink); caretSince=0; }
    }
    public void close() {
        last=-1;
        a.screen.removeCallbacks(commit);
        stopBlink();
    }
    void clear() { close(); anchor=-1; buffer.setLength(0); cursor=first=0; redraw(); }

    private int available() { return limit()-buffer.length()+(marking()?Math.abs(anchor-cursor):0); }
    private void add(String s) {
        if (s.length()>available()) { a.note("Text full"); return; }
        deleteMark();
        buffer.insert(cursor,s);
        cursor+=s.length();
        redraw();
    }
    private void digit(int n) {
        if (mode==3) { close(); add(Integer.toString(n)); return; }
        long now=SystemClock.uptimeMillis();
        if (last==n && now<deadline) {
            buffer.deleteCharAt(--cursor);
            cycle=(cycle+1)%letters[n].length();
        } else {
            if (available()<1) { close(); a.note("Text full"); return; }
            deleteMark();
            cycle=0;
            int k=cursor;
            while (k>0 && buffer.charAt(k-1)==' ') k--;
            upper=mode==2 || (mode==0 && (k==0 || ".!?\n".indexOf(buffer.charAt(k-1))>=0));
        }
        char c=letters[n].charAt(cycle);
        add(String.valueOf(upper?Character.toUpperCase(c):c));
        if (caretSince!=0) caretSince=now;
        last=n;
        deadline=now+850;
        a.screen.removeCallbacks(commit);
        a.screen.postDelayed(commit,850);
    }
    boolean type(int c) {
        if (!editing() || !text() || c<32 || !Character.isValidCodePoint(c)) return false;
        close();
        add(new String(Character.toChars(c)));
        return true;
    }
    private void options() {
        a.menu("Options",()->{
            if (text()) {
                a.item("Insert symbol",()->{a.back(); symbols();});
                if ((input&TYPE_TEXT_FLAG_MULTI_LINE)!=0) a.item("New line",()->{a.back(); add("\n");});
                a.item("Writing mode",MODES[mode],()->a.menu("Writing mode",()->{
                    for (int i=0;i<MODES.length;i++) {
                        int pick=i;
                        a.item(MODES[i],()->{ mode=pick; a.back(); a.back(); });
                    }
                }));
            } else if (phone()) a.item("Insert +",()->{a.back(); plus();});
            a.item("Clear text",()->{a.back(); clear();});
            a.item("Cancel",()->{a.back(); a.back();});
        });
    }
    void symbols() {
        close();
        if (smsField() || fieldLimit>0) {
            a.panel(new SmsSymbols(a,this::add));
            return;
        }
        a.panel(new Ui.Panel() {
            final String symbols=".,?!:;'-\"()@/_*+&#%=<>[]{}\\|~^$€£";
            int index;
            public String title() { return "Symbols"; }
            public String[] keys() { return new String[]{"","Use","Back"}; }
            public void draw(Canvas c,int w,int h) {
                for (int i=0;i<symbols.length();i++) {
                    int x=4+(i%7)*33,y=5+(i/7)*32;
                    if (index==i) { pen.setColor(0xff1453a4); c.drawRect(x,y,x+32,y+31,pen); }
                    String s=symbols.substring(i,i+1);
                    a.text(c,s,x+16-a.width(s,20,true)/2,y+22,20,true,index==i?0xffffffff:a.screen.ink());
                }
            }
            public boolean key(int k) {
                switch (k) {
                    case KEYCODE_DPAD_LEFT -> index--;
                    case KEYCODE_DPAD_RIGHT -> index++;
                    case KEYCODE_DPAD_UP -> index-=7;
                    case KEYCODE_DPAD_DOWN -> index+=7;
                    case KEYCODE_DPAD_CENTER -> { a.back(); add(symbols.substring(index,index+1)); }
                    default -> { return false; }
                }
                index=Math.floorMod(index,symbols.length());
                return true;
            }
        });
    }
    private void plus() {
        if (marking() && anchor!=cursor) { add("+"); return; }
        if (buffer.length()==0 || buffer.charAt(0)!='+') { buffer.insert(0,'+'); cursor++; }
    }
    private int line() {
        int n=0;
        while (n+1<starts.size() && starts.get(n+1)<=cursor) n++;
        return n;
    }
    private int end(int n) {
        int end=n+1<starts.size()?starts.get(n+1):buffer.length();
        return end>starts.get(n) && buffer.charAt(end-1)=='\n'?end-1:end;
    }
    private void wrap() { wrap(false); }
    private void wrap(boolean inline) {
        starts.clear();
        starts.add(0);
        int from=0,space=-1;
        String sms=inline && title.equals("Text")?value():null;
        for (int i=0;i<buffer.length();) {
            int after=sms!=null && SmsSymbols.face(sms,i)>=0?i+3:buffer.offsetByCodePoints(i,1);
            if (buffer.charAt(i)=='\n') { from=after; starts.add(from); }
            else {
                if (i>from && (inline?fieldWidth(from,after)>FIELD_WIDTH:a.width(buffer.substring(from,after),18,false)>218)) {
                    from=space>from?space:i;
                    starts.add(from);
                }
                if (buffer.charAt(i)==' ') space=after;
            }
            i=after;
        }
    }
    public boolean key(int k) {
        if (!editing()) {
            switch (k) {
                case KEYCODE_DPAD_UP -> first=Math.max(0,first-1);
                case KEYCODE_DPAD_DOWN -> first=Math.min(first+1,Math.max(0,starts.size()-visible));
                case KEYCODE_DPAD_CENTER -> { a.back(); if (yes!=null) yes.run(); }
                default -> { return false; }
            }
            return true;
        }
        if (k>=KEYCODE_0 && k<=KEYCODE_9) { digit(k-KEYCODE_0); return true; }
        close();
        switch (k) {
            case KEYCODE_SOFT_LEFT -> options();
            case KEYCODE_DPAD_CENTER -> { if (!(address() || notes()) || buffer.length()>0) { a.back(); done.accept(buffer.toString()); } }
            case KEYCODE_SOFT_RIGHT,KEYCODE_DEL -> {
                if (marking() && anchor!=cursor) deleteMark();
                else if (buffer.length()==0 && k==KEYCODE_SOFT_RIGHT) a.back();
                else if (cursor>0) {
                    anchor=-1;
                    int start=buffer.offsetByCodePoints(cursor,-1);
                    buffer.delete(start,cursor);
                    cursor=start;
                }
            }
            case KEYCODE_DPAD_LEFT -> { if (cursor>0) cursor=buffer.offsetByCodePoints(cursor,-1); }
            case KEYCODE_DPAD_RIGHT -> { if (cursor<buffer.length()) cursor=buffer.offsetByCodePoints(cursor,1); }
            case KEYCODE_DPAD_UP,KEYCODE_DPAD_DOWN -> {
                wrap();
                int n=line(), target=n+(k==KEYCODE_DPAD_UP?-1:1);
                if (target<0) cursor=0;
                else if (target>=starts.size()) cursor=buffer.length();
                else {
                    cursor=Math.min(end(target),starts.get(target)+cursor-starts.get(n));
                    if (cursor<buffer.length() && Character.isLowSurrogate(buffer.charAt(cursor))) cursor--;
                }
            }
            case KEYCODE_STAR,KEYCODE_PERIOD -> {
                if (text()) { if (k==KEYCODE_STAR) symbols(); else add("."); }
                else if (phone()) { if (k==KEYCODE_STAR) add("*"); }
                else if ((input&TYPE_NUMBER_FLAG_DECIMAL)!=0 && buffer.indexOf(".")==-1) add(".");
            }
            case KEYCODE_POUND,KEYCODE_MINUS -> {
                if (text()) { if (k==KEYCODE_POUND) {
                        if (smsField()) mode=switch(mode) {
                            case 0 -> 2;
                            case 2 -> 1;
                            case 1 -> title.equals("To")?3:2;
                            default -> 0;
                        };
                        else mode=(mode+1)%4;
                    } else add("-"); }
                else if (phone()) { if (k==KEYCODE_POUND) add("#"); }
                else if ((input&TYPE_NUMBER_FLAG_SIGNED)!=0) {
                    if (buffer.length()>0 && buffer.charAt(0)=='-') {
                        buffer.deleteCharAt(0); cursor=Math.max(0,cursor-1);
                    } else { buffer.insert(0,'-'); cursor++; }
                }
            }
            case KEYCODE_PLUS -> { if (phone()) plus(); else if (text()) add("+"); }
            default -> { return false; }
        }
        return true;
    }

    public void draw(Canvas c,int w,int h) {
        wrap();
        int y=22, ink=a.screen.ink(), current=line();
        if (address()) {
            a.screen.popup(c,h-136,134);
            ink=0xff000000;
            a.lcd(c,"Enter address:",MenuType.ROW,10,h-104,220,ink,Paint.Align.LEFT);
            y=h-78;
        } else if (timer()) {
            a.art(c,"themes/"+a.get("theme","Blue Impressions")+"/popup.png",0,h-136,w,134);
            ink=0xff000000;
            a.lcd(c,"Note for timer:",MenuType.ROW,10,h-104,220,ink,Paint.Align.LEFT);
            y=h-25;
        } else if (notes()) {
            pen.setColor(0xffffffff);
            c.drawRect(0,2,w,h-34,pen);
            ink=0xff000000;
            h-=34;
        } else if (editing()) {
            a.text(c,MODES[mode],6,17,15,true,ink);
            String count=Integer.toString(buffer.length());
            a.text(c,count,w-7-a.width(count,15,false),17,15,false,ink);
            pen.setColor(ink); pen.setAlpha(110);
            c.drawRect(5,22,w-5,23,pen);
            y=44;
        } else if (yes!=null) {
            int high=Math.min(h,Math.max(104,starts.size()*22+28));
            a.screen.popup(c,h-high,high);
            y=h-high+28;
            ink=0xff000000;
        }
        visible=Math.max(1,(h-y-5)/22+1);
        if (editing()) first=Math.min(current,Math.max(first,current-visible+1));
        first=Math.min(first,Math.max(0,starts.size()-visible));
        for (int i=first;i<Math.min(starts.size(),first+visible);i++,y+=22) {
            int start=starts.get(i);
            String s=buffer.substring(start,end(i));
            a.text(c,s,8,y,18,false,ink);
            if (editing() && i==current) {
                float x=8+a.width(buffer.substring(start,cursor),18,false);
                pen.setColor(ink);
                c.drawRect(x,y-16,x+1.5f,y+4,pen);
                if (last>=0) c.drawRect(x-a.width(buffer.substring(cursor-1,cursor),18,false),y+3,x,y+4,pen);
            }
        }
        if (starts.size()>visible) {
            int top=editing()?28:5,span=h-top-5,bar=Math.max(6,span*visible/starts.size());
            top+=(span-bar)*first/(starts.size()-visible);
            pen.setColor(ink);
            c.drawRect(w-5,top,w-2,top+bar,pen);
        }
    }
}
