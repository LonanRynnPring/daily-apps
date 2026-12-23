package com.dailyapps.starhop;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Planetarium canvas: stereographic projection of the sky, free-look or sensor-driven. */
class SkyView extends View {
    interface Listener {
        void onSelect(Astro.Obj o);
    }

    static final class Hit {
        Astro.Obj o;
        float x, y;
    }

    Listener listener;
    double lat = 51.5, lon = -0.13, decl = 0;
    long timeMs = System.currentTimeMillis();
    double az0 = 180, alt0 = 40, half = 42;
    boolean live;
    final float[] rot = {1, 0, 0, 0, 1, 0, 0, 0, 1};
    boolean lines = true, names = true, grid = false, deep = true;
    double magLimit = 3.6;
    Astro.Obj selected;
    String placeLabel = "";
    double viewAz = 180, viewAlt = 40;

    private final float dp;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final double[] rx = new double[3], ry = new double[3], rz = new double[3];
    private final float[] pt = new float[2];
    private float cx, cy;
    private double scale = 1;
    private final ArrayList<Hit> hits = new ArrayList<Hit>();
    private final ScaleGestureDetector scaleDet;
    private final int slop;
    private float downX, downY, lastX, lastY;
    private boolean moved, multi;
    private final SimpleDateFormat fmt = new SimpleDateFormat("EEE d MMM  HH:mm", Locale.getDefault());

