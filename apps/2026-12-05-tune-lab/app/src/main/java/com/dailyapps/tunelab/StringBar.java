package com.dailyapps.tunelab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Row of string buttons: tap to lock onto a string and hear its reference tone. */
public final class StringBar extends View {
    public interface Listener { void onStringTap(int index); }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private String[] labels = new String[0];
    private boolean[] tuned = new boolean[0];
    private int locked = -1;
    private int active = -1;
    private Listener listener;

    public StringBar(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
    }

    public void setListener(Listener l) { listener = l; }

    public void setStrings(String[] labels) {
        this.labels = labels;
        tuned = new boolean[labels.length];
        locked = -1;
        active = -1;
        invalidate();
    }

    public void setLabels(String[] labels) {
        if (labels.length == this.labels.length) { this.labels = labels; invalidate(); }
        else setStrings(labels);
    }

    public void setLocked(int i) { locked = i; invalidate(); }

    public int getLocked() { return locked; }

    public void setActive(int i) { if (i != active) { active = i; invalidate(); } }

    public void setTuned(int i, boolean t) {
        if (i >= 0 && i < tuned.length && tuned[i] != t) { tuned[i] = t; invalidate(); }
    }

    public boolean isTuned(int i) { return i >= 0 && i < tuned.length && tuned[i]; }

    public void clearTuned() {
        for (int i = 0; i < tuned.length; i++) tuned[i] = false;
        invalidate();
    }

    public int count() { return labels.length; }

    private float slot() { return labels.length == 0 ? 1 : getWidth() / (float) labels.length; }

    @Override
    protected void onDraw(Canvas c) {
        int n = labels.length;
        if (n == 0) return;
        float s = slot();
        float r = Math.min(getHeight() * 0.4f, s * 0.42f);
        float cy = getHeight() / 2f;
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < n; i++) {
            float cx = s * (i + 0.5f);
            p.setStyle(Paint.Style.FILL);
            int fill = tuned[i] ? 0xFF2E7D32 : (i == locked ? 0xFF0277BD : 0xFF1C2030);
            p.setColor(fill);
            c.drawCircle(cx, cy, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth((i == active ? 3 : 1.5f) * dp);
            p.setColor(i == active ? 0xFF4FC3F7 : (tuned[i] ? 0xFF66BB6A : 0xFF3A4152));
            c.drawCircle(cx, cy, r, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFECEFF4);
            p.setTextSize(Math.min(r * 0.62f, 16 * dp));
            p.setFakeBoldText(i == active);
            c.drawText(labels[i], cx, cy + p.getTextSize() * 0.35f, p);
            p.setFakeBoldText(false);
            if (tuned[i]) {
                p.setTextSize(11 * dp);
                p.setColor(0xFF66BB6A);
                c.drawText("✓", cx + r * 0.75f, cy - r * 0.6f, p);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (labels.length == 0) return false;
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            int i = (int) (e.getX() / slot());
            if (i >= 0 && i < labels.length && listener != null) listener.onStringTap(i);
            return true;
        }
        return true;
    }
}
