package com.dailyapps.euclidrings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

class RingView extends View {
    static final int[] COL = {0xFFFF6B6B, 0xFFFFB84D, 0xFFF4E04D, 0xFF5EE0A0, 0xFF4DB8FF, 0xFFB58CFF};
    final Host host;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    float dx, dy;

    RingView(Context c, Host h) {
        super(c);
        host = h;
    }

    float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w, w);
    }

    float sp(float maxR, int n) {
        return Math.min(0.17f * maxR, (0.75f * maxR) / Math.max(1, n - 1));
    }

    @Override
    protected void onDraw(Canvas cv) {
        Project pr = host.project();
        int n = pr.rings.size();
        float ph = host.phase();
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float maxR = Math.min(cx, cy) - dp(16);
        float spc = sp(maxR, n);
        float w = Math.min(0.2f, 0.18f / pr.cycle);
        int sel = host.selected();
        for (int k = 0; k < n; k++) {
            Ring r = pr.rings.get(k);
            float rad = maxR - k * spc;
            int col = COL[k % COL.length];
            int alpha = r.mute ? 70 : 255;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(k == sel ? dp(2) : dp(1));
            p.setColor(col);
            p.setAlpha(k == sel ? 150 : 60);
            cv.drawCircle(cx, cy, rad, p);
            float dr = Math.max(dp(3), Math.min(dp(10), (float) (Math.PI * rad / r.steps) * 0.7f));
            if (k == sel) {
                path.reset();
                boolean first = true;
                for (int i = 0; i < r.steps; i++) {
                    if (!r.pat[i]) continue;
                    double a = -Math.PI / 2 + 2 * Math.PI * i / r.steps;
                    float x = cx + (float) Math.cos(a) * rad, y = cy + (float) Math.sin(a) * rad;
                    if (first) { path.moveTo(x, y); first = false; } else path.lineTo(x, y);
                }
                if (!first) {
                    path.close();
                    p.setStrokeWidth(dp(1.5f));
                    p.setAlpha(90);
                    cv.drawPath(path, p);
                }
            }
            for (int i = 0; i < r.steps; i++) {
                double a = -Math.PI / 2 + 2 * Math.PI * i / r.steps;
                float x = cx + (float) Math.cos(a) * rad, y = cy + (float) Math.sin(a) * rad;
                if (r.pat[i]) {
                    float fl = 0;
                    if (ph >= 0 && !r.mute) {
                        float d = ph - (float) i / r.steps;
                        if (d < 0) d += 1;
                        if (d < w) fl = 1 - d / w;
                    }
                    if (fl > 0) {
                        p.setStyle(Paint.Style.FILL);
                        p.setColor(0xFFFFFFFF);
                        p.setAlpha((int) (120 * fl));
                        cv.drawCircle(x, y, dr * (1.2f + 1.0f * fl), p);
                    }
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(fl > 0.5f ? 0xFFFFFFFF : col);
                    p.setAlpha(alpha);
                    cv.drawCircle(x, y, dr * (1 + 0.3f * fl), p);
                } else {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(dp(1.2f));
                    p.setColor(col);
                    p.setAlpha(r.mute ? 40 : 110);
                    cv.drawCircle(x, y, dr * 0.55f, p);
                }
            }
        }
        if (ph >= 0) {
            double a = -Math.PI / 2 + 2 * Math.PI * ph;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2));
            p.setColor(0xFFFFFFFF);
            p.setAlpha(170);
            cv.drawLine(cx, cy, cx + (float) Math.cos(a) * (maxR + dp(8)), cy + (float) Math.sin(a) * (maxR + dp(8)), p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF8FA3B8);
        p.setAlpha(255);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(dp(13));
        cv.drawText(String.format(java.util.Locale.US, "%.1f s", pr.cycle), cx, cy + dp(4), p);
        if (ph >= 0) postInvalidateOnAnimation();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            dx = e.getX();
            dy = e.getY();
            return true;
        }
        if (e.getAction() == MotionEvent.ACTION_UP) {
            if (Math.hypot(e.getX() - dx, e.getY() - dy) > dp(16)) return true;
            Project pr = host.project();
            int n = pr.rings.size();
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float maxR = Math.min(cx, cy) - dp(16);
            float spc = sp(maxR, n);
            float bestD = dp(22);
            int bk = -1, bi = -1;
            for (int k = 0; k < n; k++) {
                Ring r = pr.rings.get(k);
                float rad = maxR - k * spc;
                for (int i = 0; i < r.steps; i++) {
                    double a = -Math.PI / 2 + 2 * Math.PI * i / r.steps;
                    float x = cx + (float) Math.cos(a) * rad, y = cy + (float) Math.sin(a) * rad;
                    float d = (float) Math.hypot(e.getX() - x, e.getY() - y);
                    if (d < bestD) { bestD = d; bk = k; bi = i; }
                }
            }
            if (bk >= 0) {
                host.tapStep(bk, bi);
            } else {
                float dist = (float) Math.hypot(e.getX() - cx, e.getY() - cy);
                float best = 1e9f;
                int kk = -1;
                for (int k = 0; k < n; k++) {
                    float dd = Math.abs(dist - (maxR - k * spc));
                    if (dd < best) { best = dd; kk = k; }
                }
                if (kk >= 0 && best < Math.max(spc, dp(20)) * 0.6f) host.selectRing(kk);
            }
            return true;
        }
        return true;
    }
}
