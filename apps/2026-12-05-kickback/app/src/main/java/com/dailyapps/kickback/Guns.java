package com.dailyapps.kickback;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * The guns. Each is drawn in metres with the barrel along +x and the grip along +y
 * (the caller flips the canvas so the grip ends up on the correct side as it spins).
 */
public class Guns {
    public static final int BASIC = 0, RARE = 1, EPIC = 2, LEGENDARY = 3;
    public static final String[] RARITY = {"BASIC", "RARE", "EPIC", "LEGENDARY"};
    public static final int[] RARITY_COL = {0xFF8A93A6, 0xFF4F8DF0, 0xFFA45CF0, 0xFFF0A630};
    public static final int PERK_NONE = 0, PERK_POWER = 1, PERK_COINS = 2, PERK_AMMO = 3, PERK_FIRST = 4;

    public static final String[] NAMES = {"Basic Gun", "Outlaw", "Buzz SMG", "Zapper", "Pump Shotgun", "Hand Cannon", "Gold Outlaw", "Ion Blaster", "Gears Gun", "Rainbow Gun"};
    /** Which drawing each gun uses: 0 pistol, 1 revolver, 2 smg, 3 shotgun, 4 cannon, 5 blaster. */
    public static final int[] SHAPE = {0, 1, 2, 5, 3, 4, 1, 5, 2, 3};
    /** Colour treatment: 0 none, 1 gold, 2 green, 3 brass, 4 rainbow. */
    public static final int[] TINT = {0, 0, 0, 2, 0, 0, 1, 0, 3, 4};
    public static final int[] TIER = {BASIC, BASIC, RARE, RARE, EPIC, EPIC, EPIC, LEGENDARY, LEGENDARY, LEGENDARY};
    public static final int[] PERK = {PERK_NONE, PERK_POWER, PERK_COINS, PERK_AMMO, PERK_FIRST, PERK_POWER, PERK_COINS, PERK_POWER, PERK_AMMO, PERK_POWER};
    /** Perk size in percent (ammo perk: extra rounds per crate instead). */
    public static final int[] PERK_VAL = {0, 10, 15, 1, 20, 15, 30, 20, 2, 25};
    /** Distance to reach in a single run to unlock. */
    public static final int[] REACH = {0, 120, 200, 300, 400, 520, 650, 800, 1000, 1300};
    /** Starting rounds before upgrades. */
    public static final int[] MAG = {4, 4, 12, 5, 3, 3, 4, 5, 14, 4};
    /** Recoil velocity per shot, m/s. */
    public static final float[] RECOIL = {8.0f, 10.0f, 3.4f, 8.5f, 15.0f, 12.5f, 10.5f, 9.0f, 3.8f, 15.5f};
    /** Spin added per shot, rad/s (muzzle climb). */
    public static final float[] KICK = {7.0f, 8.5f, 2.6f, 4.5f, 10.5f, 5.5f, 8.0f, 4.0f, 2.4f, 9.5f};
    /** Minimum time between shots, seconds. */
    public static final float[] DELAY = {0.12f, 0.22f, 0.065f, 0.15f, 0.4f, 0.3f, 0.2f, 0.15f, 0.06f, 0.35f};
    /** Hold to keep firing. */
    public static final boolean[] AUTO = {false, false, true, false, false, false, false, true, true, false};
    /** Bullets (tracers) per shot. */
    public static final int[] PELLETS = {1, 1, 1, 1, 6, 1, 1, 1, 1, 7};
    /** Gunshot pitch for the sound synth (negative = zap). */
    public static final float[] PITCH = {1.0f, 0.8f, 1.25f, -1f, 0.6f, 0.55f, 0.85f, -1f, 1.15f, 0.65f};

