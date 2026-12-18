package org.retro.nokia;

/** Compile with android.jar and MenuType, run on the plain JDK. */
public final class OverlayChecks {
    private static void expect(int current,int min,int max,int expected) {
        int actual=CallOverlay.level(current,min,max);
        if (actual!=expected) throw new AssertionError(
                current+" in ["+min+", "+max+"] gave "+actual+", expected "+expected);
    }

    public static void main(String[] args) {
        expect(0,1,5,0);
        expect(1,1,5,0);
        expect(2,1,5,3);
        expect(3,1,5,5);
        expect(4,1,5,8);
        expect(5,1,5,10);
        expect(6,1,5,10);
        expect(3,3,3,0);
        expect(4,5,1,0);
        expect(0,Integer.MIN_VALUE,Integer.MAX_VALUE,5);
        expect(Integer.MAX_VALUE-1,Integer.MIN_VALUE,Integer.MAX_VALUE,10);
        for (int span=1;span<=100;span++) {
            for (int i=0;i<=span;i++) {
                expect(i,0,span,(int)Math.round(10.0*i/span));
                expect(i+1,1,span+1,(int)Math.round(10.0*i/span));
            }
        }
        System.out.println("Call overlay volume levels passed");
    }
}
