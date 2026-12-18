package com.dailyapps.mandalapad;

public class Stroke {
    public int color = 0xFFFFFFFF;
    public float width = 0.012f;
    public boolean glow = false;
    public boolean rainbow = false;
    public int type = 0; // 0 = line, 1 = dots
    public float hue = 0f;
    public float[] pts = new float[64];
    public int n = 0; // number of floats used

    public int count() {
        return n / 2;
    }

    public void add(float x, float y) {
        if (n + 2 > pts.length) {
            float[] np = new float[pts.length * 2];
            System.arraycopy(pts, 0, np, 0, n);
            pts = np;
        }
        pts[n++] = x;
        pts[n++] = y;
    }
}
