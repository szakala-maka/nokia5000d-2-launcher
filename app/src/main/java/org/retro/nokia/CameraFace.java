package org.retro.nokia;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.view.View;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static org.retro.nokia.CameraActivity.Page;
import static org.retro.nokia.CameraSession.State.*;

/** Transparent keypad LCD over the camera's TextureView. */
final class CameraFace extends View {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private final CameraActivity a;
    private final NokiaFont font;
    private final Paint paint = new Paint();
    private final Bitmap popup, bar;
    private final int ink;
    private int h;

    CameraFace(CameraActivity a) {
        super(a);
        this.a = a;
        font = new NokiaFont(a);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        setFocusableInTouchMode(true);
        setDefaultFocusHighlightEnabled(false);
        String theme = a.getSharedPreferences("s40", 0).getString("theme", "Blue Impressions");
        String dir = "themes/" + theme + "/";
        popup = load(dir + "popup.png");
        bar = load(dir + "bar.png");
        ink = switch (theme) {
            case "Green Impressions", "Purple Impressions" -> Color.BLACK;
            case "Electro equalizer", "Tinted rhythm", "White impressions" -> Color.WHITE;
            default -> 0xffcecfce;
        };
    }

    private Bitmap load(String path) {
        try (InputStream input = a.getAssets().open(path)) {
            return BitmapFactory.decodeStream(input);
        } catch (IOException ignored) { return null; }
    }

    private void image(Canvas c, Bitmap b, int x, int y, int w, int height) {
        if (b != null) c.drawBitmap(b, null, new Rect(x, y, x + w, y + height), paint);
        else {
            paint.setColor(0xff53bdd6);
            c.drawRect(x, y, x + w, y + height, paint);
        }
    }

    private void text(Canvas c, String text, int x, int y, int max, int size, int color, Paint.Align align) {
        if (text.isEmpty()) return;
        while (size > 12 && font.width(text, size, false) > max) size--;
        int width = Math.round(font.width(text, size, false));
        if (align == Paint.Align.CENTER) x -= width / 2;
        if (align == Paint.Align.RIGHT) x -= width;
        font.draw(c, text, x, y, size, false, color);
    }

    private void center(Canvas c, String text, int y, int size, int color) {
        text(c, text, 120, y, 222, size, color, Paint.Align.CENTER);
    }

    private void keys(Canvas c, String left, String middle, String right) {
        paint.setColor(0xb0000000);
        c.drawRect(0, h - 26, 240, h, paint);
        text(c, left, 2, h - 4, 76, 20, Color.WHITE, Paint.Align.LEFT);
        text(c, middle, 120, h - 4, 92, 23, Color.WHITE, Paint.Align.CENTER);
        text(c, right, 238, h - 4, 70, 20, Color.WHITE, Paint.Align.RIGHT);
    }

    @Override protected void onDraw(Canvas c) {
        float scale = Math.min(getWidth() / 240f, getHeight() / 320f);
        if (scale <= 0) return;
        h = Math.round(getHeight() / scale);
        c.save();
        c.translate((getWidth() - 240 * scale) / 2, 0);
        c.scale(scale, scale);
        c.clipRect(0, 0, 240, h);
        if (a.state == STANDBY || a.state == OPENING) {
            paint.setShader(new LinearGradient(0, 0, 240, h, 0xff1a191e, 0xff383838, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, 240, h, paint);
            paint.setShader(null);
        }
        paint.setColor(0xa0000000);
        c.drawRect(0, 0, 240, 26, paint);
        String mode = a.video ? (a.sound ? "Video" : "Video  (Muted)") : "Standard photo";
        text(c, mode, 4, 20, 170, 20, Color.WHITE, Paint.Align.LEFT);
        text(c, LocalTime.now().format(CLOCK), 236, 19, 58, 17, Color.WHITE, Paint.Align.RIGHT);

        if (a.page != Page.FINDER && a.page != Page.ZOOM) menu(c);
        else finder(c);
        c.restore();
        if (isShown()) postInvalidateDelayed(a.state == RECORDING ? 250 : 1000);
    }

    private void finder(Canvas c) {
        boolean recording = a.state == RECORDING || a.state == PAUSED;
        if (a.state == STANDBY) {
            int y = h / 2 - 57;
            image(c, popup, 2, y, 236, 114);
            text(c, "Camera on standby", 10, y + 28, 220, 24, Color.BLACK, Paint.Align.LEFT);
            text(c, a.reason, 10, y + 56, 220, 20, Color.BLACK, Paint.Align.LEFT);
            text(c, "Options: System camera", 10, y + 91, 220, 18, Color.BLACK, Paint.Align.LEFT);
            keys(c, "Options", "Continue", "Back");
        } else if (a.state == OPENING || a.state == BUSY) {
            if (a.message.isEmpty()) banner(c, a.state == OPENING ? "Opening..." : "Please wait");
            keys(c, "", "", "Back");
        } else if (recording) {
            long seconds = a.duration() / 1000;
            paint.setColor(0xb0000000);
            c.drawRect(0, 26, 240, 54, paint);
            paint.setColor(a.state == PAUSED ? 0xffffcf33 : 0xffff3434);
            c.drawCircle(10, 40, 5, paint);
            String label = a.state == PAUSED ? "Paused" : "Recording";
            text(c, label, 22, 47, 124, 19, Color.WHITE, Paint.Align.LEFT);
            String time = String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
            text(c, time, 236, 47, 84, 20, Color.WHITE, Paint.Align.RIGHT);
            keys(c, "", a.state == PAUSED ? "Continue" : "Pause", "Stop");
        } else if (a.countdown > 0) {
            banner(c, String.valueOf(a.countdown));
            keys(c, "", "Cancel", "Back");
        } else if (a.page == Page.ZOOM) {
            banner(c, "Zoom  " + a.zoom + "/" + a.maxZoom);
            keys(c, "", "OK", "Back");
        } else {
            if (!a.video && a.timerSeconds() > 0)
                banner(c, "Self-timer  " + a.timerSeconds() + " seconds");
            keys(c, "Options", a.video ? "Record" : "Capture", "Back");
        }
        if (!a.message.isEmpty() && a.countdown == 0 && a.page != Page.ZOOM) banner(c, a.message);
    }

    private void banner(Canvas c, String label) {
        paint.setColor(0xe0000000);
        c.drawRect(0, h - 57, 240, h - 26, paint);
        center(c, label, h - 34, 21, Color.WHITE);
    }

    private void menu(Canvas c) {
        paint.setColor(0x88000000);
        c.drawRect(0, 0, 240, h, paint);
        int height = 34 * a.items.size() + 8;
        int top = h - 28 - height;
        image(c, popup, 0, top, 240, height);
        for (int i = 0; i < a.items.size(); i++) {
            int y = top + 4 + 34 * i;
            boolean selected = i == a.selected;
            if (selected) image(c, bar, 2, y, 236, 34);
            text(c, a.items.get(i).text, 6, y + 25, 226, 23,
                    selected && ink != Color.BLACK ? Color.WHITE : ink, Paint.Align.LEFT);
        }
        keys(c, "", "Select", "Back");
    }
}
