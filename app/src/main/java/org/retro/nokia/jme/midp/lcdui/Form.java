package org.retro.nokia.jme.midp.lcdui;

import android.content.Context;
import android.graphics.Bitmap;
import java.util.ArrayList;
import org.retro.nokia.SuiteFace;

import static org.retro.nokia.SuiteFace.*;

/** High-level MIDP screens use the same 240 by 320 framebuffer as Canvas. */
public class Form extends Displayable {
    private static volatile SuiteFace theme;
    private static final int LINE = 28, VIEWPORT = END - TOP;
    private static final int PAGE = (VIEWPORT / LINE - 1) * LINE;

    public static void loadTheme(Context context) {
        theme = new SuiteFace(context);
    }

    final ArrayList<Item> items = new ArrayList<>();
    int selected;
    private int first, scroll, maxScroll;

    public Form(String title) { setTitle(title); }
    public int append(String s) { return append(new StringItem(null, s)); }
    public int append(Item item) { items.add(item); return items.size() - 1; }
    public int size() { return items.size(); }
    public void insert(int index, Item item) { items.add(index,item); }
    public void deleteAll() { items.clear(); selected = first = scroll = maxScroll = 0; }
    public Item get(int index) { return items.get(index); }

    private boolean interactive() {
        if (this instanceof List) return true;
        for (Item item : items) if (item instanceof TextField) return true;
        return false;
    }

    private int rowHeight(int index) {
        Image icon = get(index).image;
        return icon == null ? ROW_HEIGHT : Math.max(ROW_HEIGHT, icon.getHeight());
    }

    private void drawRows(SuiteFace face, android.graphics.Canvas c) {
        first = Math.min(first, selected);
        int height = rowHeight(selected);
        for (int i = selected - 1; i >= first; i--) {
            height += rowHeight(i);
            if (height > VIEWPORT) {
                first = i + 1;
                break;
            }
        }
        int y = TOP;
        for (int i = first; i < size(); i++) {
            int h = rowHeight(i);
            if (i > first && y + h > END) break;
            Item item = get(i);
            String text = item.text();
            if (i == selected && item instanceof TextField) text += "|";
            face.row(c, y, h, item.image == null ? null : item.image.bitmap, text, i == selected);
            y += h;
        }
    }

    // StringItems can continue beside pictures or other StringItems. A wrapped
    // paragraph takes the rest of the line, including its final short line.
    private void drawBody(SuiteFace face, android.graphics.Canvas c) {
        int x = 1, y = TOP - scroll, height = LINE;
        for (Item item : items) {
            if (item.image != null) {
                Image icon = item.image;
                if (x > 1 && x + icon.getWidth() > 223) {
                    y += height;
                    x = 1;
                    height = LINE;
                }
                height = Math.max(height, icon.getHeight());
                c.drawBitmap(icon.bitmap, x, y, null);
                x += icon.getWidth();
            }
            String s = item.text();
            if (s.isEmpty()) continue;
            if (s.equals(" ")) {
                x += 2;
                continue;
            }
            boolean inline = x > 1;
            boolean wrapped = false;
            int start = 0;
            while (start < s.length()) {
                int end = start, space = -1;
                while (end < s.length() && s.charAt(end) != '\n') {
                    int next = s.offsetByCodePoints(end, 1);
                    if (x + face.textWidth(s.substring(start, next)) > 223) break;
                    if (s.charAt(end) == ' ') space = end;
                    end = next;
                }
                boolean newline = end < s.length() && s.charAt(end) == '\n';
                if (end < s.length() && !newline) {
                    wrapped = true;
                    if (space >= start) end = space;
                    else if (x > 1) end = start;
                    else if (end == start) end = s.offsetByCodePoints(start, 1);
                }
                String line = s.substring(start, end);
                if (y < END && y + height > TOP) face.text(c, line, x, y);
                if (end == s.length() && !wrapped) {
                    x += face.textWidth(line) + 2;
                    break;
                }
                y += height;
                height = LINE;
                x = 1;
                start = end;
                if (newline) start++;
                else while (start < s.length() && s.charAt(start) == ' ') start++;
            }
            if (x == 1 && !inline) y += 2;
        }
        maxScroll = Math.max(0, y + (x > 1 ? height : 0) + scroll - END);
    }

    @Override protected Command command(int key) {
        // The centre key activates the primary command unless a List overrides it.
        return key == -5 ? command(-6) : super.command(key);
    }

    @Override public void dispatchKey(int key, int action) {
        if (action != 1 && !items.isEmpty()) {
            if (key == -1 || key == -2) {
                int step = key == -1 ? -1 : 1;
                if (interactive()) selected = Math.floorMod(selected + step, items.size());
                else scroll = Math.max(0, Math.min(maxScroll, scroll + PAGE * step));
            } else get(selected).key(key);
        }
        super.dispatchKey(key, action);
    }

    private static String label(Command command, String fallback) {
        if (command == null) return "";
        String label = command.getLabel();
        return label == null || label.trim().isEmpty() ? fallback : label;
    }

    @Override public Bitmap render() {
        Image image = Image.createImage(240, 320);
        android.graphics.Canvas c = new android.graphics.Canvas(image.bitmap);
        SuiteFace face = theme;
        boolean rows = interactive() && !items.isEmpty();
        face.header(c, title, this instanceof List && rows ? selected + 1 : 0);
        c.save();
        c.clipRect(0, TOP, 224, END);
        if (rows) drawRows(face, c);
        else drawBody(face, c);
        c.restore();
        if (rows) face.scroll(c, selected, 1, size());
        else face.scroll(c, scroll, VIEWPORT, maxScroll + VIEWPORT);
        Command left = command(-6), center = command(-5);
        face.keys(c, left == center ? "" : label(left, "OK"), label(center, "OK"), label(command(-7), "Back"));
        return image.bitmap;
    }
}
