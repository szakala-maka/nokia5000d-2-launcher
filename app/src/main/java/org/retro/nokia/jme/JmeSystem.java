package org.retro.nokia.jme;
public final class JmeSystem {
    public static String getProperty(String key) {
        if("microedition.platform".equals(key))return "Nokia5000d-2";
        if("microedition.locale".equals(key))return "en-GB";
        if("microedition.encoding".equals(key))return "UTF-8";
        if("microedition.configuration".equals(key))return "CLDC-1.1";
        if("microedition.profiles".equals(key))return "MIDP-2.0";
        if("com.nokia.mid.dateformat".equals(key))return "dd.MM.yyyy";
        return null;
    }
    public static long currentTimeMillis(){return System.currentTimeMillis();}
    public static long nanoTime(){return System.nanoTime();}
    public static void arraycopy(Object a,int b,Object c,int d,int n){System.arraycopy(a,b,c,d,n);}
    public static void gc(){System.gc();}
    public static final java.io.PrintStream out=System.out, err=System.err;
    public static void exit(int code){JmeRuntime.current.host.ended();}
}
