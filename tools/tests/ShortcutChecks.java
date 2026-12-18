package org.retro.nokia;

import java.util.HashSet;
import java.util.List;
import static android.view.KeyEvent.*;

public final class ShortcutChecks {
    public static void main(String[] args) {
        List<String> soft=StandbyKeys.choices(false),dir=StandbyKeys.choices(true);
        if (soft.size()!=52 || dir.size()!=52 || new HashSet<>(dir).size()!=52 ||
                !soft.get(21).equals("Go to") || soft.contains("(empty)") ||
                !dir.get(0).equals("(empty)") || dir.contains("Go to") ||
                !dir.get(3).equals("Application list") || !dir.get(14).equals("Camera"))
            throw new AssertionError("RM-362 shortcut order");
        int[] codes={KEYCODE_SOFT_LEFT,KEYCODE_BACK,KEYCODE_DPAD_UP,KEYCODE_DPAD_DOWN,
                KEYCODE_DPAD_LEFT,KEYCODE_DPAD_RIGHT};
        for (int i=0;i<codes.length;i++)
            if (StandbyKeys.slot(codes[i])!=i) throw new AssertionError("Key "+i);
        if (StandbyKeys.slot(KEYCODE_SOFT_RIGHT)!=1 || StandbyKeys.slot(KEYCODE_DPAD_CENTER)!=-1)
            throw new AssertionError("Fixed keys");
        System.out.println("Firmware shortcut lists and key assignment checks passed");
    }
}
