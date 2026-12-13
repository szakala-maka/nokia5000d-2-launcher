package org.retro.nokia.jme.midp.lcdui;
import android.graphics.Bitmap;
import org.retro.nokia.jme.JmeRuntime;
public abstract class Canvas extends Displayable {
    public static final int UP=1,LEFT=2,RIGHT=5,DOWN=6,FIRE=8,GAME_A=9,GAME_B=10,GAME_C=11,GAME_D=12;
    public static final int KEY_NUM0=48,KEY_NUM1=49,KEY_NUM2=50,KEY_NUM3=51,KEY_NUM4=52,KEY_NUM5=53,KEY_NUM6=54,KEY_NUM7=55,KEY_NUM8=56,KEY_NUM9=57,KEY_STAR=42,KEY_POUND=35;
    protected final Image screen=Image.createImage(240,320);
    protected volatile int keyStates;
    private int directionStates, digitStates;
    protected Canvas(){}
    protected abstract void paint(Graphics g);
    protected void keyPressed(int key){}protected void keyReleased(int key){}protected void keyRepeated(int key){}
    protected void showNotify(){}protected void hideNotify(){}protected void sizeChanged(int w,int h){}
    public void shown(){showNotify();sizeChanged(240,320);}public void hidden(){hideNotify();}
    public void setFullScreenMode(boolean value){}
    public boolean hasPointerEvents(){return false;}public boolean hasPointerMotionEvents(){return false;}public boolean hasRepeatEvents(){return true;}public boolean isDoubleBuffered(){return true;}
    public int getGameAction(int key){switch(key){case -1:case 50:return UP;case -2:case 56:return DOWN;case -3:case 52:return LEFT;case -4:case 54:return RIGHT;case -5:case 53:return FIRE;case 49:return GAME_A;case 51:return GAME_B;case 55:return GAME_C;case 57:return GAME_D;default:return 0;}}
    public int getKeyCode(int action){switch(action){case UP:return -1;case DOWN:return -2;case LEFT:return -3;case RIGHT:return -4;case FIRE:return -5;default:throw new IllegalArgumentException("game action");}}
    public String getKeyName(int key){if(key>0)return String.valueOf((char)key);return new String[]{"","UP","DOWN","LEFT","RIGHT","FIRE","SOFT1","SOFT2","CLEAR"}[-key];}
    public void repaint(){if(isShown())JmeRuntime.current.repaint();}
    public void repaint(int x,int y,int w,int h){repaint();}public void serviceRepaints(){ /* repaint() already completed synchronously. */ }
    @Override public Bitmap render(){synchronized(screen){paint(screen.getGraphics());return screen.bitmap;}}
    @Override public void dispatchKey(int key,int action){
        // A direction and its numeric shortcut may be held independently.
        int game=getGameAction(key);
        if(game!=0 && action!=2){
            int bit=1<<game;
            if(key<0) directionStates=action==1 ? directionStates&~bit : directionStates|bit;
            else digitStates=action==1 ? digitStates&~bit : digitStates|bit;
            keyStates=directionStates|digitStates;
        }
        if(action==0)keyPressed(key);else if(action==1)keyReleased(key);else keyRepeated(key);
        super.dispatchKey(key,action);
    }
}
