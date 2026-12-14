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
    @Override public String[] keys() {
        return new String[]{"Options","Call",number.isEmpty()?"Back":"Clear"};
    }

    @Override public void draw(Canvas c, int w, int h) {
        int ink=ui.ink();
        int size=34;
        while (size>19 && ui.width(number,size,true)>w-16) size--;
        int count=number.length()<=16?16:18;
        while (count>1 && ui.width("888888888888888888".substring(0,count),size,true)>w-16) count--;
        int lines=Math.max(1,(number.length()+count-1)/count);
        int y=h-14-(lines-1)*(size+4);
        Paint paint=new Paint();
        paint.setColor(ink);
        for (int i=0;i<lines;i++) {
            int start=i*count,end=Math.min(start+count,number.length());
            String line=number.substring(start,end);
            float x=w-8-ui.width(line,size,true);
            ui.text(c,line,x,y,size,true,ink);
            if (cursor>=start && (cursor<end || (cursor==end && i==lines-1))) {
                float caret=x+ui.width(number.substring(start,cursor),size,true);
                c.drawRect(caret,y-size+2,caret+1.5f,y+2,paint);
            }
            y+=size+4;
        }
    }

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

    private void options() {
        ui.menu("Options", () -> {
            ui.item("Call", () -> comms.call(number));
            if (number.length()==1 && number.charAt(0)>='2' && number.charAt(0)<='9') {
                ui.item("Speed dial " + number, () -> { ui.back(); comms.speedDial(number); });
            }
            ui.item("Write message", () -> comms.write(number));
            ui.item("Save contact", () -> comms.saveContact(number));
            ui.item("Edit number", () -> { ui.back(); edit(); });
            ui.item("Insert +", () -> { ui.back(); insert('+'); });
            ui.item("Clear all", () -> { clear(); ui.back(); });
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
            case KeyEvent.KEYCODE_DPAD_CENTER:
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
