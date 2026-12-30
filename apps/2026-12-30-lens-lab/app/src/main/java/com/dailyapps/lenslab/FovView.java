package com.dailyapps.lenslab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Top-down view of the angle of view for a ladder of common focal lengths. */
public class FovView extends View {
    double sw = 36, f = 50;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;

    public FovView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
    }

    void set(double sw, double f) {
        this.sw = sw;
        this.f = f;
        invalidate();
    }

    private float radiusFrac(double focal) {
        double t = (Math.log(focal) - Math.log(12)) / (Math.log(400) - Math.log(12));
        t = Math.max(0, Math.min(1, t));
        return (float) (0.38 + 0.62 * t);
    }

    @Override
    protected void onDraw(Canvas cv) {
        int w = getWidth(), h = getHeight();
        float cx = w / 2f, camY = h - 20 * d;
        double amaxDeg = Math.max(Optics.hFov(sw, Optics.LADDER[0]), Optics.hFov(sw, f)) / 2;
        double amax = Math.toRadians(Math.min(amaxDeg, 85));
        float L = (float) Math.min(h - 46 * d, (w / 2f - 22 * d) / Math.max(0.2, Math.sin(amax)));
        p.setTextSize(10 * d);
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < Optics.LADDER.length; i++) {
            double fl = Optics.LADDER[i];
            double a = Math.toRadians(Math.min(85, Optics.hFov(sw, fl) / 2));
            float rr = L * radiusFrac(fl);
            float ex = (float) (rr * Math.sin(a)), ey = (float) (rr * Math.cos(a));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f * d);
            p.setColor(0x668FA3B5);
            Path pa = new Path();
            pa.moveTo(cx, camY);
            pa.lineTo(cx - ex, camY - ey);
            pa.lineTo(cx + ex, camY - ey);
            pa.close();
            cv.drawPath(pa, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Optics.MUTED);
            p.setTextAlign(Paint.Align.LEFT);
            cv.drawText(String.format(java.util.Locale.US, "%.0f", fl), cx + ex + 3 * d, camY - ey + 4 * d, p);
        }
        // current lens
        double a = Math.toRadians(Math.min(85, Optics.hFov(sw, f) / 2));
        float rr = L * radiusFrac(f);
        float ex = (float) (rr * Math.sin(a)), ey = (float) (rr * Math.cos(a));
        Path cur = new Path();
        cur.moveTo(cx, camY);
        cur.lineTo(cx - ex, camY - ey);
        cur.lineTo(cx + ex, camY - ey);
        cur.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x55FFB400);
        cv.drawPath(cur, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.2f * d);
        p.setColor(Optics.AMBER);
        cv.drawPath(cur, p);
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(Optics.AMBER);
        p.setTextSize(12 * d);
        cv.drawText(String.format(java.util.Locale.US, "%.0f mm  \u00B7  %.1f\u00B0", f, Optics.hFov(sw, f)), cx, camY - ey * 0.5f, p);
        // camera body
        p.setColor(Optics.TEXT);
        cv.drawRoundRect(cx - 12 * d, camY, cx + 12 * d, camY + 14 * d, 3 * d, 3 * d, p);
        cv.drawCircle(cx, camY, 5 * d, p);
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), (int) (250 * d));
    }
}
