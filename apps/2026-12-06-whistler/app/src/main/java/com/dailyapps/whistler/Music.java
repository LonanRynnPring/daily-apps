package com.dailyapps.whistler;

public final class Music {
    private Music() { }

    public static final String[] NAMES = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
    private static final String FLAT = "♭";
    private static final String SHARP = "♯";
    private static final String[] DEG = {"1", FLAT + "2", "2", FLAT + "3", "3", "4", SHARP + "4", "5", FLAT + "6", "6", FLAT + "7", "7"};

    public static int pc(int midi) { return ((midi % 12) + 12) % 12; }

    public static String pcName(int pc) { return NAMES[((pc % 12) + 12) % 12]; }

    public static String name(int midi) { return NAMES[pc(midi)] + (Math.floorDiv(midi, 12) - 1); }

    public static double midiOf(double f) { return 69.0 + 12.0 * Math.log(f / 440.0) / Math.log(2.0); }

    public static double freqOf(double midi) { return 440.0 * Math.pow(2.0, (midi - 69.0) / 12.0); }

    /** Scale degree label of a pitch relative to the tonic. */
    public static String degree(int rel) { return DEG[((rel % 12) + 12) % 12]; }
}
