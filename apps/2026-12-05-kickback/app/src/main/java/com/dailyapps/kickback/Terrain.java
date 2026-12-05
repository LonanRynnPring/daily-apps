package com.dailyapps.kickback;

import java.util.Random;

/** Procedural desert: a starting ledge, then rolling dunes with the odd steep ramp. All units are metres, y up. */
public class Terrain {
    public static final float LEDGE_END = 1.2f;
    public static final float LEDGE_H = 3.0f;
    public static final float LEFT_WALL = -4f;

    private final float p1, p2, p3, p4, p5;
    private final float a4;
    private final float base;
    public final long seed;

    public Terrain(long seed) {
        this.seed = seed;
        Random r = new Random(seed);
        p1 = r.nextFloat() * 6.28f;
        p2 = r.nextFloat() * 6.28f;
        p3 = r.nextFloat() * 6.28f;
        p4 = r.nextFloat() * 6.28f;
        p5 = r.nextFloat() * 6.28f;
        a4 = 2.2f + r.nextFloat() * 1.4f;
        base = raw(LEDGE_END);
    }

    private float raw(float x) {
        double s = 1.1 * Math.sin(x * 0.19 + p1)
                + 0.7 * Math.sin(x * 0.43 + p2)
                + 0.25 * Math.sin(x * 1.05 + p3);
        double hump = Math.sin(x * 0.085 + p4);
        if (hump > 0) s += a4 * hump * hump * hump;
        s += 0.5 * Math.sin(x * 0.031 + p5);
        return (float) s;
    }

    /** Ground height at x. */
    public float h(float x) {
        if (x < LEDGE_END) return LEDGE_H;
        float ramp = Math.min(1f, (x - LEDGE_END) / 6f);
        return (raw(x) - base) * ramp - 0.6f * ramp;
    }

    /** Ground slope dh/dx at x. */
    public float slope(float x) {
        if (x < LEDGE_END) return 0f;
        float e = 0.05f;
        return (h(x + e) - h(x - e)) / (2 * e);
    }

    /** Deterministic pseudo random in [0,1) for decoration placement. */
    public static float hash(long i, long salt) {
        long v = i * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL;
        v ^= (v >>> 31);
        v *= 0xBF58476D1CE4E5B9L;
        v ^= (v >>> 29);
        return ((v >>> 40) & 0xFFFFFF) / (float) 0x1000000;
    }
}
