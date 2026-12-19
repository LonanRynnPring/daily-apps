package com.dailyapps.studscout;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A saved wall scan plus the analysis that finds peaks in it. */
class Scan {
    static final int N = 200;
    String name;
    long ts;
    float lenCm;
    float[] mags = new float[N];

    // ---- analysis ----
    float[] deviation() {
        float[] s = mags.clone();
        Arrays.sort(s);
        float med = s[s.length / 2];
        float[] d = new float[mags.length];
        for (int i = 0; i < d.length; i++) d[i] = Math.abs(mags[i] - med);
        return smooth(smooth(d));
    }

    static float[] smooth(float[] d) {
        float[] o = new float[d.length];
        for (int i = 0; i < d.length; i++) {
            float a = d[Math.max(0, i - 1)], b = d[i], c = d[Math.min(d.length - 1, i + 1)];
            o[i] = (a + 2 * b + c) / 4f;
        }
        return o;
    }

    /** Returns peaks as {fraction along the wall 0..1, height in uT}. */
    static List<float[]> peaks(float[] d) {
        List<float[]> out = new ArrayList<float[]>();
        int n = d.length;
        if (n < 8) return out;
        float[] s = d.clone();
        Arrays.sort(s);
        float mad = s[n / 2] * 1.4826f;
        float max = s[n - 1];
        float thr = Math.max(1.0f, Math.max(4f * mad, 0.3f * max));
        int w = Math.max(3, (int) (n * 0.03f));
        for (int i = 1; i < n - 1; i++) {
            if (d[i] < thr) continue;
            boolean top = true;
            for (int j = Math.max(0, i - w); j <= Math.min(n - 1, i + w); j++) {
                if (d[j] > d[i] || (d[j] == d[i] && j < i)) { top = false; break; }
            }
            if (!top) continue;
            float a = d[i - 1], b = d[i], c = d[i + 1];
            float den = a - 2 * b + c;
            float off = Math.abs(den) < 1e-6f ? 0 : 0.5f * (a - c) / den;
            if (off > 0.5f) off = 0.5f;
            if (off < -0.5f) off = -0.5f;
            out.add(new float[]{(i + off) / (n - 1), b});
        }
        return out;
    }

    List<float[]> peaks() { return peaks(deviation()); }

    static final float[] STD_CM = {30.48f, 40.0f, 40.64f, 45.0f, 60.0f, 60.96f};
    static final String[] STD_NAME = {"12 in (305 mm)", "400 mm", "16 in (406 mm)", "450 mm",
            "600 mm", "24 in (610 mm)"};

    /** Median spacing in cm between peaks, or 0 if fewer than two peaks. */
    static float medianSpacing(List<float[]> p, float lenCm) {
        if (p.size() < 2) return 0;
        float[] g = new float[p.size() - 1];
        for (int i = 0; i < g.length; i++) g[i] = (p.get(i + 1)[0] - p.get(i)[0]) * lenCm;
        Arrays.sort(g);
        return g[g.length / 2];
    }

    static String spacingName(float sp) {
        if (sp <= 0) return null;
        int best = -1;
        float bd = 0.08f;
        for (int i = 0; i < STD_CM.length; i++) {
            float r = Math.abs(sp - STD_CM[i]) / STD_CM[i];
            if (r < bd) { bd = r; best = i; }
        }
        return best < 0 ? null : STD_NAME[best];
    }

    // ---- recording ----
    static float[] resample(List<Float> v, List<Long> t) {
        float[] o = new float[N];
        int n = v.size();
        if (n == 0) return o;
        if (n == 1) { Arrays.fill(o, v.get(0)); return o; }
        long t0 = t.get(0), t1 = t.get(n - 1);
        double span = Math.max(1, t1 - t0);
        int k = 0;
        for (int i = 0; i < N; i++) {
            double tt = t0 + span * i / (N - 1);
            while (k < n - 2 && t.get(k + 1) < tt) k++;
            long ta = t.get(k), tb = t.get(k + 1);
            double f = tb == ta ? 0 : (tt - ta) / (double) (tb - ta);
            if (f < 0) f = 0;
            if (f > 1) f = 1;
            o[i] = (float) (v.get(k) + (v.get(k + 1) - v.get(k)) * f);
        }
        return o;
    }

    // ---- storage ----
    static List<Scan> load(SharedPreferences sp) {
        List<Scan> out = new ArrayList<Scan>();
        try {
            JSONArray a = new JSONArray(sp.getString("scans", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Scan s = new Scan();
                s.name = o.getString("name");
                s.ts = o.getLong("ts");
                s.lenCm = (float) o.getDouble("len");
                JSONArray m = o.getJSONArray("m");
                for (int j = 0; j < N && j < m.length(); j++) s.mags[j] = (float) m.getDouble(j);
                out.add(s);
            }
        } catch (Exception e) {
            // ignore corrupt data
        }
        return out;
    }

    static void save(SharedPreferences sp, List<Scan> list) {
        try {
            JSONArray a = new JSONArray();
            for (Scan s : list) {
                JSONObject o = new JSONObject();
                o.put("name", s.name);
                o.put("ts", s.ts);
                o.put("len", s.lenCm);
                JSONArray m = new JSONArray();
                for (float f : s.mags) m.put(Math.round(f * 100f) / 100.0);
                o.put("m", m);
                a.put(o);
            }
            sp.edit().putString("scans", a.toString()).apply();
        } catch (Exception e) {
            // ignore
        }
    }
}
