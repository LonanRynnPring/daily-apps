package com.dailyapps.drinklog;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

class BarsView extends View {
    float[] units = new float[0];
    boolean[] over = new boolean[0];
    String[] labels = new String[0];
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    BarsView(Context c) { super(c); }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float d = getResources().getDisplayMetrics().density;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF1B2330);
        c.drawRoundRect(0, 0, w, h, 12 * d, 12 * d, p);
        int n = units.length;
        if (n == 0) return;
        float max = 3f;
        for (float u : units) if (u > max) max = u;
        float top = 22 * d, bottom = h - 24 * d, ph = bottom - top;
        float slot = (w - 16 * d) / n;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(10 * d);
        for (int i = 0; i < n; i++) {
            float x = 8 * d + slot * i + slot / 2;
            float bh = units[i] / max * ph;
            p.setColor(over[i] ? 0xFFEF5350 : 0xFF4CAF50);
            if (units[i] > 0) c.drawRoundRect(x - slot * 0.32f, bottom - bh, x + slot * 0.32f, bottom, 4 * d, 4 * d, p);
            p.setColor(0xFF8A97A8);
            c.drawText(labels[i], x, h - 8 * d, p);
            if (units[i] > 0) {
                p.setColor(0xFFE8EDF3);
                c.drawText(Store.fmt(units[i]), x, bottom - bh - 4 * d, p);
            }
        }
        float y = bottom - Store.DAY_LIMIT / max * ph;
        p.setColor(0xFFFFB300);
        p.setStrokeWidth(1.5f * d);
        c.drawLine(8 * d, y, w - 8 * d, y, p);
        p.setTextAlign(Paint.Align.LEFT);
        c.drawText("2 unit limit", 10 * d, y - 3 * d, p);
    }
}
