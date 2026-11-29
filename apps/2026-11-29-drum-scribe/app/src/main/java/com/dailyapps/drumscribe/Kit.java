package com.dailyapps.drumscribe;

import android.content.SharedPreferences;

/**
 * The listener's model of the player's drum kit: one spectral template per
 * piece, either learned ("taught") from real hits or a generic default built
 * from the synthesiser.
 */
public class Kit {
    public static final int P = Project.TRACKS;
    private static final int D = Analyzer.DIM;

    public final float[][] taughtT = new float[P][];
    public final boolean[] taughtLate = new boolean[P];
    public final int[] taughtHits = new int[P];
    public final boolean[] enabled = new boolean[P];

    private static float[][] defaults;

    public Kit() {
        for (int i = 0; i < P; i++) enabled[i] = i != 2; // rim off by default
    }

    static synchronized float[][] defaults() {
        if (defaults != null) return defaults;
        float[][] d = new float[P][];
        for (int i = 0; i < P; i++) {
            float[] snd = DrumSynth.make(i, 0, 0, 1f, Analyzer.SR);
            Analyzer.Onset o = Analyzer.featuresOf(snd);
            d[i] = normalized(o.feat);
        }
        defaults = d;
        return d;
    }

    /** Scales a feature vector so its attack bands sum to 1. */
    public static float[] normalized(float[] f) {
        float[] o = new float[D];
        double s = 0;
        for (int b = 0; b < Analyzer.BANDS; b++) s += f[b];
        if (s < 1e-9) s = 1;
        for (int i = 0; i < D; i++) o[i] = (float) (f[i] / s);
        return o;
    }

    public float[] template(int i) {
        float[] t = taughtT[i];
        if (t == null) return defaults()[i];
        if (!taughtLate[i]) {
            // fill unknown decay part from the default, scaled to this template's level
            float[] d = defaults()[i];
            float[] m = t.clone();
            for (int k = Analyzer.BANDS; k < D; k++) m[k] = d[k];
            return m;
        }
        return t;
    }

    public int taughtCount() {
        int n = 0;
        for (int i = 0; i < P; i++) if (taughtT[i] != null) n++;
        return n;
    }

    public int enabledCount() {
        int n = 0;
        for (int i = 0; i < P; i++) if (enabled[i]) n++;
        return n;
    }

    /** Learns a template from several isolated hits of the same drum. Returns false if not enough usable hits. */
    public boolean teach(int piece, java.util.List<Analyzer.Onset> hits) {
        if (hits.size() < 2) return false;
        // drop the quietest third if there are many (likely bleed or rattles)
        java.util.List<Analyzer.Onset> use = new java.util.ArrayList<>(hits);
        if (use.size() >= 6) {
            java.util.Collections.sort(use, (x, y) -> Float.compare(y.level, x.level));
            use = use.subList(0, Math.max(3, use.size() * 2 / 3));
        }
        float[] sum = new float[D];
        int lateN = 0;
        for (Analyzer.Onset o : use) {
            float[] n = normalized(o.feat);
            for (int b = 0; b < Analyzer.BANDS; b++) sum[b] += n[b];
            if (o.lateValid) {
                lateN++;
                for (int k = Analyzer.BANDS; k < D; k++) sum[k] += n[k];
            }
        }
        float[] t = new float[D];
        for (int b = 0; b < Analyzer.BANDS; b++) t[b] = sum[b] / use.size();
        if (lateN > 0) for (int k = Analyzer.BANDS; k < D; k++) t[k] = sum[k] / lateN;
        taughtT[piece] = normalized(t);
        // keep late part as averaged (normalized() rescales by attack sum, which is ~1 already)
        if (lateN > 0) for (int k = Analyzer.BANDS; k < D; k++) taughtT[piece][k] = t[k];
        taughtLate[piece] = lateN > 0;
        taughtHits[piece] = use.size();
        return true;
    }

    public void forget(int piece) {
        taughtT[piece] = null;
        taughtLate[piece] = false;
        taughtHits[piece] = 0;
    }

    // ---------------- classification ----------------

    /**
     * Explains one onset as a non-negative mix of the enabled templates.
     * Returns the gain of each piece (0 for absent pieces) and writes each piece's
     * share of the attack energy into share.
     */
    public float[] decompose(Analyzer.Onset o, float[] share) {
        return decompose(o, share, null);
    }

