package org.retro.nokia.jme.midp.lcdui;
public class Item {
    String label="",value="";
    Image image;
    private Command command;
    public void setDefaultCommand(Command c){command=c;}
    public void removeCommand(Command c){if(c==command)command=null;}
    public void setLabel(String s){label=s==null?"":s;}
    public void setLayout(int layout){}
    String text(){return label+value;}
    void key(int key){}
}
