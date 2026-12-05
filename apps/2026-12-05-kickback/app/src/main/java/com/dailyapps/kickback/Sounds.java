package com.dailyapps.kickback;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.Random;

/** Synthesized sound effects: a gunshot per gun, coin, reload, thud, buy and tally ticks. */
public class Sounds {
    public static final int COIN = 0, RELOAD = 1, THUD = 2, BUY = 3, TICK = 4, CLICK = 5, BEST = 6;
    private static final int RATE = 22050;

    private final AudioTrack[] fx = new AudioTrack[7];
    private final AudioTrack[][] shots = new AudioTrack[Guns.COUNT][2];
    private final int[] shotNext = new int[Guns.COUNT];
    public volatile boolean enabled = true;

    public Sounds() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    for (int g = 0; g < Guns.COUNT; g++) {
                        short[] pcm = Guns.PITCH[g] < 0 ? zap() : shot(Guns.PITCH[g], g);
                        shots[g][0] = make(pcm);
                        shots[g][1] = make(pcm);
                    }
                    fx[COIN] = make(tones(new float[]{1568f, 2093f}, 0.14f, 0.25f));
                    fx[RELOAD] = make(reload());
                    fx[THUD] = make(thud());
                    fx[BUY] = make(tones(new float[]{659f, 880f, 1319f}, 0.3f, 0.3f));
                    fx[TICK] = make(tones(new float[]{2200f}, 0.03f, 0.18f));
                    fx[CLICK] = make(tones(new float[]{180f}, 0.05f, 0.4f));
                    fx[BEST] = make(tones(new float[]{784f, 988f, 1175f, 1568f, 1976f}, 0.6f, 0.3f));
                } catch (Throwable ignored) {
                }
            }
        }).start();
    }

    private static short[] shot(float pitch, int seed) {
        int len = (int) (RATE * (0.28f / Math.max(0.6f, pitch) + 0.05f));
        short[] out = new short[len];
        Random r = new Random(seed * 31L + 7);
        double lp = 0, lp2 = 0;
        double cut = Math.min(0.95, 0.35 * pitch);
        double ph = 0;
        for (int i = 0; i < len; i++) {
            double t = i / (double) RATE;
            double n = r.nextDouble() * 2 - 1;
            lp += (n - lp) * cut;
            lp2 += (lp - lp2) * cut;
            double env = Math.exp(-t * 26 * pitch);
            double crack = i < RATE * 0.004 ? 1.0 : 0.0;
            ph += 2 * Math.PI * (120 * pitch * Math.exp(-t * 18)) / RATE;
            double boom = Math.sin(ph) * Math.exp(-t * 14);
            double s = lp2 * 1.6 * env + boom * 0.7 + crack * n * 0.6;
            out[i] = clip(s * 0.6);
        }
        return out;
    }

    private static short[] zap() {
        int len = (int) (RATE * 0.22);
        short[] out = new short[len];
        double ph = 0;
        for (int i = 0; i < len; i++) {
            double t = i / (double) RATE;
            double f = 1800 * Math.exp(-t * 14) + 180;
            ph += 2 * Math.PI * f / RATE;
            double s = (Math.sin(ph) > 0 ? 0.5 : -0.5) * Math.exp(-t * 10);
            out[i] = clip(s * 0.5);
        }
        return out;
    }

    private static short[] reload() {
        int len = (int) (RATE * 0.25);
        short[] out = new short[len];
        Random r = new Random(5);
        for (int i = 0; i < len; i++) {
            double t = i / (double) RATE;
            double a = Math.exp(-t * 90) + (t > 0.12 ? Math.exp(-(t - 0.12) * 90) : 0);
            double s = (r.nextDouble() * 2 - 1) * a * 0.5 + Math.sin(2 * Math.PI * 2400 * t) * a * 0.3;
            out[i] = clip(s);
        }
        return out;
    }

    private static short[] thud() {
        int len = (int) (RATE * 0.2);
        short[] out = new short[len];
        Random r = new Random(9);
        double ph = 0, lp = 0;
        for (int i = 0; i < len; i++) {
            double t = i / (double) RATE;
            ph += 2 * Math.PI * (90 * Math.exp(-t * 8)) / RATE;
            lp += ((r.nextDouble() * 2 - 1) - lp) * 0.08;
            double s = Math.sin(ph) * Math.exp(-t * 20) * 0.8 + lp * Math.exp(-t * 25) * 1.5;
            out[i] = clip(s * 0.6);
        }
        return out;
    }

    private static short[] tones(float[] notes, float seconds, float vol) {
        int len = (int) (RATE * seconds);
        short[] out = new short[len];
        int per = Math.max(1, len / notes.length);
        double phase = 0;
        for (int i = 0; i < len; i++) {
            int ni = Math.min(notes.length - 1, i / per);
            phase += 2 * Math.PI * notes[ni] / RATE;
            int local = i - ni * per;
            double env = Math.min(1.0, local / (RATE * 0.003)) * Math.exp(-local / (per * 0.5 + 1.0));
            double tail = Math.min(1.0, (len - i) / (RATE * 0.008));
            out[i] = clip(Math.sin(phase) * env * tail * vol);
        }
        return out;
    }

    private static short clip(double s) {
        if (s > 1) s = 1;
        if (s < -1) s = -1;
        return (short) (s * 32767);
    }

    private static AudioTrack make(short[] pcm) {
        AudioTrack t = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                .setBufferSizeInBytes(pcm.length * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build();
        t.write(pcm, 0, pcm.length);
        return t;
    }

    private void fire(AudioTrack t) {
        if (!enabled || t == null) return;
        try {
            if (t.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) t.stop();
            t.reloadStaticData();
            t.play();
        } catch (Throwable ignored) {
        }
    }

    public void play(int id) {
        fire(fx[id]);
    }

    public void shot(int gun) {
        int i = shotNext[gun];
        shotNext[gun] = 1 - i;
        fire(shots[gun][i]);
    }

    public void release() {
        for (AudioTrack t : fx) if (t != null) t.release();
        for (AudioTrack[] a : shots) for (AudioTrack t : a) if (t != null) t.release();
    }
}
