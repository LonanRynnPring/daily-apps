package com.dailyapps.fretatlas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Searches for playable fingerings of a chord on any tuning. */
public class Voicer {
    private static class Cand {
        int[] f;
        double score;
        int lo;
    }

    private final int[] tuning;
    private final int n;
    private final int root;
    private final boolean[] ok = new boolean[12];
    private final boolean[] need = new boolean[12];
    private int minPlayed;
    private int lo;
    private final int[] cur;
    private final List<Cand> found = new ArrayList<>();

    private Voicer(int[] tuning, int root, int[] iv) {
        this.tuning = tuning;
        this.n = tuning.length;
        this.root = root;
        this.cur = new int[n];
        for (int i : iv) {
            ok[(root + i) % 12] = true;
            need[(root + i) % 12] = true;
        }
        if (iv.length >= 5) need[(root + 7) % 12] = false;
        int c = 0;
        for (boolean b : need) if (b) c++;
        minPlayed = Math.min(3, c);
    }

    /** Returns up to max fret arrays (-1 = muted, 0 = open), best first. */
    public static List<int[]> find(int[] tuning, int root, int[] iv, int max) {
        Voicer v = new Voicer(tuning, root, iv);
        for (int lo = 1; lo <= 12; lo++) {
            v.lo = lo;
            v.rec(0, false, false);
        }
        Collections.sort(v.found, new Comparator<Cand>() {
            @Override
            public int compare(Cand a, Cand b) {
                return Double.compare(a.score, b.score);
            }
        });
        List<int[]> out = new ArrayList<>();
        int[] perLo = new int[20];
        for (Cand c : v.found) {
            if (out.size() >= max) break;
            if (perLo[c.lo] >= 2) continue;
            perLo[c.lo]++;
            out.add(c.f);
        }
        return out;
    }

    private void rec(int s, boolean started, boolean ended) {
        if (s == n) {
            evaluate();
            return;
        }
        cur[s] = -1;
        rec(s + 1, started, ended || started);
        if (ended) return;
        if (lo <= 4) {
            if (ok[tuning[s] % 12]) {
                cur[s] = 0;
                rec(s + 1, true, false);
            }
        }
        for (int f = lo; f <= lo + 3; f++) {
            if (!ok[(tuning[s] + f) % 12]) continue;
            cur[s] = f;
            rec(s + 1, true, false);
        }
        cur[s] = -1;
    }

    private void evaluate() {
        int played = 0, minF = 99, maxF = 0, cntLo = 0, open = 0, fretted = 0;
        int firstLo = -1, lastLo = -1, bassMidi = 999;
        boolean[] got = new boolean[12];
        for (int s = 0; s < n; s++) {
            int f = cur[s];
            if (f < 0) continue;
            played++;
            int m = tuning[s] + f;
            got[m % 12] = true;
            if (m < bassMidi) bassMidi = m;
            if (f == 0) {
                open++;
            } else {
                fretted++;
                if (f < minF) minF = f;
                if (f > maxF) maxF = f;
                if (f == lo) {
                    cntLo++;
                    if (firstLo < 0) firstLo = s;
                    lastLo = s;
                }
            }
        }
        if (played < minPlayed) return;
        if (fretted > 0) {
            if (minF != lo) return;
        } else if (lo != 1) {
            return;
        }
        for (int p = 0; p < 12; p++) if (need[p] && !got[p]) return;
        int fingers = fretted;
        if (cntLo >= 2) {
            for (int s = firstLo; s <= lastLo; s++) if (cur[s] <= 0) return;
            fingers = fretted - (cntLo - 1);
        }
        if (fingers > 4) return;
        double span = fretted > 0 ? (maxF - minF) : 0;
        double sc = 2.0 * (n - played) + 0.6 * span + 0.25 * lo + 0.7 * fingers - 0.3 * open - 0.4 * played;
        if (bassMidi % 12 == root) sc -= 3;
        Cand c = new Cand();
        c.f = cur.clone();
        c.score = sc;
        c.lo = fretted > 0 ? lo : 1;
        found.add(c);
    }
}
