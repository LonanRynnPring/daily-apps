package com.dailyapps.laserbounce;

/**
 * "Neon Mirrors": an original 32-bar synthwave loop in A minor (verse, chorus, breakdown,
 * chorus), synthesised sample by sample so the app ships no audio files.
 */
final class Music {
    private static final int TABLE = 2048;
    private static final float[] SINE = new float[TABLE];
    private static final float[] SOFTSAW = new float[TABLE];
    private static final float[] HOLLOW = new float[TABLE];

    static {
        for (int i = 0; i < TABLE; i++) {
            double a = i * 2 * Math.PI / TABLE;
            SINE[i] = (float) Math.sin(a);
            // a few harmonics only, so nothing aliases or grates
            SOFTSAW[i] = (float) (0.6 * (Math.sin(a) + Math.sin(2 * a) / 2 + Math.sin(3 * a) / 3 + Math.sin(4 * a) / 4));
            HOLLOW[i] = (float) (0.8 * (Math.sin(a) + Math.sin(3 * a) / 4 + Math.sin(5 * a) / 10));
        }
    }

    private static final int PAD = 0, BASS = 1, ARP = 2, LEAD = 3, KICK = 4, SNARE = 5, HAT = 6;
    private static final int VOICES = 40;
    private static final int BARS = 32;

    // bass root, then three chord notes (MIDI)
    private static final int[] AM = {33, 57, 60, 64};
    private static final int[] F = {29, 57, 60, 65};
    private static final int[] C = {36, 55, 60, 64};
    private static final int[] G = {31, 55, 59, 62};
    private static final int[] DM = {38, 57, 62, 65};
    private static final int[] E = {28, 56, 59, 64};

    private static final int[][] MAIN = {AM, F, C, G, AM, F, C, G};
    private static final int[][] BREAK = {DM, DM, AM, AM, F, F, E, E};

    /** Melody, one row per bar: {sixteenth, MIDI note, length in sixteenths} repeated. */
    private static final int[][] TUNE = {
            {0, 76, 6, 6, 74, 2, 8, 72, 4, 12, 69, 4},
            {0, 72, 10, 12, 74, 4},
            {0, 76, 6, 6, 79, 2, 8, 76, 8},
            {0, 74, 12, 12, 71, 4},
            {0, 76, 6, 6, 74, 2, 8, 72, 4, 12, 76, 4},
            {0, 81, 8, 8, 77, 8},
            {0, 79, 6, 6, 76, 2, 8, 72, 8},
            {0, 74, 14},
    };

    private final int rate;
    private final int step; // samples per sixteenth
    private long pos;
    private float fade;

    private final int[] type = new int[VOICES];
    private final int[] age = new int[VOICES];
    private final int[] len = new int[VOICES];
    private final float[] inc = new float[VOICES];
    private final float[] ph = new float[VOICES];
    private final float[] ph2 = new float[VOICES];
    private final float[] amp = new float[VOICES];
    private final float[] low = new float[VOICES];
    private final boolean[] on = new boolean[VOICES];

    private final float[] echo;
    private int echoAt;
    private float echoLow, lastNoise;
    private int seed = 0x1F2E3D4C;

    Music(int rate) {
        this.rate = rate;
        step = Math.round(rate * 60f / 104f / 4f);
        echo = new float[step * 3];
    }

    /** Call before playback (re)starts so it swells in rather than jumping in. */
    void fadeIn() {
        fade = 0f;
    }

    private static float hz(int midi) {
        return (float) (440.0 * Math.pow(2.0, (midi - 69) / 12.0));
    }

