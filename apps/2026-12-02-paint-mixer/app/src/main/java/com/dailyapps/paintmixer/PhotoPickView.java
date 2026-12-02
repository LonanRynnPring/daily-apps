package com.dailyapps.paintmixer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Shows a photo; touch and drag to sample an averaged colour, with a magnifying loupe. */
final class PhotoPickView extends View {
    interface OnSample {
        void onSample(int color, boolean finished);
    }

    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF dst = new RectF();
    private final Rect src = new Rect();
    private final RectF tmp = new RectF();
    private final Path clip = new Path();
    private final float d;
    private Bitmap bmp;
    private float px = -1, py = -1;
    private boolean touching;
    private int sampled = 0;
    private OnSample listener;

    PhotoPickView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(3 * d);
    }

    void setBitmap(Bitmap b) {
        bmp = b;
        px = py = -1;
        requestLayout();
        invalidate();
    }

    boolean hasBitmap() {
        return bmp != null;
    }

    void setOnSample(OnSample l) {
        listener = l;
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        int height = (int) (300 * d);
        if (bmp != null && bmp.getWidth() > 0) {
            height = (int) Math.min(420 * d, width * (float) bmp.getHeight() / bmp.getWidth());
            height = Math.max(height, (int) (160 * d));
        }
        setMeasuredDimension(width, height);
    }

    private void computeDst() {
        float vw = getWidth(), vh = getHeight();
        float s = Math.min(vw / bmp.getWidth(), vh / bmp.getHeight());
        float bw = bmp.getWidth() * s, bh = bmp.getHeight() * s;
        dst.set((vw - bw) / 2f, (vh - bh) / 2f, (vw + bw) / 2f, (vh + bh) / 2f);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (bmp == null) return;
        computeDst();
        c.drawBitmap(bmp, null, dst, bmpPaint);
        if (px < 0) return;
        // crosshair ring
        ring.setColor(Color.WHITE);
        c.drawCircle(px, py, 10 * d, ring);
        ring.setColor(Color.BLACK);
        ring.setStrokeWidth(1.2f * d);
        c.drawCircle(px, py, 12 * d, ring);
        ring.setStrokeWidth(3 * d);
        if (!touching) return;
        // loupe above the finger
        float lr = 46 * d;
        float lx = px, ly = py - 90 * d;
        if (ly - lr < 0) ly = py + 90 * d;
        if (lx - lr < 0) lx = lr;
        if (lx + lr > getWidth()) lx = getWidth() - lr;
        float scale = (dst.width()) / bmp.getWidth();
        int bx = (int) ((px - dst.left) / scale), by = (int) ((py - dst.top) / scale);
        int half = Math.max(4, (int) (lr / (scale * 5)));
        src.set(bx - half, by - half, bx + half, by + half);
        clip.reset();
        clip.addCircle(lx, ly, lr, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        fill.setColor(Color.DKGRAY);
        c.drawCircle(lx, ly, lr, fill);
        tmp.set(lx - lr, ly - lr, lx + lr, ly + lr);
        c.drawBitmap(bmp, src, tmp, null);
        c.restore();
        ring.setColor(sampled);
        ring.setStrokeWidth(8 * d);
        c.drawCircle(lx, ly, lr, ring);
        ring.setColor(Color.WHITE);
        ring.setStrokeWidth(1.5f * d);
        c.drawCircle(lx, ly, lr + 4 * d, ring);
        c.drawLine(lx - 6 * d, ly, lx + 6 * d, ly, ring);
        c.drawLine(lx, ly - 6 * d, lx, ly + 6 * d, ring);
        ring.setStrokeWidth(3 * d);
    }

    private int sample(float x, float y) {
        float scale = dst.width() / bmp.getWidth();
        int bx = (int) ((x - dst.left) / scale), by = (int) ((y - dst.top) / scale);
        int rad = Math.max(1, bmp.getWidth() / 250);
        double r = 0, g = 0, b = 0;
        int n = 0;
        for (int yy = by - rad; yy <= by + rad; yy++) {
            for (int xx = bx - rad; xx <= bx + rad; xx++) {
                if (xx < 0 || yy < 0 || xx >= bmp.getWidth() || yy >= bmp.getHeight()) continue;
                int p = bmp.getPixel(xx, yy);
                r += ColorMath.toLinear(Color.red(p));
                g += ColorMath.toLinear(Color.green(p));
                b += ColorMath.toLinear(Color.blue(p));
                n++;
            }
        }
        if (n == 0) return sampled;
        return ColorMath.fromLin(r / n, g / n, b / n);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (bmp == null) return false;
        computeDst();
        float x = Math.max(dst.left, Math.min(dst.right - 1, e.getX()));
        float y = Math.max(dst.top, Math.min(dst.bottom - 1, e.getY()));
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                touching = true;
                // fall through
            case MotionEvent.ACTION_MOVE:
                px = x;
                py = y;
                sampled = sample(x, y);
                if (listener != null) listener.onSample(sampled, false);
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                touching = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                if (listener != null) listener.onSample(sampled, true);
                invalidate();
                return true;
        }
        return true;
    }
}
