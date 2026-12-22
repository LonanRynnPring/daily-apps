package com.dailyapps.barolog;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Locale;

public class Store {
    public static class Hike {
        public String name = "Walk";
        public long start;
        public int durS;
        public double asc, desc, max, min;
        public float[] alts = new float[0];
    }

    static SharedPreferences sp;
    static final ArrayList<double[]> hist = new ArrayList<>(); // {minutes since epoch, station hPa}
    static final ArrayList<Hike> hikes = new ArrayList<>();
    static boolean demo;
    static double altM;
    static double seaRef = 1013.25;
    static int pUnit, aUnit;
    static boolean keepOn;

    static void init(Context c, boolean isDemo) {
        sp = c.getSharedPreferences("barolog", Context.MODE_PRIVATE);
        demo = isDemo;
        altM = sp.getFloat("alt", 0f);
        seaRef = sp.getFloat("seaRef", 1013.25f);
        pUnit = sp.getInt("punit", 0);
        aUnit = sp.getInt("aunit", 0);
        keepOn = sp.getBoolean("keepOn", false);
        hist.clear();
        if (!demo) {
            String h = sp.getString("hist", "");
            for (String s : h.split(";")) {
                try {
                    int i = s.indexOf(',');
                    if (i < 0) continue;
                    hist.add(new double[]{Double.parseDouble(s.substring(0, i)), Double.parseDouble(s.substring(i + 1))});
                } catch (Exception e) { /* skip */ }
            }
        }
        hikes.clear();
        String hs = sp.getString("hikes", "");
        for (String line : hs.split("\n")) {
            try {
                String[] f = line.split("\\|");
                if (f.length < 8) continue;
                Hike k = new Hike();
                k.name = f[0];
                k.start = Long.parseLong(f[1]);
                k.durS = Integer.parseInt(f[2]);
                k.asc = Double.parseDouble(f[3]);
                k.desc = Double.parseDouble(f[4]);
                k.max = Double.parseDouble(f[5]);
                k.min = Double.parseDouble(f[6]);
                String[] a = f[7].split(",");
                k.alts = new float[a.length];
                for (int i = 0; i < a.length; i++) k.alts[i] = Float.parseFloat(a[i]);
                hikes.add(k);
            } catch (Exception e) { /* skip */ }
        }
    }

    static void saveSettings() {
        sp.edit().putFloat("alt", (float) altM).putFloat("seaRef", (float) seaRef)
                .putInt("punit", pUnit).putInt("aunit", aUnit).putBoolean("keepOn", keepOn).apply();
    }

    static void saveHist() {
        if (demo) return;
        StringBuilder sb = new StringBuilder();
        for (double[] s : hist) {
            sb.append((long) s[0]).append(',').append(String.format(Locale.US, "%.2f", s[1])).append(';');
        }
        sp.edit().putString("hist", sb.toString()).apply();
    }

    static void addSample(long min, double p) {
        hist.add(new double[]{min, p});
        while (hist.size() > 0 && min - hist.get(0)[0] > 10080) hist.remove(0);
        saveHist();
    }

    static void clearHist() {
        hist.clear();
        saveHist();
    }

    static void saveHikes() {
        StringBuilder sb = new StringBuilder();
        for (Hike k : hikes) {
            sb.append(k.name.replace("|", " ").replace("\n", " ")).append('|').append(k.start).append('|').append(k.durS)
                    .append('|').append(String.format(Locale.US, "%.1f", k.asc)).append('|').append(String.format(Locale.US, "%.1f", k.desc))
                    .append('|').append(String.format(Locale.US, "%.1f", k.max)).append('|').append(String.format(Locale.US, "%.1f", k.min)).append('|');
            for (int i = 0; i < k.alts.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(String.format(Locale.US, "%.1f", k.alts[i]));
            }
            sb.append('\n');
        }
        sp.edit().putString("hikes", sb.toString()).apply();
    }

    static double mslp(double stationP) {
        double f = 1.0 - altM / 44330.0;
        if (f < 0.2) f = 0.2;
        return stationP / Math.pow(f, 5.255);
    }

    static double altFromPressure(double p, double ref) {
        return 44330.0 * (1.0 - Math.pow(p / ref, 0.190295));
    }

    /** change over 3 hours in hPa, or NaN when there is not enough history */
    static double trend3h(long nowMin, double nowP) {
        double bestDiff = 1e9, bestAge = 0, bestP = 0;
        for (double[] s : hist) {
            double age = nowMin - s[0];
            if (age < 60 || age > 240) continue;
            double d = Math.abs(age - 180);
            if (d < bestDiff) {
                bestDiff = d;
                bestAge = age;
                bestP = s[1];
            }
        }
        if (bestDiff >= 1e9) return Double.NaN;
        return (mslp(nowP) - mslp(bestP)) * 180.0 / bestAge;
    }

    static double pConv(double hpa) {
        switch (pUnit) {
            case 1: return hpa * 0.0295300;
            case 2: return hpa * 0.750062;
            case 3: return hpa * 0.1;
            default: return hpa;
        }
    }

    static int pDec() {
        return (pUnit == 1 || pUnit == 3) ? 2 : 1;
    }

    static String pName() {
        return new String[]{"hPa", "inHg", "mmHg", "kPa"}[pUnit];
    }

    static String fmtP(double hpa) {
        return String.format(Locale.US, "%." + pDec() + "f", pConv(hpa));
    }

    static double aConv(double m) {
        return aUnit == 1 ? m * 3.28084 : m;
    }

    static String aName() {
        return aUnit == 1 ? "ft" : "m";
    }

    static String fmtA(double m) {
        return String.format(Locale.US, "%.1f", aConv(m));
    }
}
