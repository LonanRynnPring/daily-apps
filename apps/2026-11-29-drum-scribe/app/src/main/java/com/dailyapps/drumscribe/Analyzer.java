package com.dailyapps.drumscribe;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns raw microphone audio into a list of drum onsets, each with a precise
 * sample position and a compact spectral fingerprint used to tell drums apart.
 */
public final class Analyzer {
    private Analyzer() {}

    public static final int SR = 44100;
    public static final int HOP = 256;
    public static final int N = 1024;
    public static final int FN = 2048;
    public static final int BANDS = 24;
    public static final int LATE = 8;
    public static final int DIM = BANDS + LATE;
    public static final double FRAME_RATE = SR / (double) HOP;

    public static class Onset {
        public int sample;
        public float strength;
        public float level;
        public float[] feat;
        public boolean lateValid;
    }

    public static class Result {
        public float[] audio;
        public float[] flux;
        public float gain = 1f;
        public int clipped;
    }

    private static int[] edges1024, edges2048;

    static synchronized int[] edges(int fftN) {
        if (fftN == N && edges1024 != null) return edges1024;
        if (fftN == FN && edges2048 != null) return edges2048;
        int[] e = new int[BANDS + 1];
        double lo = 35, hi = 16000;
        for (int i = 0; i <= BANDS; i++) {
            double f = lo * Math.pow(hi / lo, i / (double) BANDS);
            e[i] = (int) Math.round(f * fftN / SR);
            if (i > 0 && e[i] <= e[i - 1]) e[i] = e[i - 1] + 1;
            if (e[i] > fftN / 2) e[i] = fftN / 2;
        }
        if (fftN == N) edges1024 = e;
        else edges2048 = e;
        return e;
    }

    /** Converts PCM to float, optionally peak-normalising, and computes the onset-strength (spectral flux) curve. */
    public static Result analyze(short[] pcm, int len, boolean normalize) {
        Result r = new Result();
        float[] a = new float[len];
        int peak = 1, clip = 0;
        for (int i = 0; i < len; i++) {
            int v = Math.abs((int) pcm[i]);
            if (v > peak) peak = v;
            if (v >= 32000) clip++;
        }
        float g = normalize ? 0.9f / (peak / 32768f) : 1f;
        if (normalize && g > 40f) g = 40f;
        for (int i = 0; i < len; i++) a[i] = pcm[i] / 32768f * g;
        r.audio = a;
        r.gain = g;
        r.clipped = clip;

        int frames = Math.max(1, len / HOP);
        float[] flux = new float[frames];
        Fft fft = new Fft(N);
        float[] mag = new float[N / 2 + 1];
        int[] e = edges(N);
        float[] prev = new float[BANDS];
        float[] cur = new float[BANDS];
        float norm = N / 4f;
        for (int f = 0; f < frames; f++) {
            fft.magnitudes(a, f * HOP - N / 2, mag);
            float sum = 0;
            for (int b = 0; b < BANDS; b++) {
                double p = 0;
                for (int k = e[b]; k < e[b + 1]; k++) p += mag[k] * mag[k];
                cur[b] = (float) Math.log1p(1000.0 * Math.sqrt(p) / norm);
                if (f > 0) {
                    float d = cur[b] - prev[b];
                    if (d > 0) sum += d;
                }
            }
            flux[f] = sum;
            float[] t = prev;
            prev = cur;
            cur = t;
        }
        r.flux = flux;
        return r;
    }

    /**
     * Picks onsets from the flux curve. sens 0..1 (higher = more onsets).
     * minLevel is the minimum RMS (in normalised units) for a hit to count.
     */
    public static List<Onset> detect(Result r, float sens, float minLevel) {
        float[] flux = r.flux;
        float[] a = r.audio;
        int F = flux.length;
        List<Onset> out = new ArrayList<>();
        if (F < 8) return out;
        double mean = 0, max = 0;
        for (float v : flux) {
            mean += v;
            if (v > max) max = v;
        }
        mean /= F;
        double var = 0;
        for (float v : flux) var += (v - mean) * (v - mean);
        double std = Math.sqrt(var / F);
        double lambda = 1.6 - 1.4 * sens;
        double floor = max * (0.10 - 0.07 * sens);
        int W = 16;
        // running local mean
        double[] pre = new double[F + 1];
        for (int i = 0; i < F; i++) pre[i + 1] = pre[i] + flux[i];
        List<Integer> peaks = new ArrayList<>();
        List<Float> strengths = new ArrayList<>();
        for (int f = 1; f < F - 1; f++) {
            float v = flux[f];
            if (v < floor) continue;
            int lo = Math.max(0, f - W), hi = Math.min(F, f + W + 1);
            double local = (pre[hi] - pre[lo]) / (hi - lo);
            if (v < local + lambda * std) continue;
            boolean isMax = true;
            for (int k = Math.max(0, f - 3); k <= Math.min(F - 1, f + 3); k++) {
                if (flux[k] > v || (flux[k] == v && k < f)) { isMax = false; break; }
            }
            if (!isMax) continue;
            if (!peaks.isEmpty() && f - peaks.get(peaks.size() - 1) < 5) {
                if (v > strengths.get(strengths.size() - 1)) {
                    peaks.set(peaks.size() - 1, f);
                    strengths.set(strengths.size() - 1, v);
                }
                continue;
            }
            peaks.add(f);
            strengths.add(v);
        }
        // precise positions
        int[] pos = new int[peaks.size()];
        for (int i = 0; i < peaks.size(); i++) pos[i] = refine(a, peaks.get(i) * HOP);
        for (int i = 0; i < peaks.size(); i++) {
            int t = pos[i];
            int next = i + 1 < pos.length ? pos[i + 1] : a.length;
            if (next <= t) next = t + 64;
            double rms = 0;
            int cnt = 0;
            for (int k = t; k < Math.min(a.length, t + 1024); k++) {
                rms += a[k] * a[k];
                cnt++;
            }
            float level = cnt > 0 ? (float) Math.sqrt(rms / cnt) : 0f;
            if (level < minLevel) continue;
            Onset o = new Onset();
            o.sample = t;
            o.strength = strengths.get(i);
            o.level = level;
            int prevOn = i > 0 ? pos[i - 1] : -1_000_000;
            features(a, t, next, prevOn, o);
            out.add(o);
        }
        return out;
    }

