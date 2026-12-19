package com.dailyapps.studscout;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/** Reads the magnetometer, keeps a smoothed field magnitude and a baseline. */
class Detector implements SensorEventListener {
    static final int HN = 300;
    private final SensorManager sm;
    private final Sensor mag;
    boolean follow = true;
    float raw, smooth, baseline, delta, peak;
    long samples;
    int accuracy = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM;
    private final float[] hist = new float[HN];
    private int hpos, hcount;

    Detector(Context c) {
        sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        mag = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
    }

    boolean available() { return mag != null; }

    void start() {
        if (mag != null) sm.registerListener(this, mag, SensorManager.SENSOR_DELAY_GAME);
    }

    void stop() {
        if (sm != null) sm.unregisterListener(this);
    }

    void zero() {
        baseline = smooth;
        delta = 0;
        peak = 0;
    }

    void resetPeak() { peak = 0; }

    @Override
    public void onSensorChanged(SensorEvent e) {
        float x = e.values[0], y = e.values[1], z = e.values[2];
        raw = (float) Math.sqrt(x * x + y * y + z * z);
        samples++;
        if (samples == 1) {
            smooth = raw;
            baseline = raw;
        } else {
            smooth += 0.35f * (raw - smooth);
        }
        if (samples < 12) baseline = smooth;
        float d = smooth - baseline;
        if (follow) {
            float rate = Math.abs(d) < 1.5f ? 0.01f : 0.0005f;
            baseline += rate * d;
        }
        delta = smooth - baseline;
        float a = Math.abs(delta);
        if (samples > 12 && a > peak) peak = a;
        hist[hpos] = delta;
        hpos = (hpos + 1) % HN;
        if (hcount < HN) hcount++;
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) { accuracy = a; }

    /** Copies history oldest first into out (length HN); returns number of valid values. */
    int copyHist(float[] out) {
        int start = (hpos - hcount + HN) % HN;
        for (int i = 0; i < hcount; i++) out[i] = hist[(start + i) % HN];
        return hcount;
    }
}
