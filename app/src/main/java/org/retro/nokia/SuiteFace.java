package org.retro.nokia;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.BatteryManager;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.telephony.SignalStrength;
import android.telephony.TelephonyManager;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;

import static android.graphics.Paint.Align.*;

/** Native high-level MIDP display in the separate games process. */
public final class SuiteFace {
    // Measured on the RM-362 03.50 Java list, with one pixel above and below.
    public static final int TOP = 47, END = 293, ROW_HEIGHT = 34;
    private static final int WIDTH = 224;
    private final Context context;
    private final MenuType type;
    private final Paint paint = new Paint();
    private final Rect dst = new Rect();
    private final HashMap<String, Bitmap> images = new HashMap<>();
    private final String dir;
    private final int ink, clockInk, rowInk;
    private final DateTimeFormatter clock;
    private int charge, signal;
    private boolean bluetooth;
    private long refreshAt;

    public SuiteFace(Context context) {
        this.context = context.getApplicationContext();
        type = new MenuType(context, new NokiaFont(context));
        paint.setFilterBitmap(false);
        SharedPreferences prefs = context.getSharedPreferences("s40", Context.MODE_PRIVATE);
        String theme = prefs.getString("theme", "Blue Impressions");
        dir = "themes/" + theme + "/";
        ink = switch (theme) {
            case "Green Impressions", "Purple Impressions" -> Color.BLACK;
            case "Electro equalizer", "Tinted rhythm", "White impressions" -> Color.WHITE;
            default -> 0xffcecfce;
        };
        clockInk = theme.equals("Lights") || theme.equals("Neon Grid") ? Color.WHITE : ink;
        rowInk = theme.equals("White impressions") ? 0xfff1f0f0 : ink;
        clock = DateTimeFormatter.ofPattern("12 h".equals(prefs.getString("clock", "24 h"))
                ? "hh:mm" : "HH:mm", Locale.US);
    }

    private Bitmap load(String path) {
        try (InputStream stream = context.getAssets().open(path)) {
            return BitmapFactory.decodeStream(stream);
        } catch (IOException missing) { return null; }
    }

    private void image(Canvas c, String name, int x, int y, int w, int h) {
        Bitmap b = images.computeIfAbsent(name, this::load);
        if (b == null) return;
        dst.set(x, y, x + w, y + h);
        c.drawBitmap(b, null, dst, paint);
    }

    private void refreshStatus() {
        long now = SystemClock.elapsedRealtime();
        if (now < refreshAt) return;
        refreshAt = now + 30000;
        BatteryManager battery = context.getSystemService(BatteryManager.class);
        int percent = battery == null ? 0 : battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        charge = percent <= 0 ? 1 : Math.min(4, (percent + 24) / 25);
        try {
            bluetooth = Settings.Global.getInt(context.getContentResolver(), "bluetooth_on", 0) == 1;
        } catch (SecurityException unavailable) { bluetooth = false; }
        signal = 0;
        if (Build.VERSION.SDK_INT >= 28) try {
            TelephonyManager tm = context.getSystemService(TelephonyManager.class);
            SignalStrength strength = tm == null ? null : tm.getSignalStrength();
            if (strength != null) signal = Math.min(4, strength.getLevel());
        } catch (RuntimeException unavailable) { /* Devices without telephony. */ }
    }

    public void header(Canvas c, String title, int number) {
        image(c, dir + "list.png", 0, 0, 240, 320);
        refreshStatus();
        image(c, "art/antenna.png", 2, 0, 10, 22);
        for (int i = 0; i < signal; i++)
            image(c, "art/bar" + (i + 1) + ".png", 14 + i * 5, 0, 5, 22);
        image(c, "art/battery" + charge + ".png", 38, 0, 24, 22);
        if (bluetooth) image(c, "art/518.png", 64, 0, 22, 22);
        type.draw(c, LocalTime.now().format(clock), MenuType.TIME, 240, 17, 64, clockInk, RIGHT);
        type.draw(c, title, MenuType.TITLE, 2, 40, number > 0 ? 204 : 236, ink, LEFT);
        if (number > 0)
            type.draw(c, Integer.toString(number), MenuType.DETAIL, 239, 40, 32, ink, RIGHT);
    }

    public void row(Canvas c, int y, int height, Bitmap icon, String text, boolean selected) {
        if (selected) image(c, dir + "bar.png", 0, y, WIDTH, height);
        int x = 2;
        if (icon != null) {
            c.drawBitmap(icon, x, y + (height - icon.getHeight()) / 2, paint);
            x += icon.getWidth() + 4;
        }
        int color = selected ? (ink == Color.BLACK ? ink : Color.WHITE) : rowInk;
        type.draw(c, text, MenuType.ROW, x, y + height / 2 + 6, WIDTH - 2 - x, color, LEFT);
    }

    public int textWidth(String text) {
        return type.measure(text, MenuType.ROW);
    }

    public void text(Canvas c, String text, int x, int y) {
        type.draw(c, text, MenuType.ROW, x, y + 24, WIDTH - x, ink, LEFT);
    }

    public void scroll(Canvas c, int position, int visible, int total) {
        if (total <= visible) return;
        // The end caps extend into the one-pixel gutters and are clipped there.
        int span = END - TOP + 2;
        int thumb = Math.max(12, span * visible / total);
        int y = TOP - 1 + (span - thumb) * position / (total - visible);
        c.save();
        c.clipRect(225, TOP, 240, END);
        if (ink == Color.BLACK) {
            paint.setColor(0x89000000);
            c.drawRect(233, TOP, 235, END, paint);
            paint.setColor(Color.BLACK);
            c.drawRect(232, y, 236, y + thumb, paint);
        } else {
            image(c, "art/25.png", 225, TOP, 15, END - TOP - 2);
            image(c, "art/26.png", 225, END - 2, 15, 2);
            image(c, "art/24.png", 225, y, 15, 3);
            image(c, "art/22.png", 225, y + 3, 15, thumb - 6);
            image(c, "art/23.png", 225, y + thumb - 3, 15, 3);
        }
        c.restore();
    }

    public void keys(Canvas c, String left, String center, String right) {
        for (int i = 0; i < 3; i++)
            image(c, "art/" + (817 + i) + ".png", i * 80, 294, 80, 26);
        type.draw(c, left, MenuType.TITLE, 2, 317, 76, ink, LEFT);
        type.draw(c, center, MenuType.CENTRE, 120, 316, center.length() > 7 ? 112 : 76, ink, CENTER);
        type.draw(c, right, MenuType.TITLE, 238, 317, 76, ink, RIGHT);
    }
}
