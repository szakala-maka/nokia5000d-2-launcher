package org.retro.nokia.jme.nokia;

import org.retro.nokia.jme.JmeRuntime;

/** Control only the foreground game's keep-awake flag and short vibrations. */
public final class DeviceControl {
    public static void setLights(int group, int level) {
        JmeRuntime r=JmeRuntime.current;
        if (r.lights && group==0) r.host.lights(level>0);
    }
    public static void startVibra(int frequency, long duration) {
        JmeRuntime r=JmeRuntime.current;
        if (r.vibration) r.host.vibrate(frequency>0?duration:0);
    }
}
