package com.dailyapps.drinklog;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

class Entry {
    String name;
    float ml, abv;
    int count = 1;
    int day;      // yyyyMMdd
    long ts;

    float units() { return count * ml * abv / 1000f; }
}

class Store {
    static final String[] DOW = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
    static final String[] MON = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
    static final float DAY_LIMIT = 2f;
    static final int DAYS_PER_WEEK = 2;

    final List<Entry> entries = new ArrayList<Entry>();
    private final SharedPreferences sp;

    Store(SharedPreferences sp) {
        this.sp = sp;
        try {
            JSONArray a = new JSONArray(sp.getString("entries", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Entry e = new Entry();
                e.name = o.getString("n");
                e.ml = (float) o.getDouble("ml");
                e.abv = (float) o.getDouble("abv");
                e.count = o.optInt("c", 1);
                e.day = o.getInt("d");
                e.ts = o.optLong("ts", 0);
                entries.add(e);
            }
        } catch (Exception ex) {
            // ignore corrupt data
        }
        sort();
    }

    void sort() {
        Collections.sort(entries, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) {
                if (a.day != b.day) return b.day - a.day;
                return Long.compare(b.ts, a.ts);
            }
        });
    }

    void save() {
        try {
            JSONArray a = new JSONArray();
            for (Entry e : entries) {
                JSONObject o = new JSONObject();
                o.put("n", e.name);
                o.put("ml", e.ml);
                o.put("abv", e.abv);
                o.put("c", e.count);
                o.put("d", e.day);
                o.put("ts", e.ts);
                a.put(o);
            }
            sp.edit().putString("entries", a.toString()).apply();
        } catch (Exception ex) {
            // ignore
        }
    }

    void add(Entry e) { entries.add(e); sort(); save(); }

    void remove(Entry e) { entries.remove(e); save(); }

    float unitsOn(int day) {
        float t = 0;
        for (Entry e : entries) if (e.day == day) t += e.units();
        return t;
    }

    /** Days with any drinking in the Monday-Sunday week containing day. */
    int drinkingDaysInWeek(int day) {
        int ws = addDays(day, -dow(day));
        int n = 0;
        for (int i = 0; i < 7; i++) if (unitsOn(addDays(ws, i)) > 0.0001f) n++;
        return n;
    }

    float unitsInWeek(int day) {
        int ws = addDays(day, -dow(day));
        float t = 0;
        for (int i = 0; i < 7; i++) t += unitsOn(addDays(ws, i));
        return t;
    }

    /** Is this day outside the plan: over 2 units, or a 3rd+ drinking day that week. */
    boolean overPlan(int day) {
        float u = unitsOn(day);
        if (u <= 0.0001f) return false;
        if (u > DAY_LIMIT + 0.05f) return true;
        int ws = addDays(day, -dow(day));
        int rank = 0;
        for (int i = 0; i < 7; i++) {
            int d = addDays(ws, i);
            if (unitsOn(d) > 0.0001f) {
                rank++;
                if (d == day) return rank > DAYS_PER_WEEK;
            }
        }
        return false;
    }

    // ---- dates ----
    static Calendar cal(int ymd) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(ymd / 10000, (ymd / 100) % 100 - 1, ymd % 100, 12, 0, 0);
        return c;
    }

    static int ymd(Calendar c) {
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH);
    }

    static int today() { return ymd(Calendar.getInstance()); }

    static int addDays(int ymd, int n) {
        Calendar c = cal(ymd);
        c.add(Calendar.DAY_OF_MONTH, n);
        return ymd(c);
    }

    /** Monday = 0. */
    static int dow(int ymd) { return (cal(ymd).get(Calendar.DAY_OF_WEEK) + 5) % 7; }

    static String label(int ymd) {
        return DOW[dow(ymd)] + " " + (ymd % 100) + " " + MON[(ymd / 100) % 100 - 1];
    }

    static String fmt(float u) { return String.format(Locale.US, "%.1f", u); }

    String shareText() {
        StringBuilder sb = new StringBuilder("Drink log\n");
        Map<Integer, Float> tot = new HashMap<Integer, Float>();
        int last = -1;
        for (Entry e : entries) {
            if (e.day != last) {
                last = e.day;
                sb.append("\n").append(label(e.day)).append(" - ").append(fmt(unitsOn(e.day))).append(" units\n");
            }
            sb.append("  ").append(e.name);
            if (e.count > 1) sb.append(" x").append(e.count);
            sb.append(", ").append(Math.round(e.ml)).append(" ml, ").append(fmt(e.abv)).append("%, ")
                    .append(fmt(e.units())).append(" units\n");
        }
        return sb.toString();
    }
}
