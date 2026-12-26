package com.dailyapps.eargym;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import java.util.ArrayList;

/** Tiny additive synth that renders note events and plays them. */
public class Synth {
    private static final int SR = 22050;
    public static final String[] TIMBRES = {"Piano-like", "Organ", "Soft sine"};

    private static final double[][] HARM = {
        {1.0, 0.5, 0.3, 0.15, 0.08},
        {1.0, 0.6, 0.4, 0.3, 0.15},
        {1.0, 0.08}
    };
    private static final double[] TAU = {0.7, 1000.0, 2.5};

    private static final Object LOCK = new Object();
    private static AudioTrack current;
    private static int gen = 0;

    public static void play(final ArrayList<double[]> events, final int timbre) {
        final int myGen;
        synchronized (LOCK) {
            gen++;
            myGen = gen;
            stopLocked();
        }
        Thread t = new Thread(new Runnable() {
            public void run() {
                short[] pcm = render(events, timbre);
                synchronized (LOCK) {
                    if (myGen != gen) return;
                    try {
                        AudioTrack tr = new AudioTrack(AudioManager.STREAM_MUSIC, SR,
                                AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                                pcm.length * 2, AudioTrack.MODE_STATIC);
                        tr.write(pcm, 0, pcm.length);
                        current = tr;
                        tr.play();
                    } catch (Exception e) {
                        current = null;
                    }
                }
            }
        });
        t.start();
    }

    public static void stop() {
        synchronized (LOCK) {
            gen++;
            stopLocked();
        }
    }

    private static void stopLocked() {
        if (current != null) {
            try {
                current.stop();
            } catch (Exception e) {
                // ignore
            }
            try {
                current.release();
            } catch (Exception e) {
                // ignore
            }
            current = null;
        }
    }

    private static short[] render(ArrayList<double[]> events, int timbre) {
        double end = 0;
        double rel = 0.08;
        for (double[] e : events) end = Math.max(end, e[1] + e[2] + rel);
        int total = (int) ((end + 0.2) * SR);
        float[] mix = new float[total];
        double[] h = HARM[timbre];
        double tau = TAU[timbre];
        for (double[] e : events) {
            double f = 440.0 * Math.pow(2.0, (e[0] - 69.0) / 12.0);
            int start = (int) (e[1] * SR);
            int n = (int) ((e[2] + rel) * SR);
            for (int k = 0; k < n && start + k < total; k++) {
                double t = (double) k / SR;
                double env = Math.min(1.0, t / 0.012) * Math.exp(-t / tau);
                if (t > e[2]) env *= Math.max(0.0, 1.0 - (t - e[2]) / rel);
                double s = 0;
                for (int j = 0; j < h.length; j++) {
                    double hf = f * (j + 1);
                    if (hf > SR / 2.2) break;
                    s += h[j] * Math.sin(2.0 * Math.PI * hf * t);
                }
                mix[start + k] += (float) (s * env);
            }
        }
        float peak = 0.001f;
        for (int i = 0; i < total; i++) peak = Math.max(peak, Math.abs(mix[i]));
        float g = 0.8f * 32767f / peak;
        if (g > 9000f) g = 9000f;
        short[] out = new short[total];
        for (int i = 0; i < total; i++) out[i] = (short) (mix[i] * g);
        return out;
    }
}
