package org.retro.nokia;

import android.graphics.*;
import java.io.*;

/** Hinted glyphs at LCD resolution. Dynamic strings use the same baseline. */
final class MenuType {
    static final int GRID=0, TITLE=1, CENTRE=2, ROW=3, DETAIL=4, TIME=5, CLOCK=6;
    private static final int[] SIZES={16,20,24,24,20,16,26};
    private final NokiaFont font;
    private final Bitmap glyphs;
    private final int[][] advances=new int[7][95];
    private final Rect src=new Rect(),dst=new Rect();
    private final Paint paint=new Paint();
    private int tint;

    MenuType(Home home) {
        this(home,home.font);
    }

    MenuType(android.content.Context context,NokiaFont font) {
        this.font=font;
        paint.setFilterBitmap(false);
        try (InputStream stream=context.getAssets().open("font/menu.png")) {
            glyphs=BitmapFactory.decodeStream(stream);
        } catch (IOException e) { throw new IllegalStateException(e); }
        for (int face=0;face<advances.length;face++)
            for (int i=0;i<95;i++) advances[face][i]=Color.alpha(glyphs.getPixel(i,face*193+192));
    }

    int measure(String s,int face) {
        int width=0;
        for (int i=0;i<s.length();i++) {
            int index=s.charAt(i)-32;
            if (index<0 || index>=95) return (int)Math.ceil(font.width(s,SIZES[face],false));
            width+=advances[face][index];
        }
        return width;
    }

    void draw(Canvas c,String s,int face,int x,int baseline,int width,int color,Paint.Align align) {
        if (s==null || s.isEmpty()) return;
        int n=0,used=0;
        for (;n<s.length();n++) {
            int index=s.charAt(n)-32;
            if (index<0 || index>=95) {
                int size=SIZES[face];
                while (size>12 && font.width(s,size,false)>width) size--;
                int len=Math.round(font.width(s,size,false));
                if (align==Paint.Align.RIGHT) x-=len;
                if (align==Paint.Align.CENTER) x-=len/2;
                font.draw(c,s,x,baseline,size,false,color);
                return;
            }
            if (used+advances[face][index]>width) break;
            used+=advances[face][index];
        }
        if (n<s.length()) {
            int dots=advances[face]['.'-32]*3;
            while (n>0 && used+dots>width) used-=advances[face][s.charAt(--n)-32];
            s=s.substring(0,n)+"...";
            used+=dots;
        }
        if (align==Paint.Align.RIGHT) x-=used;
        if (align==Paint.Align.CENTER) x-=used/2;
        if (color!=tint) {
            paint.setColorFilter(new PorterDuffColorFilter(color,PorterDuff.Mode.SRC_IN));
            tint=color;
        }
        for (int i=0;i<s.length();i++) {
            int id=s.charAt(i)-32, left=id%16*32, top=face*193+id/16*32;
            src.set(left,top,left+32,top+32);
            dst.set(x-3,baseline-24,x+29,baseline+8);
            c.drawBitmap(glyphs,src,dst,paint);
            x+=advances[face][id];
        }
    }
}
