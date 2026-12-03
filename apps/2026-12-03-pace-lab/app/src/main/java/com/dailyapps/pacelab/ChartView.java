package com.dailyapps.pacelab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Weekly distance bars with an average-pace line overlaid. */
final class ChartView extends View {
    private double[] dist = new double[0];   // in display units
    private double[] pace = new double[0];   // seconds per display unit (0 = no runs)
    private String[] labels = new String[0];
    private String unit = "km";
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint();
    private final RectF r = new RectF();
    private final Path path = new Path();

    ChartView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Ui.dp(c, 2));
        line.setColor(Ui.ORANGE);
        dot.setColor(Ui.ORANGE);
        txt.setTextSize(Ui.dp(c, 10));
        txt.setColor(Ui.DIM);
        grid.setColor(0xFF27313B);
        grid.setStrokeWidth(1);
    }

    void setData(double[] dist, double[] pace, String[] labels, String unit) {
        this.dist = dist;
        this.pace = pace;
        this.labels = labels;
        this.unit = unit;
        invalidate();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), Ui.dp(getContext(), 180));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Context c = getContext();
        int w = getWidth(), h = getHeight();
        float left = Ui.dp(c, 4), right = w - Ui.dp(c, 4);
        float top = Ui.dp(c, 16), bottom = h - Ui.dp(c, 16);
        int n = dist.length;
        if (n == 0) return;
        double maxD = 0;
        double minP = Double.MAX_VALUE, maxP = 0;
        for (int i = 0; i < n; i++) {
            maxD = Math.max(maxD, dist[i]);
            if (pace[i] > 0) {
                minP = Math.min(minP, pace[i]);
                maxP = Math.max(maxP, pace[i]);
            }
        }
        for (int g = 1; g <= 3; g++) {
            float y = bottom - (bottom - top) * g / 3f;
            canvas.drawLine(left, y, right, y, grid);
        }
        canvas.drawLine(left, bottom, right, bottom, grid);
        if (maxD <= 0) {
            txt.setColor(Ui.DIM);
            String s = "Log runs to see your weekly volume";
            canvas.drawText(s, (w - txt.measureText(s)) / 2f, (top + bottom) / 2f, txt);
            return;
        }
        double niceMax = Math.ceil(maxD / 5.0) * 5.0;
        if (niceMax < 5) niceMax = 5;
        float slot = (right - left) / n;
        for (int i = 0; i < n; i++) {
            float bh = (float) ((bottom - top) * dist[i] / niceMax);
            float x0 = left + slot * i + slot * 0.18f;
            float x1 = left + slot * (i + 1) - slot * 0.18f;
            r.set(x0, bottom - bh, x1, bottom);
            bar.setColor(i == n - 1 ? Ui.ACCENT : 0xFF1F8F6C);
            if (bh > 0) canvas.drawRoundRect(r, Ui.dp(c, 3), Ui.dp(c, 3), bar);
            if (i % 2 == (n - 1) % 2 && i < labels.length) {
                txt.setColor(Ui.DIM);
                float tw = txt.measureText(labels[i]);
                canvas.drawText(labels[i], left + slot * (i + 0.5f) - tw / 2f, h - Ui.dp(c, 3), txt);
            }
        }
        txt.setColor(Ui.ACCENT);
        canvas.drawText(Pace.num(niceMax, 0) + " " + unit + " / week", left, top - Ui.dp(c, 5), txt);

        if (maxP > 0) {
            double span = Math.max(maxP - minP, 10);
            double lo = minP - span * 0.25, hi = maxP + span * 0.25;
            path.reset();
            boolean started = false;
            for (int i = 0; i < n; i++) {
                if (pace[i] <= 0) continue;
                float x = left + slot * (i + 0.5f);
                // faster pace drawn higher
                float y = (float) (top + (bottom - top) * (pace[i] - lo) / (hi - lo));
                if (!started) {
                    path.moveTo(x, y);
                    started = true;
                } else {
                    path.lineTo(x, y);
                }
                canvas.drawCircle(x, y, Ui.dp(c, 3), dot);
            }
            canvas.drawPath(path, line);
            txt.setColor(Ui.ORANGE);
            String s = "avg pace " + Pace.time(minP) + "–" + Pace.time(maxP) + " /" + unit;
            canvas.drawText(s, right - txt.measureText(s), top - Ui.dp(c, 5), txt);
        }
    }
}
