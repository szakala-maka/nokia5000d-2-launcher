package org.retro.nokia.jme.midp.lcdui;

import android.graphics.Bitmap;
import java.util.ArrayList;

/** High-level MIDP screens use the same 240 by 320 framebuffer as Canvas. */
public class Form extends Displayable {
    final ArrayList<Item> items = new ArrayList<>();
    int selected;
    private int scroll, maxScroll;

    public Form(String title) { setTitle(title); }
    public int append(String s) { return append(new StringItem(null, s)); }
    public int append(Item item) { items.add(item); return items.size() - 1; }
    public int size() { return items.size(); }
    public void insert(int index, Item item) { items.add(index,item); }
    public void deleteAll() { items.clear(); selected = scroll = maxScroll = 0; }
    public Item get(int index) { return items.get(index); }

    private boolean interactive() {
        if (this instanceof List) return true;
        for (Item item : items) if (item instanceof TextField) return true;
        return false;
    }

    @Override public void dispatchKey(int key, int action) {
        if (action != 1 && !items.isEmpty()) {
            if (key == -1 || key == -2) {
                int step = key == -1 ? -1 : 1;
                if (interactive()) selected = Math.floorMod(selected + step, items.size());
                else scroll = Math.max(0, Math.min(maxScroll, scroll + 42 * step));
            } else get(selected).key(key);
        }
        super.dispatchKey(key == -5 ? -6 : key, action);
    }

    private int drawText(Graphics g, String text, int x, int y, boolean wrap) {
        int start = y;
        for (String line : text.split("\\n", -1)) {
            while (wrap && line.length() > 1 && g.getFont().stringWidth(line) > 232) {
                int end = 1;
                while (end < line.length() && g.getFont().substringWidth(line, 0, end + 1) <= 232) end++;
                int space = line.lastIndexOf(' ', end);
                if (space > 0) end = space;
                g.drawString(line.substring(0, end), x, y, 0);
                line = line.substring(end).trim();
                y += 21;
            }
            g.drawString(line, x, y, 0);
            y += 21;
        }
        return y - start;
    }

    @Override public Bitmap render() {
        Image image = Image.createImage(240, 320);
        Graphics g = image.getGraphics();
        g.setColor(0x263e57);
        g.fillRect(0, 0, 240, 26);
        g.setColor(0xffffff);
        g.drawString(title == null ? "" : title, 5, 3, 0);
        g.setClip(0, 27, 240, 266);
        boolean focus = interactive();
        int y = 28 - scroll;
        for (int i = Math.max(0, selected - 3); i < items.size(); i++) {
            Item item = get(i);
            int imageHeight = item.image == null ? 0 : item.image.getHeight();
            int h = Math.max(24, imageHeight);
            if (focus && i == selected) {
                g.setColor(0x245587);
                g.fillRect(0, y, 240, h);
                g.setColor(0xffffff);
            } else g.setColor(0);
            int x = 5;
            if (item.image != null) {
                g.drawImage(item.image, 2, y, 0);
                if (focus) x += item.image.getWidth();
                else y += imageHeight;
            }
            String text = item.text();
            if (i == selected && item instanceof TextField) text += "|";
            int textHeight = drawText(g, text, x, y + 2, !focus);
            y += focus ? h : textHeight + 3;
        }
        maxScroll = Math.max(0, y + scroll - 293);
        g.setClip(0, 0, 240, 320);
        g.setColor(0x263e57);
        g.fillRect(0, 294, 240, 26);
        g.setColor(0xffffff);
        for (int key = -6; key >= -7; key--) {
            Command command = command(key);
            if (command == null) continue;
            String label = command.getLabel();
            if (label == null || label.trim().isEmpty()) label = key == -6 ? "OK" : "Back";
            g.drawString(label, key == -6 ? 4 : 236, 297, key == -6 ? Graphics.LEFT : Graphics.RIGHT);
        }
        return image.bitmap;
    }
}
