package com.dailyapps.lenslab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Log-distance diagram of the sharp zone plus a blur-versus-distance curve. */
public class DofView extends View {
    double f = 50, n = 2.8, s = 3, coc = 0.02, near = 2, far = 5, hyper = 30;
    boolean imp = false;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;

    public DofView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        tp.setTextSize(10 * d);
        tp.setColor(Optics.MUTED);
        tp.setTextAlign(Paint.Align.CENTER);
    }

    void set(double f, double n, double s, double coc, double[] r, boolean imp) {
        this.f = f; this.n = n; this.s = s; this.coc = coc;
        this.near = r[0]; this.far = r[1]; this.hyper = r[2]; this.imp = imp;
        invalidate();
    }

    private float l, r;
    private static final double LMIN = Math.log10(0.1), LMAX = Math.log10(300);

    private float xOf(double m) {
        double lg = Math.log10(Math.max(0.1, Math.min(300, m)));
        return (float) (l + (lg - LMIN) / (LMAX - LMIN) * (r - l));
    }

    private double dOf(float x) {
        return Math.pow(10, LMIN + (x - l) / (r - l) * (LMAX - LMIN));
    }

    @Override
    protected void onDraw(Canvas cv) {
        int w = getWidth(), h = getHeight();
        l = 14 * d;
        r = w - 14 * d;
        float bandTop = 30 * d, bandBot = 76 * d;

        // band background
        p.setStyle(Paint.Style.FILL);
        p.setColor(Optics.CARD2);
        cv.drawRoundRect(new RectF(l, bandTop, r, bandBot), 6 * d, 6 * d, p);

        // sharp zone
        float xn = xOf(near);
        float xf = Double.isInfinite(far) ? r : xOf(far);
        p.setColor(0x883DD6C4);
        cv.drawRect(xn, bandTop, xf, bandBot, p);
        p.setColor(Optics.TEAL);
        cv.drawRect(xn - 1 * d, bandTop, xn + 1 * d, bandBot, p);
        if (!Double.isInfinite(far) && xf < r) cv.drawRect(xf - 1 * d, bandTop, xf + 1 * d, bandBot, p);
        else {
            Path ar = new Path();
            ar.moveTo(r - 10 * d, bandTop + 14 * d);
            ar.lineTo(r - 2 * d, (bandTop + bandBot) / 2);
            ar.lineTo(r - 10 * d, bandBot - 14 * d);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * d);
            cv.drawPath(ar, p);
            p.setStyle(Paint.Style.FILL);
        }

        // focus line
        float xs = xOf(s);
        p.setColor(Optics.AMBER);
        cv.drawRect(xs - 1.5f * d, bandTop - 8 * d, xs + 1.5f * d, bandBot + 4 * d, p);
        tp.setColor(Optics.AMBER);
        cv.drawText("focus", Math.max(l + 14 * d, Math.min(r - 14 * d, xs)), bandTop - 12 * d, tp);

        // hyperfocal marker
        if (hyper < 300) {
            float xh = xOf(hyper);
            p.setColor(Optics.PINK);
            Path tri = new Path();
            tri.moveTo(xh, bandBot + 2 * d);
            tri.lineTo(xh - 5 * d, bandBot + 10 * d);
            tri.lineTo(xh + 5 * d, bandBot + 10 * d);
            tri.close();
            cv.drawPath(tri, p);
            tp.setColor(Optics.PINK);
            cv.drawText("H", xh, bandBot + 22 * d, tp);
        }

        // axis ticks
        tp.setColor(Optics.MUTED);
        double[] ticks;
        String[] labels;
        if (imp) {
            ticks = new double[] {1 / 3.28084, 3 / 3.28084, 10 / 3.28084, 30 / 3.28084, 100 / 3.28084, 300 / 3.28084, 900 / 3.28084};
            labels = new String[] {"1 ft", "3", "10", "30", "100", "300", "900"};
        } else {
            ticks = new double[] {0.1, 0.3, 1, 3, 10, 30, 100};
            labels = new String[] {"0.1 m", "0.3", "1", "3", "10", "30", "100"};
        }
        p.setColor(0x558FA3B5);
        for (int i = 0; i < ticks.length; i++) {
            float x = xOf(ticks[i]);
            cv.drawRect(x - 0.5f * d, bandBot, x + 0.5f * d, bandBot + 5 * d, p);
            if (!(hyper < 300 && Math.abs(x - xOf(hyper)) < 12 * d)) cv.drawText(labels[i], x, bandBot + 18 * d, tp);
        }

        // blur curve
        float y0 = h - 22 * d, y1 = bandBot + 46 * d;
        p.setColor(Optics.CARD2);
        cv.drawRoundRect(new RectF(l, y1 - 6 * d, r, y0 + 4 * d), 6 * d, 6 * d, p);
        float yLimit = y0 - (float) (1.0 / 3.0) * (y0 - y1);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * d);
        p.setColor(Optics.TEAL);
        p.setPathEffect(new DashPathEffect(new float[] {6 * d, 4 * d}, 0));
        cv.drawLine(l, yLimit, r, yLimit, p);
        p.setPathEffect(null);
        Path curve = new Path();
        boolean first = true;
        for (float x = l; x <= r; x += 3 * d) {
            double ratio = Optics.blurRatio(f, n, s, coc, dOf(x));
            float y = y0 - (float) (Math.min(ratio, 3.0) / 3.0) * (y0 - y1);
            if (first) { curve.moveTo(x, y); first = false; } else curve.lineTo(x, y);
        }
        p.setColor(Optics.TEXT);
        p.setStrokeWidth(2 * d);
        cv.drawPath(curve, p);
        p.setStyle(Paint.Style.FILL);
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setColor(Optics.TEAL);
        cv.drawText("sharp limit", l + 4 * d, yLimit - 4 * d, tp);
        tp.setColor(Optics.MUTED);
        cv.drawText("blur at each distance", l + 4 * d, y1 + 8 * d, tp);
        tp.setTextAlign(Paint.Align.CENTER);
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), (int) (250 * d));
    }
}
