package org.retro.nokia.jme.midp.lcdui;

public final class StringItem extends Item {
    public StringItem(String label, String text) {
        setLabel(label);
        setText(text);
    }
    public void setText(String text) { value = text == null ? "" : text; }
    public String getText() { return value; }
}
