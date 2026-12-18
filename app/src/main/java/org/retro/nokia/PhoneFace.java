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
    private final NokiaFont font;
    private String digits="",notice="";
    private int cursor,anchor=-1,bars=-1;

    void editor(String digits,int cursor,int anchor,int bars,String notice) {
        this.digits=digits;
        this.cursor=cursor;
        this.anchor=anchor;
        this.bars=bars;
        this.notice=notice;
    }
    private final Paint paint=new Paint();
    private final Map<String,Bitmap> images=new HashMap<>();
    private final Rect src=new Rect(),dst=new Rect();
    private int ink,h,battery,level,selected,state=-1;
    private long started,refreshAt;
    private PhoneState.Timer timer;
    private String dir,caller,number,other,route,carrier;
    private boolean showClock;
    private int standbyInk;
    private boolean muted,showDuration;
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
        font=new NokiaFont(context);
        type=new MenuType(context,font);
        setBackgroundColor(Color.BLACK);
        setLayerType(LAYER_TYPE_SOFTWARE,null);
        setDefaultFocusHighlightEnabled(false);
        paint.setFilterBitmap(false);
    }

    void theme() {
        android.content.SharedPreferences prefs=getContext().getSharedPreferences("s40",0);
        showDuration=CallSettings.duration(getContext());
        String theme=prefs.getString("theme","Blue Impressions");
        clock=DateTimeFormatter.ofPattern("12 h".equals(prefs.getString("clock","24 h"))?"hh:mm":"HH:mm",Locale.US);
        dir="themes/"+theme+"/";
        ink=switch(theme) {
            case "Green Impressions","Purple Impressions" -> Color.BLACK;
            case "Electro equalizer","Tinted rhythm","White impressions" -> Color.WHITE;
            default -> 0xffcecfce;
        };
        showClock=!"Hidden".equals(prefs.getString("display.clock","Shown"));
        standbyInk=DisplaySettings.Palette.ink(prefs,ink==Color.BLACK?0xff848284:ink);
        carrier=prefs.getString("operator","");
        if (carrier.isEmpty()) try {
            TelephonyManager tm=getContext().getSystemService(TelephonyManager.class);
            if (tm!=null) carrier=tm.getNetworkOperatorName();
        } catch (RuntimeException ignored) {}
        if (carrier==null || carrier.isEmpty()) carrier="No service";
        refreshAt=0;
    }

    void display(int state,String caller,String number,String other,long connected,
                 boolean muted,String route,Page page,String[] rows,int selected,String[] keys) {
        PhoneState.Timer timer=new PhoneState.Timer();
        timer.observe(state,connected,System.currentTimeMillis(),SystemClock.elapsedRealtime());
        display(state,caller,number,other,timer,muted,route,page,rows,selected,keys);
    }

    void display(int state,String caller,String number,String other,PhoneState.Timer timer,
                 boolean muted,String route,Page page,String[] rows,int selected,String[] keys) {
        if (state!=this.state || !caller.equals(this.caller)) started=SystemClock.uptimeMillis();
        this.state=state;
        this.caller=caller;
        this.number=number;
        this.other=other;
        this.timer=timer;
        this.muted=muted;
        this.route=route;
        this.page=page;
        this.rows=rows;
        this.selected=selected;
        this.keys=keys;
        invalidate();
    }

    void ended(String duration) {
        photo=null;
        display(STATE_DISCONNECTED,"","","",0,false,"",Page.SUMMARY,
                new String[]{duration},0,new String[]{"","OK","Back"});
        setContentDescription("Call ended, Duration "+duration+", OK, Back");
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

    private void status(Canvas c,long now,boolean panel) {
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
        if (page!=Page.SUMMARY && !PhoneState.ringing(state)) image(c,"art/handset.png",64,0,21,22);
        int accessory=PhoneState.ringing(state)?64:85;
        if (page!=Page.KEYPAD && page!=Page.TONE_OPTIONS) switch (route) {
            case "Speaker" -> image(c,"art/speaker.png",accessory,0,27,22);
            case "Headset" -> image(c,"art/headset.png",accessory,0,27,22);
            case "Bluetooth" -> image(c,"art/518.png",accessory,0,22,22);
        }
        if (panel) {
            if (showClock) type.draw(c,LocalTime.now().format(clock),MenuType.CLOCK,240,33,64,standbyInk,RIGHT);
            type.draw(c,carrier,MenuType.DETAIL,2,41,190,standbyInk,LEFT);
            return;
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
        boolean panel=page==Page.CALL || page==Page.NUMBER || page==Page.OPTIONS || page==Page.SUMMARY;
        if (panel) {
            // Use the theme wallpaper even over Android's lockscreen. Never expose a private gallery image.
            Bitmap wall=load(dir+"wall.png");
            if (wall!=null) {
                float zoom=Math.max(240f/wall.getWidth(),(float)h/wall.getHeight());
                int x=Math.round((240-wall.getWidth()*zoom)/2),y=Math.round((h-wall.getHeight()*zoom)/2);
                dst.set(x,y,240-x,h-y);
                c.drawBitmap(wall,null,dst,paint);
            }
            image(c,"art/807.png",0,0,240,30);
        } else image(c,dir+"list.png",0,0,240,h);
        status(c,now,panel);
        if (panel && page!=Page.SUMMARY) summary(c,now-started);
        if (page==Page.CALL && (bars>=0 || !notice.isEmpty())) {
            image(c,"art/808.png",0,h-26,240,26);
            String path=popup();
            CallOverlay.draw(c,type,load(path.equals("themes/Blue Impressions/popup.png")?
                    "calloverlay/popup.png":path),"Headset".equals(route)?load("calloverlay/headset.png"):null,
                    load("calloverlay/indicators.png"),h,bars,notice);
            c.restore();
            postInvalidateDelayed(1000);
            return;
        }
        if (page==Page.NUMBER) {
            c.drawColor(0x99000000);
            image(c,popup(),2,h-152,236,122);
            CommsDial.drawNumber(c,font,digits,cursor,240,h-46);
        } else if (page==Page.SUMMARY) {
            c.drawColor(0x80000000);
            image(c,popup(),2,h-158,236,130);
            type.draw(c,"Call ended",MenuType.ROW,10,h-130,210,Color.BLACK,LEFT);
            type.draw(c,"Duration",MenuType.ROW,10,h-102,154,Color.BLACK,LEFT);
            type.draw(c,rows[0],MenuType.ROW,10,h-74,154,Color.BLACK,LEFT);
            image(c,"art/693-3.png",174,h-116,54,46);
        } else if (page!=Page.CALL) menu(c);
        if (panel) image(c,"art/808.png",0,h-26,240,26);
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
        // Original 03.50 MOCall 0x118b and InCallApp 0x0c38.
        int top=h-(active?106:incoming?111:116);
        if (!active && page!=Page.OPTIONS) c.drawColor(0x80000000);
        if (other.isEmpty() && photo!=null) {
            // Fit the photograph in the 212 x 159 caller picture rectangle.
            float scale=Math.min(212f/photo.getWidth(),159f/photo.getHeight());
            int w=Math.round(scale*photo.getWidth()),height=Math.round(scale*photo.getHeight());
            int y=(48+top-height)/2;
            dst.set((240-w)/2,y,(240+w)/2,y+height);
            c.drawBitmap(photo,null,dst,paint);
        }
        if (active && muted && other.isEmpty()) image(c,"art/8.png",72,89+(h-320)/2,100,100);
        if (!other.isEmpty() && !incoming) {
            image(c,dir+"bar.png",0,top-74,240,73);
            type.draw(c,other,MenuType.DETAIL,30,top-31,207,ink==Color.BLACK?ink:Color.WHITE,LEFT);
        }
        if (page==Page.OPTIONS || page==Page.NUMBER) return;
        image(c,popup(),0,top,240,active?69:h-28-top);
        if (active) {
            image(c,state==STATE_HOLDING?"art/on-hold.png":"art/in-call.png",3,top+7,24,24);
            identity(c,caller,top+29);
            String label=state==STATE_HOLDING?"On hold":"In call";
            type.draw(c,label,MenuType.ROW,29,top+58,108,Color.BLACK,LEFT);
            if (showDuration) type.draw(c,PhoneState.duration(timer.durationMillis(SystemClock.elapsedRealtime())),
                    MenuType.DETAIL,236,top+58,99,Color.BLACK,RIGHT);
            return;
        }
        if (incoming) {
            boolean unknown=number.isEmpty() && caller.equals("Unknown number");
            image(c,"art/5.png",4,top+5,24,24);
            identity(c,unknown?"Call":caller,top+27);
            if (!unknown) identity(c,other.isEmpty()?"calling":"waiting",top+56);
        } else {
            String heading=state==STATE_DISCONNECTING?"Ending call":
                    "Calling"+"...".substring(0,1+(int)((elapsed/400)%3));
            type.draw(c,heading,MenuType.ROW,30,top+29,207,Color.BLACK,LEFT);
            image(c,"art/5.png",4,top+36,24,24);
            identity(c,caller,top+58);
        }
        Bitmap strip=load("art/cli-"+(incoming?14:15)+".png");
        if (strip!=null) {
            int frame=(int)((elapsed/100)%(strip.getHeight()/12));
            int line=h-(incoming?45:48);
            src.set(0,12*frame,240,12*frame+12);
            dst.set(0,line,240,line+12);
            c.drawBitmap(strip,src,dst,paint);
        }
    }

    private void identity(Canvas c,String name,int baseline) {
        type.draw(c,name,type.measure(name,MenuType.ROW)>207?MenuType.DETAIL:MenuType.ROW,
                state==STATE_ACTIVE || state==STATE_HOLDING?29:30,baseline,207,Color.BLACK,LEFT);
    }

    private String popup() {
        String path=dir+"popup.png";
        return load(path)==null?"themes/Blue Impressions/popup.png":path;
    }

    private void field(Canvas c) {
        int start=0,end=digits.length();
        while (type.measure(digits.substring(start,end),MenuType.ROW)>218) {
            if (start<cursor) start++;
            else end--;
        }
        String shown=digits.substring(start,end);
        int x=229-type.measure(shown,MenuType.ROW);
        int caret=x+type.measure(digits.substring(start,cursor),MenuType.ROW);
        int y=h-43;
        type.draw(c,shown,MenuType.ROW,x,y,218,Color.BLACK,LEFT);
        if (anchor>=0 && anchor!=cursor) {
            int from=Math.max(start,Math.min(cursor,anchor)),to=Math.min(end,Math.max(cursor,anchor));
            int left=x+type.measure(digits.substring(start,from),MenuType.ROW);
            int right=x+type.measure(digits.substring(start,to),MenuType.ROW);
            paint.setColor(0xff6bcfff);
            c.drawRect(left,y-23,right,y+5,paint);
            paint.setColor(Color.BLACK);
            type.draw(c,digits.substring(from,to),MenuType.ROW,left,y,218,Color.WHITE,LEFT);
        } else if (cursor<digits.length()) c.drawRect(caret,y-21,caret+2,y+4,paint);
    }

    private void menu(Canvas c) {
        if (page==Page.KEYPAD || page==Page.TONE_OPTIONS) {
            image(c,"art/pencil.png",85,0,30,22);
            image(c,"art/mode-numbers.png",117,2,28,18);
            type.draw(c,"Send DTMF",MenuType.TITLE,2,40,220,ink,LEFT);
            image(c,popup(),2,h-162,236,134);
            type.draw(c,"Number:",MenuType.ROW,10,h-130,220,Color.BLACK,LEFT);
            field(c);
            if (page==Page.KEYPAD) return;
        }
        boolean popup=page==Page.OPTIONS || page==Page.TONE_OPTIONS;
        int count=Math.min(7,rows.length);
        int rh=popup?32:34;
        int y=48;
        if (popup) {
            c.drawColor(0x99000000);
            y=h-35-count*rh;
            image(c,popup(),0,y-7,240,count*rh+14);
            if (rows.length>count) {
                int x=225,thumb=rh*count/rows.length,at=y+selected*rh*count/rows.length;
                image(c,"art/25.png",x,y,15,rh*count-2);
                image(c,"art/26.png",x,y+rh*count-2,15,2);
                image(c,"art/24.png",x,at,15,3);
                image(c,"art/22.png",x,at+3,15,thumb-6);
                image(c,"art/23.png",x,at+thumb-3,15,3);
            }
        } else {
            String title=page==Page.SIM?"Select SIM":page==Page.WAIT?"Send more tones?":"Audio output";
            type.draw(c,title,MenuType.TITLE,2,40,210,ink,LEFT);
            type.draw(c,Integer.toString(selected+1),MenuType.DETAIL,239,40,26,ink,RIGHT);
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
