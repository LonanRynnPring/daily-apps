package com.dailyapps.vibelab;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;

/** Collects raw accelerometer samples and turns them into amplitude spectra. */
final class Analyzer implements SensorEventListener {
    static final int CAP = 16384;
    static final double MG = 1000.0 / 9.80665;

    static final class Peak {
        double f;
        float a;
    }

    static final class Result {
        float[] amp;        // amplitude spectrum in mg
        double df;          // Hz per bin
        double fs;          // effective sample rate
        double nyq;
        double rms;         // mg
        float[][] trace;    // 3 axes, mean removed, mg
        int window;
    }

    private final long[] ts = new long[CAP];
    private final float[][] v = new float[3][CAP];
    private int head = 0, count = 0;
    private final SensorManager sm;
    private final Sensor acc;
    private double rate = 0;
    double warm = 0;
    final boolean available;

    Analyzer(Context c) {
        sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        acc = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        available = acc != null;
    }

    void start() {
        if (acc != null) sm.registerListener(this, acc, 1000);
    }

    void stop() {
        if (sm != null) sm.unregisterListener(this);
    }

    void reset() {
        count = 0;
        head = 0;
        rate = 0;
    }

    double getRate() {
        return rate;
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        ts[head] = e.timestamp;
        v[0][head] = e.values[0];
        v[1][head] = e.values[1];
        v[2][head] = e.values[2];
        head = (head + 1) % CAP;
        if (count < CAP) count++;
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) {}

    private int idx(int i) {
        return (((head - count + i) % CAP) + CAP) % CAP;
    }

    /** axisMode 0-2 = single axis, 3 = all axes combined. Returns null while warming up. */
    Result compute(int axisMode, int w) {
        if (count < 60) {
            warm = 0;
            return null;
        }
        double tEnd = ts[idx(count - 1)];
        int m = Math.min(count, 500);
        double span = (tEnd - ts[idx(count - m)]) / 1e9;
        if (span <= 0) return null;
        double r = (m - 1) / span;
        rate = rate == 0 ? r : rate * 0.8 + r * 0.2;
        double fs = rate;
        if (fs < 10) return null;
        double dur = (w - 1) / fs;
        double avail = (tEnd - ts[idx(0)]) / 1e9;
        if (avail < dur) {
            warm = avail / dur;
            return null;
        }
        warm = 1;
        double step = 1e9 / fs;
        double t0 = tEnd - (w - 1) * step;
        int p = count - 1;
        while (p > 0 && ts[idx(p)] > t0) p--;
        float[][] sig = new float[3][w];
        for (int j = 0; j < w; j++) {
            double t = t0 + j * step;
            while (p + 1 < count && ts[idx(p + 1)] <= t) p++;
            int a = idx(p);
            int b = idx(Math.min(p + 1, count - 1));
            double dt = ts[b] - ts[a];
            double f = dt > 0 ? (t - ts[a]) / dt : 0;
            if (f < 0) f = 0;
            if (f > 1) f = 1;
            for (int ax = 0; ax < 3; ax++) {
                sig[ax][j] = (float) (v[ax][a] + (v[ax][b] - v[ax][a]) * f);
            }
        }
        // remove mean
        for (int ax = 0; ax < 3; ax++) {
            double mean = 0;
            for (int j = 0; j < w; j++) mean += sig[ax][j];
            mean /= w;
            for (int j = 0; j < w; j++) sig[ax][j] = (float) ((sig[ax][j] - mean) * MG);
        }
        int mm = 2 * w;
        int bins = mm / 2 + 1;
        double[] win = new double[w];
        double sumW = 0;
        for (int j = 0; j < w; j++) {
            win[j] = 0.5 - 0.5 * Math.cos(2 * Math.PI * j / (w - 1));
            sumW += win[j];
        }
        float[] out = new float[bins];
        double rmsSq = 0;
        for (int ax = 0; ax < 3; ax++) {
            boolean use = axisMode == 3 || axisMode == ax;
            if (!use) continue;
            double[] re = new double[mm];
            double[] im = new double[mm];
            for (int j = 0; j < w; j++) {
                re[j] = sig[ax][j] * win[j];
                rmsSq += (double) sig[ax][j] * sig[ax][j] / w;
            }
            Fft.transform(re, im);
            for (int k = 0; k < bins; k++) {
                double a = 2.0 * Math.sqrt(re[k] * re[k] + im[k] * im[k]) / sumW;
                out[k] += (float) (a * a);
            }
        }
        for (int k = 0; k < bins; k++) out[k] = (float) Math.sqrt(out[k]);
        out[0] = 0;
        Result res = new Result();
        res.amp = out;
        res.fs = fs;
        res.df = fs / mm;
        res.nyq = fs / 2;
        res.rms = Math.sqrt(rmsSq);
        res.trace = sig;
        res.window = w;
        return res;
    }

    static Peak[] findPeaks(float[] amp, double df, int max) {
        int n = amp.length;
        int k0 = (int) Math.ceil(1.0 / df);
        if (k0 < 2) k0 = 2;
        if (n - 2 <= k0) return new Peak[0];
        float[] tmp = new float[n - k0];
        System.arraycopy(amp, k0, tmp, 0, n - k0);
        Arrays.sort(tmp);
        float floor = tmp[tmp.length / 2];
        float thr = Math.max(floor * 5f, 0.15f);
        ArrayList<Peak> list = new ArrayList<>();
        for (int k = k0; k < n - 1; k++) {
            float b = amp[k];
            if (b >= thr && b > amp[k - 1] && b >= amp[k + 1]) {
                float a = amp[k - 1], c = amp[k + 1];
                double den = a - 2 * b + c;
                double delta = den != 0 ? 0.5 * (a - c) / den : 0;
                if (delta > 0.5) delta = 0.5;
                if (delta < -0.5) delta = -0.5;
                Peak p = new Peak();
                p.f = (k + delta) * df;
                p.a = b - 0.25f * (a - c) * (float) delta;
                list.add(p);
            }
        }
        Collections.sort(list, new Comparator<Peak>() {
            @Override
            public int compare(Peak x, Peak y) {
                return Float.compare(y.a, x.a);
            }
        });
        double sep = Math.max(0.8, 6 * df);
        ArrayList<Peak> chosen = new ArrayList<>();
        for (Peak p : list) {
            boolean ok = true;
            for (Peak q : chosen) {
                if (Math.abs(q.f - p.f) < sep) {
                    ok = false;
                    break;
                }
            }
            if (ok) chosen.add(p);
            if (chosen.size() >= max) break;
        }
        return chosen.toArray(new Peak[0]);
    }

    static String mg(double a) {
        if (a < 10) return String.format(java.util.Locale.US, "%.2f", a);
        if (a < 100) return String.format(java.util.Locale.US, "%.1f", a);
        return String.format(java.util.Locale.US, "%.0f", a);
    }
}
