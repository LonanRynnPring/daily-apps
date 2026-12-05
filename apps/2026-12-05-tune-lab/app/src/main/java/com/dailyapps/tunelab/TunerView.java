package com.dailyapps.tunelab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** Big note readout, needle gauge and a twin-band strobe. */
public final class TunerView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final float dp;

    private boolean signal;
    private String note = "–";
    private String octave = "";
    private String line1 = "";
    private String line2 = "";
    private String message = "Play a note";
    private float targetCents;
    private float needle;
    private float strobeCents;
    private float tol = 3;
    private float holdProgress;
    private double phase;
    private long lastFrame;
    private float smoothK = 0.25f;

    public TunerView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
    }

    public void setSmoothing(int s) { smoothK = s == 0 ? 0.45f : (s == 2 ? 0.1f : 0.22f); }

    public void setTolerance(float t) { tol = t; }

    public void setReading(String note, String octave, float cents, String l1, String l2, float hold) {
        signal = true;
        this.note = note;
        this.octave = octave;
        targetCents = cents;
        line1 = l1;
        line2 = l2;
        holdProgress = hold;
    }

    public void setNoSignal(String msg) {
        signal = false;
        message = msg;
        holdProgress = 0;
    }

    private int stateColor(float c) {
        float a = Math.abs(c);
        if (a <= tol) return 0xFF66BB6A;
        if (a <= 15) return 0xFFFFCA28;
        return 0xFFEF5350;
    }

    @Override
    protected void onDraw(Canvas cv) {
        long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        float tgt = signal ? Math.max(-55, Math.min(55, targetCents)) : 0;
        needle += (tgt - needle) * Math.min(1, smoothK * dt * 60);
        float sc = signal ? Math.max(-60, Math.min(60, targetCents)) : 0;
        strobeCents += (sc - strobeCents) * Math.min(1, 0.3f * dt * 60);
        if (signal) phase += strobeCents * dt * 0.08;

        int w = getWidth(), h = getHeight();
        float cx = w / 2f;
        int col = signal ? stateColor(targetCents) : 0xFF5C6475;

        // note name
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(col);
        float noteSize = Math.min(h * 0.2f, w * 0.3f);
        p.setTextSize(noteSize);
        p.setFakeBoldText(true);
        float ny = h * 0.25f;
        String n = signal ? note : "–";
        cv.drawText(n, cx, ny, p);
        float nw = p.measureText(n);
        p.setFakeBoldText(false);
        if (signal && octave.length() > 0) {
            p.setTextSize(noteSize * 0.36f);
            p.setTextAlign(Paint.Align.LEFT);
            cv.drawText(octave, cx + nw / 2 + 4 * dp, ny, p);
            p.setTextAlign(Paint.Align.CENTER);
        }

        // in-tune hold ring under the note
        if (signal && holdProgress > 0) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * dp);
            p.setColor(0x5566BB6A);
            float bw = w * 0.3f;
            cv.drawLine(cx - bw / 2, ny + 10 * dp, cx + bw / 2, ny + 10 * dp, p);
            p.setColor(0xFF66BB6A);
            cv.drawLine(cx - bw / 2, ny + 10 * dp, cx - bw / 2 + bw * Math.min(1, holdProgress), ny + 10 * dp, p);
            p.setStyle(Paint.Style.FILL);
        }

        // lines
        p.setTextSize(15 * dp);
        p.setColor(0xFFECEFF4);
        if (signal) {
            cv.drawText(line1, cx, h * 0.25f + 34 * dp, p);
            p.setColor(0xFF8A93A6);
            p.setTextSize(13 * dp);
            cv.drawText(line2, cx, h * 0.25f + 54 * dp, p);
        } else {
            p.setColor(0xFF8A93A6);
            cv.drawText(message, cx, h * 0.25f + 40 * dp, p);
        }

        // gauge
        float gy = h * 0.79f;
        float r = Math.min(w * 0.44f, h * 0.36f);
        rf.set(cx - r, gy - r, cx + r, gy + r);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(10 * dp);
        p.setColor(0xFF262B3A);
        cv.drawArc(rf, -150, 120, false, p);
        float tolDeg = Math.min(60, tol / 50f * 60f);
        p.setColor(0x9966BB6A);
        cv.drawArc(rf, -90 - tolDeg, tolDeg * 2, false, p);
        p.setStrokeWidth(1.5f * dp);
        p.setStyle(Paint.Style.FILL);
        for (int c = -50; c <= 50; c += 5) {
            double a = Math.toRadians(c / 50.0 * 60.0);
            float len = c % 25 == 0 ? 18 * dp : (c % 10 == 0 ? 12 * dp : 7 * dp);
            float r1 = r - 8 * dp, r2 = r - 8 * dp - len;
            float sx = (float) Math.sin(a), sy = (float) -Math.cos(a);
            p.setColor(c == 0 ? 0xFFECEFF4 : 0xFF5C6475);
            p.setStrokeWidth((c == 0 ? 3 : 1.5f) * dp);
            cv.drawLine(cx + sx * r1, gy + sy * r1, cx + sx * r2, gy + sy * r2, p);
            if (c % 25 == 0) {
                p.setTextSize(11 * dp);
                p.setColor(0xFF8A93A6);
                float r3 = r2 - 12 * dp;
                cv.drawText(c == 0 ? "0" : Music.signed(c), cx + sx * r3, gy + sy * r3 + 4 * dp, p);
            }
        }
        double na = Math.toRadians(needle / 50.0 * 60.0);
        float nx = (float) Math.sin(na), nyy = (float) -Math.cos(na);
        p.setColor(col);
        p.setStrokeWidth(4 * dp);
        p.setStrokeCap(Paint.Cap.ROUND);
        cv.drawLine(cx, gy, cx + nx * (r - 4 * dp), gy + nyy * (r - 4 * dp), p);
        p.setStrokeCap(Paint.Cap.BUTT);
        cv.drawCircle(cx, gy, 8 * dp, p);
        if (signal) {
            p.setTextSize(22 * dp);
            p.setFakeBoldText(true);
            cv.drawText(Music.signed1(targetCents) + "¢", cx, gy - r * 0.32f, p);
            p.setFakeBoldText(false);
        }

        // strobe bands
        float top = gy + 22 * dp, bh = Math.max(10 * dp, (h - top - 10 * dp) / 2f - 3 * dp);
        if (bh > 6 * dp) {
            float left = 16 * dp, right = w - 16 * dp;
            for (int band = 0; band < 2; band++) {
                float y0 = top + band * (bh + 6 * dp);
                cv.save();
                cv.clipRect(left, y0, right, y0 + bh);
                p.setColor(0xFF1C2030);
                cv.drawRect(left, y0, right, y0 + bh, p);
                float period = (band == 0 ? 36 : 18) * dp;
                double ph = phase * (band == 0 ? 1 : 2);
                float off = (float) ((ph - Math.floor(ph)) * period);
                int sCol = signal ? (Math.abs(strobeCents) <= tol ? 0xFF66BB6A : 0xFF4FC3F7) : 0xFF2E3446;
                p.setColor(sCol);
                for (float x = left - period + off; x < right; x += period) {
                    cv.drawRect(x, y0, x + period / 2, y0 + bh, p);
                }
                cv.restore();
            }
        }
        postInvalidateOnAnimation();
    }
}
