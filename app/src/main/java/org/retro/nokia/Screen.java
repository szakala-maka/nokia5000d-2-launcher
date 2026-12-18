package org.retro.nokia;

import android.content.ComponentName;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.AudioDeviceCallback;
import android.os.*;
import android.telephony.*;
import android.util.LruCache;
import android.view.*;
import java.io.*;
import java.time.*;
import org.retro.nokia.Home.Page;
import org.retro.nokia.Home.Row;

/** Render in the original 240 pixel coordinate system. */
final class Screen extends View {
    // RM-362 03.50, bank 0, template 0x75. Two pixels separate the list from each band.
    private static final int TOP=46, KEYS=26, LIST_TOP=48, LIST_WIDTH=224, SCROLL_X=225;
    private static final int WHITE=Color.WHITE, BLACK=Color.BLACK;
    private final Home a;
    final MenuType type;
    private final Paint pixelArt=new Paint();
    private final Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final LruCache<String,Bitmap> images=new LruCache<>(64);
    private int h,ink,bat,level;
    private String dir,operator="",message="";
    private boolean running;
    private Movie saver;
    private String saverType;
    private final Runnable idleSaver=()->{
        if (running && saverType==null && idle()) preview();
    };
    private boolean idle() { return a.page()==null && a.shortcut<0; }
    void armSaver() {
        removeCallbacks(idleSaver);
        if (running && idle() && !a.get("display.saver","Off").equals("Off"))
            postDelayed(idleSaver,1000L*Integer.parseInt(a.get("display.delay","30")));
    }
    private long started;
    private Page openingPage;
    private String openingTitle;
    private long openingTime;
    private boolean bluetooth;
    private boolean headset;
    private final AudioDeviceCallback accessories=new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] devices) { checkHeadset(); }
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] devices) { checkHeadset(); }
    };
    private void checkHeadset() {
        AudioManager audio=a.getSystemService(AudioManager.class);
        headset=false;
        if (audio!=null) for (AudioDeviceInfo d:audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            if (d.getType()==AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    d.getType()==AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    d.getType()==AudioDeviceInfo.TYPE_USB_HEADSET) { headset=true; break; }
        }
        a.menus.enhancements.headset(headset);
        invalidate();
    }
    void opening(Page parent,String title) {
        openingPage=parent; openingTitle=title; openingTime=SystemClock.uptimeMillis(); invalidate();
    }
    private Runnable pendingLaunch;
    void launching(Page parent,String title,Runnable start) {
        opening(parent,title);
        pendingLaunch=()->{
            boolean visible=running && a.page()==parent && a.hasWindowFocus();
            finishOpening();
            if (visible) start.run();
        };
        postDelayed(pendingLaunch,560);
    }
    boolean skipOpening(int key) {
        if (pendingLaunch==null) { finishOpening(); return false; }
        if (key==KeyEvent.KEYCODE_SOFT_RIGHT || key==KeyEvent.KEYCODE_BACK) finishOpening();
        else pendingLaunch.run();
        return true;
    }
    void finishOpening() {
        if (pendingLaunch!=null) removeCallbacks(pendingLaunch);
        pendingLaunch=null;
        if (openingPage!=null) invalidate();
        openingPage=null;
    }
    private final Runnable clear=()->{message="";invalidate();};
    private final Runnable tick=new Runnable() {
        public void run() {
            if (!running) return;
            bat=a.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            bluetooth=android.provider.Settings.Global.getInt(a.getContentResolver(),"bluetooth_on",0)==1;
            try {
                TelephonyManager tm=a.getSystemService(TelephonyManager.class);
                operator=tm.getNetworkOperatorName();
                if (Build.VERSION.SDK_INT>=28) {
                    SignalStrength s=tm.getSignalStrength();
                    level=s==null?0:s.getLevel();
                }
            } catch (RuntimeException ignored) {}
            invalidate();
            postDelayed(this,30000-System.currentTimeMillis()%30000);
        }
    };
    Screen(Home home) {
        super(home);
        a=home;
        // Keep the 240 px glyphs and icons sharp on Android versions that
        // force bilinear filtering on hardware accelerated bitmap draws.
        pixelArt.setFilterBitmap(false);
        setLayerType(LAYER_TYPE_SOFTWARE,null);
        type=new MenuType(home,home.font);
        setFocusableInTouchMode(true);
        setDefaultFocusHighlightEnabled(false);
        setBackgroundColor(BLACK);
        setContentDescription("Nokia 5000");
    }
    void resume() {
        AudioManager audio=a.getSystemService(AudioManager.class);
        if (audio!=null) audio.registerAudioDeviceCallback(accessories,null);
        checkHeadset();
        a.menus.enhancements.resume();
        running=true; removeCallbacks(tick); tick.run(); armSaver();
    }
    void pause() {
        a.menus.enhancements.pause();
        AudioManager audio=a.getSystemService(AudioManager.class);
        if (audio!=null) audio.unregisterAudioDeviceCallback(accessories);
        finishOpening();
        running=false; removeCallbacks(tick); removeCallbacks(idleSaver); wake();
    }
    void note(String s) { message=s; invalidate(); removeCallbacks(clear); postDelayed(clear,1900); }
    boolean wake() {
        armSaver();
        if (saverType==null) return false;
        saverType=null; saver=null; invalidate(); return true;
    }
    void preview() {
        saverType=a.get("display.saver","Image");
        started=SystemClock.uptimeMillis();
        if (saverType.equals("Image")) {
            try (InputStream stream=a.getAssets().open("themes/"+a.get("theme","Blue Impressions")+"/screen.gif")) {
                saver=Movie.decodeStream(stream);
            } catch (IOException missing) { saver=null; }
        }
        invalidate();
    }
    private void drawSaver(Canvas c) {
        long elapsed=SystemClock.uptimeMillis()-started;
        c.drawColor(BLACK);
        if (saver!=null) {
            saver.setTime((int)(elapsed%Math.max(1,saver.duration())));
            c.scale(240f/saver.width(),(float)h/saver.height());
            saver.draw(c,0,0);
        } else if (saverType.equals("Image")) image(c,dir+"wall.png",0,0,240,h);
        else if (saverType.equals("Slide set")) {
            String[] pictures={"Dots","Freeze","Groove","Petal"};
            image(c,"pictures/"+pictures[(int)(elapsed/5000%4)]+".jpg",0,(h-320)/2,240,320);
        } else if (saverType.equals("Analogue clock")) {
            LocalTime now=LocalTime.now();
            c.save(); c.translate(120,h/2f);
            Paint hand=new Paint(Paint.ANTI_ALIAS_FLAG);
            hand.setColor(WHITE);
            for (int i=0;i<60;i++) {
                hand.setStrokeWidth(i%5==0?4:1);
                c.drawLine(0,-95,0,i%5==0?-83:-90,hand); c.rotate(6);
            }
            float[] angles={now.getHour()*30+now.getMinute()*.5f,now.getMinute()*6,now.getSecond()*6};
            for (int i=0;i<3;i++) {
                hand.setStrokeWidth(6-2*i);
                if (i==2) hand.setColor(0xff6ecdf0);
                c.save(); c.rotate(angles[i]); c.drawLine(0,6,0,i==0?-48:-78,hand); c.restore();
            }
            c.restore();
        } else {
            c.save(); c.translate(120,h/2f); c.scale(3,3);
            type.draw(c,DisplaySettings.time(a),MenuType.CLOCK,0,11,76,WHITE,Paint.Align.CENTER);
            c.restore();
        }
        if (running) postInvalidateDelayed(saver!=null?60:1000);
    }

    private Bitmap load(String file) {
        if (file==null || file.isEmpty()) return null;
        Bitmap cached=images.get(file);
        if (cached!=null) return cached;
        try {
            Bitmap b;
            if (file.startsWith("app:")) {
                Drawable d=a.getPackageManager().getActivityIcon(ComponentName.unflattenFromString(file.substring(4)));
                b=Bitmap.createBitmap(72,72,Bitmap.Config.ARGB_8888);
                d.setBounds(0,0,72,72);
                d.draw(new Canvas(b));
            } else if (file.equals("@wall")) b=BitmapFactory.decodeFile(a.getFileStreamPath("wall.png").getPath());
            else try (InputStream in=a.getAssets().open(file)) { b=BitmapFactory.decodeStream(in); }
            if (b!=null) images.put(file,b);
            return b;
        } catch (Exception e) { return null; }
    }

    private InputStream source(Uri uri) throws IOException {
        if ("file".equals(uri.getScheme()) && uri.getPath()!=null && uri.getPath().startsWith("/android_asset/"))
            return a.getAssets().open(uri.getPath().substring(15));
        return a.getContentResolver().openInputStream(uri);
    }
    void setWallpaper(Uri uri) {
        new Thread(()->{
            try {
                BitmapFactory.Options o=new BitmapFactory.Options();
                o.inJustDecodeBounds=true;
                try (InputStream in=source(uri)) { BitmapFactory.decodeStream(in,null,o); }
                o.inSampleSize=1; o.inJustDecodeBounds=false;
                while (Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1200) o.inSampleSize*=2;
                Bitmap b;
                try (InputStream in=source(uri)) { b=BitmapFactory.decodeStream(in,null,o); }
                if (b==null) throw new IOException();
                try (OutputStream out=a.openFileOutput("wall.png",0)) { b.compress(Bitmap.CompressFormat.PNG,100,out); }
                post(()->{ images.remove("@wall"); a.save("wall","@wall"); note("Wallpaper set"); });
            } catch (Exception e) { post(()->note("Cannot open image")); }
        },"Wallpaper").start();
    }

    private void rect(Canvas c,int x,int y,int r,int b,int color) {
        p.setColor(color); c.drawRect(x,y,r,b,p);
    }
    void image(Canvas c,String path,int x,int y,int w,int height) {
        Bitmap b=load(path);
        if (b!=null) c.drawBitmap(b,null,new Rect(x,y,x+w,y+height),pixelArt);
    }
    private void label(Canvas c,String s,int x,int y,int size,boolean bold,int color,int max,boolean centered) {
        label(c,s,x,y,size,bold,color,max,centered?Paint.Align.CENTER:Paint.Align.LEFT);
    }
    private void label(Canvas c,String s,int x,int y,int size,boolean bold,int color,int max,Paint.Align align) {
        if (s==null || s.isEmpty()) return;
        if (s.length()>100) s=s.substring(0,100);
        while (size>12 && a.width(s,size,bold)>max) size--;
        if (a.width(s,size,bold)>max) {
            while (s.length()>1 && a.width(s+"...",size,bold)>max) s=s.substring(0,s.length()-1);
            s+="...";
        }
        if (align==Paint.Align.CENTER) x=Math.round(x-a.width(s,size,bold)/2);
        if (align==Paint.Align.RIGHT) x-=Math.round(a.width(s,size,bold));
        a.text(c,s,x,y,size,bold,color);
    }

    @Override protected void onDraw(Canvas c) {
        int w=getWidth()-getPaddingLeft()-getPaddingRight(), height=getHeight()-getPaddingTop()-getPaddingBottom();
        if (w<=0 || height<=0) return;
        float scale=Math.min(w/240f,height/320f);
        h=Math.round(height/scale);
        float ox=getPaddingLeft()+(w-240*scale)/2, oy=getPaddingTop();
        c.save(); c.translate(ox,oy); c.scale(scale,scale); c.clipRect(0,0,240,h);
        String theme=a.get("theme","Blue Impressions");
        dir="themes/"+theme+"/";
        ink=switch(theme) {
            case "Green Impressions","Purple Impressions" -> BLACK;
            case "Electro equalizer","Tinted rhythm","White impressions" -> WHITE;
            default -> 0xffcecfce;
        };
        Page page=a.page();
        Page overlay=null;
        java.util.ArrayDeque<Page> layers=new java.util.ArrayDeque<>();
        if (page!=null && page.overlay) {
            java.util.Iterator<Page> it=a.pages.iterator();
            while (it.hasNext()) {
                page=it.next();
                if (!page.overlay) break;
                layers.push(page);
                overlay=page;
                page=null;
            }
            if (page!=null && page.panel instanceof CommsDial) page=null;
        }
        long elapsed=SystemClock.uptimeMillis()-openingTime;
        if (pendingLaunch==null && (elapsed>=560 || page==null || !page.title.equals(openingTitle))) openingPage=null;
        if (openingPage!=null) page=openingPage;
        if (saverType!=null) {
            drawSaver(c);
        } else {
            boolean full=page!=null && page.panel!=null && page.panel.fullScreen();
            if (full) {
                c.save();
                page.panel.draw(c,240,h);
                c.restore();
            } else if (page==null || (overlay!=null && overlay.panel instanceof CommsDial)) standby(c);
            else {
                String background=page.panel==null?"":page.panel.background();
                if (background.isEmpty() || load(background)==null) background=dir+(page.main?"menu":"list")+".png";
                image(c,background,0,0,240,h);
                status(c,false);
                boolean choosing=overlay!=null && overlay.panel instanceof RecipientNumbers && page.title.equals("Send");
                String title=choosing?"Names":page.panel!=null?page.panel.title():page.title;
                if ((page.main && columns(page)==3 && !labels() && !page.title.equals("Organise")) ||
                        page.layout==Ui.Layout.SUITE_GRID && !emptyNotice(page,page.rows.get(0)))
                    title=page.rows.get(page.selected).label;
                if (openingPage!=null && elapsed>120) title=openingTitle;
                type.draw(c,title,MenuType.TITLE,2,40,204,ink,Paint.Align.LEFT);
                if (openingPage==null && !choosing && !page.rows.isEmpty() && page.layout!=Ui.Layout.NAMES && page.layout!=Ui.Layout.CARD && !page.title.equals("Notes") && !emptyNotice(page,page.rows.get(0))) type.draw(c,page.number!=null?page.number:
                        page.rows.get(page.selected).number!=null?page.rows.get(page.selected).number:Integer.toString(page.selected+1),
                        MenuType.DETAIL,239,40,32,ink,Paint.Align.RIGHT);
                if (page.panel!=null) {
                    if (!page.panel.inputMode().isEmpty()) {
                        String mode=page.panel.inputMode();
                        image(c,"art/pencil.png",64,0,30,22);
                        if (mode.equals("123")) image(c,"art/mode-numbers.png",96,2,28,18);
                        else if (mode.equals("Abc")) image(c,"art/mode-sentence.png",96,2,28,18);
                        else if (mode.equals("ABC")) image(c,"art/mode-upper.png",96,2,29,18);
                        else if (mode.equals("abc")) image(c,"art/mode-lower.png",96,2,26,18);
                        else type.draw(c,mode,MenuType.TIME,110,16,28,WHITE,Paint.Align.CENTER);
                    }
                    type.draw(c,page.panel.counter(),page.panel instanceof CalendarForm || page.panel instanceof FolderName || page.panel instanceof OrgCalendar?MenuType.DETAIL:MenuType.TITLE,239,40,68,ink,Paint.Align.RIGHT);
                    c.save(); c.translate(0,TOP); c.clipRect(0,0,240,h-TOP-KEYS);
                    page.panel.draw(c,240,h-TOP-KEYS); c.restore();
                } else if (openingPage==null && !choosing) rows(c,page);
            }
            boolean handsetOptions=page!=null && (page.layout==Ui.Layout.CARD || page.layout==Ui.Layout.NAMES ||
                    page.layout==Ui.Layout.CALLS || page.layout==Ui.Layout.MESSAGES ||
                    page.isSuiteFolder() || page.title.equals("Application downloads") || page.title.equals("Game downloads") ||
                    page.markable || page.title.equals("Data transfer") || page.panel instanceof OrgCalendar || page.panel instanceof CalendarDay || page.panel instanceof CalendarDay.Detail ||
                    page.panel instanceof MessageView || page.panel instanceof Comms.Composer);
            while (!layers.isEmpty()) {
                overlay=layers.pop();
                rect(c,0,0,240,h,0x99000000);
                int count=Math.min(7,overlay.rows.size());
                overlay.first=Math.max(0,Math.min(overlay.first,overlay.rows.size()-count));
                overlay.first=Math.max(overlay.selected-count+1,Math.min(overlay.first,overlay.selected));
                boolean contacts=handsetOptions;
                int rh=contacts || count>=4?32:34;
                int pad=contacts || page!=null && page.panel instanceof NokiaMediaPlayer?7:5;
                int y=h-KEYS-2-(overlay.question==null?2*pad+count*rh:129);
                if (overlay.panel!=null) {
                    c.save(); c.translate(0,TOP); c.clipRect(0,0,240,h-TOP-KEYS);
                    overlay.panel.draw(c,240,h-TOP-KEYS); c.restore();
                } else image(c,popupPath(),0,y,240,h-KEYS-2-y);
                if (contacts && overlay.rows.size()>count) {
                    c.save();
                    if (page.isSuiteFolder()) c.translate(-1,0);
                    scroll(c,y+pad,count*rh,overlay.selected,overlay.rows.size());
                    c.restore();
                }
                if (overlay.question!=null)
                    type.draw(c,overlay.question,MenuType.ROW,10,y+29,220,BLACK,Paint.Align.LEFT);
                else for (int i=overlay.first,j=0;j<count;i++,j++) {
                    int top=y+pad+j*rh;
                    boolean disabled=overlay.rows.get(i).dimmed;
                    if (i==overlay.selected) {
                        if (disabled) image(c,"art/suite-disabled.png",3,top,220,rh);
                        else image(c,dir+"bar.png",3,top,220,rh);
                    }
                    type.draw(c,overlay.rows.get(i).label,MenuType.ROW,5,top+(contacts?23:24),218,
                            disabled?(i==overlay.selected?0xff00194d:0xff848284):i==overlay.selected && ink!=BLACK?WHITE:ink,Paint.Align.LEFT);
                }
                page=overlay;
            }
            String[] keys=page==null?(a.shortcut<0?new String[]{a.menus.standby.label(0),"Menu",a.menus.standby.label(1)}:
                new String[]{"","Open","Back"}):
                page.panel!=null?page.panel.keys():new String[]{page.left,page.center,
                        page.title.equals("Menu")?"Exit":page.right};
            if (page!=null && page.layout==Ui.Layout.CARD && page.center.equals("Call") && page.selected==page.rows.size()-1)
                keys[1]="View";
            if (page!=null && !page.rows.isEmpty() && page.rows.get(page.selected).checked!=null)
                keys[1]=page.rows.get(page.selected).checked?"Unmark":"Mark";
            if (page!=null && page.layout==Ui.Layout.CALLS && !page.rows.isEmpty()) {
                Home.Row row=page.rows.get(page.selected);
                if (row.center!=null) keys[1]=row.center;
                else if (row.icon==null && row.action!=null) keys[1]="Select";
            }
            if (page!=null && page.isSuiteFolder() && !page.rows.isEmpty() && page.rows.get(page.selected).center!=null)
                keys[1]=page.rows.get(page.selected).center;
            if (page!=null && page.markable)
                keys[1]=page.rows.get(page.selected).icon.equals("art/227.png")?"Unmark":"Mark";
            if (page==null && a.guard.visible()) keys=a.guard.draw(c,h);
            if (page==null) image(c,"art/808.png",0,h-KEYS,240,KEYS);
            for (int i=0;i<3 && openingPage==null && (!full || overlay!=null);i++) {
                int x=i*80,y=h-KEYS;
                image(c,"art/"+(817+i)+".png",x,y,80,KEYS);
                // Zones 0x91, 0xaa and 0xbd have a two-pixel inset and a taller centre.
                int at=x+(i==0?2:i==1?40:78);
                Paint.Align align=i==0?Paint.Align.LEFT:i==1?Paint.Align.CENTER:Paint.Align.RIGHT;
                int keyColor=page==null && ink==BLACK?WHITE:ink;
                type.draw(c,keys[i],i==1?MenuType.CENTRE:MenuType.TITLE,at,h-(i==1?4:3),i==1 && keys[i].length()>7?112:76,keyColor,align);
            }
            if (openingPage!=null) {
                rect(c,0,0,240,h,0x88000000);
                int top=h-157;
                popup(c,top,129);
                String first="Opening",second=openingTitle;
                int space=second.indexOf(' ');
                if (space>0 && type.measure(first+" "+second.substring(0,space),MenuType.ROW)<=160) {
                    first+=" "+second.substring(0,space);
                    second=second.substring(space+1);
                }
                type.draw(c,first,MenuType.ROW,10,top+28,220,BLACK,Paint.Align.LEFT);
                type.draw(c,second,MenuType.ROW,10,top+56,220,BLACK,Paint.Align.LEFT);
                int frame=(int)(elapsed/26)%23;
                image(c,"art/701"+(frame==0?"":"-"+frame)+".png",10,top+98,220,24);
                postInvalidateDelayed(26);
            }
            if (!message.isEmpty()) {
                int y=h/2;
                popup(c,y-43,86);
                label(c,message,120,y+6,17,true,BLACK,214,true);
            }
        }
        c.restore();
    }

    int ink() { return ink; }
    private String popupPath() {
        return load(dir+"popup.png")==null?"themes/Blue Impressions/popup.png":dir+"popup.png";
    }
    void popup(Canvas c,int y,int height) {
        image(c,popupPath(),2,y,236,height);
    }
    private void right(Canvas c,String title,int x,int y,int size,boolean bold,int color) {
        a.text(c,title,x-Math.round(a.width(title,size,bold)),y,size,bold,color);
    }
    private void status(Canvas c,boolean idle) {
        status(c,idle,dir.endsWith("/Lights/") || dir.endsWith("/Neon Grid/")?WHITE:ink);
    }
    void status(Canvas c,boolean idle,int clockColor) {
        // Legacy PPM graphics. The four five-pixel bars fit between the
        // measured antenna and battery origins with a two-pixel inset.
        image(c,"art/antenna.png",2,0,10,22);
        for (int j=0;j<Math.min(level,4);j++)
            image(c,"art/bar"+(j+1)+".png",14+j*5,0,5,22);
        int charge=bat<=0?1:Math.min(4,(bat+24)/25);
        image(c,"art/battery"+charge+".png",38,0,24,22);
        int accessory=64;
        if (idle && a.guard.locked()) {
            image(c,"art/keyguard.png",accessory,0,33,22);
            accessory+=33;
        }
        boolean typing=!idle && a.page()!=null && a.page().panel!=null && !a.page().panel.inputMode().isEmpty();
        if (a.menus.comms.unread>0 && !typing) {
            image(c,"art/unread.png",accessory,0,24,22);
            accessory+=24;
        }
        if (idle && headset) image(c,"art/headset.png",accessory,0,27,22);
        if (bluetooth) image(c,"art/518.png",!idle && a.page()!=null && a.page().panel!=null
                && !a.page().panel.inputMode().isEmpty()?126:idle && headset?accessory+28:accessory,0,22,22);
        if (idle) {
            if (a.get("display.clock","Shown").equals("Hidden")) return;
            String t=DisplaySettings.time(a);
            type.draw(c,t,MenuType.CLOCK,240,33,64,DisplaySettings.Palette.ink(a,ink==BLACK?0xff848284:ink),Paint.Align.RIGHT);
        } else type.draw(c,DisplaySettings.time(a),MenuType.TIME,240,17,64,
                clockColor,Paint.Align.RIGHT);
    }
    private void standby(Canvas c) {
        String path=a.get("wall",dir+"wall.png");
        Bitmap wall=path.equals("dots")?null:load(path);
        if (path.equals("dots")) {
            // Standby pattern transcribed from the handset photograph.
            c.drawColor(0xff171c24);
            p.setShader(new LinearGradient(0,0,240,h,0xff10151e,0xff303947,Shader.TileMode.CLAMP));
            rect(c,0,0,240,h,WHITE); p.setShader(null);
            for(int y=34;y<h-KEYS;y+=14) for(int x=5;x<240;x+=14) {
                double band=Math.sin(y*.064+x*.007);
                p.setColor(band>.1?0xff606c78:0xff3b4550);
                c.drawCircle(x,y,band>.1?1.55f:1.05f,p);
            }
            ink=WHITE;
        } else {
            if (wall==null) wall=load(dir+"wall.png");
        }
        if (wall!=null) {
            float z=Math.max(240f/wall.getWidth(),(float)h/wall.getHeight());
            float x=(240-wall.getWidth()*z)/2, y=(h-wall.getHeight()*z)/2;
            c.drawBitmap(wall,null,new RectF(x,y,240-x,h-y),null);
        }
        if (path.equals("@wall") || path.startsWith("pictures/")) {rect(c,0,0,240,76,0x65000000);ink=WHITE;}
        if (wall!=null) image(c,"art/807.png",0,0,240,30);
        status(c,true);
        ink=DisplaySettings.Palette.ink(a,ink);
        String carrier=a.get("operator",operator==null||operator.isEmpty()?"No service":operator);
        type.draw(c,carrier,MenuType.DETAIL,2,41,190,ink,Paint.Align.LEFT);
        boolean dated=DisplaySettings.showDate(a);
        if (dated) {
            type.draw(c,DisplaySettings.date(a,true),MenuType.DETAIL,2,65,215,
                    DisplaySettings.Palette.ink(a,ink==BLACK?BLACK:WHITE),Paint.Align.LEFT);
        }
        String profile=a.menus.profiles.standby();
        if (!profile.isEmpty()) type.draw(c,profile,MenuType.DETAIL,2,dated?85:65,180,ink,Paint.Align.LEFT);
        if (a.get("display.nav","Off").equals("On")) {
            image(c,a.menus.standby.icon(2),107,87,26,26);
            image(c,a.menus.standby.icon(4),78,114,26,26);
            image(c,a.menus.standby.icon(5),136,114,26,26);
            image(c,a.menus.standby.icon(3),107,141,26,26);
        }
        if (a.get("active","Off").equals("On")) {
            int y=h-107;
            rect(c,4,y,236,y+58,0xbfffffff);
            if (a.shortcut>=0) image(c,dir+"grid.png",5+a.shortcut*46,y+2,46,54);
            int[] ids={285,295,312,292,414};
            for (int i=0;i<5;i++) image(c,"art/"+ids[i]+".png",6+i*46,y+6,43,43);
        }
    }
    private boolean labels() { return !a.get("view","").equals("Grid"); }
    int columns(Page page) { return page.layout==Ui.Layout.SUITE_GRID || (page.main && !a.get("view","Grid with labels").equals("List"))?3:1; }
    private void rows(Canvas c,Page page) {
        boolean names=page.layout==Ui.Layout.NAMES, card=page.layout==Ui.Layout.CARD;
        boolean messages=page.layout==Ui.Layout.MESSAGES, calls=page.layout==Ui.Layout.CALLS;
        int start=card?119:LIST_TOP;
        int span=h-KEYS-2-start;
        boolean view=names && page.compact;
        if ((names || page.isSuiteFolder()) && page.search!=null) {
            span-=40;
            image(c,"art/pencil.png",64,0,30,22);
            image(c,"art/names-abc.png",96,2,29,18);
            image(c,dir+"bar.png",2,h-68,230,38);
            image(c,"art/names-find.png",8,h-63,22,23);
            String query=page.search;
            while (type.measure(query,MenuType.TITLE)>188) query=query.substring(1);
            type.draw(c,query,MenuType.TITLE,40,h-45,188,ink==BLACK?BLACK:WHITE,Paint.Align.LEFT);
        }
        if (card) {
            type.draw(c,page.heading,MenuType.ROW,29,90,142,ink,Paint.Align.LEFT);
            image(c,"art/220.png",173,52,46,58);
        }
        int n=page.rows.size(),cols=columns(page);
        boolean suiteList=page.layout==Ui.Layout.SUITE_LIST;
        boolean suiteGrid=page.layout==Ui.Layout.SUITE_GRID;
        boolean labelled=cols==3 && !suiteGrid && labels();
        boolean profiles=suiteList || page.compact || page.title.equals("Profiles");
        boolean folders=page.layout==Ui.Layout.SUITES || page.title.equals("Gallery");
        boolean large=switch(page.title) {
            case "Display settings","Date and time","Change format","Date","Time","Font size","Settings","Web","Messaging","Contacts","All calls","Media","Organiser","Go to","Organise" -> true;
            case "Display","General","Security","Configuration sett." -> true;
            default -> page.main;
        };
        int rh=view?34:names?40:card?34:messages || calls || page.layout==Ui.Layout.FOLDERS?60:cols==3?span/(labelled?3:4):profiles?34:folders || large || page.main?60:48;
        int visible=span/rh;
        boolean fullNames=names && !view && n<=visible;
        int line=page.selected/cols,total=(n+cols-1)/cols;
        page.first=Math.max(0,Math.min(Math.max(0,total-visible),Math.min(line,Math.max(page.first,line-visible+1))));
        for (int i=page.first*cols;i<Math.min(n,(page.first+visible)*cols);i++) {
            Row row=page.rows.get(i);
            boolean selected=i==page.selected;
            int top=start+(i/cols-page.first)*rh;
            int color=selected && !view && (ink!=BLACK || cols==3)?WHITE:ink;
            if (!selected && cols==1 && dir.endsWith("/White impressions/")) color=0xfff1f0f0;
            if (row.dimmed) color=selected?0xff00194d:0xff636563;
            else if (row.action==null) color=ink==BLACK?0x6f000000:0xff666666;
            if (selected && page.moving) color=BLACK;
            if (page.isSuiteFolder() && emptyNotice(page,row)) {
                type.draw(c,row.label,MenuType.ROW,112,top+23,224,ink,Paint.Align.CENTER);
                continue;
            }
            if (cols==3) {
                // 0x1281 / 0x13cf. Three 74-pixel cells leave two one-pixel gutters.
                int x=i%3*74;
                int y=top+(rh-(labelled?81:61))/2;
                if (selected && page.moving) rect(c,x,y,x+74,y+(labelled?81:61),0x80ffffff);
                else if (selected) image(c,dir+"grid.png",x,y,74,labelled?81:61);
                if (suiteGrid) {
                    if (row.icon.startsWith("icons/")) image(c,row.icon,x+7,y,60,60);
                    else image(c,row.icon,x+15,y+9,43,43);
                    if (row.checked!=null) image(c,"art/227.png",x+50,y+2,24,24);
                    continue;
                }
                if (row.label.equals("Net monitor")) image(c,row.icon,x+15,y+9,43,43);
                else image(c,row.icon,x,y,74,61);
                if (labelled) type.draw(c,row.label.equals("Applications")?"Apps.":row.label,
                        MenuType.GRID,x+37,y+78,74,color,Paint.Align.CENTER);
                continue;
            }
            if (names && row.label.equals("(no matches)") && n==1) {
                label(c,row.label,120,top+25,28,false,ink,240,true);
                continue;
            }
            if (page.layout!=Ui.Layout.NORMAL && row.label.equals("(empty)") && row.icon==null && n==1) {
                type.draw(c,row.label,MenuType.ROW,names?120:112,top+23,names?240:224,ink,Paint.Align.CENTER);
                continue;
            }
            if (emptyNotice(page,row) && n==1) {
                type.draw(c,row.label,MenuType.ROW,112,top+23,220,ink,Paint.Align.CENTER);
                continue;
            }
            if (selected && page.moving) rect(c,0,top,LIST_WIDTH,top+rh,0x80ffffff);
            else if (selected && row.dimmed) rect(c,0,top,LIST_WIDTH,top+rh,0x88636563);
            else if (selected && !view) image(c,dir+"bar.png",0,top,fullNames?240:LIST_WIDTH,rh);
            if (names || card || messages || calls) {
                int left=row.icon==null?(names?3:2):card || view?31:28;
                if (row.icon!=null) {
                    if (row.icon.equals("art/contact-name.png")) image(c,row.icon,3,top+3,22,22);
                    else image(c,row.icon,card?2:0,top+(card?5:3),24,24);
                }
                int max=(fullNames?238:222)-left;
                String size=a.get("display.font."+(names || card?"Contacts":"Messaging"),"Normal font");
                int baseline=top+(view?22:names?28:card?23:24);
                int titleWidth=messages && row.icon!=null?Math.min(max,168):max;
                if (calls || size.equals("Normal font"))
                    type.draw(c,row.label,MenuType.ROW,left,baseline,titleWidth,color,Paint.Align.LEFT);
                else label(c,row.label,left,baseline,size.equals("Large font")?28:18,false,color,titleWidth,false);
                if (row.checked!=null) image(c,row.checked?"art/227.png":"art/228.png",200,top+2,24,24);
                if (messages || calls) {
                    int detailLeft=calls?7:left;
                    type.draw(c,row.detail,MenuType.DETAIL,detailLeft,top+48,222-detailLeft,color,Paint.Align.LEFT);
                }
                continue;
            }
            if (suiteList) {
                if (row.icon.startsWith("icons/")) image(c,row.icon,2,top+5,24,24);
                else if (row.icon.equals("art/268.png")) image(c,"art/267.png",2,top+5,24,24);
                type.draw(c,row.label,MenuType.ROW,28,top+23,row.checked!=null?170:194,color,Paint.Align.LEFT);
                if (row.checked!=null) image(c,"art/227.png",200,top+5,24,24);
            } else if (profiles) { // 0x130f
                boolean transferIcon=page.markable || page.title.equals("Application types") ||
                        page.title.equals("Phone switch") || page.title.equals("Data transfer") ||
                        page.title.equals("Paired devices") || page.title.equals("New note");
                boolean icon=transferIcon || (page.layout==Ui.Layout.SONGS && row.icon!=null) || ((page.title.equals("Navigation key") || page.title.equals("Send") || page.title.equals("Create message") || page.title.equals("Bookmarks") ||
                        page.title.startsWith("Folder: ")) && row.icon!=null);
                if (icon) image(c,row.icon,2,top+5,24,24);
                int left=transferIcon?28:icon?29:2;
                type.draw(c,row.label,MenuType.ROW,left,top+23,222-left,color,Paint.Align.LEFT);
            } else if (folders) { // 0x17e3
                boolean suite=row.icon!=null && row.icon.startsWith("icons/");
                if (suite) image(c,row.icon,6,top+4,48,48);
                else image(c,row.icon,8,top+(page.isSuiteFolder()?6:7),43,43);
                if (row.checked!=null) image(c,"art/227.png",200,top+3,24,24);
                type.draw(c,row.label,MenuType.ROW,60,top+24,row.checked!=null?139:suite?148:162,color,Paint.Align.LEFT);
                if (suite) type.draw(c,"01-01-07",MenuType.DETAIL,60,top+50,92,color,Paint.Align.LEFT);
                type.draw(c,row.detail,MenuType.DETAIL,222,top+50,164,color,Paint.Align.RIGHT);
            } else if (large || page.layout==Ui.Layout.FOLDERS) {
                if (row.action==null) c.saveLayerAlpha(0,top,46,top+rh,70);
                image(c,row.icon,1,top+8,43,43);
                if (row.action==null) c.restore();
                int left=row.icon==null?2:48;
                String size=a.get("display.font."+page.title,"Normal font");
                if ("Normal font".equals(size)) type.draw(c,row.label,MenuType.ROW,left,top+25,222-left,color,Paint.Align.LEFT);
                else label(c,row.label,left,top+25,size.equals("Large font")?28:18,true,color,222-left,false);
                if (row.icon==null || page.layout==Ui.Layout.FOLDERS || page.title.equals("Organiser") || page.title.equals("Messaging"))
                    type.draw(c,row.detail,MenuType.DETAIL,222,top+48,172,color,Paint.Align.RIGHT);
                else type.draw(c,row.detail,MenuType.DETAIL,51,top+48,171,color,Paint.Align.LEFT);
            } else { // 0x1654 for icon and detail, with a single-line fallback
                boolean icon=row.icon!=null && !row.icon.isEmpty();
                int left=icon?47:7;
                if (icon) image(c,row.icon,2,top+2,43,43);
                label(c,row.label,left,top+(row.detail.isEmpty()?30:20),18,false,color,LIST_WIDTH-left,false);
                if (!row.detail.isEmpty()) label(c,row.detail,left,top+43,14,false,color,LIST_WIDTH-left,false);
            }
        }
        if (!fullNames && (total>1 || (page.isSuiteFolder() && total==1) || ((page.compact || messages || calls || page.layout==Ui.Layout.FOLDERS) && total==1))) {
            // Even with three visible rows, the firmware reserves a fourth grid step.
            int steps=cols==3 && !suiteGrid?Math.max(4,total):total;
            scroll(c,start,span,line,steps);
        }
    }

    private static boolean emptyNotice(Page page,Row row) {
        return row.icon==null && (row.label.equals("(no notes)") || row.label.equals("(no certificates)") ||
                page.isSuiteFolder() && (row.label.equals("(no matches)") || row.label.equals("(empty)")));
    }

    private void scroll(Canvas c,int start,int span,int line,int steps) {
        int thumb=Math.max(12,span/steps), y=start+Math.min(span-thumb,span*line/steps);
        if (ink==BLACK) {
            rect(c,233,start,235,start+span,0x89000000);
            rect(c,232,y,236,y+thumb,BLACK);
        }
        else {
            image(c,"art/25.png",SCROLL_X,start,15,span-2);
            image(c,"art/26.png",SCROLL_X,start+span-2,15,2);
            image(c,"art/24.png",SCROLL_X,y,15,3);
            image(c,"art/22.png",SCROLL_X,y+3,15,thumb-6);
            image(c,"art/23.png",SCROLL_X,y+thumb-3,15,3);
        }
    }
}
