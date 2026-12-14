package org.retro.nokia;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.view.DisplayCutout;
import android.view.KeyEvent;
import android.view.TextureView;
import android.view.WindowManager;
import android.widget.FrameLayout;
import java.util.ArrayList;
import java.util.List;

import static android.Manifest.permission.*;
import static android.view.KeyEvent.*;
import static org.retro.nokia.CameraSession.State;
import static org.retro.nokia.CameraSession.State.*;

@SuppressWarnings("deprecation")
public final class CameraActivity extends Activity implements TextureView.SurfaceTextureListener {
    private static final int ACCESS = 1, AUDIO = 2;
    private static final String[] QUALITY = {"Basic", "Normal", "High"};
    private final HandlerThread thread = new HandlerThread("Camera");
    private Handler worker;
    private TextureView preview;
    private CameraFace face;
    private SharedPreferences prefs;
    private CameraSession session;
    private boolean resumed, pendingRecord, askingAudio, changing;
    private int timer, quality, optionsIndex;
    private long started, elapsed;
    private final Runnable clear = () -> { message = ""; face.invalidate(); };
    private final Runnable tick = this::count;
    private final Runnable openTimeout = this::openingTimedOut;

    enum Page { FINDER, OPTIONS, TIMER, SETTINGS, QUALITY, ZOOM }
    static final class Item {
        final String text;
        final Runnable action;
        Item(String text, Runnable action) { this.text = text; this.action = action; }
    }

