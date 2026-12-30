package com.dailyapps.lenslab;

import java.util.Locale;

/** Photographic optics maths plus shared colours and formatting. All distances in metres unless noted. */
final class Optics {
    private Optics() {}

    static final int BG = 0xFF0F1720;
    static final int CARD = 0xFF1B2733;
    static final int CARD2 = 0xFF243444;
    static final int TEXT = 0xFFE8EEF4;
    static final int MUTED = 0xFF8FA3B5;
    static final int AMBER = 0xFFFFB400;
    static final int TEAL = 0xFF3DD6C4;
    static final int PINK = 0xFFFF6B9A;
    static final int RED = 0xFFFF6459;

    static final String[] SENSOR_NAMES = {
        "Full frame 36\u00D724",
        "APS-C Sony/Nikon 23.5\u00D715.6",
        "APS-C Canon 22.3\u00D714.9",
        "Micro Four Thirds 17.3\u00D713",
        "1-inch 13.2\u00D78.8",
        "Medium format 44\u00D733",
        "Phone 1/1.3\u2033 9.8\u00D77.3",
        "Phone 1/2.5\u2033 5.8\u00D74.3"
    };
    static final String[] SENSOR_SHORT = {
        "Full frame", "APS-C", "APS-C (Canon)", "M4/3", "1-inch", "Medium format", "Phone big", "Phone small"
    };
    static final double[] SW = {36, 23.5, 22.3, 17.3, 13.2, 44, 9.8, 5.8};
    static final double[] SH = {24, 15.6, 14.9, 13.0, 8.8, 33, 7.3, 4.3};

    static final double[] STOPS = {
        1.0, 1.1, 1.2, 1.4, 1.6, 1.8, 2.0, 2.2, 2.5, 2.8, 3.2, 3.5, 4.0, 4.5, 5.0, 5.6, 6.3, 7.1,
        8.0, 9.0, 10, 11, 13, 14, 16, 18, 20, 22, 25, 29, 32
    };

    static final int[] COC_DIV = {3000, 1500, 1000};
    static final String[] COC_NAMES = {"Pixel-peeper", "Print 8\u00D710", "Relaxed"};

    static final double[] LADDER = {12, 16, 24, 35, 50, 85, 135, 200, 400};

    static double diag(int s) { return Math.hypot(SW[s], SH[s]); }

    static double crop(int s) { return Math.hypot(36, 24) / diag(s); }

    static double coc(int s, int cocIdx) { return diag(s) / COC_DIV[cocIdx]; }

    /** Pixel pitch in micrometres for a sensor with the given megapixels. */
    static double pitchUm(int s, double mp) {
        return Math.sqrt(SW[s] * SH[s] / (mp * 1e6)) * 1000.0;
    }

    static double hFov(double sw, double f) { return Math.toDegrees(2 * Math.atan(sw / (2 * f))); }

    /** Returns {near, far, hyperfocal} in metres; far may be infinity. f and cocMm in mm. */
    static double[] dof(double f, double n, double sM, double cocMm) {
        double s = Math.max(sM * 1000.0, f * 1.05);
        double h = f * f / (n * cocMm) + f;
        double near = s * (h - f) / (h + s - 2 * f);
        double far = s >= h ? Double.POSITIVE_INFINITY : s * (h - f) / (h - s);
        return new double[] {near / 1000.0, far / 1000.0, h / 1000.0};
    }

    static double blurRatio(double f, double n, double sM, double cocMm, double dM) {
        double s = Math.max(sM * 1000.0, f * 1.05);
        double d = Math.max(dM * 1000.0, f * 1.01);
        double blur = f * f / (n * (s - f)) * Math.abs(d - s) / d;
        return blur / cocMm;
    }

    static String fmtDist(double m, boolean imp) {
        if (Double.isInfinite(m) || m > 1e6) return "\u221E";
        if (imp) {
            double ft = m * 3.28084;
            if (ft < 1) return String.format(Locale.US, "%.0f in", ft * 12);
            if (ft < 10) return String.format(Locale.US, "%.1f ft", ft);
            return String.format(Locale.US, "%.0f ft", ft);
        }
        if (m < 0.1) return String.format(Locale.US, "%.1f cm", m * 100);
        if (m < 1) return String.format(Locale.US, "%.0f cm", m * 100);
        if (m < 10) return String.format(Locale.US, "%.2f m", m);
        if (m < 100) return String.format(Locale.US, "%.1f m", m);
        return String.format(Locale.US, "%.0f m", m);
    }

    static String fmtTime(double t) {
        if (t < 0.0005) return "<1/2000 s";
        if (t < 0.4) return "1/" + Math.round(1.0 / t) + " s";
        if (t < 10) return String.format(Locale.US, "%.1f s", t);
        if (t < 60) return String.format(Locale.US, "%.0f s", t);
        long sec = Math.round(t);
        if (sec < 3600) return (sec / 60) + " min " + (sec % 60) + " s";
        return (sec / 3600) + " h " + ((sec % 3600) / 60) + " min";
    }

    static String fmtN(double n) {
        if (n >= 10) return String.format(Locale.US, "f/%.0f", n);
        return String.format(Locale.US, "f/%.1f", n);
    }

    static String fmtF(double f) {
        return String.format(Locale.US, "%.0f mm", f);
    }
}
