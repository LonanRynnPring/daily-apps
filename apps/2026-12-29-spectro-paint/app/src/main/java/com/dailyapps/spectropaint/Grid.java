package com.dailyapps.spectropaint;

/** Shared constants and note maths for the time x pitch canvas. */
final class Grid {
    static final int COLS = 96;
    static final int ROWS = 72;
    static final int BASE_MIDI = 45; // row 0 = A2

    static final String[] NOTE = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
    static final String[] SCALE_NAMES = {"Chromatic (all notes)", "Major", "Minor", "Pentatonic", "Minor pentatonic",
            "Blues", "Whole tone", "Dorian"};
    static final int[][] SCALES = {
            {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11},
            {0, 2, 4, 5, 7, 9, 11},
            {0, 2, 3, 5, 7, 8, 10},
            {0, 2, 4, 7, 9},
            {0, 3, 5, 7, 10},
            {0, 3, 5, 6, 7, 10},
            {0, 2, 4, 6, 8, 10},
            {0, 2, 3, 5, 7, 9, 10}};

    private Grid() {
    }

    static double freq(int row) {
        return 440.0 * Math.pow(2.0, (BASE_MIDI + row - 69) / 12.0);
    }

    static int pc(int row) {
        return (BASE_MIDI + row) % 12;
    }

    static String noteName(int row) {
        int m = BASE_MIDI + row;
        return NOTE[m % 12] + (m / 12 - 1);
    }

    static boolean inScale(int row, int root, int scale) {
        if (scale == 0) return true;
        int p = ((BASE_MIDI + row - root) % 12 + 12) % 12;
        for (int s : SCALES[scale]) if (s == p) return true;
        return false;
    }

    static int snap(int row, int root, int scale) {
        if (scale == 0) return row;
        for (int d = 0; d < 12; d++) {
            int a = row - d;
            if (a >= 0 && inScale(a, root, scale)) return a;
            int b = row + d;
            if (b < ROWS && inScale(b, root, scale)) return b;
        }
        return row;
    }
}
