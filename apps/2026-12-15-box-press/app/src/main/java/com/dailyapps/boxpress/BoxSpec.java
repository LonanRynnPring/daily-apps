package com.dailyapps.boxpress;

import org.json.JSONException;
import org.json.JSONObject;

/** Everything the user chose about one design. All lengths are millimetres. */
public class BoxSpec {
    public static final int TUCK = 0;
    public static final int TRAY = 1;
    public static final int MATCHBOX = 2;
    public static final int HEX = 3;
    public static final int PYRAMID = 4;

    public static final String[] TYPE_NAMES = {"Tuck box", "Tray", "Matchbox", "Hexagon", "Pyramid"};

    public int type = TUCK;
    /** Object (contents) size. For the hexagon, length is the width across the flats. */
    public float length = 60, width = 25, height = 90;
    public float clearance = 1.5f;
    public boolean lid = true;
    public boolean doubleWall = true;
    public int colour = 0;
    public int pattern = 1;
    public String label = "For you";
    public String name = "";

    public BoxSpec copy() {
        return fromJson(toJson());
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("type", type);
            o.put("length", length);
            o.put("width", width);
            o.put("height", height);
            o.put("clearance", clearance);
            o.put("lid", lid);
            o.put("doubleWall", doubleWall);
            o.put("colour", colour);
            o.put("pattern", pattern);
            o.put("label", label);
            o.put("name", name);
        } catch (JSONException ignored) {
            // Only finite numbers and strings are stored.
        }
        return o;
    }

    public static BoxSpec fromJson(JSONObject o) {
        BoxSpec s = new BoxSpec();
        if (o == null) return s;
        s.type = Math.max(0, Math.min(TYPE_NAMES.length - 1, o.optInt("type", s.type)));
        s.length = clamp((float) o.optDouble("length", s.length));
        s.width = clamp((float) o.optDouble("width", s.width));
        s.height = clamp((float) o.optDouble("height", s.height));
        s.clearance = (float) o.optDouble("clearance", s.clearance);
        s.lid = o.optBoolean("lid", s.lid);
        s.doubleWall = o.optBoolean("doubleWall", s.doubleWall);
        s.colour = o.optInt("colour", s.colour);
        s.pattern = o.optInt("pattern", s.pattern);
        s.label = o.optString("label", s.label);
        s.name = o.optString("name", s.name);
        return s;
    }

    public static float clamp(float v) {
        if (Float.isNaN(v)) return 50;
        return Math.max(8, Math.min(600, v));
    }
}
