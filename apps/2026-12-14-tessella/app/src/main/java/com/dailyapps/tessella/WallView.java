package com.dailyapps.tessella;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/** The finished pattern filling the screen: drag to pan, pinch to zoom. */
class WallView extends View {
    final Renderer.Options options = new Renderer.Options();
    private final Design design;
    private final ScaleGestureDetector pinch;
    private final float dp;
    private float panX, panY, tile;
    private float lastX, lastY;
    private int lastId = -1;
    private boolean breathing;
    private long start;

    WallView(Context context, Design design) {
        super(context);
        this.design = design;
        dp = context.getResources().getDisplayMetrics().density;
        tile = 76 * dp;
        pinch = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                float next = Math.max(30 * dp, Math.min(280 * dp, tile * d.getScaleFactor()));
                float f = next / tile;
                float fx = d.getFocusX() - getWidth() / 2f, fy = d.getFocusY() - getHeight() / 2f;
                panX = fx - (fx - panX) * f;
                panY = fy - (fy - panY) * f;
                tile = next;
                invalidate();
                return true;
            }
        });
    }

    void setBreathing(boolean on) {
        breathing = on;
        start = SystemClock.uptimeMillis();
        options.amplitude = 1f;
        invalidate();
    }

    boolean isBreathing() {
        return breathing;
    }

    float panXFraction() {
        return getWidth() == 0 ? 0 : panX / getWidth();
    }

    float panYFraction() {
        return getWidth() == 0 ? 0 : panY / getWidth();
    }

    float tileFraction() {
        return getWidth() == 0 ? 0.2f : tile / getWidth();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(Renderer.PALETTES[design.palette][3]);
        if (breathing) {
            double t = (SystemClock.uptimeMillis() - start) / 1000.0;
            options.amplitude = (float) (0.5 + 0.5 * Math.cos(t * Math.PI / 3));
        }
        Renderer.draw(canvas, design, getWidth() / 2f + panX, getHeight() / 2f + panY, tile,
                getWidth(), getHeight(), options);
        if (breathing) postInvalidateDelayed(33);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        pinch.onTouchEvent(e);
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            lastId = e.getPointerId(0);
            lastX = e.getX();
            lastY = e.getY();
        } else if (action == MotionEvent.ACTION_MOVE) {
            int i = e.findPointerIndex(lastId);
            if (i >= 0) {
                if (!pinch.isInProgress()) {
                    panX += e.getX(i) - lastX;
                    panY += e.getY(i) - lastY;
                    float limit = tile * 12;
                    panX = Math.max(-limit, Math.min(limit, panX));
                    panY = Math.max(-limit, Math.min(limit, panY));
                    invalidate();
                }
                lastX = e.getX(i);
                lastY = e.getY(i);
            }
        } else if (action == MotionEvent.ACTION_POINTER_UP) {
            if (e.getPointerId(e.getActionIndex()) == lastId) {
                int other = e.getActionIndex() == 0 ? 1 : 0;
                lastId = e.getPointerId(other);
                lastX = e.getX(other);
                lastY = e.getY(other);
            }
        }
        return true;
    }
}
