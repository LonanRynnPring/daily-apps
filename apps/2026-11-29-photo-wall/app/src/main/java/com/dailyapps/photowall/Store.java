package com.dailyapps.photowall;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Saves walls as JSON in SharedPreferences (photos live as files, see Photos). */
public final class Store {
    private final SharedPreferences sp;

    public Store(Context c) {
        sp = c.getSharedPreferences("photowall", Context.MODE_PRIVATE);
    }

    public List<Wall> load() {
        List<Wall> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("walls", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(fromJson(a.getJSONObject(i)));
        } catch (Exception e) {
            // start fresh
        }
        Collections.sort(out, new Comparator<Wall>() {
            @Override
            public int compare(Wall x, Wall y) { return Long.compare(y.updated, x.updated); }
        });
        return out;
    }

    public void saveAll(List<Wall> walls) {
        try {
            JSONArray a = new JSONArray();
            for (Wall w : walls) a.put(toJson(w));
            sp.edit().putString("walls", a.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public boolean getBool(String k, boolean d) { return sp.getBoolean(k, d); }
    public void putBool(String k, boolean v) { sp.edit().putBoolean(k, v).apply(); }

    public static JSONObject toJson(Wall w) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", w.id); o.put("name", w.name); o.put("wallW", w.wallW); o.put("wallH", w.wallH);
        o.put("bg", w.bg); o.put("color", w.color); o.put("pattern", w.pattern); o.put("bgPhoto", w.bgPhoto);
        o.put("floor", w.floor); o.put("furniture", w.furniture); o.put("lights", w.lights); o.put("inch", w.inch);
        o.put("updated", w.updated);
        JSONArray a = new JSONArray();
        for (Item it : w.items) {
            JSONObject j = new JSONObject();
            j.put("photo", it.photo); j.put("x", it.x); j.put("y", it.y); j.put("w", it.w); j.put("h", it.h);
            j.put("style", it.style); j.put("mat", it.mat); j.put("matColor", it.matColor);
            j.put("zoom", it.zoom); j.put("px", it.px); j.put("py", it.py); j.put("rot", it.rot); j.put("filter", it.filter);
            a.put(j);
        }
        o.put("items", a);
        return o;
    }

    public static Wall fromJson(JSONObject o) throws Exception {
        Wall w = new Wall();
        w.id = o.optString("id", w.id); w.name = o.optString("name", w.name);
        w.wallW = o.optDouble("wallW", w.wallW); w.wallH = o.optDouble("wallH", w.wallH);
        w.bg = o.optInt("bg", 0); w.color = o.optInt("color", w.color); w.pattern = o.optInt("pattern", 0);
        w.bgPhoto = o.optString("bgPhoto", ""); w.floor = o.optInt("floor", 0); w.furniture = o.optInt("furniture", 0);
        w.lights = o.optBoolean("lights", false); w.inch = o.optBoolean("inch", false);
        w.updated = o.optLong("updated", w.updated);
        JSONArray a = o.optJSONArray("items");
        if (a != null) {
            for (int i = 0; i < a.length(); i++) {
                JSONObject j = a.getJSONObject(i);
                Item it = new Item();
                it.photo = j.optString("photo", ""); it.x = j.optDouble("x", 1500); it.y = j.optDouble("y", 1450);
                it.w = j.optDouble("w", 400); it.h = j.optDouble("h", 500); it.style = j.optInt("style", 1);
                it.mat = j.optDouble("mat", 0); it.matColor = j.optInt("matColor", 0xFFFAF8F3);
                it.zoom = j.optDouble("zoom", 1); it.px = j.optDouble("px", 0); it.py = j.optDouble("py", 0);
                it.rot = j.optInt("rot", 0); it.filter = j.optInt("filter", 0);
                w.items.add(it);
            }
        }
        return w;
    }

    public static Wall duplicate(Wall w) {
        try {
            Wall c = fromJson(toJson(w));
            c.id = String.valueOf(System.currentTimeMillis());
            c.name = w.name + " copy";
            c.updated = System.currentTimeMillis();
            return c;
        } catch (Exception e) {
            return Arrange.template(0, w.inch);
        }
    }
}
