package com.dailyapps.noiselog;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;

/** Captures microphone audio and reports A-weighted and flat mean-square levels per block. */
final class Meter {
    interface Listener {
        /** Called on the main thread. msA / msZ are mean squares of full-scale-normalised samples. */
        void onBlock(double msA, double msZ, double peak, double seconds);
        void onError(String message);
    }

    static final int RATE = 44100;
    private static final int BLOCK = 2205; // 50 ms

    /** Second-order IIR section. */
    private static final class Biquad {
        double b0, b1, b2, a1, a2, z1, z2;

        /** Bilinear transform of (n2 s^2 + n1 s + n0) / (d2 s^2 + d1 s + d0). */
        Biquad(double n2, double n1, double n0, double d2, double d1, double d0, double fs) {
            double c = 2 * fs;
            double nb0 = n2 * c * c + n1 * c + n0;
            double nb1 = -2 * n2 * c * c + 2 * n0;
            double nb2 = n2 * c * c - n1 * c + n0;
            double da0 = d2 * c * c + d1 * c + d0;
            double da1 = -2 * d2 * c * c + 2 * d0;
            double da2 = d2 * c * c - d1 * c + d0;
            b0 = nb0 / da0;
            b1 = nb1 / da0;
            b2 = nb2 / da0;
            a1 = da1 / da0;
            a2 = da2 / da0;
        }

        double process(double x) {
            double y = b0 * x + z1;
            z1 = b1 * x - a1 * y + z2;
            z2 = b2 * x - a2 * y;
            return y;
        }

        double magnitude(double f, double fs) {
            double w = 2 * Math.PI * f / fs;
            double cr = Math.cos(w), ci = -Math.sin(w);
            double c2r = Math.cos(2 * w), c2i = -Math.sin(2 * w);
            double nr = b0 + b1 * cr + b2 * c2r;
            double ni = b1 * ci + b2 * c2i;
            double dr = 1 + a1 * cr + a2 * c2r;
            double di = a1 * ci + a2 * c2i;
            return Math.sqrt((nr * nr + ni * ni) / (dr * dr + di * di));
        }
    }

    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean running;
    private Thread thread;

    Meter(Listener l) {
        listener = l;
    }

    boolean isRunning() {
        return running;
    }

    void start() {
        if (running) return;
        running = true;
        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                loop();
            }
        }, "noise-meter");
        thread.start();
    }

    void stop() {
        running = false;
    }

    private void fail(final String m) {
        main.post(new Runnable() {
            @Override
            public void run() {
                listener.onError(m);
            }
        });
    }

    private void loop() {
        AudioRecord rec = null;
        try {
            int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (min <= 0) {
                fail("This device cannot record audio at 44.1 kHz");
                running = false;
                return;
            }
            int bytes = Math.max(min * 2, 22050);
            try {
                rec = new AudioRecord(MediaRecorder.AudioSource.UNPROCESSED, RATE,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bytes);
                if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                    rec.release();
                    rec = null;
                }
            } catch (Exception e) {
                rec = null;
            }
            if (rec == null) {
                rec = new AudioRecord(MediaRecorder.AudioSource.MIC, RATE,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bytes);
                if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                    fail("Could not open the microphone");
                    running = false;
                    return;
                }
            }

            double w1 = 2 * Math.PI * 20.598997;
            double w2 = 2 * Math.PI * 107.65265;
            double w3 = 2 * Math.PI * 737.86223;
            double w4 = 2 * Math.PI * 12194.217;
            Biquad s1 = new Biquad(1, 0, 0, 1, 2 * w1, w1 * w1, RATE);
            Biquad s2 = new Biquad(1, 0, 0, 1, w2 + w3, w2 * w3, RATE);
            Biquad s3 = new Biquad(0, 0, 1, 1, 2 * w4, w4 * w4, RATE);
            double ref = s1.magnitude(1000, RATE) * s2.magnitude(1000, RATE) * s3.magnitude(1000, RATE);
            final double gain = ref > 0 ? 1.0 / ref : 1.0;

            rec.startRecording();
            short[] buf = new short[BLOCK];
            while (running) {
                int n = rec.read(buf, 0, BLOCK);
                if (n <= 0) {
                    if (n < 0) fail("Microphone read error");
                    break;
                }
                double sumA = 0, sumZ = 0;
                double peak = 0;
                for (int i = 0; i < n; i++) {
                    double x = buf[i] / 32768.0;
                    double y = s3.process(s2.process(s1.process(x))) * gain;
                    sumA += y * y;
                    sumZ += x * x;
                    double ax = Math.abs(x);
                    if (ax > peak) peak = ax;
                }
                final double msA = sumA / n, msZ = sumZ / n, pk = peak, secs = n / (double) RATE;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (running) listener.onBlock(msA, msZ, pk, secs);
                    }
                });
            }
        } catch (Exception e) {
            fail("Audio error: " + e.getMessage());
        } finally {
            running = false;
            if (rec != null) {
                try {
                    rec.stop();
                } catch (Exception ignored) {
                }
                rec.release();
            }
        }
    }
}
