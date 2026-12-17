package com.dailyapps.vegplot;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Saves the plan as JSON; the same text doubles as the backup format. */
final class Store {
    static String toJson(Plan plan) {
        try {
            JSONObject root = new JSONObject();
            root.put("app", "vegplot");
            root.put("frostMonth", plan.frostMonth);
            root.put("frostDay", plan.frostDay);
            root.put("nextId", plan.nextId);
            JSONArray beds = new JSONArray();
            for (Plan.Bed b : plan.beds) {
                beds.put(new JSONObject().put("id", b.id).put("name", b.name).put("w", b.w).put("h", b.h));
            }
            root.put("beds", beds);
            JSONArray list = new JSONArray();
            for (Plan.Planting p : plan.plantings) {
                list.put(new JSONObject().put("id", p.id).put("bed", p.bed).put("year", p.year)
                        .put("crop", p.crop).put("x", p.x).put("y", p.y).put("w", p.w).put("h", p.h)
                        .put("shift", p.shift).put("done", p.done).put("kg", (double) p.harvested));
            }
            root.put("plantings", list);
            return root.toString();
        } catch (JSONException e) {
            return "";
        }
    }

    /** Returns null if the text is not a Veg Plot backup. */
    static Plan fromJson(String text) {
        try {
            JSONObject root = new JSONObject(text);
            if (!"vegplot".equals(root.optString("app"))) return null;
            Plan plan = new Plan();
            plan.frostMonth = Math.max(1, Math.min(12, root.getInt("frostMonth")));
            plan.frostDay = Math.max(1, Math.min(31, root.getInt("frostDay")));
            plan.nextId = root.getInt("nextId");
            JSONArray beds = root.getJSONArray("beds");
            for (int i = 0; i < beds.length(); i++) {
                JSONObject o = beds.getJSONObject(i);
                Plan.Bed b = new Plan.Bed();
                b.id = o.getInt("id");
                b.name = o.getString("name");
                b.w = Math.max(30, o.getInt("w"));
                b.h = Math.max(30, o.getInt("h"));
                plan.beds.add(b);
            }
            JSONArray list = root.getJSONArray("plantings");
            for (int i = 0; i < list.length(); i++) {
                JSONObject o = list.getJSONObject(i);
                if (Crop.indexOf(o.getString("crop")) < 0) continue;
                Plan.Planting p = new Plan.Planting();
                p.id = o.getInt("id");
                p.bed = o.getInt("bed");
                p.year = o.getInt("year");
                p.crop = o.getString("crop");
                p.x = o.getInt("x");
                p.y = o.getInt("y");
                p.w = o.getInt("w");
                p.h = o.getInt("h");
                p.shift = o.optInt("shift");
                p.done = o.optInt("done");
                p.harvested = (float) o.optDouble("kg", 0);
                plan.plantings.add(p);
            }
            return plan;
        } catch (JSONException e) {
            return null;
        }
    }

    static Plan load(Context c) {
        String text = c.getSharedPreferences("vegplot", Context.MODE_PRIVATE).getString("plan", null);
        Plan plan = text == null ? null : fromJson(text);
        if (plan == null) {
            plan = new Plan();
            plan.addBed("Bed 1", 120, 240);
        }
        return plan;
    }

    static void save(Context c, Plan plan) {
        c.getSharedPreferences("vegplot", Context.MODE_PRIVATE).edit().putString("plan", toJson(plan)).apply();
    }
}
