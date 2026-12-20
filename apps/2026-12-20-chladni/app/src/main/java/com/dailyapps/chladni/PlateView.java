package com.dailyapps.chladni;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Draws the vibrating plate and simulates sand hopping toward the nodal lines. */
public class PlateView extends View {
    static final int MAX_SAND = 16000;
    static final int GS = 160;

    static final int[] PLATE = {0xFF8A6A2E, 0xFF2B3340, 0xFF0E1630, 0xFFF1EBDD};
    static final int[] SAND = {0xFFFFFFFF, 0xFFFFD36B, 0xFF5DF2FF, 0xFF1B1B1F};
    static final int[] BG = {0xFF14110C, 0xFF0C0E13, 0xFF05070F, 0xFFD9D2C0};
    static final String[] THEME_NAMES = {"Brass & salt", "Slate & gold", "Midnight & cyan", "Paper & ink"};

    private int shape = Plate.SQUARE;
    private int m = 3, n = 4;
    private float mix = 1f;
    private float[] grid = new float[GS * GS];
    private Bitmap fieldBmp;
    private boolean showField = false;
    private int theme = 0;
    private float strength = 0.7f;
    private int count = 9000;
    private final float[] px = new float[MAX_SAND];
    private final float[] py = new float[MAX_SAND];
    private final float[] pts = new float[MAX_SAND * 2];
    private int seed = 0x2545F491;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sandPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clip = new Path();
    private float ox, oy, side;

    public PlateView(Context c) {
        super(c);
        sandPaint.setStrokeCap(Paint.Cap.ROUND);
        paint.setFilterBitmap(true);
        rebuild();
        scatter();
    }

    private float rf() {
        seed ^= seed << 13;
        seed ^= seed >>> 17;
        seed ^= seed << 5;
        return (seed & 0xFFFFFF) / 8388608f - 1f;
    }

    private float rf01() { return 0.5f * (rf() + 1f); }

    void setMode(int shape, int m, int n, float mix) {
        boolean shapeChanged = shape != this.shape;
        this.shape = shape;
        this.m = m;
        this.n = n;
        this.mix = mix;
        rebuild();
        if (shapeChanged) scatter();
        invalidate();
    }

    private void rebuild() {
        grid = Plate.grid(shape, m, n, mix, GS);
        int[] px2 = new int[GS * GS];
        for (int j = 0; j < GS; j++) {
            for (int i = 0; i < GS; i++) {
                float a = grid[j * GS + i];
                boolean outside = false;
                if (shape == Plate.CIRCLE) {
                    float u = 2f * (i + 0.5f) / GS - 1f;
                    float v = 2f * (j + 0.5f) / GS - 1f;
                    outside = u * u + v * v > 1f;
                }
                if (outside) { px2[j * GS + i] = 0; continue; }
                int alpha = (int) Math.min(170, Math.abs(a) * 190);
                int col = a >= 0 ? 0xFF8A3D : 0x3DA5FF;
                px2[j * GS + i] = (alpha << 24) | col;
            }
        }
        if (fieldBmp == null) fieldBmp = Bitmap.createBitmap(GS, GS, Bitmap.Config.ARGB_8888);
        fieldBmp.setPixels(px2, 0, GS, 0, 0, GS, GS);
    }

    void setTheme(int t) { theme = t; invalidate(); }
    void setShowField(boolean b) { showField = b; invalidate(); }
    void setStrength(float s) { strength = s; }
    void setCount(int c) { count = Math.max(500, Math.min(MAX_SAND, c)); }

    void scatter() {
        for (int k = 0; k < MAX_SAND; k++) {
            float x, y;
            do {
                x = rf01();
                y = rf01();
            } while (shape == Plate.CIRCLE && inCircleOut(x, y));
            px[k] = x;
            py[k] = y;
        }
        invalidate();
    }

