package org.retro.nokia;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/** Single-line text in logical canvas pixels. Use on the drawing thread. */
public final class NokiaFont {
    private final Typeface regular;
    private final Typeface title;
    private final Typeface digi;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public NokiaFont(Context ctx) {
        regular = Typeface.createFromAsset(ctx.getAssets(), "font/RGLR.ttf");
        title = Typeface.createFromAsset(ctx.getAssets(), "font/STSB.ttf");
        digi = Typeface.createFromAsset(ctx.getAssets(), "font/DIGI.ttf");
        paint.setHinting(Paint.HINTING_ON);
    }

    private Paint at(Typeface face, int size) {
        paint.setTypeface(face);
        paint.setTextSize(size);
        return paint;
    }

    public float width(String s, int size, boolean bold) {
        return at(bold ? title : regular, size).measureText(s);
    }

    public void draw(Canvas c, String s, float x, float baseline, int size, boolean bold, int color) {
        paint.setColor(color);
        c.drawText(s, x, baseline, at(bold ? title : regular, size));
    }

    /** Nokia Digi covers time digits and punctuation, with limited letter support. */
    public float clockWidth(String s, int size) {
        return at(digi, size).measureText(s);
    }

    public void drawClock(Canvas c, String s, float x, float baseline, int size, int color) {
        paint.setColor(color);
        c.drawText(s, x, baseline, at(digi, size));
    }
}
