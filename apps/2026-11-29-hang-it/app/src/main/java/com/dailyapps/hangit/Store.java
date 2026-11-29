package com.dailyapps.hangit;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Saves wall plans as JSON in SharedPreferences. */
public final class Store {
    private static final String PREFS = "hangit";
    private static final String KEY = "walls";
    private final SharedPreferences sp;

    public Store(Context c) {
        sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public List<Wall> load() {
        List<Wall> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) out.add(fromJson(a.getJSONObject(i)));
        } catch (Exception e) {
            // corrupt data: start fresh
        }
        Collections.sort(out, new Comparator<Wall>() {
            @Override
            public int compare(Wall x, Wall y) { return Long.compare(y.updated, x.updated); }
        });
        return out;
    }

    public void saveAll(List<Wall> walls) {
        JSONArray a = new JSONArray();
        try {
            for (Wall w : walls) a.put(toJson(w));
        } catch (Exception e) {
            return;
        }
        sp.edit().putString(KEY, a.toString()).apply();
    }

    public boolean getBool(String k, boolean def) { return sp.getBoolean(k, def); }
    public void putBool(String k, boolean v) { sp.edit().putBoolean(k, v).apply(); }
    public float getFloat(String k, float def) { return sp.getFloat(k, def); }
    public void putFloat(String k, float v) { sp.edit().putFloat(k, v).apply(); }

    public static JSONObject toJson(Wall w) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", w.id); o.put("name", w.name);
        o.put("wallW", w.wallW); o.put("wallH", w.wallH); o.put("inch", w.inch);
        o.put("mode", w.mode); o.put("gap", w.gap); o.put("align", w.align); o.put("cols", w.cols);
        o.put("stairRise", w.stairRise); o.put("anchor", w.anchor); o.put("centreH", w.centreH);
        o.put("groupX", w.groupX); o.put("furniture", w.furniture); o.put("furnW", w.furnW);
        o.put("furnH", w.furnH); o.put("furnGap", w.furnGap); o.put("fromCeiling", w.fromCeiling);
        o.put("doneMask", w.doneMask); o.put("updated", w.updated);
        JSONArray fa = new JSONArray();
        for (Frame f : w.frames) {
            JSONObject j = new JSONObject();
            j.put("label", f.label); j.put("w", f.w); j.put("h", f.h); j.put("hanger", f.hanger);
            j.put("drop", f.drop); j.put("ring", f.ringSpacing); j.put("color", f.color);
            j.put("x", f.x); j.put("top", f.top);
            fa.put(j);
        }
        o.put("frames", fa);
        return o;
    }

    public static Wall fromJson(JSONObject o) throws Exception {
        Wall w = new Wall();
        w.id = o.optString("id", w.id); w.name = o.optString("name", w.name);
        w.wallW = o.optDouble("wallW", w.wallW); w.wallH = o.optDouble("wallH", w.wallH);
        w.inch = o.optBoolean("inch", false); w.mode = o.optInt("mode", 0);
        w.gap = o.optDouble("gap", w.gap); w.align = o.optInt("align", 0); w.cols = o.optInt("cols", 3);
        w.stairRise = o.optDouble("stairRise", w.stairRise); w.anchor = o.optInt("anchor", 0);
        w.centreH = o.optDouble("centreH", w.centreH); w.groupX = o.optDouble("groupX", w.wallW / 2);
        w.furniture = o.optBoolean("furniture", false); w.furnW = o.optDouble("furnW", w.furnW);
        w.furnH = o.optDouble("furnH", w.furnH); w.furnGap = o.optDouble("furnGap", w.furnGap);
        w.fromCeiling = o.optBoolean("fromCeiling", false);
        w.doneMask = o.optLong("doneMask", 0); w.updated = o.optLong("updated", w.updated);
        JSONArray fa = o.optJSONArray("frames");
        if (fa != null) {
            for (int i = 0; i < fa.length(); i++) {
                JSONObject j = fa.getJSONObject(i);
                Frame f = new Frame();
                f.label = j.optString("label", "Frame"); f.w = j.optDouble("w", 400); f.h = j.optDouble("h", 500);
                f.hanger = j.optInt("hanger", 0); f.drop = j.optDouble("drop", 80);
                f.ringSpacing = j.optDouble("ring", 250); f.color = j.optInt("color", 0xFF3B2F2A);
                f.x = j.optDouble("x", 0); f.top = j.optDouble("top", 0);
                w.frames.add(f);
            }
        }
        return w;
    }
}
