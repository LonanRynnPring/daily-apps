package com.dailyapps.beatgrid;

import java.util.Random;

/** Genre starter beats, the style-based beat generator and Euclidean rhythms. */
public final class Presets {
    private Presets() {}

    // Track order: Kick, Snare, Clap, C.Hat, O.Hat, Lo Tom, Hi Tom, Bell
    // '.' off, '-' soft, 'o' normal, 'x' accent
    public static final String[] NAMES = {
            "House", "Boom Bap", "Rock", "Funk", "Breakbeat", "Reggaeton", "Trap", "Disco", "Drum & Bass", "Bossa Nova"
    };
    public static final int[] BPM = {124, 90, 112, 100, 132, 96, 140, 118, 172, 128};
    public static final int[] SWING = {0, 18, 0, 10, 6, 0, 0, 0, 0, 0};

    private static final String[][][] PAT = {
            { // House
                    {"x...x...x...x...", "................", "....o.......o...", "o.o.o.o.o.o.o.o.", "..o...o...o...o.", "................", "................", "................"},
                    {"x...x...x...x...", "................", "....o.......o.o.", "o.o.o.o.o.o.o...", "..o...o...o.....", "............o...", "..............o.", "......-.......-."}
            },
            { // Boom bap
                    {"x......o..x.....", "....x.......x...", "................", "o.o.o.o.o.o.o.o.", "................", "................", "................", "................"},
                    {"x......o..x..o..", "....x..-....x.-.", "................", "o.o.o.o.o.o.o...", "..............o.", "................", "................", "................"}
            },
            { // Rock
                    {"x.......x.o.....", "....x.......x...", "................", "o.o.o.o.o.o.o.o.", "................", "................", "................", "................"},
                    {"x.......x.o.....", "....x.......x.xx", "................", "o.o.o.o.o.......", "................", "............o.o.", "........o.o.....", "................"}
            },
            { // Funk
                    {"x.....o...o..o..", "....x..-.-..x..-", "................", "ooooooooooooooo.", "...............o", "................", "................", "................"},
                    {"x.....o...o..o..", "....x..-.-..x.x-", "................", "ooooooooooooo...", "..............o.", "................", "................", "o.....o.....o..."}
            },
            { // Breakbeat
                    {"x.x.......xx....", "....x..o.o..x..o", "................", "o.o.o.o.o.o.o.o.", "................", "................", "................", "................"},
                    {"x.x.......x.....", "....x..o.o..xoxo", "................", "o.o.o.o.o.o.....", "................", "................", "................", "................"}
            },
            { // Reggaeton (dembow)
                    {"x...x...x...x...", "...o..o....o..o.", "................", "o.o.o.o.o.o.o.o.", "................", "................", "................", "................"},
                    {"x...x...x...x...", "...o..o....o..o.", "...o..o....o..o.", "o.o.o.o.o.o.o.o.", "................", "..............o.", "................", "................"}
            },
            { // Trap (half-time)
                    {"x......x..x.....", "........x.......", "........o.......", "o.ooo.o.o.ooo.oo", "................", "................", "................", "................"},
                    {"x......x..x...x.", "........x.......", "........o.......", "oooooooooooooooo", "................", ".............o.o", "................", "................"}
            },
            { // Disco
                    {"x...x...x...x...", "....x.......x...", "................", "o...o...o...o...", "..x...x...x...x.", "................", "................", "................"},
                    {"x...x...x...x...", "....x.......x...", "....o.......o...", "o...o...o...o...", "..x...x...x...x.", "................", "................", "-.-.-.-.-.-.-.-."}
            },
            { // Drum & Bass (half the grid = one bar of two-step)
                    {"x.........x.....", "....x.......x...", "................", "o.o.o.o.o.o.o.o.", "................", "................", "................", "................"},
                    {"x.........x.....", "....x..-.-..x.o.", "................", "o.o.o.o.o.o.o.o.", "..............o.", "................", "................", "................"}
            },
            { // Bossa nova
                    {"x..ox..ox..ox..o", "................", "o..o..o...o..o..", "oooooooooooooooo", "................", "................", "................", "................"},
                    {"x..ox..ox..ox..o", "................", "..o..o...o..o...", "oooooooooooooooo", "................", "................", "................", "o...o...o...o..."}
            }
    };

