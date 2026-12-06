package com.dailyapps.whistler;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/** Renders notes to PCM and plays them. */
public final class Synth {
    public static final int SR = 44100;
    public static final String[] INSTRUMENTS = {"Whistle", "Flute", "Pluck"};
    private AudioTrack track;
    private int length;

    public static short[] render(double[] starts, double[] durs, double[] midis, int count, int inst) {
        double end = 0;
        for (int i = 0; i < count; i++) end = Math.max(end, starts[i] + durs[i]);
        int total = (int) ((end + 0.4) * SR) + 1;
        float[] mix = new float[total];
        for (int i = 0; i < count; i++) {
            double f = Music.freqOf(midis[i]);
            int s0 = (int) (starts[i] * SR);
            int n = (int) ((durs[i] + (inst == 2 ? 0.25 : 0.04)) * SR);
            double ph = 0;
            for (int k = 0; k < n && s0 + k < total; k++) {
                double t = k / (double) SR;
                double env;
                if (inst == 2) {
                    env = Math.min(1.0, t / 0.004) * Math.exp(-t * 3.5);
                } else {
                    double rel = durs[i] - t;
                    env = Math.min(1.0, t / 0.012);
                    if (rel < 0.04) env *= Math.max(0, (rel + 0.04) / 0.08);
                }
                double vib = inst == 1 ? 0.004 * Math.min(1.0, t / 0.3) * Math.sin(2 * Math.PI * 5.2 * t) : 0;
                ph += 2 * Math.PI * f * (1 + vib) / SR;
                double v;
                if (inst == 0) v = Math.sin(ph) + 0.06 * Math.sin(2 * ph);
                else if (inst == 1) v = Math.sin(ph) + 0.35 * Math.sin(2 * ph) + 0.12 * Math.sin(3 * ph) + 0.05 * Math.sin(4 * ph);
                else v = Math.sin(ph) + 0.5 * Math.sin(2 * ph) * Math.exp(-t * 4) + 0.25 * Math.sin(3 * ph) * Math.exp(-t * 7);
                mix[s0 + k] += (float) (v * env * 0.3);
            }
        }
        short[] pcm = new short[total];
        for (int i = 0; i < total; i++) {
            float x = mix[i];
            if (x > 1f) x = 1f;
            if (x < -1f) x = -1f;
            pcm[i] = (short) (x * 30000);
        }
        return pcm;
    }

    public boolean play(short[] pcm) {
        stop();
        try {
            AudioTrack t = new AudioTrack(AudioManager.STREAM_MUSIC, SR, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, pcm.length * 2, AudioTrack.MODE_STATIC);
            t.write(pcm, 0, pcm.length);
            length = pcm.length;
            t.play();
            track = t;
            return true;
        } catch (Exception e) {
            track = null;
            return false;
        }
    }

    public double positionSec() {
        AudioTrack t = track;
        if (t == null) return 0;
        try { return t.getPlaybackHeadPosition() / (double) SR; } catch (Exception e) { return 0; }
    }

    public boolean isPlaying() {
        AudioTrack t = track;
        if (t == null) return false;
        try {
            return t.getPlaybackHeadPosition() < length - 200 && t.getPlayState() == AudioTrack.PLAYSTATE_PLAYING;
        } catch (Exception e) {
            return false;
        }
    }

    public void stop() {
        AudioTrack t = track;
        track = null;
        if (t != null) {
            try { t.stop(); } catch (Exception ignored) { }
            try { t.release(); } catch (Exception ignored) { }
        }
    }
}
