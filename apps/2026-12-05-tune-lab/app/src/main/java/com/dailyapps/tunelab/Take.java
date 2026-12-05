package com.dailyapps.tunelab;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** One recorded practice take: per-note intonation statistics. */
public final class Take {
    public long time;
    public int durSec;
    public String label = "";
    public final int[] n = new int[12];
    public final double[] sum = new double[12];
    public final double[] sumAbs = new double[12];
    public final int[] inTune = new int[12];

    public void add(int pc, double cents, float tol) {
        pc = Music.mod12(pc);
        n[pc]++;
        sum[pc] += cents;
        sumAbs[pc] += Math.abs(cents);
        if (Math.abs(cents) <= tol * 2 + 3) inTune[pc]++;
    }

    public void addAll(Take o) {
        for (int i = 0; i < 12; i++) {
            n[i] += o.n[i];
            sum[i] += o.sum[i];
            sumAbs[i] += o.sumAbs[i];
            inTune[i] += o.inTune[i];
        }
        durSec += o.durSec;
    }

    public int total() {
        int t = 0;
        for (int v : n) t += v;
        return t;
    }

    public double inTunePct() {
        int t = total();
        if (t == 0) return 0;
        int k = 0;
        for (int v : inTune) k += v;
        return 100.0 * k / t;
    }

    public double meanAbs() {
        int t = total();
        if (t == 0) return 0;
        double s = 0;
        for (double v : sumAbs) s += v;
        return s / t;
    }

    public double meanSigned() {
        int t = total();
        if (t == 0) return 0;
        double s = 0;
        for (double v : sum) s += v;
        return s / t;
    }

    public double mean(int pc) { return n[pc] == 0 ? 0 : sum[pc] / n[pc]; }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("t", time);
        o.put("d", durSec);
        o.put("l", label);
        JSONArray a = new JSONArray();
        for (int i = 0; i < 12; i++) {
            a.put(n[i]);
            a.put(Math.round(sum[i] * 10) / 10.0);
            a.put(Math.round(sumAbs[i] * 10) / 10.0);
            a.put(inTune[i]);
        }
        o.put("s", a);
        return o;
    }

    public static Take fromJson(JSONObject o) throws JSONException {
        Take t = new Take();
        t.time = o.optLong("t");
        t.durSec = o.optInt("d");
        t.label = o.optString("l", "");
        JSONArray a = o.optJSONArray("s");
        if (a != null && a.length() >= 48) {
            for (int i = 0; i < 12; i++) {
                t.n[i] = a.getInt(i * 4);
                t.sum[i] = a.getDouble(i * 4 + 1);
                t.sumAbs[i] = a.getDouble(i * 4 + 2);
                t.inTune[i] = a.getInt(i * 4 + 3);
            }
        }
        return t;
    }

    public static List<Take> parseList(String s) {
        List<Take> out = new ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        try {
            JSONArray a = new JSONArray(s);
            for (int i = 0; i < a.length(); i++) out.add(fromJson(a.getJSONObject(i)));
        } catch (JSONException ignored) { }
        return out;
    }

    public static String toList(List<Take> list) {
        JSONArray a = new JSONArray();
        try {
            for (Take t : list) a.put(t.toJson());
        } catch (JSONException ignored) { }
        return a.toString();
    }
}
