package com.dailyapps.fretatlas;

import java.util.ArrayList;
import java.util.List;

public class Theory {
    public static final int BG = 0xFF12161C, PANEL = 0xFF1C222B, TEXT = 0xFFE8ECF1,
            DIM = 0xFF8B96A5, ACC = 0xFFF2A33A, TEAL = 0xFF3CC8B4, LINE = 0xFF2E3744;

    public static final String[] SHARP = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
    public static final String[] FLAT = {"C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B"};
    public static final String[] DEG = {"1", "b2", "2", "b3", "3", "4", "b5", "5", "b6", "6", "b7", "7"};
    public static final String[] INTERVALS = {"unison", "minor 2nd", "major 2nd", "minor 3rd", "major 3rd",
            "perfect 4th", "tritone", "perfect 5th", "minor 6th", "major 6th", "minor 7th", "major 7th"};

    public static String note(int pc, boolean flats) {
        pc = ((pc % 12) + 12) % 12;
        return flats ? FLAT[pc] : SHARP[pc];
    }

    public static final String[] SCALE_NAMES = {
            "Major", "Natural minor", "Major pentatonic", "Minor pentatonic", "Blues",
            "Dorian", "Phrygian", "Lydian", "Mixolydian", "Locrian",
            "Harmonic minor", "Melodic minor", "Phrygian dominant", "Whole tone", "Diminished (W-H)"};
    public static final int[][] SCALES = {
            {0, 2, 4, 5, 7, 9, 11}, {0, 2, 3, 5, 7, 8, 10}, {0, 2, 4, 7, 9}, {0, 3, 5, 7, 10}, {0, 3, 5, 6, 7, 10},
            {0, 2, 3, 5, 7, 9, 10}, {0, 1, 3, 5, 7, 8, 10}, {0, 2, 4, 6, 7, 9, 11}, {0, 2, 4, 5, 7, 9, 10}, {0, 1, 3, 5, 6, 8, 10},
            {0, 2, 3, 5, 7, 8, 11}, {0, 2, 3, 5, 7, 9, 11}, {0, 1, 4, 5, 7, 8, 10}, {0, 2, 4, 6, 8, 10}, {0, 2, 3, 5, 6, 8, 9, 11}};

    public static final String[] CHORD_SYM = {"", "m", "7", "maj7", "m7", "dim", "dim7", "m7b5", "aug", "sus2",
            "sus4", "6", "m6", "add9", "9", "m9", "maj9", "7sus4", "5"};
    public static final String[] CHORD_LONG = {"major", "minor", "dominant 7th", "major 7th", "minor 7th", "diminished",
            "diminished 7th", "half-diminished", "augmented", "suspended 2nd", "suspended 4th", "major 6th", "minor 6th",
            "add 9", "dominant 9th", "minor 9th", "major 9th", "7th suspended 4th", "power chord"};
    public static final int[][] CHORDS = {
            {0, 4, 7}, {0, 3, 7}, {0, 4, 7, 10}, {0, 4, 7, 11}, {0, 3, 7, 10}, {0, 3, 6}, {0, 3, 6, 9}, {0, 3, 6, 10},
            {0, 4, 8}, {0, 2, 7}, {0, 5, 7}, {0, 4, 7, 9}, {0, 3, 7, 9}, {0, 2, 4, 7}, {0, 2, 4, 7, 10}, {0, 2, 3, 7, 10},
            {0, 2, 4, 7, 11}, {0, 5, 7, 10}, {0, 7}};

    public static final String[] INST_NAMES = {
            "Guitar - Standard", "Guitar - Drop D", "Guitar - DADGAD", "Guitar - Open G", "Guitar - Open D",
            "Guitar - Open E", "Guitar - Half step down", "Bass - 4 string", "Bass - 5 string",
            "Ukulele - GCEA", "Ukulele - Baritone DGBE", "Mandolin - GDAE"};
    // lowest string first (index 0 is drawn at the bottom)
    public static final int[][] TUNINGS = {
            {40, 45, 50, 55, 59, 64}, {38, 45, 50, 55, 59, 64}, {38, 45, 50, 55, 57, 62}, {38, 43, 50, 55, 59, 62},
            {38, 45, 50, 54, 57, 62}, {40, 47, 52, 56, 59, 64}, {39, 44, 49, 54, 58, 63}, {28, 33, 38, 43},
            {23, 28, 33, 38, 43}, {67, 60, 64, 69}, {50, 55, 59, 64}, {55, 62, 69, 76}};

    public static String tuningLabel(int inst, boolean flats) {
        StringBuilder sb = new StringBuilder();
        for (int m : TUNINGS[inst]) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(note(m, flats));
        }
        return sb.toString();
    }

    public static String chordName(int root, int type, boolean flats) {
        return note(root, flats) + CHORD_SYM[type];
    }

    public static String fretString(int[] fr) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fr.length; i++) {
            if (i > 0) sb.append('-');
            sb.append(fr[i] < 0 ? "x" : String.valueOf(fr[i]));
        }
        return sb.toString();
    }

    public static int[] midiOf(int[] tuning, int[] fr) {
        int c = 0;
        for (int f : fr) if (f >= 0) c++;
        int[] out = new int[c];
        int k = 0;
        for (int s = 0; s < fr.length; s++) if (fr[s] >= 0) out[k++] = tuning[s] + fr[s];
        return out;
    }

    /** Returns list of {root, chordType}, chords whose root is the bass note first. */
    public static List<int[]> matches(int[] midi) {
        List<int[]> out = new ArrayList<>();
        if (midi.length == 0) return out;
        boolean[] has = new boolean[12];
        int bassMidi = 999;
        for (int m : midi) {
            has[m % 12] = true;
            if (m < bassMidi) bassMidi = m;
        }
        int bass = bassMidi % 12;
        List<int[]> second = new ArrayList<>();
        for (int r = 0; r < 12; r++) {
            if (!has[r]) continue;
            int mask = 0;
            for (int p = 0; p < 12; p++) if (has[p]) mask |= 1 << ((p - r + 12) % 12);
            for (int t = 0; t < CHORDS.length; t++) {
                int tm = 0;
                for (int iv : CHORDS[t]) tm |= 1 << iv;
                int tm2 = CHORDS[t].length >= 5 ? (tm & ~(1 << 7)) : tm;
                if (mask == tm || mask == tm2) {
                    if (r == bass) out.add(new int[]{r, t});
                    else second.add(new int[]{r, t});
                }
            }
        }
        out.addAll(second);
        return out;
    }

    public static String describe(int[] midi, boolean flats) {
        if (midi.length == 0) return "";
        boolean[] has = new boolean[12];
        int bassMidi = 999;
        for (int m : midi) {
            has[m % 12] = true;
            if (m < bassMidi) bassMidi = m;
        }
        int uniq = 0;
        for (boolean b : has) if (b) uniq++;
        int bass = bassMidi % 12;
        if (uniq == 1) return "Single note " + note(bass, flats);
        List<int[]> ms = matches(midi);
        if (ms.isEmpty()) {
            if (uniq == 2) {
                int other = -1;
                for (int p = 0; p < 12; p++) if (has[p] && p != bass) other = p;
                return "Interval: " + INTERVALS[(other - bass + 12) % 12];
            }
            return "No standard chord name";
        }
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (int[] m : ms) {
            if (shown >= 3) break;
            if (shown > 0) sb.append("  or  ");
            sb.append(chordName(m[0], m[1], flats));
            if (m[0] != bass) sb.append('/').append(note(bass, flats));
            shown++;
        }
        return sb.toString();
    }
}
