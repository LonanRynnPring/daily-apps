package com.dailyapps.sundial;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

class CorrView extends View {
    Dial d;
    int sel = 1;
    static final String MON = "JFMAMJJASOND";
    static final int[] MSTART = {1, 32, 60, 91, 121, 152, 182, 213, 244, 274, 305, 335};

    CorrView(Context c) {
        super(c);
    }

    @Override
    protected void onDraw(Canvas c) {
        float den = getResources().getDisplayMetrics().density;
        c.drawColor(0xFF1D232D);
        if (d == null) return;
        float l = 38 * den, r = 10 * den, t = 12 * den, b = 22 * den;
        float w = getWidth() - l - r, h = getHeight() - t - b;
        double lo = 1e9, hi = -1e9;
        for (int n = 1; n <= 365; n++) {
            double v = d.corrMinutes(n);
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
        }
        lo = Math.floor((lo - 2) / 5) * 5;
        hi = Math.ceil((hi + 2) / 5) * 5;
        if (hi - lo < 20) {
            double mid = (hi + lo) / 2;
            lo = mid - 10;
            hi = mid + 10;
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(10 * den);
        p.setColor(0xFF9AA3B2);
        p.setStrokeWidth(den * 0.8f);
        double step = (hi - lo) > 60 ? 20 : 10;
        for (double v = Math.ceil(lo / step) * step; v <= hi; v += step) {
            float y = t + h * (float) ((hi - v) / (hi - lo));
            p.setColor(v == 0 ? 0xFF5B6678 : 0xFF2C3440);
            c.drawLine(l, y, l + w, y, p);
            p.setColor(0xFF9AA3B2);
            p.setTextAlign(Paint.Align.RIGHT);
            c.drawText((v > 0 ? "+" : "") + (int) v, l - 4 * den, y + 3.5f * den, p);
        }
        p.setTextAlign(Paint.Align.CENTER);
        for (int m = 0; m < 12; m++) {
            float x = l + w * (MSTART[m] - 1) / 365f;
            p.setColor(0xFF2C3440);
            c.drawLine(x, t, x, t + h, p);
            p.setColor(0xFF9AA3B2);
            c.drawText(String.valueOf(MON.charAt(m)), x + w / 24f, t + h + 14 * den, p);
        }
        Path path = new Path();
        for (int n = 1; n <= 365; n++) {
            float x = l + w * (n - 1) / 365f;
            float y = t + h * (float) ((hi - d.corrMinutes(n)) / (hi - lo));
            if (n == 1) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f * den);
        p.setColor(0xFFFFB454);
        c.drawPath(path, p);
        float sx = l + w * (sel - 1) / 365f;
        float sy = t + h * (float) ((hi - d.corrMinutes(sel)) / (hi - lo));
        p.setStrokeWidth(den);
        p.setColor(0xFFE8E4D8);
        c.drawLine(sx, t, sx, t + h, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(sx, sy, 4 * den, p);
    }
}
