package com.dailyapps.colourwork;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Saved chart library in SharedPreferences. */
final class Store {
    private final SharedPreferences prefs;

    Store(Context c) {
        prefs = c.getSharedPreferences("library", Context.MODE_PRIVATE);
    }

    List<String> ids() {
        String s = prefs.getString("ids", "");
        List<String> out = new ArrayList<>();
        if (s.length() == 0) return out;
        for (String p : s.split(",")) if (p.length() > 0) out.add(p);
        return out;
    }

    private void saveIds(List<String> ids) {
        StringBuilder sb = new StringBuilder();
        for (String id : ids) {
            if (sb.length() > 0) sb.append(',');
            sb.append(id);
        }
        prefs.edit().putString("ids", sb.toString()).apply();
    }

    Chart load(String id) {
        String s = prefs.getString("c_" + id, null);
        if (s == null) return null;
        try {
            Chart c = Chart.fromJson(new JSONObject(s));
            c.id = id;
            return c;
        } catch (JSONException e) {
            return null;
        }
    }

    List<Chart> all() {
        List<Chart> out = new ArrayList<>();
        for (String id : ids()) {
            Chart c = load(id);
            if (c != null) out.add(c);
        }
        Collections.sort(out, (a, b) -> Long.compare(b.modified, a.modified));
        return out;
    }

    void save(Chart c) {
        if (c.id == null || c.id.length() == 0) c.id = "k" + System.currentTimeMillis();
        c.modified = System.currentTimeMillis();
        List<String> ids = ids();
        if (!ids.contains(c.id)) {
            ids.add(c.id);
            saveIds(ids);
        }
        try {
            prefs.edit().putString("c_" + c.id, c.toJson().toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    void delete(String id) {
        List<String> ids = ids();
        ids.remove(id);
        saveIds(ids);
        prefs.edit().remove("c_" + id).apply();
    }

    String currentId() {
        return prefs.getString("current", null);
    }

    void setCurrent(String id) {
        prefs.edit().putString("current", id).apply();
    }

    int getInt(String k, int def) {
        return prefs.getInt(k, def);
    }

    void putInt(String k, int v) {
        prefs.edit().putInt(k, v).apply();
    }

    boolean getBool(String k, boolean def) {
        return prefs.getBoolean(k, def);
    }

    void putBool(String k, boolean v) {
        prefs.edit().putBoolean(k, v).apply();
    }
}
