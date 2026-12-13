package org.retro.nokia.jme;
import android.app.Activity;
import android.app.ActivityManager;
import android.graphics.*;
import android.os.*;
import android.util.SparseIntArray;
import android.view.*;
import android.widget.Toast;
import dalvik.system.DexClassLoader;
import org.retro.nokia.jme.midp.midlet.MIDlet;
import java.io.*;
import java.util.Properties;
import java.util.jar.JarFile;
import java.util.concurrent.atomic.AtomicBoolean;

/** Manifest-private host for a single bundled suite, running in :games. */
public final class JmeActivity extends Activity implements JmeRuntime.Host {
    private final HandlerThread events=new HandlerThread("MIDP events");
    private final AtomicBoolean ending=new AtomicBoolean();
    private Handler queue;
    private JmeRuntime runtime;
    private MIDlet midlet;
    private Lcd lcd;
    private static final int EXIT_KEY=-9; // Host control, never sent to MIDP.
    private final SparseIntArray pressed=new SparseIntArray();
    private boolean started;

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        String app=getIntent().getStringExtra("app");
        if(app==null||!app.matches("gammon|bloxx|snake")){finish();return;}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN|WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        lcd = new Lcd();
        setContentView(lcd);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController control = getWindow().getInsetsController();
            if (control != null) {
                control.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                control.hide(WindowInsets.Type.systemBars());
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(5894);
        }
        lcd.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 28 && insets.getDisplayCutout() != null) {
                DisplayCutout cutout = insets.getDisplayCutout();
                view.setPadding(cutout.getSafeInsetLeft(), cutout.getSafeInsetTop(),
                        cutout.getSafeInsetRight(), cutout.getSafeInsetBottom());
            } else view.setPadding(0, 0, 0, 0);
            return insets;
        });
        runtime=new JmeRuntime(app,new File(getFilesDir(),"jme/"+app),this);
        events.start();queue=new Handler(events.getLooper());
        queue.post(()->{
            try{midlet=load(this,runtime,getCodeCacheDir());}catch(Throwable e){failure(e);}
        });
    }
    static MIDlet load(android.content.Context context,JmeRuntime runtime,File cache)throws Exception{
        String app=runtime.app;
        String base="jme/"+app+"/";
        Properties metadata=new Properties();
        try(InputStream input=context.getAssets().open(base+"metadata.properties")){metadata.load(input);}
        if(!app.equals(metadata.getProperty("app")))throw new IOException("Suite mismatch");
        File jar=new File(cache,"jme-"+app+".jar");
        if(jar.exists()&&!jar.delete())throw new IOException("Cannot replace suite");
        // Open first and mark read-only before writing, as required by Android 14.
        try(InputStream in=context.getAssets().open(base+"suite.jar");FileOutputStream out=new FileOutputStream(jar)){
            if(!jar.setReadOnly())throw new IOException("Cannot protect suite");
            byte[] buf=new byte[32768];int n;
            while((n=in.read(buf))!=-1)out.write(buf,0,n);
        }
        try(JarFile z=new JarFile(jar,false)){
            runtime.installResources(z);
        }
        runtime.loader=new DexClassLoader(jar.getPath(),cache.getPath(),null,context.getClassLoader()){
            // The games check Nokia-Platform by reading their own manifest.
            @Override public java.net.URL getResource(String name) {
                return findResource(name);
            }
            // Some MIDlets read a complete graphics pack in one read(). The
            // Android ZIP stream can return a short read at a deflate boundary.
            @Override public InputStream getResourceAsStream(String name) {
                try (InputStream input=super.getResourceAsStream(name)) {
                    if (input==null) return null;
                    ByteArrayOutputStream data=new ByteArrayOutputStream();
                    byte[] buf=new byte[8192];
                    for (int n;(n=input.read(buf))!=-1;) data.write(buf,0,n);
                    return new ByteArrayInputStream(data.toByteArray());
                } catch (IOException e) {
                    android.util.Log.w("NokiaJme","Resource unavailable: "+name,e);
                    return null;
                }
            }
        };
        Thread.currentThread().setContextClassLoader(runtime.loader);
        return runtime.loader.loadClass(metadata.getProperty("main")).asSubclass(MIDlet.class).getConstructor().newInstance();
    }
    @Override protected void onResume(){
        super.onResume();
        if(queue!=null)queue.post(()->{
            if(midlet==null||ending.get())return;
            try{started=true;midlet.startOriginal();}catch(Throwable e){failure(e);}
        });
    }
    @Override protected void onPause(){
        if (lcd != null) lcd.release();
        for (int i = 0; i < pressed.size(); i++) {
            int held = pressed.valueAt(i);
            if (held != EXIT_KEY) queue.post(() -> runtime.key(held, 1));
        }
        pressed.clear();
        if(queue!=null)queue.post(()->{
            if(started&&!runtime.stopped){
                try{midlet.pauseOriginal();}catch(Throwable e){failure(e);}
            }
        });
        super.onPause();
    }
    @Override protected void onDestroy(){
        if(queue!=null){
            boolean dedicated=false;
            ActivityManager manager=(ActivityManager)getSystemService(ACTIVITY_SERVICE);
            java.util.List<ActivityManager.RunningAppProcessInfo> processes=manager.getRunningAppProcesses();
            if(processes!=null)for(ActivityManager.RunningAppProcessInfo p:processes)
                if(p.pid==android.os.Process.myPid()&&p.processName.equals(getPackageName()+":games"))dedicated=true;
            final boolean terminate=dedicated&&isFinishing();
            Runnable stop=()->{if(terminate)android.os.Process.killProcess(android.os.Process.myPid());};
            if(terminate)new Handler(Looper.getMainLooper()).postDelayed(stop,1500);
            queue.post(()->{
                try{if(midlet!=null&&!runtime.stopped)midlet.destroyOriginal();}
                catch(Throwable e){android.util.Log.w("NokiaJme","Destroy failed",e);}
                finally{runtime.close();events.quitSafely();stop.run();}
            });
        }
        super.onDestroy();
    }
    public void schedule(Runnable action,int delay) {
        queue.postDelayed(() -> {
            if (ending.get() || runtime.stopped) return;
            try { action.run(); } catch (Throwable error) { failure(error); }
        }, delay);
    }
    public void frame(Bitmap image){if(!ending.get())lcd.present(image);}
    public void ended(){if(ending.compareAndSet(false,true))runOnUiThread(this::finish);}
    public void failure(Throwable error){
        if(!ending.compareAndSet(false,true))return;
        android.util.Log.e("NokiaJme",runtime.app,error);
        runOnUiThread(()->{
            Toast.makeText(this,"Java application error: "+error.getClass().getSimpleName(),Toast.LENGTH_LONG).show();
            finish();
        });
    }
    private int translate(KeyEvent event){
        int code=event.getKeyCode();
        if(code==KeyEvent.KEYCODE_F1||code==KeyEvent.KEYCODE_SOFT_LEFT||code==KeyEvent.KEYCODE_MENU)return -6;
        if(code==KeyEvent.KEYCODE_F2||code==KeyEvent.KEYCODE_SOFT_RIGHT)return -7;
        switch(code){
            case KeyEvent.KEYCODE_DPAD_UP:return -1;
            case KeyEvent.KEYCODE_DPAD_DOWN:return -2;
            case KeyEvent.KEYCODE_DPAD_LEFT:return -3;
            case KeyEvent.KEYCODE_DPAD_RIGHT:return -4;
            case KeyEvent.KEYCODE_DPAD_CENTER:case KeyEvent.KEYCODE_ENTER:case KeyEvent.KEYCODE_NUMPAD_ENTER:return -5;
            case KeyEvent.KEYCODE_CLEAR:case KeyEvent.KEYCODE_DEL:return -8;
            case KeyEvent.KEYCODE_PLUS:return '+';
            case KeyEvent.KEYCODE_STAR:return '*';
            case KeyEvent.KEYCODE_POUND:return '#';
            default:return event.getUnicodeChar();
        }
    }
    @Override public boolean dispatchKeyEvent(KeyEvent raw){
        KeyEvent event=raw;
        int code=event.getKeyCode();
        if(code==KeyEvent.KEYCODE_BACK)return super.dispatchKeyEvent(event);
        if(event.getAction()!=KeyEvent.ACTION_DOWN&&event.getAction()!=KeyEvent.ACTION_UP)
            return super.dispatchKeyEvent(event);
        // Pair releases with the MIDP key originally pressed, even if modifiers change.
        int source=raw.getKeyCode()==KeyEvent.KEYCODE_UNKNOWN?-raw.getScanCode():raw.getKeyCode();
        int held=pressed.get(source);
        boolean first=event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0;
        boolean exit=code==KeyEvent.KEYCODE_ESCAPE||code==KeyEvent.KEYCODE_ENDCALL;
        int key=!first&&held!=0?held:exit?EXIT_KEY:translate(event);
        if(key==EXIT_KEY){
            if(first&&!event.isCanceled())pressed.put(source,EXIT_KEY);
            if(event.getAction()==KeyEvent.ACTION_UP){
                pressed.delete(source);
                if(held==EXIT_KEY&&exit&&!event.isCanceled()&&event.getRepeatCount()==0)ended();
            }
            return true;
        }
        if(key==0||queue==null)return super.dispatchKeyEvent(event);
        int action;
        if(event.getAction()==KeyEvent.ACTION_UP){
            // A canceled UP still releases a held Canvas key. Never invent a press.
            if(held==0)return true;
            pressed.delete(source);
            action=1;
        }else if(event.isCanceled())return true;
        else if(event.getRepeatCount()>0){
            if(held==0)return true;
            action=2;
        }else{
            pressed.put(source,key);
            action=0;
        }
        queue.post(()->runtime.key(key,action));return true;
    }
    private final class Lcd extends View {
        final Bitmap front=Bitmap.createBitmap(240,320,Bitmap.Config.ARGB_8888);
        final Canvas buffer=new Canvas(front);
        final Paint pixels=new Paint();
        private static final int SWITCH = -10;
        private final int[][] layouts = {
            {-6, -1, -7, -3, -5, -4, SWITCH, -2, -8},
            {'1','2','3', '4','5','6', '7','8','9', '*','0','#', -6,SWITCH,-7}
        };
        private final String[][] labels = {
            {"\u2014", "\u25b2", "\u2014", "\u25c0", "OK", "\u25b6", "123", "\u25bc", "C"},
            {"1","2","3", "4","5","6", "7","8","9", "*","0","#", "\u2014","D-pad","\u2014"}
        };
        private final Paint pad = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Rect display = new Rect();
        private int layout, held;
        private float left, top, cellWidth, cellHeight;
        private final Runnable repeat = new Runnable() {
            @Override public void run() {
                if (held == 0) return;
                int key = held;
                queue.post(() -> runtime.key(key, 2));
                postDelayed(this, 100);
            }
        };

        Lcd() {
            super(JmeActivity.this);
            front.setDensity(Bitmap.DENSITY_NONE);
            pixels.setFilterBitmap(false);
            setBackgroundColor(Color.BLACK);
            pad.setTextAlign(Paint.Align.CENTER);
            pad.setTypeface(Typeface.DEFAULT_BOLD);
        }

        synchronized void present(Bitmap frame) {
            buffer.drawBitmap(frame, 0, 0, pixels);
            postInvalidateOnAnimation();
        }

        @Override protected synchronized void onDraw(Canvas c) {
            int width = getWidth() - getPaddingLeft() - getPaddingRight();
            int height = getHeight() - getPaddingTop() - getPaddingBottom();
            if (width <= 0 || height <= 0) return;
            float density = getResources().getDisplayMetrics().density;
            float padHeight = Math.min(height * .32f, 226 * density);
            int w = Math.min(width, (int)((height - padHeight) * .75f));
            int h = w * 4 / 3;
            int x = getPaddingLeft() + (width - w) / 2;
            int y = getPaddingTop() + (int)(height - padHeight - h) / 2;
            display.set(x, y, x + w, y + h);
            c.drawBitmap(front, null, display, pixels);

            cellWidth = Math.min(width / 3f, 144 * density);
            cellHeight = padHeight / (layouts[layout].length / 3);
            left = getPaddingLeft() + (width - 3 * cellWidth) / 2f;
            top = y + h;
            float gap = Math.min(cellHeight * .05f, 3 * density);
            pad.setTextSize(Math.min(cellHeight * .43f, 19 * density));
            for (int i = 0; i < layouts[layout].length; i++) {
                float l = left + i % 3 * cellWidth;
                float t = top + i / 3 * cellHeight;
                int key = layouts[layout][i];
                pad.setColor(key == held ? 0xff54862a : key == -5 ? 0xff344932 : 0xff25292c);
                c.drawRoundRect(l + gap, t + gap, l + cellWidth - gap, t + cellHeight - gap,
                        3 * gap, 3 * gap, pad);
                pad.setColor(Color.WHITE);
                c.drawText(labels[layout][i], l + cellWidth / 2,
                        t + (cellHeight - pad.ascent() - pad.descent()) / 2, pad);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                float x = event.getX() - left, y = event.getY() - top;
                int key;
                if (display.contains((int)event.getX(), (int)event.getY())) {
                    key = -5;
                } else {
                    if (x < 0 || y < 0 || x >= 3 * cellWidth || cellHeight <= 0) return false;
                    int index = (int)(y / cellHeight) * 3 + (int)(x / cellWidth);
                    if (index >= layouts[layout].length) return false;
                    key = layouts[layout][index];
                }
                if (key == SWITCH) {
                    layout ^= 1;
                } else {
                    held = key;
                    queue.post(() -> runtime.key(key, 0));
                    postDelayed(repeat, 420);
                }
                invalidate();
            } else if (event.getActionMasked() == MotionEvent.ACTION_UP
                    || event.getActionMasked() == MotionEvent.ACTION_CANCEL) release();
            return true;
        }

        void release() {
            removeCallbacks(repeat);
            if (held == 0) return;
            int key = held;
            held = 0;
            queue.post(() -> runtime.key(key, 1));
            invalidate();
        }
    }
}
