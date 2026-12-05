package com.dailyapps.tunelab;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/** Reference tone and drone synthesiser (additive, with a soft envelope). */
public final class ToneGen implements Runnable {
    private static final int SR = 44100;

    private volatile boolean alive;
    private Thread thread;
    private volatile float f1, f2;
    private volatile boolean sustain;
    private volatile float decaySec = 2.2f;
    private volatile boolean trigger;
    private volatile boolean release;
    private volatile boolean sounding;
    private volatile boolean plucking;

    public boolean isPlucking() { return plucking; }

    public boolean isDroning() { return sustain && sounding; }

    private synchronized void ensure() {
        if (alive && thread != null) return;
        alive = true;
        thread = new Thread(this, "tunelab-out");
        thread.start();
    }

    public void pluck(float f, float decay) {
        f1 = f;
        f2 = 0;
        decaySec = decay;
        sustain = false;
        release = false;
        trigger = true;
        plucking = true;
        ensure();
    }

    public void drone(float a, float b) {
        f1 = a;
        f2 = b;
        sustain = true;
        release = false;
        trigger = true;
        plucking = false;
        ensure();
    }

    /** Update drone pitches without retriggering. */
    public void retune(float a, float b) {
        f1 = a;
        f2 = b;
    }

    public void stopTone() {
        sustain = false;
        release = true;
    }

    public synchronized void shutdown() {
        alive = false;
        Thread t = thread;
        thread = null;
        if (t != null) {
            try { t.join(500); } catch (InterruptedException ignored) { }
        }
        sounding = false;
        plucking = false;
    }

    @SuppressWarnings("deprecation")
    @Override
    public void run() {
        int min = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack track;
        try {
            track = new AudioTrack(AudioManager.STREAM_MUSIC, SR, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 4096), AudioTrack.MODE_STREAM);
            if (track.getState() != AudioTrack.STATE_INITIALIZED) { track.release(); alive = false; return; }
            track.play();
        } catch (Exception e) {
            alive = false;
            return;
        }
        short[] out = new short[512];
        double p1 = 0, p2 = 0;
        double env = 0;
        int stage = 0; // 0 idle, 1 attack, 2 hold/decay, 3 release
        final double attackStep = 1.0 / (0.012 * SR);
        final double releaseStep = 1.0 / (0.06 * SR);
        final double twoPi = Math.PI * 2;
        try {
            while (alive) {
                if (trigger) { trigger = false; stage = 1; }
                if (release && stage != 0) { release = false; stage = 3; }
                if (stage == 0) {
                    sounding = false;
                    plucking = false;
                    try { Thread.sleep(15); } catch (InterruptedException ignored) { }
                    continue;
                }
                sounding = true;
                double decayCoef = Math.exp(-1.0 / (Math.max(0.2, decaySec / 4.0) * SR));
                double inc1 = twoPi * f1 / SR;
                double inc2 = twoPi * f2 / SR;
                boolean two = f2 > 0;
                boolean hold = sustain;
                for (int i = 0; i < out.length; i++) {
                    if (stage == 1) {
                        env += attackStep;
                        if (env >= 1) { env = 1; stage = 2; }
                    } else if (stage == 2) {
                        if (!hold) env *= decayCoef;
                        if (env < 0.0008) { env = 0; stage = 0; }
                    } else if (stage == 3) {
                        env -= releaseStep;
                        if (env <= 0) { env = 0; stage = 0; }
                    }
                    p1 += inc1;
                    if (p1 > twoPi) p1 -= twoPi;
                    double s = Math.sin(p1) + 0.5 * Math.sin(2 * p1) + 0.3 * Math.sin(3 * p1) + 0.15 * Math.sin(4 * p1);
                    if (two) {
                        p2 += inc2;
                        if (p2 > twoPi) p2 -= twoPi;
                        s = 0.6 * s + 0.6 * (Math.sin(p2) + 0.5 * Math.sin(2 * p2) + 0.3 * Math.sin(3 * p2));
                    }
                    double v = s / 1.95 * env * 0.55;
                    if (v > 1) v = 1;
                    if (v < -1) v = -1;
                    out[i] = (short) (v * 32000);
                }
                track.write(out, 0, out.length);
            }
        } finally {
            sounding = false;
            plucking = false;
            try { track.stop(); } catch (Exception ignored) { }
            track.release();
        }
    }
}
