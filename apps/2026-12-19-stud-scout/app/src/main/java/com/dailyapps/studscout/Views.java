package com.dailyapps.studscout;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.util.List;
import java.util.Locale;

class Colors {
    static final int BG = 0xFF10151C, CARD = 0xFF1B2330, CARD2 = 0xFF263245;
    static final int ACCENT = 0xFFFFB300, TEXT = 0xFFE8EDF3, DIM = 0xFF8A97A8;
    static final int GOOD = 0xFF4CAF50, BAD = 0xFFEF5350, BLUE = 0xFF4FC3F7;
}

/** Scrolling trace of the signed deviation from baseline. */
class TraceView extends View {
    float[] vals = new float[Detector.HN];
    int count;
    float range = 25f, peak;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    TraceView(Context c) { super(c); }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float d = getResources().getDisplayMetrics().density;
        p.setStyle(Paint.Style.FILL);
        p.setColor(Colors.CARD);
        c.drawRoundRect(0, 0, w, h, 12 * d, 12 * d, p);
        float mid = h / 2f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1f * d);
        p.setColor(Colors.CARD2);
        c.drawLine(0, mid, w, mid, p);
        c.drawLine(0, mid - h * 0.25f, w, mid - h * 0.25f, p);
        c.drawLine(0, mid + h * 0.25f, w, mid + h * 0.25f, p);
        if (peak > 0) {
            float y = mid - Math.min(1f, peak / range) * (h / 2f - 4 * d);
            p.setColor(0x66FFB300);
            c.drawLine(0, y, w, y, p);
        }
        if (count < 2) return;
        path.reset();
        for (int i = 0; i < count; i++) {
            float x = w * (Detector.HN - count + i) / (float) (Detector.HN - 1);
            float v = Math.max(-1f, Math.min(1f, vals[i] / range));
            float y = mid - v * (h / 2f - 4 * d);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        p.setColor(Colors.ACCENT);
        p.setStrokeWidth(2.5f * d);
        p.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(path, p);
    }
}

/** Centre-zero bar gauge. */
class BarView extends View {
    float value, range = 25f;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    BarView(Context c) { super(c); }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float d = getResources().getDisplayMetrics().density;
        p.setStyle(Paint.Style.FILL);
        p.setColor(Colors.CARD);
        c.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
        float v = Math.max(-1f, Math.min(1f, value / range));
        float mid = w / 2f;
        float x = mid + v * (w / 2f - h / 2f);
        float a = Math.abs(v);
        p.setColor(a < 0.25f ? Colors.GOOD : (a < 0.6f ? Colors.ACCENT : Colors.BAD));
        float l = Math.min(mid, x), r = Math.max(mid, x);
        c.drawRoundRect(l - h / 2f + 2 * d, 3 * d, r + h / 2f - 2 * d, h - 3 * d, h / 2, h / 2, p);
        p.setColor(Colors.TEXT);
        p.setStrokeWidth(2 * d);
        c.drawLine(mid, 0, mid, h, p);
    }
}

/** Plot of magnetic deviation along the wall with detected peaks and a ruler. */
class ScanView extends View {
    float[] dev;
    List<float[]> peaks;
    float lenCm = 100f;
    boolean inches;
    boolean recording;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    ScanView(Context c) { super(c); }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float d = getResources().getDisplayMetrics().density;
        p.setStyle(Paint.Style.FILL);
        p.setColor(Colors.CARD);
        c.drawRoundRect(0, 0, w, h, 12 * d, 12 * d, p);
        float left = 12 * d, right = w - 12 * d, top = 26 * d, bottom = h - 26 * d;
        float pw = right - left, ph = bottom - top;
        // ruler
        float unit = inches ? 2.54f : 1f;
        float totalU = lenCm / unit;
        float[] steps = {1, 2, 5, 10, 20, 50, 100, 200};
        float step = steps[steps.length - 1];
        for (float s : steps) {
            if (s / totalU * pw >= 38 * d) { step = s; break; }
        }
        p.setStrokeWidth(1f * d);
        p.setTextSize(11 * d);
        p.setTextAlign(Paint.Align.CENTER);
        for (float u = 0; u <= totalU + 0.001f; u += step) {
            float x = left + u / totalU * pw;
            p.setStyle(Paint.Style.STROKE);
            p.setColor(Colors.CARD2);
            c.drawLine(x, top, x, bottom, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Colors.DIM);
            c.drawText(String.format(Locale.US, "%.0f", u), x, h - 8 * d, p);
        }
        p.setTextAlign(Paint.Align.RIGHT);
        c.drawText(inches ? "in" : "cm", w - 4 * d, h - 8 * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(Colors.DIM);
        c.drawLine(left, bottom, right, bottom, p);
        if (dev == null || dev.length < 2) return;
        float max = 2f;
        for (float v : dev) if (v > max) max = v;
        path.reset();
        int n = dev.length;
        for (int i = 0; i < n; i++) {
            float x = left + pw * i / (n - 1);
            float y = bottom - dev[i] / max * ph;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        Path fill = new Path(path);
        fill.lineTo(right, bottom);
        fill.lineTo(left, bottom);
        fill.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x44FFB300);
        c.drawPath(fill, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * d);
        p.setColor(Colors.ACCENT);
        c.drawPath(path, p);
        if (peaks != null) {
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(12 * d);
            for (float[] pk : peaks) {
                float x = left + pw * pk[0];
                float y = bottom - pk[1] / max * ph;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.5f * d);
                p.setColor(Colors.BLUE);
                c.drawLine(x, y, x, bottom, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(x, y, 4 * d, p);
                p.setColor(Colors.TEXT);
                c.drawText(String.format(Locale.US, "%.1f", pk[0] * totalU), x, Math.max(14 * d, y - 8 * d), p);
            }
        }
        if (recording) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(Colors.BAD);
            c.drawCircle(w - 18 * d, 14 * d, 5 * d, p);
        }
    }
}
