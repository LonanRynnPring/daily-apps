package com.dailyapps.lightmeter;

import java.util.Locale;

/** Exposure maths, standard scales, film reciprocity data and scene references. */
final class Exposure {
    private Exposure() {}

    static final String[] AP_LABELS = {
        "1.0", "1.1", "1.2", "1.4", "1.6", "1.8", "2", "2.2", "2.5", "2.8", "3.2", "3.5",
        "4", "4.5", "5", "5.6", "6.3", "7.1", "8", "9", "10", "11", "13", "14",
        "16", "18", "20", "22", "25", "29", "32", "36", "40", "45", "51", "57", "64"
    };

    static final String[] SH_LABELS = {
        "30s", "25s", "20s", "15s", "13s", "10s", "8s", "6s", "5s", "4s", "3.2s", "2.5s",
        "2s", "1.6s", "1.3s", "1s", "0.8s", "0.6s", "0.5s", "0.4s", "0.3s", "1/4",
        "1/5", "1/6", "1/8", "1/10", "1/13", "1/15", "1/20", "1/25", "1/30", "1/40",
        "1/50", "1/60", "1/80", "1/100", "1/125", "1/160", "1/200", "1/250", "1/320",
        "1/400", "1/500", "1/640", "1/800", "1/1000", "1/1250", "1/1600", "1/2000",
        "1/2500", "1/3200", "1/4000", "1/5000", "1/6400", "1/8000"
    };
    static final int SH_ONE_SECOND = 15;

    static final String[] ISO_LABELS = {
        "25", "32", "40", "50", "64", "80", "100", "125", "160", "200", "250", "320",
        "400", "500", "640", "800", "1000", "1250", "1600", "2000", "2500", "3200",
        "4000", "5000", "6400", "8000", "10000", "12800"
    };
    static final int ISO_100 = 6;

    /** Incident-meter calibration constants. */
    static final int[] C_VALUES = {250, 320, 340};
    static final String[] C_NAMES = {"250 (ISO 2720)", "320 (Minolta)", "340 (Sekonic)"};

    static double log2(double v) { return Math.log(v) / Math.log(2); }

    static double apValue(int i) { return Math.pow(2, i / 6.0); }
    static double shValue(int i) { return Math.pow(2, -(i - SH_ONE_SECOND) / 3.0); }
    static double isoValue(int i) { return 100.0 * Math.pow(2, (i - ISO_100) / 3.0); }

    static double ev100FromLux(double lux, int c) {
        double l = Math.max(lux, 0.01);
        return log2(l * 100.0 / c);
    }

    static int nearestAp(double n, boolean thirds) {
        int best = 0; double bd = 1e9;
        for (int i = 0; i < AP_LABELS.length; i++) {
            if (!thirds && i % 3 != 0) continue;
            double d = Math.abs(log2(apValue(i)) - log2(n));
            if (d < bd) { bd = d; best = i; }
        }
        return best;
    }

    static int nearestSh(double t, boolean thirds) {
        int best = 0; double bd = 1e9;
        for (int i = 0; i < SH_LABELS.length; i++) {
            if (!thirds && i % 3 != 0) continue;
            double d = Math.abs(log2(shValue(i)) - log2(t));
            if (d < bd) { bd = d; best = i; }
        }
        return best;
    }

    static int nearestIso(double iso, boolean thirds) {
        int best = 0; double bd = 1e9;
        for (int i = 0; i < ISO_LABELS.length; i++) {
            if (!thirds && i % 3 != 0) continue;
            double d = Math.abs(log2(isoValue(i)) - log2(iso));
            if (d < bd) { bd = d; best = i; }
        }
        return best;
    }

    /** Move an index one step, skipping third-stops when full-stop mode is on. */
    static int step(int i, int dir, int n, boolean thirds) {
        int j = i;
        do { j += dir; } while (j >= 0 && j < n && !thirds && j % 3 != 0);
        if (j < 0 || j >= n) return i;
        return j;
    }

    static int stepComp(int c, int dir, boolean thirds) {
        int j = c;
        do { j += dir; } while (!thirds && Math.floorMod(j, 3) != 0 && Math.abs(j) <= 9);
        if (Math.abs(j) > 9) return c;
        return j;
    }

