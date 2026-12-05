package com.dailyapps.tunelab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

import java.util.Arrays;

/** Scrolling pitch trace over a piano-roll, coloured by intonation. */
public final class TraceView extends View {
    private static final int CAP = 900;
    private static final float WINDOW_MS = 10000f;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final long[] times = new long[CAP];
    private final float[] pitch = new float[CAP];
    private final float[] dev = new float[CAP];
    private int head = 0;
    private int size = 0;
    private float center = 60;
    private float centerTarget = 60;
    private float tol = 3;
    private int droneMidi = -1;
    private int droneMidi2 = -1;
    private Settings settings;
    private final float[] tmp = new float[CAP];

    public TraceView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
    }

    public void setSettings(Settings s) { settings = s; }

    public void setTolerance(float t) { tol = t; }

    public void setDrone(int m, int m2) { droneMidi = m; droneMidi2 = m2; }

    public void clear() { size = 0; head = 0; }

    public void add(long t, float midi, float cents) {
        times[head] = t;
        pitch[head] = midi;
        dev[head] = cents;
        head = (head + 1) % CAP;
        if (size < CAP) size++;
        // recentre on the median of recent voiced points
        int k = 0;
        long now = t;
        for (int i = 0; i < size && k < 60; i++) {
            int idx = (head - 1 - i + CAP * 2) % CAP;
            if (now - times[idx] > 4000) break;
            if (!Float.isNaN(pitch[idx])) tmp[k++] = pitch[idx];
        }
        if (k >= 3) {
            Arrays.sort(tmp, 0, k);
            float med = tmp[k / 2];
            if (Math.abs(med - centerTarget) > 3.5f) centerTarget = Math.round(med);
        } else if (droneMidi >= 0 && k == 0 && size > 0) {
            // keep current
        }
    }

    private int colorFor(float c) {
        float a = Math.abs(c);
        if (a <= tol * 2 + 3) return 0xFF66BB6A;
        if (a <= 20) return 0xFFFFCA28;
        return 0xFFEF5350;
    }

    private static boolean isBlack(int pc) {
        return pc == 1 || pc == 3 || pc == 6 || pc == 8 || pc == 10;
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        center += (centerTarget - center) * 0.08f;
        float range = 7f;
        float lo = center - range, hi = center + range;
        float laneH = h / (hi - lo);
        float labelW = 40 * dp;
        p.setStyle(Paint.Style.FILL);
        c.drawColor(0xFF161925);
        for (int m = (int) Math.floor(lo) - 1; m <= (int) Math.ceil(hi) + 1; m++) {
            float y = h - (m - lo) * laneH;
            int pc = Music.mod12(m);
            p.setColor(isBlack(pc) ? 0xFF12141C : 0xFF1B1F2C);
            c.drawRect(0, y - laneH / 2, w, y + laneH / 2, p);
            p.setColor(pc == 0 ? 0xFF3A4152 : 0xFF242938);
            p.setStrokeWidth(1);
            c.drawLine(labelW, y, w, y, p);
            if (settings != null && m >= 0) {
                p.setColor(pc == 0 ? 0xFFECEFF4 : 0xFF8A93A6);
                p.setTextSize(Math.min(12 * dp, laneH * 0.7f));
                p.setTextAlign(Paint.Align.LEFT);
                c.drawText(Music.nameOct(m, settings), 6 * dp, y + 4 * dp, p);
            }
        }
        if (droneMidi >= 0) drawDrone(c, droneMidi, lo, laneH, h, w, labelW);
        if (droneMidi2 >= 0) drawDrone(c, droneMidi2, lo, laneH, h, w, labelW);

        long now = SystemClock.uptimeMillis();
        p.setStrokeWidth(3.5f * dp);
        p.setStrokeCap(Paint.Cap.ROUND);
        float px = 0, py = 0;
        boolean have = false;
        for (int i = size - 1; i >= 0; i--) {
            int idx = (head - 1 - i + CAP * 2) % CAP;
            float age = now - times[idx];
            if (age > WINDOW_MS) continue;
            float x = labelW + (w - labelW) * (1 - age / WINDOW_MS);
            if (Float.isNaN(pitch[idx])) { have = false; continue; }
            float y = h - (pitch[idx] - lo) * laneH;
            p.setColor(colorFor(dev[idx]));
            if (have && Math.abs(y - py) < laneH * 2.5f) c.drawLine(px, py, x, y, p);
            else c.drawCircle(x, y, 1.8f * dp, p);
            px = x;
            py = y;
            have = true;
        }
        p.setStrokeCap(Paint.Cap.BUTT);
        postInvalidateOnAnimation();
    }

    private void drawDrone(Canvas c, int m, float lo, float laneH, int h, int w, float labelW) {
        // draw at every octave of the drone pitch class that is on screen
        for (int k = -3; k <= 3; k++) {
            int mm = m + 12 * k;
            float y = h - (mm - lo) * laneH;
            if (y < -laneH || y > h + laneH) continue;
            p.setColor(k == 0 ? 0x554FC3F7 : 0x284FC3F7);
            c.drawRect(labelW, y - laneH * 0.18f, w, y + laneH * 0.18f, p);
        }
    }
}
