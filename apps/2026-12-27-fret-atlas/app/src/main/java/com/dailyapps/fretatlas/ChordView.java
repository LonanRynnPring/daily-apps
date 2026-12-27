package com.dailyapps.fretatlas;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Draws one chord box diagram. */
public class ChordView extends View {
    private int[] tuning = {40, 45, 50, 55, 59, 64};
    private int[] fr = new int[6];
    private int rootPc = -1;
    private boolean flats;
    private boolean selected;
    private String title = "";
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;

    public ChordView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        p.setTypeface(Typeface.DEFAULT_BOLD);
    }

    public void set(int[] tuning, int[] fr, int rootPc, boolean flats, String title) {
        this.tuning = tuning;
        this.fr = fr;
        this.rootPc = rootPc;
        this.flats = flats;
        this.title = title;
        invalidate();
    }

    public void setSelectedState(boolean s) {
        selected = s;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        int n = tuning.length;
        p.setStyle(Paint.Style.FILL);
        p.setColor(Theory.PANEL);
        RectF rf = new RectF(0, 0, w, h);
        c.drawRoundRect(rf, 10 * d, 10 * d, p);
        if (selected) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.5f * d);
            p.setColor(Theory.ACC);
            c.drawRoundRect(new RectF(1.5f * d, 1.5f * d, w - 1.5f * d, h - 1.5f * d), 10 * d, 10 * d, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(Theory.TEXT);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(12 * d);
        c.drawText(title, w / 2f, 16 * d, p);

        float gl = 24 * d, gr = w - 12 * d, gt = 44 * d, gb = h - 20 * d;
        int rows = 4;
        float sx = (gr - gl) / Math.max(1, n - 1);
        float ry = (gb - gt) / rows;
        int minF = 99, maxF = 0;
        for (int f : fr) {
            if (f > 0) {
                minF = Math.min(minF, f);
                maxF = Math.max(maxF, f);
            }
        }
        int base = (maxF == 0 || maxF <= 4) ? 1 : minF;

        p.setColor(0xFF8B96A5);
        p.setStrokeWidth(1f * d);
        for (int i = 0; i <= rows; i++) {
            float y = gt + i * ry;
            if (i == 0 && base == 1) {
                p.setStrokeWidth(3.5f * d);
                p.setColor(Theory.TEXT);
            }
            c.drawLine(gl, y, gr, y, p);
            p.setStrokeWidth(1f * d);
            p.setColor(0xFF8B96A5);
        }
        for (int s = 0; s < n; s++) {
            float x = gl + s * sx;
            c.drawLine(x, gt, x, gb, p);
        }
        if (base > 1) {
            p.setColor(Theory.TEXT);
            p.setTextAlign(Paint.Align.RIGHT);
            p.setTextSize(10 * d);
            c.drawText(base + "fr", gl - 5 * d, gt + ry * 0.5f + 4 * d, p);
        }
        float r = Math.min(sx, ry) * 0.40f;
        for (int s = 0; s < n; s++) {
            float x = gl + s * sx;
            int f = fr[s];
            p.setTextAlign(Paint.Align.CENTER);
            if (f < 0) {
                p.setColor(Theory.DIM);
                p.setTextSize(13 * d);
                c.drawText("x", x, gt - 8 * d, p);
            } else if (f == 0) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.5f * d);
                p.setColor(Theory.TEXT);
                c.drawCircle(x, gt - 11 * d, 4 * d, p);
                p.setStyle(Paint.Style.FILL);
            } else {
                int row = f - base;
                if (row < 0 || row >= rows) continue;
                float y = gt + (row + 0.5f) * ry;
                int pc = (tuning[s] + f) % 12;
                p.setColor(pc == rootPc ? Theory.ACC : Theory.TEAL);
                c.drawCircle(x, y, r, p);
            }
            if (f >= 0) {
                p.setColor(Theory.DIM);
                p.setTextSize(9.5f * d);
                p.setTextAlign(Paint.Align.CENTER);
                c.drawText(Theory.note(tuning[s] + f, flats), x, h - 6 * d, p);
            }
        }
    }
}
