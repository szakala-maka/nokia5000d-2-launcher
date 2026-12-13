package org.retro.nokia;

import android.content.ComponentName;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.*;
import android.telephony.*;
import android.util.LruCache;
import android.view.*;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import static android.view.KeyEvent.*;
import org.retro.nokia.Home.Page;
import org.retro.nokia.Home.Row;

/** All hit testing and rendering share the original 240 pixel coordinate system. */
final class Screen extends View {
    private static final int TOP=46, KEYS=26, WHITE=Color.WHITE, BLACK=Color.BLACK;
    private final Home a;
    private final Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final LruCache<String,Bitmap> images=new LruCache<>(64);
    private int h,ink,bat,level;
    private float scale,ox,oy,startX,startY;
    private String dir,operator="",message="";
    private boolean running;
    private Movie saver;
    private long started;
    private final Runnable clear=()->{message="";invalidate();};
    private final Runnable tick=new Runnable() {
        public void run() {
            if (!running) return;
            bat=a.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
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
        setFocusableInTouchMode(true);
        setBackgroundColor(BLACK);
        setContentDescription("Nokia 5000");
    }
    void resume() { running=true; removeCallbacks(tick); tick.run(); }
    void pause() { running=false; removeCallbacks(tick); }
    void note(String s) { message=s; invalidate(); removeCallbacks(clear); postDelayed(clear,1900); }
    boolean wake() {
        if (saver==null) return false;
        saver=null; invalidate(); return true;
    }
    void preview() {
        try (InputStream stream=a.getAssets().open(dir+"screen.gif")) {
            saver=Movie.decodeStream(stream);
            started=SystemClock.uptimeMillis();
            if (saver==null) note("No screen saver");
            invalidate();
        } catch (IOException e) { note("No screen saver"); }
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
    private void image(Canvas c,String path,int x,int y,int w,int height) {
        Bitmap b=load(path);
        if (b!=null) c.drawBitmap(b,null,new Rect(x,y,x+w,y+height),null);
    }
    private void label(Canvas c,String s,int x,int y,int size,boolean bold,int color,int max,boolean centered) {
        if (s==null || s.isEmpty()) return;
        if (s.length()>100) s=s.substring(0,100);
        while (size>12 && a.width(s,size,bold)>max) size--;
        if (a.width(s,size,bold)>max) {
            while (s.length()>1 && a.width(s+"...",size,bold)>max) s=s.substring(0,s.length()-1);
            s+="...";
        }
        a.text(c,s,centered?Math.round(x-a.width(s,size,bold)/2):x,y,size,bold,color);
    }

    @Override protected void onDraw(Canvas c) {
        int w=getWidth()-getPaddingLeft()-getPaddingRight(), height=getHeight()-getPaddingTop()-getPaddingBottom();
        if (w<=0 || height<=0) return;
        scale=Math.min(w/240f,height/320f);
        h=Math.round(height/scale);
        ox=getPaddingLeft()+(w-240*scale)/2; oy=getPaddingTop();
        c.save(); c.translate(ox,oy); c.scale(scale,scale); c.clipRect(0,0,240,h);
        String theme=a.get("theme","Green Impressions");
        dir="themes/"+theme+"/";
        ink=theme.startsWith("Green")||theme.startsWith("Purple")||theme.startsWith("White")?BLACK:WHITE;
        Page page=a.page();
        if (saver!=null) {
            saver.setTime((int)((SystemClock.uptimeMillis()-started)%Math.max(1,saver.duration())));
            c.scale(240f/saver.width(),(float)h/saver.height());
            saver.draw(c,0,0);
            if (running) postInvalidateDelayed(60);
        } else {
            if (page==null) standby(c);
            else {
                image(c,dir+(page.main?"menu":"list")+".png",0,0,240,h);
                status(c,false);
                String title=page.panel!=null?page.panel.title():page.title;
                if (page.main && columns(page)==3 && !labels()) title=page.rows.get(page.selected).label;
                label(c,title,120,41,20,true,ink,212,true);
                if (page.panel!=null) {
                    c.save(); c.translate(0,TOP); c.clipRect(0,0,240,h-TOP-KEYS);
                    page.panel.draw(c,240,h-TOP-KEYS); c.restore();
                } else rows(c,page);
            }
            String[] keys=page==null?new String[]{"Go to","Menu","Names"}:
                page.panel!=null?page.panel.keys():new String[]{page.left,page.center,page.main?"Exit":"Back"};
            boolean pale=page!=null && ink==BLACK;
            if (page==null) image(c,"art/808.png",0,h-KEYS,240,KEYS);
            for (int i=0;i<3;i++) {
                int x=i*80,y=h-KEYS;
                image(c,"art/"+(817+i)+".png",x,y,80,KEYS);
                label(c,keys[i],x+40,h-6,17,true,pale?BLACK:WHITE,77,true);
            }
            if (!message.isEmpty()) {
                int y=h/2;
                rect(c,7,y-28,233,y+28,0xee242424);
                label(c,message,120,y+6,17,true,WHITE,214,true);
            }
        }
        c.restore();
    }

    private String time() {
        return LocalTime.now().format(DateTimeFormatter.ofPattern(a.get("clock","24 h").equals("12 h")?"hh:mm":"HH:mm",Locale.US));
    }
    private void status(Canvas c,boolean idle) {
        int color=idle?ink:WHITE;
        if (!idle) rect(c,0,0,240,21,0x75000000);
        int y=idle?6:3;
        for (int j=0;j<7;j++) rect(c,5+j*3,y+12-j*2,7+j*3,y+14,j*4<level*7?color:(color&0xffffff)|0x44000000);
        rect(c,212,y+4,214,y+10,color);
        rect(c,214,y+1,236,y+2,color); rect(c,214,y+12,236,y+13,color);
        rect(c,214,y+1,215,y+13,color); rect(c,235,y+1,236,y+13,color);
        for (int j=0;j<7;j++) if (bat>0 && j*100<bat*7) rect(c,233-j*3,y+3,235-j*3,y+11,color);
        if (!idle) label(c,time(),120,16,15,true,color,100,true);
    }
    private void standby(Canvas c) {
        String path=a.get("wall",dir+"wall.png");
        Bitmap wall=load(path);
        if (wall==null) wall=load(dir+"wall.png");
        if (wall!=null) {
            float z=Math.max(240f/wall.getWidth(),(float)h/wall.getHeight());
            float x=(240-wall.getWidth()*z)/2, y=(h-wall.getHeight()*z)/2;
            c.drawBitmap(wall,null,new RectF(x,y,240-x,h-y),null);
        }
        if (path.equals("@wall")) {rect(c,0,0,240,103,0x65000000);ink=WHITE;}
        status(c,true);
        String carrier=a.get("operator",operator==null||operator.isEmpty()?"No service":operator);
        label(c,carrier,120,20,16,true,ink,170,true);
        String t=time();
        int size=38;
        a.font.drawClock(c,t,231-a.font.clockWidth(t,size),61,size,ink);
        if (a.get("date","On").equals("On")) {
            String date=LocalDate.now().format(DateTimeFormatter.ofPattern("EEE d.M.yyyy",Locale.UK));
            label(c,date,230-Math.round(a.width(date,16,true)),83,16,true,ink,215,false);
        }
        String profile=a.get("profile","General");
        if (!profile.equals("General")) label(c,profile,8,47,16,true,ink,104,false);
        if (a.get("active","Off").equals("On")) {
            int y=h-107;
            rect(c,4,y,236,y+58,0xbfffffff);
            int[] ids={285,295,312,292,414};
            for (int i=0;i<5;i++) image(c,"art/"+ids[i]+".png",6+i*46,y+6,43,43);
        }
    }
    private boolean labels() { return a.get("view","Grid with labels").equals("Grid with labels"); }
    private boolean single(Page page) { return page.main && a.get("view","").equals("Single"); }
    int columns(Page page) { return page.main && !single(page) && !a.get("view","Grid with labels").equals("List")?3:1; }
    private int rowSize(Page page) {
        int span=h-KEYS-TOP;
        if (columns(page)==3) return span/(labels()?3:4);
        return span/Math.max(1,span/48);
    }
    private void rows(Canvas c,Page page) {
        if (single(page)) {
            int y=(TOP+h-KEYS)/2;
            Row row=page.rows.get(page.selected);
            image(c,row.icon,35,y-101,170,170);
            label(c,row.label,120,y+93,21,true,ink,220,true);
            label(c,"<",16,y,21,true,ink,20,true);
            label(c,">",224,y,21,true,ink,20,true);
            label(c,Integer.toString(page.selected+1),222,40,16,false,ink,28,true);
            return;
        }
        int n=page.rows.size(),cols=columns(page),rh=rowSize(page),visible=(h-KEYS-TOP)/rh;
        int line=page.selected/cols,total=(n+cols-1)/cols;
        page.first=Math.max(0,Math.min(Math.max(0,total-visible),Math.min(line,Math.max(page.first,line-visible+1))));
        for (int i=page.first*cols;i<Math.min(n,(page.first+visible)*cols);i++) {
            Row row=page.rows.get(i);
            boolean selected=i==page.selected;
            int y=TOP+(i/cols-page.first)*rh+rh/2, color=selected && (ink==WHITE || cols==3)?WHITE:ink;
            if (cols==3) {
                int x=44+i%3*76;
                int bh=labels()?80:62;
                if (selected) image(c,dir+"grid.png",x-37,y-bh/2,74,bh);
                image(c,row.icon,x-37,y-bh/2,74,61);
                if (labels()) label(c,row.label,x,y+34,15,false,color,73,true);
            } else {
                if (selected) image(c,dir+"bar.png",6,y-24,224,48);
                boolean icon=row.icon!=null && !row.icon.isEmpty();
                int left=icon?55:13;
                if (icon) {
                    if (page.main) image(c,row.icon,7,y-17,43,35);
                    else image(c,row.icon,9,y-21,42,42);
                }
                label(c,row.label,left,y+(row.detail.isEmpty()?6:-2),18,false,color,222-left,false);
                if (!row.detail.isEmpty()) label(c,row.detail,left,y+16,14,false,color,222-left,false);
            }
        }
        if (total>visible) {
            int span=h-KEYS-TOP;
            rect(c,234,TOP,237,h-KEYS,0x55808080);
            rect(c,233,TOP+span*page.first/total,238,TOP+span*(page.first+visible)/total,ink);
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x=(e.getX()-ox)/scale, y=(e.getY()-oy)/scale;
        if (e.getAction()==MotionEvent.ACTION_DOWN) { startX=x; startY=y; return true; }
        if (e.getAction()!=MotionEvent.ACTION_UP || wake()) return true;
        if (x<0 || x>=240 || y<0 || y>=h) return true;
        Page page=a.page();
        if (page!=null && page.panel!=null && startY>=TOP && startY<h-KEYS && y>=TOP && y<h-KEYS) {
            page.panel.tap((int)x,(int)y-TOP); invalidate(); return true;
        }
        if (Math.abs(y-startY)>25 || Math.abs(x-startX)>30) {
            if (Math.abs(y-startY)>Math.abs(x-startX)) {
                if (page==null) a.menus.apps();
                else for (int i=0;i<Math.min(5,1+(int)Math.abs(y-startY)/55);i++)
                    a.key(y<startY?KEYCODE_DPAD_DOWN:KEYCODE_DPAD_UP);
            } else a.key(x<startX?KEYCODE_DPAD_RIGHT:KEYCODE_BACK);
        } else if (y>=h-KEYS) a.key(x<80?KEYCODE_SOFT_LEFT:x<160?KEYCODE_DPAD_CENTER:KEYCODE_SOFT_RIGHT);
        else if (page==null) {
            if (y<90) a.menus.org.alarm();
            else if (y>=h-107 && y<h-49 && a.get("active","Off").equals("On"))
                a.menus.shortcut(Math.max(0,Math.min(4,((int)x-5)/46)));
            else a.menus.main();
        } else if (y<TOP) a.key(KEYCODE_BACK);
        else if (single(page)) a.key(x<35?KEYCODE_DPAD_LEFT:x>=205?KEYCODE_DPAD_RIGHT:KEYCODE_DPAD_CENTER);
        else {
            int cols=columns(page), i=(page.first+((int)y-TOP)/rowSize(page))*cols+(int)x/(240/cols);
            if (i<page.rows.size()) { page.selected=i; a.key(KEYCODE_DPAD_CENTER); }
        }
        return true;
    }
}
