package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.InputType;
import android.view.KeyEvent;

/** Number entry uses the same logical coordinates as the Series 40 display. */
final class CommsDial implements Ui.Panel {
    private static final int LIMIT = 64;
    private final Ui ui;
    private final Comms comms;
    private String number;
    private int cursor;
    private long starTime;

    CommsDial(Ui ui, Comms comms, String number) {
        this.ui=ui;
        this.comms=comms;
        this.number=number;
        cursor=number.length();
        if (number.equals("*")) starTime=android.os.SystemClock.uptimeMillis();
    }

    // Reject invalid addresses in full. Never dial the numeric prefix of a sender ID.
    static String normalize(String value) {
        StringBuilder out = new StringBuilder();
        if (value == null) return "";
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            int digit = Character.digit(c, 10);
            if (digit >= 0) out.append(digit);
            else if (c == '*' || c == '#' || (c == '+' && out.length() == 0)) out.append(c);
            else if (!Character.isSpaceChar(c) && "-().".indexOf(c) < 0) return "";
            if (out.length() > LIMIT) return "";
        }
        return out.toString();
    }

    @Override public String title() { return "Enter number"; }
    @Override public boolean overlay() { return true; }
    @Override public String[] keys() {
        return new String[]{"Options",number.isEmpty()?"":"Save",number.isEmpty()?"Back":"Clear"};
    }

    @Override public void draw(Canvas c, int w, int h) {
        ((Home)ui).screen.popup(c,h-126,122);
        drawNumber(c,((Home)ui).font,number,cursor,w,h-20);
    }

    static void drawNumber(Canvas c,NokiaFont font,String number,int cursor,int w,int baseline) {
        int size=number.length()<=16?50:number.length()<=24?32:22;
        int count=size==50?8:size==32?12:16;
        int last=Math.min(3,Math.max(0,(number.length()-1)/count));
        int step=size+3;
        for(int i=0;i<=last;i++) {
            int end=number.length()-i*count,start=Math.max(0,end-count);
            String line=number.substring(start,end);
            int y=baseline-i*step;
            int face=size;
            while(face>14 && font.width(line,face,false)>216) face--;
            float x=w-10-font.width(line,face,false);
            font.draw(c,line,x,y,face,false,0xff000000);
            if(cursor>=start && cursor<end) {
                float at=x+font.width(number.substring(start,cursor),face,false);
                c.drawRect(at,y-face+4,at+2,y+4,new Paint());
            }
        }
    }

    boolean only(String value) { return number.equals(value); }

    void clear() { number=""; cursor=0; ui.refresh(); }

    private void insert(char ch) {
        if (number.length()>=LIMIT) { ui.note("Number too long"); return; }
        if (ch=='+') {
            if (number.startsWith("+")) return;
            number="+"+number;
        } else {
            if (cursor==0 && number.startsWith("+")) cursor=1;
            number=number.substring(0,cursor)+ch+number.substring(cursor);
        }
        cursor++;
        ui.refresh();
    }

    private void edit() {
        ui.edit("Phone number", number, InputType.TYPE_CLASS_PHONE, value -> {
            String result = normalize(value);
            if (!value.trim().isEmpty() && result.isEmpty()) ui.note("Invalid number");
            else { number=result; cursor=number.length(); }
            ui.refresh();
        });
    }

    private void option(String label,Runnable action) {
        ui.item(label,()->{ui.back();action.run();});
    }
    private void options() {
        ui.options(()->{
            option("Add to contact",()->comms.saveContact(number));
            option("Send message",()->comms.write(number));
            option("Countdown timer",()->((Home)ui).menus.org.countdown());
            option("Call",()->comms.call(number));
            if (number.length()==1 && number.charAt(0)>='2' && number.charAt(0)<='9')
                option("Speed dial "+number,()->comms.speedDial(number));
            option("Edit number",this::edit);
            option("Insert +",()->insert('+'));
            option("Clear all",this::clear);
        });
    }

    @Override public boolean key(int key) {
        if (key!=KeyEvent.KEYCODE_STAR) starTime=0;
        if (key>=KeyEvent.KEYCODE_0 && key<=KeyEvent.KEYCODE_9) {
            insert((char)('0'+key-KeyEvent.KEYCODE_0));
            return true;
        }
        switch (key) {
            case KeyEvent.KEYCODE_SOFT_LEFT: options(); break;
            case KeyEvent.KEYCODE_SOFT_RIGHT:
            case KeyEvent.KEYCODE_DEL:
                if (number.isEmpty()) ui.back();
                else if (cursor>0) {
                    number=number.substring(0,cursor-1)+number.substring(cursor);
                    cursor--;
                }
                break;
            case KeyEvent.KEYCODE_STAR:
                long now=android.os.SystemClock.uptimeMillis();
                if (cursor==1 && number.startsWith("*") && starTime>0 && now-starTime<850) {
                    number="+"+number.substring(1);
                    starTime=0;
                } else { insert('*'); starTime=now; }
                break;
            case KeyEvent.KEYCODE_POUND: insert('#'); break;
            case KeyEvent.KEYCODE_PLUS: insert('+'); break;
            case KeyEvent.KEYCODE_DPAD_CENTER: if (!number.isEmpty()) comms.saveContact(number); break;
            case KeyEvent.KEYCODE_CALL: comms.call(number); break;
            case KeyEvent.KEYCODE_DPAD_UP: cursor=0; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: cursor=number.length(); break;
            case KeyEvent.KEYCODE_DPAD_LEFT: cursor=Math.max(0,cursor-1); break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: cursor=Math.min(number.length(),cursor+1); break;
            default: return false;
        }
        return true;
    }
}
