package org.retro.nokia;

import java.util.List;

public final class MessageChecks {
    public static void main(String[] args) {
        check("one two three",7,List.of("one two","three"));
        check("line\r\n\r\nend\n",4,List.of("line","","end",""));
        check("0123456789",3,List.of("012","345","678","9"));
        check("a\ud83d\ude03b",1,List.of("a","\ud83d\ude03","b"));
        check("",4,List.of(""));
        System.out.println("Message wrapping, blank lines, long words and surrogate pairs passed");
    }

    private static void check(String text,int width,List<String> expected) {
        var actual=MessageView.wrap(text,width,String::length);
        if (!actual.equals(expected)) throw new AssertionError(actual);
    }
}
