package com.dailyapps.clinometer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.view.View;
import java.util.Locale;

public class DiagramView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean valid = false;
    private double d, topY, baseY, eye, topA, baseA;
    private boolean hasBase;
    private String hLabel = "", dLabel = "";

    public DiagramView(Context c) { super(c); }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    public void set(double dist, double topYv, double baseYv, double eyeDrop, double topAngle,
                    double baseAngle, boolean baseKnown, String heightLabel, String distLabel) {
        valid = dist > 0;
        d = dist; topY = topYv; baseY = baseYv; eye = Math.max(0, eyeDrop);
        topA = topAngle; baseA = baseAngle; hasBase = baseKnown;
        hLabel = heightLabel; dLabel = distLabel;
        invalidate();
    }

    public void clear() { valid = false; invalidate(); }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        p.setStyle(Paint.Style.FILL);
        if (!valid) {
            p.setColor(0xFF6A7788);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(dp(13));
            c.drawText("Diagram appears once the numbers are complete", w / 2, h / 2, p);
            return;
        }
        float m = dp(26), rightRes = dp(86);
        double yMin = Math.min(Math.min(-eye, baseY), 0);
        double yMax = Math.max(topY, 0);
        double spanY = Math.max(yMax - yMin, d * 0.05);
        double availW = w - m - rightRes, availH = h - 2 * m - dp(14);
        double s = Math.min(availW / d, availH / spanY);
        float ox = m + (float) ((availW - d * s) / 2.0);
        float bottom = h - m - dp(8);

        float ex = ox, ey = bottom - (float) ((0 - yMin) * s);
        float fx = ox, fy = bottom - (float) ((-eye - yMin) * s);
        float bx = ox + (float) (d * s), by = bottom - (float) ((baseY - yMin) * s);
        float tx = bx, ty = bottom - (float) ((topY - yMin) * s);

        // horizon (eye level)
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(1));
        p.setColor(0xFF4A586A);
        p.setPathEffect(new DashPathEffect(new float[]{dp(6), dp(5)}, 0));
        c.drawLine(ex, ey, bx + dp(10), ey, p);
        p.setPathEffect(null);

        // ground
        p.setStrokeWidth(dp(3));
        p.setColor(0xFF4CD08A);
        c.drawLine(fx - dp(10), fy, bx + dp(10), by, p);

        // sight lines
        p.setStrokeWidth(dp(2));
        p.setColor(0xFF4DA3FF);
        c.drawLine(ex, ey, tx, ty, p);
        p.setColor(0xFF4CD08A);
        p.setPathEffect(new DashPathEffect(new float[]{dp(4), dp(4)}, 0));
        c.drawLine(ex, ey, bx, by, p);
        p.setPathEffect(null);

        // object
        p.setStrokeWidth(dp(6));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xFFB07A4A);
        c.drawLine(bx, by, tx, ty, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF6FBF73);
        c.drawCircle(tx, ty, dp(7), p);

        // observer
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(3));
        p.setColor(0xFFE8EDF2);
        c.drawLine(fx, fy, ex, ey, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(ex, ey - dp(1), dp(5), p);

        // labels
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(dp(12));
        p.setColor(0xFF4DA3FF);
        c.drawText(String.format(Locale.US, "%+.1f\u00B0", topA), ex + dp(24), ey - dp(6), p);
        if (hasBase) {
            p.setColor(0xFF4CD08A);
            c.drawText(String.format(Locale.US, "%+.1f\u00B0", baseA), ex + dp(24), ey + dp(16), p);
        }
        p.setTextSize(dp(14));
        p.setColor(0xFFFFB300);
        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        c.drawText(hLabel, bx + dp(12), (ty + by) / 2f + dp(5), p);
        p.setTypeface(android.graphics.Typeface.DEFAULT);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(dp(12));
        p.setColor(0xFF8A97A6);
        c.drawText(dLabel, (ex + bx) / 2f, h - dp(6), p);
    }
}