    private boolean inCircleOut(float x, float y) {
        float u = 2 * x - 1, v = 2 * y - 1;
        return u * u + v * v > 0.99f;
    }

    private void step() {
        float jump = 0.04f * strength;
        if (jump <= 0f) return;
        boolean circle = shape == Plate.CIRCLE;
        for (int k = 0; k < count; k++) {
            float x = px[k], y = py[k];
            int ix = (int) (x * GS), iy = (int) (y * GS);
            if (ix < 0) ix = 0; else if (ix >= GS) ix = GS - 1;
            if (iy < 0) iy = 0; else if (iy >= GS) iy = GS - 1;
            float a = grid[iy * GS + ix];
            if (a < 0) a = -a;
            float d = jump * a;
            float nx = x + rf() * d;
            float ny = y + rf() * d;
            if (circle) {
                if (inCircleOut(nx, ny)) continue;
            } else {
                if (nx < 0.004f || nx > 0.996f) nx = x;
                if (ny < 0.004f || ny > 0.996f) ny = y;
            }
            px[k] = nx;
            py[k] = ny;
        }
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w, w);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float pad = w * 0.04f;
        side = Math.min(w, h) - 2 * pad;
        ox = (w - side) / 2f;
        oy = (h - side) / 2f;
    }

    void draw(Canvas c, float ox, float oy, float s, float dotScale) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(PLATE[theme]);
        int edge = darker(PLATE[theme]);
        if (shape == Plate.SQUARE) {
            rect.set(ox, oy, ox + s, oy + s);
            float rad = s * 0.02f;
            c.drawRoundRect(rect, rad, rad, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(s * 0.008f);
            paint.setColor(edge);
            c.drawRoundRect(rect, rad, rad, paint);
        } else {
            c.drawCircle(ox + s / 2, oy + s / 2, s / 2, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(s * 0.008f);
            paint.setColor(edge);
            c.drawCircle(ox + s / 2, oy + s / 2, s / 2, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        if (showField && fieldBmp != null) {
            rect.set(ox, oy, ox + s, oy + s);
            c.drawBitmap(fieldBmp, null, rect, paint);
        }
        int cnt = count;
        for (int k = 0; k < cnt; k++) {
            pts[2 * k] = ox + px[k] * s;
            pts[2 * k + 1] = oy + py[k] * s;
        }
        sandPaint.setColor(SAND[theme]);
        sandPaint.setStrokeWidth(Math.max(1.4f, s / 330f * dotScale));
        c.drawPoints(pts, 0, cnt * 2, sandPaint);
    }

    private static int darker(int col) {
        int r = (int) (Color.red(col) * 0.6f);
        int g = (int) (Color.green(col) * 0.6f);
        int b = (int) (Color.blue(col) * 0.6f);
        return Color.rgb(r, g, b);
    }

    @Override
    protected void onDraw(Canvas c) {
        step();
        step();
        step();
        draw(c, ox, oy, side, 1.5f);
        postInvalidateOnAnimation();
    }

    Bitmap render(int size) {
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        c.drawColor(BG[theme]);
        float pad = size * 0.05f;
        draw(c, pad, pad, size - 2 * pad, 2.4f);
        return bm;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_MOVE) {
            getParent().requestDisallowInterceptTouchEvent(true);
            float tx = (e.getX() - ox) / side;
            float ty = (e.getY() - oy) / side;
            if (tx > 0 && tx < 1 && ty > 0 && ty < 1) {
                for (int i = 0; i < 70; i++) {
                    int k = (int) (rf01() * count);
                    if (k >= count) k = count - 1;
                    float x = tx + rf() * 0.035f;
                    float y = ty + rf() * 0.035f;
                    if (x < 0.005f || x > 0.995f || y < 0.005f || y > 0.995f) continue;
                    if (shape == Plate.CIRCLE && inCircleOut(x, y)) continue;
                    px[k] = x;
                    py[k] = y;
                }
            }
            return true;
        }
        return true;
    }
}
