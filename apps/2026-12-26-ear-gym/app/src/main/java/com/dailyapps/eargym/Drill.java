package com.dailyapps.eargym;

import java.util.ArrayList;

/** Static data for the three drill modes and the note-event builder. */
public class Drill {
    public static final String[] MODE_TITLES = {"Intervals", "Chords", "Scales & modes"};
    public static final String[] MODE_SUB = {
        "Name the distance between two notes",
        "Name the quality of a chord",
        "Name the scale or mode you hear"
    };

    public static final String[][] NAMES = {
        {"Minor 2nd", "Major 2nd", "Minor 3rd", "Major 3rd", "Perfect 4th", "Tritone",
         "Perfect 5th", "Minor 6th", "Major 6th", "Minor 7th", "Major 7th", "Octave"},
        {"Major", "Minor", "Diminished", "Augmented", "Sus2", "Sus4",
         "Dominant 7th", "Major 7th", "Minor 7th"},
        {"Major", "Natural minor", "Dorian", "Phrygian", "Lydian", "Mixolydian",
         "Harmonic minor", "Major pentatonic", "Minor pentatonic", "Blues"}
    };

    public static final String[][] HINTS = {
        {"Jaws theme", "Happy Birthday (first two notes)", "Greensleeves", "When the Saints Go Marching In",
         "Here Comes the Bride", "The Simpsons theme", "Twinkle Twinkle Little Star", "Go Down Moses",
         "My Bonnie Lies Over the Ocean", "Somewhere (West Side Story)", "Take On Me (chorus leap)",
         "Somewhere Over the Rainbow"},
        {"Bright and stable", "Darker, sadder", "Tense, two stacked minor thirds", "Dreamy, unresolved, symmetrical",
         "Open and airy, wants to resolve to 3rd", "Open, suspended, leans to major or minor",
         "Bluesy tension, wants to resolve", "Lush and jazzy", "Mellow, smooth minor colour"},
        {"Happy, do-re-mi", "Sad, the 6th and 7th are lowered", "Minor with a bright raised 6th",
         "Minor with a dark flat 2nd, Spanish feel", "Major with a dreamy raised 4th",
         "Major with a flat 7th, rock and folk", "Minor with a raised 7th, exotic",
         "Five notes, no half steps, open and sunny", "Five notes, the rock solo scale",
         "Minor pentatonic plus a flat 5th blue note"}
    };

    public static final int[][][] OFFSETS = {
        {{1}, {2}, {3}, {4}, {5}, {6}, {7}, {8}, {9}, {10}, {11}, {12}},
        {{0, 4, 7}, {0, 3, 7}, {0, 3, 6}, {0, 4, 8}, {0, 2, 7}, {0, 5, 7},
         {0, 4, 7, 10}, {0, 4, 7, 11}, {0, 3, 7, 10}},
        {{0, 2, 4, 5, 7, 9, 11, 12}, {0, 2, 3, 5, 7, 8, 10, 12}, {0, 2, 3, 5, 7, 9, 10, 12},
         {0, 1, 3, 5, 7, 8, 10, 12}, {0, 2, 4, 6, 7, 9, 11, 12}, {0, 2, 4, 5, 7, 9, 10, 12},
         {0, 2, 3, 5, 7, 8, 11, 12}, {0, 2, 4, 7, 9, 12}, {0, 3, 5, 7, 10, 12}, {0, 3, 5, 6, 7, 10, 12}}
    };

    public static final int[] DEFAULT_MASK = {
        (1 << 2) | (1 << 3) | (1 << 4) | (1 << 6) | (1 << 11),
        (1 << 0) | (1 << 1) | (1 << 2) | (1 << 3),
        (1 << 0) | (1 << 1) | (1 << 2)
    };

    public static int count(int mode) {
        return NAMES[mode].length;
    }

    /**
     * Builds note events {midi, startSeconds, durationSeconds}.
     * style: intervals 0=up 1=down 2=together; chords 0=block 1=arpeggio; scales ignored.
     */
    public static ArrayList<double[]> build(int mode, int item, int root, int style) {
        ArrayList<double[]> ev = new ArrayList<double[]>();
        int[] off = OFFSETS[mode][item];
        if (mode == 0) {
            int top = root + off[0];
            if (style == 2) {
                ev.add(new double[]{root, 0, 1.8});
                ev.add(new double[]{top, 0, 1.8});
            } else if (style == 1) {
                ev.add(new double[]{top, 0, 0.9});
                ev.add(new double[]{root, 0.9, 1.1});
            } else {
                ev.add(new double[]{root, 0, 0.9});
                ev.add(new double[]{top, 0.9, 1.1});
            }
        } else if (mode == 1) {
            for (int i = 0; i < off.length; i++) {
                if (style == 1) {
                    ev.add(new double[]{root + off[i], i * 0.38, 1.5});
                } else {
                    ev.add(new double[]{root + off[i], 0, 2.0});
                }
            }
        } else {
            for (int i = 0; i < off.length; i++) {
                ev.add(new double[]{root + off[i], i * 0.4, i == off.length - 1 ? 1.0 : 0.45});
            }
        }
        return ev;
    }
}
