package com.dailyapps.boxpress;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;

/** Colours and decoration. Drawing happens in millimetre coordinates of the flat sheet. */
public final class Art {
    public static final String[] COLOUR_NAMES = {
            "Kraft", "Coral", "Teal", "Navy", "Mustard", "Sage", "Plum", "White"};
    public static final int[] BASE = {
            0xFFC8A36F, 0xFFE8705F, 0xFF1F8A8A, 0xFF24365E,
            0xFFE2AC2F, 0xFF93AB86, 0xFF6E3F6B, 0xFFFFFFFF};
    public static final int[] ACCENT = {
            0xFF8A6238, 0xFFFFD9C9, 0xFFBDE6DC, 0xFFE8C36A,
            0xFF6B4A0E, 0xFFEFF3E2, 0xFFE9B8D8, 0xFFB9C2CC};
    public static final String[] PATTERN_NAMES = {
            "Plain", "Dots", "Stripes", "Gingham", "Stars", "Confetti", "Waves"};

    private Art() {
    }

    public static int base(int i) {
        return BASE[Math.floorMod(i, BASE.length)];
    }

    public static int accent(int i) {
        return ACCENT[Math.floorMod(i, ACCENT.length)];
    }

    public static int inkOn(int colour) {
        int r = (colour >> 16) & 255, g = (colour >> 8) & 255, b = colour & 255;
        return r * 3 + g * 6 + b > 1500 ? 0xFF2B2117 : 0xFFFFFFFF;
    }

    public static Path path(Panel p) {
        Path path = new Path();
        path.moveTo(p.pts[0], p.pts[1]);
        for (int i = 2; i < p.pts.length; i += 2) path.lineTo(p.pts[i], p.pts[i + 1]);
        path.close();
        return path;
    }

    /** Fills one face with the chosen colour, pattern and (if it has one) label. */
    public static void decorate(Canvas c, Panel p, BoxSpec s, Paint paint) {
        Path path = path(p);
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(base(s.colour));
        c.drawPath(path, paint);

        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (int i = 0; i < p.pts.length; i += 2) {
            minX = Math.min(minX, p.pts[i]);
            maxX = Math.max(maxX, p.pts[i]);
            minY = Math.min(minY, p.pts[i + 1]);
            maxY = Math.max(maxY, p.pts[i + 1]);
        }

        if (Math.floorMod(s.pattern, PATTERN_NAMES.length) != 0) {
            c.save();
            c.clipPath(path);
            pattern(c, s, paint, minX, minY, maxX, maxY);
            c.restore();
        }

        if (p.label && s.label.length() > 0) {
            label(c, p, s, paint, maxX - minX, maxY - minY);
        }
    }