    final List<Item> items = new ArrayList<>();
    Page page = Page.FINDER;
    private Page timerParent = Page.OPTIONS;
    State state = OPENING;
    String reason = "", message = "";
    boolean video, sound;
    int selected, countdown, zoom, maxZoom;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        video = saved == null ? getIntent().getBooleanExtra("video", false) : saved.getBoolean("video");
        prefs = getSharedPreferences("s40", MODE_PRIVATE);
        quality = prefs.getInt(qualityKey(), 1);
        sound = prefs.getBoolean("camera.sound", true);
        thread.start();
        worker = new Handler(thread.getLooper());
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        preview = new TextureView(this);
        preview.setOpaque(false);
        preview.setSurfaceTextureListener(this);
        face = new CameraFace(this);
        root.addView(preview);
        root.addView(face);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 28 && insets.getDisplayCutout() != null) {
                DisplayCutout d = insets.getDisplayCutout();
                v.setPadding(d.getSafeInsetLeft(), d.getSafeInsetTop(),
                        d.getSafeInsetRight(), d.getSafeInsetBottom());
            } else v.setPadding(0, 0, 0, 0);
            return insets;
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
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (saved == null && !allowed(CAMERA) && !prefs.getBoolean("camera.asked", false))
            requestCamera();
    }

    @Override public void onSaveInstanceState(Bundle out) {
        out.putBoolean("video", video);
        super.onSaveInstanceState(out);
    }

    @Override public void onResume() {
        super.onResume();
        resumed = true;
        open();
    }

    @Override public void onPause() {
        resumed = false;
        disconnect();
        super.onPause();
    }

    @Override public void onDestroy() {
        thread.quitSafely();
        super.onDestroy();
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) {
        if (state == OPENING) open();
    }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { fitPreview(); }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture s) { }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) {
        disconnect();
        // Keep the producer surface alive until recording and camera shutdown have completed.
        return isDestroyed() || !worker.post(s::release);
    }

    private boolean allowed(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestCamera() {
        prefs.edit().putBoolean("camera.asked", true).apply();
        requestPermissions(new String[]{CAMERA}, ACCESS);
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(code, permissions, grants);
        if (code == AUDIO && askingAudio) {
            askingAudio = false;
            if (grants.length == 0) return;
            sound = allowed(RECORD_AUDIO);
            pendingRecord = true;
        }
        open();
        if (pendingRecord && state == READY) record();
    }

    private void openingTimedOut() {
        if (!resumed || state != OPENING) return;
        disconnect();
        state = STANDBY;
        reason = "Preview unavailable";
    }

    private void open() {
        if (!resumed || isFinishing() || session != null) return;
        face.removeCallbacks(openTimeout);
        if (!allowed(CAMERA)) {
            pendingRecord = false;
            state = STANDBY;
            reason = "Camera access denied";
        } else {
            state = OPENING;
            face.postDelayed(openTimeout, 8000);
            if (!preview.isAvailable()) { face.invalidate(); return; }
            SurfaceTexture surface = preview.getSurfaceTexture();
            int display = getWindowManager().getDefaultDisplay().getRotation() * 90;
            CameraSession owner = new CameraSession(getApplicationContext(), worker, video,
                    (src, next, text) -> runOnUiThread(() -> changed(src, next, text)));
            session = owner;
            worker.post(() -> owner.open(surface, display));
        }
        face.invalidate();
    }

    private void disconnect() {
        CameraSession owner = session;
        session = null;
        if (owner != null) owner.close();
        face.removeCallbacks(tick);
        face.removeCallbacks(clear);
        face.removeCallbacks(openTimeout);
        countdown = zoom = maxZoom = 0;
        elapsed = 0;
        pendingRecord = changing = false;
        message = "";
        page = Page.FINDER;
        state = OPENING;
        face.invalidate();
    }

    private void changed(CameraSession owner, State next, String text) {
        if (owner != session) return;
        face.removeCallbacks(openTimeout);
        changing = false;
        state = next;
        if (next == STANDBY) {
            disconnect();
            reason = text;
            state = STANDBY;
        } else if (next == OPENING) {
            disconnect();
            open();
            note(text);
        } else if (next == READY) {
            maxZoom = owner.maxZoom;
            fitPreview();
            if (!text.isEmpty()) note(text);
            if (pendingRecord) record();
        } else if (next == RECORDING) started = SystemClock.elapsedRealtime();
        else if (next == PAUSED) elapsed += SystemClock.elapsedRealtime() - started;
        face.invalidate();
    }

    private void fitPreview() {
        if (session == null || session.width == 0) return;
        float w = preview.getWidth(), h = preview.getHeight();
        if (w == 0 || h == 0) return;
        float fit = CameraGeometry.fit(w, h, session.width, session.height);
        Matrix matrix = new Matrix();
        matrix.setScale(fit * session.width / w, fit * session.height / h, w / 2, h / 2);
        preview.setTransform(matrix);
    }

    private void note(String text) {
        message = text;
        face.removeCallbacks(clear);
        face.postDelayed(clear, 2000);
        face.invalidate();
    }

    private void systemCamera() {
        disconnect();
        boolean movie = video;
        // Transfer camera ownership before launching a different application.
        worker.post(() -> runOnUiThread(() -> {
            if (!resumed || isFinishing() || isDestroyed()) return;
            try {
                startActivity(new Intent(movie ? MediaStore.INTENT_ACTION_VIDEO_CAMERA
                        : MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
            } catch (RuntimeException error) {
                open();
                note("System camera unavailable");
            }
        }));
    }

    private void capture() {
        if (state != READY) return;
        if (video) {
            if (sound && !allowed(RECORD_AUDIO)) {
                askingAudio = true;
                requestPermissions(new String[]{RECORD_AUDIO}, AUDIO);
            } else record();
        } else if (timer != 0) {
            countdown = timer;
            face.postDelayed(tick, 1000);
        } else photo();
    }

    private void count() {
        if (!resumed || countdown == 0 || state != READY) return;
        if (--countdown == 0) photo();
        else face.postDelayed(tick, 1000);
        face.invalidate();
    }

    private void photo() {
        CameraSession owner = session;
        int q = quality;
        state = BUSY;
        worker.post(() -> owner.photo(q));
    }

    private void record() {
        pendingRecord = false;
        state = BUSY;
        CameraSession owner = session;
        int q = quality;
        boolean audio = sound && allowed(RECORD_AUDIO);
        sound = audio;
        worker.post(() -> owner.record(audio, q));
    }

    int timerSeconds() { return timer; }

    long duration() {
        return elapsed + (state == RECORDING ? SystemClock.elapsedRealtime() - started : 0);
    }

    private String qualityKey() { return video ? "camera.videoQuality" : "camera.imageQuality"; }

    private void switchMode() {
        disconnect();
        video = !video;
        quality = prefs.getInt(qualityKey(), 1);
        open();
    }

    private void zoomBy(int step) {
        if (maxZoom == 0) { note("Zoom unavailable"); return; }
        zoom = Math.max(0, Math.min(maxZoom, zoom + step));
        CameraSession owner = session;
        int level = zoom;
        worker.post(() -> owner.zoom(level));
        note("Zoom  " + zoom + "/" + maxZoom);
    }

    private void item(String text, Runnable action) { items.add(new Item(text, action)); }

    private void menu(Page next) {
        if (page == Page.OPTIONS) optionsIndex = selected;
        if (next == Page.TIMER) timerParent = page;
        page = next;
        selected = 0;
        items.clear();
        switch (next) {
            case OPTIONS -> {
                if (state == STANDBY) item("System camera", this::systemCamera);
                item(video ? "Still image" : "Video", this::switchMode);
                if (video) item(sound ? "Mute" : "Unmute", this::toggleSound);
                else item(timer == 0 ? "Self-timer" : "Self-timer off", () -> {
                    if (timer == 0) menu(Page.TIMER);
                    else { timer = 0; menu(Page.FINDER); }
                });
                if (maxZoom > 0) item("Zoom", () -> menu(Page.ZOOM));
                item("Settings", () -> menu(Page.SETTINGS));
                if (state != STANDBY) item("System camera", this::systemCamera);
                selected = Math.min(optionsIndex, items.size() - 1);
            }
            case TIMER -> {
                for (int seconds : new int[]{3, 5, 10})
                    item(seconds + " seconds", () -> { timer = seconds; menu(Page.FINDER); });
            }
            case SETTINGS -> {
                item(video ? "Video clip quality" : "Image quality", () -> menu(Page.QUALITY));
                if (video) item(sound ? "Mute" : "Unmute", this::toggleSound);
                else item("Self-timer", () -> menu(Page.TIMER));
            }
            case QUALITY -> {
                for (int i = 0; i < QUALITY.length; i++) {
                    int value = i;
                    item(QUALITY[i], () -> {
                        quality = value;
                        prefs.edit().putInt(qualityKey(), value).apply();
                        menu(Page.SETTINGS);
                    });
                }
                selected = quality;
            }
            default -> { }
        }
        face.invalidate();
    }

    private void toggleSound() {
        sound = !sound;
        prefs.edit().putBoolean("camera.sound", sound).apply();
        menu(Page.FINDER);
        note(sound ? "Sound on" : "Muted");
    }

    @Override public void onBackPressed() { key(KEYCODE_SOFT_RIGHT); }

    @Override public boolean onKeyDown(int code, KeyEvent event) {
        int k = switch (code) {
            case KEYCODE_F1, KEYCODE_MENU -> KEYCODE_SOFT_LEFT;
            case KEYCODE_F2, KEYCODE_BACK, KEYCODE_ESCAPE -> KEYCODE_SOFT_RIGHT;
            case KEYCODE_ENTER, KEYCODE_NUMPAD_ENTER, KEYCODE_5, KEYCODE_NUMPAD_5, KEYCODE_CAMERA -> KEYCODE_DPAD_CENTER;
            default -> code;
        };
        if (k != KEYCODE_SOFT_LEFT && k != KEYCODE_SOFT_RIGHT && k != KEYCODE_DPAD_CENTER
                && !(k >= KEYCODE_DPAD_UP && k <= KEYCODE_DPAD_RIGHT)) return super.onKeyDown(code, event);
        if (event.getRepeatCount() == 0 || k == KEYCODE_DPAD_UP || k == KEYCODE_DPAD_DOWN) key(k);
        return true;
    }

    private void key(int key) {
        boolean back = key == KEYCODE_SOFT_RIGHT;
        boolean ok = key == KEYCODE_DPAD_CENTER;
        boolean left = key == KEYCODE_SOFT_LEFT;
        int step = key == KEYCODE_DPAD_UP ? 1 : key == KEYCODE_DPAD_DOWN ? -1 : 0;
        if (page == Page.ZOOM) {
            if (back || ok) menu(Page.FINDER);
            else if (step != 0) zoomBy(step);
        } else if (page != Page.FINDER) {
            if (back) menu(switch (page) {
                case OPTIONS -> Page.FINDER;
                case QUALITY -> Page.SETTINGS;
                case TIMER -> timerParent;
                default -> Page.OPTIONS;
            });
            else if (step != 0) selected = Math.floorMod(selected - step, items.size());
            else if (ok) items.get(selected).action.run();
        } else if (countdown > 0) {
            if (back || ok) { face.removeCallbacks(tick); countdown = 0; }
        } else if (state == RECORDING || state == PAUSED) {
            if (back || left) {
                state = BUSY;
                worker.post(session::stop);
            } else if (ok && !changing) {
                changing = true;
                worker.post(session::pauseOrResume);
            }
        } else if (back) finish();
        else if (state == READY || state == STANDBY) {
            if (left) { optionsIndex = 0; menu(Page.OPTIONS); }
            else if (key == KEYCODE_DPAD_LEFT || key == KEYCODE_DPAD_RIGHT) switchMode();
            else if (ok && state == STANDBY) {
                if (!allowed(CAMERA)) requestCamera();
                else open();
            } else if (ok) capture();
            else if (step != 0 && state == READY) zoomBy(step);
        }
        face.invalidate();
    }
}