    /** Per-shape geometry. */
    private static final float[] S_MUZZLE = {0.42f, 0.58f, 0.47f, 0.78f, 0.55f, 0.52f};
    private static final float[] S_MUZZLE_Y = {-0.06f, -0.06f, -0.04f, -0.05f, -0.08f, -0.05f};
    private static final float[] S_RADIUS = {0.34f, 0.38f, 0.38f, 0.48f, 0.42f, 0.4f};

    public static final int COUNT = NAMES.length;

    public static float muzzle(int g) { return S_MUZZLE[SHAPE[g]]; }
    public static float muzzleY(int g) { return S_MUZZLE_Y[SHAPE[g]]; }
    public static float radius(int g) { return S_RADIUS[SHAPE[g]]; }

    public static String perkText(int g) {
        switch (PERK[g]) {
            case PERK_POWER: return "+" + PERK_VAL[g] + "% power";
            case PERK_COINS: return "+" + PERK_VAL[g] + "% coins";
            case PERK_AMMO: return "+" + PERK_VAL[g] + " ammo per crate";
            case PERK_FIRST: return "+" + PERK_VAL[g] + "% 1st shot";
            default: return "no perk";
        }
    }

    /** Colour used for locked silhouettes. */
    public static int lockFill = 0xFF1E1A26, lockLine = 0xFF000000;

    private static final ColorMatrix HUE = new ColorMatrix();

    private static ColorFilter tint(int g, float time) {
        switch (TINT[g]) {
            case 1: return new LightingColorFilter(0xFFE6B070, 0xFF3A2400);
            case 2: return new LightingColorFilter(0xFF8CFF9A, 0xFF002A12);
            case 3: return new LightingColorFilter(0xFFE8BC7A, 0xFF241400);
            case 4: {
                hue(HUE, (time * 90f) % 360f);
                return new ColorMatrixColorFilter(HUE);
            }
            default: return null;
        }
    }

    private static void hue(ColorMatrix cm, float degrees) {
        double a = Math.toRadians(degrees);
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        float lr = 0.213f, lg = 0.715f, lb = 0.072f;
        cm.set(new float[]{
                lr + c * (1 - lr) + s * (-lr), lg + c * (-lg) + s * (-lg), lb + c * (-lb) + s * (1 - lb), 0, 0,
                lr + c * (-lr) + s * 0.143f, lg + c * (1 - lg) + s * 0.140f, lb + c * (-lb) + s * (-0.283f), 0, 0,
                lr + c * (-lr) + s * (-(1 - lr)), lg + c * (-lg) + s * lg, lb + c * (1 - lb) + s * lb, 0, 0,
                0, 0, 0, 1, 0});
        // boost saturation a little so the rainbow reads on grey metal
        ColorMatrix sat = new ColorMatrix();
        sat.setSaturation(1.6f);
        cm.postConcat(sat);
        ColorMatrix tintm = new ColorMatrix(new float[]{
                1, 0, 0, 0, 60,
                0, 1, 0, 0, -20,
                0, 0, 1, 0, 30,
                0, 0, 0, 1, 0});
        cm.preConcat(tintm);
    }

    private static final int OUT = 0xFF2E2838;

    public static void draw(Canvas c, Paint p, Path path, int g, boolean locked, float flash, float time) {
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        if (!locked) p.setColorFilter(tint(g, time));
        switch (SHAPE[g]) {
            case 1: revolver(c, p, path, locked); break;
            case 2: smg(c, p, path, locked); break;
            case 3: shotgun(c, p, path, locked); break;
            case 4: cannon(c, p, path, locked); break;
            case 5: blaster(c, p, path, locked, flash); break;
            default: pistol(c, p, path, locked); break;
        }
        p.setColorFilter(null);
    }

    private static int col(int c, boolean locked) {
        return locked ? lockFill : c;
    }

    private static void shape(Canvas c, Paint p, Path path, int fill, boolean locked) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col(fill, locked));
        c.drawPath(path, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.028f);
        p.setColor(locked ? lockLine : OUT);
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
        p.setColor(locked ? lockLine : OUT);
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
