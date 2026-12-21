package com.dailyapps.frond;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

public class Renderer {
    public static Paint linePaint() {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        return p;
    }

    public static Paint fillPaint() {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        return p;
    }

    public static void drawSegs(Canvas c, Geo g, int from, int to, float s, float tx, float ty,
                                int vw, int vh, Paint pl, Paint pf) {
        if (to > g.n) to = g.n;
        for (int i = from; i < to; i++) {
            float a = g.x1[i] * s + tx, b = g.y1[i] * s + ty;
            float w = g.w[i];
            if (w < 0) {
                float r = Math.max(1.5f, -w * s);
                if (a < -r || a > vw + r || b < -r || b > vh + r) continue;
                pf.setColor(g.col[i]);
                c.drawCircle(a, b, r, pf);
                continue;
            }
            float cx = g.x2[i] * s + tx, d = g.y2[i] * s + ty;
            float pw = Math.max(0.8f, w * s);
            if ((a < -pw && cx < -pw) || (a > vw + pw && cx > vw + pw)
                    || (b < -pw && d < -pw) || (b > vh + pw && d > vh + pw)) continue;
            pl.setColor(g.col[i]);
            pl.setStrokeWidth(pw);
            c.drawLine(a, b, cx, d, pl);
        }
    }

    public static Bitmap render(Geo g, int bg, int W, int H) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(bg);
        if (g == null || g.n == 0) return b;
        float s = Math.min(W / (g.bw * 1.12f), H / (g.bh * 1.12f));
        drawSegs(c, g, 0, g.n, s, W / 2f, H / 2f, W, H, linePaint(), fillPaint());
        return b;
    }
}
