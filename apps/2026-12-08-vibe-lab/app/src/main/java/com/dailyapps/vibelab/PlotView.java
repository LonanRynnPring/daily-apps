package com.dailyapps.vibelab;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

import java.util.Locale;

/** Draws the spectrum, waterfall and time trace. */
final class PlotView extends View {
    static final int SPECTRUM = 0, WATERFALL = 1, TRACE = 2;
    static final int WF_COLS = 300, WF_ROWS = 160;

    int mode = SPECTRUM;
    boolean logScale = false;
    double fmax = 100;
    float[] amp;
    double df = 1;
    float[] hold;
    float[] refPts;
    double refNyq;
    Analyzer.Peak[] peaks = new Analyzer.Peak[0];
    float[][] trace;
    double traceFs = 100;
    String message = "Waiting for the sensor...";

    private float ymax = 5;
    private double cursorF = -1;
    private final float d;
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pk = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint box = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final int[] wfPix = new int[WF_COLS * WF_ROWS];
    private final Bitmap wfBmp = Bitmap.createBitmap(WF_COLS, WF_ROWS, Bitmap.Config.ARGB_8888);
    private double wfFmax = -1;
    private final GestureDetector gd;
    private float L, T, R, B;

    static final int[] TRACE_COLORS = {0xFFFF7A7A, 0xFF7BE08A, 0xFF6CB4FF};

