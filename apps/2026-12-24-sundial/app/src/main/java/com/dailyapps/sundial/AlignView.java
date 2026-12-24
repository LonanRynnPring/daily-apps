package com.dailyapps.sundial;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

class AlignView extends View {
    boolean has;
    double heading;       // true azimuth of the reference direction
    boolean hasTarget;
    double target;
    double tiltX, tiltY;  // degrees, bubble offsets
    String l1 = "", l2 = "", l3 = "";

    AlignView(Context c) {
        super(c);
    }

    @Override
    protected void onDraw(Canvas c) {
        float den = getResources().getDisplayMetrics().density;
        c.drawColor(0xFF12161D);
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h * 0.40f;
        float R = Math.min(w * 0.42f, h * 0.34f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * den);
        p.setColor(0xFF2C3440);
        c.drawCircle(cx, cy, R, p);
        if (has) {
            boolean aligned = hasTarget && Math.abs(Sun.wrap180(heading - target)) < 1.0;
            // rose rotated so the reference direction points up
            c.save();
            c.rotate((float) -heading, cx, cy);
            p.setTextAlign(Paint.Align.CENTER);
            for (int a = 0; a < 360; a += 10) {
                c.save();
                c.rotate(a, cx, cy);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(a % 30 == 0 ? 2 * den : den);
                p.setColor(a == 0 ? 0xFFE0452B : 0xFF5B6678);
                c.drawLine(cx, cy - R, cx, cy - R + (a % 30 == 0 ? 12 : 7) * den, p);
                if (a % 90 == 0) {
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(a == 0 ? 0xFFE0452B : 0xFFE8E4D8);
                    p.setTextSize(18 * den);
                    String s = a == 0 ? "N" : a == 90 ? "E" : a == 180 ? "S" : "W";
                    c.drawText(s, cx, cy - R + 36 * den, p);
                }
                c.restore();
            }
            if (hasTarget) {
                c.save();
                c.rotate((float) target, cx, cy);
                p.setStyle(Paint.Style.FILL);
                p.setColor(aligned ? 0xFF4CD08A : 0xFFFFB454);
                Path tri = new Path();
                tri.moveTo(cx, cy - R - 2 * den);
                tri.lineTo(cx - 9 * den, cy - R - 20 * den);
                tri.lineTo(cx + 9 * den, cy - R - 20 * den);
                tri.close();
                c.drawPath(tri, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2 * den);
                c.drawLine(cx, cy - R, cx, cy - R * 0.55f, p);
                c.restore();
            }
            c.restore();
            // fixed index
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFE8E4D8);
            Path ix = new Path();
            ix.moveTo(cx, cy - R + 4 * den);
            ix.lineTo(cx - 6 * den, cy - R + 18 * den);
            ix.lineTo(cx + 6 * den, cy - R + 18 * den);
            ix.close();
            c.drawPath(ix, p);
            // bubble
            float br = 34 * den;
            float bx = cx, by = cy + R + 54 * den;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * den);
            p.setColor(0xFF5B6678);
            c.drawCircle(bx, by, br, p);
            c.drawLine(bx - br, by, bx + br, by, p);
            c.drawLine(bx, by - br, bx, by + br, p);
            float ox = (float) Math.max(-br, Math.min(br, tiltX * br / 5.0));
            float oy = (float) Math.max(-br, Math.min(br, -tiltY * br / 5.0));
            boolean lvl = Math.hypot(tiltX, tiltY) < 0.7;
            p.setStyle(Paint.Style.FILL);
            p.setColor(lvl ? 0xFF4CD08A : 0xFFFFB454);
            c.drawCircle(bx + ox, by + oy, 9 * den, p);
        } else {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF9AA3B2);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(14 * den);
            c.drawText("No rotation sensor on this phone", cx, cy, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        float ty = cy + R + 54 * den + 34 * den + 30 * den;
        p.setColor(0xFFE8E4D8);
        p.setTextSize(20 * den);
        c.drawText(l1, cx, ty, p);
        p.setColor(0xFF9AA3B2);
        p.setTextSize(14 * den);
        c.drawText(l2, cx, ty + 24 * den, p);
        c.drawText(l3, cx, ty + 44 * den, p);
    }
}
