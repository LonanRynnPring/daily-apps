package com.dailyapps.noiselog;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.Locale;

/** Shared look and feel. */
final class Lv {
    static final int BG = 0xFF0F1318;
    static final int CARD = 0xFF1A2029;
    static final int TEXT = 0xFFE8ECF1;
    static final int MUTED = 0xFF8A94A3;
    static final int ACCENT = 0xFF4DA3FF;
    static final int GRID = 0xFF2A323E;

    static int color(double db) {
        if (db < 55) return 0xFF3DDC84;
        if (db < 70) return 0xFFB5E04A;
        if (db < 85) return 0xFFFFC857;
        if (db < 100) return 0xFFFF8A3D;
        return 0xFFFF4D4D;
    }

    static String describe(double db) {
        if (db < 30) return "Very quiet";
        if (db < 40) return "Library quiet";
        if (db < 50) return "Quiet room";
        if (db < 60) return "Normal home";
        if (db < 70) return "Conversation";
        if (db < 80) return "Busy street";
        if (db < 90) return "Loud: traffic, vacuum";
        if (db < 100) return "Very loud: hearing risk";
        if (db < 110) return "Power tools, club";
        return "Dangerous: protect your ears";
    }

    /** Permitted exposure time in seconds at an A-weighted level (NIOSH: 85 dBA for 8 h, 3 dB exchange). */
    static double safeSeconds(double db) {
        return 28800.0 * Math.pow(2, -(db - 85) / 3.0);
    }

    /** Percent of the daily noise dose used by this much time at this level (nothing below 80 dBA). */
    static double doseFor(double db, double secs) {
        if (db < 80) return 0;
        return 100.0 * secs / safeSeconds(db);
    }

    static String dur(double secs) {
        int s = (int) Math.round(secs);
        if (s >= 3600) return (s / 3600) + " h " + ((s % 3600) / 60) + " min";
        if (s >= 60) return (s / 60) + " min " + (s % 60) + " s";
        return s + " s";
    }

    static String f1(double v) {
        return String.format(Locale.US, "%.1f", v);
    }
}

/** Arc gauge showing the current level. */
class GaugeView extends View {
    private double level = 30;
    private String unit = "dB(A)", label = "";
    private boolean active;
    private final float dp;
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    GaugeView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(16 * dp);
        big.setTextAlign(Paint.Align.CENTER);
        big.setTextSize(64 * dp);
        big.setFakeBoldText(true);
        small.setTextAlign(Paint.Align.CENTER);
    }

    void set(double level, String unit, String label, boolean active) {
        this.level = level;
        this.unit = unit;
        this.label = label;
        this.active = active;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2, cy = h * 0.54f;
        float r = Math.min(w / 2, h / 2) - 14 * dp;
        oval.set(cx - r, cy - r, cx + r, cy + r);
        int n = 60;
        float total = 240, start = 150;
        for (int i = 0; i < n; i++) {
            double v = 30 + (i + 0.5) * 90.0 / n;
            arc.setColor(Lv.color(v));
            arc.setAlpha(active && v <= level ? 255 : 60);
            c.drawArc(oval, start + i * total / n, total / n - 1f, false, arc);
        }
        big.setColor(active ? Lv.color(level) : Lv.MUTED);
        c.drawText(active ? Lv.f1(level) : "--", cx, cy + 18 * dp, big);
        small.setColor(Lv.MUTED);
        small.setTextSize(18 * dp);
        c.drawText(unit, cx, cy + 46 * dp, small);
        small.setColor(Lv.TEXT);
        small.setTextSize(15 * dp);
        c.drawText(label, cx, cy + 74 * dp, small);
        small.setColor(Lv.MUTED);
        small.setTextSize(11 * dp);
        c.drawText("30", cx - r * 0.87f, cy + r * 0.95f, small);
        c.drawText("120", cx + r * 0.87f, cy + r * 0.95f, small);
    }
}

