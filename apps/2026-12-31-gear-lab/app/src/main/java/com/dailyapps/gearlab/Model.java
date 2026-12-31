package com.dailyapps.gearlab;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Drivetrain maths: gears, ratios, stats, chain length and climbing physics. */
public class Model {

    public static class Gear {
        public int ring, cog, ri, ci, nr, nc;
        public double ratio, inches, dev, gain;
        public boolean cross, dup;

        public String label() {
            return ring + "x" + cog;
        }
    }

    public static class Stats {
        public int total, usable, dups, crossCount, steps;
        public double lowIn, highIn, rangePct, avgStep, maxStep;
        public Gear low, high;
    }

    public static class Setup {
        public String name = "My road bike";
        public int[] rings = {34, 50};
        public int[] cogs = {11, 12, 13, 14, 15, 17, 19, 21, 23, 25, 28};
        public double wheelMm = 2105;
        public double crankMm = 172.5;

        public Setup() {
        }

        public Setup(String n, String r, String c, double w, double cr) {
            name = n;
            rings = parseInts(r, 3);
            cogs = parseInts(c, 14);
            wheelMm = w;
            crankMm = cr;
        }

        public Setup copy() {
            Setup s = new Setup();
            s.name = name;
            s.rings = rings.clone();
            s.cogs = cogs.clone();
            s.wheelMm = wheelMm;
            s.crankMm = crankMm;
            return s;
        }

        public String serialize() {
            String n = name.replace('|', ' ').replace('\n', ' ');
            return n + "|" + join(rings) + "|" + join(cogs) + "|" + wheelMm + "|" + crankMm;
        }

        public static Setup parse(String s) {
            try {
                if (s == null) return null;
                String[] p = s.split("\\|", -1);
                if (p.length < 5) return null;
                Setup o = new Setup();
                o.name = p[0].length() == 0 ? "Setup" : p[0];
                o.rings = parseInts(p[1], 3);
                o.cogs = parseInts(p[2], 14);
                o.wheelMm = Double.parseDouble(p[3]);
                o.crankMm = Double.parseDouble(p[4]);
                if (o.rings == null || o.cogs == null) return null;
                return o;
            } catch (Exception e) {
                return null;
            }
        }

        public String summary() {
            StringBuilder sb = new StringBuilder();
            for (int i = rings.length - 1; i >= 0; i--) {
                sb.append(rings[i]);
                if (i > 0) sb.append("/");
            }
            sb.append("  \u00b7  ");
            if (cogs.length == 1) {
                sb.append(cogs[0]).append("T");
            } else {
                sb.append(cogs[0]).append("-").append(cogs[cogs.length - 1]);
                sb.append(" (").append(cogs.length).append(" sp)");
            }
            sb.append("  \u00b7  ").append((int) Math.round(wheelMm)).append(" mm");
            return sb.toString();
        }

        public List<Gear> gears() {
            int[] r = rings.clone();
            int[] c = cogs.clone();
            Arrays.sort(r);
            Arrays.sort(c);
            double diaIn = wheelMm / Math.PI / 25.4;
            int k = Math.max(1, Math.round(c.length * 0.25f));
            List<Gear> out = new ArrayList<Gear>();
            for (int i = 0; i < r.length; i++) {
                for (int j = 0; j < c.length; j++) {
                    Gear g = new Gear();
                    g.ring = r[i];
                    g.cog = c[j];
                    g.ri = i;
                    g.ci = j;
                    g.nr = r.length;
                    g.nc = c.length;
                    g.ratio = (double) r[i] / c[j];
                    g.inches = g.ratio * diaIn;
                    g.dev = g.ratio * wheelMm / 1000.0;
                    g.gain = g.ratio * (wheelMm / (2 * Math.PI)) / crankMm;
                    if (r.length > 1 && c.length >= 5) {
                        g.cross = (i == r.length - 1 && j >= c.length - k) || (i == 0 && j < k);
                    }
                    out.add(g);
                }
            }
            Collections.sort(out, new Comparator<Gear>() {
                @Override
                public int compare(Gear a, Gear b) {
                    return Double.compare(a.ratio, b.ratio);
                }
            });
            for (int i = 1; i < out.size(); i++) {
                if (out.get(i).ratio / out.get(i - 1).ratio < 1.03) out.get(i).dup = true;
            }
            return out;
        }
    }

