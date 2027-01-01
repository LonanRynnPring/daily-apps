package com.dailyapps.euclidrings;

import java.util.Random;

class Synth {
    static final String[] WAVES = {"Pluck", "Block", "Bell", "Thump"};
    static final String[] NAMES = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};

    static String noteName(int midi) {
        return NAMES[((midi % 12) + 12) % 12] + (midi / 12 - 1);
    }

    static short[] render(Project p, int sr) {
        int n = Math.max(sr / 2, (int) (p.cycle * sr));
        float[] mix = new float[n];
        int active = 0;
        for (Ring r : p.rings) if (!r.mute && r.count() > 0) active++;
        float amp = 0.6f / (float) Math.sqrt(Math.max(1, active));
        for (Ring r : p.rings) {
            if (r.mute) continue;
            double f = 440.0 * Math.pow(2.0, (r.note - 69) / 12.0);
            for (int i = 0; i < r.steps; i++) {
                if (!r.pat[i]) continue;
                int start = (int) ((long) i * n / r.steps);
                voice(mix, n, start, f, r.wave, sr, amp);
            }
        }
        short[] out = new short[n];
        for (int i = 0; i < n; i++) {
            double v = Math.tanh(mix[i]);
            out[i] = (short) (v * 30000);
        }
        return out;
    }

    static void voice(float[] mix, int n, int start, double f, int wave, int sr, float amp) {
        double secs;
        switch (wave) {
            case 0: secs = 0.6; break;
            case 1: secs = 0.15; break;
            case 2: secs = 1.4; break;
            default: secs = 0.35; break;
        }
        int len = (int) (secs * sr);
        if (len > n) len = n;
        Random rnd = new Random(start * 31L + 7);
        double phase = 0;
        double tw = 2 * Math.PI;
        double[] pr = {1, 2.0, 2.76, 5.4, 8.93};
        double[] pa = {1, 0.6, 0.5, 0.25, 0.12};
        double[] pd = {3, 4, 5, 8, 10};
        for (int k = 0; k < len; k++) {
            double t = k / (double) sr;
            double s;
            if (wave == 0) {
                s = Math.sin(tw * f * t) * Math.exp(-t * 8)
                        + 0.35 * Math.sin(tw * 2 * f * t) * Math.exp(-t * 16)
                        + 0.15 * Math.sin(tw * 3 * f * t) * Math.exp(-t * 24);
            } else if (wave == 1) {
                s = Math.sin(tw * 2 * f * t) * Math.exp(-t * 40);
                if (t < 0.004) s += (rnd.nextDouble() * 2 - 1) * 0.5;
            } else if (wave == 2) {
                s = 0;
                for (int j = 0; j < pr.length; j++) {
                    s += pa[j] * Math.sin(tw * f * pr[j] * t) * Math.exp(-t * pd[j]);
                }
                s *= 0.5;
            } else {
                double fr = f * (1 + 2.5 * Math.exp(-t * 35));
                phase += tw * fr / sr;
                s = Math.sin(phase) * Math.exp(-t * 9) * 1.2;
            }
            double a = Math.min(1.0, k / 24.0);
            mix[(start + k) % n] += (float) (s * a * amp);
        }
    }
}
