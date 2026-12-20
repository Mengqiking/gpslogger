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
        check(p.impulse(125400) && p.current()==MOVING && WALK.seconds==15);
        p.fix(140000, 3, true);
        check(p.current()==MOVING);
        p.fix(155000, 3, true);
        check(p.current()==RUN && RUN.seconds==10);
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
        check(p.current()==UNKNOWN);
        p.fix(310000, 0, true);
        p.fix(410000, 0, true);
        check(p.current()==STILL);
        p.fix(1310000, 1.2, true);
        check(p.current()==WALK);
        check(!p.leaveStill());
        p.fix(1320000, 0, true);
        p.fix(1420000, 0, true);
        check(p.leaveStill() && p.current()==MOVING);
        SamplingPolicy balanced = new SamplingPolicy("balanced");
        check(balanced.interval(STILL, false) == 120);
        check(balanced.interval(STILL, true) == 900);
        check(balanced.interval(WALK, false) == 15);
        check(balanced.interval(RUN, false) == 10);
        check(balanced.interval(BIKE, false) == 5);
        check(balanced.interval(VEHICLE, false) == 10);
        check(new SamplingPolicy("eco").interval(BIKE, false) == 30);
        check(new SamplingPolicy("detail").interval(WALK, false) == 5);
        check(balanced.timeout(0) == 30 && balanced.timeout(12) == 12);
        check(!balanced.corner(3000, 30, 10, 359, 1));
        check(balanced.corner(3000, 30, 10, 350, 35));
        check(!balanced.corner(2000, 30, 10, 350, 35));
        check(!balanced.corner(5000, 30, 40, 350, 35));
        check(!new SamplingPolicy("eco").corner(5000, 30, 10, 350, 35));
        check(SamplingPolicy.fresh(15000) && !SamplingPolicy.fresh(15001) && !SamplingPolicy.fresh(-1));
        balanced.power(20, false, false);
        check(balanced.saving && balanced.interval(BIKE, false) == 60);
        balanced.power(23, false, false);
        check(balanced.saving && balanced.timeout(120) == 15);
        balanced.power(25, false, false);
        check(!balanced.saving);
        balanced.power(50, false, true);
        check(balanced.saving && !balanced.corner(5000, 30, 10, 350, 35));
        balanced.power(5, true, false);
        check(!balanced.saving);
        for (int seconds : new int[] {15,30,60,120,240,300,300}) {
            balanced.failed(true);
            check(balanced.interval(BIKE, false) == seconds);
        }
        check(balanced.timeouts == 7);
        MotionPolicy drive = new MotionPolicy();
        drive.fix(1000, 12, true);
        check(drive.current()==MOVING);
        drive.fix(11000, 13, true);
        check(drive.current()==VEHICLE);
        for(int i=2;i<=7;i++) drive.fix(i*10000L, 0, true);
        check(drive.current()==VEHICLE);
        drive.fix(80000, 12, true);
        drive.fix(90000, 13, true);
        check(drive.current()==VEHICLE);
        MotionPolicy noisy = new MotionPolicy();
        noisy.fix(1000, 1.4, true);
        for(int i=1;i<30;i++) noisy.fix(i*10000L, i%2==0 ? 2.2 : 2.4, true);
        check(noisy.current()==WALK);
        noisy.fix(300000, 121, true);
        check(noisy.current()==WALK);
        System.out.println("Passed " + n + " motion checks");
    }
}
