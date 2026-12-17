package com.dailyapps.orbitsling;

/**
 * "Slow Orbit": an original 32-bar piece (A A' B A'') synthesised sample by sample, so the app
 * ships no audio files. Warm pads, a round bass, plucked arpeggios, a bell melody and light
 * percussion, with a tempo-synced echo.
 */
final class Music {
    private static final int TABLE = 2048;
    private static final float[] SIN = new float[TABLE];
    static {
        for (int i = 0; i < TABLE; i++) SIN[i] = (float) Math.sin(i * 2 * Math.PI / TABLE);
    }

    private static final int PAD = 0, BASS = 1, PLUCK = 2, BELL = 3, KICK = 4, SHAKER = 5;
    private static final int VOICES = 40;
    private static final int BARS = 32;

    // chords as MIDI notes: bass root, then the pad voicing
    private static final int[] DMAJ = {38, 57, 61, 64, 66};
    private static final int[] BMIN = {35, 57, 59, 62, 66};
    private static final int[] GMAJ = {31, 55, 59, 62, 66};
    private static final int[] ASUS = {33, 57, 59, 62, 64};
    private static final int[] EMIN = {40, 55, 59, 62, 64};
    private static final int[] FSMIN = {42, 57, 61, 64, 66};
    private static final int[] AMAJ = {33, 57, 61, 64, 69};

    private static final int[][] VERSE = {DMAJ, DMAJ, BMIN, BMIN, GMAJ, GMAJ, ASUS, AMAJ};
    private static final int[][] BRIDGE = {EMIN, EMIN, FSMIN, FSMIN, GMAJ, GMAJ, ASUS, AMAJ};

    /** Melody, one row per bar: {eighth, MIDI note, length in eighths} repeated. */
    private static final int[][] TUNE_A = {
            {0, 78, 3, 3, 76, 1, 4, 74, 4}, {2, 69, 2, 4, 73, 4}, {0, 74, 3, 3, 73, 1, 4, 71, 4}, {4, 66, 4},
            {0, 71, 2, 2, 74, 2, 4, 78, 4}, {0, 76, 2, 2, 74, 6}, {0, 76, 4, 4, 74, 2, 6, 71, 2}, {0, 73, 8},
    };
    private static final int[][] TUNE_B = {
            {0, 79, 3, 3, 78, 3, 6, 76, 2}, {0, 71, 6, 6, 74, 2}, {0, 81, 3, 3, 78, 3, 6, 76, 2}, {0, 73, 8},
            {0, 74, 2, 2, 78, 2, 4, 83, 4}, {0, 81, 4, 4, 78, 4}, {0, 76, 2, 2, 74, 2, 4, 76, 4}, {0, 81, 6},
    };
    private static final int[] ARP = {0, 1, 2, 3, 2, 1, 3, 2};

    private final int rate;
    private final int eighth; // samples per eighth note
    private long pos;

    private final int[] type = new int[VOICES];
    private final int[] age = new int[VOICES];
    private final int[] len = new int[VOICES];
    private final float[] inc = new float[VOICES];
    private final float[] ph = new float[VOICES];
    private final float[] ph2 = new float[VOICES];
    private final float[] amp = new float[VOICES];
    private final boolean[] on = new boolean[VOICES];

    private final float[] echo;
    private int echoAt;
    private float echoLow, noiseLast;
    private int seed = 0x2545F491;
    private float fade;

    Music(int rate) {
        this.rate = rate;
        eighth = Math.round(rate * 60f / 84f / 2f);
        echo = new float[eighth * 3 / 2];
    }

    private static float hz(int midi) {
        return (float) (440.0 * Math.pow(2.0, (midi - 69) / 12.0));
    }

    private void note(int kind, int midi, int samples, float volume) {
        int slot = 0;
        float oldest = -1f;
        for (int i = 0; i < VOICES; i++) {
            if (!on[i]) {
                slot = i;
                break;
            }
            float done = age[i] / (float) len[i];
            if (done > oldest) {
                oldest = done;
                slot = i;
            }
        }
        on[slot] = true;
        type[slot] = kind;
        age[slot] = 0;
        len[slot] = Math.max(1, samples);
        inc[slot] = hz(midi) * TABLE / rate;
        ph[slot] = 0f;
        ph2[slot] = 0f;
        amp[slot] = volume;
    }

