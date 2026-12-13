package org.retro.nokia.jme.midp.lcdui;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.graphics.Typeface;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;

/** High-level MIDP screens use the same 240 by 320 framebuffer as Canvas. */
public class Form extends Displayable {
    // Only the high-level widgets use launcher art. Game canvases retain MIDP metrics.
    private static Bitmap background, highlight;
    private static final Font body = Font.getDefaultFont();
    private static final Font caption = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM);

    public static void loadTheme(AssetManager assets) {
        try (InputStream list = assets.open("themes/Blue Impressions/list.png");
             InputStream bar = assets.open("themes/Blue Impressions/bar.png")) {
            background = BitmapFactory.decodeStream(list);
            highlight = BitmapFactory.decodeStream(bar);
            body.paint.setTypeface(Typeface.createFromAsset(assets, "font/RGLR.ttf"));
            caption.paint.setTypeface(Typeface.createFromAsset(assets, "font/STSB.ttf"));
            body.paint.setTextSize(17);
            caption.paint.setTextSize(17);
        } catch (IOException | RuntimeException e) {
            android.util.Log.w("NokiaJme", "Form theme unavailable", e);
        }
    }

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

    private int rowHeight(int index) {
        Image icon = get(index).image;
        return icon == null ? 32 : Math.max(32, icon.getHeight());
    }

    private int firstVisibleRow() {
        int first = Math.max(0, Math.min(selected - 3, items.size() - 8));
        int height = 0;
        for (int i = first; i <= selected; i++) height += rowHeight(i);
        while (first < selected && height > 293 - 30) height -= rowHeight(first++);
        return first;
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
            while (wrap && line.length() > 1 && g.getFont().stringWidth(line) > 222) {
                int end = 1;
                while (end < line.length() && g.getFont().substringWidth(line, 0, end + 1) <= 222) end++;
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
        if (background != null) g.canvas.drawBitmap(background, null, new Rect(0, 0, 240, 320), null);
        else g.canvas.drawColor(0xff19202c);
        g.setFont(caption);
        g.setColor(0xffffff);
        g.drawString(title == null ? "" : title, 5, 21, Graphics.BASELINE);
        g.setColor(0x6695b0);
        g.fillRect(0, 26, 240, 1);
        g.setClip(0, 28, 240, 265);
        g.setFont(body);
        boolean focus = interactive();
        int y = 30 - scroll;
        int first = focus && !items.isEmpty() ? firstVisibleRow() : 0;
        for (int i = first; i < items.size(); i++) {
            if (focus && y >= 293) break;
            Item item = get(i);
            int imageHeight = item.image == null ? 0 : item.image.getHeight();
            int h = rowHeight(i);
            if (focus && i == selected) {
                if (highlight != null) g.canvas.drawBitmap(highlight, null, new Rect(4, y, 236, y + h), null);
                else {
                    g.setColor(0x126489);
                    g.fillRect(4, y, 232, h);
                }
                g.setColor(0xffffff);
            } else g.setColor(0xe6f0ff);
            int x = 9;
            if (item.image != null) {
                g.drawImage(item.image, x, focus ? y + (h - imageHeight) / 2 : y, 0);
                if (focus) x += item.image.getWidth() + 4;
                else y += imageHeight;
            }
            String text = item.text();
            if (i == selected && item instanceof TextField) text += "|";
            int textHeight = drawText(g, text, x, y + (focus ? (h - body.getHeight()) / 2 : 2), !focus);
            y += focus ? h : textHeight + 3;
        }
        maxScroll = Math.max(0, y + scroll - 293);
        g.setClip(0, 0, 240, 320);
        g.setARGBColor(0x4d000000);
        g.fillRect(0, 294, 240, 26);
        g.setFont(caption);
        g.setColor(0xffffff);
        for (int key = -6; key >= -7; key--) {
            Command command = command(key);
            if (command == null) continue;
            String label = command.getLabel();
            if (label == null || label.trim().isEmpty()) label = key == -6 ? "OK" : "Back";
            int anchor = key == -6 ? Graphics.LEFT : Graphics.RIGHT;
            g.drawString(label, key == -6 ? 4 : 236, 315, anchor | Graphics.BASELINE);
        }
        return image.bitmap;
    }
}
