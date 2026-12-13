package com.dailyapps.tiltmaze;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;

/** Everything that is remembered between sessions. */
public class Store {
    private final SharedPreferences p;

    public Store(Context context) {
        p = context.getSharedPreferences("tiltmaze", Context.MODE_PRIVATE);
    }

    /** Highest level open to play. The old version saved this as "best" too. */
    public int unlocked() {
        return Math.max(1, p.getInt("best", 1));
    }

    public int stars(int level) {
        return p.getInt("stars_" + level, 0);
    }

    public int totalStars() {
        int total = 0;
        for (int i = 1; i <= unlocked(); i++) {
            total += Integer.bitCount(stars(i));
        }
        return total;
    }

    public float bestTime(int level) {
        return p.getFloat("time_" + level, 0f);
    }

    public String ghost(int level) {
        return p.getString("ghost_" + level, "");
    }

    /** Saves a finished campaign level. True if it was a new best time. */
    public boolean finish(int level, int stars, float time, String ghost) {
        SharedPreferences.Editor e = p.edit();
        e.putInt("stars_" + level, stars(level) | stars);
        e.putInt("best", Math.max(unlocked(), level + 1));
        float old = bestTime(level);
        boolean better = old == 0f || time < old;
        if (better) {
            e.putFloat("time_" + level, time);
            e.putString("ghost_" + level, ghost);
        }
        e.apply();
        return better && old != 0f;
    }

    public static int date(int daysAgo) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, -daysAgo);
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100
                + c.get(Calendar.DAY_OF_MONTH);
    }

    public float dailyTime(int date) {
        return p.getFloat("daily_" + date, 0f);
    }

    public String dailyGhost(int date) {
        return p.getInt("dailyGhostDate", 0) == date ? p.getString("dailyGhost", "") : "";
    }

    public boolean finishDaily(int date, float time, String ghost) {
        float old = dailyTime(date);
        boolean better = old == 0f || time < old;
        SharedPreferences.Editor e = p.edit();
        if (old == 0f) {
            int last = p.getInt("dailyLast", 0);
            int streak = last == date(1) ? p.getInt("streak", 0) + 1 : 1;
            e.putInt("streak", streak);
            e.putInt("dailyLast", date);
        }
        if (better) {
            e.putFloat("daily_" + date, time);
            e.putInt("dailyGhostDate", date);
            e.putString("dailyGhost", ghost);
        }
        e.apply();
        return better && old != 0f;
    }

    public int streak() {
        int last = p.getInt("dailyLast", 0);
        return last == date(0) || last == date(1) ? p.getInt("streak", 0) : 0;
    }

    public int get(String name, int fallback) {
        return p.getInt(name, fallback);
    }

    public void set(String name, int value) {
        p.edit().putInt(name, value).apply();
    }
}
