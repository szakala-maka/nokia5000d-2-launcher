package org.retro.nokia;

import android.content.res.AssetFileDescriptor;
import android.graphics.Canvas;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import java.io.IOException;

/** The EJ boot display is one still picture, held while the Wakeup score plays. */
final class Startup implements Ui.Panel {
    private final Home a;
    private MediaPlayer player;
    private final Runnable finish=this::dismiss;

    Startup(Home home) { a=home; }

    void open(boolean sound) {
        a.panel(this);
        a.screen.postDelayed(finish,4610);
        if (!sound) return;
        try (AssetFileDescriptor file=a.getAssets().openFd("startup/wakeup.mid")) {
            player=new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            player.setDataSource(file.getFileDescriptor(),file.getStartOffset(),file.getLength());
            player.setVolume(.28f,.28f);
            player.setOnErrorListener((p,what,extra)->{ silence(); return true; });
            player.setOnPreparedListener(p->{
                AudioManager audio=a.getSystemService(AudioManager.class);
                if (p==player && Home.foreground && a.hasWindowFocus() && a.page()!=null &&
                        a.page().panel==this && audio!=null && audio.getRingerMode()==AudioManager.RINGER_MODE_NORMAL &&
                        audio.getMode()==AudioManager.MODE_NORMAL) p.start();
            });
            player.prepareAsync();
        } catch (IOException | RuntimeException ignored) { silence(); }
    }

    private void dismiss() {
        if (a.page()!=null && a.page().panel==this) a.back();
    }
    void silence() {
        if (player!=null) {
            player.release();
            player=null;
        }
    }
    public String title() { return ""; }
    public String[] keys() { return new String[]{"","",""}; }
    public boolean fullScreen() { return true; }
    public void draw(Canvas c,int w,int h) {
        c.drawColor(0xffffffff);
        a.art(c,"startup/startup.png",0,(h-320)/2,240,320);
    }
    public boolean key(int key) { dismiss(); return true; }
    public void close() {
        a.screen.removeCallbacks(finish);
        silence();
    }
}
