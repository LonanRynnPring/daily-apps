package com.dailyapps.dactyl;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;

import java.util.Random;

/** Tiny synthesised sound effects, no assets needed. */
final class Sounds {
    private static final int RATE = 22050;
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());

    static short[] defuse;
    static short[] boom;
    static short[] gold;
    static short[] fizz;
    static short[] tick;
    static short[] go;
    static short[] miss;
    static short[] bell;
    static short[] record;

    private Sounds() {}

    private static short clip(double v) {
        if (v > 1) v = 1;
        if (v < -1) v = -1;
        return (short) (v * 32767);
    }

    private static short[] tone(double f0, double f1, double len, double decay, double vol, double harm) {
        int n = (int) (RATE * len);
        short[] s = new short[n];
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            double f = f0 + (f1 - f0) * (i / (double) n);
            ph += 2 * Math.PI * f / RATE;
            double att = Math.min(1.0, i / (RATE * 0.003));
            double env = Math.exp(-t * decay) * att;
            s[i] = clip((Math.sin(ph) + harm * Math.sin(ph * 2)) * env * vol);
        }
        return s;
    }

    private static short[] concat(short[] a, short[] b) {
        short[] o = new short[a.length + b.length];
        System.arraycopy(a, 0, o, 0, a.length);
        System.arraycopy(b, 0, o, a.length, b.length);
        return o;
    }

    static void init() {
        if (defuse != null) return;

        defuse = tone(700, 1600, 0.13, 18, 0.45, 0.4);
        gold = concat(tone(1320, 1320, 0.07, 10, 0.4, 0.3), tone(1760, 1760, 0.22, 9, 0.4, 0.3));
        tick = tone(880, 880, 0.09, 25, 0.4, 0.2);
        go = tone(1320, 1320, 0.25, 9, 0.45, 0.25);
        record = concat(concat(tone(1046, 1046, 0.1, 8, 0.35, 0.3), tone(1318, 1318, 0.1, 8, 0.35, 0.3)),
                tone(1568, 1568, 0.35, 5, 0.4, 0.3));

        // Bell: inharmonic partials, long ring.
        int n = (int) (RATE * 1.2);
        bell = new short[n];
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            double v = Math.sin(2 * Math.PI * 660 * t) * Math.exp(-t * 3)
                    + 0.5 * Math.sin(2 * Math.PI * 1650 * t) * Math.exp(-t * 5)
                    + 0.3 * Math.sin(2 * Math.PI * 2390 * t) * Math.exp(-t * 7);
            bell[i] = clip(v * 0.3 * Math.min(1.0, i / (RATE * 0.002)));
        }

        Random rnd = new Random(7);
        // Fizz: bright noise that dies away.
        n = (int) (RATE * 0.35);
        fizz = new short[n];
        double prev = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            double noise = rnd.nextDouble() * 2 - 1;
            double hp = noise - prev;
            prev = noise;
            fizz[i] = clip(hp * 0.25 * Math.exp(-t * 9));
        }

        // Miss: short dull thud.
        n = (int) (RATE * 0.3);
        miss = new short[n];
        double ph = 0, lp = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            double f = 60 + 120 * Math.exp(-t * 20);
            ph += 2 * Math.PI * f / RATE;
            lp += 0.3 * ((rnd.nextDouble() * 2 - 1) - lp);
            miss[i] = clip((Math.sin(ph) * 0.8 + lp * 0.6) * Math.exp(-t * 12) * 0.8);
        }

        // Boom: low-passed noise plus a falling thump.
        n = (int) (RATE * 0.8f);
        boom = new short[n];
        lp = 0;
        ph = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            double noise = rnd.nextDouble() * 2 - 1;
            double a = 0.15 + 0.6 * Math.exp(-t * 6.0);
            lp += a * (noise - lp);
            double f = 40 + 90 * Math.exp(-t * 7.0);
            ph += 2 * Math.PI * f / RATE;
            double env = Math.exp(-t * 4.5);
            boom[i] = clip((lp * 1.4 + Math.sin(ph) * 0.9) * env * 0.8);
        }
    }

    @SuppressWarnings("deprecation")
    static void play(short[] data) {
        if (data == null) return;
        try {
            final AudioTrack track = new AudioTrack(AudioManager.STREAM_MUSIC, RATE,
                    AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    data.length * 2, AudioTrack.MODE_STATIC);
            track.write(data, 0, data.length);
            track.play();
            long ms = data.length * 1000L / RATE + 250;
            HANDLER.postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        track.release();
                    } catch (Exception ignored) {
                    }
                }
            }, ms);
        } catch (Exception ignored) {
        }
    }
}
