package com.dailyapps.rulegarden;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

class RuleTable extends View {
    boolean tot = false;
    int[] out = new int[8];
    int pal = 0;
    Runnable onChange;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;

    RuleTable(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
    }

    void setTable(boolean totalistic, int value) {
        tot = totalistic;
        int n = tot ? 7 : 8;
        int radix = tot ? 3 : 2;
        int v = value;
        for (int i = 0; i < 8; i++) out[i] = 0;
        for (int i = 0; i < n; i++) {
            out[i] = v % radix;
            v /= radix;
        }
        invalidate();
    }

    int getValue() {
        int n = tot ? 7 : 8;
        int radix = tot ? 3 : 2;
        int v = 0;
        int mul = 1;
        for (int i = 0; i < n; i++) {
            v += out[i] * mul;
            mul *= radix;
        }
        return v;
    }

    @Override
    protected void onDraw(Canvas c) {
        int n = tot ? 7 : 8;
        float w = getWidth(), h = getHeight();
        float bw = w / n;
        int[] P = CA.PALS[pal];
        float sz = Math.min(bw * 0.26f, 13 * d);
        float os = Math.min(bw * 0.5f, 26 * d);
        for (int i = 0; i < n; i++) {
            float cx = i * bw + bw / 2;
            int pi = tot ? i : (7 - i);
            if (!tot) {
                for (int k = 0; k < 3; k++) {
                    int bit = (pi >> (2 - k)) & 1;
                    float x = cx + (k - 1) * (sz + 2 * d) - sz / 2;
                    box(c, x, 6 * d, sz, bit == 1 ? P[1] : 0xFF232A34);
                }
            } else {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF8A94A3);
                p.setTextSize(12 * d);
                p.setTextAlign(Paint.Align.CENTER);
                c.drawText("sum " + pi, cx, 6 * d + 12 * d, p);
            }
            int o = out[pi];
            int col = o == 0 ? 0xFF232A34 : (o == 1 ? P[1] : P[2]);
            box(c, cx - os / 2, h - os - 6 * d, os, col);
        }
    }

    private void box(Canvas c, float x, float y, float s, int fill) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(fill);
        c.drawRoundRect(x, y, x + s, y + s, 3 * d, 3 * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d);
        p.setColor(0xFF4A5565);
        c.drawRoundRect(x, y, x + s, y + s, 3 * d, 3 * d, p);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            int n = tot ? 7 : 8;
            int i = (int) (e.getX() / (getWidth() / (float) n));
            if (i < 0) i = 0;
            if (i >= n) i = n - 1;
            int pi = tot ? i : (7 - i);
            out[pi] = (out[pi] + 1) % (tot ? 3 : 2);
            invalidate();
            if (onChange != null) onChange.run();
            return true;
        }
        return true;
    }
}
