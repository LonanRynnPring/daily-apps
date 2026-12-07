package com.dailyapps.standoff;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import java.util.Random;

/** Streams a synthesised buzz whose pitch, roughness and volume follow {@link #level}. */
final class Buzzer {
    volatile float level = 0f;
    private volatile boolean run = false;
    private Thread th;

    void start() {
        if (th != null) return;
        run = true;
        th = new Thread(() -> {
            AudioTrack at = null;
            try {
                int sr = 22050;
                int min = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT);
                at = new AudioTrack(AudioManager.STREAM_MUSIC, sr, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 4096), AudioTrack.MODE_STREAM);
                at.play();
                short[] buf = new short[512];
                double ph = 0, ph2 = 0, lfo = 0;
                float sm = 0f;
                Random rnd = new Random(7);
                while (run) {
                    for (int i = 0; i < buf.length; i++) {
                        sm += (level - sm) * 0.0006f;
                        double f = 70.0 + 300.0 * sm;
                        ph += f / sr;
                        ph -= Math.floor(ph);
                        ph2 += (f * 1.013) / sr;
                        ph2 -= Math.floor(ph2);
                        double saw = 2.0 * ph - 1.0;
                        double sq = ph2 < 0.5 ? 1.0 : -1.0;
                        double mix = 0.6 * saw + 0.4 * sq;
                        lfo += (5.0 + 22.0 * sm) / sr;
                        lfo -= Math.floor(lfo);
                        double depth = 0.25 + 0.5 * sm;
                        double g = 1.0 - depth * (0.5 + 0.5 * Math.sin(2 * Math.PI * lfo));
                        double noise = (rnd.nextDouble() * 2.0 - 1.0) * 0.35 * sm * sm;
                        double amp = 0.08 + 0.6 * sm;
                        double s = (mix * g + noise) * amp;
                        if (s > 1) s = 1;
                        if (s < -1) s = -1;
                        buf[i] = (short) (s * 28000);
                    }
                    at.write(buf, 0, buf.length);
                }
            } catch (Throwable ignored) {
            } finally {
                if (at != null) {
                    try { at.stop(); } catch (Throwable ignored) { }
                    try { at.release(); } catch (Throwable ignored) { }
                }
            }
        });
        th.start();
    }

    void stop() {
        run = false;
        if (th != null) {
            try { th.join(600); } catch (InterruptedException ignored) { }
            th = null;
        }
    }

    /** Plays a short sequence of sine beeps on a background thread. */
    static void beeps(final int[] freqs, final int ms) {
        new Thread(() -> {
            try {
                int sr = 22050;
                int n = sr * ms / 1000;
                short[] buf = new short[n * freqs.length];
                int idx = 0;
                for (int f : freqs) {
                    for (int i = 0; i < n; i++) {
                        double env = Math.min(1.0, Math.min(i / 200.0, (n - i) / 400.0));
                        buf[idx++] = (short) (Math.sin(2 * Math.PI * f * i / sr) * 9000 * env);
                    }
                }
                AudioTrack at = new AudioTrack(AudioManager.STREAM_MUSIC, sr,
                        AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                        buf.length * 2, AudioTrack.MODE_STATIC);
                at.write(buf, 0, buf.length);
                at.play();
                Thread.sleep((long) ms * freqs.length + 250);
                at.release();
            } catch (Throwable ignored) {
            }
        }).start();
    }
}
