package org.retro.nokia;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

/** Call feedback on the 240-wide LCD. PhoneFace owns the bitmaps and softkeys. */
final class CallOverlay {
    private CallOverlay() {}

    static int level(int current,int min,int max) {
        if (max<=min || current<=min) return 0;
        if (current>=max) return 10;
        long range=(long)max-min;
        return (int)((10L*((long)current-min)+range/2)/range);
    }

    static void draw(Canvas c,MenuType type,Bitmap popup,Bitmap headset,Bitmap check,
                     int height,int bars,String message) {
        boolean volume=bars>=0;
        int h=volume?196:130, top=height-28-h;
        Paint paint=new Paint(0);
        paint.setFilterBitmap(false);
        c.drawColor(0x80000000);
        // The guest samples round(row * sourceHeight / h). Align the first
        // source and destination pixel centres before nearest-neighbour scaling.
        float y=top+.5f-.5f*h/popup.getHeight();
        c.drawBitmap(popup,null,new RectF(2,y,238,y+h),paint);

        // Blue Impressions uses LCD-quantized edges. The second half of the
        // indicator sheet carries translucent edges for other theme colours.
        boolean blue=popup.getPixel(8,0)==0xff4a96ae;
        if (volume) {
            if (headset!=null) c.drawBitmap(headset,null,new Rect(12,top+10,36,top+32),paint);
            else sprite(c,check,paint,54,0,21,22,12,top+10);
            if (blue) sprite(c,check,paint,0,46,76,16,37,top+14);
            else type.draw(c,"Volume",MenuType.ROW,38,top+30,190,Color.BLACK,Paint.Align.LEFT);

            int cell=Math.min(bars,10)+1;
            sprite(c,check,paint,cell%4*92,cell/4*124+(blue?0:372),92,124,74,top+50);
        } else {
            if (blue && "Unmuted".equals(message)) sprite(c,check,paint,0,62,89,16,12,top+12);
            else type.draw(c,message,MenuType.ROW,10,top+28,218,Color.BLACK,Paint.Align.LEFT);
            sprite(c,check,paint,0,0,54,46,174,top+42);
        }
    }

    private static void sprite(Canvas c,Bitmap sheet,Paint paint,int sx,int sy,int w,int h,int x,int y) {
        c.drawBitmap(sheet,new Rect(sx,sy,sx+w,sy+h),new Rect(x,y,x+w,y+h),paint);
    }
}
