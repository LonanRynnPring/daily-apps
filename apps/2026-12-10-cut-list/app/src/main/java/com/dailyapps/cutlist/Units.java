package com.dailyapps.cutlist;

import java.util.Locale;

/** Everything is stored in mm; this formats and parses mm or inches with fractions. */
final class Units {
    static final double IN = 25.4;

    static String num(double mm, boolean imperial) {
        if (!imperial) {
            double r = Math.round(mm * 10) / 10.0;
            return r == Math.rint(r) ? String.valueOf((long) r) : String.format(Locale.US, "%.1f", r);
        }
        long n = Math.round(mm / IN * 32);
        long whole = n / 32, num = n % 32, den = 32;
        while (num != 0 && num % 2 == 0) { num /= 2; den /= 2; }
        if (num == 0) return String.valueOf(whole);
        return (whole > 0 ? whole + " " : "") + num + "/" + den;
    }

    static String len(double mm, boolean imperial) {
        return num(mm, imperial) + (imperial ? "\"" : " mm");
    }

    /** Returns mm, or -1 if the text is not a length. Accepts 600, 23 3/4, 23-3/4, 8' 2". */
    static double parse(String text, boolean imperial) {
        if (text == null) return -1;
        String t = text.trim().replace("\"", "").replace("mm", "").trim();
        if (t.isEmpty()) return -1;
        try {
            double v = 0;
            if (imperial) {
                int foot = t.indexOf('\'');
                if (foot >= 0) {
                    v += 12 * Double.parseDouble(t.substring(0, foot).trim());
                    t = t.substring(foot + 1).trim();
                }
                for (String bit : t.replace('-', ' ').split("\\s+")) {
                    if (bit.isEmpty()) continue;
                    int slash = bit.indexOf('/');
                    if (slash >= 0) {
                        v += Double.parseDouble(bit.substring(0, slash)) / Double.parseDouble(bit.substring(slash + 1));
                    } else {
                        v += Double.parseDouble(bit.replace(',', '.'));
                    }
                }
                v *= IN;
            } else {
                v = Double.parseDouble(t.replace(',', '.'));
            }
            if (Double.isNaN(v) || Double.isInfinite(v) || v < 0 || v > 100000) return -1;
            return v;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