    private static void pattern(Canvas c, BoxSpec s, Paint paint,
                                float minX, float minY, float maxX, float maxY) {
        int accent = accent(s.colour);
        paint.setColor(accent);
        int kind = Math.floorMod(s.pattern, PATTERN_NAMES.length);
        float step = kind == 4 ? 14 : 9;
        int x0 = (int) Math.floor(minX / step) - 1, x1 = (int) Math.ceil(maxX / step) + 1;
        int y0 = (int) Math.floor(minY / step) - 1, y1 = (int) Math.ceil(maxY / step) + 1;
        switch (kind) {
            case 1:
                for (int y = y0; y <= y1; y++) {
                    float off = (y & 1) == 0 ? 0 : step / 2;
                    for (int x = x0; x <= x1; x++) c.drawCircle(x * step + off, y * step, 1.7f, paint);
                }
                break;
            case 2: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(3.2f);
                float span = maxY - minY;
                int from = (int) Math.floor((minX - span - minY) / 8f) - 1;
                int to = (int) Math.ceil((maxX - minY) / 8f) + 1;
                for (int i = from; i <= to; i++) {
                    float x = i * 8f;
                    c.drawLine(x + minY, minY, x + maxY, maxY, paint);
                }
                break;
            }
            case 3:
                paint.setAlpha(95);
                for (int x = x0; x <= x1; x++) {
                    c.drawRect(x * step, minY, x * step + step / 2, maxY, paint);
                }
                for (int y = y0; y <= y1; y++) {
                    c.drawRect(minX, y * step, maxX, y * step + step / 2, paint);
                }
                break;
            case 4:
                for (int y = y0; y <= y1; y++) {
                    float off = (y & 1) == 0 ? 0 : step / 2;
                    for (int x = x0; x <= x1; x++) star(c, x * step + off, y * step, 3.2f, paint);
                }
                break;
            case 5:
                for (int y = y0; y <= y1; y++) {
                    for (int x = x0; x <= x1; x++) {
                        int h = hash(x, y);
                        float px = x * step + (h & 63) / 64f * step;
                        float py = y * step + ((h >> 6) & 63) / 64f * step;
                        int pick = (h >> 12) & 3;
                        paint.setColor(pick == 0 ? accent : pick == 1 ? 0xFFFFF3B0
                                : pick == 2 ? 0xFFFF8FA3 : 0xFF8FD3FF);
                        c.save();
                        c.rotate((h >> 14) & 127, px, py);
                        c.drawRect(px - 2f, py - 0.7f, px + 2f, py + 0.7f, paint);
                        c.restore();
                    }
                }
                break;
            default:
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.2f);
                for (int y = y0; y <= y1; y++) {
                    Path wave = new Path();
                    wave.moveTo(x0 * step, y * step);
                    for (int x = x0; x < x1; x++) {
                        float bend = (x & 1) == 0 ? -4 : 4;
                        wave.quadTo(x * step + step / 2, y * step + bend, (x + 1) * step, y * step);
                    }
                    c.drawPath(wave, paint);
                }
                break;
        }
    }

    private static int hash(int x, int y) {
        int h = x * 73856093 ^ y * 19349663;
        h ^= h >>> 13;
        h *= 1274126177;
        return (h ^ (h >>> 16)) & 0x7FFFFFFF;
    }

    private static void star(Canvas c, float cx, float cy, float r, Paint paint) {
        Path p = new Path();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float rr = (i & 1) == 0 ? r : r * 0.45f;
            float x = cx + (float) Math.cos(a) * rr, y = cy + (float) Math.sin(a) * rr;
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        c.drawPath(p, paint);
    }

    private static void label(Canvas c, Panel p, BoxSpec s, Paint paint, float bw, float bh) {
        boolean turned = Math.abs(p.labelTurn % 180) > 45;
        float along = turned ? bh : bw, across = turned ? bw : bh;
        paint.reset();
        paint.setFlags(Paint.ANTI_ALIAS_FLAG | Paint.LINEAR_TEXT_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTextSize(100);
        paint.setFakeBoldText(true);
        paint.setTextAlign(Paint.Align.CENTER);
        float textWidth = Math.max(1, paint.measureText(s.label));
        // Size in mm of the text height, limited by both directions of the face.
        float size = Math.min(across * 0.28f, along * 0.7f / textWidth * 100);
        size = Math.min(size, 16);
        float cx = p.cx(), cy = p.cy();
        // Triangles read better with the text nearer the wide edge.
        if (p.pts.length == 6 && p.parent != null) {
            float mx = (p.ax + p.bx) / 2, my = (p.ay + p.by) / 2;
            cx = cx + (mx - cx) * 0.25f;
            cy = cy + (my - cy) * 0.25f;
            size *= 0.75f;
        }
        c.save();
        c.translate(cx, cy);
        c.rotate(p.labelTurn);
        c.scale(size / 100f, size / 100f);
        float half = textWidth / 2 + 30;
        paint.setColor(base(s.colour));
        c.drawRoundRect(-half, -72, half, 62, 30, 30, paint);
        paint.setColor(inkOn(base(s.colour)));
        c.drawText(s.label, 0, 32, paint);
        c.restore();
    }

    /** Matrix taking three flat points to three screen points; false if edge-on. */
    public static boolean affine(Matrix m, float[] src, float[] dst) {
        return m.setPolyToPoly(src, 0, dst, 0, 3);
    }
}
