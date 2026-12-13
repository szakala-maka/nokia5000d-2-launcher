package org.retro.nokia.jme.midp.lcdui;
import android.graphics.Bitmap;
import java.util.ArrayList;
public abstract class Displayable {
    protected String title="";
    protected final java.util.List<Command> commands=new ArrayList<>();
    protected CommandListener listener;
    public void addCommand(Command c){if(!commands.contains(c))commands.add(c);}
    public void removeCommand(Command c){commands.remove(c);}
    public void setCommandListener(CommandListener l){listener=l;}
    public void setTitle(String s){title=s;}
    public String getTitle(){return title;}
    public int getWidth(){return 240;}public int getHeight(){return 320;}
    public boolean isShown(){return org.retro.nokia.jme.JmeRuntime.current.display==this;}
    public abstract Bitmap render();
    public void dispatchKey(int key,int action){
        if(action!=0||listener==null)return;
        Command choice=command(key);
        if(choice!=null)listener.commandAction(choice,this);
    }
    protected Command command(int key){
        Command choice=null;
        for(Command c:commands){boolean back=c.getCommandType()==Command.BACK||c.getCommandType()==Command.CANCEL||c.getCommandType()==Command.EXIT;
            if((key==-7&&back)||(key==-6&&!back))if(choice==null||c.getPriority()<choice.getPriority())choice=c;}
        return choice;
    }
}
