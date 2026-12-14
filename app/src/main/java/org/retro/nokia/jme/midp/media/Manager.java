package org.retro.nokia.jme.midp.media;
import android.media.MediaPlayer;
import org.retro.nokia.jme.JmeRuntime;
import org.retro.nokia.jme.midp.media.control.VolumeControl;
import java.io.*;
import java.util.concurrent.CopyOnWriteArrayList;

public final class Manager {
    public static Player createPlayer(InputStream in,String mime)throws IOException{
        if(in==null)throw new IOException("Missing media");
        JmeRuntime runtime=JmeRuntime.current;
        File temp=File.createTempFile("audio",".bin",runtime.directory);
        try{
            try(OutputStream out=new FileOutputStream(temp)){
                byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))!=-1)out.write(buf,0,n);
            }
            synchronized(runtime){
                if(runtime.stopped)throw new IOException("Suite stopped");
                Audio audio=new Audio(temp,mime,runtime.tones);runtime.handles.add(audio);return audio;
            }
        }finally{temp.delete();}
    }
    private static final class Audio implements Player,VolumeControl,Closeable {
        final MediaPlayer media=new MediaPlayer();
        final String mime;
        final CopyOnWriteArrayList<PlayerListener> listeners=new CopyOnWriteArrayList<>();
        int state=100,volume=100,loops=1,remaining;
        boolean muted;
        final boolean tones;
        Audio(File file,String mime,boolean tones)throws IOException{
            this.tones=tones;
            this.mime=mime;
            try(FileInputStream in=new FileInputStream(file)){media.setDataSource(in.getFD());}
            catch(IOException|RuntimeException e){media.release();throw e;}
            media.setOnCompletionListener(p->{
                if(state!=400)return;
                if(--remaining>0)p.start();
                else{state=300;event("endOfMedia");}
            });
        }
        private void event(String name){for(PlayerListener l:listeners)l.playerUpdate(this,name,getMediaTime());}
        public void addPlayerListener(PlayerListener l){listeners.addIfAbsent(l);}
        public void removePlayerListener(PlayerListener l){listeners.remove(l);}
        public String getContentType(){return mime;}
        public Control getControl(String type){return type.endsWith("VolumeControl")?this:null;}
        public int getState(){return state;}
        public long getDuration(){return state<300?-1:media.getDuration()*1000L;}
        public long getMediaTime(){return state<300?-1:media.getCurrentPosition()*1000L;}
        public long setMediaTime(long time){if(state>=300)media.seekTo((int)(time/1000));return getMediaTime();}
        public void setLoopCount(int count){loops=count;}
        public int setLevel(int value){
            volume=Math.min(100,Math.max(0,value));float v=muted || !tones?0:volume/100f;media.setVolume(v,v);return volume;
        }
        public void setMute(boolean value){muted=value;setLevel(volume);}
        public void realize(){if(state==100)state=200;}
        public void prefetch()throws MediaException{
            if(state>=300)return;
            try{media.prepare();setLevel(volume);state=300;}
            catch(Exception e){close();throw new MediaException(e.toString());}
        }
        public void start()throws MediaException{
            prefetch();remaining=loops;media.setLooping(loops<0);media.start();state=400;event("started");
        }
        public void stop(){if(state==400){media.pause();state=300;event("stopped");}}
        public void deallocate(){stop();}
        public void close(){if(state!=0){state=0;media.release();listeners.clear();}}
    }
}
