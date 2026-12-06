package com.dailyapps.whistler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Finds the most likely key and scale from the duration-weighted notes. */
public final class KeyFinder {
    private KeyFinder() { }

    public static final String[] SCALE_NAMES = {"major", "minor", "dorian", "mixolydian", "lydian", "phrygian",
            "harmonic minor", "major pentatonic", "minor pentatonic", "blues"};
    public static final int[][] SCALES = {
            {0, 2, 4, 5, 7, 9, 11}, {0, 2, 3, 5, 7, 8, 10}, {0, 2, 3, 5, 7, 9, 10}, {0, 2, 4, 5, 7, 9, 10},
            {0, 2, 4, 6, 7, 9, 11}, {0, 1, 3, 5, 7, 8, 10}, {0, 2, 3, 5, 7, 8, 11}, {0, 2, 4, 7, 9},
            {0, 3, 5, 7, 10}, {0, 3, 5, 6, 7, 10}};

    public static final class Cand {
        public int root;
        public int scale;
        public double score;
        public double conf;
        public double inFrac;

        public String label() { return Music.pcName(root) + " " + SCALE_NAMES[scale]; }
    }

    public static double[] weights(List<Note> notes) {
        double[] w = new double[12];
        double tot = 0;
        for (Note n : notes) {
            w[Music.pc(n.midi)] += n.dur;
            tot += n.dur;
        }
        if (tot > 0) for (int i = 0; i < 12; i++) w[i] /= tot;
        return w;
    }

    public static List<Cand> analyze(List<Note> notes) {
        List<Cand> out = new ArrayList<>();
        if (notes.isEmpty()) return out;
        double[] w = weights(notes);
        int firstPc = Music.pc(notes.get(0).midi);
        int lastPc = Music.pc(notes.get(notes.size() - 1).midi);
        List<Cand> all = new ArrayList<>();
        for (int r = 0; r < 12; r++) {
            for (int s = 0; s < SCALES.length; s++) {
                boolean[] in = new boolean[12];
                for (int iv : SCALES[s]) in[(r + iv) % 12] = true;
                double inMass = 0;
                for (int pc = 0; pc < 12; pc++) if (in[pc]) inMass += w[pc];
                double outMass = 1 - inMass;
                double score = inMass - 2.0 * outMass + 0.5 * w[r] + 0.2 * w[(r + 7) % 12]
                        + (lastPc == r ? 0.3 : 0) + (firstPc == r ? 0.15 : 0) - 0.01 * SCALES[s].length;
                Cand c = new Cand();
                c.root = r;
                c.scale = s;
                c.score = score;
                c.inFrac = inMass;
                all.add(c);
            }
        }
        Collections.sort(all, new Comparator<Cand>() {
            @Override
            public int compare(Cand a, Cand b) { return Double.compare(b.score, a.score); }
        });
        double max = all.get(0).score;
        double sum = 0;
        for (Cand c : all) sum += Math.exp((c.score - max) / 0.12);
        for (int i = 0; i < all.size(); i++) {
            Cand c = all.get(i);
            c.conf = Math.exp((c.score - max) / 0.12) / sum;
            if (i < 6) out.add(c);
        }
        return out;
    }
}
