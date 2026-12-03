package com.dailyapps.pacelab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Bar chart of split paces: taller = faster, coloured against the average. */
final class PaceBandView extends View {
    private double[] paces = new double[0]; // seconds per metre for each split
    private double[] lengths = new double[0]; // metres in each split
    private double avg;
    private String fastLabel = "", slowLabel = "", avgLabel = "";
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();

    PaceBandView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Ui.dp(c, 1.5f));
        line.setColor(0xCCFFFFFF);
        line.setPathEffect(new DashPathEffect(new float[]{Ui.dp(c, 5), Ui.dp(c, 4)}, 0));
        txt.setTextSize(Ui.dp(c, 11));
        txt.setColor(Ui.DIM);
    }

    void setData(double[] paces, double[] lengths, double avg,
                 String fast, String slow, String avgText) {
        this.paces = paces;
        this.lengths = lengths;
        this.avg = avg;
        this.fastLabel = fast;
        this.slowLabel = slow;
        this.avgLabel = avgText;
        invalidate();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w, Ui.dp(getContext(), 150));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        float top = Ui.dp(getContext(), 18);
        float bottom = h - Ui.dp(getContext(), 4);
        if (paces.length == 0) {
            canvas.drawText("No splits yet", 0, h / 2f, txt);
            return;
        }
        double min = Double.MAX_VALUE, max = 0, total = 0;
        for (int i = 0; i < paces.length; i++) {
            min = Math.min(min, paces[i]);
            max = Math.max(max, paces[i]);
            total += lengths[i];
        }
        double range = max - min;
        if (range < avg * 0.02) {
            // keep tiny differences from looking dramatic
            double mid = (max + min) / 2;
            min = mid - avg * 0.01;
            max = mid + avg * 0.01;
            range = max - min;
        }
        float gap = paces.length > 30 ? 1 : Ui.dp(getContext(), 2);
        float x = 0;
        float span = bottom - top;
        for (int i = 0; i < paces.length; i++) {
            float bw = (float) (lengths[i] / total * w);
            double frac = (max - paces[i]) / range; // 1 = fastest
            float bh = (float) (span * (0.3 + 0.7 * frac));
            r.set(x + gap / 2, bottom - bh, x + bw - gap / 2, bottom);
            bar.setColor(paces[i] <= avg + 1e-9 ? Ui.ACCENT : Ui.ORANGE);
            canvas.drawRoundRect(r, Ui.dp(getContext(), 3), Ui.dp(getContext(), 3), bar);
            x += bw;
        }
        double af = (max - avg) / range;
        float ay = (float) (bottom - span * (0.3 + 0.7 * af));
        path.reset();
        path.moveTo(0, ay);
        path.lineTo(w, ay);
        canvas.drawPath(path, line);

        txt.setColor(Ui.ACCENT);
        canvas.drawText("fastest " + fastLabel, 0, txt.getTextSize(), txt);
        txt.setColor(Ui.ORANGE);
        String s = "slowest " + slowLabel;
        canvas.drawText(s, w - txt.measureText(s), txt.getTextSize(), txt);
        txt.setColor(Ui.TEXT);
        String av = "avg " + avgLabel;
        canvas.drawText(av, (w - txt.measureText(av)) / 2f, txt.getTextSize(), txt);
    }
}
