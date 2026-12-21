package com.dailyapps.frond;

/** Built geometry: segments (and dots, marked by negative width) in drawing order. */
public class Geo {
    public int n;
    public float[] x1 = new float[1024], y1 = new float[1024], x2 = new float[1024], y2 = new float[1024];
    public float[] w = new float[1024], dist = new float[1024];
    public int[] col = new int[1024], depth = new int[1024];
    public int iters, wanted, chars;
    public boolean capped;
    public float bw = 1f, bh = 1f;

    private void ensure() {
        if (n < x1.length) return;
        int c = x1.length * 2;
        x1 = java.util.Arrays.copyOf(x1, c);
        y1 = java.util.Arrays.copyOf(y1, c);
        x2 = java.util.Arrays.copyOf(x2, c);
        y2 = java.util.Arrays.copyOf(y2, c);
        w = java.util.Arrays.copyOf(w, c);
        dist = java.util.Arrays.copyOf(dist, c);
        col = java.util.Arrays.copyOf(col, c);
        depth = java.util.Arrays.copyOf(depth, c);
    }

    public void add(float ax, float ay, float bx, float by, float width, int dep, float d) {
        ensure();
        x1[n] = ax; y1[n] = ay; x2[n] = bx; y2[n] = by;
        w[n] = width; depth[n] = dep; dist[n] = d;
        n++;
    }
}
