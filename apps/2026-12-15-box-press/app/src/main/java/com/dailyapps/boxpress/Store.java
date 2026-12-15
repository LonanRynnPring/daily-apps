package com.dailyapps.boxpress;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Current design, settings and the saved library. */
public class Store {
    private final SharedPreferences prefs;

    public Store(Context c) {
        prefs = c.getSharedPreferences("boxpress", Context.MODE_PRIVATE);
    }

    public BoxSpec current() {
        try {
            return BoxSpec.fromJson(new JSONObject(prefs.getString("current", "{}")));
        } catch (JSONException e) {
            return new BoxSpec();
        }
    }

    public void setCurrent(BoxSpec s) {
        prefs.edit().putString("current", s.toJson().toString()).apply();
    }

    public List<BoxSpec> library() {
        List<BoxSpec> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs.getString("library", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(BoxSpec.fromJson(a.optJSONObject(i)));
        } catch (JSONException ignored) {
            // A damaged library reads as empty.
        }
        return out;
    }

    public void setLibrary(List<BoxSpec> list) {
        JSONArray a = new JSONArray();
        for (BoxSpec s : list) a.put(s.toJson());
        prefs.edit().putString("library", a.toString()).apply();
    }

    public int paper() {
        return prefs.getInt("paper", 0);
    }

    public void setPaper(int p) {
        prefs.edit().putInt("paper", p).apply();
    }

    public boolean inches() {
        return prefs.getBoolean("inches", false);
    }

    public void setInches(boolean b) {
        prefs.edit().putBoolean("inches", b).apply();
    }

    public boolean printColour() {
        return prefs.getBoolean("colour", true);
    }

    public void setPrintColour(boolean b) {
        prefs.edit().putBoolean("colour", b).apply();
    }
}
