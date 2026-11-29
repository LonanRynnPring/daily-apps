package com.dailyapps.drumscribe;

/** Small in-place radix-2 FFT with cached Hann windows. */
public final class Fft {
    private final int n;
    private final float[] cos, sin, window;
    private final int[] rev;
    private final float[] re, im;

    public Fft(int n) {
        this.n = n;
        cos = new float[n / 2];
        sin = new float[n / 2];
        for (int i = 0; i < n / 2; i++) {
            cos[i] = (float) Math.cos(-2 * Math.PI * i / n);
            sin[i] = (float) Math.sin(-2 * Math.PI * i / n);
        }
        window = new float[n];
        for (int i = 0; i < n; i++) window[i] = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * i / (n - 1)));
        rev = new int[n];
        int bits = Integer.numberOfTrailingZeros(n);
        for (int i = 0; i < n; i++) rev[i] = Integer.reverse(i) >>> (32 - bits);
        re = new float[n];
        im = new float[n];
    }

    public int size() {
        return n;
    }

    /**
     * Windowed magnitude spectrum of x[start .. start+n) (zero outside the array).
     * Writes n/2+1 magnitudes into mag.
     */
    public void magnitudes(float[] x, int start, float[] mag) {
        for (int i = 0; i < n; i++) {
            int k = start + i;
            float v = (k >= 0 && k < x.length) ? x[k] : 0f;
            re[rev[i]] = v * window[i];
            im[rev[i]] = 0f;
        }
        for (int size = 2; size <= n; size <<= 1) {
            int half = size >> 1;
            int step = n / size;
            for (int i = 0; i < n; i += size) {
                for (int j = 0; j < half; j++) {
                    int a = i + j, b = a + half;
                    float wr = cos[j * step], wi = sin[j * step];
                    float tr = re[b] * wr - im[b] * wi;
                    float ti = re[b] * wi + im[b] * wr;
                    re[b] = re[a] - tr;
                    im[b] = im[a] - ti;
                    re[a] += tr;
                    im[a] += ti;
                }
            }
        }
        for (int i = 0; i <= n / 2; i++) mag[i] = (float) Math.sqrt(re[i] * re[i] + im[i] * im[i]);
    }
}