/** Line chart of 1-second levels. */
class ChartView extends View {
    private float[] data = new float[0];
    private int n;
    private int window;
    private boolean compact;
    private float touchX = -1;
    private final float dp;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    ChartView(Context c, boolean compact) {
        super(c);
        this.compact = compact;
        dp = c.getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2 * dp);
        line.setColor(Lv.ACCENT);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Lv.ACCENT);
        fill.setAlpha(50);
        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(1 * dp);
        grid.setColor(Lv.GRID);
        txt.setColor(Lv.MUTED);
        txt.setTextSize(10 * dp);
        bg.setColor(Lv.CARD);
    }

    void setData(float[] d, int count) {
        data = d;
        n = count;
        invalidate();
    }

    void setWindow(int w) {
        window = w;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (compact) return false;
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN && getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) touchX = -1;
        else touchX = e.getX();
        invalidate();
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        rect.set(0, 0, w, h);
        c.drawRoundRect(rect, 10 * dp, 10 * dp, bg);
        float padL = compact ? 6 * dp : 34 * dp, padR = compact ? 6 * dp : 10 * dp;
        float padT = compact ? 6 * dp : 12 * dp, padB = compact ? 6 * dp : 20 * dp;
        float x0 = padL, x1 = w - padR, y0 = padT, y1 = h - padB;
        int from = window > 0 ? Math.max(0, n - window) : 0;
        int cnt = n - from;
        float lo = 30, hi = 100;
        for (int i = from; i < n; i++) {
            lo = Math.min(lo, (float) Math.floor(data[i] / 10f) * 10f);
            hi = Math.max(hi, (float) Math.ceil(data[i] / 10f) * 10f);
        }
        lo = Math.max(lo, 0);
        for (float v = lo; v <= hi + 0.1f; v += 10f) {
            float y = y1 - (v - lo) / (hi - lo) * (y1 - y0);
            c.drawLine(x0, y, x1, y, grid);
            if (!compact) c.drawText(String.valueOf((int) v), 4 * dp, y + 3.5f * dp, txt);
        }
        if (85 > lo && 85 < hi) {
            float y = y1 - (85 - lo) / (hi - lo) * (y1 - y0);
            Paint d = new Paint(Paint.ANTI_ALIAS_FLAG);
            d.setStyle(Paint.Style.STROKE);
            d.setStrokeWidth(1.5f * dp);
            d.setColor(0xAAFF8A3D);
            d.setPathEffect(new DashPathEffect(new float[]{8 * dp, 6 * dp}, 0));
            c.drawLine(x0, y, x1, y, d);
        }
        if (cnt < 1) {
            txt.setTextAlign(Paint.Align.CENTER);
            c.drawText("No data yet", (x0 + x1) / 2, (y0 + y1) / 2, txt);
            txt.setTextAlign(Paint.Align.LEFT);
            return;
        }
        path.reset();
        float firstX = 0, lastX = 0;
        for (int i = from; i < n; i++) {
            float x;
            if (window > 0) x = x1 - (n - 1 - i) * (x1 - x0) / Math.max(1, window - 1);
            else x = x0 + (i - from) * (x1 - x0) / Math.max(1, cnt - 1);
            float y = y1 - (data[i] - lo) / (hi - lo) * (y1 - y0);
            if (i == from) {
                path.moveTo(x, y);
                firstX = x;
            } else path.lineTo(x, y);
            lastX = x;
        }
        if (cnt == 1) {
            float y = y1 - (data[from] - lo) / (hi - lo) * (y1 - y0);
            path.lineTo(lastX + 1, y);
        }
        Path f = new Path(path);
        f.lineTo(lastX, y1);
        f.lineTo(firstX, y1);
        f.close();
        c.drawPath(f, fill);
        c.drawPath(path, line);
        if (!compact) {
            txt.setTextAlign(Paint.Align.LEFT);
            String a = window > 0 ? "-" + Math.min(window, n) + " s" : "0 s";
            c.drawText(a, x0, h - 5 * dp, txt);
            txt.setTextAlign(Paint.Align.RIGHT);
            c.drawText(window > 0 ? "now" : n + " s", x1, h - 5 * dp, txt);
            txt.setTextAlign(Paint.Align.LEFT);
            if (touchX >= 0) {
                int idx;
                if (window > 0) idx = n - 1 - Math.round((x1 - touchX) / (x1 - x0) * Math.max(1, window - 1));
                else idx = from + Math.round((touchX - x0) / (x1 - x0) * Math.max(1, cnt - 1));
                idx = Math.max(from, Math.min(n - 1, idx));
                float x;
                if (window > 0) x = x1 - (n - 1 - idx) * (x1 - x0) / Math.max(1, window - 1);
                else x = x0 + (idx - from) * (x1 - x0) / Math.max(1, cnt - 1);
                Paint cur = new Paint(Paint.ANTI_ALIAS_FLAG);
                cur.setColor(Lv.TEXT);
                cur.setStrokeWidth(1 * dp);
                c.drawLine(x, y0, x, y1, cur);
                cur.setTextSize(12 * dp);
                cur.setFakeBoldText(true);
                String t = idx + " s: " + Lv.f1(data[idx]) + " dB";
                float tw = cur.measureText(t);
                float tx = Math.max(x0, Math.min(x1 - tw, x - tw / 2));
                c.drawText(t, tx, y0 + 12 * dp, cur);
            }
        }
    }
}

