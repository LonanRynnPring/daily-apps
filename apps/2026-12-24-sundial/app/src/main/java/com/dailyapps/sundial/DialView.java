package com.dailyapps.sundial;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

class DialView extends View {
    Dial d;
    Dial.Live live;

    DialView(Context c) {
        super(c);
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(0xFF12161D);
        if (d == null) return;
        if (!d.ok) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xFFFFB454);
            p.setTextSize(getResources().getDisplayMetrics().density * 15);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText("Cannot draw this dial", getWidth() / 2f, getHeight() / 2f, p);
            p.setColor(0xFF9AA3B2);
            p.setTextSize(getResources().getDisplayMetrics().density * 12);
            String[] parts = wrap(d.warn, 38);
            for (int i = 0; i < parts.length; i++)
                c.drawText(parts[i], getWidth() / 2f, getHeight() / 2f + (i + 1) * p.getTextSize() * 1.4f, p);
            return;
        }
        float pad = getResources().getDisplayMetrics().density * 8;
        float sc = Math.min((getWidth() - 2 * pad) / (float) d.plateW, (getHeight() - 2 * pad) / (float) d.plateH);
        float x0 = (getWidth() - (float) d.plateW * sc) / 2f;
        float y0 = (getHeight() - (float) d.plateH * sc) / 2f;
        draw(c, d, live, sc, x0, y0, false);
    }

    static String[] wrap(String s, int w) {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        String[] words = s.split(" ");
        StringBuilder cur = new StringBuilder();
        for (String wd : words) {
            if (cur.length() + wd.length() + 1 > w && cur.length() > 0) {
                out.add(cur.toString());
                cur.setLength(0);
            }
            if (cur.length() > 0) cur.append(' ');
            cur.append(wd);
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out.toArray(new String[0]);
    }

    static final String[] ROMAN = {"XII", "I", "II", "III", "IIII", "V", "VI", "VII", "VIII", "IX", "X", "XI"};

    /** Draws the dial plate in millimetre units, scale = pixels per mm. */
    static void draw(Canvas c, Dial d, Dial.Live live, float scale, float x0, float y0, boolean print) {
        int save = c.save();
        c.translate(x0, y0);
        c.scale(scale, scale);
        float W = (float) d.plateW, H = (float) d.plateH;
        float ox = (float) d.ox, oy = (float) d.oy;
        int ink = print ? 0xFF000000 : 0xFF3B2F1E;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // plate
        p.setStyle(Paint.Style.FILL);
        p.setColor(print ? 0xFFFFFFFF : 0xFFEFE3C2);
        RectF r = new RectF(0, 0, W, H);
        c.drawRoundRect(r, 4, 4, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.5f);
        p.setColor(ink);
        c.drawRoundRect(r, 4, 4, p);
        int cs = c.save();
        c.clipRect(0, 0, W, H);

        p.setStrokeCap(Paint.Cap.ROUND);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(ink);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        tp.setTextSize(6.5f);
        // hour lines
        for (int i = 0; i < d.cnt; i++) {
            if (!d.valid[i]) continue;
            float ddx = (float) d.dx[i], ddy = (float) d.dy[i];
            float tm = (float) d.rim(ddx, ddy);
            if (tm < 3) continue;
            p.setColor(ink);
            if (i % 4 == 0) {
                p.setStrokeWidth(0.7f);
                c.drawLine(ox, oy, ox + ddx * tm, oy + ddy * tm, p);
            } else if (d.half && i % 4 == 2) {
                p.setStrokeWidth(0.4f);
                c.drawLine(ox + ddx * tm * 0.55f, oy + ddy * tm * 0.55f, ox + ddx * tm, oy + ddy * tm, p);
            } else if (d.half) {
                p.setStrokeWidth(0.3f);
                c.drawLine(ox + ddx * (tm - 3.5f), oy + ddy * (tm - 3.5f), ox + ddx * tm, oy + ddy * tm, p);
            }
        }
        // numerals
        for (int i = 0; i < d.cnt; i++) {
            if (!d.valid[i] || i % 4 != 0) continue;
            float ddx = (float) d.dx[i], ddy = (float) d.dy[i];
            float tm = (float) d.rim(ddx, ddy);
            if (tm < 22) continue;
            int hr = (int) Math.round(d.tt[i]) % 24;
            int h12 = hr % 12;
            String lbl = d.roman ? ROMAN[h12] : String.valueOf(h12 == 0 ? 12 : h12);
            float cx = ox + ddx * (tm - 8.5f), cy = oy + ddy * (tm - 8.5f);
            tp.setTextSize(d.roman ? 5.5f : 6.5f);
            Paint.FontMetrics fm = tp.getFontMetrics();
            c.drawText(lbl, cx, cy - (fm.ascent + fm.descent) / 2f, tp);
        }
        // gnomon footprint / rod
        p.setStyle(Paint.Style.STROKE);
        p.setColor(ink);
        if (d.type == 2) {
            p.setStrokeWidth(0.8f);
            c.drawCircle(ox, oy, 3.5f, p);
            c.drawCircle(ox, oy, 0.8f, p);
        } else {
            p.setStrokeWidth(1.0f);
            p.setPathEffect(new DashPathEffect(new float[]{3f, 2f}, 0));
            float bx = ox + (float) (d.sub2[0] * d.gB), by = oy + (float) (d.sub2[1] * d.gB);
            c.drawLine(ox, oy, bx, by, p);
            p.setPathEffect(null);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(ox, oy, 1.6f, p);
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setColor(ink);
            sp.setTextSize(3.2f);
            sp.setTextAlign(Paint.Align.CENTER);
            c.drawText("gnomon base", (ox + bx) / 2f + (float) (-d.sub2[1] * 5), (oy + by) / 2f + (float) (d.sub2[0] * 5), sp);
        }

        // live shadow
        if (!print && live != null && live.lit) {
            double nu = Sun.dot(d.n, d.u);
            double ns = Sun.dot(d.n, live.s);
            double[] T = {d.u[0] * d.styleLen, d.u[1] * d.styleLen, d.u[2] * d.styleLen};
            double k = Sun.dot(d.n, T) / ns;
            double[] Tp = {T[0] - k * live.s[0], T[1] - k * live.s[1], T[2] - k * live.s[2]};
            double[] t2 = d.to2(Tp);
            float tx = ox + (float) t2[0], ty = oy + (float) t2[1];
            Path path = new Path();
            path.moveTo(ox, oy);
            if (d.type != 2) {
                path.lineTo(ox + (float) (d.sub2[0] * d.gB), oy + (float) (d.sub2[1] * d.gB));
            }
            path.lineTo(tx, ty);
            path.close();
            Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
            sh.setStyle(Paint.Style.FILL);
            sh.setColor(0x80201830);
            if (d.type != 2) c.drawPath(path, sh);
            Paint rl = new Paint(Paint.ANTI_ALIAS_FLAG);
            rl.setStyle(Paint.Style.STROKE);
            rl.setStrokeWidth(0.9f);
            rl.setColor(0xFFE0452B);
            rl.setStrokeCap(Paint.Cap.ROUND);
            float len = (float) Math.hypot(tx - ox, ty - oy);
            if (len > 0.1f) {
                float ux = (tx - ox) / len, uy = (ty - oy) / len;
                float rim = (float) d.rim(ux, uy);
                c.drawLine(ox, oy, ox + ux * Math.max(rim, len), oy + uy * Math.max(rim, len), rl);
            }
        }
        c.restoreToCount(cs);
        c.restoreToCount(save);
    }
}
