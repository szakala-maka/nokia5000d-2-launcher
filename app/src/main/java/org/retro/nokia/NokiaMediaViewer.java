package org.retro.nokia;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.media.ExifInterface;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static android.view.KeyEvent.*;

final class NokiaMediaViewer extends NokiaMediaPanel {
    private final List<Media.Entry> images;
    private int index;
    private volatile int request;
    private Bitmap bitmap;
    private boolean loading, zoom;
    private float dx, dy;

    NokiaMediaViewer(Media media, List<Media.Entry> images, int index) {
        super(media, "Image viewer");
        this.images = images;
        this.index = index;
    }

    void begin() { load(index); }

    private InputStream stream(Media.Entry image) throws IOException {
        if (image.asset() != null) return ui.activity().getAssets().open(image.asset());
        InputStream input = ui.activity().getContentResolver().openInputStream(image.uri);
        if (input == null) throw new IOException();
        return input;
    }

    private Bitmap decode(Media.Entry image) throws IOException {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        try (InputStream input = stream(image)) { BitmapFactory.decodeStream(input, null, opts); }
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null;
        opts.inJustDecodeBounds = false;
        opts.inSampleSize = 1;
        while (Math.max(opts.outWidth, opts.outHeight) / opts.inSampleSize > 1280)
            opts.inSampleSize *= 2;
        Bitmap raw;
        try (InputStream input = stream(image)) { raw = BitmapFactory.decodeStream(input, null, opts); }
        if (raw == null || image.asset() != null) return raw;
        try (InputStream input = stream(image)) {
            ExifInterface exif = new ExifInterface(input);
            Matrix m = new Matrix();
            switch (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                case ExifInterface.ORIENTATION_ROTATE_90: m.setRotate(90); break;
                case ExifInterface.ORIENTATION_ROTATE_180: m.setRotate(180); break;
                case ExifInterface.ORIENTATION_ROTATE_270: m.setRotate(270); break;
                case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: m.setScale(-1, 1); break;
                case ExifInterface.ORIENTATION_FLIP_VERTICAL: m.setScale(1, -1); break;
                case ExifInterface.ORIENTATION_TRANSPOSE: m.setScale(-1, 1); m.postRotate(-90); break;
                case ExifInterface.ORIENTATION_TRANSVERSE: m.setScale(-1, 1); m.postRotate(90); break;
                default: return raw;
            }
            return Bitmap.createBitmap(raw, 0, 0, raw.getWidth(), raw.getHeight(), m, true);
        } catch (IOException | RuntimeException ignored) {
            return raw;
        }
    }

    private void load(int next) {
        index = Math.floorMod(next, images.size());
        Media.Entry image = images.get(index);
        int token = ++request;
        bitmap = null;
        loading = true;
        zoom = false;
        ui.refresh();
        media.background(() -> {
            if (closed || token != request) return;
            Bitmap result = null;
            try { result = decode(image); } catch (IOException | RuntimeException ignored) { }
            Bitmap decoded = result;
            media.main.post(() -> {
                if (closed || token != request) return;
                bitmap = decoded;
                loading = false;
                ui.refresh();
            });
        });
    }

    public String[] keys() {
        return new String[]{bitmap == null ? "" : "Set as", bitmap == null ? "" : zoom ? "Fit" : "Zoom", "Back"};
    }

    boolean handle(int key) {
        switch (key) {
            case KEYCODE_SOFT_LEFT:
                if (bitmap != null) {
                    Media.Entry image = images.get(index);
                    ui.confirm("Set as wallpaper?", () -> ui.wallpaper(image.uri));
                }
                break;
            case KEYCODE_DPAD_CENTER:
                if (bitmap != null) {
                    zoom = !zoom;
                    dx = dy = 0;
                }
                break;
            case KEYCODE_DPAD_LEFT:
            case KEYCODE_DPAD_RIGHT:
                int step = key == KEYCODE_DPAD_LEFT ? -1 : 1;
                if (zoom) dx -= step * 36;
                else if (images.size() > 1) load(index + step);
                break;
            case KEYCODE_DPAD_UP:
            case KEYCODE_DPAD_DOWN:
                if (zoom) dy += key == KEYCODE_DPAD_UP ? 36 : -36;
                break;
            default: return false;
        }
        ui.refresh();
        return true;
    }

    public void tap(int x, int y) {
        if (zoom && (y < h / 4 || y > h * 3 / 4)) key(y < h / 2 ? KEYCODE_DPAD_UP : KEYCODE_DPAD_DOWN);
        else key(x < w / 4 ? KEYCODE_DPAD_LEFT : x > 3 * w / 4 ? KEYCODE_DPAD_RIGHT : KEYCODE_DPAD_CENTER);
    }

    void render(Canvas c) {
        int bottom = h - 40;
        box(c, 0, 0, w, bottom, 0xff081825);
        if (bitmap == null) {
            label(c, loading ? "Opening..." : "Cannot open image", bottom / 2, 15, false, WHITE);
        } else {
            float scale = Math.min((float) w / bitmap.getWidth(), (float) bottom / bitmap.getHeight());
            if (zoom) scale *= 2.5f;
            float bw = bitmap.getWidth() * scale, bh = bitmap.getHeight() * scale;
            float xLimit = Math.max(0, (bw - w) / 2), yLimit = Math.max(0, (bh - bottom) / 2);
            dx = Math.max(-xLimit, Math.min(xLimit, dx));
            dy = Math.max(-yLimit, Math.min(yLimit, dy));
            float x = (w - bw) / 2 + dx, y = (bottom - bh) / 2 + dy;
            c.save();
            c.clipRect(0, 0, w, bottom);
            c.drawBitmap(bitmap, null, new RectF(x, y, x + bw, y + bh), paint);
            c.restore();
        }
        label(c, images.get(index).title(), h - 23, 15, true, INK);
        String count = (index + 1) + " / " + images.size();
        label(c, zoom ? "Scroll to move" : images.size() > 1 ? "<   " + count + "   >" : count,
                h - 6, 13, false, BLUE);
    }

    void release() { bitmap = null; }
}