    /** Schedules whatever starts on this eighth note. */
    private void sequence(int step) {
        int bar = (step / 8) % BARS;
        int beat = step % 8;
        int section = bar / 8;
        int[] chord = section == 2 ? BRIDGE[bar % 8] : VERSE[bar % 8];

        if (beat == 0) {
            for (int i = 1; i < chord.length; i++) note(PAD, chord[i], eighth * 9, 0.035f);
        }
        if (beat == 0) note(BASS, chord[0], eighth * 4, 0.15f);
        if (beat == 5) note(BASS, chord[0], eighth * 2, 0.09f);
        if (beat == 7 && bar % 2 == 1) note(BASS, chord[0] + 12, eighth, 0.07f);

        // arpeggio: sparse to begin with, then every eighth
        if (section > 0 || beat % 2 == 0) {
            note(PLUCK, chord[1 + ARP[beat]] + 12, eighth * 2, beat % 4 == 0 ? 0.06f : 0.042f);
        }

        if (section > 0) {
            int[] tune = section == 2 ? TUNE_B[bar % 8] : TUNE_A[bar % 8];
            for (int i = 0; i + 2 < tune.length; i += 3) {
                if (tune[i] == beat) note(BELL, tune[i + 1], eighth * tune[i + 2] + eighth, 0.085f);
            }
            if (beat == 0 || beat == 4) note(KICK, 33, eighth, beat == 0 ? 0.16f : 0.11f);
            if (beat % 2 == 1) note(SHAKER, 60, eighth / 3, 0.035f);
        }
    }

    private float noise() {
        seed ^= seed << 13;
        seed ^= seed >>> 17;
        seed ^= seed << 5;
        return (seed & 0xFFFF) / 32768f - 1f;
    }

    private static float wave(float p) {
        return SIN[((int) p) & (TABLE - 1)];
    }

    /** Fills out[0..count) with the next stretch of music, fading in or out as asked. */
    void render(float[] out, int count, boolean playing) {
        for (int s = 0; s < count; s++) {
            fade += ((playing ? 1f : 0f) - fade) * 0.0002f;
            if (!playing && fade < 0.001f) {
                out[s] = 0f;
                continue;
            }
            if (pos % eighth == 0) sequence((int) ((pos / eighth) % (BARS * 8)));
            pos++;
            float dry = 0f, send = 0f;
            for (int v = 0; v < VOICES; v++) {
                if (!on[v]) continue;
                int a = age[v]++;
                if (a >= len[v]) {
                    on[v] = false;
                    continue;
                }
                float k = a / (float) len[v];
                float t = a / (float) rate;
                float p = ph[v];
                float x;
                switch (type[v]) {
                    case PAD: {
                        float env = Math.min(1f, t / 0.5f) * Math.min(1f, (1f - k) * 3.5f);
                        ph[v] = p + inc[v] * 0.997f;
                        ph2[v] += inc[v] * 1.003f;
                        x = (wave(p) + wave(ph2[v]) + 0.18f * wave(p * 2)) * env;
                        dry += x * amp[v];
                        break;
                    }
                    case BASS: {
                        float env = Math.min(1f, t / 0.012f) * (1f - k * k);
                        ph[v] = p + inc[v];
                        x = (wave(p) + 0.3f * wave(p * 2)) * env;
                        dry += x * amp[v];
                        break;
                    }
                    case PLUCK: {
                        float env = Math.min(1f, t / 0.004f) * (1f - k) * (1f - k) * (1f - k);
                        ph[v] = p + inc[v];
                        x = (wave(p) + 0.35f * wave(p * 2) * (1f - k) + 0.15f * wave(p * 3) * (1f - k)) * env * amp[v];
                        dry += x;
                        send += x * 0.6f;
                        break;
                    }
                    case BELL: {
                        float env = Math.min(1f, t / 0.008f) * (1f - k) * (1f - k);
                        ph[v] = p + inc[v] * (1f + 0.003f * wave(t * 5f * TABLE) * Math.min(1f, t * 2f));
                        ph2[v] += inc[v] * 2.76f;
                        x = (wave(p) + 0.25f * wave(p * 2) + 0.18f * wave(ph2[v]) * Math.max(0f, 1f - t * 4f))
                                * env * amp[v];
                        dry += x;
                        send += x * 0.5f;
                        break;
                    }
                    case KICK: {
                        float env = Math.min(1f, t / 0.004f) * (1f - k) * (1f - k);
                        ph[v] = p + (55f + 75f * Math.max(0f, 1f - t * 18f)) * TABLE / rate;
                        dry += wave(p) * env * amp[v];
                        break;
                    }
                    default: {
                        float n = noise();
                        float high = n - noiseLast;
                        noiseLast = n;
                        dry += high * (1f - k) * Math.min(1f, t / 0.003f) * amp[v];
                        break;
                    }
                }
            }
            float back = echo[echoAt];
            echoLow += (back - echoLow) * 0.45f;
            echo[echoAt] = send + echoLow * 0.42f;
            echoAt = (echoAt + 1) % echo.length;
            out[s] = (dry + back * 0.6f) * fade;
        }
    }
}