    /** Finds the attack start near a frame centre: the first loud sample after the quietest point before the peak. */
    private static int refine(float[] a, int c) {
        int s = Math.max(0, c - N / 2 - 256);
        int e = Math.min(a.length, c + N / 2);
        if (e - s < 64) return Math.max(0, Math.min(a.length - 1, c));
        int pk = s;
        float P = 0;
        for (int i = s; i < e; i++) {
            float v = Math.abs(a[i]);
            if (v > P) { P = v; pk = i; }
        }
        // quietest 64-sample window before the peak
        int from = Math.max(s, pk - N);
        int minIdx = from;
        double minE = Double.MAX_VALUE;
        double run = 0;
        for (int i = from; i < pk; i++) {
            run += a[i] * a[i];
            if (i - from >= 64) run -= a[i - 64] * a[i - 64];
            if (i - from >= 63 && run < minE) { minE = run; minIdx = i - 63; }
        }
        float thr = 0.3f * P;
        for (int i = minIdx; i <= pk; i++) if (Math.abs(a[i]) >= thr) return i;
        return pk;
    }

    private static final ThreadLocal<Fft> FFT_BIG = new ThreadLocal<Fft>() {
        @Override
        protected Fft initialValue() { return new Fft(FN); }
    };
    private static final ThreadLocal<Fft> FFT_SMALL = new ThreadLocal<Fft>() {
        @Override
        protected Fft initialValue() { return new Fft(N); }
    };

    /** Attack spectrum (24 bands, first ~45 ms) plus late high-band energy (decay, for open vs closed cymbals). */
    public static void features(float[] a, int t, int next, Onset o) {
        features(a, t, next, -1_000_000, o);
    }

    /** As above, subtracting what was still ringing from earlier hits just before this one. */
    public static void features(float[] a, int t, int next, int prev, Onset o) {
        float[] feat = new float[DIM];
        Fft big = FFT_BIG.get();
        float[] seg = new float[FN];
        int start = t - 128;
        int cut = next - 32 - start;
        for (int i = 0; i < FN; i++) {
            int k = start + i;
            seg[i] = (i < cut && k >= 0 && k < a.length) ? a[k] : 0f;
        }
        float[] mag = new float[FN / 2 + 1];
        big.magnitudes(seg, 0, mag);
        int[] e = edges(FN);
        // what was already sounding just before the attack (ringing toms, kick tails, washy cymbals)
        int ps = t - 32 - N;
        float[] pre = null;
        if (ps >= 0 && prev < ps - 128) {
            Fft small0 = FFT_SMALL.get();
            float[] pm = new float[N / 2 + 1];
            small0.magnitudes(a, ps, pm);
            int[] ep = edges(N);
            pre = new float[BANDS];
            for (int b = 0; b < BANDS; b++) {
                double p = 0;
                for (int k = ep[b]; k < ep[b + 1]; k++) p += pm[k] * pm[k];
                pre[b] = (float) (Math.sqrt(p) / (N / 4.0));
            }
        }
        for (int b = 0; b < BANDS; b++) {
            double p = 0;
            for (int k = e[b]; k < e[b + 1]; k++) p += mag[k] * mag[k];
            double amp = Math.sqrt(p) / (FN / 4.0);
            if (pre != null) amp = Math.max(amp * 0.05, amp - 0.8 * pre[b]);
            feat[b] = (float) Math.sqrt(amp);
        }
        int ls = t + FN;
        boolean late = ls + N <= next && ls + N <= a.length;
        if (late) {
            Fft small = FFT_SMALL.get();
            float[] m2 = new float[N / 2 + 1];
            small.magnitudes(a, ls, m2);
            int[] e2 = edges(N);
            for (int j = 0; j < LATE; j++) {
                int b = BANDS - LATE + j;
                double p = 0;
                for (int k = e2[b]; k < e2[b + 1]; k++) p += m2[k] * m2[k];
                feat[BANDS + j] = 0.5f * (float) Math.sqrt(Math.sqrt(p) / (N / 4.0));
            }
        }
        o.feat = feat;
        o.lateValid = late;
    }

    /** Features of a single isolated sound (used to build default templates from the synth). */
    public static Onset featuresOf(float[] sound) {
        float[] a = new float[sound.length + 1024];
        System.arraycopy(sound, 0, a, 512, sound.length);
        Onset o = new Onset();
        o.sample = 512;
        features(a, 512, a.length, o);
        return o;
    }
}
