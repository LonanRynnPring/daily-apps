package com.dailyapps.whistler;

/** YIN pitch detector (de Cheveigné & Kawahara) with parabolic refinement. */
public final class PitchDetector {
    private final int sr;
    private final int w;
    private final float[] d;
    public float lastConf;

    public PitchDetector(int sampleRate, int window, int maxTau) {
        sr = sampleRate;
        w = window;
        d = new float[maxTau + 2];
    }

    /**
     * @param x      at least window + tauMax + 1 samples
     * @return frequency in Hz, or -1 if no clear pitch
     */
    public float detect(float[] x, int tauMin, int tauMax, float thr) {
        if (tauMax > d.length - 2) tauMax = d.length - 2;
        if (tauMin < 2) tauMin = 2;
        for (int tau = 1; tau <= tauMax; tau++) {
            float sum = 0;
            for (int j = 0; j < w; j++) {
                float df = x[j] - x[j + tau];
                sum += df * df;
            }
            d[tau] = sum;
        }
        d[0] = 1;
        float running = 0;
        for (int tau = 1; tau <= tauMax; tau++) {
            running += d[tau];
            d[tau] = running > 0 ? d[tau] * tau / running : 1;
        }
        int tau = -1;
        for (int t = tauMin; t < tauMax; t++) {
            if (d[t] < thr) {
                while (t + 1 < tauMax && d[t + 1] < d[t]) t++;
                tau = t;
                break;
            }
        }
        if (tau < 0) {
            float min = 1e9f;
            int mi = -1;
            for (int t = tauMin; t < tauMax; t++) {
                if (d[t] < min) { min = d[t]; mi = t; }
            }
            if (mi > 0 && min < 0.3f) tau = mi;
            else { lastConf = 0; return -1; }
        }
        float better = tau;
        if (tau > 1 && tau < tauMax) {
            float s0 = d[tau - 1], s1 = d[tau], s2 = d[tau + 1];
            float den = s0 - 2 * s1 + s2;
            if (Math.abs(den) > 1e-9f) {
                float off = 0.5f * (s0 - s2) / den;
                if (off > -1 && off < 1) better = tau + off;
            }
        }
        lastConf = 1 - Math.max(0, Math.min(1, d[tau]));
        return sr / better;
    }
}
