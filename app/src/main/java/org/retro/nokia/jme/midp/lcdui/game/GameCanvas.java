package org.retro.nokia.jme.midp.lcdui.game;
import org.retro.nokia.jme.midp.lcdui.*;
import org.retro.nokia.jme.JmeRuntime;
public class GameCanvas extends Canvas {
    public static final int UP_PRESSED=2,DOWN_PRESSED=64,LEFT_PRESSED=4,RIGHT_PRESSED=32,FIRE_PRESSED=256,GAME_A_PRESSED=512,GAME_B_PRESSED=1024,GAME_C_PRESSED=2048,GAME_D_PRESSED=4096;
    protected GameCanvas(boolean suppress){}
    protected Graphics getGraphics(){return screen.getGraphics();}
    protected void paint(Graphics g){}
    public int getKeyStates(){return keyStates;}
    public void flushGraphics(){if(isShown())JmeRuntime.current.host.frame(screen.bitmap);}
    public void flushGraphics(int x,int y,int w,int h){flushGraphics();}
}
