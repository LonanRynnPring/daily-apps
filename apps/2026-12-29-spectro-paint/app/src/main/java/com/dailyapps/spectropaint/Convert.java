package com.dailyapps.spectropaint;

import android.graphics.Bitmap;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;

/** Turns microphone audio and pictures into canvas data. */
final class Convert {
    interface Cb {
        void progress(float f);

        void done(byte[] grid);

        void error(String msg);
    }

    static volatile boolean cancel = false;

    private Convert() {
    }

    static void fft(double[] re, double[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) {
                double t = re[i];
                re[i] = re[j];
                re[j] = t;
                t = im[i];
                im[i] = im[j];
                im[j] = t;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double ang = -2 * Math.PI / len;
            double wr = Math.cos(ang), wi = Math.sin(ang);
            int half = len / 2;
            for (int i = 0; i < n; i += len) {
                double cr = 1, ci = 0;
                for (int k = 0; k < half; k++) {
                    int a = i + k, b = i + k + half;
                    double xr = re[b] * cr - im[b] * ci;
                    double xi = re[b] * ci + im[b] * cr;
                    re[b] = re[a] - xr;
                    im[b] = im[a] - xi;
                    re[a] += xr;
                    im[a] += xi;
                    double t = cr * wr - ci * wi;
                    ci = cr * wi + ci * wr;
                    cr = t;
                }
            }
        }
    }

    /** Short-time spectrum folded onto semitone rows. Returns null if the recording is silent. */
    static byte[] fromAudio(short[] pcm, int n) {
        final int N = 2048;
        int peak = 0;
        for (int i = 0; i < n; i++) peak = Math.max(peak, Math.abs((int) pcm[i]));
        if (peak < 300) return null;
        double[] win = new double[N];
        for (int i = 0; i < N; i++) win[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / (N - 1));
        int cols = Grid.COLS, rows = Grid.ROWS;
        double[][] val = new double[cols][rows];
        double mx = 1e-9;
        int hop = Math.max(1, n / cols);
        double[] re = new double[N];
        double[] im = new double[N];
        double[] mag = new double[N / 2];
        for (int c = 0; c < cols; c++) {
            int st = c * hop + hop / 2 - N / 2;
            for (int i = 0; i < N; i++) {
                int k = st + i;
                re[i] = (k >= 0 && k < n) ? pcm[k] * win[i] / 32768.0 : 0;
                im[i] = 0;
            }
            fft(re, im);
            for (int k = 0; k < N / 2; k++) mag[k] = Math.hypot(re[k], im[k]);
            for (int r = 0; r < rows; r++) {
                double fb = Grid.freq(r) * N / Synth.SR;
                int lo = Math.max(1, (int) Math.floor(fb / 1.0293));
                int hi = Math.min(N / 2 - 1, (int) Math.ceil(fb * 1.0293));
                if (hi < lo) hi = lo;
                double m = 0;
                for (int k = lo; k <= hi; k++) m = Math.max(m, mag[k]);
                val[c][r] = m;
                if (m > mx) mx = m;
            }
        }
        byte[] g = new byte[rows * cols];
        double range = 38.0;
        for (int c = 0; c < cols; c++) {
            for (int r = 0; r < rows; r++) {
                double db = 20 * Math.log10(val[c][r] / mx + 1e-9);
                double l = (db + range) / range;
                if (l < 0) l = 0;
                if (l > 1) l = 1;
                l = Math.max(0, l - 0.18) / 0.82;
                l = Math.pow(l, 1.3);
                int v = (int) (l * 255);
                if (v < 14) v = 0;
                g[r * cols + c] = (byte) v;
            }
        }
        return g;
    }

    static void record(final double dur, final Cb cb) {
        cancel = false;
        final Handler ui = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                AudioRecord ar = null;
                try {
                    final int n = (int) (dur * Synth.SR);
                    int min = AudioRecord.getMinBufferSize(Synth.SR, AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT);
                    if (min <= 0) min = Synth.SR;
                    ar = new AudioRecord(MediaRecorder.AudioSource.MIC, Synth.SR, AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT, Math.max(min, Synth.SR));
                    if (ar.getState() != AudioRecord.STATE_INITIALIZED) {
                        ui.post(new Runnable() {
                            public void run() {
                                cb.error("Could not open the microphone");
                            }
                        });
                        return;
                    }
                    short[] pcm = new short[n];
                    ar.startRecording();
                    int got = 0;
                    while (got < n && !cancel) {
                        int k = ar.read(pcm, got, Math.min(2048, n - got));
                        if (k <= 0) break;
                        got += k;
                        final float f = got / (float) n;
                        ui.post(new Runnable() {
                            public void run() {
                                cb.progress(f);
                            }
                        });
                    }
                    ar.stop();
                    if (cancel) return;
                    final byte[] grid = fromAudio(pcm, n);
                    ui.post(new Runnable() {
                        public void run() {
                            if (grid == null) cb.error("Nothing was heard - try again a bit louder");
                            else cb.done(grid);
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        public void run() {
                            cb.error("Recording failed: " + e.getMessage());
                        }
                    });
                } finally {
                    if (ar != null) {
                        try {
                            ar.release();
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
        }).start();
    }

    /** Picture to canvas: brightness (or darkness) becomes loudness; top of the picture is high pitch. */
    static byte[] fromBitmap(Bitmap b, boolean darkLoud) {
        int w = b.getWidth(), h = b.getHeight();
        int cols = Grid.COLS, rows = Grid.ROWS;
        byte[] g = new byte[rows * cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int x0 = c * w / cols;
                int x1 = Math.max(x0 + 1, (c + 1) * w / cols);
                int y0 = (rows - 1 - r) * h / rows;
                int y1 = Math.max(y0 + 1, (rows - r) * h / rows);
                x1 = Math.min(x1, w);
                y1 = Math.min(y1, h);
                int sx = Math.max(1, (x1 - x0) / 5);
                int sy = Math.max(1, (y1 - y0) / 5);
                double sum = 0;
                int cnt = 0;
                for (int y = y0; y < y1; y += sy) {
                    for (int x = x0; x < x1; x += sx) {
                        int p = b.getPixel(x, y);
                        double a = ((p >>> 24) & 0xFF) / 255.0;
                        double lum = (0.299 * ((p >> 16) & 0xFF) + 0.587 * ((p >> 8) & 0xFF) + 0.114 * (p & 0xFF)) / 255.0;
                        if (a < 1.0) lum = lum * a + (darkLoud ? 1.0 - a : 0.0) * 1.0;
                        sum += lum;
                        cnt++;
                    }
                }
                double l = cnt > 0 ? sum / cnt : 0;
                if (darkLoud) l = 1 - l;
                l = Math.max(0, (l - 0.12) / 0.88);
                l = Math.pow(l, 1.5);
                int v = (int) (l * 255);
                if (v < 12) v = 0;
                g[r * cols + c] = (byte) v;
            }
        }
        return g;
    }
}
