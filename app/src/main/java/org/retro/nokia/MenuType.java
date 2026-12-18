package org.retro.nokia;

import android.content.Context;
import android.graphics.*;
import android.util.SparseArray;
import java.io.*;

/** Native LCD text using the hinted masks and metrics from the 03.50 font cache. */
final class MenuType {
    static final int GRID=0, TITLE=1, CENTRE=2, ROW=3, DETAIL=4, TIME=5, CLOCK=6;
    private static final int[] SIZES={16,20,24,24,20,16,26};

    private static final class Glyph {
        final Rect source;
        final int top,left,advance;

        Glyph(DataInputStream in) throws IOException {
            int x=in.readUnsignedShort(), y=in.readUnsignedShort();
            source=new Rect(x,y,x+in.readUnsignedByte(),y+in.readUnsignedByte());
            top=in.readUnsignedByte();
            left=in.readByte();
            advance=in.readUnsignedByte();
        }
    }

    private static final class Face extends SparseArray<Glyph> {
        Face(DataInputStream in) throws IOException {
            int count=in.readUnsignedShort();
            for (int i=0;i<count;i++) append(in.readChar(),new Glyph(in));
        }
    }

    private static final class Atlas {
        final Bitmap sheet;
        final Face[] faces=new Face[SIZES.length];

        Atlas(Context context) {
            try (InputStream image=context.getAssets().open("font/menu.png");
                 DataInputStream in=new DataInputStream(new BufferedInputStream(
                         context.getAssets().open("font/menu.bin")))) {
                sheet=BitmapFactory.decodeStream(image);
                if (sheet==null || in.readInt()!=0x4c434431) throw new IOException("Invalid LCD1 atlas");
                for (int i=0;i<faces.length;i++) faces[i]=new Face(in);
            } catch (IOException e) { throw new IllegalStateException(e); }
        }
    }

    private static Atlas shared;
    private static synchronized Atlas atlas(Context context) {
        if (shared==null) shared=new Atlas(context);
        return shared;
    }

    private final NokiaFont font;
    private final Atlas atlas;
    private final Rect dst=new Rect();
    private final Paint paint=new Paint();
    private int tint;

    MenuType(Home home) {
        this(home,home.font);
    }

    MenuType(Context context,NokiaFont font) {
        this.font=font;
        atlas=atlas(context);
        paint.setFilterBitmap(false);
    }

    int measure(String s,int face) {
        int width=0;
        Face glyphs=atlas.faces[face];
        for (int i=0;i<s.length();i++) {
            Glyph g=glyphs.get(s.charAt(i));
            if (g==null) return (int)Math.ceil(font.width(s,SIZES[face],false));
            width+=g.advance;
        }
        return width;
    }

    private static int origin(int anchor,int width,Paint.Align align) {
        if (align==Paint.Align.RIGHT) return anchor-width;
        return align==Paint.Align.CENTER?anchor-width/2:anchor;
    }

    void draw(Canvas c,String s,int face,int x,int baseline,int width,int color,Paint.Align align) {
        if (s==null || s.isEmpty() || width<=0) return;
        Face glyphs=atlas.faces[face];
        int n=0,used=0;
        for (;n<s.length();n++) {
            Glyph g=glyphs.get(s.charAt(n));
            if (g==null) {
                // Leave shaping, combining marks and surrogate pairs to Android.
                int size=SIZES[face];
                while (size>12 && font.width(s,size,false)>width) size--;
                int len=Math.round(font.width(s,size,false));
                int start=origin(x,width,align);
                c.save();
                c.clipRect(start,baseline-size*2,start+width,baseline+size);
                font.draw(c,s,origin(x,len,align),baseline,size,false,color);
                c.restore();
                return;
            }
            if (used+g.advance>width) break;
            used+=g.advance;
        }
        if (n<s.length()) {
            Glyph dot=glyphs.get('.');
            int dots=dot==null?0:dot.advance*3;
            if (dots>width) return;
            while (n>0 && used+dots>width) used-=glyphs.get(s.charAt(--n)).advance;
            s=s.substring(0,n)+(dots==0?"":"...");
            used+=dots;
            if (s.isEmpty()) return;
        }
        // Include the initial overhang before centring (Answer, Add, Activate).
        // Interior negative bearings still overlap the previous advance.
        int inset=Math.max(0,-glyphs.get(s.charAt(0)).left);
        x=origin(x,used+inset,align)+inset;
        if (color!=tint || paint.getColorFilter()==null) {
            paint.setColorFilter(new PorterDuffColorFilter(color,PorterDuff.Mode.SRC_IN));
            tint=color;
        }
        for (int i=0;i<s.length();i++) {
            Glyph g=glyphs.get(s.charAt(i));
            dst.set(g.source);
            dst.offsetTo(x+g.left,baseline-1-g.top);
            c.drawBitmap(atlas.sheet,g.source,dst,paint);
            x+=g.advance;
        }
    }
}
