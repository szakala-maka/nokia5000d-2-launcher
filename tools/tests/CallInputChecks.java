package org.retro.nokia;

import java.util.ArrayDeque;

public final class CallInputChecks {
    static void check(boolean value) {
        if (!value) throw new AssertionError();
    }
    static final class Modem implements ToneSequence.Output {
        boolean ready=true;
        final ArrayDeque<Runnable> ticks=new ArrayDeque<>();
        String events="";
        public boolean ready() { return ready; }
        public void play(char symbol) { events+=symbol; }
        public void stop() { events+="-"; }
        public void finished() { events+="."; }
        public void after(int delay,Runnable action) {
            check(delay==(events.endsWith("-")?100:150));
            ticks.add(action);
        }
        void drain() { while (!ticks.isEmpty()) ticks.remove().run(); }
    }
    public static void main(String[] args) {
        CallInput input=new CallInput();
        check(input.keys(true)[1].equals("Search"));
        input.insert('*',false,0);
        input.insert('*',false,500);
        check(input.text().equals("+"));
        input.reset();
        input.insert('*',true,1);
        input.insert('*',true,2);
        check(input.text().equals("**"));
        input.setTones("567");
        check(input.keys(false)[1].equals("Save") && input.keys(true)[1].equals("DTMF"));
        input.move(-2);
        check(input.slice(3).equals("67"));
        input.cut(3);
        check(input.text().equals("5") && input.cursor()==1);
        check(input.paste("67"));
        input.move(-1);
        input.delete();
        check(input.text().equals("57") && input.cursor()==1);
        input.insert('6',true,300);
        check(input.text().equals("567"));
        check(!input.setTones("56+7") && !input.paste("5;5") && !input.paste("123A"));
        check(input.setTones("1".repeat(64)) && !input.paste("0") && !input.insert('0',true,0));
        check(!CallInput.valid(null) && !CallInput.valid("0".repeat(65)));
        Modem m=new Modem();
        ToneSequence t=new ToneSequence(m);
        check(!t.send("5,p") && !t.send(""));
        check(t.send("567*#") && !t.send("5"));
        m.drain();
        check(m.events.equals("5-6-7-*-#-.") && !t.sending());
        m.events="";
        t.send("123");
        t.cancel();
        check(t.send("4"));
        m.drain();
        check(m.events.equals("1-4-."));
        m.events="";
        t.send("12");
        m.ready=false;
        m.drain();
        check(m.events.equals("1-") && !t.sending() && !t.send("3"));
        System.out.println("Call editor and DTMF timing and cancellation passed");
    }
}
