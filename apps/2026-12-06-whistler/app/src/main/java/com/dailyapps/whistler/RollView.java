package com.dailyapps.whistler;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Piano roll of the transcription over the raw pitch trace. Drag to pan, tap a note to select. */
public final class RollView extends View {
    public interface OnSelect { void onSelect(int idx); }

    private List<Note> notes = new ArrayList<>();
    private float[] trace;
    private int traceN;
    private double t0;
    private double offset;
    private final boolean[] inScale = new boolean[12];
    private int tonic = -1;
    private int sel = -1;
    private double playSec = -1;
    private float scroll;
    private float pxPerSec;
    private boolean fitted;
    private OnSelect listener;
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private float downX, downY, lastX;
    private boolean dragging;

    public RollView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        t.setTextSize(11 * d);
    }

    public void setOnSelect(OnSelect l) { listener = l; }

    public void setData(List<Note> n, float[] tr, int trN, double trace0, double off) {
        notes = n;
        trace = tr;
        traceN = trN;
        t0 = trace0;
        offset = off;
        fitted = false;
        scroll = 0;
        invalidate();
    }

    public void setKey(int root, int scaleIdx) {
        for (int i = 0; i < 12; i++) inScale[i] = false;
        tonic = root;
        if (root >= 0) for (int iv : KeyFinder.SCALES[scaleIdx]) inScale[(root + iv) % 12] = true;
        invalidate();
    }

    public void setSelected(int i) { sel = i; invalidate(); }

    public void setPlay(double sec) { playSec = sec; invalidate(); }

    private float labelW() { return 34 * d; }

    private double total() {
        double e = 0;
        for (Note n : notes) e = Math.max(e, n.start + n.dur);
        return e;
    }

    private void fit() {
        double tot = Math.max(total(), 3.0);
        float avail = getWidth() - labelW();
        pxPerSec = (float) Math.max(45 * d, Math.min(150 * d, avail / tot));
        fitted = true;
    }

    private float maxScroll() {
        float vis = (getWidth() - labelW()) / pxPerSec;
        return (float) Math.max(0, total() - vis + 0.6);
    }

    private int lo, hi;

    private void range() {
        if (notes.isEmpty()) { lo = 66; hi = 84; return; }
        int mn = 200, mx = 0;
        for (Note n : notes) { mn = Math.min(mn, n.midi); mx = Math.max(mx, n.midi); }
        lo = mn - 2;
        hi = mx + 2;
        while (hi - lo < 13) { lo--; hi++; }
    }

    @Override
    protected void onDraw(Canvas cv) {
        int w = getWidth();
        int h = getHeight();
        if (!fitted) fit();
        range();
        float axis = 18 * d;
        float plotH = h - axis;
        int rows = hi - lo + 1;
        float rowH = plotH / rows;
        float lw = labelW();
        if (playSec >= 0) {
            float px = lw + (float) (playSec - scroll) * pxPerSec;
            if (px > w - 40 * d || px < lw) scroll = (float) Math.max(0, playSec - (w - lw) * 0.25f / pxPerSec);
        }
        if (scroll > maxScroll()) scroll = maxScroll();
        if (scroll < 0) scroll = 0;
        cv.save();
        cv.clipRect(lw, 0, w, h);
        for (int m = lo; m <= hi; m++) {
            int pc = Music.pc(m);
            float top = plotH - (m - lo + 1) * rowH;
            boolean in = tonic < 0 || inScale[pc];
            p.setColor(m % 2 == 0 ? 0xFF16212D : 0xFF131D28);
            if (in && tonic >= 0) p.setColor(m % 2 == 0 ? 0xFF1C2D3C : 0xFF1A2A38);
            if (tonic >= 0 && pc == tonic) p.setColor(0xFF3A3220);
            cv.drawRect(lw, top, w, top + rowH, p);
        }
        double secStart = scroll;
        double secEnd = scroll + (w - lw) / pxPerSec;
        p.setColor(0x22FFFFFF);
        p.setStrokeWidth(1f);
        t.setColor(0xFF607488);
        for (int s = (int) Math.ceil(secStart); s <= secEnd; s++) {
            float x = lw + (float) (s - scroll) * pxPerSec;
            cv.drawLine(x, 0, x, plotH, p);
            cv.drawText(s + "s", x + 3 * d, h - 4 * d, t);
        }
        if (trace != null && traceN > 1) {
            p.setColor(0x66FFFFFF);
            p.setStrokeWidth(1.5f * d);
            float hop = WhistleIn.HOP_SEC;
            float px = 0, py = 0;
            boolean prev = false;
            int i0 = Math.max(0, (int) ((secStart + t0) / hop) - 2);
            int i1 = Math.min(traceN, (int) ((secEnd + t0) / hop) + 2);
            for (int i = i0; i < i1; i++) {
                float f = trace[i];
                if (f <= 0) { prev = false; continue; }
                double m = Music.midiOf(f) - offset;
                float x = lw + (float) (i * hop - t0 - scroll) * pxPerSec;
                float y = plotH - (float) (m - lo + 0.5) * rowH;
                if (prev) cv.drawLine(px, py, x, y, p);
                px = x;
                py = y;
                prev = true;
            }
        }
        for (int i = 0; i < notes.size(); i++) {
            Note n = notes.get(i);
            float x0 = lw + (float) (n.start - scroll) * pxPerSec;
            float x1 = x0 + (float) n.dur * pxPerSec;
            if (x1 < lw || x0 > w) continue;
            float cy = plotH - (n.midi - lo + 0.5f) * rowH;
            rf.set(x0, cy - rowH * 0.38f, Math.max(x1, x0 + 4 * d), cy + rowH * 0.38f);
            int pc = Music.pc(n.midi);
            int col = 0xFF3DDBD9;
            if (tonic >= 0) col = pc == tonic ? 0xFFFFB454 : (inScale[pc] ? 0xFF3DDBD9 : 0xFFFF5C6C);
            p.setColor(col);
            p.setStyle(Paint.Style.FILL);
            cv.drawRoundRect(rf, 4 * d, 4 * d, p);
            if (i == sel) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.5f * d);
                p.setColor(0xFFFFFFFF);
                cv.drawRoundRect(rf, 4 * d, 4 * d, p);
                p.setStyle(Paint.Style.FILL);
            }
            if (rf.width() > 26 * d) {
                t.setColor(0xFF0B1118);
                String lab = tonic >= 0 ? Music.degree(pc - tonic) : Music.pcName(pc);
                cv.drawText(lab, rf.left + 4 * d, rf.centerY() + 4 * d, t);
            }
        }
        if (playSec >= 0) {
            float px = lw + (float) (playSec - scroll) * pxPerSec;
            p.setColor(0xFFFFFFFF);
            p.setStrokeWidth(2 * d);
            cv.drawLine(px, 0, px, plotH, p);
        }
        cv.restore();
        p.setColor(0xFF0F1720);
        cv.drawRect(0, 0, lw, h, p);
        for (int m = lo; m <= hi; m++) {
            int pc = Music.pc(m);
            if (tonic >= 0 && !inScale[pc]) continue;
            float cy = plotH - (m - lo + 0.5f) * rowH;
            t.setColor(tonic >= 0 && pc == tonic ? 0xFFFFB454 : 0xFF8DA0B3);
            cv.drawText(Music.name(m), 3 * d, cy + 4 * d, t);
        }
        if (notes.isEmpty()) {
            t.setColor(0xFF8DA0B3);
            cv.drawText("No notes", lw + 12 * d, h / 2f, t);
        }
    }

    private int hit(float x, float y) {
        if (notes.isEmpty()) return -1;
        range();
        float plotH = getHeight() - 18 * d;
        float rowH = plotH / (hi - lo + 1);
        double tt = (x - labelW()) / pxPerSec + scroll;
        int best = -1;
        float bestDy = 1e9f;
        for (int i = 0; i < notes.size(); i++) {
            Note n = notes.get(i);
            double slop = 8 * d / pxPerSec;
            if (tt < n.start - slop || tt > n.start + n.dur + slop) continue;
            float cy = plotH - (n.midi - lo + 0.5f) * rowH;
            float dy = Math.abs(y - cy);
            if (dy < rowH * 0.9f + 8 * d && dy < bestDy) { bestDy = dy; best = i; }
        }
        return best;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = e.getX();
                downY = e.getY();
                dragging = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.abs(e.getX() - downX) > 8 * d) dragging = true;
                if (dragging) {
                    scroll -= (e.getX() - lastX) / pxPerSec;
                    if (scroll < 0) scroll = 0;
                    if (scroll > maxScroll()) scroll = maxScroll();
                    invalidate();
                }
                lastX = e.getX();
                return true;
            case MotionEvent.ACTION_UP:
                if (!dragging) {
                    int i = hit(e.getX(), e.getY());
                    sel = i;
                    invalidate();
                    if (listener != null) listener.onSelect(i);
                }
                return true;
            default:
                return true;
        }
    }
}
