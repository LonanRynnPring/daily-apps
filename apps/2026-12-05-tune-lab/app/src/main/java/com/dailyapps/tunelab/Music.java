package com.dailyapps.tunelab;

/** Note maths, temperaments, tunings and interval names. */
public final class Music {
    private Music() {}

    public static final String[] SHARP = {"C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B"};
    public static final String[] FLAT = {"C", "D♭", "D", "E♭", "E", "F", "G♭", "G", "A♭", "A", "B♭", "B"};
    public static final String[] SOLF = {"Do", "Do♯", "Re", "Re♯", "Mi", "Fa", "Fa♯", "Sol", "Sol♯", "La", "La♯", "Si"};
    public static final String[] NOTATIONS = {"Sharps (C♯)", "Flats (D♭)", "Solfège (Do Re Mi)"};

    public static final String[] TEMPERAMENTS = {"Equal", "Just (5-limit)", "Pythagorean",
            "¼-comma meantone", "Werckmeister III", "Vallotti"};

    private static final double[] JUST = {1, 16 / 15.0, 9 / 8.0, 6 / 5.0, 5 / 4.0, 4 / 3.0, 45 / 32.0,
            3 / 2.0, 8 / 5.0, 5 / 3.0, 9 / 5.0, 15 / 8.0};
    private static final double[] PYTH = {1, 256 / 243.0, 9 / 8.0, 32 / 27.0, 81 / 64.0, 4 / 3.0,
            729 / 512.0, 3 / 2.0, 128 / 81.0, 27 / 16.0, 16 / 9.0, 243 / 128.0};
    private static final double[] MEANTONE = {0, -24.0, -6.8, 10.3, -13.7, 3.4, -20.5, -3.4, -27.4, -10.3, 6.8, -17.1};
    private static final double[] WERCK = {0, -9.8, -7.8, -5.9, -9.8, -2.0, -11.7, -3.9, -7.8, -11.7, -3.9, -7.8};
    private static final double[] VALLOTTI = {5.9, 0, 2.0, 3.9, -2.0, 7.8, -2.0, 3.9, 2.0, 0, 5.9, -3.9};

    public static final String[] TRANSPOSE_NAMES = {"Concert pitch (C)", "B♭ instrument (+2)",
            "E♭ instrument (+9)", "F instrument (+7)", "A instrument (+3)", "G instrument (+5)"};
    public static final int[] TRANSPOSE = {0, 2, 9, 7, 3, 5};

    public static final String[] INTERVALS = {"Unison", "Minor 2nd", "Major 2nd", "Minor 3rd", "Major 3rd",
            "Perfect 4th", "Tritone", "Perfect 5th", "Minor 6th", "Major 6th", "Minor 7th", "Major 7th"};

    public static final String[] TUNING_NAMES = {
            "Chromatic (any note)",
            "Guitar · Standard", "Guitar · Drop D", "Guitar · DADGAD", "Guitar · Open G",
            "Guitar · Open D", "Guitar · Open E", "Guitar · Half step down", "Guitar · 7-string",
            "Bass · 4-string", "Bass · 5-string",
            "Ukulele · GCEA", "Ukulele · Baritone DGBE",
            "Violin", "Viola", "Cello", "Double bass",
            "Mandolin", "Banjo · Open G"};
    public static final int[][] TUNING_NOTES = {
            {},
            {40, 45, 50, 55, 59, 64}, {38, 45, 50, 55, 59, 64}, {38, 45, 50, 55, 57, 62}, {38, 43, 50, 55, 59, 62},
            {38, 45, 50, 54, 57, 62}, {40, 47, 52, 56, 59, 64}, {39, 44, 49, 54, 58, 63}, {35, 40, 45, 50, 55, 59, 64},
            {28, 33, 38, 43}, {23, 28, 33, 38, 43},
            {67, 60, 64, 69}, {50, 55, 59, 64},
            {55, 62, 69, 76}, {48, 55, 62, 69}, {36, 43, 50, 57}, {28, 33, 38, 43},
            {55, 62, 69, 76}, {67, 50, 55, 59, 62}};

    private static final double LN2 = Math.log(2);

    public static int mod12(int m) { return ((m % 12) + 12) % 12; }

    public static double midiFreq(double midi, double a4) { return a4 * Math.pow(2, (midi - 69) / 12.0); }

    public static double freqMidi(double f, double a4) { return 69 + 12 * Math.log(f / a4) / LN2; }

    public static double cents(double f, double target) { return 1200 * Math.log(f / target) / LN2; }

    private static double raw(int t, int deg) {
        switch (t) {
            case 1: return 1200.0 * Math.log(JUST[deg]) / LN2 - 100.0 * deg;
            case 2: return 1200.0 * Math.log(PYTH[deg]) / LN2 - 100.0 * deg;
            case 3: return MEANTONE[deg];
            case 4: return WERCK[deg];
            case 5: return VALLOTTI[deg];
            default: return 0;
        }
    }

    /** Offset in cents from equal temperament for a pitch class; A always stays at the A4 reference. */
    public static double tempOffset(int temperament, int root, int pc) {
        if (temperament <= 0 || temperament >= TEMPERAMENTS.length) return 0;
        return raw(temperament, mod12(pc - root)) - raw(temperament, mod12(9 - root));
    }

    public static double targetFreq(int midi, Settings s) {
        return midiFreq(midi, s.a4) * Math.pow(2, tempOffset(s.temperament, s.root, mod12(midi)) / 1200.0);
    }

    /** Nearest note (taking the temperament into account) to a frequency. */
    public static int nearest(double f, Settings s) {
        int m = (int) Math.round(freqMidi(f, s.a4));
        int best = m;
        double bestAbs = 1e9;
        for (int k = m - 1; k <= m + 1; k++) {
            double c = Math.abs(cents(f, targetFreq(k, s)));
            if (c < bestAbs) { bestAbs = c; best = k; }
        }
        return best;
    }

    public static String pcName(int pc, int notation) {
        pc = mod12(pc);
        if (notation == 1) return FLAT[pc];
        if (notation == 2) return SOLF[pc];
        return SHARP[pc];
    }

    /** Written name (after transposition) without octave. */
    public static String name(int midi, Settings s) { return pcName(midi + s.transpose, s.notation); }

    public static int octave(int midi) { return Math.floorDiv(midi, 12) - 1; }

    public static String nameOct(int midi, Settings s) {
        int w = midi + s.transpose;
        return pcName(w, s.notation) + octave(w);
    }

    /** Deviation of the just interval from equal temperament in cents. */
    public static double justDev(int semis) {
        return 1200.0 * Math.log(JUST[mod12(semis)]) / LN2 - 100.0 * mod12(semis);
    }

    public static String signed(double c) {
        long r = Math.round(c);
        if (r > 0) return "+" + r;
        if (r < 0) return "−" + (-r);
        return "0";
    }

    public static String signed1(double c) {
        double r = Math.round(c * 10) / 10.0;
        if (r > 0) return "+" + r;
        if (r < 0) return "−" + (-r);
        return "0.0";
    }
}
