package com.dailyapps.clinometer;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class Store {
    private final SharedPreferences p;

    public Store(Context c) {
        p = c.getSharedPreferences("clinometer", Context.MODE_PRIVATE);
    }

    public boolean imperial() { return p.getBoolean("imp", false); }
    public void setImperial(boolean v) { p.edit().putBoolean("imp", v).apply(); }

    /** eye height in metres */
    public double eyeH() { return Double.longBitsToDouble(p.getLong("eye", Double.doubleToLongBits(1.6))); }
    public void setEyeH(double m) { p.edit().putLong("eye", Double.doubleToLongBits(m)).apply(); }

    /** zero offset in degrees */
    public double offset() { return Double.longBitsToDouble(p.getLong("off", Double.doubleToLongBits(0.0))); }
    public void setOffset(double d) { p.edit().putLong("off", Double.doubleToLongBits(d)).apply(); }

    /** 0 = top end of phone, 1 = right side of phone */
    public int axis() { return p.getInt("axis", 0); }
    public void setAxis(int a) { p.edit().putInt("axis", a).apply(); }

    public JSONArray log() {
        try {
            return new JSONArray(p.getString("log", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    public void add(String type, String title, String main, String detail) {
        try {
            JSONArray a = log();
            JSONObject o = new JSONObject();
            o.put("t", System.currentTimeMillis());
            o.put("type", type);
            o.put("title", title);
            o.put("main", main);
            o.put("detail", detail);
            a.put(o);
            p.edit().putString("log", a.toString()).apply();
        } catch (JSONException e) {
            // ignore
        }
    }

    public void remove(int idx) {
        JSONArray a = log();
        a.remove(idx);
        p.edit().putString("log", a.toString()).apply();
    }

    public void clearLog() { p.edit().putString("log", "[]").apply(); }
}
