package com.dailyapps.noiselog;

import java.util.Locale;

/** A saved measurement session. */
final class Session {
    long start;
    int dur;
    float leq, lmax, lmin, lpeak, dose;
    String name = "";
    float[] series = new float[0];

    static String clean(String s) {
        return s.replace("|", " ").replace(",", " ").replace("\n", " ").trim();
    }

    String encode() {
        StringBuilder sb = new StringBuilder();
        sb.append(start).append('|').append(dur).append('|');
        sb.append(String.format(Locale.US, "%.1f|%.1f|%.1f|%.1f|%.2f|", leq, lmax, lmin, lpeak, dose));
        sb.append(clean(name)).append('|');
        for (int i = 0; i < series.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(String.format(Locale.US, "%.1f", series[i]));
        }
        return sb.toString();
    }

    static Session decode(String line) {
        try {
            String[] p = line.split("\\|", -1);
            if (p.length < 9) return null;
            Session s = new Session();
            s.start = Long.parseLong(p[0]);
            s.dur = Integer.parseInt(p[1]);
            s.leq = Float.parseFloat(p[2]);
            s.lmax = Float.parseFloat(p[3]);
            s.lmin = Float.parseFloat(p[4]);
            s.lpeak = Float.parseFloat(p[5]);
            s.dose = Float.parseFloat(p[6]);
            s.name = p[7];
            if (p[8].length() > 0) {
                String[] q = p[8].split(",");
                s.series = new float[q.length];
                for (int i = 0; i < q.length; i++) s.series[i] = Float.parseFloat(q[i]);
            }
            return s;
        } catch (Exception e) {
            return null;
        }
    }
}
