package com.dailyapps.pacelab;

import java.util.Locale;

/** Running maths: parsing, formatting, Daniels VDOT and Riegel predictions. */
final class Pace {
    private Pace() {}

    static final double MILE = 1609.344;

    static final String[] RACE_NAMES = {
            "400 m", "800 m", "1500 m", "Mile", "3K", "5K", "8K", "10K",
            "15K", "10 mi", "Half", "Marathon", "50K"};
    static final double[] RACE_M = {
            400, 800, 1500, MILE, 3000, 5000, 8000, 10000,
            15000, 10 * MILE, 21097.5, 42195, 50000};

    /** Common race distances offered as quick chips. */
    static final int[] CHIP_RACES = {5, 7, 10, 11, 3, 9, 6, 2};

    /** Formats seconds as h:mm:ss or m:ss (optionally with tenths). */
    static String time(double sec, boolean tenths) {
        if (Double.isNaN(sec) || Double.isInfinite(sec) || sec < 0) return "--";
        if (tenths) {
            long t = Math.round(sec * 10);
            long whole = t / 10;
            long dec = t % 10;
            return time(whole, false) + "." + dec;
        }
        long s = Math.round(sec);
        long h = s / 3600;
        long m = (s % 3600) / 60;
        long r = s % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, r);
        return String.format(Locale.US, "%d:%02d", m, r);
    }

    static String time(double sec) {
        return time(sec, false);
    }

    /**
     * Parses "h:mm:ss", "m:ss" or a bare number of minutes ("25" or "4.5").
     * Returns -1 when the text is not a valid time.
     */
    static double parseTime(String text) {
        if (text == null) return -1;
        String s = text.trim().replace(',', '.');
        if (s.isEmpty()) return -1;
        try {
            String[] parts = s.split(":");
            if (parts.length == 1) {
                double min = Double.parseDouble(parts[0]);
                return min > 0 ? min * 60.0 : -1;
            }
            if (parts.length > 3) return -1;
            double total = 0;
            for (int i = 0; i < parts.length; i++) {
                String p = parts[i].trim();
                if (p.isEmpty()) p = "0";
                double v = Double.parseDouble(p);
                if (v < 0) return -1;
                total = total * 60 + v;
            }
            return total > 0 ? total : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Parses a positive decimal number, or -1. */
    static double parseNum(String text) {
        if (text == null) return -1;
        String s = text.trim().replace(',', '.');
        if (s.isEmpty()) return -1;
        try {
            double v = Double.parseDouble(s);
            return v > 0 ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static String num(double v, int decimals) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "--";
        String f = String.format(Locale.US, "%." + decimals + "f", v);
        if (f.indexOf('.') >= 0) {
            while (f.endsWith("0")) f = f.substring(0, f.length() - 1);
            if (f.endsWith(".")) f = f.substring(0, f.length() - 1);
        }
        return f;
    }

    /** Name of a standard race if the distance is within 1.5% of one. */
    static int raceIndex(double meters) {
        for (int i = 0; i < RACE_M.length; i++) {
            if (Math.abs(meters - RACE_M[i]) / RACE_M[i] < 0.015) return i;
        }
        return -1;
    }

    // ---------- Daniels / Gilbert VDOT ----------

    /** Oxygen cost (ml/kg/min) of running at v metres per minute. */
    static double vo2(double v) {
        return -4.60 + 0.182258 * v + 0.000104 * v * v;
    }

    /** Fraction of VO2max sustainable for a race of t minutes. */
    static double pctMax(double tMin) {
        return 0.8 + 0.1894393 * Math.exp(-0.012778 * tMin)
                + 0.2989558 * Math.exp(-0.1932605 * tMin);
    }

    static double vdot(double meters, double sec) {
        if (meters <= 0 || sec <= 0) return Double.NaN;
        double tMin = sec / 60.0;
        double v = meters / tMin;
        return vo2(v) / pctMax(tMin);
    }

    /** Running velocity (m/min) that costs the given VO2. */
    static double velocityFor(double vo2) {
        double a = 0.000104, b = 0.182258, c = -4.60 - vo2;
        double disc = b * b - 4 * a * c;
        if (disc < 0) return Double.NaN;
        return (-b + Math.sqrt(disc)) / (2 * a);
    }

    /** Race time (s) for a distance at a given VDOT, by bisection. */
    static double timeFor(double vdot, double meters) {
        if (!(vdot > 0) || meters <= 0) return Double.NaN;
        double lo = meters / 1000.0 * 60;      // 1 min per km (impossibly fast)
        double hi = meters / 1000.0 * 60 * 30; // 30 min per km
        for (int i = 0; i < 80; i++) {
            double mid = (lo + hi) / 2;
            // a faster time gives a higher vdot
            if (vdot(meters, mid) > vdot) lo = mid; else hi = mid;
        }
        return (lo + hi) / 2;
    }

    /** Seconds per metre at a fraction of VDOT. */
    static double paceAtFraction(double vdot, double fraction) {
        double v = velocityFor(vdot * fraction);
        if (!(v > 0)) return Double.NaN;
        return 60.0 / v;
    }

    /** Riegel endurance model: t2 = t1 * (d2/d1)^k. */
    static double riegel(double t1, double d1, double d2, double k) {
        return t1 * Math.pow(d2 / d1, k);
    }

    /** A rough descriptive level for a VDOT value. */
    static String level(double vdot) {
        if (Double.isNaN(vdot)) return "";
        if (vdot < 30) return "Getting started";
        if (vdot < 38) return "Recreational";
        if (vdot < 46) return "Club runner";
        if (vdot < 54) return "Strong club runner";
        if (vdot < 62) return "Regional standard";
        if (vdot < 70) return "National standard";
        return "Elite";
    }
}
