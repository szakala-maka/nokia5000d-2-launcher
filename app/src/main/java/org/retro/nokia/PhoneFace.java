package org.retro.nokia;

import android.graphics.*;
import android.telecom.Call;
import android.view.*;
import java.io.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.retro.nokia.PhoneActivity.Page;
import static org.retro.nokia.PhoneService.state;

/** Series 40 logical LCD, with the same theme and key bands as Home. */
final class PhoneFace extends View {
    private static final DateTimeFormatter CLOCK=DateTimeFormatter.ofPattern("HH:mm");
    private final PhoneActivity a;
    private final NokiaFont font;
    private final Paint paint=new Paint();
    private final Bitmap[] keys=new Bitmap[3];
    private final Bitmap calls;
    private Bitmap background,bar;
    private int ink,h,first,top;
    private float scale,x0,y0;
    PhoneFace(PhoneActivity a) {
        super(a);
        this.a=a;
        font=new NokiaFont(a);
        setBackgroundColor(Color.BLACK);
        setLayerType(LAYER_TYPE_SOFTWARE,null);
        setFocusableInTouchMode(true);
        setDefaultFocusHighlightEnabled(false);
        calls=load("single/CALLS.png");
        for (int i=0;i<3;i++) keys[i]=load("art/"+(817+i)+".png");
    }

    private Bitmap load(String file) {
        try (InputStream in=getContext().getAssets().open(file)) {
            return BitmapFactory.decodeStream(in);
        } catch (IOException ignored) { return null; }
    }

    void theme() {
        String theme=a.getSharedPreferences("s40",0).getString("theme","Blue Impressions");
        String dir="themes/"+theme+"/";
        ink=switch(theme) {
            case "Green Impressions","Purple Impressions" -> Color.BLACK;
            case "Electro equalizer","Tinted rhythm","White impressions" -> Color.WHITE;
            default -> 0xffcecfce;
        };
        background=load(dir+"list.png");
        bar=load(dir+"bar.png");
    }

    private void image(Canvas c,Bitmap b,int x,int y,int width,int height) {
        if (b!=null) c.drawBitmap(b,null,new Rect(x,y,x+width,y+height),paint);
    }

    private void text(Canvas c,String s,int x,int y,int size,int max,boolean bold,Paint.Align align) {
        if (s.isEmpty()) return;
        if (s.length()>100) s=s.substring(0,100)+"...";
        while (size>14 && font.width(s,size,bold)>max) size--;
        if (font.width(s,size,bold)>max) {
            int n=s.length();
            while (n>0 && font.width(s.substring(0,n)+"...",size,bold)>max) n--;
            s=s.substring(0,n)+"...";
        }
        int width=Math.round(font.width(s,size,bold));
        if (align==Paint.Align.RIGHT) x-=width;
        if (align==Paint.Align.CENTER) x-=width/2;
        font.draw(c,s,x,y,size,bold,ink);
    }
    private void center(Canvas c,String s,int y,int size,boolean bold) {
        text(c,s,120,y,size,228,bold,Paint.Align.CENTER);
    }

    @Override protected void onDraw(Canvas c) {
        Call call=a.call;
        if (call==null || a.service==null) return;
        int w=getWidth()-getPaddingLeft()-getPaddingRight();
        int height=getHeight()-getPaddingTop()-getPaddingBottom();
        if (w<=0 || height<=0) return;
        scale=Math.min(w/240f,height/320f);
        h=Math.round(height/scale);
        x0=getPaddingLeft()+(w-240*scale)/2;
        y0=getPaddingTop();
        c.save();
        c.translate(x0,y0);
        c.scale(scale,scale);
        c.clipRect(0,0,240,h);
        image(c,background,0,0,240,h);
        String title=switch(a.page) {
            case OPTIONS -> "Options";
            case AUDIO -> "Audio output";
            case WAIT -> "Send more tones?";
            default -> PhoneState.label(state(call));
        };
        text(c,title,5,32,22,174,true,Paint.Align.LEFT);
        text(c,LocalTime.now().format(CLOCK),235,31,18,53,false,Paint.Align.RIGHT);
        if (a.page==Page.CALL) summary(c,call);
        else if (a.page==Page.KEYPAD) keypad(c,call);
        else menu(c,call);
        String[] labels=a.keys();
        for (int i=0;i<3;i++) {
            image(c,keys[i],i*80,h-26,80,26);
            text(c,labels[i],i==0?2:i==1?120:238,h-5,i==1?23:19,76,i==1,
                    i==0?Paint.Align.LEFT:i==1?Paint.Align.CENTER:Paint.Align.RIGHT);
        }
        c.restore();
        if (isShown()) postInvalidateDelayed(1000);
    }

    private void summary(Canvas c,Call call) {
        List<Call> lines=a.service.lines();
        int mid=(h-320)/2;
        int size=Math.min(110,62+mid);
        image(c,calls,120-size/2,109+mid-size,size,size);
        String name=PhoneService.name(call), number=PhoneService.number(call);
        center(c,name,mid+139,28,true);
        if (!number.equals(name)) center(c,number,mid+163,21,false);
        long connected=call.getDetails().getConnectTimeMillis();
        if (connected>0) {
            String elapsed=PhoneState.duration(System.currentTimeMillis()-connected);
            font.drawClock(c,elapsed,120-font.clockWidth(elapsed,29)/2,mid+200,29,ink);
        }
        if (!PhoneState.ringing(state(call))) {
            center(c,a.service.audio()+(a.service.muted()?"  /  Muted":""),mid+227,19,false);
        }
        if (lines.size()>1) {
            Call next=lines.get((lines.indexOf(call)+1)%lines.size());
            center(c,PhoneState.label(state(next))+" - "+PhoneService.name(next),h-48,17,false);
        } else if (state(call)==Call.STATE_ACTIVE) center(c,"0-9  *  #   Keypad",h-48,17,false);
    }

    private void menu(Canvas c,Call call) {
        center(c,PhoneService.name(call),66,21,true);
        top=82;
        int count=(h-28-top)/33;
        first=Math.max(0,a.selected-count+1);
        for (int j=0;j<count && first+j<a.items.size();j++) {
            int y=top+j*33;
            if (first+j==a.selected) image(c,bar,2,y,236,33);
            text(c,a.items.get(first+j).text,8,y+24,22,224,false,Paint.Align.LEFT);
        }
        if (a.items.isEmpty()) center(c,"No SIM available",128,20,false);
    }

    private void keypad(Canvas c,Call call) {
        center(c,PhoneService.name(call),66,22,true);
        center(c,"Send DTMF tones",h/2-20,23,true);
        center(c,"Press 0-9, * or #",h/2+15,20,false);
    }
}