/** Horizontal bar with a 100% marker. */
class HBar extends View {
    private double pct;
    private final float dp;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    HBar(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
    }

    void set(double pct) {
        this.pct = pct;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float top = h / 2 - 8 * dp, bot = h / 2 + 8 * dp;
        p.setColor(Lv.GRID);
        r.set(0, top, w, bot);
        c.drawRoundRect(r, 8 * dp, 8 * dp, p);
        double scale = 150;
        float fw = (float) (Math.min(pct, scale) / scale * w);
        p.setColor(pct < 50 ? 0xFF3DDC84 : (pct < 100 ? 0xFFFFC857 : 0xFFFF4D4D));
        r.set(0, top, Math.max(fw, 2 * dp), bot);
        c.drawRoundRect(r, 8 * dp, 8 * dp, p);
        float mx = (float) (100 / scale * w);
        p.setColor(Lv.TEXT);
        p.setStrokeWidth(2 * dp);
        c.drawLine(mx, top - 4 * dp, mx, bot + 4 * dp, p);
    }
}

/** Seven-day dose bars. */
class BarsView extends View {
    private double[] vals = new double[0];
    private String[] labels = new String[0];
    private final float dp;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    BarsView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
    }

    void set(double[] v, String[] l) {
        vals = v;
        labels = l;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        int n = vals.length;
        if (n == 0) return;
        double max = 120;
        for (double v : vals) max = Math.max(max, v * 1.15);
        float top = 16 * dp, bot = h - 20 * dp;
        float slot = w / n, bw = slot * 0.55f;
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < n; i++) {
            float cx = slot * (i + 0.5f);
            float bh = (float) (vals[i] / max * (bot - top));
            p.setColor(vals[i] < 50 ? 0xFF3DDC84 : (vals[i] < 100 ? 0xFFFFC857 : 0xFFFF4D4D));
            r.set(cx - bw / 2, bot - Math.max(bh, vals[i] > 0 ? 2 * dp : 0), cx + bw / 2, bot);
            c.drawRoundRect(r, 4 * dp, 4 * dp, p);
            p.setColor(Lv.MUTED);
            p.setTextSize(11 * dp);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText(labels[i], cx, h - 5 * dp, p);
            if (vals[i] > 0) {
                p.setColor(Lv.TEXT);
                c.drawText(Math.round(vals[i]) + "%", cx, bot - bh - 4 * dp, p);
            }
        }
        float y = bot - (float) (100 / max * (bot - top));
        p.setColor(0xAAFF8A3D);
        p.setStrokeWidth(1.5f * dp);
        p.setStyle(Paint.Style.STROKE);
        p.setPathEffect(new DashPathEffect(new float[]{8 * dp, 6 * dp}, 0));
        c.drawLine(0, y, w, y, p);
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.LEFT);
    }
}
