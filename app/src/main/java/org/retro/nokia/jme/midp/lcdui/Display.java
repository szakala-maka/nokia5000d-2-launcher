package org.retro.nokia.jme.midp.lcdui;
import org.retro.nokia.jme.JmeRuntime;
import org.retro.nokia.jme.midp.midlet.MIDlet;
public final class Display {
    private static final Display INSTANCE=new Display();
    public static Display getDisplay(MIDlet m){return INSTANCE;}
    public void setCurrent(Displayable d){if(d instanceof Alert)setCurrent((Alert)d,getCurrent());else JmeRuntime.current.show(d);}
    public void setCurrent(Alert alert, Displayable next){alert.open(next);}
    public Displayable getCurrent(){return JmeRuntime.current.display;}
    public boolean vibrate(int duration) {
        JmeRuntime r=JmeRuntime.current;
        return r.vibration && r.host.vibrate(duration);
    }
    public boolean flashBacklight(int duration) {
        JmeRuntime r=JmeRuntime.current;
        if (!r.lights) return false;
        r.host.lights(duration>0);
        if (duration>0) r.host.schedule(()->r.host.lights(false),duration);
        return true;
    }
    public void callSerially(Runnable r){JmeRuntime.current.host.schedule(r,0);}
    public boolean isColor(){return true;}public int numColors(){return 65536;}
}
