package com.dailyapps.colourwork;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

/** Knitted-fabric preview of a tiled chart: right side (V stitches) or wrong side (floats). */
class PreviewView extends View {
    Chart chart;
    int repsX = 4, repsY = 2;
    boolean back = false;
    int maxFloat = 5;

    private Bitmap bmp;
    private boolean dirty = true;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect src = new Rect();
    private final RectF dst = new RectF();

    PreviewView(Context c) {
        super(c);
    }

    void refresh() {
        dirty = true;
        invalidate();
    }

    static int shade(int c, float f) {
        int r = Math.min(255, Math.max(0, (int) (Color.red(c) * f)));
        int g = Math.min(255, Math.max(0, (int) (Color.green(c) * f)));
        int b = Math.min(255, Math.max(0, (int) (Color.blue(c) * f)));
        return Color.rgb(r, g, b);
    }

    /** Renders the fabric to a bitmap (also used for picture export). */
    static Bitmap render(Chart chart, int repsX, int repsY, boolean back, int maxFloat, int maxPx) {
        int cols = chart.w * repsX, rows = chart.h * repsY;
        float ratio = chart.gaugeSts / chart.gaugeRows;
        float sw = Math.min(24f, Math.min(maxPx / (float) cols, maxPx / (rows * ratio)));
        if (sw < 3f) sw = 3f;
        float sh = sw * ratio;
        int bw = Math.max(1, Math.round(cols * sw));
        int bh = Math.max(1, Math.round(rows * sh));
        Bitmap b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF o = new RectF();
        if (!back) {
            cv.drawColor(0xFF000000);
            for (int r = 0; r < rows; r++) {
                int y = r % chart.h;
                float top = r * sh;
                for (int s = 0; s < cols; s++) {
                    int x = s % chart.w;
                    int col = chart.palette[Math.min(chart.get(x, y), chart.palette.length - 1)];
                    float left = s * sw;
                    p.setColor(shade(col, 0.55f));
                    cv.drawRect(left, top, left + sw, top + sh, p);
                    float cx = left + sw / 2f, cy = top + sh / 2f;
                    // two legs of the V
                    for (int leg = 0; leg < 2; leg++) {
                        float lx = leg == 0 ? left + sw * 0.29f : left + sw * 0.71f;
                        cv.save();
                        cv.rotate(leg == 0 ? -28f : 28f, lx, cy);
                        o.set(lx - sw * 0.25f, cy - sh * 0.62f, lx + sw * 0.25f, cy + sh * 0.62f);
                        p.setColor(col);
                        cv.drawOval(o, p);
                        o.set(lx - sw * 0.12f, cy - sh * 0.48f, lx + sw * 0.04f, cy + sh * 0.2f);
                        p.setColor(shade(col, 1.18f));
                        p.setAlpha(110);
                        cv.drawOval(o, p);
                        p.setAlpha(255);
                        cv.restore();
                    }
                    p.setColor(0x33000000);
                    cv.drawRect(cx - sw * 0.03f, top, cx + sw * 0.03f, top + sh, p);
                }
            }
        } else {
            int base = shade(chart.palette[0], 0.45f);
            cv.drawColor(base);
            int n = chart.palette.length;
            for (int r = 0; r < rows; r++) {
                int y = r % chart.h;
                float top = r * sh;
                // purl bumps (mirrored: we are looking at the back)
                for (int s = 0; s < cols; s++) {
                    int x = (cols - 1 - s) % chart.w;
                    int col = chart.palette[Math.min(chart.get(x, y), n - 1)];
                    float left = s * sw;
                    p.setColor(shade(col, 0.8f));
                    o.set(left + sw * 0.08f, top + sh * 0.12f, left + sw * 0.92f, top + sh * 0.5f);
                    cv.drawOval(o, p);
                }
                // floats: for each colour, strand from one use to the next
                for (int c = 0; c < n; c++) {
                    int prev = -1;
                    float lane = top + sh * (0.55f + 0.35f * (c + 0.5f) / n);
                    for (int s = 0; s < cols; s++) {
                        int x = (cols - 1 - s) % chart.w;
                        if (chart.get(x, y) != c) continue;
                        if (prev >= 0 && s - prev > 1) {
                            int gap = s - prev - 1;
                            float x0 = (prev + 0.5f) * sw, x1 = (s + 0.5f) * sw;
                            if (gap > maxFloat) {
                                p.setColor(0xAAE5303F);
                                p.setStrokeWidth(sh * 0.34f);
                                p.setStrokeCap(Paint.Cap.ROUND);
                                cv.drawLine(x0, lane, x1, lane, p);
                            }
                            p.setColor(chart.palette[c]);
                            p.setStrokeWidth(Math.max(1.5f, sh * 0.18f));
                            p.setStrokeCap(Paint.Cap.ROUND);
                            cv.drawLine(x0, lane, x1, lane, p);
                        }
                        prev = s;
                    }
                }
            }
        }
        return b;
    }

    @Override
    protected void onDraw(Canvas cv) {
        cv.drawColor(Ui.BG);
        if (chart == null || getWidth() == 0) return;
        if (dirty || bmp == null) {
            if (bmp != null) bmp.recycle();
            bmp = render(chart, repsX, repsY, back, maxFloat, Math.max(getWidth(), getHeight()));
            dirty = false;
        }
        float s = Math.min(getWidth() / (float) bmp.getWidth(), getHeight() / (float) bmp.getHeight());
        float dw = bmp.getWidth() * s, dh = bmp.getHeight() * s;
        src.set(0, 0, bmp.getWidth(), bmp.getHeight());
        dst.set((getWidth() - dw) / 2f, (getHeight() - dh) / 2f, (getWidth() + dw) / 2f, (getHeight() + dh) / 2f);
        cv.drawBitmap(bmp, src, dst, paint);
    }
}
