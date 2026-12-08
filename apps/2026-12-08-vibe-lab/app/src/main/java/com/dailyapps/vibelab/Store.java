package com.dailyapps.vibelab;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Locale;

/** Saved measurements kept in SharedPreferences as JSON. */
final class Store {
    static final class Rec {
        String name;
        long time;
        double peakF;
        double peakA;
        double rms;
        String axis;
        double nyq;
        float[] pts;

        String summary() {
            return String.format(Locale.US, "%.1f Hz = %.0f rpm  |  peak %s mg  |  rms %s mg  |  %s",
                    peakF, peakF * 60, Analyzer.mg(peakA), Analyzer.mg(rms), axis);
        }
    }

    private final SharedPreferences sp;
    private final ArrayList<Rec> list = new ArrayList<>();

    Store(Context c) {
        sp = c.getSharedPreferences("vibelab", Context.MODE_PRIVATE);
        load();
    }

    ArrayList<Rec> all() {
        return list;
    }

    private void load() {
        list.clear();
        try {
            JSONArray a = new JSONArray(sp.getString("records", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Rec r = new Rec();
                r.name = o.getString("n");
                r.time = o.getLong("t");
                r.peakF = o.getDouble("pf");
                r.peakA = o.getDouble("pa");
                r.rms = o.getDouble("rms");
                r.axis = o.getString("ax");
                r.nyq = o.getDouble("nyq");
                JSONArray s = o.getJSONArray("s");
                r.pts = new float[s.length()];
                for (int k = 0; k < r.pts.length; k++) r.pts[k] = (float) s.getDouble(k);
                list.add(r);
            }
        } catch (Exception e) {
            // ignore corrupt data
        }
    }

    void save() {
        try {
            JSONArray a = new JSONArray();
            for (Rec r : list) {
                JSONObject o = new JSONObject();
                o.put("n", r.name);
                o.put("t", r.time);
                o.put("pf", r.peakF);
                o.put("pa", r.peakA);
                o.put("rms", r.rms);
                o.put("ax", r.axis);
                o.put("nyq", r.nyq);
                JSONArray s = new JSONArray();
                for (float f : r.pts) s.put(Math.round(f * 1000.0) / 1000.0);
                o.put("s", s);
                a.put(o);
            }
            sp.edit().putString("records", a.toString()).apply();
        } catch (Exception e) {
            // ignore
        }
    }

    void add(Rec r) {
        list.add(0, r);
        save();
    }

    void remove(Rec r) {
        list.remove(r);
        save();
    }
}
