package org.retro.nokia.jme;

import android.graphics.Bitmap;
import java.io.*;
import java.util.*;
import org.retro.nokia.jme.midp.lcdui.*;

/** One original suite per Activity/class loader. All storage is private to the suite. */
public final class JmeRuntime {
    public interface Host { void frame(Bitmap image); void ended(); void schedule(Runnable action, int delay); void failure(Throwable error);
        default boolean vibrate(long millis) { return false; }
        default void lights(boolean on) {}
    }
    public static volatile JmeRuntime current;
    public final String app;
    public final File directory;
    public final Properties manifest = new Properties();
    public final Host host;
    public volatile ClassLoader loader;
    public volatile Displayable display;
    public volatile boolean stopped;
    public boolean tones=true, lights=true, vibration;
    public final java.util.List<Closeable> handles = new ArrayList<>();
    public JmeRuntime(String app, File directory, Host host) {
        this.app=app; this.directory=directory; this.host=host; directory.mkdirs(); current=this;
    }
    public void installResources(java.util.jar.JarFile jar)throws IOException{
        jar.getManifest().getMainAttributes().forEach((k,v)->manifest.setProperty(k.toString(),v.toString()));
    }
    public InputStream resource(String name) throws IOException {
        String path=name.startsWith("/")?name.substring(1):name;
        InputStream in=loader.getResourceAsStream(path);
        if(in==null) throw new FileNotFoundException(name); return in;
    }
    public void show(Displayable next) {
        Displayable old=display; if(old==next)return; if(old instanceof Canvas)((Canvas)old).hidden();
        display=next; if(next instanceof Canvas)((Canvas)next).shown();
        repaint();
    }
    private final java.util.concurrent.atomic.AtomicBoolean painting=new java.util.concurrent.atomic.AtomicBoolean();
    private long nextFrame;
    public void repaint() {
        Displayable view=display;
        if(stopped||view==null||!painting.compareAndSet(false,true))return;
        try {
            // Some MIDlets call repaint/serviceRepaints in a tight loop.
            long wait=nextFrame-System.nanoTime();
            if(wait>0)java.util.concurrent.locks.LockSupport.parkNanos(wait);
            nextFrame=System.nanoTime()+16_666_667L;
            Bitmap b=view.render();
            if(b!=null&&view==display&&!stopped)host.frame(b);
        } catch(Throwable e){host.failure(e);}
        finally{painting.set(false);}
        if(view!=display)repaint();
    }
    // Accessed on the MIDP event queue. A press can itself change the display.
    private final Map<Integer, Displayable> keyOwners = new HashMap<>();
    public void key(int key, int action) {
        if (stopped) return;
        Displayable d = display;
        if (action == 0) {
            if (d == null) return;
            keyOwners.put(key, d);
        } else if (action == 1) {
            d = keyOwners.remove(key);
            if (d == null) return;
        } else if (d == null || keyOwners.get(key) != d) return;
        try {
            d.dispatchKey(key, action);
            if (action != 1 && d == display && !(d instanceof Canvas)) repaint();
        } catch (Throwable e) { host.failure(e); }
    }
    public synchronized void close() {
        stopped=true;
        for(Closeable c:handles)try{c.close();}catch(IOException ignored){}
        handles.clear();
    }
}