    public static void apply(Project p, int preset) {
        p.bpm = BPM[preset];
        p.swing = SWING[preset] / 100f;
        for (int k = 0; k < 2; k++) {
            p.clearPattern(k);
            p.length[k] = Project.STEPS;
            for (int t = 0; t < Project.TRACKS; t++) {
                String row = PAT[preset][k][t];
                for (int s = 0; s < Project.STEPS && s < row.length(); s++) p.steps[k][t][s] = (byte) val(row.charAt(s));
            }
        }
        p.chain = new int[]{0, 0, 0, 1};
    }

    private static int val(char c) {
        switch (c) {
            case 'x': return 3;
            case 'o': return 2;
            case '-': return 1;
            default: return 0;
        }
    }

    // density of extra hits added per track when generating
    private static final float[] ADD = {0.06f, 0.04f, 0.04f, 0.14f, 0.05f, 0.04f, 0.04f, 0.04f};

    /** Write a fresh, randomised beat in the style of a preset into pattern dst. */
    public static void generate(Project p, int dst, int preset, Random rnd) {
        int k = rnd.nextBoolean() ? 0 : 1;
        p.clearPattern(dst);
        p.length[dst] = Project.STEPS;
        for (int t = 0; t < Project.TRACKS; t++) {
            String row = PAT[preset][k][t];
            boolean rowEmpty = row.replace(".", "").isEmpty();
            for (int s = 0; s < Project.STEPS; s++) {
                int v = val(row.charAt(s));
                boolean downbeat = s % 4 == 0;
                if (v > 0) {
                    double keep = (t == 0 && downbeat) || (t == 1 && (s == 4 || s == 12)) ? 1.0 : 0.82;
                    if (rnd.nextDouble() < keep) p.steps[dst][t][s] = (byte) v;
                } else {
                    float add = ADD[t] * (rowEmpty ? 0.5f : 1f);
                    if (rnd.nextDouble() < add) {
                        int nv = (t == 1 || t == 3) ? 1 : 2;
                        if (rnd.nextDouble() < 0.2) nv = 3;
                        p.steps[dst][t][s] = (byte) nv;
                    }
                }
            }
        }
        // occasional tom fill at the end
        if (rnd.nextDouble() < 0.35) {
            for (int s = 12; s < 16; s++) {
                if (rnd.nextDouble() < 0.55) p.steps[dst][rnd.nextBoolean() ? 5 : 6][s] = 2;
            }
        }
    }

    /** Small random variations: flips a handful of steps and nudges velocities. */
    public static void mutate(Project p, int dst, Random rnd) {
        int len = p.length[dst];
        int changes = 3 + rnd.nextInt(4);
        for (int c = 0; c < changes; c++) {
            int t = rnd.nextInt(Project.TRACKS);
            if (rnd.nextDouble() < 0.5) t = 3; // hats are the most fun to mutate
            int s = rnd.nextInt(len);
            byte cur = p.steps[dst][t][s];
            if (cur == 0) {
                p.steps[dst][t][s] = (byte) (1 + rnd.nextInt(2));
            } else if (rnd.nextDouble() < 0.5) {
                if (!(t == 0 && s % 4 == 0)) p.steps[dst][t][s] = 0;
            } else {
                p.steps[dst][t][s] = (byte) (1 + rnd.nextInt(3));
            }
        }
    }

    /** Evenly distributes hits across len steps (Bjorklund-equivalent), rotated. */
    public static boolean[] euclid(int hits, int len, int rotate) {
        boolean[] out = new boolean[len];
        if (len <= 0 || hits <= 0) return out;
        if (hits > len) hits = len;
        for (int i = 0; i < len; i++) {
            int src = ((i - rotate) % len + len) % len;
            out[i] = ((src * hits) % len) < hits;
        }
        return out;
    }
}
