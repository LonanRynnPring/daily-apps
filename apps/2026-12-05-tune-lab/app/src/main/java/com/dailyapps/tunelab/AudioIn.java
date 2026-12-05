package com.dailyapps.tunelab;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

/** Microphone capture thread that runs the pitch detector on overlapping frames. */
public final class AudioIn implements Runnable {
    public interface Listener {
        void onPitch(float freq, float conf, float rms);

        void onAudioError();
    }

    public static final int SR = 44100;
    private static final int W = 2048;
    private static final int MAX_TAU = 1800;
    private static final int HOP = 1536;

    private final Listener listener;
    private volatile boolean running;
    private Thread thread;
    public volatile float minFreq = 38f;
    public volatile float gate = 0.007f;

    public AudioIn(Listener l) { listener = l; }

    public synchronized void start() {
        if (running) return;
        running = true;
        thread = new Thread(this, "tunelab-in");
        thread.start();
    }

    public synchronized void stop() {
        running = false;
        Thread t = thread;
        thread = null;
        if (t != null) {
            try { t.join(600); } catch (InterruptedException ignored) { }
        }
    }

    @Override
    public void run() {
        try {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
        } catch (Exception ignored) { }
        int minBuf = AudioRecord.getMinBufferSize(SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        int size = Math.max(minBuf, 8192) * 2;
        int[] sources = {MediaRecorder.AudioSource.UNPROCESSED, MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.MIC};
        AudioRecord rec = null;
        for (int src : sources) {
            try {
                AudioRecord r = new AudioRecord(src, SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size);
                if (r.getState() == AudioRecord.STATE_INITIALIZED) { rec = r; break; }
                r.release();
            } catch (Exception ignored) { }
        }
        if (rec == null) {
            running = false;
            listener.onAudioError();
            return;
        }
        PitchDetector det = new PitchDetector(SR, W, MAX_TAU);
        int len = W + MAX_TAU + 2;
        float[] frame = new float[len];
        short[] buf = new short[HOP];
        try {
            rec.startRecording();
            while (running) {
                int got = 0;
                while (got < HOP && running) {
                    int n = rec.read(buf, got, HOP - got);
                    if (n <= 0) { if (n < 0) { running = false; } break; }
                    got += n;
                }
                if (!running) break;
                if (got < HOP) continue;
                System.arraycopy(frame, HOP, frame, 0, len - HOP);
                for (int i = 0; i < HOP; i++) frame[len - HOP + i] = buf[i] / 32768f;
                double ss = 0;
                for (int i = len - W; i < len; i++) ss += frame[i] * frame[i];
                float rms = (float) Math.sqrt(ss / W);
                if (rms < gate) {
                    listener.onPitch(-1, 0, rms);
                    continue;
                }
                int tauMax = (int) Math.min(MAX_TAU, SR / Math.max(20f, minFreq) + 2);
                int tauMin = SR / 2200;
                float f = det.detect(frame, tauMin, tauMax, 0.12f);
                float conf = det.lastConf;
                if (f > 0 && conf >= 0.75f) listener.onPitch(f, conf, rms);
                else listener.onPitch(-1, conf, rms);
            }
        } catch (Exception e) {
            listener.onAudioError();
        } finally {
            try { rec.stop(); } catch (Exception ignored) { }
            rec.release();
        }
    }
}
