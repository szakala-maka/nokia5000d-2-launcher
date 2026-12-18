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
    private boolean started, backDown;
    private final Runnable exitOnHold = () -> {
        if (backDown) {
            backDown = false;
            ended();
        }
    };

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        String app=getIntent().getStringExtra("app");
        if(app==null||!app.matches("gammon|bloxx|snake")){finish();return;}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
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
        runtime.lights=getIntent().getBooleanExtra("lights",true);
        runtime.vibration=getIntent().getBooleanExtra("vibrate",false);
        if (runtime.lights) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        runtime.tones=getIntent().getBooleanExtra("tones",true);
        events.start();queue=new Handler(events.getLooper());
        queue.post(()->{
            try{midlet=load(this,runtime,getCodeCacheDir());}catch(Throwable e){failure(e);}
        });
    }
    static MIDlet load(android.content.Context context,JmeRuntime runtime,File cache)throws Exception{
        org.retro.nokia.jme.midp.lcdui.Form.loadTheme(context);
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
        resumed=true;
        if (runtime!=null && runtime.vibration) vibrator=getSystemService(Vibrator.class);
        if(queue!=null)queue.post(()->{
            if(midlet==null||ending.get())return;
            try{started=true;midlet.startOriginal();}catch(Throwable e){failure(e);}
        });
    }
    private void releaseKeys() {
        if (lcd != null) lcd.removeCallbacks(exitOnHold);
        backDown = false;
        while (pressed.size() > 0) release(pressed.keyAt(0), true);
    }
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) releaseKeys();
    }
    private boolean resumed;
    private Vibrator vibrator;

    @Override public boolean vibrate(long millis) {
        if (vibrator==null || !vibrator.hasVibrator()) return false;
        runOnUiThread(()->{
            if (!resumed || !runtime.vibration) return;
            if (millis<=0) vibrator.cancel();
            else vibrator.vibrate(VibrationEffect.createOneShot(Math.min(millis,5000),VibrationEffect.DEFAULT_AMPLITUDE));
        });
        return true;
    }
    @Override public void lights(boolean on) {
        runOnUiThread(()->{
            if (!runtime.lights) return;
            if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        });
    }
    @Override protected void onPause(){
        resumed=false;
        if (vibrator!=null && runtime.vibration) vibrator.cancel();
        releaseKeys();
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
    private int translate(KeyEvent event) {
        int code = event.getKeyCode();
        if (code >= KeyEvent.KEYCODE_0 && code <= KeyEvent.KEYCODE_9) {
            int symbol = event.getUnicodeChar();
            if (symbol == '*' || symbol == '#') return symbol;
            return '0' + code - KeyEvent.KEYCODE_0;
        }
        if (code >= KeyEvent.KEYCODE_NUMPAD_0 && code <= KeyEvent.KEYCODE_NUMPAD_9)
            return '0' + code - KeyEvent.KEYCODE_NUMPAD_0;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP: return -1;
            case KeyEvent.KEYCODE_DPAD_DOWN: return -2;
            case KeyEvent.KEYCODE_DPAD_LEFT: return -3;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return -4;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER: return -5;
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_F1:
            case KeyEvent.KEYCODE_SOFT_LEFT: return -6;
            case KeyEvent.KEYCODE_F2:
            case KeyEvent.KEYCODE_SOFT_RIGHT: return -7;
            case KeyEvent.KEYCODE_CLEAR:
            case KeyEvent.KEYCODE_DEL: return -8;
            case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_ENDCALL: return EXIT_KEY;
            case KeyEvent.KEYCODE_PLUS: return '+';
            case KeyEvent.KEYCODE_NUMPAD_MULTIPLY:
            case KeyEvent.KEYCODE_STAR: return '*';
            case KeyEvent.KEYCODE_POUND: return '#';
            default: return event.getUnicodeChar();
        }
    }

    private void sendKey(int key, int action) {
        queue.post(() -> runtime.key(key, action));
    }

    private void release(int source, boolean canceled) {
        int key = pressed.get(source);
        pressed.delete(source);
        if (key == EXIT_KEY) {
            if (!canceled) ended();
        } else if (key != 0 && pressed.indexOfValue(key) < 0) {
            sendKey(key, 1);
        }
    }

    // Delay the right softkey until release so an exit never activates a game command.
    private void handleBack(KeyEvent event) {
        if (event.isCanceled()) {
            backDown = false;
            lcd.removeCallbacks(exitOnHold);
        } else if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (!backDown && event.getRepeatCount() == 0) {
                backDown = true;
                lcd.postDelayed(exitOnHold, ViewConfiguration.getLongPressTimeout());
            }
            if (event.isLongPress()) exitOnHold.run();
        } else if (backDown) {
            lcd.removeCallbacks(exitOnHold);
            backDown = false;
            if (event.getEventTime() - event.getDownTime() >= ViewConfiguration.getLongPressTimeout()) {
                ended();
            } else if (pressed.indexOfValue(-7) < 0) {
                sendKey(-7, 0);
                sendKey(-7, 1);
            }
        }
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int action = event.getAction();
        if (queue == null || (action != KeyEvent.ACTION_DOWN && action != KeyEvent.ACTION_UP))
            return super.dispatchKeyEvent(event);
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            handleBack(event);
            return true;
        }

        // Match the original press even if a modifier changed before release.
        int source = event.getKeyCode() == KeyEvent.KEYCODE_UNKNOWN ? -event.getScanCode() : event.getKeyCode();
        int held = pressed.get(source);
        int key = held == 0 ? translate(event) : held;
        if (key == 0) return super.dispatchKeyEvent(event);
        if (action == KeyEvent.ACTION_UP || event.isCanceled()) {
            release(source, event.isCanceled());
        } else if (event.getRepeatCount() > 0) {
            if (held != 0 && held != EXIT_KEY) sendKey(held, 2);
        } else if (held == 0) {
            // Enter and center, for example, can both be down at once.
            if (key != EXIT_KEY && pressed.indexOfValue(key) < 0) sendKey(key, 0);
            pressed.put(source, key);
        }
        return true;
    }

    private final class Lcd extends View {
        private final Bitmap front = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888);
        private final Canvas buffer = new Canvas(front);
        private final Paint pixels = new Paint();
        private final Rect display = new Rect();

        Lcd() {
            super(JmeActivity.this);
            front.setDensity(Bitmap.DENSITY_NONE);
            pixels.setFilterBitmap(false);
            setBackgroundColor(Color.BLACK);
        }

        synchronized void present(Bitmap frame) {
            buffer.drawBitmap(frame, 0, 0, pixels);
            postInvalidateOnAnimation();
        }

        @Override protected synchronized void onDraw(Canvas c) {
            int width = getWidth() - getPaddingLeft() - getPaddingRight();
            int height = getHeight() - getPaddingTop() - getPaddingBottom();
            // Whole-pixel bounds keep the exact 3:4 ratio even on odd-sized windows.
            int unit = Math.min(width / 3, height / 4);
            if (unit <= 0) return;
            int w = unit * 3, h = unit * 4;
            int x = getPaddingLeft() + (width - w) / 2;
            int y = getPaddingTop() + (height - h) / 2;
            display.set(x, y, x + w, y + h);
            c.drawBitmap(front, null, display, pixels);
        }
    }
}
