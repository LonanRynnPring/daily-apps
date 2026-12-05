package com.dailyapps.kickback;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * The guns. Each is drawn in metres with the barrel along +x and the grip along +y
 * (the caller flips the canvas so the grip ends up on the correct side as it spins).
 */
public class Guns {
    public static final String[] NAMES = {"Pocket Pistol", "Revolver", "Buzz SMG", "Pump Shotgun", "Hand Cannon", "Ion Blaster"};
    /** Rounds per magazine before upgrades. */
    public static final int[] MAG = {7, 6, 22, 4, 5, 10};
    /** Recoil velocity per shot, m/s. */
    public static final float[] RECOIL = {8.0f, 10.5f, 3.4f, 15.5f, 12.5f, 8.5f};
    /** Spin added per shot, rad/s (muzzle climb). */
    public static final float[] KICK = {7.0f, 8.5f, 2.6f, 10.5f, 5.5f, 4.0f};
    /** Minimum time between shots, seconds. */
    public static final float[] DELAY = {0.12f, 0.22f, 0.065f, 0.4f, 0.3f, 0.15f};
    /** Hold to keep firing. */
    public static final boolean[] AUTO = {false, false, true, false, false, true};
    /** Bullets (tracers) per shot. */
    public static final int[] PELLETS = {1, 1, 1, 6, 1, 1};
    /** Muzzle position along the barrel (m) and its offset towards the top of the slide. */
    public static final float[] MUZZLE = {0.42f, 0.58f, 0.47f, 0.78f, 0.55f, 0.52f};
    public static final float[] MUZZLE_Y = {-0.06f, -0.06f, -0.04f, -0.05f, -0.08f, -0.05f};
    /** Collision radius. */
    public static final float[] RADIUS = {0.34f, 0.38f, 0.38f, 0.48f, 0.42f, 0.4f};
    /** Total distance (all runs) needed to unlock. */
    public static final int[] UNLOCK = {0, 400, 1100, 2400, 4500, 8000};
    /** Gunshot pitch for the sound synth. */
    public static final float[] PITCH = {1.0f, 0.8f, 1.25f, 0.6f, 0.55f, 1.6f};

    public static final int COUNT = NAMES.length;

    private static final int OUT = 0xFF2E2838;

    public static void draw(Canvas c, Paint p, Path path, int g, boolean locked, float flash) {
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        switch (g) {
            case 1: revolver(c, p, path, locked); break;
            case 2: smg(c, p, path, locked); break;
            case 3: shotgun(c, p, path, locked); break;
            case 4: cannon(c, p, path, locked); break;
            case 5: blaster(c, p, path, locked, flash); break;
            default: pistol(c, p, path, locked); break;
        }
    }

    private static int col(int c, boolean locked) {
        return locked ? 0xFF1E1A26 : c;
    }

