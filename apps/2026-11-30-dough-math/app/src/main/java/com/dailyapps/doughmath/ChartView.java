package com.dailyapps.doughmath;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Scatter plot with axes and a least-squares trend line. */
final class ChartView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private double[] xs = new double[0], ys = new double[0];
    private String xLabel = "", yLabel = "";
    private int dec = 0;

    ChartView(Context c) {
        super(c);
        text.setTextSize(Ui.dp(c, 11));
        text.setColor(Ui.SUB);
    }

    void set(double[] x, double[] y, String xl, String yl, int yDecimals) {
        xs = x;
        ys = y;
        xLabel = xl;
        yLabel = yl;
        dec = yDecimals;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Ui.dp(getContext(), 200));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Context c = getContext();
        float w = getWidth(), h = getHeight();
        float l = Ui.dp(c, 38), r = w - Ui.dp(c, 10), t = Ui.dp(c, 18), b = h - Ui.dp(c, 32);
        paint.setStyle(Paint.Style.FILL);
        text.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(yLabel, Ui.dp(c, 2), Ui.dp(c, 11), text);
        text.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(xLabel, (l + r) / 2, h - Ui.dp(c, 4), text);
        if (xs.length == 0) {
            text.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("Log a few bakes to see patterns here", (l + r) / 2, (t + b) / 2, text);
            return;
        }
        double minX = xs[0], maxX = xs[0], minY = ys[0], maxY = ys[0];
        for (int i = 1; i < xs.length; i++) {
            minX = Math.min(minX, xs[i]); maxX = Math.max(maxX, xs[i]);
            minY = Math.min(minY, ys[i]); maxY = Math.max(maxY, ys[i]);
        }
        if (maxX - minX < 1e-6) { minX -= 1; maxX += 1; }
        if (maxY - minY < 1e-6) { minY -= 1; maxY += 1; }
        double px = (maxX - minX) * 0.08, py = (maxY - minY) * 0.1;
        minX -= px; maxX += px; minY -= py; maxY += py;

        paint.setColor(Ui.LINE);
        paint.setStrokeWidth(Ui.dp(c, 1));
        for (int i = 0; i <= 4; i++) {
            float y = t + (b - t) * i / 4f;
            canvas.drawLine(l, y, r, y, paint);
            double v = maxY - (maxY - minY) * i / 4.0;
            text.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(Ui.fmt(v, dec), l - Ui.dp(c, 4), y + Ui.dp(c, 4), text);
        }
        for (int i = 0; i <= 4; i++) {
            float x = l + (r - l) * i / 4f;
            double v = minX + (maxX - minX) * i / 4.0;
            text.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(Ui.fmt(v, 0), x, b + Ui.dp(c, 14), text);
        }

        if (xs.length >= 3) {
            double n = xs.length, sx = 0, sy = 0, sxx = 0, sxy = 0;
            for (int i = 0; i < xs.length; i++) { sx += xs[i]; sy += ys[i]; sxx += xs[i] * xs[i]; sxy += xs[i] * ys[i]; }
            double den = n * sxx - sx * sx;
            if (Math.abs(den) > 1e-9) {
                double slope = (n * sxy - sx * sy) / den;
                double icpt = (sy - slope * sx) / n;
                float x1 = l, x2 = r;
                float y1 = (float) (b - ((slope * minX + icpt) - minY) / (maxY - minY) * (b - t));
                float y2 = (float) (b - ((slope * maxX + icpt) - minY) / (maxY - minY) * (b - t));
                canvas.save();
                canvas.clipRect(l, t, r, b);
                paint.setColor(0x99C0732B);
                paint.setStrokeWidth(Ui.dp(c, 2));
                canvas.drawLine(x1, y1, x2, y2, paint);
                canvas.restore();
            }
        }

        for (int i = 0; i < xs.length; i++) {
            float x = (float) (l + (xs[i] - minX) / (maxX - minX) * (r - l));
            float y = (float) (b - (ys[i] - minY) / (maxY - minY) * (b - t));
            paint.setColor(Ui.ACCENT_DARK);
            canvas.drawCircle(x, y, Ui.dp(c, 5), paint);
            paint.setColor(0xFFFFFFFF);
            canvas.drawCircle(x, y, Ui.dp(c, 2), paint);
        }
    }
}
