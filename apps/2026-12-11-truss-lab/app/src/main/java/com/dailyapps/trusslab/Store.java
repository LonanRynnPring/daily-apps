package com.dailyapps.trusslab;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.Charset;
import java.util.ArrayList;

/** Saves designs as JSON in SharedPreferences. */
public class Store {
    private static final String PREFIX = "TRUSS1:";
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private final SharedPreferences prefs;

    public Store(Context c) {
        prefs = c.getSharedPreferences("truss", Context.MODE_PRIVATE);
    }

    public static String toJson(Model m) {
        try {
            JSONObject o = new JSONObject();
            o.put("name", m.name);
            o.put("self", m.selfWeight);
            o.put("sf", m.safety);
            o.put("sec", m.section);
            o.put("grid", m.grid);
            o.put("cart", m.cart);
            JSONArray js = new JSONArray();
            for (Model.Joint j : m.joints) {
                js.put(new JSONArray().put(j.x).put(j.y).put(j.support).put(j.fx).put(j.fy));
            }
            o.put("j", js);
            JSONArray ms = new JSONArray();
            for (Model.Member mb : m.members) {
                ms.put(new JSONArray().put(mb.a).put(mb.b).put(mb.section));
            }
            o.put("m", ms);
            return o.toString();
        } catch (JSONException e) {
            return "{}";
        }
    }

    /** Returns null if the text is not a valid design. */
    public static Model fromJson(String text) {
        try {
            JSONObject o = new JSONObject(text);
            Model m = new Model();
            m.name = o.optString("name", "My truss");
            m.selfWeight = o.optBoolean("self", true);
            m.safety = Math.max(1, Math.min(10, o.optDouble("sf", 1.5)));
            m.section = clampSection(o.optInt("sec", 3));
            m.grid = Math.max(0.05, Math.min(5, o.optDouble("grid", 0.5)));
            m.cart = Math.max(0, Math.min(10000, o.optDouble("cart", 10)));
            JSONArray js = o.getJSONArray("j");
            if (js.length() > 150) return null;
            for (int i = 0; i < js.length(); i++) {
                JSONArray a = js.getJSONArray(i);
                int n = m.addJoint(a.getDouble(0), a.getDouble(1));
                Model.Joint j = m.joints.get(n);
                j.support = Math.max(0, Math.min(3, a.getInt(2)));
                j.fx = a.getDouble(3);
                j.fy = a.getDouble(4);
            }
            JSONArray ms = o.getJSONArray("m");
            if (ms.length() > 400) return null;
            for (int i = 0; i < ms.length(); i++) {
                JSONArray a = ms.getJSONArray(i);
                int p = a.getInt(0), q = a.getInt(1);
                if (p < 0 || q < 0 || p >= m.joints.size() || q >= m.joints.size()) return null;
                if (m.addMember(p, q)) {
                    m.members.get(m.members.size() - 1).section = clampSection(a.getInt(2));
                }
            }
            return m;
        } catch (JSONException e) {
            return null;
        }
    }

    private static int clampSection(int s) {
        return Math.max(0, Math.min(Model.SECTIONS.length - 1, s));
    }

    public static String toCode(Model m) {
        return PREFIX + Base64.encodeToString(toJson(m).getBytes(UTF8), Base64.NO_WRAP);
    }

    public static Model fromCode(String code) {
        int at = code.indexOf(PREFIX);
        if (at < 0) return null;
        String body = code.substring(at + PREFIX.length()).trim().split("\\s+")[0];
        try {
            return fromJson(new String(Base64.decode(body, Base64.DEFAULT), UTF8));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public Model current() {
        String s = prefs.getString("current", null);
        Model m = s == null ? null : fromJson(s);
        return m != null ? m : Presets.make(0);
    }

    public void setCurrent(Model m) {
        prefs.edit().putString("current", toJson(m)).apply();
    }

    public boolean labels() {
        return prefs.getBoolean("labels", true);
    }

    public void setLabels(boolean on) {
        prefs.edit().putBoolean("labels", on).apply();
    }

    public ArrayList<Model> library() {
        ArrayList<Model> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs.getString("library", "[]"));
            for (int i = 0; i < a.length(); i++) {
                Model m = fromJson(a.getString(i));
                if (m != null) out.add(m);
            }
        } catch (JSONException ignored) {
            // A corrupt library just shows as empty.
        }
        return out;
    }

    public void setLibrary(ArrayList<Model> list) {
        JSONArray a = new JSONArray();
        for (Model m : list) a.put(toJson(m));
        prefs.edit().putString("library", a.toString()).apply();
    }
}
