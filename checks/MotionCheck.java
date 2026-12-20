package com.mendhak.gpslogger;

import static com.mendhak.gpslogger.MotionPolicy.Mode.*;

public class MotionCheck {
    static int n;
    static void check(boolean condition) {
        if (!condition) throw new AssertionError("case " + (n+1));
        n++;
    }
    public static void main(String[] args) {
        MotionPolicy p = new MotionPolicy();
        check(p.current()==UNKNOWN && UNKNOWN.seconds==60);
        p.fix(1000, 0, true);
        p.fix(61000, 0, true);
        check(p.current()!=STILL);
        p.fix(121000, 0, true);
        check(p.current()==STILL && STILL.seconds==900);
        check(!p.impulse(122000));
        check(!p.impulse(125000));
        check(!p.impulse(125200));
        check(p.impulse(125400) && p.current()==WALK && WALK.seconds==15);
        p.fix(140000, 3, true);
        check(p.current()==WALK);
        p.fix(155000, 3, true);
        check(p.current()==RUN && RUN.seconds==5);
        p.fix(160000, 6, true);
        p.fix(165000, 7, true);
        check(p.current()==BIKE && BIKE.seconds==5);
        p.fix(170000, 14, true);
        p.fix(175000, 17, true);
        check(p.current()==VEHICLE && VEHICLE.seconds==10);
        p.fix(174000, 1, true);
        p.fix(180000, Double.NaN, true);
        p.fix(190000, 0, false);
        p.fix(300000, 0, false);
        check(p.current()==VEHICLE);
        p.fix(310000, 0, true);
        p.fix(410000, 0, true);
        check(p.current()==STILL);
        p.fix(1310000, 1.2, true);
        check(p.current()==WALK);
        check(!p.leaveStill());
        p.fix(1320000, 0, true);
        p.fix(1420000, 0, true);
        check(p.leaveStill() && p.current()==WALK);
        System.out.println("Passed " + n + " motion checks");
    }
}
