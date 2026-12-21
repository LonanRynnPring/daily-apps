package com.dailyapps.frond;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

public class FrondView extends View {
    private Geo geo;
    private int bg = 0xFF0F1A14;
    private Bitmap cache;
    private Canvas cc;
    private final Paint pl = Renderer.linePaint();
    private final Paint pf = Renderer.fillPaint();
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Matrix mat = new Matrix();
    private int vw, vh;
    private float cs = 1f, ctx, cty;       // transform the cache was drawn with
    private float ls = 1f, ltx, lty;       // live transform
    private float fit = 1f;
    private boolean atFit = true;
    private int drawn;
    private boolean growing;
    private long growStart, growDur = 2500;
    private boolean pendingAnimate;
    private final GestureDetector gd;

    private int pc;
    private float pmx, pmy, pd;

    public FrondView(Context c) {
        super(c);
        gd = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                resetView();
                return true;
            }
        });
    }

    private void computeFit() {
        if (geo == null || vw == 0) return;
        fit = Math.min(vw / (geo.bw * 1.12f), vh / (geo.bh * 1.12f));
    }

    private boolean same() {
        return ls == cs && ltx == ctx && lty == cty;
    }

    public void setGeo(Geo g, int bgc, boolean animate) {
        geo = g;
        bg = bgc;
        growing = false;
        if (vw == 0 || cache == null) {
            pendingAnimate = animate;
            drawn = 0;
            invalidate();
            return;
        }
        computeFit();
        if (animate) atFit = true;
        if (atFit) {
            ls = fit; ltx = vw / 2f; lty = vh / 2f;
        }
        cs = ls; ctx = ltx; cty = lty;
        if (animate && g.n > 0) {
            startGrow();
        } else {
            drawn = g.n;
            rebuildCache();
        }
        invalidate();
    }

    public void grow() {
        if (geo == null || cache == null || geo.n == 0) return;
        commit();
        startGrow();
        invalidate();
    }

    private void startGrow() {
        drawn = 0;
        cache.eraseColor(0);
        growing = true;
        growStart = SystemClock.uptimeMillis();
        growDur = Math.max(1500, Math.min(4500, geo.n / 12));
    }

    private void finishGrowth() {
        if (!growing) return;
        growing = false;
        drawn = geo.n;
        rebuildCache();
    }

    private void rebuildCache() {
        if (cache == null) return;
        cache.eraseColor(0);
        if (geo != null) Renderer.drawSegs(cc, geo, 0, drawn, cs, ctx, cty, vw, vh, pl, pf);
    }

    private void commit() {
        cs = ls; ctx = ltx; cty = lty;
        rebuildCache();
        invalidate();
    }

    public void resetView() {
        if (geo == null || vw == 0) return;
        computeFit();
        atFit = true;
        ls = fit; ltx = vw / 2f; lty = vh / 2f;
        commit();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (w <= 0 || h <= 0) return;
        vw = w; vh = h;
        cache = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        cc = new Canvas(cache);
        if (geo != null) {
            computeFit();
            atFit = true;
            ls = fit; ltx = vw / 2f; lty = vh / 2f;
            cs = ls; ctx = ltx; cty = lty;
            if (pendingAnimate && geo.n > 0) startGrow();
            else { drawn = geo.n; growing = false; rebuildCache(); }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(bg);
        if (geo == null || cache == null) return;
        if (growing) {
            float t = Math.min(1f, (SystemClock.uptimeMillis() - growStart) / (float) growDur);
            float p = 1f - (1f - t) * (1f - t);
            int target = t >= 1f ? geo.n : (int) (geo.n * p);
            if (target > drawn) {
                Renderer.drawSegs(cc, geo, drawn, target, cs, ctx, cty, vw, vh, pl, pf);
                drawn = target;
            }
            if (t >= 1f) growing = false;
        }
        if (same()) {
            canvas.drawBitmap(cache, 0, 0, null);
        } else {
            float k = ls / cs;
            mat.setScale(k, k);
            mat.postTranslate(ltx - k * ctx, lty - k * cty);
            canvas.drawBitmap(cache, mat, bmpPaint);
        }
        if (growing) postInvalidateOnAnimation();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        gd.onTouchEvent(e);
        if (geo == null || cache == null) return true;
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN) {
            if (growing) finishGrowth();
        }
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            if (!same()) commit();
            pc = 0;
            return true;
        }
        int skip = act == MotionEvent.ACTION_POINTER_UP ? e.getActionIndex() : -1;
        float mx = 0, my = 0, fx = 0, fy = 0, sx = 0, sy = 0;
        int c = 0;
        for (int i = 0; i < e.getPointerCount(); i++) {
            if (i == skip) continue;
            float x = e.getX(i), y = e.getY(i);
            mx += x; my += y;
            if (c == 0) { fx = x; fy = y; }
            else if (c == 1) { sx = x; sy = y; }
            c++;
        }
        if (c == 0) return true;
        mx /= c; my /= c;
        float dist = c >= 2 ? (float) Math.hypot(sx - fx, sy - fy) : 0f;
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN
                || act == MotionEvent.ACTION_POINTER_UP) {
            pc = c; pmx = mx; pmy = my; pd = dist;
            return true;
        }
        if (act == MotionEvent.ACTION_MOVE && c == pc) {
            float f = (c >= 2 && pd > 10f) ? dist / pd : 1f;
            float ns = ls * f;
            if (ns < fit * 0.3f) ns = fit * 0.3f;
            if (ns > fit * 80f) ns = fit * 80f;
            f = ns / ls;
            if (Math.abs(mx - pmx) > 3f || Math.abs(my - pmy) > 3f || f != 1f) atFit = false;
            ltx = mx - (pmx - ltx) * f;
            lty = my - (pmy - lty) * f;
            ls = ns;
            pmx = mx; pmy = my; pd = dist;
            invalidate();
        }
        return true;
    }
}
