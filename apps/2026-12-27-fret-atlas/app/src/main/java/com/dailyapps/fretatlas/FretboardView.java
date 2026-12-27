package com.dailyapps.fretatlas;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

public class FretboardView extends View {
    public interface Tap {
        void onTap(int string, int fret);
    }

    private int[] tuning = {40, 45, 50, 55, 59, 64};
    private int frets = 12;
    private boolean[] mask = new boolean[12];
    private int root = -1;
    private boolean flats, degrees, lefty;
    private int[] sel;
    private Tap tap;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private float pad, top, cellW, nutX, rowH;

    public FretboardView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        p.setTypeface(Typeface.DEFAULT_BOLD);
    }

    public void config(int[] tuning, int frets, boolean[] mask, int root, boolean flats,
                       boolean degrees, boolean lefty, int[] sel) {
        this.tuning = tuning;
        this.frets = frets;
        this.mask = mask;
        this.root = root;
        this.flats = flats;
        this.degrees = degrees;
        this.lefty = lefty;
        this.sel = sel;
        invalidate();
    }

    public void setTap(Tap t) {
        tap = t;
    }

    private float xOf(float x) {
        return lefty ? getWidth() - x : x;
    }

    private float cx(int f) {
        return xOf(f == 0 ? nutX - cellW / 2 : nutX + (f - 0.5f) * cellW);
    }

    private float cy(int s) {
        return top + (tuning.length - 1 - s + 0.5f) * rowH;
    }

    private void calc() {
        int w = getWidth(), h = getHeight();
        pad = 6 * d;
        top = 22 * d;
        cellW = (w - 2 * pad) / (frets + 1);
        nutX = pad + cellW;
        rowH = (h - top - 4 * d) / tuning.length;
    }

    private void dot(Canvas c, float x, float y, float r, int color, String label, int textColor) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawCircle(x, y, r, p);
        p.setColor(textColor);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(10.5f * d);
        c.drawText(label, x, y - (p.ascent() + p.descent()) / 2, p);
    }

    @Override
    protected void onDraw(Canvas c) {
        calc();
        int w = getWidth();
        int n = tuning.length;
        float bt = top, bb = top + n * rowH;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF1A2029);
        float a1 = xOf(pad), a2 = xOf(nutX);
        c.drawRect(Math.min(a1, a2), bt, Math.max(a1, a2), bb, p);
        p.setColor(0xFF2B2219);
        a1 = xOf(nutX);
        a2 = xOf(w - pad);
        c.drawRect(Math.min(a1, a2), bt, Math.max(a1, a2), bb, p);

        // inlays and fret numbers
        int[] marks = {3, 5, 7, 9, 12, 15, 17};
        for (int f : marks) {
            if (f > frets) continue;
            float x = cx(f);
            p.setColor(0xFF4A3E30);
            if (f == 12) {
                c.drawCircle(x, bt + (bb - bt) * 0.3f, 4 * d, p);
                c.drawCircle(x, bt + (bb - bt) * 0.7f, 4 * d, p);
            } else {
                c.drawCircle(x, (bt + bb) / 2, 4 * d, p);
            }
            p.setColor(Theory.DIM);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(10 * d);
            c.drawText(String.valueOf(f), x, bt - 6 * d, p);
        }

        // frets and nut
        p.setStrokeWidth(1.5f * d);
        p.setColor(0xFF7B7F86);
        for (int f = 1; f <= frets; f++) {
            float x = xOf(nutX + f * cellW);
            c.drawLine(x, bt, x, bb, p);
        }
        p.setStrokeWidth(4 * d);
        p.setColor(0xFFE6E0D0);
        c.drawLine(xOf(nutX), bt, xOf(nutX), bb, p);

        // strings
        p.setColor(0xFFBFC5CE);
        for (int s = 0; s < n; s++) {
            float t = n > 1 ? (float) s / (n - 1) : 0;
            p.setStrokeWidth((3.2f - 2.2f * t) * d);
            float y = cy(s);
            c.drawLine(xOf(pad), y, xOf(w - pad), y, p);
        }

        float r = Math.min(cellW, rowH) * 0.42f;
        for (int s = 0; s < n; s++) {
            float y = cy(s);
            if (sel != null) {
                if (sel[s] < 0) {
                    p.setColor(Theory.DIM);
                    p.setTextAlign(Paint.Align.CENTER);
                    p.setTextSize(14 * d);
                    c.drawText("x", cx(0), y - (p.ascent() + p.descent()) / 2, p);
                }
                for (int f = 0; f <= frets; f++) {
                    if (sel[s] != f) continue;
                    int pc = (tuning[s] + f) % 12;
                    dot(c, cx(f), y, r, Theory.ACC, Theory.note(pc, flats), 0xFF1A1206);
                }
            } else {
                for (int f = 0; f <= frets; f++) {
                    int pc = (tuning[s] + f) % 12;
                    if (!mask[pc]) continue;
                    boolean isRoot = pc == root;
                    String label = degrees && root >= 0 ? Theory.DEG[(pc - root + 12) % 12] : Theory.note(pc, flats);
                    dot(c, cx(f), y, r, isRoot ? Theory.ACC : Theory.TEAL, label, 0xFF0B1210);
                }
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getAction();
        if (a == MotionEvent.ACTION_DOWN) return true;
        if (a == MotionEvent.ACTION_UP && tap != null) {
            calc();
            float x = lefty ? getWidth() - e.getX() : e.getX();
            int f;
            if (x < nutX) f = 0;
            else f = Math.min(frets, 1 + (int) ((x - nutX) / cellW));
            int n = tuning.length;
            int row = (int) ((e.getY() - top) / rowH);
            if (e.getY() < top) return true;
            row = Math.max(0, Math.min(n - 1, row));
            tap.onTap(n - 1 - row, f);
            return true;
        }
        return a != MotionEvent.ACTION_CANCEL;
    }
}
