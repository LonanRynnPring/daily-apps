package com.dailyapps.drumscribe;

import java.util.Random;

/** Synthesises each drum sound into a mono float buffer. */
public final class DrumSynth {
    private DrumSynth() {}

    private static final float[] LEVEL = {1.0f, 0.8f, 0.7f, 0.42f, 0.4f, 0.75f, 0.7f, 0.45f};
    private static final double[] HAT_FREQS = {205.3, 304.4, 369.6, 522.7, 540.0, 800.0};

    public static float[] make(int inst, int kit, int tuneSemis, float decay, int sr) {
        double r = Math.pow(2.0, tuneSemis / 12.0);
        float d = Math.max(0.2f, decay);
        Random rnd = new Random(1234 + inst * 77);
        float[] out;
        switch (inst) {
            case 0: out = kick(r, d, sr, kit, rnd); break;
            case 1: out = snare(r, d, sr, rnd); break;
            case 2: out = clap(r, d, sr, rnd); break;
            case 3: out = hat(r, d, sr, rnd, false); break;
            case 4: out = hat(r, d, sr, rnd, true); break;
            case 5: out = tom(r * 95, d, sr); break;
            case 6: out = tom(r * 150, d, sr); break;
            default: out = cymbal(r, d, sr, rnd); break;
        }
        if (kit == 1) {
            // punchy: drive and tighten
            for (int i = 0; i < out.length; i++) out[i] = (float) Math.tanh(out[i] * 2.4);
        } else if (kit == 2) {
            // lo-fi: sample-rate reduction + bit crush + gentle low-pass
            float hold = 0;
            float lp = 0;
            for (int i = 0; i < out.length; i++) {
                if (i % 4 == 0) hold = Math.round(out[i] * 24f) / 24f;
                lp += (hold - lp) * 0.45f;
                out[i] = lp;
            }
        }
        normalize(out, 0.9f * LEVEL[inst]);
        fadeEdges(out, sr);
        return out;
    }

    private static int len(double seconds, int sr) {
        return Math.max(64, (int) (seconds * sr));
    }

