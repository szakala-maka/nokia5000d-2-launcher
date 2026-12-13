package org.retro.nokia.jme.midp.lcdui;

public final class TextBox extends Form {
    private final TextField field;
    public TextBox(String title, String text, int max, int constraints) {
        super(title);
        field = new TextField("", text, max, constraints);
        append(field);
    }
    public String getString() { return field.getString(); }
}