    public float[] decompose(Analyzer.Onset o, float[] share, float[] absShare) {
        float[] x = o.feat;
        int[] idx = new int[P];
        int K = 0;
        for (int i = 0; i < P; i++) if (enabled[i]) idx[K++] = i;
        float[] gains = new float[P];
        if (K == 0) return gains;
        float[][] W = new float[K][];
        for (int k = 0; k < K; k++) W[k] = template(idx[k]);
        int dims = o.lateValid ? D : Analyzer.BANDS;
        double xs = 0;
        for (int b = 0; b < Analyzer.BANDS; b++) xs += x[b];
        if (xs < 1e-9) return gains;
        double[] h = new double[K];
        for (int k = 0; k < K; k++) h[k] = xs / K;
        // precompute W^T x
        double[] wtx = new double[K];
        for (int k = 0; k < K; k++) {
            double s = 0;
            for (int d = 0; d < dims; d++) s += W[k][d] * x[d];
            wtx[k] = s;
        }
        double[][] wtw = new double[K][K];
        for (int a = 0; a < K; a++)
            for (int b = 0; b < K; b++) {
                double s = 0;
                for (int d = 0; d < dims; d++) s += W[a][d] * W[b][d];
                wtw[a][b] = s;
            }
        for (int it = 0; it < 200; it++) {
            for (int k = 0; k < K; k++) {
                double den = 0;
                for (int j = 0; j < K; j++) den += wtw[k][j] * h[j];
                h[k] = h[k] * wtx[k] / (den + 1e-12);
            }
        }
        // share = how much of the sound in this drum's own frequency region it explains
        for (int k = 0; k < K; k++) {
            gains[idx[k]] = (float) h[k];
            if (absShare != null) absShare[idx[k]] = (float) (h[k] / xs);
            if (share == null) continue;
            double num = 0, den = 0;
            for (int d = 0; d < Analyzer.BANDS; d++) {
                double w = W[k][d];
                double recon = 0;
                for (int j = 0; j < K; j++) recon += W[j][d] * h[j];
                double mine = W[k][d] * h[k];
                num += w * mine;
                den += w * Math.max(x[d], recon);
            }
            share[idx[k]] = den > 1e-12 ? (float) (num / den) : 0f;
        }
        return gains;
    }

    /** Pairs that are rarely struck together and are easily confused: keep only the stronger. */
    private static final int[][] EXCLUSIVE = {{3, 4}, {4, 7}, {3, 7}, {1, 2}};

    /** Decides which pieces were hit. threshold = minimum share of the sound (0..1). */
    public boolean[] classify(Analyzer.Onset o, float threshold, float[] gainsOut) {
        float[] share = new float[P];
        float[] abs = new float[P];
        float[] g = decompose(o, share, abs);
        float minAbs = 0.03f + 0.25f * threshold;
        boolean[] hit = new boolean[P];
        int best = -1;
        for (int i = 0; i < P; i++) {
            if (!enabled[i]) continue;
            if (best < 0 || abs[i] > abs[best]) best = i;
            if (share[i] >= threshold + 0.12f && abs[i] >= minAbs) hit[i] = true;
        }
        if (best >= 0) hit[best] = true;
        for (int[] ex : EXCLUSIVE) {
            if (hit[ex[0]] && hit[ex[1]]) {
                if (share[ex[0]] >= share[ex[1]]) hit[ex[1]] = false;
                else hit[ex[0]] = false;
            }
        }
        if (gainsOut != null) System.arraycopy(g, 0, gainsOut, 0, P);
        return hit;
    }

    // ---------------- persistence ----------------

    public void save(SharedPreferences prefs) {
        SharedPreferences.Editor e = prefs.edit();
        int en = 0;
        for (int i = 0; i < P; i++) if (enabled[i]) en |= 1 << i;
        e.putInt("kit_enabled", en);
        for (int i = 0; i < P; i++) {
            if (taughtT[i] == null) {
                e.remove("kit_t" + i);
                continue;
            }
            StringBuilder sb = new StringBuilder();
            sb.append(taughtLate[i] ? 1 : 0).append(',').append(taughtHits[i]);
            for (float v : taughtT[i]) sb.append(',').append(v);
            e.putString("kit_t" + i, sb.toString());
        }
        e.apply();
    }

    public void load(SharedPreferences prefs) {
        int en = prefs.getInt("kit_enabled", -1);
        if (en >= 0) for (int i = 0; i < P; i++) enabled[i] = (en & (1 << i)) != 0;
        for (int i = 0; i < P; i++) {
            String s = prefs.getString("kit_t" + i, null);
            if (s == null) continue;
            try {
                String[] f = s.split(",");
                if (f.length != D + 2) continue;
                float[] t = new float[D];
                for (int k = 0; k < D; k++) t[k] = Float.parseFloat(f[k + 2]);
                taughtT[i] = t;
                taughtLate[i] = "1".equals(f[0]);
                taughtHits[i] = Integer.parseInt(f[1]);
            } catch (Exception ignored) {
                taughtT[i] = null;
            }
        }
    }
}