    private static float[] kick(double r, float d, int sr, int kit, Random rnd) {
        int n = len(0.55 * d, sr);
        float[] o = new float[n];
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / sr;
            double f = 45 * r + 120 * r * Math.exp(-t * 32);
            ph += 2 * Math.PI * f / sr;
            double amp = Math.exp(-t * 6.5 / d);
            double s = Math.sin(ph) * amp;
            double clickAmt = kit == 1 ? 0.5 : 0.25;
            if (t < 0.004) s += (rnd.nextDouble() * 2 - 1) * clickAmt * (1 - t / 0.004);
            o[i] = (float) s;
        }
        return o;
    }

    private static float[] snare(double r, float d, int sr, Random rnd) {
        int n = len(0.35 * d, sr);
        float[] o = new float[n];
        double ph1 = 0, ph2 = 0;
        float prev = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / sr;
            ph1 += 2 * Math.PI * 185 * r / sr;
            ph2 += 2 * Math.PI * 330 * r / sr;
            double tone = (Math.sin(ph1) * 0.6 + Math.sin(ph2) * 0.3) * Math.exp(-t * 22);
            float nz = (float) (rnd.nextDouble() * 2 - 1);
            float hp = nz - prev * 0.6f;
            prev = nz;
            double noise = hp * Math.exp(-t * 15 / d);
            o[i] = (float) (tone * 0.7 + noise * 0.8);
        }
        return o;
    }

    private static float[] clap(double r, float d, int sr, Random rnd) {
        int n = len(0.4 * d, sr);
        float[] o = new float[n];
        double fc = Math.min(1150 * r, sr / 7.0);
        double f = 2 * Math.sin(Math.PI * fc / sr);
        double q = 0.6;
        double low = 0, band = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / sr;
            double env;
            if (t < 0.03) {
                double dt = t % 0.01;
                env = Math.exp(-dt * 260);
            } else {
                env = Math.exp(-(t - 0.03) * 16 / d) * 0.85;
            }
            double x = (rnd.nextDouble() * 2 - 1) * env;
            low += f * band;
            double high = x - low - q * band;
            band += f * high;
            o[i] = (float) band;
        }
        return o;
    }

    private static float[] hat(double r, float d, int sr, Random rnd, boolean open) {
        int n = len((open ? 0.7 : 0.12) * d, sr);
        float[] o = new float[n];
        double[] ph = new double[HAT_FREQS.length];
        float x1 = 0, y1 = 0, x2 = 0, y2 = 0;
        float a = 0.85f;
        for (int i = 0; i < n; i++) {
            double t = (double) i / sr;
            double sq = 0;
            for (int k = 0; k < HAT_FREQS.length; k++) {
                ph[k] += HAT_FREQS[k] * 2.2 * r / sr;
                sq += ((ph[k] % 1.0) < 0.5) ? 1 : -1;
            }
            double x = sq / HAT_FREQS.length * 0.6 + (rnd.nextDouble() * 2 - 1) * 0.5;
            // two one-pole high-pass stages
            float in = (float) x;
            float h1 = a * (y1 + in - x1);
            x1 = in;
            y1 = h1;
            float h2 = a * (y2 + h1 - x2);
            x2 = h1;
            y2 = h2;
            double env = open ? Math.exp(-t * 7.5 / d) : Math.exp(-t * 55 / d);
            o[i] = (float) (h2 * env);
        }
        return o;
    }

    private static float[] tom(double f0, float d, int sr) {
        int n = len(0.6 * d, sr);
        float[] o = new float[n];
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / sr;
            double f = f0 * (1 + 0.6 * Math.exp(-t * 18));
            ph += 2 * Math.PI * f / sr;
            o[i] = (float) (Math.sin(ph) * Math.exp(-t * 7 / d));
        }
        return o;
    }

    private static float[] bell(double r, float d, int sr) {
        int n = len(0.45 * d, sr);
        float[] o = new float[n];
        double p1 = 0, p2 = 0;
        double fc = Math.min(1600 * r, sr / 7.0);
        double f = 2 * Math.sin(Math.PI * fc / sr);
        double low = 0, band = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / sr;
            p1 += 540 * r / sr;
            p2 += 800 * r / sr;
            double x = (((p1 % 1.0) < 0.5) ? 1 : -1) + (((p2 % 1.0) < 0.5) ? 1 : -1);
            double env = t < 0.02 ? 1.0 : Math.exp(-(t - 0.02) * 11 / d) * 0.7 + 0.3 * Math.exp(-t * 60);
            x *= env * 0.5;
            low += f * band;
            double high = x - low - 0.9 * band;
            band += f * high;
            o[i] = (float) (band * 0.6 + x * 0.25);
        }
        return o;
    }

    private static float[] cymbal(double r, float d, int sr, Random rnd) {
        int n = len(1.6 * d, sr);
        float[] o = new float[n];
        double[] ph = new double[HAT_FREQS.length];
        float x1 = 0, y1 = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / sr;
            double sq = 0;
            for (int k = 0; k < HAT_FREQS.length; k++) {
                ph[k] += HAT_FREQS[k] * 3.1 * r / sr;
                sq += ((ph[k] % 1.0) < 0.5) ? 1 : -1;
            }
            float in = (float) (sq / HAT_FREQS.length * 0.5 + (rnd.nextDouble() * 2 - 1) * 0.7);
            float h1 = 0.8f * (y1 + in - x1);
            x1 = in;
            y1 = h1;
            double env = Math.exp(-t * 2.6 / d) * (t < 0.01 ? 1.4 - t * 40 : 1.0);
            o[i] = (float) (h1 * env);
        }
        return o;
    }

    private static void normalize(float[] o, float peak) {
        float m = 0;
        for (float v : o) m = Math.max(m, Math.abs(v));
        if (m < 1e-6f) return;
        float g = peak / m;
        for (int i = 0; i < o.length; i++) o[i] *= g;
    }

    private static void fadeEdges(float[] o, int sr) {
        int fade = Math.min(o.length / 4, sr / 200);
        for (int i = 0; i < fade; i++) {
            o[o.length - 1 - i] *= (float) i / fade;
        }
    }
}
