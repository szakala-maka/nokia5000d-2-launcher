package org.retro.nokia.jme.midp.lcdui;
public final class ImageItem extends Item {
    public ImageItem(String label,Image image,int layout,String alt){
        setLabel(label);this.image=image;if(image==null)value=alt;
    }
}
