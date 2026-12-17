package com.dailyapps.orbitsling;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/** Tiny real-time synthesiser: an engine hum that follows the probe's speed, plus one-shot effects. */
final class Synth implements Runnable {
    static final int SINE = 0, NOISE = 1, TRI = 2;
    private static final int RATE = 22050;
    private static final int MAXV = 24;

    private AudioTrack track;
    private Thread thread;
    private volatile boolean running;
    volatile boolean muted;
    volatile boolean musicOn = true;
    private final Music music = new Music(RATE);

    volatile float humFreq = 0f;
    volatile float humVol = 0f;
    private float curFreq = 100f, curVol = 0f;
    private double humPh1, humPh2, lfo;

    private final Object lock = new Object();
    private final int[] vType = new int[MAXV];
    private final int[] vPos = new int[MAXV];
    private final int[] vDelay = new int[MAXV];
    private final int[] vLen = new int[MAXV];
    private final float[] vF0 = new float[MAXV];
    private final float[] vF1 = new float[MAXV];
    private final float[] vVol = new float[MAXV];
    private final double[] vPh = new double[MAXV];
    private final float[] vLp = new float[MAXV];
    private final boolean[] vOn = new boolean[MAXV];
    private int seed = 0x1234567;

    void start() {
        if (running) return;
        try {
            int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            int size = Math.max(min, 2048 * 2);
            track = new AudioTrack(AudioManager.STREAM_MUSIC, RATE, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, size, AudioTrack.MODE_STREAM);
            track.play();
        } catch (Throwable t) {
            track = null;
            return;
        }
        running = true;
        thread = new Thread(this, "synth");
        thread.start();
    }

    void stop() {
        running = false;
        Thread t = thread;
        thread = null;
        if (t != null) {
            try {
                t.join(300);
            } catch (InterruptedException ignored) {
            }
        }
        if (track != null) {
            try {
                track.stop();
                track.release();
            } catch (Throwable ignored) {
            }
            track = null;
        }
    }

    /** Queue an effect. delay in seconds before it starts. */
    void play(int type, float f0, float f1, float dur, float vol, float delay) {
        if (muted || !running) return;
        synchronized (lock) {
            int slot = -1;
            for (int i = 0; i < MAXV; i++) if (!vOn[i]) {
                slot = i;
                break;
            }
            if (slot < 0) return;
            vType[slot] = type;
            vPos[slot] = 0;
            vDelay[slot] = (int) (delay * RATE);
            vLen[slot] = Math.max(1, (int) (dur * RATE));
            vF0[slot] = f0;
            vF1[slot] = f1;
            vVol[slot] = vol;
            vPh[slot] = 0;
            vLp[slot] = 0f;
            vOn[slot] = true;
        }
    }

    void play(int type, float f0, float f1, float dur, float vol) {
        play(type, f0, f1, dur, vol, 0f);
    }

    private float noise() {
        seed ^= seed << 13;
        seed ^= seed >>> 17;
        seed ^= seed << 5;
        return (seed & 0xFFFF) / 32768f - 1f;
    }

    @Override
    public void run() {
        short[] buf = new short[512];
        float[] mix = new float[512];
        float[] tune = new float[512];
        while (running) {
            AudioTrack tr = track;
            if (tr == null) break;
            float tf = humFreq, tv = muted ? 0f : humVol;
            for (int i = 0; i < mix.length; i++) {
                curFreq += (tf - curFreq) * 0.0015f;
                curVol += (tv - curVol) * 0.0008f;
                lfo += 5.0 / RATE;
                double f = curFreq * (1.0 + 0.006 * Math.sin(lfo * 2 * Math.PI));
                humPh1 += f / RATE;
                humPh2 += f * 1.502 / RATE;
                if (humPh1 > 1) humPh1 -= 1;
                if (humPh2 > 1) humPh2 -= 1;
                mix[i] = curVol * (float) (Math.sin(humPh1 * 2 * Math.PI) * 0.7 + Math.sin(humPh2 * 2 * Math.PI) * 0.3);
            }
            synchronized (lock) {
                for (int v = 0; v < MAXV; v++) {
                    if (!vOn[v]) continue;
                    for (int i = 0; i < mix.length; i++) {
                        if (vDelay[v] > 0) {
                            vDelay[v]--;
                            continue;
                        }
                        int pos = vPos[v];
                        if (pos >= vLen[v]) {
                            vOn[v] = false;
                            break;
                        }
                        float k = pos / (float) vLen[v];
                        float env = Math.min(1f, pos / (RATE * 0.004f)) * (1f - k) * (1f - k);
                        float f = vF0[v] * (float) Math.pow(vF1[v] / vF0[v], k);
                        float s;
                        if (vType[v] == NOISE) {
                            float a = Math.min(1f, f / RATE * 6.28f);
                            vLp[v] += (noise() - vLp[v]) * a;
                            s = vLp[v] * 1.6f;
                        } else {
                            vPh[v] += f / RATE;
                            if (vPh[v] > 1) vPh[v] -= 1;
                            if (vType[v] == TRI) s = (float) (4 * Math.abs(vPh[v] - 0.5) - 1);
                            else s = (float) Math.sin(vPh[v] * 2 * Math.PI);
                        }
                        mix[i] += s * env * vVol[v];
                        vPos[v] = pos + 1;
                    }
                }
            }
            music.render(tune, tune.length, musicOn);
            for (int i = 0; i < buf.length; i++) {
                float x = mix[i];
                x = x / (1f + Math.abs(x)); // soft clip the effects only
                x = Math.max(-1f, Math.min(1f, x + tune[i] * 0.9f));
                buf[i] = (short) (x * 30000);
            }
            try {
                tr.write(buf, 0, buf.length);
            } catch (Throwable t) {
                break;
            }
        }
    }
}
