package com.dailyapps.beatgrid;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** Streams the sequencer to an AudioTrack on a background thread. */
public class AudioEngine implements Runnable {
    public static final int SR = 44100;
    private static final int CHUNK = 256;

    public final Sequencer seq;
    private AudioTrack track;
    private Thread thread;
    private volatile boolean running = false;
    public volatile float master = 0.9f;
    public volatile long latencyNs = 60_000_000L;

    public AudioEngine(Sequencer seq) {
        this.seq = seq;
    }

    public synchronized void open() {
        if (running) return;
        int minBuf = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        int buf = Math.max(minBuf, CHUNK * 2 * 4);
        // rough output latency estimate, used to line up live pad recording with what you hear
        latencyNs = (long) ((buf / 2.0) / SR * 1e9) + 25_000_000L;
        try {
            track = new AudioTrack(AudioManager.STREAM_MUSIC, SR, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, buf, AudioTrack.MODE_STREAM);
            track.play();
        } catch (Exception e) {
            track = null;
            return;
        }
        running = true;
        thread = new Thread(this, "beatgrid-audio");
        thread.setPriority(Thread.MAX_PRIORITY);
        thread.start();
    }

    public synchronized void close() {
        running = false;
        if (thread != null) {
            try {
                thread.join(500);
            } catch (InterruptedException ignored) {
            }
            thread = null;
        }
        if (track != null) {
            try {
                track.stop();
            } catch (Exception ignored) {
            }
            track.release();
            track = null;
        }
    }

    @Override
    public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
        float[] f = new float[CHUNK];
        short[] s = new short[CHUNK];
        AudioTrack t = track;
        while (running && t != null) {
            seq.render(f, CHUNK);
            toPcm(f, s, CHUNK, master);
            t.write(s, 0, CHUNK);
        }
    }

    static void toPcm(float[] f, short[] s, int n, float master) {
        for (int i = 0; i < n; i++) {
            float x = f[i] * master;
            // soft clip
            if (x > 1f || x < -1f) x = (float) Math.tanh(x);
            s[i] = (short) (x * 32000f);
        }
    }

    /** Offline render of the given number of bars, plus a short tail, as a WAV file. */
    public static void renderWav(Project p, boolean song, int startPat, int bars, OutputStream os) throws IOException {
        Project copy = p.copy();
        copy.songMode = song;
        Sequencer sq = new Sequencer(SR, copy);
        sq.startPattern = Math.max(0, Math.min(Project.PATTERNS - 1, startPat));
        sq.rebuildAll();
        sq.start();
        ByteArrayOutputStream pcm = new ByteArrayOutputStream();
        float[] f = new float[CHUNK];
        short[] s = new short[CHUNK];
        byte[] b = new byte[CHUNK * 2];
        int tail = -1;
        int maxChunks = SR * 60 * 10 / CHUNK; // ten-minute safety cap
        for (int c = 0; c < maxChunks; c++) {
            if (tail < 0 && sq.barsCompleted >= bars) {
                sq.stop();
                tail = SR * 3 / 2 / CHUNK;
            }
            if (tail == 0) break;
            if (tail > 0) tail--;
            sq.render(f, CHUNK);
            toPcm(f, s, CHUNK, 0.9f);
            for (int i = 0; i < CHUNK; i++) {
                b[2 * i] = (byte) (s[i] & 0xff);
                b[2 * i + 1] = (byte) ((s[i] >> 8) & 0xff);
            }
            pcm.write(b, 0, b.length);
        }
        byte[] data = pcm.toByteArray();
        os.write(wavHeader(data.length));
        os.write(data);
    }

    private static byte[] wavHeader(int dataLen) {
        byte[] h = new byte[44];
        putStr(h, 0, "RIFF");
        putInt(h, 4, 36 + dataLen);
        putStr(h, 8, "WAVE");
        putStr(h, 12, "fmt ");
        putInt(h, 16, 16);
        putShort(h, 20, 1);
        putShort(h, 22, 1);
        putInt(h, 24, SR);
        putInt(h, 28, SR * 2);
        putShort(h, 32, 2);
        putShort(h, 34, 16);
        putStr(h, 36, "data");
        putInt(h, 40, dataLen);
        return h;
    }

    private static void putStr(byte[] b, int o, String s) {
        for (int i = 0; i < 4; i++) b[o + i] = (byte) s.charAt(i);
    }

    private static void putInt(byte[] b, int o, int v) {
        b[o] = (byte) (v & 0xff);
        b[o + 1] = (byte) ((v >> 8) & 0xff);
        b[o + 2] = (byte) ((v >> 16) & 0xff);
        b[o + 3] = (byte) ((v >> 24) & 0xff);
    }

    private static void putShort(byte[] b, int o, int v) {
        b[o] = (byte) (v & 0xff);
        b[o + 1] = (byte) ((v >> 8) & 0xff);
    }
}