    private static void shape(Canvas c, Paint p, Path path, int fill, boolean locked) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col(fill, locked));
        c.drawPath(path, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.028f);
        p.setColor(locked ? 0xFF000000 : OUT);
        c.drawPath(path, p);
    }

    private static void rect(Canvas c, Paint p, Path path, float l, float t, float r, float b, float rad, int fill, boolean locked) {
        path.reset();
        path.addRoundRect(new RectF(l, t, r, b), rad, rad, Path.Direction.CW);
        shape(c, p, path, fill, locked);
    }

    private static void poly(Canvas c, Paint p, Path path, int fill, boolean locked, float... xy) {
        path.reset();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        path.close();
        shape(c, p, path, fill, locked);
    }

    private static void line(Canvas c, Paint p, float x1, float y1, float x2, float y2, int color, float w, boolean locked) {
        if (locked) return;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w);
        p.setColor(color);
        c.drawLine(x1, y1, x2, y2, p);
    }

    private static void triggerGuard(Canvas c, Paint p, float cx, float top, float w, boolean locked) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.03f);
        p.setColor(locked ? 0xFF000000 : OUT);
        c.drawArc(new RectF(cx - w, top - w * 0.7f, cx + w, top + w * 1.1f), 0, 180, false, p);
        p.setStrokeWidth(0.025f);
        c.drawLine(cx - w * 0.15f, top, cx - w * 0.35f, top + w * 0.6f, p);
    }

    private static void pistol(Canvas c, Paint p, Path path, boolean L) {
        poly(c, p, path, 0xFF55505E, L, -0.34f, 0.02f, -0.12f, 0.02f, -0.16f, 0.36f, -0.4f, 0.33f);
        line(c, p, -0.3f, 0.12f, -0.18f, 0.12f, 0xFF3A3542, 0.02f, L);
        line(c, p, -0.31f, 0.19f, -0.19f, 0.19f, 0xFF3A3542, 0.02f, L);
        line(c, p, -0.32f, 0.26f, -0.2f, 0.26f, 0xFF3A3542, 0.02f, L);
        triggerGuard(c, p, -0.02f, 0.05f, 0.09f, L);
        rect(c, p, path, -0.34f, -0.02f, 0.3f, 0.07f, 0.02f, 0xFF77727F, L);
        rect(c, p, path, -0.4f, -0.14f, 0.42f, 0.0f, 0.03f, 0xFFB9B6C0, L);
        for (int i = 0; i < 4; i++) line(c, p, -0.34f + i * 0.035f, -0.12f, -0.34f + i * 0.035f, -0.02f, 0xFF8C8894, 0.012f, L);
        line(c, p, -0.05f, -0.07f, 0.25f, -0.07f, 0xFFD8D6DE, 0.02f, L);
    }

    private static void revolver(Canvas c, Paint p, Path path, boolean L) {
        path.reset();
        path.moveTo(-0.22f, 0.02f);
        path.cubicTo(-0.18f, 0.18f, -0.22f, 0.3f, -0.18f, 0.38f);
        path.lineTo(-0.38f, 0.38f);
        path.cubicTo(-0.42f, 0.25f, -0.4f, 0.1f, -0.36f, 0.0f);
        path.close();
        shape(c, p, path, 0xFF8A5634, L);
        line(c, p, -0.32f, 0.12f, -0.24f, 0.28f, 0xFF6C3F22, 0.02f, L);
        triggerGuard(c, p, -0.12f, 0.06f, 0.08f, L);
        rect(c, p, path, -0.38f, -0.08f, 0.0f, 0.07f, 0.03f, 0xFF6E6A78, L);
        rect(c, p, path, -0.02f, -0.1f, 0.58f, -0.02f, 0.015f, 0xFF8E8A98, L);
        rect(c, p, path, -0.02f, -0.13f, 0.58f, -0.09f, 0.01f, 0xFF6E6A78, L);
        rect(c, p, path, -0.2f, -0.13f, 0.06f, 0.07f, 0.05f, 0xFFA9A5B2, L);
        line(c, p, -0.15f, -0.08f, 0.01f, -0.08f, 0xFF77737F, 0.02f, L);
        line(c, p, -0.15f, 0.0f, 0.01f, 0.0f, 0xFF77737F, 0.02f, L);
        poly(c, p, path, 0xFF55505E, L, -0.4f, -0.07f, -0.47f, -0.14f, -0.42f, -0.16f, -0.35f, -0.08f);
    }

    private static void smg(Canvas c, Paint p, Path path, boolean L) {
        rect(c, p, path, 0.0f, 0.03f, 0.1f, 0.46f, 0.02f, 0xFF3F3B48, L);
        line(c, p, 0.02f, 0.15f, 0.08f, 0.15f, 0xFF5A5664, 0.015f, L);
        line(c, p, 0.02f, 0.27f, 0.08f, 0.27f, 0xFF5A5664, 0.015f, L);
        poly(c, p, path, 0xFF4B4756, L, -0.3f, 0.03f, -0.16f, 0.03f, -0.19f, 0.32f, -0.33f, 0.3f);
        triggerGuard(c, p, -0.08f, 0.05f, 0.07f, L);
        poly(c, p, path, 0xFF4B4756, L, -0.36f, -0.06f, -0.6f, -0.02f, -0.6f, 0.08f, -0.36f, 0.05f);
        rect(c, p, path, -0.38f, -0.11f, 0.3f, 0.05f, 0.025f, 0xFF66626F, L);
        rect(c, p, path, 0.28f, -0.08f, 0.47f, 0.0f, 0.01f, 0xFF4B4756, L);
        for (int i = 0; i < 4; i++) line(c, p, 0.31f + i * 0.04f, -0.07f, 0.31f + i * 0.04f, -0.01f, 0xFF2E2838, 0.012f, L);
        rect(c, p, path, -0.1f, -0.15f, 0.12f, -0.11f, 0.01f, 0xFF3F3B48, L);
        line(c, p, -0.3f, -0.03f, 0.2f, -0.03f, 0xFF85818E, 0.015f, L);
    }

    private static void shotgun(Canvas c, Paint p, Path path, boolean L) {
        poly(c, p, path, 0xFF9A6236, L, -0.32f, -0.05f, -0.78f, 0.04f, -0.8f, 0.2f, -0.72f, 0.21f, -0.3f, 0.07f);
        line(c, p, -0.7f, 0.06f, -0.72f, 0.18f, 0xFF7A4822, 0.02f, L);
        poly(c, p, path, 0xFF9A6236, L, -0.28f, 0.04f, -0.16f, 0.04f, -0.2f, 0.26f, -0.32f, 0.24f);
        triggerGuard(c, p, -0.08f, 0.06f, 0.07f, L);
        rect(c, p, path, -0.34f, -0.1f, 0.02f, 0.07f, 0.03f, 0xFF5B5766, L);
        rect(c, p, path, 0.0f, -0.08f, 0.78f, -0.02f, 0.01f, 0xFF8E8A98, L);
        rect(c, p, path, 0.0f, -0.02f, 0.66f, 0.03f, 0.01f, 0xFF6E6A78, L);
        rect(c, p, path, 0.22f, -0.03f, 0.5f, 0.07f, 0.03f, 0xFFA8703F, L);
        for (int i = 0; i < 5; i++) line(c, p, 0.26f + i * 0.05f, -0.01f, 0.26f + i * 0.05f, 0.05f, 0xFF7A4822, 0.012f, L);
        line(c, p, -0.3f, -0.06f, -0.02f, -0.06f, 0xFF7C7887, 0.015f, L);
    }

    private static void cannon(Canvas c, Paint p, Path path, boolean L) {
        poly(c, p, path, 0xFF3E3A47, L, -0.42f, 0.04f, -0.14f, 0.04f, -0.18f, 0.42f, -0.48f, 0.4f);
        line(c, p, -0.38f, 0.14f, -0.2f, 0.14f, 0xFFD9A93C, 0.025f, L);
        line(c, p, -0.4f, 0.28f, -0.22f, 0.28f, 0xFFD9A93C, 0.025f, L);
        triggerGuard(c, p, -0.02f, 0.07f, 0.1f, L);
        rect(c, p, path, -0.44f, 0.0f, 0.36f, 0.09f, 0.03f, 0xFF4E4A58, L);
        rect(c, p, path, -0.48f, -0.18f, 0.55f, 0.01f, 0.04f, 0xFF77727F, L);
        for (int i = 0; i < 3; i++) rect(c, p, path, 0.3f + i * 0.07f, -0.15f, 0.34f + i * 0.07f, -0.1f, 0.01f, 0xFF2E2838, L);
        line(c, p, -0.4f, -0.04f, 0.2f, -0.04f, 0xFFD9A93C, 0.03f, L);
        for (int i = 0; i < 5; i++) line(c, p, -0.42f + i * 0.04f, -0.15f, -0.42f + i * 0.04f, -0.05f, 0xFF5E5A68, 0.014f, L);
    }

    private static void blaster(Canvas c, Paint p, Path path, boolean L, float flash) {
        path.reset();
        path.moveTo(-0.3f, 0.02f);
        path.lineTo(-0.14f, 0.02f);
        path.quadTo(-0.12f, 0.2f, -0.2f, 0.34f);
        path.lineTo(-0.36f, 0.32f);
        path.quadTo(-0.36f, 0.14f, -0.3f, 0.02f);
        path.close();
        shape(c, p, path, 0xFF4D5C78, L);
        triggerGuard(c, p, -0.04f, 0.05f, 0.08f, L);
        path.reset();
        path.moveTo(-0.42f, -0.02f);
        path.quadTo(-0.42f, -0.16f, -0.25f, -0.16f);
        path.lineTo(0.3f, -0.12f);
        path.lineTo(0.3f, 0.04f);
        path.lineTo(-0.36f, 0.08f);
        path.close();
        shape(c, p, path, 0xFFE9EEF5, L);
        rect(c, p, path, 0.26f, -0.1f, 0.52f, 0.0f, 0.04f, 0xFF4D5C78, L);
        int glow = 0xFF54F0FF;
        for (int i = 0; i < 3; i++) rect(c, p, path, 0.32f + i * 0.06f, -0.12f, 0.35f + i * 0.06f, 0.02f, 0.01f, L ? 0 : glow, L);
        poly(c, p, path, 0xFF4D5C78, L, -0.2f, -0.15f, -0.05f, -0.26f, 0.08f, -0.26f, 0.02f, -0.14f);
        line(c, p, -0.3f, -0.06f, 0.2f, -0.05f, glow, 0.03f, L);
        if (!L && flash > 0) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(glow);
            p.setAlpha((int) (160 * flash));
            c.drawCircle(0.52f, -0.05f, 0.12f, p);
            p.setAlpha(255);
        }
    }
}
