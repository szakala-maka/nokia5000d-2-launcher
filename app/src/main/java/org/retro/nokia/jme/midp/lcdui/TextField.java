package org.retro.nokia.jme.midp.lcdui;
public final class TextField extends Item {
    final int max;
    public TextField(String label,String text,int max,int type){setLabel(label);setString(text);this.max=max;}
    public String getString(){return value;}
    public void setString(String s){value=s==null?"":s;}
    public void setInitialInputMode(String mode){}
    public int getCaretPosition(){return size();}
    public int size(){return value.length();}
    public void delete(int start,int length){value=value.substring(0,start)+value.substring(start+length);}
    void key(int key){
        if(key==-8&&!value.isEmpty())value=value.substring(0,value.length()-1);
        if(key>=32&&value.length()<max)value+=(char)key;
    }
}
