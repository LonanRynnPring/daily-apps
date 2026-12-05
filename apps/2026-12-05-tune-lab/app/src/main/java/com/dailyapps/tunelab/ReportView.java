package com.dailyapps.tunelab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Bar chart of average tuning offset per pitch class. */
public final class ReportView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private Take take;
    private Settings settings;

    public ReportView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
    }

    public void setData(Take t, Settings s) {
        take = t;
        settings = s;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        c.drawColor(0xFF1C2030);
        p.setTextAlign(Paint.Align.CENTER);
        if (take == null || take.total() < 5 || settings == null) {
            p.setColor(0xFF8A93A6);
            p.setTextSize(14 * dp);
            c.drawText("Record a take on the Practice tab", w / 2f, h / 2f, p);
            return;
        }
        float top = 20 * dp, bottom = h - 34 * dp;
        float mid = (top + bottom) / 2f;
        float half = (bottom - top) / 2f;
        float maxC = 30f;
        float left = 34 * dp, right = w - 8 * dp;
        p.setTextAlign(Paint.Align.RIGHT);
        p.setTextSize(10 * dp);
        for (int g = -30; g <= 30; g += 10) {
            float y = mid - g / maxC * half;
            p.setColor(g == 0 ? 0xFF5C6475 : 0xFF2A3042);
            p.setStrokeWidth(g == 0 ? 2 : 1);
            c.drawLine(left, y, right, y, p);
            p.setColor(0xFF8A93A6);
            c.drawText(g == 0 ? "0" : Music.signed(g), left - 4 * dp, y + 3 * dp, p);
        }
        float tolBand = Math.min(maxC, settings.tol() * 2 + 3) / maxC * half;
        p.setColor(0x2266BB6A);
        c.drawRect(left, mid - tolBand, right, mid + tolBand, p);
        float slot = (right - left) / 12f;
        p.setTextAlign(Paint.Align.CENTER);
        for (int pc = 0; pc < 12; pc++) {
            float cx = left + slot * (pc + 0.5f);
            int n = take.n[pc];
            if (n > 0) {
                float m = (float) take.mean(pc);
                float cl = Math.max(-maxC, Math.min(maxC, m));
                float y = mid - cl / maxC * half;
                float a = Math.abs(m);
                int col = a <= settings.tol() * 2 + 3 ? 0xFF66BB6A : (a <= 15 ? 0xFFFFCA28 : 0xFFEF5350);
                p.setColor(col);
                float bw = slot * 0.6f;
                c.drawRect(cx - bw / 2, Math.min(y, mid), cx + bw / 2, Math.max(y, mid) + 1, p);
                // spread marker (mean absolute deviation)
                float mad = (float) (take.sumAbs[pc] / n);
                float yy = mid - Math.min(maxC, mad) / maxC * half;
                float yy2 = mid + Math.min(maxC, mad) / maxC * half;
                p.setColor(0x88ECEFF4);
                p.setStrokeWidth(1.5f * dp);
                c.drawLine(cx, yy, cx, yy2, p);
                c.drawLine(cx - 3 * dp, yy, cx + 3 * dp, yy, p);
                c.drawLine(cx - 3 * dp, yy2, cx + 3 * dp, yy2, p);
                p.setTextSize(9 * dp);
                p.setColor(0xFF8A93A6);
                c.drawText(String.valueOf(n), cx, h - 4 * dp, p);
            }
            p.setTextSize(11 * dp);
            p.setColor(n > 0 ? 0xFFECEFF4 : 0xFF5C6475);
            c.drawText(Music.pcName(pc + settings.transpose, settings.notation), cx, h - 17 * dp, p);
        }
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(11 * dp);
        p.setColor(0xFF8A93A6);
        c.drawText("sharp ↑", left + 2 * dp, top - 6 * dp, p);
    }
}
