package com.dailyapps.drumscribe;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.util.Arrays;

/** Records mono 16-bit audio from the microphone into memory, with a live level envelope. */
public class Recorder implements Runnable {
    public static final int SR = Analyzer.SR;
    public static final int ENV_BLOCK = 512;

    private AudioRecord rec;
    private Thread thread;
    private volatile boolean running = false;
    private short[] buf;
    private volatile int count = 0;
    private final int maxSamples;
    public final float[] env;
    public volatile int envCount = 0;
    public volatile int clipped = 0;
    public volatile String error = null;

    public Recorder(int maxSeconds) {
        maxSamples = maxSeconds * SR;
        buf = new short[SR * 4];
        env = new float[maxSamples / ENV_BLOCK + 2];
    }

    public boolean start() {
        int minBuf = AudioRecord.getMinBufferSize(SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        int size = Math.max(minBuf, 8192) * 2;
        int[] sources = {MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC};
        for (int src : sources) {
            try {
                AudioRecord r = new AudioRecord(src, SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size);
                if (r.getState() == AudioRecord.STATE_INITIALIZED) {
                    rec = r;
                    break;
                }
                r.release();
            } catch (Exception ignored) {
            }
        }
        if (rec == null) {
            error = "Could not open the microphone";
            return false;
        }
        try {
            rec.startRecording();
        } catch (Exception e) {
            error = "Microphone is busy";
            rec.release();
            rec = null;
            return false;
        }
        running = true;
        thread = new Thread(this, "drumscribe-rec");
        thread.start();
        return true;
    }

    public boolean isRunning() {
        return running;
    }

    public int count() {
        return count;
    }

    public void stop() {
        running = false;
        if (thread != null) {
            try {
                thread.join(800);
            } catch (InterruptedException ignored) {
            }
            thread = null;
        }
        if (rec != null) {
            try {
                rec.stop();
            } catch (Exception ignored) {
            }
            rec.release();
            rec = null;
        }
    }

    @Override
    public void run() {
        short[] tmp = new short[ENV_BLOCK];
        while (running) {
            int n = rec.read(tmp, 0, tmp.length);
            if (n <= 0) {
                if (n < 0) {
                    error = "Microphone stopped";
                    running = false;
                }
                continue;
            }
            synchronized (this) {
                if (count + n > buf.length) {
                    int nl = Math.min(maxSamples, Math.max(buf.length * 2, count + n));
                    buf = Arrays.copyOf(buf, nl);
                }
                int take = Math.min(n, buf.length - count);
                System.arraycopy(tmp, 0, buf, count, take);
                count += take;
            }
            int pk = 0;
            int cl = 0;
            for (int i = 0; i < n; i++) {
                int v = Math.abs((int) tmp[i]);
                if (v > pk) pk = v;
                if (v >= 32000) cl++;
            }
            clipped += cl;
            if (envCount < env.length) env[envCount++] = pk / 32768f;
            if (count >= maxSamples) running = false;
        }
    }

    /** Copy of everything recorded so far. */
    public synchronized short[] data() {
        return Arrays.copyOf(buf, count);
    }

    /** Copy of samples [from, count). */
    public synchronized short[] tail(int from) {
        from = Math.max(0, Math.min(count, from));
        return Arrays.copyOfRange(buf, from, count);
    }
}
