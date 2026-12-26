package com.dailyapps.eargym;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;

/** Persistent practice statistics and settings. */
public class Stats {
    private final SharedPreferences sp;

    public Stats(Context c) {
        sp = c.getSharedPreferences("eargym", Context.MODE_PRIVATE);
    }

    public int attempts(int mode, int item) {
        return sp.getInt("n_" + mode + "_" + item, 0);
    }

    public int correct(int mode, int item) {
        return sp.getInt("c_" + mode + "_" + item, 0);
    }

    public int confusion(int mode, int target, int guess) {
        return sp.getInt("x_" + mode + "_" + target + "_" + guess, 0);
    }

    public void record(int mode, int target, int guess) {
        SharedPreferences.Editor ed = sp.edit();
        ed.putInt("n_" + mode + "_" + target, attempts(mode, target) + 1);
        if (guess == target) {
            ed.putInt("c_" + mode + "_" + target, correct(mode, target) + 1);
        } else {
            String k = "x_" + mode + "_" + target + "_" + guess;
            ed.putInt(k, sp.getInt(k, 0) + 1);
        }
        ed.putInt("total", sp.getInt("total", 0) + 1);
        ed.apply();
    }

    public int total() {
        return sp.getInt("total", 0);
    }

    public int mask(int mode) {
        return sp.getInt("mask_" + mode, Drill.DEFAULT_MASK[mode]);
    }

    public void setMask(int mode, int m) {
        sp.edit().putInt("mask_" + mode, m).apply();
    }

    public int setting(String key, int def) {
        return sp.getInt("s_" + key, def);
    }

    public void setSetting(String key, int v) {
        sp.edit().putInt("s_" + key, v).apply();
    }

    private String today() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.YEAR) + "-" + c.get(Calendar.DAY_OF_YEAR);
    }

    /** Marks today as practised and returns the current day streak. */
    public int touchDay() {
        String t = today();
        String last = sp.getString("lastDay", "");
        int streak = sp.getInt("dayStreak", 0);
        if (last.equals(t)) return Math.max(streak, 1);
        Calendar y = Calendar.getInstance();
        y.add(Calendar.DAY_OF_YEAR, -1);
        String yd = y.get(Calendar.YEAR) + "-" + y.get(Calendar.DAY_OF_YEAR);
        streak = last.equals(yd) ? streak + 1 : 1;
        sp.edit().putString("lastDay", t).putInt("dayStreak", streak).apply();
        return streak;
    }

    public int dayStreak() {
        String last = sp.getString("lastDay", "");
        Calendar y = Calendar.getInstance();
        String t = y.get(Calendar.YEAR) + "-" + y.get(Calendar.DAY_OF_YEAR);
        y.add(Calendar.DAY_OF_YEAR, -1);
        String yd = y.get(Calendar.YEAR) + "-" + y.get(Calendar.DAY_OF_YEAR);
        if (last.equals(t) || last.equals(yd)) return sp.getInt("dayStreak", 0);
        return 0;
    }

    public void resetAll() {
        SharedPreferences.Editor ed = sp.edit();
        for (String k : sp.getAll().keySet()) {
            if (k.startsWith("n_") || k.startsWith("c_") || k.startsWith("x_")
                    || k.equals("total") || k.equals("lastDay") || k.equals("dayStreak")) {
                ed.remove(k);
            }
        }
        ed.apply();
    }
}
