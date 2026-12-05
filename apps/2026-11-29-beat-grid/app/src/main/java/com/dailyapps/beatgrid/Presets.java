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
        p.bassRoot = BASS_ROOT[preset];
        p.bassScale = BASS_SCALE[preset];
        for (int k = 0; k < 2; k++) generateBass(p, k, BASS_STYLE[preset], new Random(preset * 31L + k * 7L));
    }

    // ---------------------------------------------------------------- bass lines

    public static final String[] BASS_STYLES = {"Follow the kick", "Offbeat (house)", "Rolling acid 16ths",
            "Octave pump (disco)", "Walking", "Long sub notes (trap)"};
    // per starter beat: bass style, key and scale
    private static final int[] BASS_STYLE = {1, 0, 0, 2, 2, 0, 5, 3, 5, 4};
    private static final int[] BASS_ROOT = {9, 2, 4, 4, 5, 9, 0, 9, 5, 2};
    private static final int[] BASS_SCALE = {0, 2, 4, 4, 0, 7, 7, 2, 0, 2};

    /** Index of the scale degree closest to the given number of semitones above the root. */
    private static int degOf(int[] scale, int semis) {
        int best = 0, bestD = 99;
        for (int i = 0; i < scale.length; i++) {
            int d = Math.abs(scale[i] - semis);
            if (d < bestD) { bestD = d; best = i; }
        }
        return best;
    }

    private static int note(int deg, boolean acc, boolean slide) {
        int d = Math.max(0, Math.min(Project.BASS_ROWS - 1, deg));
        return d | Project.B_ON | (acc ? Project.B_ACC : 0) | (slide ? Project.B_SLIDE : 0);
    }

    /** Writes a bass line in the given style into pattern dst, shaped by its kick drum. */
    public static void generateBass(Project p, int dst, int style, Random rnd) {
        int[] sc = Project.SCALES[p.bassScale];
        int n = sc.length;
        int fifth = degOf(sc, 7), third = degOf(sc, 3), fourth = degOf(sc, 5), seventh = degOf(sc, 10);
        int oct = n;
        int[] b = p.bass[dst];
        for (int s = 0; s < Project.STEPS; s++) b[s] = 0;
        byte[] kick = p.steps[dst][0];
        // second half of the bar sometimes moves to another chord tone
        int[] moves = {0, 0, fourth, fifth, seventh, third};
        int alt = moves[rnd.nextInt(moves.length)];
        switch (style) {
            case 0: { // follow the kick
                boolean any = false;
                for (int s = 0; s < Project.STEPS; s++) {
                    if (kick[s] > 0) {
                        any = true;
                        int root = s >= 8 ? alt : 0;
                        double r = rnd.nextDouble();
                        int d = r < 0.7 ? root : (r < 0.85 ? root + oct : root + fifth);
                        b[s] = note(d, kick[s] == 3, false);
                    } else if (s > 0 && kick[(s + 1) % Project.STEPS] > 0 && rnd.nextDouble() < 0.25) {
                        b[s] = note((s >= 8 ? alt : 0) + (rnd.nextBoolean() ? fifth : oct), false, false);
                    }
                }
                if (!any) for (int s = 0; s < Project.STEPS; s += 4) b[s] = note(s >= 8 ? alt : 0, s == 0, false);
                break;
            }
            case 1: // offbeat house bass
                for (int s = 2; s < Project.STEPS; s += 4) {
                    int root = s >= 8 ? alt : 0;
                    b[s] = note(root + (rnd.nextDouble() < 0.2 ? oct : 0), false, false);
                    if (rnd.nextDouble() < 0.3 && s + 1 < Project.STEPS) b[s + 1] = note(root + oct, false, false);
                }
                break;
            case 2: { // rolling acid
                int[] pool = {0, 0, 0, oct, fifth, third, seventh, oct + third};
                for (int s = 0; s < Project.STEPS; s++) {
                    if (rnd.nextDouble() < (s % 4 == 0 ? 0.95 : 0.65)) {
                        int d = pool[rnd.nextInt(pool.length)] + (s >= 8 ? alt : 0);
                        if (d >= Project.BASS_ROWS) d -= oct;
                        boolean prevOn = s > 0 && (b[s - 1] & Project.B_ON) != 0;
                        b[s] = note(d, rnd.nextDouble() < 0.25, prevOn && rnd.nextDouble() < 0.22);
                    }
                }
                break;
            }
            case 3: // octave pump
                for (int s = 0; s < Project.STEPS; s += 2) {
                    int root = s >= 8 ? alt : 0;
                    b[s] = note(root + ((s / 2) % 2 == 0 ? 0 : oct), (s / 2) % 2 == 1, false);
                }
                break;
            case 4: { // walking
                int[][] walks = {{0, third, fifth, fourth}, {0, fifth, fourth, third}, {0, 1, third, fifth},
                        {oct, fifth, third, 1}};
                int[] w = walks[rnd.nextInt(walks.length)];
                for (int q = 0; q < 4; q++) {
                    b[q * 4] = note(w[q], q == 0, false);
                    if (rnd.nextDouble() < 0.35) b[q * 4 + 3] = note(q < 3 ? w[q + 1] + 1 : 1, false, false);
                }
                break;
            }
            default: { // long sub notes with glides
                for (int s = 0; s < Project.STEPS; s++) {
                    if (kick[s] > 0 || s == 0) {
                        int root = s >= 8 ? alt : 0;
                        b[s] = note(root, kick[s] == 3, false);
                        int hold = 1;
                        while (s + hold < Project.STEPS && kick[s + hold] == 0 && hold < 3) {
                            b[s + hold] = note(root, false, true);
                            hold++;
                        }
                        if (rnd.nextDouble() < 0.3 && s + hold < Project.STEPS && kick[s + hold] == 0) {
                            b[s + hold] = note(root + (rnd.nextBoolean() ? oct : fifth), false, true);
                        }
                    }
                }
                break;
            }
        }
    }

    /** Small random changes to a bass line: nudged notes, accents and slides. */
    public static void mutateBass(Project p, int dst, Random rnd) {
        int len = p.length[dst];
        int[] b = p.bass[dst];
        int changes = 2 + rnd.nextInt(3);
        for (int c = 0; c < changes; c++) {
            int s = rnd.nextInt(len);
            int v = b[s];
            if ((v & Project.B_ON) == 0) {
                int prev = s > 0 ? b[s - 1] : 0;
                int deg = (prev & Project.B_ON) != 0 ? (prev & Project.B_DEG) : 0;
                b[s] = note(deg + (rnd.nextBoolean() ? 1 : 0), false, false);
                continue;
            }
            double r = rnd.nextDouble();
            int deg = v & Project.B_DEG;
            if (r < 0.45) {
                int nd = deg + (rnd.nextBoolean() ? 1 : -1) * (1 + rnd.nextInt(2));
                b[s] = (v & ~Project.B_DEG) | Math.max(0, Math.min(Project.BASS_ROWS - 1, nd));
            } else if (r < 0.65) {
                b[s] = v ^ Project.B_ACC;
            } else if (r < 0.85 && s > 0) {
                b[s] = v ^ Project.B_SLIDE;
            } else if (s % 4 != 0) {
                b[s] = 0;
            }
        }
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
