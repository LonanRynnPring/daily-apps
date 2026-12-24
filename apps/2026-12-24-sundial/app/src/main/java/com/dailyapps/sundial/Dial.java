package com.dailyapps.sundial;

final class Dial {
    // ---- design settings ----
    double lat = 51.51, lon = -0.13, utcOff = 0;
    boolean dst = false;
    int type = 0; // 0 horizontal, 1 vertical wall, 2 equatorial
    double wallAz = 180;
    double plateW = 170, plateH = 140, styleLen = 70;
    boolean roman = false, corrected = true, half = true;
    int firstHour = 6, lastHour = 18;
    String place = "London";

    // ---- computed geometry ----
    boolean ok;
    String warn = "";
    double[] n = new double[3], eUp = new double[3], eRight = new double[3], u = new double[3];
    double ang, gB, gH;
    double[] sub = new double[3];
    double[] sub2 = new double[2];
    int cnt;
    double[] tt, dx, dy;
    boolean[] valid;
    double ox, oy, K;

    static final class Live {
        boolean up, lit;
        double alt, az, hourAngle, tApp, eot, dec;
        double[] s;
    }

    static final String[] TYPES = {"Horizontal", "Vertical wall", "Equatorial"};

    void compute() {
        ok = false;
        warn = "";
        double la = Sun.rad(lat);
        double a = Math.abs(lat), sg = lat >= 0 ? 1 : -1;
        double[] p = {0, Math.cos(la), Math.sin(la)};
        if (type == 0) {
            n = new double[]{0, 0, 1};
            eUp = new double[]{0, 1, 0};
        } else if (type == 1) {
            double az = Sun.rad(wallAz);
            n = new double[]{Math.sin(az), Math.cos(az), 0};
            eUp = new double[]{0, 0, 1};
        } else {
            double ar = Sun.rad(a);
            n = new double[]{0, sg * Math.cos(ar), Math.sin(ar)};
            double d = n[2];
            double[] up = {-d * n[0], -d * n[1], 1 - d * n[2]};
            up = Sun.norm(up);
            if (Sun.dot(up, up) < 0.5) up = new double[]{0, 1, 0};
            eUp = up;
        }
        eRight = Sun.norm(Sun.cross(eUp, n));
        double dot = Sun.dot(n, p);
        if (Math.abs(dot) < 0.08) {
            warn = "This wall faces too far east or west for a simple dial (the style would be almost parallel to it).";
            return;
        }
        u = dot > 0 ? p : new double[]{-p[0], -p[1], -p[2]};
        ang = Math.toDegrees(Math.asin(Math.min(1, Math.abs(dot))));
        gB = styleLen * Math.cos(Sun.rad(ang));
        gH = styleLen * Math.sin(Sun.rad(ang));
        double nu = Sun.dot(n, u);
        double[] w = {u[0] - nu * n[0], u[1] - nu * n[1], u[2] - nu * n[2]};
        sub = Sun.norm(w);
        sub2 = new double[]{Sun.dot(sub, eRight), -Sun.dot(sub, eUp)};

        K = corrected ? ((utcOff * 15 - lon) * 4 + (dst ? 60 : 0)) / 60.0 : 0;
        int steps = Math.max(1, (lastHour - firstHour) * 4 + 1);
        cnt = steps;
        tt = new double[cnt];
        dx = new double[cnt];
        dy = new double[cnt];
        valid = new boolean[cnt];
        double sx = 0, sy = 0;
        int sc = 0;
        double[] decs = {Sun.OBL, 0, -Sun.OBL};
        for (int i = 0; i < cnt; i++) {
            double t = firstHour + i * 0.25;
            tt[i] = t;
            double h = Sun.wrap180((t - K - 12) * 15);
            double best = -9;
            double[] bs = null;
            for (double dc : decs) {
                double[] s = Sun.vec(h, dc, lat);
                double d = Sun.dot(n, s);
                if (d > best) {
                    best = d;
                    bs = s;
                }
            }
            if (bs == null || best < 0.02) continue;
            double k = nu / best;
            double[] v = {u[0] - k * bs[0], u[1] - k * bs[1], u[2] - k * bs[2]};
            double x = Sun.dot(v, eRight), y = -Sun.dot(v, eUp);
            double l = Math.sqrt(x * x + y * y);
            if (l < 1e-6) continue;
            dx[i] = x / l;
            dy[i] = y / l;
            valid[i] = true;
            if (i % 4 == 0) {
                sx += dx[i];
                sy += dy[i];
                sc++;
            }
        }
        if (sc == 0) {
            warn = "The sun never lights this face during the chosen hours.";
            return;
        }
        double m = Math.min(plateW, plateH);
        ox = plateW / 2 - (sx / sc) * 0.30 * m;
        oy = plateH / 2 - (sy / sc) * 0.30 * m;
        ox = Math.max(0.12 * plateW, Math.min(0.88 * plateW, ox));
        oy = Math.max(0.12 * plateH, Math.min(0.88 * plateH, oy));
        ok = true;
    }

    /** Distance along a ray from the centre to the (inset) plate rim. */
    double rim(double ddx, double ddy) {
        double m = 4;
        double tx = 1e9, ty = 1e9;
        if (ddx > 1e-6) tx = (plateW - m - ox) / ddx;
        else if (ddx < -1e-6) tx = (m - ox) / ddx;
        if (ddy > 1e-6) ty = (plateH - m - oy) / ddy;
        else if (ddy < -1e-6) ty = (m - oy) / ddy;
        return Math.max(0, Math.min(tx, ty));
    }

    Live live(int doy, double clockH) {
        Live L = new Live();
        double utcH = clockH - utcOff - (dst ? 1 : 0);
        double nn = doy + (utcH - 12) / 24.0;
        L.eot = Sun.eot(nn);
        L.dec = Sun.declination(nn);
        L.tApp = utcH + lon / 15.0 + L.eot / 60.0;
        L.hourAngle = Sun.wrap180((L.tApp - 12) * 15);
        L.s = Sun.vec(L.hourAngle, L.dec, lat);
        L.alt = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, L.s[2]))));
        L.az = Sun.wrap360(Math.toDegrees(Math.atan2(L.s[0], L.s[1])));
        L.up = L.alt > 0;
        L.lit = L.up && ok && Sun.dot(n, L.s) > 0.02;
        return L;
    }

    double[] to2(double[] v) {
        return new double[]{Sun.dot(v, eRight), -Sun.dot(v, eUp)};
    }

    /** Minutes to add to the dial reading to get clock time on a given day. */
    double corrMinutes(double doy) {
        double c = -Sun.eot(doy);
        if (!corrected) c += (utcOff * 15 - lon) * 4 + (dst ? 60 : 0);
        return c;
    }

    String styleDesc() {
        if (!ok) return warn;
        if (type == 2) return String.format(java.util.Locale.US, "Rod %.0f mm long, square to the plate. Tilt the plate %.1f\u00b0 from flat, face it %s.",
                styleLen, 90 - Math.abs(lat), lat >= 0 ? "true north" : "true south");
        return String.format(java.util.Locale.US, "Gnomon: base %.1f mm, height %.1f mm, style angle %.1f\u00b0 (style length %.0f mm).",
                gB, gH, ang, styleLen);
    }
}
