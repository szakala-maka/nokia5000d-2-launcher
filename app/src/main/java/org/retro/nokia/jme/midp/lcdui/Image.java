package org.retro.nokia.jme.midp.lcdui;
import android.graphics.*;
import java.io.*;
import org.retro.nokia.jme.JmeRuntime;
public final class Image {
    public final Bitmap bitmap;
    private final boolean mutable;
    public Image(Bitmap b, boolean m){if(b==null)throw new IllegalArgumentException("Invalid image");bitmap=b;bitmap.setDensity(Bitmap.DENSITY_NONE);mutable=m;}
    public static Image createImage(int w,int h){Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888); b.eraseColor(-1); return new Image(b,true);}
    public static Image createImage(String path)throws IOException{try(InputStream in=JmeRuntime.current.resource(path)){return createImage(in);}}
    public static Image createImage(InputStream in)throws IOException{Bitmap b=BitmapFactory.decodeStream(in);if(b==null)throw new IOException("Unsupported image");return new Image(b,false);}
    public static Image createImage(byte[] b,int o,int n){
        // City Bloxx assembles PNG chunks in memory. Some handset decoders
        // ignored stale CRCs after those edits, while Android's Skia refuses them.
        if ("bloxx".equals(JmeRuntime.current.app) && n>=20 && b[o]==(byte)137 &&
            b[o+1]=='P' && b[o+2]=='N' && b[o+3]=='G') {
            b=java.util.Arrays.copyOfRange(b,o,o+n);
            o=0;
            java.nio.ByteBuffer png=java.nio.ByteBuffer.wrap(b);
            java.util.zip.CRC32 crc=new java.util.zip.CRC32();
            for(int i=8;i<=n-12;) {
                int size=png.getInt(i);
                if(size<0 || size>n-i-12)break;
                crc.reset();
                crc.update(b,i+4,size+4);
                png.putInt(i+8+size,(int)crc.getValue());
                i+=size+12;
            }
        }
        return new Image(BitmapFactory.decodeByteArray(b,o,n),false);
    }
    public static Image createImage(Image src){return new Image(src.bitmap.copy(Bitmap.Config.ARGB_8888,false),false);}
    public static Image createRGBImage(int[] pixels,int w,int h,boolean alpha){
        if(!alpha){pixels=pixels.clone();for(int i=0;i<pixels.length;i++)pixels[i]|=0xff000000;}
        return new Image(Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888),false);
    }
    public int getWidth(){return bitmap.getWidth();} public int getHeight(){return bitmap.getHeight();}
    public boolean isMutable(){return mutable;}
    public Graphics getGraphics(){if(!mutable)throw new IllegalStateException("Immutable image");return new Graphics(bitmap);}
    public void getRGB(int[] a,int o,int scan,int x,int y,int w,int h){bitmap.getPixels(a,o,scan,x,y,w,h);}
}
