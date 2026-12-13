package org.retro.nokia.jme.midp.midlet;
import org.retro.nokia.jme.JmeRuntime;
public abstract class MIDlet {
    protected MIDlet(){}
    protected abstract void startApp() throws MIDletStateChangeException;
    protected abstract void pauseApp();
    protected abstract void destroyApp(boolean unconditional) throws MIDletStateChangeException;
    public final String getAppProperty(String name){return JmeRuntime.current.manifest.getProperty(name);}
    public final void notifyDestroyed(){JmeRuntime.current.close();JmeRuntime.current.host.ended();}
    public final void notifyPaused(){}public final void resumeRequest(){}
    public final int checkPermission(String permission){return 0;}
    public final boolean platformRequest(String url)throws org.retro.nokia.jme.midp.io.ConnectionNotFoundException{throw new org.retro.nokia.jme.midp.io.ConnectionNotFoundException("External actions require native confirmation");}
    public final void startOriginal()throws MIDletStateChangeException{startApp();}
    public final void pauseOriginal(){pauseApp();}
    public final void destroyOriginal()throws MIDletStateChangeException{destroyApp(true);}
}
