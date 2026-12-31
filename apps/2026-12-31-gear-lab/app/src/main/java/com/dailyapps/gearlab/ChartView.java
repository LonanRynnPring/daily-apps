package com.dailyapps.gearlab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Custom charts: mode 0 = gear bars, 1 = log-scale strip comparison, 2 = shift step sizes. */
public class ChartView extends View {
    public static final int[] RING_COLORS = {0xFF4DD0C4, 0xFFFFB74D, 0xFFFF7A9A};
    private static final int WHITE = 0xFFFFFFFF;
    private static final int DIMC = 0xFF8A97A8;
    private static final int LIGHT = 0xFFCFD8E3;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final float d;

    public int mode = 0;
    public List<Model.Gear> gearsA = new ArrayList<Model.Gear>();
    public List<Model.Gear> gearsB = new ArrayList<Model.Gear>();
    public List<Model.Gear> ladder = new ArrayList<Model.Gear>();
    public boolean metric = true;
    public double cadence = 90;
    public String nameA = "A";
    public String nameB = "B";
    private int sel = -1;

    public ChartView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
    }

    private void txt(Canvas c, String s, float x, float y, float sp, int color, Paint.Align a) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setAlpha(255);
        p.setTextSize(sp * d);
        p.setTextAlign(a);
        c.drawText(s, x, y, p);
    }

    private String spd(double dev) {
        double k = dev * cadence * 0.06;
        if (metric) return String.format(Locale.US, "%.1f km/h", k);
        return String.format(Locale.US, "%.1f mph", k * 0.621371);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (mode == 0) drawBars(c);
        else if (mode == 1) drawStrip(c);
        else drawSteps(c);
    }

    private void drawBars(Canvas c) {
        int w = getWidth(), h = getHeight();
        List<Model.Gear> g = gearsA;
        int n = g.size();
        if (n == 0) return;
        float left = 10 * d, right = w - 10 * d, top = 46 * d, bottom = h - 24 * d;
        double mx = 0;
        int[] ringT = new int[3];
        int nr = 1;
        for (Model.Gear x : g) {
            mx = Math.max(mx, x.inches);
            if (x.ri < 3) ringT[x.ri] = x.ring;
            nr = x.nr;
        }
        float bw = (right - left) / n;
        float lx = left;
        for (int i = 0; i < nr && i < 3; i++) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(RING_COLORS[i]);
            c.drawCircle(lx + 5 * d, 12 * d, 5 * d, p);
            txt(c, ringT[i] + "T", lx + 13 * d, 16 * d, 12, LIGHT, Paint.Align.LEFT);
            lx += 56 * d;
        }
        txt(c, "dim = cross-chained", right, 16 * d, 10, DIMC, Paint.Align.RIGHT);
        if (sel >= 0 && sel < n) {
            Model.Gear s = g.get(sel);
            String t = String.format(Locale.US, "%s  %.1f in  %.2f m  gain %.1f  %s", s.label(), s.inches, s.dev, s.gain, spd(s.dev));
            txt(c, t, left, 36 * d, 12, WHITE, Paint.Align.LEFT);
        } else {
            txt(c, "Tap or drag across the bars for each gear", left, 36 * d, 12, DIMC, Paint.Align.LEFT);
        }
        for (int i = 0; i < n; i++) {
            Model.Gear x = g.get(i);
            float bh = (float) (x.inches / mx * (bottom - top));
            rf.set(left + i * bw + 1 * d, bottom - bh, left + (i + 1) * bw - 1 * d, bottom);
            p.setStyle(Paint.Style.FILL);
            p.setColor(RING_COLORS[Math.min(x.ri, 2)]);
            p.setAlpha(x.cross ? 70 : (x.dup ? 150 : 255));
            c.drawRoundRect(rf, 2 * d, 2 * d, p);
            if (x.cross) {
                p.setColor(0xFFFF5252);
                p.setAlpha(255);
                c.drawRect(rf.left, rf.top, rf.right, rf.top + 2 * d, p);
            }
            if (i == sel) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2 * d);
                p.setColor(WHITE);
                p.setAlpha(255);
                c.drawRoundRect(rf, 2 * d, 2 * d, p);
                p.setStyle(Paint.Style.FILL);
            }
            if (bw >= 15 * d) {
                txt(c, "" + x.cog, left + (i + 0.5f) * bw, bottom + 13 * d, 9, DIMC, Paint.Align.CENTER);
            }
        }
    }

    private float sx(double in, double l0, double l1, float left, float right) {
        return left + (float) ((Math.log(in) - l0) / (l1 - l0) * (right - left));
    }

    private void drawTicks(Canvas c, List<Model.Gear> list, float y0, float y1, double l0, double l1, float left, float right) {
        p.setStyle(Paint.Style.FILL);
        p.setStrokeWidth(3 * d);
        for (Model.Gear x : list) {
            float xx = sx(x.inches, l0, l1, left, right);
            p.setColor(RING_COLORS[Math.min(x.ri, 2)]);
            p.setAlpha(x.cross ? 70 : 255);
            c.drawLine(xx, y0, xx, y1, p);
        }
        p.setAlpha(255);
    }

    private void drawStrip(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (gearsA.isEmpty()) return;
        boolean hasB = !gearsB.isEmpty();
        float left = 14 * d, right = w - 14 * d;
        double lo = Double.MAX_VALUE, hi = 0;
        for (Model.Gear x : gearsA) {
            lo = Math.min(lo, x.inches);
            hi = Math.max(hi, x.inches);
        }
        for (Model.Gear x : gearsB) {
            lo = Math.min(lo, x.inches);
            hi = Math.max(hi, x.inches);
        }
        lo *= 0.9;
        hi *= 1.1;
        double l0 = Math.log(lo), l1 = Math.log(hi);
        float axisY = h - 26 * d;
        double[] marks = {10, 15, 20, 25, 30, 40, 50, 60, 70, 80, 90, 100, 120, 140, 160};
        for (double m : marks) {
            if (m > lo && m < hi) {
                float x = sx(m, l0, l1, left, right);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF2F3A4C);
                p.setAlpha(255);
                p.setStrokeWidth(1 * d);
                c.drawLine(x, 26 * d, x, axisY, p);
                txt(c, "" + (int) m, x, axisY + 14 * d, 10, DIMC, Paint.Align.CENTER);
            }
        }
        txt(c, "gear inches (log scale, right = harder)", right, h - 3 * d, 9, DIMC, Paint.Align.RIGHT);
        float rowH = hasB ? (axisY - 40 * d - 26 * d) / 2 : (axisY - 40 * d);
        txt(c, "A  " + nameA, left, 18 * d, 11, LIGHT, Paint.Align.LEFT);
        drawTicks(c, gearsA, 24 * d, 24 * d + rowH, l0, l1, left, right);
        if (hasB) {
            float yb = 24 * d + rowH + 16 * d;
            txt(c, "B  " + nameB, left, yb, 11, LIGHT, Paint.Align.LEFT);
            drawTicks(c, gearsB, yb + 6 * d, yb + 6 * d + rowH, l0, l1, left, right);
        }
    }

    private void drawSteps(Canvas c) {
        int w = getWidth(), h = getHeight();
        int n = ladder.size() - 1;
        float left = 10 * d, right = w - 10 * d, top = 46 * d, bottom = h - 26 * d;
        if (n < 1) {
            txt(c, "Need at least two gears", left, 30 * d, 12, DIMC, Paint.Align.LEFT);
            return;
        }
        double[] st = new double[n];
        double mx = 0.16;
        for (int i = 0; i < n; i++) {
            st[i] = ladder.get(i + 1).ratio / ladder.get(i).ratio - 1;
            mx = Math.max(mx, st[i] * 1.1);
        }
        txt(c, "Jump between neighbouring gears (%).  F = front shift", left, 16 * d, 11, LIGHT, Paint.Align.LEFT);
        if (sel >= 0 && sel < n) {
            Model.Gear a = ladder.get(sel), b = ladder.get(sel + 1);
            double drop = cadence - cadence / (1 + st[sel]);
            String t = String.format(Locale.US, "%s to %s  +%.1f%%  cadence -%.0f rpm at %.0f", a.label(), b.label(), st[sel] * 100, drop, cadence);
            txt(c, t, left, 36 * d, 12, WHITE, Paint.Align.LEFT);
        } else {
            txt(c, "Tap a bar. Under 9% is smooth, over 13% is a big jump", left, 36 * d, 12, DIMC, Paint.Align.LEFT);
        }
        double[] refs = {0.05, 0.10, 0.15};
        for (double r : refs) {
            if (r < mx) {
                float y = bottom - (float) (r / mx * (bottom - top));
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF2F3A4C);
                p.setAlpha(255);
                p.setStrokeWidth(1 * d);
                c.drawLine(left, y, right, y, p);
            }
        }
        float bw = (right - left) / n;
        for (int i = 0; i < n; i++) {
            float bh = (float) (st[i] / mx * (bottom - top));
            rf.set(left + i * bw + 1.5f * d, bottom - bh, left + (i + 1) * bw - 1.5f * d, bottom);
            int col = st[i] <= 0.09 ? 0xFF66BB6A : (st[i] <= 0.13 ? 0xFFFFB74D : 0xFFFF6B6B);
            p.setStyle(Paint.Style.FILL);
            p.setColor(col);
            p.setAlpha(255);
            c.drawRoundRect(rf, 2 * d, 2 * d, p);
            if (i == sel) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2 * d);
                p.setColor(WHITE);
                c.drawRoundRect(rf, 2 * d, 2 * d, p);
                p.setStyle(Paint.Style.FILL);
            }
            float cx = left + (i + 0.5f) * bw;
            if (bw >= 16 * d) {
                txt(c, String.format(Locale.US, "%.0f", st[i] * 100), cx, rf.top - 3 * d, 9, LIGHT, Paint.Align.CENTER);
            }
            if (ladder.get(i + 1).ri != ladder.get(i).ri) {
                txt(c, "F", cx, bottom + 14 * d, 11, RING_COLORS[Math.min(ladder.get(i + 1).ri, 2)], Paint.Align.CENTER);
            }
        }
    }

    public void clearSelection() {
        sel = -1;
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (mode == 1) return false;
        int n = mode == 0 ? gearsA.size() : Math.max(0, ladder.size() - 1);
        if (n == 0) return false;
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            float left = 10 * d, right = getWidth() - 10 * d;
            int idx = (int) ((e.getX() - left) / ((right - left) / n));
            if (idx < 0) idx = 0;
            if (idx > n - 1) idx = n - 1;
            if (idx != sel) {
                sel = idx;
                invalidate();
            }
            return true;
        }
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        }
        return true;
    }
}
