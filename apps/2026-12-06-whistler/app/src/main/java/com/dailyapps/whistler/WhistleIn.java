package com.dailyapps.whistler;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

/** Microphone capture thread that stores one pitch estimate per hop (-1 = no whistle). */
public final class WhistleIn implements Runnable {
    public static final int SR = 44100;
    public static final int HOP = 512;
    public static final int MAX_FRAMES = 6200;
    private static final int W = 1024;
    private static final int MAX_TAU = 140;

    public final float[] track = new float[MAX_FRAMES];
    public final float[] level = new float[MAX_FRAMES];
    public volatile int count;
    public volatile boolean error;
    public volatile boolean running;
    public volatile float gate = 0.01f;
    public static final float HOP_SEC = HOP / (float) SR;
    private Thread thread;

    public synchronized void start() {
        if (running) return;
        running = true;
        error = false;
        count = 0;
        thread = new Thread(this, "whistler-in");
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
        int[] sources = {MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC};
        AudioRecord rec = null;
        for (int src : sources) {
            try {
                AudioRecord r = new AudioRecord(src, SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size);
                if (r.getState() == AudioRecord.STATE_INITIALIZED) { rec = r; break; }
                r.release();
            } catch (Exception ignored) { }
        }
        if (rec == null) {
            error = true;
            running = false;
            return;
        }
        PitchDetector det = new PitchDetector(SR, W, MAX_TAU);
        int len = W + MAX_TAU + 2;
        float[] frame = new float[len];
        short[] buf = new short[HOP];
        try {
            rec.startRecording();
            while (running && count < MAX_FRAMES) {
                int got = 0;
                while (got < HOP && running) {
                    int n = rec.read(buf, got, HOP - got);
                    if (n <= 0) { if (n < 0) running = false; break; }
                    got += n;
                }
                if (!running) break;
                if (got < HOP) continue;
                System.arraycopy(frame, HOP, frame, 0, len - HOP);
                for (int i = 0; i < HOP; i++) frame[len - HOP + i] = buf[i] / 32768f;
                double ss = 0;
                for (int i = len - W; i < len; i++) ss += frame[i] * frame[i];
                float rms = (float) Math.sqrt(ss / W);
                float f = -1;
                if (rms >= gate) {
                    int tauMin = SR / 3600;
                    int tauMax = SR / 380 + 2;
                    float est = det.detect(frame, tauMin, tauMax, 0.12f);
                    if (est > 380f && est < 3700f && det.lastConf >= 0.8f) f = est;
                }
                int c = count;
                track[c] = f;
                level[c] = rms;
                count = c + 1;
            }
        } catch (Exception e) {
            error = true;
        } finally {
            running = false;
            try { rec.stop(); } catch (Exception ignored) { }
            rec.release();
        }
    }
}