    public static int[] parseInts(String s, int max) {
        List<Integer> out = new ArrayList<Integer>();
        StringBuilder cur = new StringBuilder();
        String t = s + " ";
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (ch >= '0' && ch <= '9') {
                cur.append(ch);
            } else if (cur.length() > 0) {
                try {
                    int v = Integer.parseInt(cur.toString());
                    if (v >= 8 && v <= 130) out.add(v);
                } catch (Exception e) {
                    // ignore
                }
                cur.setLength(0);
            }
        }
        if (out.isEmpty()) return null;
        int n = Math.min(max, out.size());
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = out.get(i);
        Arrays.sort(a);
        return a;
    }

    public static String join(int[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(a[i]);
        }
        return sb.toString();
    }

    /** Non-cross-chained gears in ratio order, merging near-identical ratios. */
    public static List<Gear> ladder(List<Gear> all) {
        List<Gear> out = new ArrayList<Gear>();
        for (Gear g : all) {
            if (g.cross) continue;
            if (!out.isEmpty()) {
                Gear last = out.get(out.size() - 1);
                if (g.ratio / last.ratio < 1.025) {
                    if (chainCost(g) < chainCost(last)) out.set(out.size() - 1, g);
                    continue;
                }
            }
            out.add(g);
        }
        if (out.isEmpty()) out.addAll(all);
        return out;
    }

    private static double chainCost(Gear g) {
        double rf = g.nr > 1 ? g.ri / (double) (g.nr - 1) : 0;
        double cf = g.nc > 1 ? g.ci / (double) (g.nc - 1) : 0;
        return Math.abs(rf - (1 - cf));
    }

    public static Stats stats(List<Gear> all, List<Gear> lad) {
        Stats s = new Stats();
        s.total = all.size();
        for (Gear g : all) {
            if (g.cross) s.crossCount++;
            else s.usable++;
            if (g.dup) s.dups++;
        }
        List<Gear> base = lad.isEmpty() ? all : lad;
        s.low = base.get(0);
        s.high = base.get(base.size() - 1);
        s.lowIn = s.low.inches;
        s.highIn = s.high.inches;
        s.rangePct = s.high.ratio / s.low.ratio * 100.0;
        s.steps = base.size() - 1;
        if (s.steps > 0) {
            s.avgStep = Math.pow(s.high.ratio / s.low.ratio, 1.0 / s.steps) - 1;
            for (int i = 0; i < s.steps; i++) {
                double st = base.get(i + 1).ratio / base.get(i).ratio - 1;
                if (st > s.maxStep) s.maxStep = st;
            }
        }
        return s;
    }

    public static double chainLinks(double chainstayMm, int n1, int n2) {
        double c = chainstayMm / 12.7;
        double d = (n2 - n1) / (2 * Math.PI);
        return 2 * c + (n1 + n2) / 2.0 + d * d / c;
    }

    public static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    /** Rider power (W) needed to hold speed v (m/s) on a slope of angle th with total mass m. */
    public static double power(double v, double m, double th) {
        double f = m * 9.81 * (Math.sin(th) + 0.006 * Math.cos(th)) + 0.5 * 1.2 * 0.4 * v * v;
        return v * f / 0.97;
    }

    public static double solveSpeed(double p, double m, double th) {
        double lo = 0.05, hi = 30;
        for (int i = 0; i < 60; i++) {
            double mid = (lo + hi) / 2;
            if (power(mid, m, th) > p) hi = mid;
            else lo = mid;
        }
        return (lo + hi) / 2;
    }

    /** Steepest grade (percent) that power p can hold at speed v. Returns -1 if even flat is too much. */
    public static double maxGrade(double p, double m, double v) {
        if (power(v, m, 0) > p) return -1;
        double lo = 0, hi = 0.8;
        for (int i = 0; i < 60; i++) {
            double mid = (lo + hi) / 2;
            if (power(v, m, mid) > p) hi = mid;
            else lo = mid;
        }
        return Math.tan(lo) * 100.0;
    }

    public static final String[][] RING_PRESETS = {
            {"Pro 53/39", "39 53"},
            {"Standard 52/36", "36 52"},
            {"Compact 50/34", "34 50"},
            {"Gravel 48/31", "31 48"},
            {"Gravel 46/30", "30 46"},
            {"Road 1x 42", "42"},
            {"Gravel 1x 40", "40"},
            {"Commuter 1x 38", "38"},
            {"MTB 1x 34", "34"},
            {"MTB 1x 32", "32"},
            {"Triple 50/39/30", "30 39 50"},
            {"MTB triple 44/32/22", "22 32 44"},
            {"Fixie 48", "48"}
    };

    public static final String[][] COG_PRESETS = {
            {"Road 11-25 (11 sp)", "11 12 13 14 15 16 17 19 21 23 25"},
            {"Road 11-28 (11 sp)", "11 12 13 14 15 17 19 21 23 25 28"},
            {"Road 11-32 (11 sp)", "11 12 13 14 16 18 20 22 25 28 32"},
            {"Road 11-34 (11 sp)", "11 13 15 17 19 21 23 25 27 30 34"},
            {"Road 12-25 (10 sp)", "12 13 14 15 16 17 19 21 23 25"},
            {"Road 11-28 (10 sp)", "11 12 13 14 15 17 19 21 24 28"},
            {"Gravel 10-44 (11 sp)", "10 12 14 16 18 21 24 28 32 38 44"},
            {"Gravel 11-42 (11 sp)", "11 13 15 17 19 21 24 28 32 37 42"},
            {"MTB 10-51 (12 sp)", "10 12 14 16 18 21 24 28 32 36 42 51"},
            {"MTB 11-50 (12 sp)", "11 13 15 17 19 21 24 28 32 36 42 50"},
            {"9-speed 11-34", "11 13 15 17 20 23 26 30 34"},
            {"8-speed 12-32", "12 14 16 18 21 24 28 32"},
            {"7-speed freewheel 14-28", "14 16 18 20 22 24 28"},
            {"Single speed 16T", "16"},
            {"Fixed 17T", "17"}
    };

    public static final String[][] WHEELS = {
            {"700x25c road (2105 mm)", "2105"},
            {"700x28c road (2136 mm)", "2136"},
            {"700x32c (2155 mm)", "2155"},
            {"700x38c gravel (2180 mm)", "2180"},
            {"700x45c gravel (2230 mm)", "2230"},
            {"650b x 47 gravel (2150 mm)", "2150"},
            {"26 x 2.0 MTB (2070 mm)", "2070"},
            {"27.5 x 2.4 MTB (2250 mm)", "2250"},
            {"29 x 2.25 MTB (2300 mm)", "2300"},
            {"20 x 1.75 folding/BMX (1590 mm)", "1590"}
    };

    public static List<Setup> starters() {
        List<Setup> l = new ArrayList<Setup>();
        l.add(new Setup("Road racing 53/39", "39 53", "11 12 13 14 15 16 17 19 21 23 25", 2105, 172.5));
        l.add(new Setup("Road compact 50/34", "34 50", "11 12 13 14 15 17 19 21 23 25 28", 2105, 172.5));
        l.add(new Setup("Endurance 50/34 11-34", "34 50", "11 13 15 17 19 21 23 25 27 30 34", 2136, 172.5));
        l.add(new Setup("Gravel 2x 46/30", "30 46", "11 13 15 17 19 21 24 28 32 37 42", 2200, 172.5));
        l.add(new Setup("Gravel 1x 40", "40", "10 12 14 16 18 21 24 28 32 38 44", 2200, 172.5));
        l.add(new Setup("MTB 1x12 32T", "32", "10 12 14 16 18 21 24 28 32 36 42 51", 2300, 175));
        l.add(new Setup("Classic triple", "30 39 50", "12 13 14 15 17 19 21 24 27", 2136, 170));
        l.add(new Setup("Commuter 7-speed", "38", "14 16 18 20 22 24 28", 2168, 170));
        l.add(new Setup("Fixie 48x16", "48", "16", 2105, 170));
        l.add(new Setup("Folding 20 inch", "52", "11 12 14 16 18 21 24 28 32", 1590, 165));
        return l;
    }
}
