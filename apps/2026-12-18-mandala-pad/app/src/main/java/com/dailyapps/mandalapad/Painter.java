package com.dailyapps.mandalapad;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

public class Painter {
    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final float[] HSV = new float[3];

    public static void renderAll(Canvas c, int size, Doc d) {
        c.drawColor(d.bg);
        float h = size / 2f;
        for (int k = 0; k < d.strokes.size(); k++) {
            Stroke s = d.strokes.get(k);
            float cum = 0f;
            int cnt = s.count();
            for (int i = 0; i < cnt; i++) {
                if (i > 0) cum += dist(s, i);
                drawPoint(c, h, h, h, d, s, i, cum);
            }
        }
    }

    public static float dist(Stroke s, int i) {
        float dx = s.pts[2 * i] - s.pts[2 * i - 2];
        float dy = s.pts[2 * i + 1] - s.pts[2 * i - 1];
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    public static int colorAt(Stroke s, float cum) {
        if (!s.rainbow) return s.color;
        HSV[0] = (s.hue + cum * 180f) % 360f;
        HSV[1] = 0.85f;
        HSV[2] = 1f;
        return Color.HSVToColor(HSV);
    }

    public static void drawPoint(Canvas c, float cx, float cy, float r, Doc d, Stroke s, int i, float cum) {
        float x1 = s.pts[2 * i];
        float y1 = s.pts[2 * i + 1];
        boolean seg = s.type == 0 && i > 0;
        float x0 = seg ? s.pts[2 * i - 2] : x1;
        float y0 = seg ? s.pts[2 * i - 1] : y1;
        int col = colorAt(s, cum);
        float wpx = s.width * r;
        if (s.type == 1) wpx = wpx * 0.9f;
        int n = d.segments;
        for (int k = 0; k < n; k++) {
            c.save();
            c.rotate(k * 360f / n, cx, cy);
            drawOne(c, cx, cy, r, x0, y0, x1, y1, seg, col, wpx, s.glow);
            if (d.mirror) {
                c.save();
                c.scale(-1f, 1f, cx, cy);
                drawOne(c, cx, cy, r, x0, y0, x1, y1, seg, col, wpx, s.glow);
                c.restore();
            }
            c.restore();
        }
    }

    private static int withAlpha(int col, int a) {
        return Color.argb(a, Color.red(col), Color.green(col), Color.blue(col));
    }

    private static void drawOne(Canvas c, float cx, float cy, float r,
                                float x0, float y0, float x1, float y1,
                                boolean seg, int col, float wpx, boolean glow) {
        P.setStyle(seg ? Paint.Style.STROKE : Paint.Style.FILL);
        P.setStrokeCap(Paint.Cap.ROUND);
        if (glow) {
            glowLayer(c, cx, cy, r, x0, y0, x1, y1, seg, withAlpha(col, 26), wpx * 3.4f);
            glowLayer(c, cx, cy, r, x0, y0, x1, y1, seg, withAlpha(col, 60), wpx * 1.9f);
        }
        glowLayer(c, cx, cy, r, x0, y0, x1, y1, seg, col, wpx);
    }

    private static void glowLayer(Canvas c, float cx, float cy, float r,
                                  float x0, float y0, float x1, float y1,
                                  boolean seg, int col, float w) {
        P.setColor(col);
        if (seg) {
            P.setStrokeWidth(w);
            c.drawLine(cx + x0 * r, cy + y0 * r, cx + x1 * r, cy + y1 * r, P);
        } else {
            c.drawCircle(cx + x1 * r, cy + y1 * r, w / 2f, P);
        }
    }
}
