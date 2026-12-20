package com.mendhak.gpslogger;

/** Session-only scheduling. All times are seconds except monotonic ages in ms. */
final class SamplingPolicy {
    enum Profile { BALANCED, ECO, DETAIL }

    final Profile profile;
    int failures, timeouts, stale, wakes, turns, skipped;
    boolean saving;

    SamplingPolicy(String value) {
        profile = "eco".equals(value) ? Profile.ECO :
                "detail".equals(value) ? Profile.DETAIL : Profile.BALANCED;
    }

    void power(int percent, boolean charging, boolean systemSaver) {
        if (charging) saving = false;
        else if (systemSaver || (percent >= 0 && percent <= 20)) saving = true;
        else if (percent >= 25) saving = false;
    }

    void failed(boolean timeout) {
        if (timeout) timeouts++;
        failures = Math.min(6, failures + 1);
    }

    int interval(MotionPolicy.Mode mode, boolean hasWakeTrigger) {
        if (mode == MotionPolicy.Mode.STILL) return hasWakeTrigger ? 900 : 120;
        int seconds = mode.seconds;
        if (mode != MotionPolicy.Mode.UNKNOWN) {
            if (profile == Profile.ECO) seconds = 30;
            if (profile == Profile.DETAIL) seconds = 5;
        }
        if (saving) seconds = Math.max(60, seconds);
        if (failures > 0) seconds = Math.max(seconds, Math.min(300, 15 << (failures - 1)));
        return seconds;
    }

    int timeout(int requested) {
        int cap = saving || failures > 0 ? 15 : 30;
        return requested <= 0 ? cap : Math.min(requested, cap);
    }

    static boolean fresh(long ageMs) { return ageMs >= 0 && ageMs <= 15000; }

    // This only inspects already delivered fixes, it never starts a provider.
    boolean corner(long ageMs, double distance, double uncertainty, double from, double to) {
        if (profile == Profile.ECO || saving || failures > 0 || ageMs < 3000 ||
                !(distance >= Math.max(12, uncertainty))) return false;
        double delta = Math.abs(to - from) % 360;
        return Math.min(delta, 360 - delta) >= 35;
    }
}
