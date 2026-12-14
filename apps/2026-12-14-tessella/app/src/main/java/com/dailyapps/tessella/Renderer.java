package com.dailyapps.tessella;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.List;

/** Draws a tessellation onto any canvas: screen, thumbnail or exported picture. */
final class Renderer {
    private Renderer() {
    }

    static final String[] PALETTE_NAMES = {
            "Harbour", "Marmalade", "Fairground", "Honeycomb", "Forest", "Midnight", "Sorbet", "Ink and paper"};
    /** Three tile colours then the line colour. */
    static final int[][] PALETTES = {
            {0xff1f6f8b, 0xfff2e8cf, 0xff99c1b9, 0xff0b2e3b},
            {0xffe8833a, 0xff5b3a29, 0xfff6c667, 0xff2a160d},
            {0xffd1495b, 0xff2e8b9e, 0xffedae49, 0xff231f20},
            {0xfff2b134, 0xfffbe7a1, 0xffc9791b, 0xff4a2c0a},
            {0xff386641, 0xffa7c957, 0xffbc8a5f, 0xff132a13},
            {0xff27296d, 0xff5e63b6, 0xffa393eb, 0xfff5f7ff},
            {0xffffa5ab, 0xffb8e0d2, 0xfffce38a, 0xff6d3b47},
            {0xfff7f3ea, 0xff2d2d34, 0xffb9b4a8, 0xff111111}};

    static int inkColour(int strokeColour, int[] palette) {
        if (strokeColour == 1) return Color.WHITE;
        if (strokeColour == 2) return 0xffe63946;
        return 0xff14141c;
    }

    static class Options {
        boolean outline = true;
        boolean decorations = true;
        /** Left to right change from plain polygons into the finished shape. */
        boolean metamorphosis = false;
        float amplitude = 1f;
        int alpha = 255;
        boolean skipHome = false;
    }

    /**
     * Fills the width by height area. Tile unit (0,0) is drawn at pixel (ox, oy)
     * and one tile unit is scale pixels.
     */
    static void draw(Canvas canvas, Design d, float ox, float oy, float scale,
                     int width, int height, Options o) {
        List<List<float[]>> curves = Geometry.edgeCurves(d);
        float[][] v = Design.vertices(d.type);
        int[] pal = PALETTES[d.palette];
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
        Path path = new Path();
        float[] centre = new float[2];
        for (float[] p : v) {
            centre[0] += p[0] / v.length;
            centre[1] += p[1] / v.length;
        }
        List<Geometry.Placement> places = Geometry.tiling(d.type, -ox / scale, -oy / scale,
                (width - ox) / scale, (height - oy) / scale);
        for (Geometry.Placement place : places) {
            float[] m = place.m;
            if (o.skipHome && m[0] == 1 && m[3] == 1 && m[4] == 0 && m[5] == 0) continue;
            path.rewind();
            boolean started = false;
            for (int e = 0; e < v.length; e++) {
                float[] a = Geometry.apply(m, v[e]);
                float[] b = Geometry.apply(m, v[(e + 1) % v.length]);
                float amp = o.amplitude * morph(o, ox + (a[0] + b[0]) / 2 * scale, width);
                List<float[]> curve = curves.get(e);
                for (int i = 0; i < curve.size() - 1; i++) {
                    float[] p = Geometry.apply(m, curve.get(i));
                    if (amp != 1f) {
                        float[] tn = Geometry.toEdge(a, b, p[0], p[1]);
                        p = Geometry.onEdge(a, b, tn[0], tn[1] * amp);
                    }
                    float x = ox + p[0] * scale, y = oy + p[1] * scale;
                    if (!started) {
                        path.moveTo(x, y);
                        started = true;
                    } else {
                        path.lineTo(x, y);
                    }
                }
            }
            path.close();
            fill.setColor(pal[place.color % 3]);
            fill.setAlpha(o.alpha);
            canvas.drawPath(path, fill);
            if (o.outline) {
                line.setColor(pal[3]);
                line.setAlpha(o.alpha);
                line.setStrokeWidth(Math.max(1f, scale * 0.015f));
                canvas.drawPath(path, line);
            }
            if (o.decorations) {
                float cx = ox + Geometry.apply(m, centre)[0] * scale;
                float strength = morph(o, cx, width);
                int alpha = (int) (o.alpha * Math.max(0, Math.min(1, strength)));
                if (alpha > 0) drawStrokes(canvas, d, m, ox, oy, scale, alpha, fill, line, path);
            }
        }
    }

    private static float morph(Options o, float x, int width) {
        if (!o.metamorphosis) return 1f;
        float f = (x / width - 0.08f) / 0.8f;
        return Math.max(0, Math.min(1, f));
    }

    static void drawStrokes(Canvas canvas, Design d, float[] m, float ox, float oy, float scale,
                            int alpha, Paint fill, Paint line, Path path) {
        for (Design.Stroke s : d.strokes) {
            int colour = inkColour(s.color, PALETTES[d.palette]);
            float[] first = Geometry.apply(m, s.pts.get(0));
            if (s.dot) {
                float x = ox + first[0] * scale, y = oy + first[1] * scale;
                fill.setColor(colour);
                fill.setAlpha(alpha);
                canvas.drawCircle(x, y, scale * 0.075f, fill);
                fill.setColor(s.color == 0 ? Color.WHITE : 0xff14141c);
                fill.setAlpha(alpha);
                canvas.drawCircle(x, y, scale * 0.032f, fill);
                continue;
            }
            path.rewind();
            path.moveTo(ox + first[0] * scale, oy + first[1] * scale);
            for (int i = 1; i < s.pts.size(); i++) {
                float[] p = Geometry.apply(m, s.pts.get(i));
                path.lineTo(ox + p[0] * scale, oy + p[1] * scale);
            }
            line.setColor(colour);
            line.setAlpha(alpha);
            line.setStrokeWidth(Math.max(1f, scale * 0.028f));
            canvas.drawPath(path, line);
        }
    }
}
