package com.dailyapps.spectropaint;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** Additive synthesis: every painted cell row is a sine oscillator whose loudness follows the picture. */
final class Synth {
    static final int SR = 22050;
    static final String[] TIMBRES = {"Pure sine", "Organ", "Glass bell"};
    private static final double[][] RATIOS = {{1}, {1, 2, 3, 4}, {1, 2.76, 5.4}};
    private static final double[][] AMPS = {{1}, {1, 0.5, 0.33, 0.2}, {1, 0.45, 0.2}};

    private Synth() {
    }

    private static double[] normAmps(int timbre) {
        double[] a = AMPS[timbre].clone();
        double sum = 0;
        for (double v : a) sum += v;
        for (int i = 0; i < a.length; i++) a[i] /= sum;
        return a;
    }

    static short[] render(byte[] g, double dur, int timbre) {
        final int cols = Grid.COLS;
        final int total = (int) (dur * SR);
        float[] buf = new float[total];
        double colLen = (double) total / cols;
        double[] ratios = RATIOS[timbre];
        double[] baseAmps = normAmps(timbre);
        int np = ratios.length;
        double twoPi = Math.PI * 2;
        for (int r = 0; r < Grid.ROWS; r++) {
            float[] a = new float[cols];
            int first = -1, last = -1;
            for (int c = 0; c < cols; c++) {
                int v = g[r * cols + c] & 0xFF;
                if (v > 0) {
                    a[c] = v / 255f;
                    if (first < 0) first = c;
                    last = c;
                }
            }
            if (first < 0) continue;
            double f = Grid.freq(r);
            double[] ph = new double[np];
            double[] w = new double[np];
            double[] am = new double[np];
            for (int p = 0; p < np; p++) {
                w[p] = twoPi * f * ratios[p] / SR;
                am[p] = (f * ratios[p] < 10000) ? baseAmps[p] : 0;
            }
            int s0 = (int) Math.max(0, (first - 0.5) * colLen);
            int s1 = (int) Math.min(total, (last + 1.5) * colLen + 1);
            for (int i = s0; i < s1; i++) {
                double fi = (i + 0.5) / colLen - 0.5;
                int c0 = (int) Math.floor(fi);
                float fr = (float) (fi - c0);
                float a0 = (c0 >= 0 && c0 < cols) ? a[c0] : 0f;
                float a1 = (c0 + 1 >= 0 && c0 + 1 < cols) ? a[c0 + 1] : 0f;
                float amp = a0 + (a1 - a0) * fr;
                double s = 0;
                for (int p = 0; p < np; p++) {
                    if (am[p] > 0) {
                        s += am[p] * Math.sin(ph[p]);
                        ph[p] += w[p];
                        if (ph[p] > twoPi) ph[p] -= twoPi;
                    }
                }
                buf[i] += (float) (amp * s);
            }
        }
        float peak = 0;
        for (int i = 0; i < total; i++) {
            float v = Math.abs(buf[i]);
            if (v > peak) peak = v;
        }
        float gain = 0.85f * 32767f / Math.max(1f, peak);
        short[] out = new short[total];
        int fade = Math.min(220, total / 2);
        for (int i = 0; i < total; i++) {
            float v = buf[i] * gain;
            if (i < fade) v *= i / (float) fade;
            if (i > total - fade) v *= (total - i) / (float) fade;
            if (v > 32767f) v = 32767f;
            if (v < -32767f) v = -32767f;
            out[i] = (short) v;
        }
        return out;
    }

    /** A short plucked note for auditioning a key. */
    static short[] tone(int row, int timbre) {
        int n = (int) (0.5 * SR);
        short[] out = new short[n];
        double f = Grid.freq(row);
        double[] ratios = RATIOS[timbre];
        double[] am = normAmps(timbre);
        for (int i = 0; i < n; i++) {
            double t = (double) i / SR;
            double env = Math.exp(-t * 5.0) * Math.min(1.0, i / 120.0);
            double s = 0;
            for (int p = 0; p < ratios.length; p++) {
                if (f * ratios[p] < 10000) s += am[p] * Math.sin(2 * Math.PI * f * ratios[p] * t);
            }
            out[i] = (short) (s * env * 14000);
        }
        return out;
    }

    static byte[] wav(short[] pcm) {
        int dl = pcm.length * 2;
        ByteBuffer bb = ByteBuffer.allocate(44 + dl).order(ByteOrder.LITTLE_ENDIAN);
        bb.put("RIFF".getBytes(StandardCharsets.US_ASCII));
        bb.putInt(36 + dl);
        bb.put("WAVE".getBytes(StandardCharsets.US_ASCII));
        bb.put("fmt ".getBytes(StandardCharsets.US_ASCII));
        bb.putInt(16);
        bb.putShort((short) 1);
        bb.putShort((short) 1);
        bb.putInt(SR);
        bb.putInt(SR * 2);
        bb.putShort((short) 2);
        bb.putShort((short) 16);
        bb.put("data".getBytes(StandardCharsets.US_ASCII));
        bb.putInt(dl);
        for (short s : pcm) bb.putShort(s);
        return bb.array();
    }
}
