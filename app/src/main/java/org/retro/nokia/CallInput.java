package org.retro.nokia;

/** Ephemeral edit buffer for the two Series 40 in-call editors. */
final class CallInput {
    static final int LIMIT=64;
    static final String PAD="123456789*0#";
    private final StringBuilder data=new StringBuilder();
    private int cursor;
    private long star=-1;

    String text() { return data.toString(); }
    int cursor() { return cursor; }
    boolean empty() { return data.length()==0; }

    void reset() {
        data.setLength(0);
        cursor=0;
        star=-1;
    }

    boolean insert(char c,boolean tones,long now) {
        if (PAD.indexOf(c)<0) return false;
        if (!tones && c=='*' && star>=0 && now-star<850 && cursor==1 && data.charAt(0)=='*') {
            data.setCharAt(0,'+');
            star=-1;
            return true;
        }
        if (data.length()==LIMIT) return false;
        if (cursor==0 && data.indexOf("+")==0) cursor=1;
        data.insert(cursor++,c);
        star=c=='*'?now:-1;
        return true;
    }

    void move(int delta) {
        star=-1;
        cursor=Math.max(0,Math.min(data.length(),cursor+delta));
    }

    void delete() {
        star=-1;
        if (cursor>0) data.deleteCharAt(--cursor);
    }

    String slice(int anchor) {
        return data.substring(Math.min(anchor,cursor),Math.max(anchor,cursor));
    }

    void cut(int anchor) {
        data.delete(Math.min(anchor,cursor),Math.max(anchor,cursor));
        cursor=Math.min(anchor,cursor);
        star=-1;
    }

    boolean paste(String value) {
        if (!valid(value) || data.length()+value.length()>LIMIT) return false;
        data.insert(cursor,value);
        cursor+=value.length();
        star=-1;
        return true;
    }

    boolean setTones(String value) {
        if (!valid(value)) return false;
        reset();
        data.append(value);
        cursor=data.length();
        return true;
    }

    static boolean valid(String tones) {
        if (tones==null || tones.isEmpty() || tones.length()>LIMIT) return false;
        for (int i=0;i<tones.length();i++) if (PAD.indexOf(tones.charAt(i))<0) return false;
        return true;
    }

    String[] keys(boolean tones) {
        if (tones) return empty()?new String[]{"","Search","Back"}:new String[]{"Options","DTMF","Clear"};
        return new String[]{"Options",empty()?"":"Save",empty()?"Back":"Clear"};
    }
}
