package com.dailyapps.clinometer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import java.util.Locale;

public class ClinoView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private double angle = 0;
    private double markA = Double.NaN, markB = Double.NaN;
    private boolean held = false;

    public ClinoView(Context c) { super(c); }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    public void setAngle(double a) { angle = a; invalidate(); }

    public void setMarks(double top, double base, boolean isHeld) {
        markA = top; markB = base; held = isHeld; invalidate();
    }

    private float px(float cx, float r, double deg) { return (float) (cx + r * Math.cos(Math.toRadians(deg))); }
    private float py(float cy, float r, double deg) { return (float) (cy - r * Math.sin(Math.toRadians(deg))); }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float cx = dp(20), cy = h / 2f;
        float r = h / 2f - dp(22);
        if (r < dp(30)) r = dp(30);

        // wedge between horizon and needle
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x33FFB300);
        rect.set(cx - r, cy - r, cx + r, cy + r);
        float sweep = (float) -angle;
        c.drawArc(rect, 0, sweep, true, p);

        // outer arc
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(2));
        p.setColor(0xFF3A4757);
        c.drawArc(rect, -90, 180, false, p);
        c.drawLine(cx, cy - r, cx, cy + r, p);

        // ticks
        p.setTextSize(dp(10));
        p.setTextAlign(Paint.Align.CENTER);
        for (int a = -90; a <= 90; a += 5) {
            boolean big = a % 30 == 0;
            boolean mid = a % 10 == 0;
            float len = big ? dp(12) : (mid ? dp(8) : dp(5));
            p.setColor(big ? 0xFFE8EDF2 : 0xFF6A7788);
            p.setStrokeWidth(big ? dp(2) : dp(1));
            c.drawLine(px(cx, r, a), py(cy, r, a), px(cx, r - len, a), py(cy, r - len, a), p);
            if (big) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF8A97A6);
                c.drawText(String.valueOf(Math.abs(a)), px(cx, r - dp(24), a), py(cy, r - dp(24), a) + dp(4), p);
                p.setStyle(Paint.Style.STROKE);
            }
        }

        // horizon line
        p.setColor(0xFF4A586A);
        p.setStrokeWidth(dp(1));
        c.drawLine(cx, cy, cx + r + dp(8), cy, p);

        // marks
        p.setStyle(Paint.Style.FILL);
        if (!Double.isNaN(markA)) {
            p.setColor(0xFF4DA3FF);
            c.drawCircle(px(cx, r + dp(2), clampA(markA)), py(cy, r + dp(2), clampA(markA)), dp(5), p);
        }
        if (!Double.isNaN(markB)) {
            p.setColor(0xFF4CD08A);
            c.drawCircle(px(cx, r + dp(2), clampA(markB)), py(cy, r + dp(2), clampA(markB)), dp(5), p);
        }

        // needle
        double na = clampA(angle);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFFFFB300);
        p.setStrokeWidth(dp(4));
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(cx, cy, px(cx, r - dp(2), na), py(cy, r - dp(2), na), p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, dp(7), p);

        // readout
        float tx = cx + r + dp(22);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setColor(0xFFE8EDF2);
        p.setTextSize(dp(40));
        c.drawText(String.format(Locale.US, "%+.1f\u00B0", angle), tx, cy - dp(2), p);
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(dp(16));
        p.setColor(0xFF8A97A6);
        double pct = Math.tan(Math.toRadians(Math.max(-89.5, Math.min(89.5, angle)))) * 100.0;
        c.drawText(String.format(Locale.US, "grade %+.1f %%", pct), tx, cy + dp(22), p);
        if (held) {
            p.setColor(0xFFFFB300);
            c.drawText("HELD", tx, cy + dp(44), p);
        } else if (Math.abs(angle) < 0.3) {
            p.setColor(0xFF4CD08A);
            c.drawText("level", tx, cy + dp(44), p);
        }
    }

    private double clampA(double a) { return Math.max(-90, Math.min(90, a)); }
}
