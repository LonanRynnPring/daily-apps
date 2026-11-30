package com.dailyapps.doughmath;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/** SharedPreferences-backed persistence for recipes, the bake log and the active bake. */
final class Store {
    private final SharedPreferences p;

    Store(Context c) { p = c.getSharedPreferences("dough", Context.MODE_PRIVATE); }

    Recipe loadCurrent() {
        String s = p.getString("current", null);
        if (s != null) {
            try { return Recipe.fromJson(new JSONObject(s)); } catch (Exception ignored) {}
        }
        return Presets.all().get(0);
    }

    void saveCurrent(Recipe r) { p.edit().putString("current", r.toJson().toString()).apply(); }

    ArrayList<Recipe> recipes() {
        ArrayList<Recipe> list = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p.getString("recipes", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null) list.add(Recipe.fromJson(o));
            }
        } catch (Exception ignored) {}
        return list;
    }

    void saveRecipes(ArrayList<Recipe> list) {
        JSONArray a = new JSONArray();
        for (Recipe r : list) a.put(r.toJson());
        p.edit().putString("recipes", a.toString()).apply();
    }

    JSONArray log() {
        try { return new JSONArray(p.getString("log", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    void saveLog(JSONArray a) { p.edit().putString("log", a.toString()).apply(); }

    JSONObject active() {
        String s = p.getString("active", null);
        if (s == null) return null;
        try { return new JSONObject(s); } catch (Exception e) { return null; }
    }

    void saveActive(JSONObject o) {
        if (o == null) p.edit().remove("active").apply();
        else p.edit().putString("active", o.toString()).apply();
    }

    boolean unitF() { return p.getBoolean("unitF", false); }

    void setUnitF(boolean f) { p.edit().putBoolean("unitF", f).apply(); }

    int lastTab() { return p.getInt("tab", 0); }

    void setLastTab(int t) { p.edit().putInt("tab", t).apply(); }
}
