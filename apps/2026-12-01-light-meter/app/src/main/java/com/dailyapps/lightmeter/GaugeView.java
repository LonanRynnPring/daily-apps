package com.dailyapps.lightmeter;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Analogue-style EV needle gauge with an animated needle. */
final class GaugeView extends View {
    static final float MIN = -4f, MAX = 20f;
    static final float START = 150f, SWEEP = 240f;

    private float target = Float.NaN;
    private float shown = Float.NaN;
    private boolean held;
    private String sub = "";

    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint needle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    GaugeView(Context c) {
        super(c);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeCap(Paint.Cap.BUTT);
        tick.setColor(0xFFBDBDBD);
        tick.setStrokeWidth(Ui.dp(c, 1.5f));
        label.setColor(Ui.DIM);
        label.setTextAlign(Paint.Align.CENTER);
        label.setTextSize(Ui.dp(c, 11));
        needle.setColor(Ui.RED);
        needle.setStrokeWidth(Ui.dp(c, 3));
        needle.setStrokeCap(Paint.Cap.ROUND);
        big.setTextAlign(Paint.Align.CENTER);
        big.setTypeface(Typeface.DEFAULT_BOLD);
    }

    void setEv(double ev) {
        target = (float) ev;
        if (Float.isNaN(shown) || Float.isNaN(target)) shown = target;
        invalidate();
    }

    void setHeld(boolean h) { held = h; invalidate(); }

    void setSub(String s) { sub = s; invalidate(); }

    private static int lerpColor(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = (int) (ar + (br - ar) * t), g = (int) (ag + (bg - ag) * t), bl = (int) (ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private float angleFor(float ev) {
        float v = Math.max(MIN, Math.min(MAX, ev));
        return START + (v - MIN) / (MAX - MIN) * SWEEP;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        float cx = w / 2f;
        float cy = h * 0.58f;
        float r = Math.min(w / 2f, h * 0.58f) * 0.86f;
        float stroke = r * 0.09f;
        arc.setStrokeWidth(stroke);
        oval.set(cx - r, cy - r, cx + r, cy + r);

        int steps = 96;
        float segSweep = SWEEP / steps;
        for (int i = 0; i < steps; i++) {
            float t = i / (float) (steps - 1);
            int col = t < 0.5f ? lerpColor(0xFF283593, 0xFF00897B, t * 2f)
                               : lerpColor(0xFF00897B, 0xFFFFB300, (t - 0.5f) * 2f);
            arc.setColor(col);
            canvas.drawArc(oval, START + i * segSweep, segSweep + 0.6f, false, arc);
        }

        for (int e = (int) MIN; e <= (int) MAX; e++) {
            double a = Math.toRadians(angleFor(e));
            boolean major = e % 2 == 0;
            float r1 = r - stroke * 0.5f - (major ? r * 0.10f : r * 0.05f);
            float r2 = r - stroke * 0.5f;
            canvas.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1,
                    cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2, tick);
            if (major) {
                float rl = r - stroke * 0.5f - r * 0.20f;
                canvas.drawText(String.valueOf(e), cx + (float) Math.cos(a) * rl,
                        cy + (float) Math.sin(a) * rl + label.getTextSize() * 0.35f, label);
            }
        }

        if (!Float.isNaN(target)) {
            shown += (target - shown) * 0.18f;
            if (Math.abs(target - shown) > 0.004f) postInvalidateOnAnimation();
            else shown = target;
            double a = Math.toRadians(angleFor(shown));
            float rn = r - stroke;
            canvas.drawLine(cx, cy, cx + (float) Math.cos(a) * rn, cy + (float) Math.sin(a) * rn, needle);
        }
        needle.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx, cy, r * 0.06f, needle);

        big.setColor(Ui.TEXT);
        big.setTextSize(r * 0.32f);
        String main = Float.isNaN(target) ? "--" : Exposure.fmt1(target);
        canvas.drawText(main, cx, cy + r * 0.42f, big);
        big.setTextSize(r * 0.11f);
        big.setColor(held ? Ui.RED : Ui.DIM);
        canvas.drawText(held ? "HOLD · EV₁₀₀" : "EV₁₀₀", cx, cy + r * 0.60f, big);
        if (sub != null && sub.length() > 0) {
            big.setColor(Ui.DIM);
            canvas.drawText(sub, cx, cy + r * 0.76f, big);
        }
    }
}