    private void note(int kind, int midi, int samples, float volume) {
        int slot = 0;
        float most = -1f;
        for (int i = 0; i < VOICES; i++) {
            if (!on[i]) {
                slot = i;
                break;
            }
            float done = age[i] / (float) len[i];
            if (done > most) {
                most = done;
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
        low[slot] = 0f;
        amp[slot] = volume;
    }

    private void sequence(int at) {
        int bar = (at / 16) % BARS;
        int beat = at % 16;
        int section = bar / 8; // 0 verse, 1 chorus, 2 breakdown, 3 chorus
        boolean chorus = section == 1 || section == 3;
        int[] chord = section == 2 ? BREAK[bar % 8] : MAIN[bar % 8];

        if (beat == 0) {
            for (int i = 1; i < 4; i++) note(PAD, chord[i], step * 18, 0.032f);
        }
        if (section == 2) {
            if (beat == 0) note(BASS, chord[0] + 12, step * 14, 0.11f);
        } else if (beat % 2 == 0) {
            // pulsing octave bass
            note(BASS, chord[0] + (beat % 4 == 2 ? 12 : 0) + (chord[0] < 33 ? 12 : 0), step * 2, beat % 4 == 0 ? 0.13f : 0.09f);
        }

        // rolling arpeggio up through two octaves
        if (section != 0 || beat % 2 == 0) {
            int i = beat % 6;
            int midi = chord[1 + i % 3] + (i >= 3 ? 24 : 12);
            note(ARP, midi, step * 2, beat % 4 == 0 ? 0.045f : 0.028f);
        }

        if (chorus) {
            int[] tune = TUNE[bar % 8];
            for (int i = 0; i + 2 < tune.length; i += 3) {
                if (tune[i] == beat) note(LEAD, tune[i + 1], step * tune[i + 2] + step, 0.075f);
            }
        }

        if (section != 2) {
            if (beat == 0 || beat == 8 || (chorus && beat == 10 && bar % 2 == 1)) note(KICK, 33, step * 3, 0.19f);
            if (chorus && (beat == 4 || beat == 12)) note(SNARE, 55, step * 2, 0.07f);
            if (beat % 4 == 2) note(HAT, 60, step, 0.03f);
            else if (chorus && beat % 2 == 1) note(HAT, 60, step / 2, 0.014f);
        } else if (bar % 8 == 7 && beat >= 8 && beat % 2 == 0) {
            note(SNARE, 55, step * 2, 0.02f + 0.006f * (beat - 8)); // build back into the chorus
        }
    }

    private float noise() {
        seed ^= seed << 13;
        seed ^= seed >>> 17;
        seed ^= seed << 5;
        return (seed & 0xFFFF) / 32768f - 1f;
    }

    private static float read(float[] table, float p) {
        return table[((int) p) & (TABLE - 1)];
    }

    void render(float[] out, int count) {
        for (int s = 0; s < count; s++) {
            if (pos % step == 0) sequence((int) ((pos / step) % (BARS * 16)));
            pos++;
            fade += (1f - fade) * 0.0001f;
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
                    case PAD:
                        ph[v] = p + inc[v] * 0.996f;
                        ph2[v] += inc[v] * 1.004f;
                        x = read(SOFTSAW, p) + read(SOFTSAW, ph2[v]);
                        low[v] += (x - low[v]) * 0.22f;
                        dry += low[v] * amp[v] * Math.min(1f, t / 0.35f) * Math.min(1f, (1f - k) * 5f);
                        break;
                    case BASS:
                        ph[v] = p + inc[v];
                        x = read(SOFTSAW, p);
                        // filter closes as the note rings
                        low[v] += (x - low[v]) * (0.08f + 0.3f * (1f - k));
                        dry += (low[v] + 0.6f * read(SINE, p)) * amp[v] * Math.min(1f, t / 0.006f) * (1f - k * k);
                        break;
                    case ARP:
                        ph[v] = p + inc[v];
                        x = read(HOLLOW, p) * amp[v] * Math.min(1f, t / 0.003f) * (1f - k) * (1f - k);
                        dry += x;
                        send += x * 0.7f;
                        break;
                    case LEAD: {
                        float wobble = 1f + 0.004f * read(SINE, t * 5.2f * TABLE) * Math.min(1f, t * 2.5f);
                        ph[v] = p + inc[v] * wobble;
                        ph2[v] += inc[v] * wobble * 1.006f;
                        x = (read(HOLLOW, p) + 0.5f * read(SOFTSAW, ph2[v])) * amp[v]
                                * Math.min(1f, t / 0.02f) * Math.min(1f, (1f - k) * 4f) * (1f - 0.4f * k);
                        dry += x;
                        send += x * 0.5f;
                        break;
                    }
                    case KICK:
                        ph[v] = p + (48f + 90f * Math.max(0f, 1f - t * 22f)) * TABLE / rate;
                        dry += read(SINE, p) * amp[v] * Math.min(1f, t / 0.003f) * (1f - k) * (1f - k);
                        break;
                    case SNARE:
                        ph[v] = p + inc[v];
                        low[v] += (noise() - low[v]) * 0.55f;
                        dry += (low[v] + 0.4f * read(SINE, p)) * amp[v] * Math.min(1f, t / 0.002f)
                                * (1f - k) * (1f - k);
                        break;
                    default: {
                        float n = noise();
                        float high = n - lastNoise;
                        lastNoise = n;
                        dry += high * amp[v] * (1f - k) * (1f - k);
                        break;
                    }
                }
            }
            float back = echo[echoAt];
            echoLow += (back - echoLow) * 0.5f;
            echo[echoAt] = send + echoLow * 0.4f;
            echoAt = (echoAt + 1) % echo.length;
            out[s] = Math.max(-1f, Math.min(1f, (dry + back * 0.55f) * fade));
        }
    }
}
