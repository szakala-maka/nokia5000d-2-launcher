package org.retro.nokia.jme.midp.lcdui;
public final class List extends Form {
    public static final Command SELECT_COMMAND = new Command("Select",Command.ITEM,0);
    private Command select = SELECT_COMMAND;
    public void insert(int index, String text, Image image) {
        Item item = new Item();
        item.value = text;
        item.image = image;
        items.add(index, item);
        if (index <= selected && items.size() > 1) selected++;
    }
    public void setSelectedIndex(int index, boolean state) {
        if (state && index >= 0 && index < items.size()) selected = index;
    }
    @Override protected Command command(int key) {
        Command c = super.command(key);
        return key == -6 && c == null ? select : c;
    }
    public List(String title,int type){super(title);}
    public int append(String text,Image image){Item item=new Item();item.value=text;item.image=image;return append(item);}
    public int getSelectedIndex(){return items.isEmpty()?-1:selected;}
    public String getString(int index){return get(index).value;}
    public void setSelectCommand(Command command){select=command;}
    public void dispatchKey(int key,int action){
        if(key==-5&&action==0&&select!=null&&listener!=null)listener.commandAction(select,this);
        else super.dispatchKey(key,action);
    }
}
