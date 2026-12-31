package com.dailyapps.resolutions;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Simple column chart with an optional target line and a highlighted current column. */
public class BarsView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final float d;
    public float[] vals = new float[0];
    public String[] labels = new String[0];
    public float target = 0;
    public int color = 0xFF4DD0C4;
    public int current = -1;

    public BarsView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        int n = vals.length;
        if (n == 0) return;
        float w = getWidth(), h = getHeight();
        float left = 6 * d, right = w - 6 * d, top = 18 * d, bottom = h - 20 * d;
        float mx = Math.max(1f, target);
        for (float v : vals) mx = Math.max(mx, v);
        float bw = (right - left) / n;
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < n; i++) {
            float bh = vals[i] / mx * (bottom - top);
            rf.set(left + i * bw + 3 * d, bottom - bh, left + (i + 1) * bw - 3 * d, bottom);
            boolean met = target > 0 ? vals[i] >= target : vals[i] > 0;
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            p.setAlpha(met ? 255 : 110);
            if (bh < 1.5f * d) rf.top = bottom - 1.5f * d;
            c.drawRoundRect(rf, 3 * d, 3 * d, p);
            p.setAlpha(255);
            p.setTextSize(9 * d);
            p.setColor(i == current ? 0xFFFFFFFF : 0xFF8A97A8);
            c.drawText(i < labels.length ? labels[i] : "", left + (i + 0.5f) * bw, bottom + 13 * d, p);
            if (vals[i] > 0) {
                p.setColor(0xFFCFD8E3);
                p.setTextSize(10 * d);
                c.drawText(String.valueOf((int) vals[i]), left + (i + 0.5f) * bw, rf.top - 3 * d, p);
            }
        }
        if (target > 0) {
            float y = bottom - target / mx * (bottom - top);
            p.setColor(0xFFFFFFFF);
            p.setAlpha(150);
            p.setStrokeWidth(1.5f * d);
            for (float x = left; x < right; x += 10 * d) {
                c.drawLine(x, y, Math.min(right, x + 5 * d), y, p);
            }
            p.setAlpha(255);
        }
    }
}