    SkyView(Context ctx) {
        super(ctx);
        dp = ctx.getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(ctx).getScaledTouchSlop();
        text.setTypeface(Typeface.DEFAULT);
        scaleDet = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                half = Math.max(4, Math.min(100, half / d.getScaleFactor()));
                invalidate();
                return true;
            }
        });
    }

    // ------------------------------------------------------------ public API

    void setTime(long ms) { timeMs = ms; invalidate(); }

    void setLocation(double la, double lo, double declination) {
        lat = la;
        lon = lo;
        decl = declination;
        invalidate();
    }

    void setLive(boolean on) {
        if (!on && live) {
            az0 = viewAz;
            alt0 = Math.max(-20, Math.min(90, viewAlt));
        }
        live = on;
        invalidate();
    }

    void setLiveMatrix(float[] m) {
        System.arraycopy(m, 0, rot, 0, 9);
        invalidate();
    }

    void setSelected(Astro.Obj o) { selected = o; invalidate(); }

    void centerOn(Astro.Obj o, double fov) {
        double[] p = Astro.posOf(o, timeMs, lat, lon);
        az0 = p[1];
        alt0 = Math.max(-20, Math.min(90, p[0]));
        half = fov;
        live = false;
        invalidate();
    }

    void allSky() {
        live = false;
        alt0 = 90;
        az0 = 180;
        half = 95;
        invalidate();
    }

    String offsetText(Astro.Obj o) {
        double[] p = Astro.posOf(o, timeMs, lat, lon);
        double dAz = Astro.norm180(p[1] - viewAz);
        double dAlt = p[0] - viewAlt;
        if (Math.abs(dAz) < 2.5 && Math.abs(dAlt) < 2.5) return "On target - it is in the middle of the view.";
        StringBuilder sb = new StringBuilder();
        if (Math.abs(dAz) >= 2.5) {
            sb.append(dAz > 0 ? "\u2192 turn right " : "\u2190 turn left ").append(Math.round(Math.abs(dAz))).append("\u00B0");
        }
        if (Math.abs(dAlt) >= 2.5) {
            if (sb.length() > 0) sb.append(",  ");
            sb.append(dAlt > 0 ? "\u2191 tilt up " : "\u2193 tilt down ").append(Math.round(Math.abs(dAlt))).append("\u00B0");
        }
        return sb.toString();
    }

    // ------------------------------------------------------------ projection

    private void computeBasis() {
        if (live) {
            double c = Math.cos(decl * Astro.RAD), s = Math.sin(decl * Astro.RAD);
            double[][] src = {{rot[0], rot[3], rot[6]}, {rot[1], rot[4], rot[7]}, {rot[2], rot[5], rot[8]}};
            double[][] dst = {rx, ry, rz};
            for (int i = 0; i < 3; i++) {
                double e = src[i][0], n = src[i][1], u = src[i][2];
                dst[i][0] = e * c + n * s;
                dst[i][1] = -e * s + n * c;
                dst[i][2] = u;
            }
        } else {
            double a = az0 * Astro.RAD, h = alt0 * Astro.RAD;
            double sa = Math.sin(a), ca = Math.cos(a), sh = Math.sin(h), ch = Math.cos(h);
            rx[0] = ca; rx[1] = -sa; rx[2] = 0;
            ry[0] = -sa * sh; ry[1] = -ca * sh; ry[2] = ch;
            rz[0] = -sa * ch; rz[1] = -ca * ch; rz[2] = -sh;
        }
        double ve = -rz[0], vn = -rz[1], vu = -rz[2];
        viewAz = Astro.norm360(Math.toDegrees(Math.atan2(ve, vn)));
        viewAlt = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, vu))));
    }

    /** Projects a horizontal direction (alt/az degrees). False when behind the view. */
    private boolean proj(double alt, double az) {
        double ca = Math.cos(alt * Astro.RAD);
        double e = Math.sin(az * Astro.RAD) * ca, n = Math.cos(az * Astro.RAD) * ca, u = Math.sin(alt * Astro.RAD);
        double dx = e * rx[0] + n * rx[1] + u * rx[2];
        double dy = e * ry[0] + n * ry[1] + u * ry[2];
        double dz = e * rz[0] + n * rz[1] + u * rz[2];
        double cosc = -dz;
        if (cosc < -0.2) return false;
        double c = Math.acos(Math.min(1.0, cosc));
        double rr = 2 * Math.tan(c / 2) * scale;
        double h = Math.hypot(dx, dy);
        if (h < 1e-9) {
            pt[0] = cx;
            pt[1] = cy;
        } else {
            pt[0] = (float) (cx + rr * dx / h);
            pt[1] = (float) (cy - rr * dy / h);
        }
        return true;
    }

    private static final double[] SKY_ALT = {6, 0, -6, -12, -18};
    private static final int[] SKY_COL = {0xFF4C86D0, 0xFF37609A, 0xFF1F2F5E, 0xFF0E1630, 0xFF050813};
    private static final int[] GND_COL = {0xFF3B4D38, 0xFF2E3B2E, 0xFF171E22, 0xFF0B0F14, 0xFF05070A};

    private static int lerpTable(double alt, int[] cols) {
        if (alt >= SKY_ALT[0]) return cols[0];
        if (alt <= SKY_ALT[4]) return cols[4];
        for (int i = 0; i < 4; i++) {
            if (alt <= SKY_ALT[i] && alt >= SKY_ALT[i + 1]) {
                double t = (SKY_ALT[i] - alt) / (SKY_ALT[i] - SKY_ALT[i + 1]);
                int a = cols[i], b = cols[i + 1];
                int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
                int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
                int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
                return 0xFF000000 | (r << 16) | (g << 8) | bl;
            }
        }
        return cols[4];
    }

    private static int tone(int c) { return Theme.tone(c); }

    private static int alphaOf(int c, double f) {
        int a = (int) (((c >>> 24) & 255) * Math.max(0, Math.min(1, f)));
        return (a << 24) | (c & 0xFFFFFF);
    }

    // ------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        cx = w / 2f;
        cy = h / 2f;
        scale = (w / 2.0) / (2 * Math.tan(Math.min(100, half) * Astro.RAD / 2));
        computeBasis();
        hits.clear();
        double jdv = Astro.jd(timeMs);
        double d = jdv - 2451543.5;

        Astro.Eq sun = Astro.body(Astro.SUN, d);
        double[] sunAA = Astro.altAz(sun.ra, sun.dec, jdv, lat, lon);
        double sunAlt = sunAA[0];

        // ground, then sky quads on top
        c.drawColor(tone(lerpTable(sunAlt, GND_COL)));
        int skyCol = tone(lerpTable(sunAlt, SKY_COL));
        path.reset();
        for (int az = 0; az < 360; az += 6) {
            for (int al = 0; al < 90; al += 10) {
                if (proj(al, az)) {
                    float x1 = pt[0], y1 = pt[1];
                    if (proj(al, az + 6)) {
                        float x2 = pt[0], y2 = pt[1];
                        if (proj(al + 10, az + 6)) {
                            float x3 = pt[0], y3 = pt[1];
                            if (proj(al + 10, az)) {
                                path.moveTo(x1, y1);
                                path.lineTo(x2, y2);
                                path.lineTo(x3, y3);
                                path.lineTo(pt[0], pt[1]);
                                path.close();
                            }
                        }
                    }
                }
            }
        }
        fill.setStyle(Paint.Style.FILL_AND_STROKE);
        fill.setStrokeWidth(1.5f);
        fill.setColor(skyCol);
        c.drawPath(path, fill);
        fill.setStyle(Paint.Style.FILL);

        // horizon line
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.5f * dp);
        stroke.setColor(tone(0x66BBD0FF));
        drawCurveAlt(c, 0);

        double vis = sunAlt >= 0 ? 0.30 : Math.min(1.0, 0.30 + (-sunAlt) / 12.0 * 0.70);

        if (grid) {
            stroke.setStrokeWidth(1f);
            stroke.setColor(tone(alphaOf(0x6690A8D8, 0.5)));
            drawCurveAlt(c, 30);
            drawCurveAlt(c, 60);
            for (int az = 0; az < 360; az += 45) drawMeridian(c, az);
        }

        // stars
        int ns = Astro.STARS.size();
        float[] sx = new float[ns], sy = new float[ns];
        boolean[] sv = new boolean[ns];
        double[] salt = new double[ns];
        for (int i = 0; i < ns; i++) {
            Astro.Obj o = Astro.STARS.get(i);
            double[] e = Astro.eqOf(o, d);
            double[] aa = Astro.altAz(e[0], e[1], jdv, lat, lon);
            salt[i] = aa[0];
            if (aa[0] > -4 && proj(aa[0], aa[1])) {
                sv[i] = true;
                sx[i] = pt[0];
                sy[i] = pt[1];
            }
        }

        if (lines) {
            stroke.setStrokeWidth(1.2f * dp);
            stroke.setColor(tone(alphaOf(0x887FA0D8, vis)));
            text.setTextSize(11 * dp);
            text.setFakeBoldText(false);
            text.setTextAlign(Paint.Align.CENTER);
            for (Astro.Constellation k : Astro.CONSTELLATIONS) {
                float mx = 0, my = 0;
                int cnt = 0;
                for (int[] chain : k.chains) {
                    for (int j = 0; j < chain.length; j++) {
                        int s = chain[j];
                        if (sv[s] && salt[s] > -2) {
                            mx += sx[s];
                            my += sy[s];
                            cnt++;
                            if (j > 0 && sv[chain[j - 1]] && salt[chain[j - 1]] > -2) {
                                c.drawLine(sx[chain[j - 1]], sy[chain[j - 1]], sx[s], sy[s], stroke);
                            }
                        }
                    }
                }
                if (cnt >= 3 && names && half < 75) {
                    text.setColor(tone(alphaOf(0xAA8FA8E0, vis)));
                    c.drawText(k.name, mx / cnt, my / cnt + 22 * dp, text);
                }
            }
        }

        // deep sky
        if (deep) {
            text.setTextSize(11 * dp);
            text.setTextAlign(Paint.Align.LEFT);
            for (Astro.Obj o : Astro.DEEP) {
                double[] e = Astro.eqOf(o, d);
                double[] aa = Astro.altAz(e[0], e[1], jdv, lat, lon);
                if (aa[0] > -1 && proj(aa[0], aa[1])) {
                    float x = pt[0], y = pt[1];
                    stroke.setStrokeWidth(1.4f * dp);
                    stroke.setColor(tone(alphaOf(0xFF7FE0C8, vis)));
                    rect.set(x - 5 * dp, y - 5 * dp, x + 5 * dp, y + 5 * dp);
                    c.drawOval(rect, stroke);
                    text.setColor(tone(alphaOf(0xFF7FE0C8, vis)));
                    c.drawText(o.name, x + 8 * dp, y + 4 * dp, text);
                    addHit(o, x, y);
                }
            }
        }

        // stars drawn
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(11 * dp);
        double nameLimit = half > 60 ? 1.6 : (half > 30 ? 2.3 : 4.5);
        for (int i = 0; i < ns; i++) {
            Astro.Obj o = Astro.STARS.get(i);
            if (!sv[i] || salt[i] < -1 || o.mag > magLimit) continue;
            double mag = o.mag;
            float r = (float) Math.max(0.9, Math.min(7.0, 1.0 + (4.2 - mag) * 0.95)) * dp;
            int col = Astro.starColor(o.cls);
            if (mag < 1.6) {
                fill.setColor(tone(alphaOf(col, 0.18 * vis)));
                c.drawCircle(sx[i], sy[i], r * 2.4f, fill);
            }
            fill.setColor(tone(alphaOf(col, vis)));
            c.drawCircle(sx[i], sy[i], r, fill);
            if (names && mag <= nameLimit) {
                text.setColor(tone(alphaOf(0xFFD6DEF2, vis * 0.9)));
                c.drawText(o.name, sx[i] + r + 3 * dp, sy[i] + 4 * dp, text);
            }
            addHit(o, sx[i], sy[i]);
        }

        // planets
        text.setTextSize(12 * dp);
        for (int id = 2; id < 9; id++) {
            Astro.Eq q = Astro.body(id, d);
            double[] aa = Astro.altAz(q.ra, q.dec, jdv, lat, lon);
            if (aa[0] < -1 || !proj(aa[0], aa[1])) continue;
            float x = pt[0], y = pt[1];
            float r = (float) Math.max(3.0, Math.min(8.5, 3.6 + (1.5 - q.mag) * 0.9)) * dp;
            if (q.mag < 0) {
                fill.setColor(tone(alphaOf(Astro.BODY_COLORS[id], 0.2)));
                c.drawCircle(x, y, r * 2.2f, fill);
            }
            fill.setColor(tone(Astro.BODY_COLORS[id]));
            c.drawCircle(x, y, r, fill);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(1f * dp);
            stroke.setColor(tone(0xAAFFFFFF));
            c.drawCircle(x, y, r + 2 * dp, stroke);
            text.setColor(tone(Astro.BODY_COLORS[id]));
            c.drawText(Astro.BODY_NAMES[id], x + r + 5 * dp, y + 4 * dp, text);
            addHit(Astro.BODIES[id], x, y);
        }

        // moon
        {
            Astro.Eq q = Astro.body(Astro.MOON, d);
            double[] aa = Astro.altAz(q.ra, q.dec, jdv, lat, lon);
            aa[0] -= Astro.parallax(q.dist) * Math.cos(aa[0] * Astro.RAD);
            if (aa[0] > -2 && proj(aa[0], aa[1])) {
                float x = pt[0], y = pt[1];
                drawMoon(c, x, y, 11 * dp, q.illum, q.waxing);
                text.setColor(tone(0xFFEFEFE6));
                c.drawText("Moon", x + 15 * dp, y + 4 * dp, text);
                addHit(Astro.BODIES[Astro.MOON], x, y);
            }
        }

        // sun
        if (sunAlt > -3 && proj(sunAlt, sunAA[1])) {
            float x = pt[0], y = pt[1];
            fill.setColor(tone(0x33FFD54F));
            c.drawCircle(x, y, 26 * dp, fill);
            fill.setColor(tone(0x55FFD54F));
            c.drawCircle(x, y, 18 * dp, fill);
            fill.setColor(tone(0xFFFFD54F));
            c.drawCircle(x, y, 11 * dp, fill);
            text.setColor(tone(0xFFFFE9A0));
            c.drawText("Sun", x + 16 * dp, y + 4 * dp, text);
            addHit(Astro.BODIES[Astro.SUN], x, y);
        }

        // cardinal directions
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(14 * dp);
        text.setFakeBoldText(true);
        String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        for (int i = 0; i < 8; i++) {
            if (proj(i % 2 == 0 ? 3.5 : 2.5, i * 45)) {
                text.setColor(tone(i % 2 == 0 ? 0xFFFFD08A : 0x99FFD08A));
                c.drawText(dirs[i], pt[0], pt[1], text);
            }
        }
        text.setFakeBoldText(false);

        // selection ring and pointer arrow
        if (selected != null) {
            double[] p = Astro.posOf(selected, timeMs, lat, lon);
            boolean on = false;
            if (proj(p[0], p[1])) {
                float x = pt[0], y = pt[1];
                if (x > 0 && x < w && y > 0 && y < h) {
                    on = true;
                    stroke.setStyle(Paint.Style.STROKE);
                    stroke.setStrokeWidth(2f * dp);
                    stroke.setColor(tone(0xFFFFFFFF));
                    c.drawCircle(x, y, 17 * dp, stroke);
                    stroke.setStrokeWidth(1f * dp);
                    c.drawLine(x - 24 * dp, y, x - 19 * dp, y, stroke);
                    c.drawLine(x + 19 * dp, y, x + 24 * dp, y, stroke);
                    c.drawLine(x, y - 24 * dp, x, y - 19 * dp, stroke);
                    c.drawLine(x, y + 19 * dp, x, y + 24 * dp, stroke);
                }
            }
            if (!on) drawArrow(c, p, w, h);
        }

        if (live) {
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(1.5f * dp);
            stroke.setColor(tone(0xAAFF8A80));
            c.drawCircle(cx, cy, 9 * dp, stroke);
            c.drawLine(cx - 16 * dp, cy, cx - 9 * dp, cy, stroke);
            c.drawLine(cx + 9 * dp, cy, cx + 16 * dp, cy, stroke);
            c.drawLine(cx, cy - 16 * dp, cx, cy - 9 * dp, stroke);
            c.drawLine(cx, cy + 9 * dp, cx, cy + 16 * dp, stroke);
        }

        // overlay text
        text.setFakeBoldText(false);
        text.setTextSize(12 * dp);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(tone(0xDDFFFFFF));
        text.setShadowLayer(3 * dp, 0, 0, 0xFF000000);
        c.drawText(fmt.format(new Date(timeMs)) + (placeLabel.length() > 0 ? "  \u00B7  " + placeLabel : ""),
                10 * dp, 18 * dp, text);
        text.setTextAlign(Paint.Align.RIGHT);
        c.drawText((live ? "LIVE  " : "") + String.format(Locale.US, "Az %.0f\u00B0 %s  Alt %.0f\u00B0",
                viewAz, Astro.compass(viewAz), viewAlt), w - 10 * dp, 18 * dp, text);
        text.setShadowLayer(0, 0, 0, 0);
    }

    private void addHit(Astro.Obj o, float x, float y) {
        Hit h = new Hit();
        h.o = o;
        h.x = x;
        h.y = y;
        hits.add(h);
    }

    private void drawCurveAlt(Canvas c, double alt) {
        boolean prev = false;
        float px = 0, py = 0;
        for (int az = 0; az <= 360; az += 4) {
            boolean v = proj(alt, az);
            if (v && prev) c.drawLine(px, py, pt[0], pt[1], stroke);
            prev = v;
            px = pt[0];
            py = pt[1];
        }
    }

    private void drawMeridian(Canvas c, double az) {
        boolean prev = false;
        float px = 0, py = 0;
        for (int al = 0; al <= 90; al += 5) {
            boolean v = proj(al, az);
            if (v && prev) c.drawLine(px, py, pt[0], pt[1], stroke);
            prev = v;
            px = pt[0];
            py = pt[1];
        }
    }

    private void drawArrow(Canvas c, double[] p, int w, int h) {
        double ca = Math.cos(p[0] * Astro.RAD);
        double e = Math.sin(p[1] * Astro.RAD) * ca, n = Math.cos(p[1] * Astro.RAD) * ca, u = Math.sin(p[0] * Astro.RAD);
        double dx = e * rx[0] + n * rx[1] + u * rx[2];
        double dy = e * ry[0] + n * ry[1] + u * ry[2];
        double len = Math.hypot(dx, dy);
        if (len < 1e-6) {
            dx = 0;
            dy = -1;
            len = 1;
        }
        dx /= len;
        dy /= len;
        float rad = Math.min(w, h) / 2f - 34 * dp;
        float ax = (float) (cx + dx * rad), ay = (float) (cy - dy * rad);
        float ang = (float) Math.atan2(-dy, dx);
        path.reset();
        float s = 13 * dp;
        path.moveTo(ax + (float) Math.cos(ang) * s, ay + (float) Math.sin(ang) * s);
        path.lineTo(ax + (float) Math.cos(ang + 2.5) * s, ay + (float) Math.sin(ang + 2.5) * s);
        path.lineTo(ax + (float) Math.cos(ang - 2.5) * s, ay + (float) Math.sin(ang - 2.5) * s);
        path.close();
        fill.setColor(tone(0xFFFFD08A));
        c.drawPath(path, fill);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(11 * dp);
        text.setColor(tone(0xFFFFD08A));
        c.drawText(selected.name, ax - (float) Math.cos(ang) * 6 * dp, ay - (float) Math.sin(ang) * 6 * dp - 14 * dp + 14 * dp * (dy > 0 ? 2 : 0), text);
    }

    private void drawMoon(Canvas c, float x, float y, float r, double illum, boolean waxing) {
        if (illum > 0.9) {
            fill.setColor(tone(0x22FFFFF0));
            c.drawCircle(x, y, r * 1.8f, fill);
        }
        fill.setColor(tone(0xFF2B3042));
        c.drawCircle(x, y, r, fill);
        c.save();
        if (!waxing) c.scale(-1f, 1f, x, y);
        double k = Math.max(0, Math.min(1, illum));
        float rxo = (float) (r * Math.abs(1 - 2 * k));
        path.reset();
        path.moveTo(x, y - r);
        rect.set(x - r, y - r, x + r, y + r);
        path.arcTo(rect, -90, 180);
        RectF oval = new RectF(x - rxo, y - r, x + rxo, y + r);
        if (k > 0.5) path.arcTo(oval, 90, 180);
        else path.arcTo(oval, 90, -180);
        path.close();
        fill.setColor(tone(0xFFF0EEE0));
        c.drawPath(path, fill);
        c.restore();
    }

    // ------------------------------------------------------------ touch

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        scaleDet.onTouchEvent(ev);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = ev.getX();
                downY = lastY = ev.getY();
                moved = false;
                multi = false;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                multi = true;
                break;
            case MotionEvent.ACTION_MOVE:
                if (ev.getPointerCount() == 1 && !multi) {
                    float dx = ev.getX() - lastX, dy = ev.getY() - lastY;
                    if (Math.hypot(ev.getX() - downX, ev.getY() - downY) > slop) moved = true;
                    if (moved && !live) pan(dx, dy);
                    lastX = ev.getX();
                    lastY = ev.getY();
                }
                break;
            case MotionEvent.ACTION_UP:
                if (!moved && !multi) tap(ev.getX(), ev.getY());
                break;
            default:
                break;
        }
        return true;
    }

    private void pan(float dx, float dy) {
        double dpp = (Math.min(100, half) * 2.0) / Math.max(1, getWidth());
        az0 = Astro.norm360(az0 - dx * dpp / Math.max(0.25, Math.cos(alt0 * Astro.RAD)));
        alt0 = Math.max(-20, Math.min(90, alt0 + dy * dpp));
        invalidate();
    }

    private void tap(float x, float y) {
        Astro.Obj best = null;
        double bd = 44 * dp;
        for (Hit h : hits) {
            double dist = Math.hypot(h.x - x, h.y - y) + Math.max(0, h.o.mag) * 1.5 * dp;
            if (dist < bd) {
                bd = dist;
                best = h.o;
            }
        }
        selected = best;
        invalidate();
        if (listener != null) listener.onSelect(best);
    }
}
