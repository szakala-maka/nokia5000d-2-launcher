package org.retro.nokia;

/** One explicitly requested DTMF sequence for one foreground call. */
final class ToneSequence {
    interface Output {
        boolean ready();
        void play(char symbol);
        void stop();
        void after(int delayMs,Runnable tick);
        void finished();
    }
    private final Output out;
    private String digits="";
    private int pos;
    private int generation;
    private boolean playing;

    ToneSequence(Output output) { out=output; }
    boolean sending() { return !digits.isEmpty(); }

    boolean send(String value) {
        if (sending() || !CallInput.valid(value) || !out.ready()) return false;
        digits=value;
        pos=0;
        step(++generation);
        return true;
    }

    void cancel() {
        generation++;
        digits="";
        if (playing) {
            playing=false;
            out.stop();
        }
    }

    private void step(int id) {
        if (id!=generation) return;
        if (!out.ready()) { cancel(); return; }
        if (playing) {
            playing=false;
            out.stop();
            if (id!=generation) return;
            if (pos==digits.length()) {
                digits="";
                out.finished();
                return;
            }
        } else {
            playing=true;
            out.play(digits.charAt(pos++));
        }
        if (id==generation) out.after(playing?150:100,()->step(id));
    }
}
