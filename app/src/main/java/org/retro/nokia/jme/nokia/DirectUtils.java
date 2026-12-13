package org.retro.nokia.jme.nokia;

import org.retro.nokia.jme.midp.lcdui.Graphics;

public final class DirectUtils {
    public static DirectGraphics getDirectGraphics(Graphics g) {
        return (image, x, y, anchor, flags) -> {
            // Nokia FLIP_HORIZONTAL (0x2000) is used by City Bloxx.
            int transform = (flags & 0x2000) == 0 ? 0 : 2;
            if ((flags & 0x4000) != 0) transform |= 1;
            g.drawRegion(image, 0, 0, image.getWidth(), image.getHeight(), transform, x, y, anchor);
        };
    }
}
