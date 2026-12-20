package com.mendhak.gpslogger;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.TriggerEvent;
import android.hardware.TriggerEventListener;
import android.location.Location;
import android.os.Build;
import android.os.SystemClock;

/** Owned by the recording service and called on its main thread. */
final class MotionTracker implements SensorEventListener {
    private final SensorManager sensors;
    private final Runnable wake;
    private final MotionPolicy policy = new MotionPolicy();
    private boolean listening;
    private boolean armed;
    private final Sensor trigger;
    private final TriggerEventListener onMotion = new TriggerEventListener() {
        @Override public void onTrigger(TriggerEvent event) {
            armed = false;
            if (listening && policy.leaveStill()) wake.run();
        }
    };
    private Location previous;
    private long lastSample = -1;

    MotionTracker(SensorManager sensors, Runnable wake) {
        this.sensors = sensors;
        this.wake = wake;
        trigger = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION);
        Sensor sensor = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (sensor != null) {
            listening = sensors.registerListener(this, sensor, 200000, 2000000);
        }
    }

    MotionPolicy.Mode mode() { return policy.current(); }

    void close() {
        disarm();
        if (listening) sensors.unregisterListener(this);
        listening = false;
    }

    private void disarm() {
        if (armed) sensors.cancelTriggerSensor(onMotion, trigger);
        armed = false;
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
    @Override public void onSensorChanged(SensorEvent event) {
        if (!listening) return;
        long time = event.timestamp / 1000000L;
        if (SystemClock.elapsedRealtime() - time > 5000 || time <= lastSample) return;
        lastSample = time;
        float x = event.values[0], y = event.values[1], z = event.values[2];
        double delta = Math.abs(Math.sqrt(x*x + y*y + z*z) - SensorManager.GRAVITY_EARTH);
        if (delta > 1.1 && policy.impulse(time)) {
            disarm();
            wake.run();
        }
    }

    void observe(Location point) {
        long now = SystemClock.elapsedRealtime();
        long time = point.getElapsedRealtimeNanos() / 1000000L;
        if (now - time > 15000 || time > now || !point.hasAccuracy() || point.getAccuracy() > 40) return;
        Location old = previous;
        if (old != null && point.getElapsedRealtimeNanos() <= old.getElapsedRealtimeNanos()) return;
        previous = new Location(point);
        boolean recentSensor = listening && lastSample >= 0 && now - lastSample < 10000;
        if (point.hasSpeed() && (Build.VERSION.SDK_INT < 26 || !point.hasSpeedAccuracy()
                || point.getSpeedAccuracyMetersPerSecond() <= 2)) {
            policy.fix(time, point.getSpeed(), recentSensor);
        } else if (old != null) {
            double seconds = (point.getElapsedRealtimeNanos() - old.getElapsedRealtimeNanos()) / 1e9;
            if (seconds < 4) return;
            double distance = point.distanceTo(old);
            if (distance > point.getAccuracy() + old.getAccuracy()) {
                policy.fix(time, distance / seconds, false);
            } else if (distance < 12 && point.getAccuracy() <= 20 && old.getAccuracy() <= 20) {
                policy.fix(time, 0, recentSensor);
            }
        }
        if (mode() != MotionPolicy.Mode.STILL) disarm();
        else if (!armed && trigger != null) armed = sensors.requestTriggerSensor(onMotion, trigger);
    }
}
