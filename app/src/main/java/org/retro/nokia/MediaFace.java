package org.retro.nokia;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Shared Series 40 music and radio artwork in 240-pixel LCD coordinates. */
final class MediaFace {
    static final int BLUE = 0xff00659c, CYAN = 0xff009ace;
    static final int UP = 1, RIGHT = 2, DOWN = 3, LEFT = 4;
    static final int FORWARD = 5, REWIND = 6, CENTRE = 7;

    private MediaFace() {}

    // The guest overstrikes the regular face without changing advances.
    static void detail(Ui ui, Canvas c, String text, int x, int baseline, int width, Paint.Align align) {
        for (int dx=0;dx<2;dx++)
            ui.lcd(c,text,MenuType.DETAIL,x+dx,baseline,width,0xffffffff,align);
    }

    static void draw(Ui ui, Canvas c, int h, boolean radio, boolean playing,
                     boolean muted, int volume, int pad) {
        // The meter is baked into the bottom of the 191-pixel screen bitmap.
        // On tall displays extend only the plain area above it.
        ui.art(c, "art/820.png", 0, 0, 240, 46);
        String screen = radio ? "art/813.png" : "art/810.png";
        ui.art(c, screen, 0, h - 274, 240, 191);
        if (h > 320) {
            c.save();
            c.clipRect(0, 46, 240, h - 132);
            c.drawColor(radio ? 0xff7b7d7b : 0xff525552);
            if (radio) {
                c.clipRect(0, 46, 240, 48);
                ui.art(c, screen, 0, 46, 240, 191);
            }
            c.restore();
        }
        ui.art(c, radio ? "art/815.png" : "art/812.png", 0, h - 84, 240, 84);
        ui.mediaStatus(c, BLUE);
        ui.lcd(c, radio ? "Radio" : "Music player", MenuType.TITLE, 2, 40, 166, BLUE, Paint.Align.LEFT);
        if (!(ui instanceof Home home && home.page()!=null && home.page().overlay)) {
            ui.lcd(c, "Options", MenuType.TITLE, 2, h - 3, 76, BLUE, Paint.Align.LEFT);
            ui.lcd(c, "Back", MenuType.TITLE, 238, h - 3, 76, BLUE, Paint.Align.RIGHT);
        }

        int meter = (radio ? 138 : 125) + Math.max(0, Math.min(10, volume));
        ui.art(c, "art/" + meter + ".png", 198, h - 83, 40, 51);
        ui.art(c, muted ? "art/123.png" : "art/124.png", 170, h - 59, 16, 18);
        int ring = switch (pad) {
            case FORWARD -> 931;
            case REWIND -> 932;
            default -> (radio ? 938 : 933) + (pad == CENTRE ? 0 : pad);
        };
        int centre = (playing ? 928 : 927) + (pad == CENTRE ? 2 : 0);
        ui.art(c, "art/" + ring + ".png", 82, h - 80, 76, 76);
        ui.art(c, "art/" + centre + ".png", 99, h - 63, 42, 42);
    }
}