    static String compLabel(int c) {
        if (c == 0) return "±0";
        String s = c > 0 ? "+" : "−";
        int a = Math.abs(c);
        int w = a / 3, f = a % 3;
        String r = (w > 0 ? String.valueOf(w) : "") + (f > 0 ? (w > 0 ? " " : "") + f + "/3" : "");
        return s + r;
    }

    static String formatTime(double t) {
        if (Double.isNaN(t) || Double.isInfinite(t) || t <= 0) return "—";
        if (t < 0.4) {
            long d = Math.round(1.0 / t);
            return "1/" + d;
        }
        if (t < 10) {
            String s = String.format(Locale.US, "%.1f", t);
            if (s.endsWith(".0")) s = s.substring(0, s.length() - 2);
            return s + "s";
        }
        if (t < 60) return Math.round(t) + "s";
        if (t < 3600) {
            long s = Math.round(t);
            return (s / 60) + "m " + (s % 60) + "s";
        }
        long m = Math.round(t / 60.0);
        return (m / 60) + "h " + (m % 60) + "m";
    }

    static String fmt1(double v) { return String.format(Locale.US, "%.1f", v); }
    static String signed1(double v) { return String.format(Locale.US, "%+.1f", v); }

    static String formatLux(double lux) {
        if (lux < 10) return String.format(Locale.US, "%.2f lux", lux);
        if (lux < 1000) return String.format(Locale.US, "%.0f lux", lux);
        return String.format(Locale.US, "%,.0f lux", lux);
    }

    // ---------------------------------------------------------------- films

    static final class Film {
        final String name; final double threshold; final double p;
        Film(String name, double threshold, double p) { this.name = name; this.threshold = threshold; this.p = p; }
        double correct(double tm) {
            if (tm <= threshold) return tm;
            return threshold * Math.pow(tm / threshold, p);
        }
    }

    static final Film[] FILMS = {
        new Film("Digital / no correction", 1e12, 1.0),
        new Film("Ilford HP5 Plus", 1, 1.31),
        new Film("Ilford FP4 Plus", 1, 1.26),
        new Film("Ilford Delta 100", 1, 1.26),
        new Film("Ilford Delta 400", 1, 1.41),
        new Film("Ilford Delta 3200", 1, 1.33),
        new Film("Ilford Pan F Plus", 1, 1.33),
        new Film("Ilford XP2 Super", 1, 1.31),
        new Film("Ilford SFX 200", 1, 1.43),
        new Film("Kodak Tri-X 400", 1, 1.54),
        new Film("Kodak T-Max 100", 1, 1.15),
        new Film("Kodak T-Max 400", 1, 1.24),
        new Film("Kodak Portra 160/400", 1, 1.35),
        new Film("Kodak Ektar 100", 1, 1.35),
        new Film("Fuji Acros II", 120, 1.10),
        new Film("Fuji Velvia 50", 4, 1.30),
        new Film("Fuji Provia 100F", 128, 1.10),
        new Film("Foma 100", 1, 1.55),
        new Film("CineStill 800T", 1, 1.30)
    };

    static String[] filmNames() {
        String[] n = new String[FILMS.length];
        for (int i = 0; i < n.length; i++) n[i] = FILMS[i].name;
        return n;
    }

    // ---------------------------------------------------------------- scenes

    static final double[] SCENE_EV = {16, 15, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, -3, -6};
    static final String[] SCENE_NAME = {
        "Bright sun on snow or sand",
        "Bright sun, crisp shadows (Sunny 16)",
        "The full moon itself",
        "Hazy sun, soft shadows",
        "Bright overcast, no shadows",
        "Heavy overcast or open shade",
        "Sunset, deep shade",
        "Just after sunset",
        "Neon signs, bright street scenes",
        "Floodlit stadium, shop windows",
        "Indoor sports, fairground at night",
        "Bright home or office interior",
        "Living room at night",
        "Candle-lit faces, fairy lights",
        "Floodlit buildings, fireworks",
        "Distant city lights",
        "Landscape under a full moon",
        "Milky Way, starlight"
    };
}
