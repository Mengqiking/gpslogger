package com.mendhak.gpslogger;

/** Monotonic times in milliseconds. No coordinates or Android dependencies. */
final class MotionPolicy {
    enum Mode {
        UNKNOWN(60), STILL(900), WALK(15), RUN(10), BIKE(5), VEHICLE(10), MOVING(10);
        final int seconds;
        Mode(int seconds) { this.seconds = seconds; }
    }

    private Mode mode = Mode.UNKNOWN, candidate = Mode.UNKNOWN;
    private long quietSince = -1, lastFix = -1, lastImpulse = -1;
    private int votes, impulses;
    private long lastMotion = -1;
    Mode current() { return mode; }

    private void select(Mode next) {
        mode = next;
        votes = 0;
    }

    // Two consecutive plausible fixes before switching moving categories.
    void fix(long now, double speed, boolean stationaryEvidence) {
        if (now <= lastFix || speed < 0 || speed > 120 || Double.isNaN(speed)) return;
        if (lastFix >= 0 && now - lastFix > 180000) {
            quietSince = -1;
            votes = 0;
        }
        lastFix = now;
        if (speed < 0.55) {
            votes = 0;
            if (lastMotion >= 0 && now - lastMotion < 10000) {
                quietSince = -1;
                return;
            }
            if (!stationaryEvidence) {
                if (mode != Mode.STILL) select(Mode.UNKNOWN);
                quietSince = -1;
                return;
            }
            if (quietSince < 0) quietSince = now;
            if (now - quietSince >= 90000) select(Mode.STILL);
            return;
        }
        quietSince = -1;
        lastMotion = now;
        Mode next = speed < 2.3 ? Mode.WALK : speed < 4.5 ? Mode.RUN
                : speed < 9 ? Mode.BIKE : Mode.VEHICLE;
        // Avoid inaccurate labels when a fast fix is the first observation.
        if (mode == Mode.STILL || mode == Mode.UNKNOWN) {
            mode = next == Mode.WALK ? Mode.WALK : Mode.MOVING;
        }
        if (candidate != next) {
            candidate = next;
            votes = 0;
        }
        if (++votes >= 2) select(next);
    }

    boolean leaveStill() {
        if (mode != Mode.STILL) return false;
        quietSince = -1;
        select(Mode.MOVING);
        return true;
    }

    // Resume quickly on several accelerometer impulses, ignoring isolated bumps.
    boolean impulse(long now) {
        if (lastImpulse >= 0 && now - lastImpulse < 150) return false;
        if (now - lastImpulse > 2000) impulses = 0;
        lastImpulse = now;
        if (++impulses < 3) return false;
        lastMotion = now;
        quietSince = -1;
        impulses = 0;
        if (mode != Mode.STILL && mode != Mode.UNKNOWN) return false;
        select(Mode.MOVING);
        return true;
    }
}
