package com.dailyapps.standoff;

import android.content.Context;
import android.content.SharedPreferences;

final class Store {
    private final SharedPreferences p;

    Store(Context c) {
        p = c.getSharedPreferences("standoff", Context.MODE_PRIVATE);
    }

    int getInt(String k, int d) { return p.getInt(k, d); }
    long getLong(String k, long d) { return p.getLong(k, d); }
    boolean getBool(String k, boolean d) { return p.getBoolean(k, d); }
    void putInt(String k, int v) { p.edit().putInt(k, v).apply(); }
    void putLong(String k, long v) { p.edit().putLong(k, v).apply(); }
    void putBool(String k, boolean v) { p.edit().putBoolean(k, v).apply(); }

    void resetStats() {
        p.edit().remove("rounds").remove("winsBlue").remove("winsPink").remove("soloRuns")
                .remove("longestDuel").remove("soloBest").remove("totalMs").apply();
    }
}
