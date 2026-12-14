package org.retro.nokia;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.VideoView;
import java.util.Locale;
import static android.view.KeyEvent.*;

/** Private Gallery playback. No camera file URI is ever handed to another app. */
public final class VideoActivity extends Activity {
    private VideoView video;
    private Controls controls;
    private int position;
    private boolean ready,failed,playing;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        String clip=getIntent().getStringExtra("clip");
        if (clip==null) { finish(); return; }
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        video=new VideoView(this);
        video.setFocusable(false);
        controls=new Controls();
        FrameLayout.LayoutParams bounds=new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER);
        root.addView(video,bounds);
        root.addView(controls);
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int inset=Math.round((r-l)*36f/240);
            if (bounds.bottomMargin!=inset) {
                bounds.setMargins(0,inset,0,inset);
                video.setLayoutParams(bounds);
            }
        });
        setContentView(root);
        if (android.os.Build.VERSION.SDK_INT>=30) {
            getWindow().setDecorFitsSystemWindows(false);
            android.view.WindowInsetsController bars=getWindow().getInsetsController();
            if (bars!=null) {
                bars.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                bars.hide(android.view.WindowInsets.Type.systemBars());
            }
        } else getWindow().getDecorView().setSystemUiVisibility(5894);
        video.setOnErrorListener((player,what,extra)->{
            failed=true;
            ready=playing=false;
            controls.invalidate();
            return true;
        });
        video.setOnPreparedListener(player->{
            ready=true;
            if (position>0) video.seekTo(position);
            controls.invalidate();
        });
        video.setOnCompletionListener(player->{
            playing=false;
            position=0;
            controls.invalidate();
        });
        video.setVideoURI(Uri.parse(clip));
        playing=true;
        video.start();
    }

    @Override protected void onPause() {
        if (ready && playing) {
            position=video.getCurrentPosition();
            video.pause();
            playing=false;
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (video!=null) video.stopPlayback();
        super.onDestroy();
    }

    @Override public boolean onKeyDown(int key,KeyEvent e) {
        switch (key) {
            case KEYCODE_BACK,KEYCODE_SOFT_RIGHT,KEYCODE_F2,KEYCODE_ESCAPE -> finish();
            case KEYCODE_DPAD_CENTER,KEYCODE_ENTER,KEYCODE_NUMPAD_ENTER,KEYCODE_5,KEYCODE_MEDIA_PLAY_PAUSE -> {
                if (ready && e.getRepeatCount()==0) {
                    if (playing) {
                        position=video.getCurrentPosition();
                        video.pause();
                    } else {
                        video.seekTo(position);
                        video.start();
                    }
                    playing=!playing;
                }
            }
            case KEYCODE_DPAD_LEFT,KEYCODE_DPAD_RIGHT,KEYCODE_4,KEYCODE_6 -> {
                if (ready) {
                    int delta=(key==KEYCODE_DPAD_LEFT || key==KEYCODE_4)?-5000:5000;
                    position=Math.max(0,Math.min(video.getDuration()-1,
                            (playing?video.getCurrentPosition():position)+delta));
                    video.seekTo(position);
                }
            }
            case KEYCODE_SOFT_LEFT,KEYCODE_F1,KEYCODE_MENU -> {
                if (ready) {
                    video.pause();
                    playing=false;
                    position=0;
                    video.seekTo(0);
                }
            }
            default -> { return super.onKeyDown(key,e); }
        }
        controls.invalidate();
        return true;
    }

    private final class Controls extends View {
        final NokiaFont font=new NokiaFont(VideoActivity.this);
        final Paint paint=new Paint();
        Controls() { super(VideoActivity.this); }
        String time(int ms) {
            int s=Math.max(0,ms/1000);
            return String.format(Locale.ROOT,"%02d:%02d",s/60,s%60);
        }
        @Override protected void onDraw(Canvas c) {
            float scale=getWidth()/240f;
            int h=Math.round(getHeight()/scale);
            c.scale(scale,scale);
            int now=playing && ready?video.getCurrentPosition():position;
            int duration=ready?video.getDuration():0;
            font.draw(c,failed?"Cannot play clip":ready?"Video clip":"Opening...",3,22,20,true,Color.WHITE);
            font.draw(c,time(now)+" / "+time(duration),131,22,17,false,Color.WHITE);
            paint.setColor(0xff4b4c4d);
            c.drawRect(2,h-32,238,h-28,paint);
            if (ready) {
                paint.setColor(0xff52bedf);
                c.drawRect(2,h-32,2+236f*now/Math.max(duration,1),h-28,paint);
                font.draw(c,"Stop",2,h-4,20,true,Color.WHITE);
                String label=playing?"Pause":"Play";
                font.draw(c,label,120-font.width(label,24,true)/2,h-4,24,true,Color.WHITE);
            }
            font.draw(c,"Back",238-font.width("Back",20,true),h-4,20,true,Color.WHITE);
            if (playing) postInvalidateDelayed(200);
        }
    }
}
