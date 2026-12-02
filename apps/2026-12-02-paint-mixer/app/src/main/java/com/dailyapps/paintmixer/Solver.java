package com.dailyapps.paintmixer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** Brute-force search over paint combinations and ratios to match a target colour. */
final class Solver {
    private Solver() {}

    static final class Recipe {
        Pigment[] paints;
        int[] parts;
        int color;
        double de;
        double score;

        String text() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < paints.length; i++) {
                if (i > 0) sb.append(" + ");
                sb.append(parts[i]).append(" ").append(paints[i].name);
            }
            return sb.toString();
        }
    }

    interface Progress {
        void onProgress(float fraction);
    }

    private static int gcd(int a, int b) {
        while (b != 0) {
            int t = a % b;
            a = b;
            b = t;
        }
        return a;
    }

    static List<Recipe> solve(List<Pigment> src, int target, int maxPaints, int maxParts,
                              Progress progress, AtomicBoolean cancel) {
        final int n = src.size();
        List<Recipe> out = new ArrayList<>();
        if (n == 0) return out;
        double[][] ks = new double[n][3];
        double[] s = new double[n];
        for (int i = 0; i < n; i++) {
            double[] l = ColorMath.lin(src.get(i).color);
            for (int c = 0; c < 3; c++) ks[i][c] = ColorMath.ks(l[c]);
            s[i] = Math.max(0.05, src.get(i).strength);
        }
        double[] tl = ColorMath.lab(target);
        List<Recipe> cands = new ArrayList<>();

        // singles
        for (int i = 0; i < n; i++) {
            double d = dist(ks[i][0], ks[i][1], ks[i][2], tl);
            cands.add(make(src, new int[]{i}, new int[]{1}, d));
        }
        long totalSets = 0, doneSets = 0;
        if (maxPaints >= 2) totalSets += (long) n * (n - 1) / 2;
        if (maxPaints >= 3) totalSets += (long) n * (n - 1) * (n - 2) / 6;
        if (totalSets == 0) totalSets = 1;
        long lastReport = 0;

        if (maxPaints >= 2) {
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    if (cancel.get()) return out;
                    double bestD = Double.MAX_VALUE;
                    int ba = 1, bb = 1;
                    for (int a = 1; a <= maxParts; a++) {
                        double wa = a * s[i];
                        for (int b = 1; b <= maxParts; b++) {
                            if (gcd(a, b) != 1) continue;
                            double wb = b * s[j];
                            double sum = wa + wb;
                            double d = dist((wa * ks[i][0] + wb * ks[j][0]) / sum,
                                    (wa * ks[i][1] + wb * ks[j][1]) / sum,
                                    (wa * ks[i][2] + wb * ks[j][2]) / sum, tl);
                            if (d < bestD) {
                                bestD = d;
                                ba = a;
                                bb = b;
                            }
                        }
                    }
                    cands.add(make(src, new int[]{i, j}, new int[]{ba, bb}, bestD));
                    doneSets++;
                }
                if (progress != null) progress.onProgress((float) doneSets / totalSets);
            }
        }
        if (maxPaints >= 3) {
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    for (int k = j + 1; k < n; k++) {
                        if (cancel.get()) return out;
                        double bestD = Double.MAX_VALUE;
                        int ba = 1, bb = 1, bc = 1;
                        for (int a = 1; a <= maxParts; a++) {
                            double wa = a * s[i];
                            for (int b = 1; b <= maxParts; b++) {
                                double wb = b * s[j];
                                int gab = gcd(a, b);
                                for (int c = 1; c <= maxParts; c++) {
                                    if (gcd(gab, c) != 1) continue;
                                    double wc = c * s[k];
                                    double sum = wa + wb + wc;
                                    double d = dist((wa * ks[i][0] + wb * ks[j][0] + wc * ks[k][0]) / sum,
                                            (wa * ks[i][1] + wb * ks[j][1] + wc * ks[k][1]) / sum,
                                            (wa * ks[i][2] + wb * ks[j][2] + wc * ks[k][2]) / sum, tl);
                                    if (d < bestD) {
                                        bestD = d;
                                        ba = a;
                                        bb = b;
                                        bc = c;
                                    }
                                }
                            }
                        }
                        cands.add(make(src, new int[]{i, j, k}, new int[]{ba, bb, bc}, bestD));
                        doneSets++;
                    }
                    if (progress != null && doneSets - lastReport > 200) {
                        lastReport = doneSets;
                        progress.onProgress((float) doneSets / totalSets);
                    }
                }
            }
        }

        // Rescore with CIEDE2000, small penalty for extra paints and many parts (simpler is nicer)
        for (Recipe r : cands) {
            r.de = ColorMath.de2000(tl, ColorMath.lab(r.color));
            int partSum = 0;
            for (int p : r.parts) partSum += p;
            r.score = r.de + 0.15 * (r.paints.length - 1) + 0.01 * partSum;
        }
        Collections.sort(cands, (x, y) -> Double.compare(x.score, y.score));
        for (int i = 0; i < cands.size() && out.size() < 12; i++) out.add(cands.get(i));
        if (progress != null) progress.onProgress(1f);
        return out;
    }

    private static double dist(double kr, double kg, double kb, double[] tl) {
        double[] lab = ColorMath.labFromLin(ColorMath.fromKs(kr), ColorMath.fromKs(kg), ColorMath.fromKs(kb));
        double dl = lab[0] - tl[0], da = lab[1] - tl[1], db = lab[2] - tl[2];
        return dl * dl + da * da + db * db;
    }

    private static Recipe make(List<Pigment> src, int[] idx, int[] parts, double d) {
        Recipe r = new Recipe();
        r.paints = new Pigment[idx.length];
        int[] cols = new int[idx.length];
        double[] w = new double[idx.length];
        for (int i = 0; i < idx.length; i++) {
            r.paints[i] = src.get(idx[i]);
            cols[i] = r.paints[i].color;
            w[i] = parts[i] * Math.max(0.05, r.paints[i].strength);
        }
        r.parts = parts;
        r.color = ColorMath.mix(cols, w);
        r.de = Math.sqrt(d);
        return r;
    }
}
