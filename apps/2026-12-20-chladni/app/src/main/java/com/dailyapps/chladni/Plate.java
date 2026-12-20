package com.dailyapps.chladni;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Vibrating-plate mathematics: mode shapes, zeros of Bessel functions, frequencies. */
final class Plate {
    static final int SQUARE = 0;
    static final int CIRCLE = 1;

    private static final double[][] zeroCache = new double[16][];
    private static final float[][][] radialCache = new float[16][16][];

    static int maxM(int shape) { return shape == SQUARE ? 10 : 8; }
    static int maxN(int shape) { return shape == SQUARE ? 10 : 6; }

    static double bessel(int m, double x) {
        int steps = 256;
        double s = 0;
        for (int i = 0; i <= steps; i++) {
            double t = Math.PI * i / steps;
            double v = Math.cos(m * t - x * Math.sin(t));
            s += (i == 0 || i == steps) ? v * 0.5 : v;
        }
        return s / steps;
    }

    static synchronized double[] zeros(int m) {
        if (zeroCache[m] != null) return zeroCache[m];
        double[] z = new double[14];
        int found = 0;
        double x = Math.max(0.5, m);
        double prev = bessel(m, x);
        double step = 0.1;
        while (found < z.length && x < 120) {
            double nx = x + step;
            double cur = bessel(m, nx);
            if ((prev > 0) != (cur > 0)) {
                double lo = x, hi = nx;
                boolean loPos = prev > 0;
                for (int k = 0; k < 28; k++) {
                    double mid = 0.5 * (lo + hi);
                    boolean midPos = bessel(m, mid) > 0;
                    if (midPos == loPos) lo = mid; else hi = mid;
                }
                z[found++] = 0.5 * (lo + hi);
            }
            x = nx;
            prev = cur;
        }
        zeroCache[m] = z;
        return z;
    }

    static double zero(int m, int n) {
        double[] z = zeros(m);
        int i = Math.max(0, Math.min(z.length - 1, n - 1));
        return z[i];
    }

    /** Radial profile J_m(j_mn r), normalised to peak 1, 257 samples for r in 0..1. */
    static synchronized float[] radial(int m, int n) {
        if (radialCache[m][n] != null) return radialCache[m][n];
        double j = zero(m, n);
        float[] r = new float[257];
        double peak = 1e-9;
        for (int i = 0; i <= 256; i++) {
            double v = bessel(m, j * i / 256.0);
            r[i] = (float) v;
            if (Math.abs(v) > peak) peak = Math.abs(v);
        }
        for (int i = 0; i <= 256; i++) r[i] /= (float) peak;
        radialCache[m][n] = r;
        return r;
    }

    /** Amplitude grid gs*gs, values in about -1..1 (circle cells outside the plate are 0). */
    static float[] grid(int shape, int m, int n, float mix, int gs) {
        float[] g = new float[gs * gs];
        if (shape == SQUARE) {
            float s = (m == n) ? 1f : mix;
            float[] cm = new float[gs];
            float[] cn = new float[gs];
            for (int i = 0; i < gs; i++) {
                double x = (i + 0.5) / gs;
                cm[i] = (float) Math.cos(m * Math.PI * x);
                cn[i] = (float) Math.cos(n * Math.PI * x);
            }
            float norm = 1f / (1f + Math.abs(s));
            for (int j = 0; j < gs; j++) {
                for (int i = 0; i < gs; i++) {
                    g[j * gs + i] = (cm[i] * cn[j] + s * cn[i] * cm[j]) * norm;
                }
            }
        } else {
            float[] rad = radial(m, n);
            double rot = (m == 0) ? 0 : mix * Math.PI / (2.0 * m);
            for (int j = 0; j < gs; j++) {
                double v = 2.0 * (j + 0.5) / gs - 1.0;
                for (int i = 0; i < gs; i++) {
                    double u = 2.0 * (i + 0.5) / gs - 1.0;
                    double r = Math.sqrt(u * u + v * v);
                    if (r > 1.0) { g[j * gs + i] = 0f; continue; }
                    double fi = r * 256.0;
                    int i0 = (int) fi;
                    if (i0 > 255) i0 = 255;
                    float fr = (float) (fi - i0);
                    float rv = rad[i0] * (1f - fr) + rad[i0 + 1] * fr;
                    double th = Math.atan2(v, u);
                    g[j * gs + i] = rv * (float) Math.cos(m * th + rot);
                }
            }
        }
        return g;
    }

    static double freq(int shape, int m, int n) {
        if (shape == SQUARE) return 40.0 * (m * m + n * n);
        double j = zero(m, n);
        return 70.0 * j * j / 5.783;
    }

    /** Fold a frequency by octaves into a range a phone speaker can play. */
    static double fold(double hz) {
        while (hz > 2400) hz /= 2;
        while (hz < 110) hz *= 2;
        return hz;
    }

    static List<int[]> modeList(final int shape) {
        List<int[]> list = new ArrayList<int[]>();
        for (int n = 1; n <= maxN(shape); n++) {
            for (int m = 0; m <= maxM(shape); m++) {
                if (shape == SQUARE && m > n) continue;
                list.add(new int[]{m, n});
            }
        }
        Collections.sort(list, new Comparator<int[]>() {
            @Override
            public int compare(int[] a, int[] b) {
                return Double.compare(freq(shape, a[0], a[1]), freq(shape, b[0], b[1]));
            }
        });
        if (list.size() > 60) return new ArrayList<int[]>(list.subList(0, 60));
        return list;
    }

    static String noteName(double hz) {
        String[] names = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
        double midi = 69 + 12 * Math.log(hz / 440.0) / Math.log(2);
        long n = Math.round(midi);
        int cents = (int) Math.round((midi - n) * 100);
        int idx = (int) (((n % 12) + 12) % 12);
        long oct = Math.floorDiv(n, 12L) - 1;
        return names[idx] + oct + (cents >= 0 ? " +" : " ") + cents + "c";
    }
}
