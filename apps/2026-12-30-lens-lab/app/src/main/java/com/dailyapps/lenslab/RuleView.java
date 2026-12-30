package com.dailyapps.lenslab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Longest sharp-star exposure versus focal length for the NPF, 500 and 300 rules. */
public class RuleView extends View {
    double n = 2.8, pitch = 4, crop = 1, f = 24;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private static final double F0 = 10, F1 = 400, T0 = 0.5, T1 = 120;

    public RuleView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
    }

    void set(double n, double pitch, double crop, double f) {
        this.n = n; this.pitch = pitch; this.crop = crop; this.f = f;
        invalidate();
    }

    private double time(int rule, double fl) {
        if (rule == 0) return (35 * n + 30 * pitch) / fl;
        if (rule == 1) return 500 / (fl * crop);
        return 300 / (fl * crop);
    }

    @Override
    protected void onDraw(Canvas cv) {
        int w = getWidth(), h = getHeight();
        float l = 34 * d, r = w - 12 * d, t = 14 * d, b = h - 26 * d;
        p.setStyle(Paint.Style.FILL);
        p.setColor(Optics.CARD2);
        cv.drawRoundRect(new RectF(l, t, r, b), 6 * d, 6 * d, p);
        p.setTextSize(10 * d);
        p.setColor(Optics.MUTED);
        p.setTextAlign(Paint.Align.RIGHT);
        double[] ts = {1, 4, 15, 60};
        String[] tl = {"1 s", "4", "15", "60"};
        for (int i = 0; i < ts.length; i++) {
            float y = yOf(ts[i], t, b);
            p.setColor(0x338FA3B5);
            cv.drawRect(l, y - 0.5f * d, r, y + 0.5f * d, p);
            p.setColor(Optics.MUTED);
            cv.drawText(tl[i], l - 4 * d, y + 3 * d, p);
        }
        p.setTextAlign(Paint.Align.CENTER);
        double[] fs = {14, 24, 50, 100, 200};
        for (double fl : fs) {
            float x = xOf(fl, l, r);
            p.setColor(0x338FA3B5);
            cv.drawRect(x - 0.5f * d, t, x + 0.5f * d, b, p);
            p.setColor(Optics.MUTED);
            cv.drawText(String.format(java.util.Locale.US, "%.0f", fl), x, b + 14 * d, p);
        }
        int[] cols = {Optics.AMBER, Optics.TEAL, Optics.PINK};
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * d);
        for (int rule = 0; rule < 3; rule++) {
            Path path = new Path();
            boolean first = true;
            for (float x = l; x <= r; x += 3 * d) {
                double fl = F0 * Math.pow(F1 / F0, (x - l) / (r - l));
                float y = yOf(time(rule, fl), t, b);
                if (first) { path.moveTo(x, y); first = false; } else path.lineTo(x, y);
            }
            p.setColor(cols[rule]);
            cv.drawPath(path, p);
        }
        float xm = xOf(f, l, r);
        p.setColor(Optics.TEXT);
        p.setStrokeWidth(1.5f * d);
        cv.drawLine(xm, t, xm, b, p);
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.LEFT);
        p.setColor(Optics.AMBER);
        cv.drawText("NPF", l + 6 * d, t + 12 * d, p);
        p.setColor(Optics.TEAL);
        cv.drawText("500", l + 38 * d, t + 12 * d, p);
        p.setColor(Optics.PINK);
        cv.drawText("300", l + 68 * d, t + 12 * d, p);
    }

    private float xOf(double fl, float l, float r) {
        double v = Math.log(Math.max(F0, Math.min(F1, fl)) / F0) / Math.log(F1 / F0);
        return (float) (l + v * (r - l));
    }

    private float yOf(double tm, float t, float b) {
        double v = Math.log(Math.max(T0, Math.min(T1, tm)) / T0) / Math.log(T1 / T0);
        return (float) (b - v * (b - t));
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), (int) (190 * d));
    }
}
