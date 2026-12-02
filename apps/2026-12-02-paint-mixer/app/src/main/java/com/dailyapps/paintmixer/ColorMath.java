package com.dailyapps.paintmixer;

import android.graphics.Color;

/** Colour science helpers: sRGB, Kubelka-Munk pigment mixing, CIELAB and CIEDE2000. */
final class ColorMath {
    private ColorMath() {}

    static double toLinear(int c8) {
        double c = c8 / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    static int toSrgb8(double l) {
        if (l < 0) l = 0;
        if (l > 1) l = 1;
        double c = l <= 0.0031308 ? 12.92 * l : 1.055 * Math.pow(l, 1.0 / 2.4) - 0.055;
        int v = (int) Math.round(c * 255.0);
        if (v < 0) v = 0;
        if (v > 255) v = 255;
        return v;
    }

    static double[] lin(int color) {
        return new double[]{toLinear(Color.red(color)), toLinear(Color.green(color)), toLinear(Color.blue(color))};
    }

    static int fromLin(double r, double g, double b) {
        return Color.rgb(toSrgb8(r), toSrgb8(g), toSrgb8(b));
    }

    /** Reflectance -> absorption/scattering ratio (single-constant Kubelka-Munk). */
    static double ks(double r) {
        if (r < 0.001) r = 0.001;
        if (r > 0.999) r = 0.999;
        return (1 - r) * (1 - r) / (2 * r);
    }

    static double fromKs(double k) {
        return 1 + k - Math.sqrt(k * k + 2 * k);
    }

    /** Mixes pigments. weights should already include tinting strength. */
    static int mix(int[] colors, double[] weights) {
        double kr = 0, kg = 0, kb = 0, sum = 0;
        for (int i = 0; i < colors.length; i++) {
            double w = weights[i];
            if (w <= 0) continue;
            double[] l = lin(colors[i]);
            kr += w * ks(l[0]);
            kg += w * ks(l[1]);
            kb += w * ks(l[2]);
            sum += w;
        }
        if (sum <= 0) return Color.rgb(128, 128, 128);
        return fromLin(fromKs(kr / sum), fromKs(kg / sum), fromKs(kb / sum));
    }

    private static double labF(double t) {
        return t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16.0 / 116.0;
    }

    static double[] labFromLin(double r, double g, double b) {
        double x = (0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / 0.95047;
        double y = (0.2126729 * r + 0.7151522 * g + 0.0721750 * b);
        double z = (0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / 1.08883;
        double fx = labF(x), fy = labF(y), fz = labF(z);
        return new double[]{116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)};
    }

    static double[] lab(int color) {
        double[] l = lin(color);
        return labFromLin(l[0], l[1], l[2]);
    }

    static double chroma(int color) {
        double[] l = lab(color);
        return Math.sqrt(l[1] * l[1] + l[2] * l[2]);
    }

    static double de2000(double[] p, double[] q) {
        double L1 = p[0], a1 = p[1], b1 = p[2];
        double L2 = q[0], a2 = q[1], b2 = q[2];
        double C1 = Math.sqrt(a1 * a1 + b1 * b1);
        double C2 = Math.sqrt(a2 * a2 + b2 * b2);
        double Cb = (C1 + C2) / 2.0;
        double Cb7 = Math.pow(Cb, 7);
        double p25 = Math.pow(25, 7);
        double G = 0.5 * (1 - Math.sqrt(Cb7 / (Cb7 + p25)));
        double a1p = (1 + G) * a1, a2p = (1 + G) * a2;
        double C1p = Math.sqrt(a1p * a1p + b1 * b1);
        double C2p = Math.sqrt(a2p * a2p + b2 * b2);
        double h1p = Math.toDegrees(Math.atan2(b1, a1p));
        if (h1p < 0) h1p += 360;
        double h2p = Math.toDegrees(Math.atan2(b2, a2p));
        if (h2p < 0) h2p += 360;
        double dLp = L2 - L1;
        double dCp = C2p - C1p;
        double dhp;
        if (C1p * C2p == 0) {
            dhp = 0;
        } else {
            dhp = h2p - h1p;
            if (dhp > 180) dhp -= 360;
            else if (dhp < -180) dhp += 360;
        }
        double dHp = 2 * Math.sqrt(C1p * C2p) * Math.sin(Math.toRadians(dhp / 2));
        double Lbp = (L1 + L2) / 2.0;
        double Cbp = (C1p + C2p) / 2.0;
        double hbp;
        if (C1p * C2p == 0) {
            hbp = h1p + h2p;
        } else if (Math.abs(h1p - h2p) <= 180) {
            hbp = (h1p + h2p) / 2.0;
        } else if (h1p + h2p < 360) {
            hbp = (h1p + h2p + 360) / 2.0;
        } else {
            hbp = (h1p + h2p - 360) / 2.0;
        }
        double T = 1 - 0.17 * Math.cos(Math.toRadians(hbp - 30))
                + 0.24 * Math.cos(Math.toRadians(2 * hbp))
                + 0.32 * Math.cos(Math.toRadians(3 * hbp + 6))
                - 0.20 * Math.cos(Math.toRadians(4 * hbp - 63));
        double dTheta = 30 * Math.exp(-Math.pow((hbp - 275) / 25.0, 2));
        double Cbp7 = Math.pow(Cbp, 7);
        double Rc = 2 * Math.sqrt(Cbp7 / (Cbp7 + p25));
        double lm = (Lbp - 50) * (Lbp - 50);
        double Sl = 1 + 0.015 * lm / Math.sqrt(20 + lm);
        double Sc = 1 + 0.045 * Cbp;
        double Sh = 1 + 0.015 * Cbp * T;
        double Rt = -Math.sin(Math.toRadians(2 * dTheta)) * Rc;
        double tl = dLp / Sl, tc = dCp / Sc, th = dHp / Sh;
        double v = tl * tl + tc * tc + th * th + Rt * tc * th;
        return Math.sqrt(Math.max(0, v));
    }

    static double de(int c1, int c2) {
        return de2000(lab(c1), lab(c2));
    }

    static String deLabel(double de) {
        if (de < 1) return "Indistinguishable";
        if (de < 2.5) return "Very close";
        if (de < 5) return "Close";
        if (de < 10) return "Rough match";
        return "Far off";
    }

    static String hex(int color) {
        return String.format("#%06X", color & 0xFFFFFF);
    }

    /** Returns -1 when the text is not a valid hex colour. */
    static int parseHex(String s) {
        if (s == null) return -1;
        s = s.trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (s.length() == 3) {
            s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
        }
        if (s.length() != 6) return -1;
        try {
            int v = Integer.parseInt(s, 16);
            return 0xFF000000 | v;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static boolean isLight(int color) {
        return lab(color)[0] > 60;
    }

    static int rotateHue(int color, float deg) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[0] = (hsv[0] + deg) % 360f;
        if (hsv[0] < 0) hsv[0] += 360f;
        return Color.HSVToColor(hsv);
    }

    static String describe(int color) {
        double[] l = lab(color);
        double c = Math.sqrt(l[1] * l[1] + l[2] * l[2]);
        String value = l[0] < 20 ? "very dark" : l[0] < 40 ? "dark" : l[0] < 60 ? "mid" : l[0] < 80 ? "light" : "very light";
        String sat = c < 8 ? "neutral" : c < 25 ? "muted" : c < 50 ? "moderate" : "vivid";
        String temp = "";
        if (c >= 8) {
            double h = Math.toDegrees(Math.atan2(l[2], l[1]));
            if (h < 0) h += 360;
            temp = (h < 100 || h > 330) ? ", warm" : (h > 150 && h < 300) ? ", cool" : "";
        }
        return "Value " + Math.round(l[0]) + " (" + value + "), " + sat + temp;
    }
}
