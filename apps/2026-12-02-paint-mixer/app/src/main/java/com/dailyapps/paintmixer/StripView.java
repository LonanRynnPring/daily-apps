package com.dailyapps.paintmixer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** A row of tappable swatches with optional captions. */
final class StripView extends View {
    interface OnPick {
        void onPick(int index, int color);
    }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float d;
    private int[] colors = new int[0];
    private String[] labels;
    private OnPick listener;
    private final int heightDp;

    StripView(Context c, int heightDp) {
        super(c);
        this.heightDp = heightDp;
        d = c.getResources().getDisplayMetrics().density;
        text.setTextSize(10 * d);
        text.setTextAlign(Paint.Align.CENTER);
    }

    void set(int[] colors, String[] labels) {
        this.colors = colors;
        this.labels = labels;
        invalidate();
    }

    void setOnPick(OnPick l) {
        listener = l;
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), (int) (heightDp * d));
    }

    @Override
    protected void onDraw(Canvas c) {
        int n = colors.length;
        if (n == 0) return;
        float gap = 4 * d;
        float sw = (getWidth() - gap * (n - 1)) / n;
        float h = getHeight();
        for (int i = 0; i < n; i++) {
            float x = i * (sw + gap);
            r.set(x, 0, x + sw, h);
            fill.setColor(colors[i]);
            c.drawRoundRect(r, 8 * d, 8 * d, fill);
            if (labels != null && i < labels.length && labels[i] != null) {
                text.setColor(ColorMath.isLight(colors[i]) ? 0xCC000000 : 0xDDFFFFFF);
                c.drawText(labels[i], x + sw / 2f, h - 8 * d, text);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int n = colors.length;
        if (n == 0) return false;
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            int i = (int) (e.getX() / getWidth() * n);
            if (i < 0) i = 0;
            if (i >= n) i = n - 1;
            performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            if (listener != null) listener.onPick(i, colors[i]);
            return true;
        }
        return true;
    }
}
