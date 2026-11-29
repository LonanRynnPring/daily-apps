package com.dailyapps.hangit;

import java.util.Locale;

/** All lengths are stored in millimetres. This converts for display and input. */
public final class Units {
    private Units() {}

    public static final double MM_PER_IN = 25.4;

    /** Short label for the current unit. */
    public static String unit(boolean inch) {
        return inch ? "in" : "cm";
    }

    /** Formats a length with its unit, e.g. "42.5 cm" or "16 3/4 in". */
    public static String fmt(double mm, boolean inch) {
        return num(mm, inch) + " " + unit(inch);
    }

    /** Formats a length without unit. Inches use fractions to the nearest 1/16. */
    public static String num(double mm, boolean inch) {
        if (!inch) {
            double cm = Math.round(mm) / 10.0;
            if (Math.abs(cm - Math.rint(cm)) < 1e-9) return String.valueOf((long) Math.rint(cm));
            return String.format(Locale.US, "%.1f", cm);
        }
        double in = mm / MM_PER_IN;
        boolean neg = in < 0;
        long sixteenths = Math.round(Math.abs(in) * 16.0);
        long whole = sixteenths / 16;
        long frac = sixteenths % 16;
        StringBuilder sb = new StringBuilder();
        if (neg && sixteenths > 0) sb.append('-');
        if (frac == 0) {
            sb.append(whole);
        } else {
            long den = 16;
            while (frac % 2 == 0) { frac /= 2; den /= 2; }
            if (whole > 0) sb.append(whole).append(' ');
            sb.append(frac).append('/').append(den);
        }
        return sb.toString();
    }

    /** Value for an edit box (no unit). */
    public static String edit(double mm, boolean inch) {
        return num(mm, inch);
    }

    /**
     * Parses user input in the current unit. Accepts "12", "12.5", "12,5",
     * "-3", and for inches "12 1/2" or "3/8". Returns NaN if it cannot parse.
     */
    public static double parse(String s, boolean inch) {
        if (s == null) return Double.NaN;
        String t = s.trim().replace(',', '.').replace("\"", "").replace("in", "").replace("cm", "").trim();
        if (t.isEmpty()) return Double.NaN;
        boolean neg = false;
        if (t.startsWith("-")) { neg = true; t = t.substring(1).trim(); }
        double v;
        try {
            String[] parts = t.split("\\s+");
            if (parts.length == 1) {
                v = part(parts[0]);
            } else if (parts.length == 2) {
                v = Double.parseDouble(parts[0]) + part(parts[1]);
            } else {
                return Double.NaN;
            }
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
        if (Double.isNaN(v) || Double.isInfinite(v)) return Double.NaN;
        if (neg) v = -v;
        return inch ? v * MM_PER_IN : v * 10.0;
    }

    private static double part(String p) {
        int slash = p.indexOf('/');
        if (slash < 0) return Double.parseDouble(p);
        double a = Double.parseDouble(p.substring(0, slash));
        double b = Double.parseDouble(p.substring(slash + 1));
        if (b == 0) return Double.NaN;
        return a / b;
    }
}
