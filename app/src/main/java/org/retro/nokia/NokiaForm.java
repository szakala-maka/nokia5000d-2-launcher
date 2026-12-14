package org.retro.nokia;

import android.graphics.Canvas;

/** RM-362 highlighted and inactive form fields, in LCD coordinates. */
abstract class NokiaForm extends OrgPanel {
    NokiaForm(Ui ui, String title) { super(ui,title); }

    private String theme() { return "themes/"+ui.prefs().getString("theme","Blue Impressions")+"/"; }

    int fieldColor(boolean selected) {
        return selected?WHITE:switch(theme()) {
                case "themes/Lights/" -> 0xff999999;
                case "themes/Neon Grid/" -> 0xff333333;
                case "themes/Equalizer/" -> 0xffcccccc;
                case "themes/Tinted rhythm/" -> WHITE;
                case "themes/Electro equalizer/", "themes/White impressions/" -> 0xff909090;
                default -> 0xff000000;
            };
    }

    void fieldBackground(Canvas c,int top,int height,boolean selected) {
        String focus=switch(theme()) {
            case "themes/Electro equalizer/","themes/White impressions/","themes/Tinted rhythm/" -> "selected.png";
            case "themes/Lights/" -> "popup.png";
            default -> "bar.png";
        };
        ui.art(c,theme()+(selected?focus:"form.png"),2,top,222,height);
    }

    void scrollbar(Canvas c,int index,int n) {
        int y=2+index*(h-4)/n, height=(h-4)/n;
        ui.art(c,"art/25.png",225,2,15,h-6);
        ui.art(c,"art/26.png",225,h-4,15,2);
        ui.art(c,"art/24.png",225,y,15,3);
        ui.art(c,"art/22.png",225,y+3,15,height-6);
        ui.art(c,"art/23.png",225,y+height-3,15,3);
    }
}
