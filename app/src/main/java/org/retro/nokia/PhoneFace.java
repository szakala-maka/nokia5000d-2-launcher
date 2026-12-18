package org.retro.nokia;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.telephony.*;
import android.view.View;
import java.io.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static android.telecom.Call.*;
import static android.graphics.Paint.Align.*;
import static org.retro.nokia.PhoneActivity.Page;

/** A 240-wide LCD. The view receives presentation data only, never Telecom handles. */
final class PhoneFace extends View {
    private final MenuType type;
    private final Paint paint=new Paint();
    private final Map<String,Bitmap> images=new HashMap<>();
    private final Rect src=new Rect(),dst=new Rect();
    private int ink,h,battery,level,selected,state=-1;
    private long started,connected,refreshAt;
    private String dir,caller,number,other,route;
    private boolean muted;
    private String[] keys,rows;
    private Bitmap photo;

    void photo(Bitmap bitmap) {
        photo=bitmap;
        invalidate();
    }
    private Page page;
    private DateTimeFormatter clock;

    PhoneFace(Context context) {
        super(context);
        type=new MenuType(context,new NokiaFont(context));
        setBackgroundColor(Color.BLACK);
        setLayerType(LAYER_TYPE_SOFTWARE,null);
        setDefaultFocusHighlightEnabled(false);
        paint.setFilterBitmap(false);
    }

    void theme() {
        android.content.SharedPreferences prefs=getContext().getSharedPreferences("s40",0);
        String theme=prefs.getString("theme","Blue Impressions");
        clock=DateTimeFormatter.ofPattern("12 h".equals(prefs.getString("clock","24 h"))?"hh:mm":"HH:mm",Locale.US);
        dir="themes/"+theme+"/";
        ink=switch(theme) {
            case "Green Impressions","Purple Impressions" -> Color.BLACK;
            case "Electro equalizer","Tinted rhythm","White impressions" -> Color.WHITE;
            default -> 0xffcecfce;
        };
        refreshAt=0;
    }

    void display(int state,String caller,String number,String other,long connected,
                 boolean muted,String route,Page page,String[] rows,int selected,String[] keys) {
        if (state!=this.state || !caller.equals(this.caller)) started=SystemClock.uptimeMillis();
        this.state=state;
        this.caller=caller;
        this.number=number;
        this.other=other;
        this.connected=connected;
        this.muted=muted;
        this.route=route;
        this.page=page;
        this.rows=rows;
        this.selected=selected;
        this.keys=keys;
        invalidate();
    }

    private Bitmap load(String file) {
        if (!images.containsKey(file)) {
            try (InputStream in=getContext().getAssets().open(file)) {
                images.put(file,BitmapFactory.decodeStream(in));
            } catch (IOException ignored) { images.put(file,null); }
        }
        return images.get(file);
    }

    private void image(Canvas c,String path,int x,int y,int width,int height) {
        Bitmap b=load(path);
        if (b==null) return;
        dst.set(x,y,x+width,y+height);
        c.drawBitmap(b,null,dst,paint);
    }

    private void status(Canvas c,long now) {
        if (now>=refreshAt) {
            refreshAt=now+10000;
            battery=getContext().getSystemService(BatteryManager.class)
                    .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            if (Build.VERSION.SDK_INT>=28) try {
                SignalStrength signal=getContext().getSystemService(TelephonyManager.class).getSignalStrength();
                level=signal==null?0:signal.getLevel();
            } catch (RuntimeException unavailable) { level=0; }
        }
        image(c,"art/antenna.png",2,0,10,22);
        for (int i=0;i<Math.min(level,4);i++) image(c,"art/bar"+(i+1)+".png",14+i*5,0,5,22);
        image(c,"art/battery"+Math.min(4,Math.max(1,(battery+24)/25))+".png",38,0,24,22);
        image(c,"art/handset.png",64,0,21,22);
        switch (route) {
            case "Speaker" -> image(c,"art/speaker.png",85,0,27,22);
            case "Headset" -> image(c,"art/headset.png",85,0,27,22);
            case "Bluetooth" -> image(c,"art/518.png",85,0,22,22);
        }
        type.draw(c,LocalTime.now().format(clock),MenuType.TIME,240,17,64,ink,RIGHT);
    }

    @Override protected void onDraw(Canvas c) {
        if (page==null) return;
        int w=getWidth()-getPaddingLeft()-getPaddingRight();
        int height=getHeight()-getPaddingTop()-getPaddingBottom();
        if (w<=0 || height<=0) return;
        float scale=Math.min(w/240f,height/320f);
        h=Math.round(height/scale);
        c.save();
        c.translate(getPaddingLeft()+(w-240*scale)/2,getPaddingTop());
        c.scale(scale,scale);
        c.clipRect(0,0,240,h);
        long now=SystemClock.uptimeMillis();
        image(c,dir+"list.png",0,0,240,h);
        status(c,now);
        boolean panel=page==Page.CALL || page==Page.OPTIONS || page==Page.KEYPAD;
        if (panel) summary(c,now-started);
        if (page!=Page.CALL) menu(c);
        for (int i=0;i<3;i++) {
            image(c,"art/"+(817+i)+".png",i*80,h-26,80,26);
            type.draw(c,keys[i],i==1?MenuType.CENTRE:MenuType.TITLE,i==0?2:i==1?120:238,
                    h-(i==1?4:3),76,ink,i==0?LEFT:i==1?CENTER:RIGHT);
        }
        c.restore();
        if (isShown()) postInvalidateDelayed(page==Page.CALL && state!=STATE_HOLDING?100:1000);
    }

