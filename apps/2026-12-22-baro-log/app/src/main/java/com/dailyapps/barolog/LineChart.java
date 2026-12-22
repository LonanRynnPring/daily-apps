package com.dailyapps.barolog;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class LineChart extends View {
    private double[] xs = new double[0];
    private double[] ys = new double[0];
    private int xmode = 0; // 0 = epoch millis clock, 1 = elapsed seconds
    private int decimals = 1;
    private double minSpan = 1;
    private String unit = "";
    private int touchIdx = -1;
    private final float d;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bub = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);

    public LineChart(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        line.setColor(0xFF4FC3F7);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.2f * d);
        line.setStrokeJoin(Paint.Join.ROUND);
        fill.setColor(0x334FC3F7);
        fill.setStyle(Paint.Style.FILL);
        grid.setColor(0x33FFFFFF);
        grid.setStrokeWidth(1f);
        txt.setColor(0xFF8FA3BF);
        txt.setTextSize(10.5f * d);
        bub.setColor(0xFF263A57);
        dot.setColor(0xFFFFFFFF);
    }

    public void setLineColor(int c) {
        line.setColor(c);
        fill.setColor((c & 0x00FFFFFF) | 0x33000000);
    }

    public void setData(double[] x, double[] y, int xmode, int decimals, double minSpan, String unit) {
        this.xs = x;
        this.ys = y;
        this.xmode = xmode;
        this.decimals = decimals;
        this.minSpan = minSpan;
        this.unit = unit;
        this.touchIdx = -1;
        invalidate();
    }

    private String fx(double x, double span) {
        if (xmode == 1) {
            int s = (int) Math.round(x);
            if (s < 3600) return (s / 60) + "m";
            return (s / 3600) + "h" + String.format(Locale.US, "%02d", (s % 3600) / 60);
        }
        SimpleDateFormat f = new SimpleDateFormat(span > 30 * 3600 * 1000.0 ? "EEE HH:mm" : "HH:mm", Locale.getDefault());
        return f.format(new Date((long) x));
    }

    private String fy(double v) {
        return String.format(Locale.US, "%." + decimals + "f", v);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float left = 46 * d, right = 10 * d, top = 10 * d, bottom = 22 * d;
        int n = Math.min(xs.length, ys.length);
        txt.setTextAlign(Paint.Align.CENTER);
        if (n < 2) {
            c.drawText("Collecting data...", w / 2, h / 2, txt);
            return;
        }
        double mn = 1e18, mx = -1e18;
        for (int i = 0; i < n; i++) {
            if (ys[i] < mn) mn = ys[i];
            if (ys[i] > mx) mx = ys[i];
        }
        if (mx - mn < minSpan) {
            double mid = (mx + mn) / 2;
            mn = mid - minSpan / 2;
            mx = mid + minSpan / 2;
        } else {
            double pad = (mx - mn) * 0.08;
            mn -= pad;
            mx += pad;
        }
        double x0 = xs[0], x1 = xs[n - 1];
        if (x1 <= x0) x1 = x0 + 1;
        float pw = w - left - right, ph = h - top - bottom;
        txt.setTextAlign(Paint.Align.RIGHT);
        for (int i = 0; i <= 4; i++) {
            float y = top + ph * i / 4f;
            c.drawLine(left, y, w - right, y, grid);
            c.drawText(fy(mx - (mx - mn) * i / 4.0), left - 5 * d, y + 4 * d, txt);
        }
        for (int i = 0; i <= 3; i++) {
            float x = left + pw * i / 3f;
            txt.setTextAlign(i == 0 ? Paint.Align.LEFT : (i == 3 ? Paint.Align.RIGHT : Paint.Align.CENTER));
            c.drawText(fx(x0 + (x1 - x0) * i / 3.0, x1 - x0), x, h - 5 * d, txt);
        }
        Path p = new Path();
        Path f = new Path();
        for (int i = 0; i < n; i++) {
            float x = left + (float) ((xs[i] - x0) / (x1 - x0)) * pw;
            float y = top + (float) ((mx - ys[i]) / (mx - mn)) * ph;
            if (i == 0) {
                p.moveTo(x, y);
                f.moveTo(x, top + ph);
                f.lineTo(x, y);
            } else {
                p.lineTo(x, y);
                f.lineTo(x, y);
            }
            if (i == n - 1) {
                f.lineTo(x, top + ph);
                f.close();
            }
        }
        c.drawPath(f, fill);
        c.drawPath(p, line);
        if (touchIdx >= 0 && touchIdx < n) {
            float x = left + (float) ((xs[touchIdx] - x0) / (x1 - x0)) * pw;
            float y = top + (float) ((mx - ys[touchIdx]) / (mx - mn)) * ph;
            c.drawLine(x, top, x, top + ph, txt);
            c.drawCircle(x, y, 4 * d, dot);
            String s = fy(ys[touchIdx]) + " " + unit + "  " + fx(xs[touchIdx], x1 - x0);
            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setColor(0xFFFFFFFF);
            tp.setTextSize(11.5f * d);
            float tw = tp.measureText(s) + 14 * d;
            float bx = Math.max(left, Math.min(w - right - tw, x - tw / 2));
            c.drawRoundRect(new RectF(bx, top, bx + tw, top + 22 * d), 6 * d, 6 * d, bub);
            c.drawText(s, bx + 7 * d, top + 15 * d, tp);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int n = Math.min(xs.length, ys.length);
        if (n < 2) return false;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            touchIdx = -1;
            invalidate();
            return true;
        }
        float left = 46 * d, right = 10 * d;
        float pw = getWidth() - left - right;
        double frac = (e.getX() - left) / pw;
        if (frac < 0) frac = 0;
        if (frac > 1) frac = 1;
        double target = xs[0] + frac * (xs[n - 1] - xs[0]);
        int best = 0;
        double bd = 1e18;
        for (int i = 0; i < n; i++) {
            double dd = Math.abs(xs[i] - target);
            if (dd < bd) {
                bd = dd;
                best = i;
            }
        }
        touchIdx = best;
        invalidate();
        return true;
    }
}
