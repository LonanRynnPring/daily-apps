package com.dailyapps.euclidrings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

class RowsView extends View {
    final Host host;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    RowsView(Context c, Host h) {
        super(c);
        host = h;
    }

    float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int n = host.project().rings.size();
        setMeasuredDimension(MeasureSpec.getSize(wSpec), (int) (n * dp(24) + dp(10)));
    }

    @Override
    protected void onDraw(Canvas cv) {
        Project pr = host.project();
        int n = pr.rings.size();
        float ph = host.phase();
        float x0 = dp(6), x1 = getWidth() - dp(6);
        float w = Math.min(0.2f, 0.18f / pr.cycle);
        int sel = host.selected();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1));
        p.setColor(0xFF2A3644);
        for (int q = 0; q <= 4; q++) {
            float x = x0 + (x1 - x0) * q / 4f;
            cv.drawLine(x, dp(2), x, getHeight() - dp(2), p);
        }
        for (int k = 0; k < n; k++) {
            Ring r = pr.rings.get(k);
            float y = dp(5) + k * dp(24) + dp(12);
            int col = RingView.COL[k % RingView.COL.length];
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(k == sel ? dp(2) : dp(1));
            p.setColor(col);
            p.setAlpha(k == sel ? 120 : 50);
            cv.drawLine(x0, y, x1, y, p);
            for (int i = 0; i < r.steps; i++) {
                if (!r.pat[i]) continue;
                float fr = (float) i / r.steps;
                float x = x0 + (x1 - x0) * fr;
                float fl = 0;
                if (ph >= 0 && !r.mute) {
                    float d = ph - fr;
                    if (d < 0) d += 1;
                    if (d < w) fl = 1 - d / w;
                }
                p.setStyle(Paint.Style.FILL);
                p.setColor(fl > 0.5f ? 0xFFFFFFFF : col);
                p.setAlpha(r.mute ? 70 : 255);
                cv.drawCircle(x, y, dp(5) * (1 + 0.4f * fl), p);
            }
        }
        if (ph >= 0) {
            float x = x0 + (x1 - x0) * ph;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2));
            p.setColor(0xFFFFFFFF);
            p.setAlpha(170);
            cv.drawLine(x, 0, x, getHeight(), p);
            postInvalidateOnAnimation();
        }
    }
}