    private void summary(Canvas c,long elapsed) {
        boolean incoming=PhoneState.ringing(state);
        boolean active=state==STATE_ACTIVE || state==STATE_HOLDING;
        String heading=active || incoming || state==STATE_DISCONNECTING ?
                PhoneState.label(state) : "Calling";
        type.draw(c,heading,MenuType.TITLE,2,40,connected>0?150:236,ink,LEFT);
        if (active && connected>0)
            type.draw(c,PhoneState.duration(System.currentTimeMillis()-connected),
                    MenuType.TITLE,238,40,88,ink,RIGHT);
        // EJ 0x113e (incoming), 0x118b (outgoing) and the 0x1770
        // connected pane. Extra height belongs above the identity area.
        int top=h-(incoming || active?111:116);
        if (other.isEmpty() && photo!=null) {
            // Fit the photograph in the 212 x 159 caller picture rectangle.
            float scale=Math.min(212f/photo.getWidth(),159f/photo.getHeight());
            int w=Math.round(scale*photo.getWidth()),height=Math.round(scale*photo.getHeight());
            int y=(48+top-height)/2;
            dst.set((240-w)/2,y,(240+w)/2,y+height);
            c.drawBitmap(photo,null,dst,paint);
        }
        if (active && muted && other.isEmpty()) image(c,"art/8.png",70,81+(h-320)/2,100,100);
        if (!other.isEmpty()) {
            image(c,dir+"bar.png",0,top-74,240,73);
            type.draw(c,other,MenuType.DETAIL,30,top-31,207,ink==Color.BLACK?ink:Color.WHITE,LEFT);
        }
        image(c,dir+"bar.png",0,top,240,h-28-top);
        int color=ink==Color.BLACK?ink:Color.WHITE;
        boolean named=!number.isEmpty() && !number.equals(caller);
        // If Android provides no display name, keep the full width for the number.
        String first=caller;
        String second=named?number:"";
        int y=top+(incoming?5:7);
        image(c,"art/5.png",4,y+(named?29:0),24,24);
        type.draw(c,first,type.measure(first,MenuType.ROW)>207?MenuType.DETAIL:MenuType.ROW,
                30,y+21,207,color,LEFT);
        type.draw(c,second,type.measure(second,MenuType.ROW)>207?MenuType.DETAIL:MenuType.ROW,
                30,y+50,207,color,LEFT);
        Bitmap strip=load("art/cli-"+(incoming?14:active?16:15)+".png");
        if (strip!=null && state!=STATE_HOLDING) {
            int frame=(int)((elapsed/100)%(strip.getHeight()/12));
            int line=h-(incoming?45:active?43:48);
            src.set(0,12*frame,240,12*frame+12);
            dst.set(0,line,240,line+12);
            c.drawBitmap(strip,src,dst,paint);
        }
    }

    private void menu(Canvas c) {
        boolean popup=page==Page.OPTIONS || page==Page.KEYPAD;
        int count=Math.min(7,rows.length);
        int rh=popup && count>=4?32:34;
        int y=48;
        if (popup) {
            c.drawColor(0x99000000);
            String path=dir+"popup.png";
            if (load(path)==null) path="themes/Blue Impressions/popup.png";
            if (page==Page.KEYPAD) {
                image(c,path,2,h-152,236,122);
                type.draw(c,"Send DTMF tones",MenuType.ROW,10,h-123,220,Color.BLACK,LEFT);
                type.draw(c,rows[0],MenuType.ROW,230,h-47,218,Color.BLACK,RIGHT);
                return;
            }
            y=h-35-count*rh;
            image(c,path,0,y-7,240,count*rh+14);
        } else {
            String title=page==Page.SIM?"Select SIM":page==Page.WAIT?"Send more tones?":"Audio output";
            type.draw(c,title,MenuType.TITLE,2,40,210,ink,LEFT);
            type.draw(c,Integer.toString(selected+1),MenuType.TITLE,238,40,26,ink,RIGHT);
        }
        int first=Math.max(0,selected-count+1);
        for (int j=0;j<count;j++,y+=rh) {
            boolean focus=first+j==selected;
            if (focus) image(c,dir+"bar.png",popup?3:0,y,popup?220:224,rh);
            type.draw(c,rows[first+j],MenuType.ROW,popup?5:2,y+23,218,
                    focus && ink!=Color.BLACK?Color.WHITE:ink,LEFT);
        }
        if (rows.length==0) type.draw(c,"No SIM available",MenuType.ROW,120,93,222,ink,CENTER);
    }
}
