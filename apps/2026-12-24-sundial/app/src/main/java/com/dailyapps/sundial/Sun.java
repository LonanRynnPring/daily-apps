package com.dailyapps.sundial;

final class Sun {
    static final double OBL = 23.44;

    static double rad(double d) { return Math.toRadians(d); }

    /** Solar declination in degrees for a (fractional) day of the year. */
    static double declination(double n) {
        double g = rad(360.0 / 365.24 * (n + 10)) + 0.0334 * Math.sin(rad(360.0 / 365.24 * (n - 2)));
        return Math.toDegrees(Math.asin(Math.sin(rad(-OBL)) * Math.cos(g)));
    }

    /** Equation of time in minutes (apparent minus mean solar time). */
    static double eot(double n) {
        double b = rad(360.0 / 365.0 * (n - 81));
        return 9.87 * Math.sin(2 * b) - 7.53 * Math.cos(b) - 1.5 * Math.sin(b);
    }

    /** Unit vector to the sun in (East, North, Up) for hour angle (west positive), declination, latitude. */
    static double[] vec(double hDeg, double decDeg, double latDeg) {
        double h = rad(hDeg), d = rad(decDeg), f = rad(latDeg);
        double e = -Math.cos(d) * Math.sin(h);
        double nn = Math.sin(d) * Math.cos(f) - Math.cos(d) * Math.cos(h) * Math.sin(f);
        double u = Math.sin(d) * Math.sin(f) + Math.cos(d) * Math.cos(h) * Math.cos(f);
        return new double[]{e, nn, u};
    }

    static double wrap180(double a) {
        while (a > 180) a -= 360;
        while (a <= -180) a += 360;
        return a;
    }

    static double wrap360(double a) {
        while (a >= 360) a -= 360;
        while (a < 0) a += 360;
        return a;
    }

    static double wrap24(double h) {
        while (h >= 24) h -= 24;
        while (h < 0) h += 24;
        return h;
    }

    static String hm(double hours) {
        double h = wrap24(hours);
        int m = (int) Math.round(h * 60);
        if (m >= 1440) m -= 1440;
        return String.format(java.util.Locale.US, "%02d:%02d", m / 60, m % 60);
    }

    static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }

    static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    static double[] norm(double[] a) {
        double l = Math.sqrt(dot(a, a));
        if (l < 1e-9) return new double[]{0, 0, 0};
        return new double[]{a[0] / l, a[1] / l, a[2] / l};
    }
}
