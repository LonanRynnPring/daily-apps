package com.dailyapps.cutlist;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class Store {
    private final SharedPreferences prefs;
    final List<Model.Project> projects = new ArrayList<>();
    final List<Model.Stock> rack = new ArrayList<>();

    Store(Context c) {
        prefs = c.getSharedPreferences("cutlist", Context.MODE_PRIVATE);
        load();
    }

    private void load() {
        String data = prefs.getString("data", null);
        if (data == null) {
            projects.add(Model.template(4));
            projects.add(Model.template(5));
            return;
        }
        try {
            JSONObject o = new JSONObject(data);
            JSONArray pa = o.getJSONArray("projects"), ra = o.getJSONArray("rack");
            for (int i = 0; i < pa.length(); i++) projects.add(Model.Project.from(pa.getJSONObject(i)));
            for (int i = 0; i < ra.length(); i++) rack.add(Model.Stock.from(ra.getJSONObject(i)));
        } catch (JSONException e) {
            prefs.edit().putString("broken", data).apply();
        }
    }

    void save() {
        try {
            JSONArray pa = new JSONArray(), ra = new JSONArray();
            for (Model.Project p : projects) pa.put(p.json());
            for (Model.Stock s : rack) ra.put(s.json());
            prefs.edit().putString("data", new JSONObject().put("projects", pa).put("rack", ra).toString()).apply();
        } catch (JSONException e) {
            // Only non-finite numbers can fail, and input parsing rejects those.
        }
    }
}
