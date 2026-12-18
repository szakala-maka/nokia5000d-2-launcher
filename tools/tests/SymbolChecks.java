package org.retro.nokia;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static android.view.KeyEvent.*;

/** Run with Ui, SmsSymbols and Android 36 android.jar on the JVM classpath. */
public final class SymbolChecks {
    private static void check(boolean ok,String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void expect(String path,String expected) {
        List<String> events=new ArrayList<>();
        Ui ui=(Ui)Proxy.newProxyInstance(Ui.class.getClassLoader(),new Class<?>[]{Ui.class},
                (proxy,method,args)->{
                    if (method.getName().equals("back")) events.add("back");
                    else check(method.getName().equals("repaint"),method.getName());
                    return null;
                });
        SmsSymbols panel=new SmsSymbols(ui,events::add);
        check(panel.overlay() && Arrays.equals(panel.keys(),new String[]{"","Use","Back"}),"overlay");
        for (char key:path.toCharArray()) {
            int code=switch (key) {
                case '*' -> KEYCODE_STAR;
                case 'L' -> KEYCODE_DPAD_LEFT;
                case 'R' -> KEYCODE_DPAD_RIGHT;
                case 'U' -> KEYCODE_DPAD_UP;
                case 'D' -> KEYCODE_DPAD_DOWN;
                case 'C' -> KEYCODE_DPAD_CENTER;
                case 'B' -> KEYCODE_BACK;
                case 'S' -> KEYCODE_SOFT_RIGHT;
                default -> KEYCODE_0+key-'0';
            };
            check(panel.key(code),path);
        }
        check(events.equals(expected==null?List.of("back"):List.of("back",expected)),
                path+" produced "+events+", expected "+expected);
    }

    public static void main(String[] args) {
        String[] rows={".,'?!\"-()","@/:_;+&%*","=<>£€$¥¤[","]{}\\~^`¡¿","§#| \n"};
        String[] faces=":-) :-D ;-) :-( :-P ;-( :-| :-/ :-O :-* :-x :-> B-) %-) :-@ ;->".split(" ");
        int i=0;
        for (String row:rows) for (char symbol:row.toCharArray())
            expect("R".repeat(i++)+"C",String.valueOf(symbol));
        for (i=0;i<faces.length;i++) {
            expect("*"+"6".repeat(i)+"5",faces[i]);
            check(SmsSymbols.face("x"+faces[i]+"z",1)==i,faces[i]);
            check(SmsSymbols.art(i).equals("sms/face"+i+".png"),"asset "+i);
        }
        for (String s:List.of("",":-",":-d",":-X",":)","A-)"))
            check(SmsSymbols.face(s,0)==-1,s);
        check(SmsSymbols.face(":-)",-1)==-1 && SmsSymbols.face(":-)",1)==-1,"offset");
        expect("B",null);
        expect("*6S",null);
        expect("RU5",";->");
        expect("45",";->");
        expect("*25","\n");
        expect("*LURDC","\n");
        expect("*L85",":-)");
        expect("*L6C",":-)");
        expect("L85",".");
        expect("LR5",".");
        expect("DDD6D5","#");
        expect("888885",":-)");
        expect("66*6*5",".");
        expect("*66825",";-)");
        System.out.println("SMS symbols, smileys, navigation and callbacks passed");
    }
}
