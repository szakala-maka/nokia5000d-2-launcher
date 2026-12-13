package org.retro.nokia.jme.midp.lcdui;
import android.graphics.Paint;
import android.graphics.Typeface;
public final class Font {
    public static final int FACE_SYSTEM=0,FACE_MONOSPACE=32,FACE_PROPORTIONAL=64;
    public static final int STYLE_PLAIN=0,STYLE_BOLD=1,STYLE_ITALIC=2,STYLE_UNDERLINED=4;
    public static final int SIZE_SMALL=8,SIZE_MEDIUM=0,SIZE_LARGE=16;
    final Paint paint=new Paint();
    private Font(int face,int style,int size){
        int type;
        switch(style&3){
            case STYLE_BOLD:type=Typeface.BOLD;break;
            case STYLE_ITALIC:type=Typeface.ITALIC;break;
            case STYLE_BOLD|STYLE_ITALIC:type=Typeface.BOLD_ITALIC;break;
            default:type=Typeface.NORMAL;
        }
        paint.setTypeface(Typeface.create(face==32?"monospace":"sans-serif",type));
        paint.setTextSize(size==8?12:size==16?20:16); paint.setAntiAlias(false);
        paint.setUnderlineText((style&4)!=0);
    }
    public static Font getFont(int face,int style,int size){return new Font(face,style,size);}
    public static Font getDefaultFont(){return getFont(0,0,0);}
    public int getHeight(){return (int)Math.ceil(paint.descent()-paint.ascent());}
    public int getBaselinePosition(){return (int)Math.ceil(-paint.ascent());}
    public int charWidth(char ch){return stringWidth(String.valueOf(ch));}
    public int stringWidth(String s){return Math.round(paint.measureText(s));}
    public int substringWidth(String s,int offset,int len){return stringWidth(s.substring(offset,offset+len));}
    public int charsWidth(char[] c,int o,int n){return stringWidth(new String(c,o,n));}
}