    PlotView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        grid.setColor(0x22FFFFFF);
        grid.setStrokeWidth(1f);
        axisText.setColor(0xFF8B98A5);
        axisText.setTextSize(11 * d);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2f * d);
        line.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0x334FD1C5);
        pk.setColor(0xFFF6AD55);
        pk.setTextSize(11 * d);
        pk.setTextAlign(Paint.Align.CENTER);
        box.setColor(0xDD0E1116);
        clearWaterfall();
        gd = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                cursorF = -1;
                invalidate();
                return true;
            }
        });
    }

    private void clearWaterfall() {
        for (int i = 0; i < wfPix.length; i++) wfPix[i] = 0xFF080A14;
        wfBmp.setPixels(wfPix, 0, WF_COLS, 0, 0, WF_COLS, WF_ROWS);
    }

    void clearCursor() {
        cursorF = -1;
    }

    void setSpectrum(float[] a, double dfv) {
        amp = a;
        df = dfv;
        pushWaterfall();
        invalidate();
    }

    private void pushWaterfall() {
        if (amp == null) return;
        if (wfFmax != fmax) {
            clearWaterfall();
            wfFmax = fmax;
        }
        System.arraycopy(wfPix, 0, wfPix, WF_COLS, WF_COLS * (WF_ROWS - 1));
        for (int c = 0; c < WF_COLS; c++) {
            double f = fmax * c / (WF_COLS - 1);
            double pos = f / df;
            int k = (int) pos;
            if (k >= amp.length - 1) k = amp.length - 2;
            if (k < 0) k = 0;
            double fr = pos - k;
            double a = amp[k] + (amp[k + 1] - amp[k]) * fr;
            double n = Math.log10(Math.max(a, 0.05) / 0.05) / Math.log10(2000 / 0.05);
            wfPix[c] = colorMap(n);
        }
        wfBmp.setPixels(wfPix, 0, WF_COLS, 0, 0, WF_COLS, WF_ROWS);
    }

    private static final double[] STOPS = {0, 0.25, 0.5, 0.75, 1};
    private static final int[][] STOP_RGB = {
            {8, 10, 20}, {60, 20, 110}, {200, 40, 90}, {250, 160, 40}, {255, 250, 200}};

    static int colorMap(double n) {
        if (n < 0) n = 0;
        if (n > 1) n = 1;
        int i = 0;
        while (i < 3 && n > STOPS[i + 1]) i++;
        double t = (n - STOPS[i]) / (STOPS[i + 1] - STOPS[i]);
        int r = (int) (STOP_RGB[i][0] + (STOP_RGB[i + 1][0] - STOP_RGB[i][0]) * t);
        int g = (int) (STOP_RGB[i][1] + (STOP_RGB[i + 1][1] - STOP_RGB[i][1]) * t);
        int b = (int) (STOP_RGB[i][2] + (STOP_RGB[i + 1][2] - STOP_RGB[i][2]) * t);
        return Color.rgb(r, g, b);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        gd.onTouchEvent(e);
        if (mode != TRACE && (e.getAction() == MotionEvent.ACTION_DOWN
                || e.getAction() == MotionEvent.ACTION_MOVE)) {
            layoutRect();
            double f = fmax * (e.getX() - L) / (R - L);
            if (f < 0) f = 0;
            if (f > fmax) f = fmax;
            cursorF = f;
            invalidate();
        }
        return true;
    }

    private void layoutRect() {
        L = 46 * d;
        T = 8 * d;
        R = getWidth() - 10 * d;
        B = getHeight() - 24 * d;
    }

    private float xOf(double f) {
        return (float) (L + f / fmax * (R - L));
    }

    private float yOf(float a) {
        float n;
        if (logScale) {
            n = (float) (Math.log10(Math.max(a, 0.05) / 0.05) / Math.log10(2000 / 0.05));
        } else {
            n = a / ymax;
        }
        if (n < 0) n = 0;
        if (n > 1) n = 1;
        return B - n * (B - T);
    }

    @Override
    protected void onDraw(Canvas c) {
        layoutRect();
        c.drawColor(0xFF10151C);
        if (mode == SPECTRUM) drawSpectrum(c);
        else if (mode == WATERFALL) drawWaterfall(c);
        else drawTrace(c);
    }

    private void drawMsg(Canvas c, String s) {
        axisText.setTextAlign(Paint.Align.CENTER);
        c.drawText(s, getWidth() / 2f, getHeight() / 2f, axisText);
        axisText.setTextAlign(Paint.Align.LEFT);
    }

    private void drawFreqAxis(Canvas c, boolean gridLines) {
        double[] steps = {1, 2, 5, 10, 20, 25, 50, 100, 200};
        double step = steps[steps.length - 1];
        for (double s : steps) {
            if (fmax / s <= 8) {
                step = s;
                break;
            }
        }
        axisText.setTextAlign(Paint.Align.CENTER);
        for (double f = 0; f <= fmax + 1e-6; f += step) {
            float x = xOf(f);
            if (gridLines) c.drawLine(x, T, x, B, grid);
            c.drawText(String.format(Locale.US, "%.0f", f), x, B + 16 * d, axisText);
        }
        axisText.setTextAlign(Paint.Align.RIGHT);
        c.drawText("Hz", getWidth() - 2 * d, B + 16 * d, axisText);
        axisText.setTextAlign(Paint.Align.LEFT);
    }

    private void drawSpectrum(Canvas c) {
        if (amp == null) {
            drawMsg(c, message);
            return;
        }
        int kmax = (int) Math.min(amp.length - 1, Math.ceil(fmax / df));
        if (!logScale) {
            float m = 0;
            for (int k = 0; k <= kmax; k++) {
                if (amp[k] > m) m = amp[k];
                if (hold != null && k < hold.length && hold[k] > m) m = hold[k];
            }
            float target = Math.max(2f, m * 1.15f);
            ymax = target > ymax ? target : ymax + (target - ymax) * 0.2f;
        }
        axisText.setTextAlign(Paint.Align.RIGHT);
        if (logScale) {
            float[] vals = {0.1f, 1f, 10f, 100f, 1000f};
            for (float vv : vals) {
                float y = yOf(vv);
                c.drawLine(L, y, R, y, grid);
                c.drawText(Analyzer.mg(vv), L - 4 * d, y + 4 * d, axisText);
            }
        } else {
            for (int i = 0; i <= 4; i++) {
                float vv = ymax * i / 4f;
                float y = yOf(vv);
                c.drawLine(L, y, R, y, grid);
                c.drawText(Analyzer.mg(vv), L - 4 * d, y + 4 * d, axisText);
            }
        }
        axisText.setTextAlign(Paint.Align.LEFT);
        c.drawText("mg", 4 * d, T + 10 * d, axisText);
        drawFreqAxis(c, true);

        c.save();
        c.clipRect(L, T, R, B + 1);
        Path p = new Path();
        Path f = new Path();
        f.moveTo(xOf(0), B);
        for (int k = 0; k <= kmax; k++) {
            float x = xOf(k * df);
            float y = yOf(amp[k]);
            if (k == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
            f.lineTo(x, y);
        }
        f.lineTo(xOf(kmax * df), B);
        f.close();
        c.drawPath(f, fill);
        if (refPts != null) {
            Path rp = new Path();
            for (int i = 0; i < refPts.length; i++) {
                float x = xOf(refNyq * (i + 0.5) / refPts.length);
                float y = yOf(refPts[i]);
                if (i == 0) rp.moveTo(x, y);
                else rp.lineTo(x, y);
            }
            line.setColor(0xAAB794F6);
            line.setStrokeWidth(1.5f * d);
            c.drawPath(rp, line);
        }
        if (hold != null) {
            Path hp = new Path();
            int hm = Math.min(kmax, hold.length - 1);
            for (int k = 0; k <= hm; k++) {
                float x = xOf(k * df);
                float y = yOf(hold[k]);
                if (k == 0) hp.moveTo(x, y);
                else hp.lineTo(x, y);
            }
            line.setColor(0x88F6AD55);
            line.setStrokeWidth(1.2f * d);
            c.drawPath(hp, line);
        }
        line.setColor(0xFF4FD1C5);
        line.setStrokeWidth(2f * d);
        c.drawPath(p, line);
        c.restore();

        int shown = 0;
        for (Analyzer.Peak q : peaks) {
            if (q.f > fmax || shown >= 3) continue;
            shown++;
            float x = xOf(q.f);
            float y = yOf(q.a);
            c.drawCircle(x, y, 3.5f * d, pk);
            float ty = Math.max(T + 12 * d, y - 8 * d);
            c.drawText(String.format(Locale.US, "%.1f", q.f), x, ty, pk);
        }

        if (cursorF >= 0) {
            float x = xOf(cursorF);
            Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
            cp.setColor(0xCCFFFFFF);
            cp.setStrokeWidth(1f * d);
            c.drawLine(x, T, x, B, cp);
            int k = (int) Math.round(cursorF / df);
            if (k >= amp.length) k = amp.length - 1;
            String s = String.format(Locale.US, "%.1f Hz  %.0f rpm  %s mg", cursorF,
                    cursorF * 60, Analyzer.mg(amp[k]));
            drawLabel(c, s, x);
        }
    }

    private void drawLabel(Canvas c, String s, float x) {
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(0xFFFFFFFF);
        tp.setTextSize(12 * d);
        float w = tp.measureText(s) + 12 * d;
        float left = x + 6 * d;
        if (left + w > R) left = x - 6 * d - w;
        if (left < L) left = L;
        RectF r = new RectF(left, T + 2 * d, left + w, T + 24 * d);
        c.drawRoundRect(r, 6 * d, 6 * d, box);
        c.drawText(s, left + 6 * d, T + 18 * d, tp);
    }

    private void drawWaterfall(Canvas c) {
        if (amp == null) {
            drawMsg(c, message);
            return;
        }
        RectF dst = new RectF(L, T, R, B);
        c.drawBitmap(wfBmp, null, dst, bmpPaint);
        drawFreqAxis(c, false);
        axisText.setTextAlign(Paint.Align.RIGHT);
        c.drawText("now", L - 4 * d, T + 10 * d, axisText);
        c.drawText("-" + (WF_ROWS / 10) + " s", L - 4 * d, B, axisText);
        axisText.setTextAlign(Paint.Align.LEFT);
        if (cursorF >= 0) {
            float x = xOf(cursorF);
            Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
            cp.setColor(0xCCFFFFFF);
            c.drawLine(x, T, x, B, cp);
            drawLabel(c, String.format(Locale.US, "%.1f Hz  %.0f rpm", cursorF, cursorF * 60), x);
        }
    }

    private void drawTrace(Canvas c) {
        if (trace == null || trace[0].length < 2) {
            drawMsg(c, message);
            return;
        }
        int n = trace[0].length;
        int show = (int) Math.min(n, Math.max(20, traceFs * 3));
        int start = n - show;
        float peak = 2f;
        for (int ax = 0; ax < 3; ax++) {
            for (int i = start; i < n; i++) {
                float a = Math.abs(trace[ax][i]);
                if (a > peak) peak = a;
            }
        }
        peak *= 1.1f;
        float mid = (T + B) / 2f;
        float half = (B - T) / 2f;
        c.drawLine(L, mid, R, mid, grid);
        c.drawLine(L, T, R, T, grid);
        c.drawLine(L, B, R, B, grid);
        axisText.setTextAlign(Paint.Align.RIGHT);
        c.drawText("+" + Analyzer.mg(peak), L - 4 * d, T + 10 * d, axisText);
        c.drawText("0", L - 4 * d, mid + 4 * d, axisText);
        c.drawText("-" + Analyzer.mg(peak), L - 4 * d, B, axisText);
        axisText.setTextAlign(Paint.Align.LEFT);
        c.drawText("mg", 4 * d, T + 10 * d, axisText);
        axisText.setTextAlign(Paint.Align.CENTER);
        double secs = show / traceFs;
        for (int i = 0; i <= 3; i++) {
            float x = L + (R - L) * i / 3f;
            c.drawText(String.format(Locale.US, "-%.1f s", secs * (3 - i) / 3), x, B + 16 * d, axisText);
        }
        axisText.setTextAlign(Paint.Align.LEFT);
        c.save();
        c.clipRect(L, T, R, B);
        for (int ax = 0; ax < 3; ax++) {
            Path p = new Path();
            for (int i = 0; i < show; i++) {
                float x = L + (R - L) * i / (float) (show - 1);
                float y = mid - trace[ax][start + i] / peak * half;
                if (i == 0) p.moveTo(x, y);
                else p.lineTo(x, y);
            }
            line.setColor(TRACE_COLORS[ax]);
            line.setStrokeWidth(1.5f * d);
            c.drawPath(p, line);
        }
        c.restore();
        float lx = R - 90 * d;
        String[] names = {"X", "Y", "Z"};
        for (int ax = 0; ax < 3; ax++) {
            pk.setColor(TRACE_COLORS[ax]);
            c.drawText(names[ax], lx + ax * 28 * d, T + 14 * d, pk);
        }
        pk.setColor(0xFFF6AD55);
    }
}
