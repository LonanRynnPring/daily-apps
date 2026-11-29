package com.dailyapps.photowall;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.Random;

/** Draws a wall scene. World units are mm, y up from the floor; X()/Y() map to pixels. */
public class Painter {

    // ---------------------------------------------------------------- frame styles
    public static final String[] STYLE_NAMES = {
            "Thin black", "Gallery black", "White", "Oak", "Walnut", "Gold ornate", "Silver", "Canvas wrap", "Float frame", "Red lacquer"
    };
    private static final double[] STYLE_W = {12, 28, 28, 32, 38, 60, 24, 0, 16, 30};
    private static final int[] STYLE_C = {
            0xFF1C1C1C, 0xFF222222, 0xFFF4F3EF, 0xFFC59D6E, 0xFF5B3B27, 0xFFC9A14A, 0xFFB7BBC0, 0xFF000000, 0xFF1C1C1C, 0xFFA8322C
    };
    public static final int CANVAS = 7, FLOAT = 8, GOLD = 5;

    public static int styleColor(int s) { return STYLE_C[clampStyle(s)]; }
    public static double styleWidth(int s) { return STYLE_W[clampStyle(s)]; }
    private static int clampStyle(int s) { return Math.max(0, Math.min(STYLE_NAMES.length - 1, s)); }

    // ---------------------------------------------------------------- filters
    public static final String[] FILTER_NAMES = {"Original", "Black & white", "Sepia", "Warm", "Cool", "Faded"};
    private static ColorMatrixColorFilter[] filters;

    private static ColorMatrixColorFilter filter(int i) {
        if (filters == null) {
            filters = new ColorMatrixColorFilter[FILTER_NAMES.length];
            ColorMatrix bw = new ColorMatrix();
            bw.setSaturation(0);
            ColorMatrix sepia = new ColorMatrix();
            sepia.setSaturation(0);
            ColorMatrix tint = new ColorMatrix();
            tint.setScale(1.07f, 0.95f, 0.78f, 1f);
            sepia.postConcat(tint);
            ColorMatrix warm = new ColorMatrix();
            warm.setScale(1.08f, 1.0f, 0.88f, 1f);
            ColorMatrix cool = new ColorMatrix();
            cool.setScale(0.92f, 1.0f, 1.1f, 1f);
            ColorMatrix faded = new ColorMatrix(new float[]{
                    0.78f, 0.08f, 0.04f, 0, 30,
                    0.06f, 0.8f, 0.06f, 0, 28,
                    0.04f, 0.08f, 0.74f, 0, 34,
                    0, 0, 0, 1, 0});
            ColorMatrix sat = new ColorMatrix();
            sat.setSaturation(0.75f);
            faded.preConcat(sat);
            filters[1] = new ColorMatrixColorFilter(bw);
            filters[2] = new ColorMatrixColorFilter(sepia);
            filters[3] = new ColorMatrixColorFilter(warm);
            filters[4] = new ColorMatrixColorFilter(cool);
            filters[5] = new ColorMatrixColorFilter(faded);
        }
        if (i <= 0 || i >= filters.length) return null;
        return filters[i];
    }

    // ---------------------------------------------------------------- paints
    private final Context ctx;
    private final float dp;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rf = new RectF();

    /** px per mm and origin. */
    public float s = 1, ox = 0, oy = 0;
    public boolean editing = true;

    public Painter(Context c) {
        ctx = c;
        dp = c.getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    public float X(double mm) { return (float) (ox + mm * s); }
    public float Y(double mm) { return (float) (oy - mm * s); }

    /** Sets the transform so the wall (plus a strip of floor) fits the given box. */
    public void fit(Wall w, float width, float height, float pad) {
        double floor = w.showRoom() && w.floor != Wall.FLOOR_NONE ? 350 : (w.showRoom() ? 120 : 0);
        double rw = w.wallW, rh = w.wallH + floor;
        s = (float) Math.min((width - 2 * pad) / rw, (height - 2 * pad) / rh);
        ox = (float) (width / 2 - w.wallW / 2 * s);
        oy = (float) (height / 2 + (rh / 2 - floor) * s);
    }

    // ---------------------------------------------------------------- scene
    public void drawScene(Canvas c, Wall w, int selected, int width, int height) {
        drawWall(c, w, width, height);
        if (w.showRoom()) drawFloor(c, w, width, height);
        for (int i = 0; i < w.items.size(); i++) drawItem(c, w.items.get(i), i == selected);
        if (w.showRoom()) drawFurniture(c, w);
        if (w.lights) drawLights(c, w, width, height);
        if (selected >= 0 && selected < w.items.size() && editing) drawSelection(c, w.items.get(selected));
    }

    private void drawWall(Canvas c, Wall w, int width, int height) {
        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);
        if (w.bg == Wall.BG_PHOTO) {
            c.drawColor(0xFF2A2A2A);
            Bitmap b = Photos.get(ctx, w.bgPhoto);
            if (b != null) {
                double wh = w.wallW * b.getHeight() / (double) b.getWidth();
                rf.set(X(0), Y(wh), X(w.wallW), Y(0));
                c.drawBitmap(b, null, rf, bmpPaint);
            } else {
                fill.setColor(0xFF555555);
                c.drawRect(X(0), Y(w.wallH), X(w.wallW), Y(0), fill);
                text.setColor(0xFFDDDDDD);
                text.setTextSize(14 * dp);
                c.drawText("Choose a photo of your wall", width / 2f, height / 2f, text);
            }
            return;
        }
        float top = Y(w.wallH), bottom = Y(0);
        // ceiling
        fill.setColor(0xFFF3F1EC);
        c.drawRect(0, 0, width, top, fill);
        c.save();
        c.clipRect(0, top, width, bottom);
        int base = w.color;
        fill.setColor(base);
        c.drawRect(0, top, width, bottom, fill);
        double x0 = (0 - ox) / s, x1 = (width - ox) / s; // visible world x range
        switch (w.bg) {
            case Wall.BG_PATTERN: drawPattern(c, w, x0, x1); break;
            case Wall.BG_BRICK: drawBrick(c, w, x0, x1); break;
            case Wall.BG_WOOD: drawWood(c, w, x0, x1); break;
            default: break;
        }
        // soft light from above
        fill.setShader(new LinearGradient(0, top, 0, bottom, 0x22FFFFFF, 0x1A000000, Shader.TileMode.CLAMP));
        c.drawRect(0, top, width, bottom, fill);
        fill.setShader(null);
        c.restore();
        // cornice
        fill.setColor(0xFFFFFFFF);
        c.drawRect(0, top, width, Y(w.wallH - 60), fill);
        fill.setColor(0x22000000);
        c.drawRect(0, Y(w.wallH - 60), width, Y(w.wallH - 60) + Math.max(1, 6 * s), fill);
    }

    private int shade(int c, float f) {
        // f > 1 lightens, < 1 darkens
        int r = Color.red(c), g = Color.green(c), b = Color.blue(c);
        if (f >= 1) {
            float t = f - 1;
            r = (int) (r + (255 - r) * t); g = (int) (g + (255 - g) * t); b = (int) (b + (255 - b) * t);
        } else {
            r = (int) (r * f); g = (int) (g * f); b = (int) (b * f);
        }
        return Color.argb(Color.alpha(c), clamp255(r), clamp255(g), clamp255(b));
    }

    private static int clamp255(int v) { return Math.max(0, Math.min(255, v)); }

    private void drawPattern(Canvas c, Wall w, double x0, double x1) {
        int alt = shade(w.color, Color.red(w.color) + Color.green(w.color) + Color.blue(w.color) > 380 ? 0.9f : 1.12f);
        fill.setColor(alt);
        double top = w.wallH;
        if (w.pattern == 0) { // stripes
            double sw = 110;
            for (double x = Math.floor(x0 / (2 * sw)) * 2 * sw; x < x1; x += 2 * sw) c.drawRect(X(x), Y(top), X(x + sw), Y(0), fill);
        } else if (w.pattern == 1) { // dots
            double st = 90, r = 9;
            int row = 0;
            for (double y = 40; y < top; y += st, row++) {
                double off = (row % 2) * st / 2;
                for (double x = Math.floor(x0 / st) * st - off; x < x1 + st; x += st) c.drawCircle(X(x + off), Y(y), (float) (r * s), fill);
            }
        } else if (w.pattern == 2) { // check
            double st = 160;
            fill.setColor((alt & 0x00FFFFFF) | 0x77000000);
            for (double x = Math.floor(x0 / st) * st; x < x1; x += st) c.drawRect(X(x), Y(top), X(x + st * 0.45), Y(0), fill);
            for (double y = 0; y < top; y += st) c.drawRect(X(x0), Y(y + st * 0.45), X(x1), Y(y), fill);
        } else { // diamonds
            double st = 140;
            stroke.setColor(alt);
            stroke.setStrokeWidth(Math.max(1, 4 * s));
            for (double x = Math.floor(x0 / st) * st - top; x < x1 + top; x += st) {
                c.drawLine(X(x), Y(0), X(x + top), Y(top), stroke);
                c.drawLine(X(x), Y(top), X(x + top), Y(0), stroke);
            }
        }
    }

    private void drawBrick(Canvas c, Wall w, double x0, double x1) {
        double bh = 65, bw = 215, mortar = 10;
        fill.setColor(0xFFD8D2C6);
        c.drawRect(X(x0), Y(w.wallH), X(x1), Y(0), fill);
        int row = 0;
        for (double y = 0; y < w.wallH; y += bh + mortar, row++) {
            double off = (row % 2) * (bw + mortar) / 2;
            long col0 = (long) Math.floor((x0 - off) / (bw + mortar)) - 1;
            for (long k = col0; ; k++) {
                double x = k * (bw + mortar) + off;
                if (x > x1) break;
                long hsh = (k * 7919L + row * 104729L) * 0x9E3779B97F4A7C15L;
                hsh ^= (hsh >>> 29);
                float v = 0.82f + ((hsh >>> 8) & 1023) / 1023f * 0.3f;
                fill.setColor(shade(w.color, v));
                c.drawRect(X(x), Y(y + bh), X(x + bw), Y(y), fill);
            }
        }
    }

    private void drawWood(Canvas c, Wall w, double x0, double x1) {
        double bw = 140;
        long k0 = (long) Math.floor(x0 / bw) - 1;
        for (long k = k0; k * bw < x1; k++) {
            Random r = new Random(k * 31337L);
            fill.setColor(shade(w.color, 0.86f + r.nextFloat() * 0.24f));
            double x = k * bw;
            c.drawRect(X(x), Y(w.wallH), X(x + bw), Y(0), fill);
            stroke.setColor(0x22000000);
            stroke.setStrokeWidth(Math.max(1, 1.5f * s));
            for (int g = 0; g < 3; g++) {
                double gx = x + bw * (0.2 + 0.3 * g + r.nextDouble() * 0.1);
                c.drawLine(X(gx), Y(w.wallH), X(gx + (r.nextDouble() - 0.5) * 20), Y(0), stroke);
            }
            stroke.setColor(0x40000000);
            stroke.setStrokeWidth(Math.max(1, 3 * s));
            c.drawLine(X(x), Y(w.wallH), X(x), Y(0), stroke);
        }
    }

    private void drawFloor(Canvas c, Wall w, int width, int height) {
        float fy = Y(0);
        fill.setShader(null);
        if (w.floor == Wall.FLOOR_NONE) {
            fill.setColor(0xFFE9E4DA);
            c.drawRect(0, fy, width, height, fill);
        } else if (w.floor == Wall.FLOOR_WOOD) {
            fill.setColor(0xFFA87B55);
            c.drawRect(0, fy, width, height, fill);
            stroke.setColor(0x2A000000);
            stroke.setStrokeWidth(Math.max(1, 2 * s));
            // perspective boards converging to a point above the wall centre
            float vx = X(w.wallW / 2);
            for (double x = -3000; x < w.wallW + 3000; x += 180) {
                float bx = X(x);
                float ex = vx + (bx - vx) * 1.9f;
                c.drawLine(bx, fy, ex, height, stroke);
            }
        } else if (w.floor == Wall.FLOOR_CARPET) {
            fill.setColor(0xFF8C8A84);
            c.drawRect(0, fy, width, height, fill);
            fill.setShader(new LinearGradient(0, fy, 0, height, 0x00000000, 0x33000000, Shader.TileMode.CLAMP));
            c.drawRect(0, fy, width, height, fill);
            fill.setShader(null);
        } else {
            fill.setColor(0xFFDCD9D2);
            c.drawRect(0, fy, width, height, fill);
            stroke.setColor(0x33000000);
            stroke.setStrokeWidth(Math.max(1, 2 * s));
            float vx = X(w.wallW / 2);
            for (double x = -3000; x < w.wallW + 3000; x += 300) {
                float bx = X(x);
                c.drawLine(bx, fy, vx + (bx - vx) * 1.9f, height, stroke);
            }
            for (int k = 1; k < 6; k++) {
                float yy = fy + (height - fy) * (k * k) / 36f;
                c.drawLine(0, yy, width, yy, stroke);
            }
        }
        // skirting board
        fill.setColor(0xFFFAFAF7);
        c.drawRect(0, Y(110), width, fy, fill);
        fill.setColor(0x26000000);
        c.drawRect(0, Y(110), width, Y(110) + Math.max(1, 4 * s), fill);
        c.drawRect(0, fy - Math.max(1, 3 * s), width, fy, fill);
    }

    // ---------------------------------------------------------------- frames
    /** Pixel rect of the photo opening. */
    public void opening(Item it, RectF out) {
        double fw = styleWidth(it.style);
        double inset = fw + (it.style == CANVAS ? 0 : (it.style == FLOAT ? Math.max(15, it.mat) : it.mat));
        out.set(X(it.left() + inset), Y(it.top() - inset), X(it.right() - inset), Y(it.bottom() + inset));
    }

    /** Extra pixels the photo overhangs the opening on each axis (for panning). */
    public float[] slack(Item it, Bitmap b) {
        opening(it, rf);
        float bw = b.getWidth(), bh = b.getHeight();
        if (it.rot % 2 == 1) { float t = bw; bw = bh; bh = t; }
        float sc = (float) (Math.max(rf.width() / bw, rf.height() / bh) * Math.max(1, it.zoom));
        return new float[]{Math.max(0, (bw * sc - rf.width()) / 2), Math.max(0, (bh * sc - rf.height()) / 2)};
    }

    public void drawItem(Canvas c, Item it, boolean sel) {
        float l = X(it.left()), t = Y(it.top()), r = X(it.right()), b = Y(it.bottom());
        boolean canvas = it.style == CANVAS;
        fill.setShader(null);
        fill.setStyle(Paint.Style.FILL);

        // drop shadow
        float off = Math.max(1.2f * dp, (float) ((canvas ? 22 : 14) * s));
        for (int k = 3; k >= 1; k--) {
            fill.setColor(Color.argb(canvas ? 26 : 20, 0, 0, 0));
            float g = off * k * 0.6f;
            c.drawRect(l - g * 0.3f + off * 0.3f, t + off * 0.6f - g * 0.2f, r + g * 0.5f + off * 0.3f, b + g + off * 0.4f, fill);
        }

        float fw = (float) (styleWidth(it.style) * s);
        if (fw > 0 && fw < 1) fw = 1;
        if (fw > 0) drawMoulding(c, it.style, l, t, r, b, fw);

        RectF op = new RectF();
        opening(it, op);
        // mat / float gap
        if (!canvas) {
            float il = l + fw, itp = t + fw, ir = r - fw, ib = b - fw;
            if (it.style == FLOAT) {
                fill.setColor(0xFF2B2B2B);
                c.drawRect(il, itp, ir, ib, fill);
            } else if (op.left > il + 0.5f) {
                fill.setColor(it.matColor);
                c.drawRect(il, itp, ir, ib, fill);
                // bevel cut: thin light core edge
                stroke.setStrokeWidth(Math.max(1, (float) (3 * s)));
                stroke.setColor(Color.red(it.matColor) + Color.green(it.matColor) + Color.blue(it.matColor) > 380 ? 0xFFFFFFFF : 0xFFF2EEE6);
                c.drawRect(op.left - stroke.getStrokeWidth() / 2, op.top - stroke.getStrokeWidth() / 2,
                        op.right + stroke.getStrokeWidth() / 2, op.bottom + stroke.getStrokeWidth() / 2, stroke);
            }
        }

        // photo
        Bitmap bmp = Photos.get(ctx, it.photo);
        if (op.width() > 1 && op.height() > 1) {
            if (bmp != null) drawPhoto(c, it, bmp, op);
            else drawPlaceholder(c, op);
        }
        // inner shadow from the frame/mat onto the photo
        if (!canvas && op.width() > 4) {
            fill.setShader(new LinearGradient(0, op.top, 0, op.top + Math.max(2, op.height() * 0.05f), 0x30000000, 0x00000000, Shader.TileMode.CLAMP));
            c.drawRect(op, fill);
            fill.setShader(null);
        }
        if (canvas) {
            // gallery wrap: darker side edge on the right and bottom
            fill.setColor(0x33000000);
            float e = Math.max(1, (float) (18 * s));
            c.drawRect(r - e, t, r, b, fill);
            c.drawRect(l, b - e, r, b, fill);
        } else if (it.style != FLOAT) {
            // glass glare
            fill.setShader(new LinearGradient(op.left, op.top, op.right, op.bottom,
                    new int[]{0x00FFFFFF, 0x1EFFFFFF, 0x00FFFFFF, 0x00FFFFFF}, new float[]{0.2f, 0.33f, 0.46f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(op, fill);
            fill.setShader(null);
        }
    }

    private void drawMoulding(Canvas c, int style, float l, float t, float r, float b, float fw) {
        int base = styleColor(style);
        fill.setShader(null);
        fill.setColor(base);
        c.drawRect(l, t, r, b, fill);
        // four bevelled sides
        side(c, shade(base, 1.18f), l, t, r, t, r - fw, t + fw, l + fw, t + fw);           // top
        side(c, shade(base, 1.08f), l, t, l + fw, t + fw, l + fw, b - fw, l, b);           // left
        side(c, shade(base, 0.78f), l, b, l + fw, b - fw, r - fw, b - fw, r, b);           // bottom
        side(c, shade(base, 0.88f), r, t, r, b, r - fw, b - fw, r - fw, t + fw);           // right
        stroke.setStrokeWidth(Math.max(1, fw * 0.08f));
        stroke.setColor(shade(base, 0.6f));
        c.drawRect(l + fw, t + fw, r - fw, b - fw, stroke);
        if (style == GOLD && fw > 6) {
            // ornate: raised bead and an inner band
            stroke.setColor(shade(base, 0.7f));
            stroke.setStrokeWidth(Math.max(1, fw * 0.06f));
            float m = fw * 0.32f;
            c.drawRect(l + m, t + m, r - m, b - m, stroke);
            fill.setColor(shade(base, 1.35f));
            float bead = fw * 0.5f, rad = Math.max(0.8f, fw * 0.07f);
            float step = Math.max(rad * 3.2f, fw * 0.28f);
            for (float x = l + bead; x < r - bead; x += step) {
                c.drawCircle(x, t + bead, rad, fill);
                c.drawCircle(x, b - bead, rad, fill);
            }
            for (float y = t + bead; y < b - bead; y += step) {
                c.drawCircle(l + bead, y, rad, fill);
                c.drawCircle(r - bead, y, rad, fill);
            }
        } else if ((style == 3 || style == 4) && fw > 4) {
            // wood grain along each side
            stroke.setColor(0x22000000);
            stroke.setStrokeWidth(1);
            for (int k = 1; k < 4; k++) {
                float o = fw * k / 4f;
                c.drawLine(l + o, t + o * 0.5f, r - o, t + o * 0.5f, stroke);
                c.drawLine(l + o * 0.5f, t + o, l + o * 0.5f, b - o, stroke);
            }
        }
    }

    private void side(Canvas c, int color, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4) {
        path.reset();
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
        path.lineTo(x3, y3);
        path.lineTo(x4, y4);
        path.close();
        fill.setColor(color);
        c.drawPath(path, fill);
    }

    private void drawPhoto(Canvas c, Item it, Bitmap b, RectF op) {
        float bw = b.getWidth(), bh = b.getHeight();
        float rw = bw, rh = bh;
        if (it.rot % 2 == 1) { rw = bh; rh = bw; }
        float sc = (float) (Math.max(op.width() / rw, op.height() / rh) * Math.max(1, it.zoom));
        float sx = Math.max(0, (rw * sc - op.width()) / 2), sy = Math.max(0, (rh * sc - op.height()) / 2);
        c.save();
        c.clipRect(op);
        c.translate(op.centerX() + (float) (it.px * sx), op.centerY() + (float) (it.py * sy));
        c.rotate(90 * (it.rot % 4));
        c.scale(sc, sc);
        bmpPaint.setColorFilter(filter(it.filter));
        c.drawBitmap(b, -bw / 2, -bh / 2, bmpPaint);
        bmpPaint.setColorFilter(null);
        c.restore();
    }

    private void drawPlaceholder(Canvas c, RectF op) {
        fill.setColor(0xFFE6E2DA);
        c.drawRect(op, fill);
        if (!editing) return;
        float m = Math.min(op.width(), op.height());
        if (m < 12 * dp) return;
        fill.setColor(0xFFC9C3B8);
        c.drawCircle(op.left + op.width() * 0.68f, op.top + op.height() * 0.32f, m * 0.08f, fill);
        path.reset();
        path.moveTo(op.left + op.width() * 0.18f, op.top + op.height() * 0.72f);
        path.lineTo(op.left + op.width() * 0.42f, op.top + op.height() * 0.42f);
        path.lineTo(op.left + op.width() * 0.6f, op.top + op.height() * 0.62f);
        path.lineTo(op.left + op.width() * 0.7f, op.top + op.height() * 0.52f);
        path.lineTo(op.left + op.width() * 0.84f, op.top + op.height() * 0.72f);
        path.close();
        c.drawPath(path, fill);
        if (m > 46 * dp) {
            text.setTextSize(Math.min(13 * dp, m * 0.12f));
            text.setColor(0xFF9A9286);
            c.drawText("Double-tap for a photo", op.centerX(), op.top + op.height() * 0.88f, text);
        }
    }

    private void drawSelection(Canvas c, Item it) {
        float l = X(it.left()), t = Y(it.top()), r = X(it.right()), b = Y(it.bottom());
        stroke.setColor(0xFF2E7DF6);
        stroke.setStrokeWidth(2.5f * dp);
        float g = 4 * dp;
        c.drawRect(l - g, t - g, r + g, b + g, stroke);
        fill.setShader(null);
        fill.setColor(0xFF2E7DF6);
        float h = 4 * dp;
        c.drawCircle(l - g, t - g, h, fill);
        c.drawCircle(r + g, t - g, h, fill);
        c.drawCircle(l - g, b + g, h, fill);
        c.drawCircle(r + g, b + g, h, fill);
    }

    // ---------------------------------------------------------------- furniture
    private void drawFurniture(Canvas c, Wall w) {
        double cx = w.wallW / 2;
        fill.setShader(null);
        switch (w.furniture) {
            case Wall.FURN_SOFA: sofa(c, cx, 2100, 850); break;
            case Wall.FURN_SIDEBOARD: sideboard(c, cx, 1600, 800); break;
            case Wall.FURN_CHAIR: chairAndLamp(c, cx); break;
            case Wall.FURN_BED: bed(c, cx); break;
            default: break;
        }
    }

    private void rr(Canvas c, double l, double t, double r, double b, double rad, int color) {
        fill.setColor(color);
        rf.set(X(l), Y(t), X(r), Y(b));
        c.drawRoundRect(rf, (float) (rad * s), (float) (rad * s), fill);
    }

    private void sofa(Canvas c, double cx, double w, double h) {
        double l = cx - w / 2, r = cx + w / 2, arm = 170;
        int body = 0xFF6F8296, dark = 0xFF586A7E, light = 0xFF8295A9;
        rr(c, l + 80, 90, l + 120, 0, 10, 0xFF4A3828);
        rr(c, r - 120, 90, r - 80, 0, 10, 0xFF4A3828);
        rr(c, l + arm * 0.7, h, r - arm * 0.7, h * 0.45, 70, dark);
        // back cushions
        double cw = (w - arm * 2) / 3;
        for (int k = 0; k < 3; k++) rr(c, l + arm + k * cw + 10, h - 40, l + arm + (k + 1) * cw - 10, h * 0.48, 60, body);
        rr(c, l, h * 0.52, r, 90, 50, body);
        for (int k = 0; k < 3; k++) rr(c, l + arm + k * cw + 8, h * 0.55, l + arm + (k + 1) * cw - 8, h * 0.42, 40, light);
        rr(c, l, h * 0.72, l + arm, 90, 80, dark);
        rr(c, r - arm, h * 0.72, r, 90, 80, dark);
        // a cushion
        rr(c, l + arm + 40, h * 0.86, l + arm + 380, h * 0.5, 80, 0xFFD9A441);
    }

    private void sideboard(Canvas c, double cx, double w, double h) {
        double l = cx - w / 2, r = cx + w / 2;
        int wood = 0xFF8A5E3C;
        rr(c, l + 60, 160, l + 90, 0, 6, 0xFF3B2A1C);
        rr(c, r - 90, 160, r - 60, 0, 6, 0xFF3B2A1C);
        rr(c, l, h, r, 150, 14, wood);
        fill.setColor(0x22000000);
        c.drawRect(X(l), Y(h), X(r), Y(h - 25), fill);
        stroke.setColor(0x44000000);
        stroke.setStrokeWidth(Math.max(1, 4 * s));
        for (int k = 1; k < 4; k++) {
            double x = l + w * k / 4;
            c.drawLine(X(x), Y(h - 40), X(x), Y(170), stroke);
        }
        fill.setColor(0xFFD8C08A);
        for (int k = 0; k < 4; k++) {
            double x = l + w * (k + 0.5) / 4 + (k % 2 == 0 ? 60 : -60);
            c.drawCircle(X(x), Y(h * 0.6), Math.max(1.5f, (float) (12 * s)), fill);
        }
        // vase with stems
        double vx = l + w * 0.18;
        rr(c, vx - 60, h + 260, vx + 60, h, 50, 0xFF3F6B66);
        stroke.setColor(0xFF5E7D46);
        stroke.setStrokeWidth(Math.max(1, 6 * s));
        c.drawLine(X(vx), Y(h + 250), X(vx - 120), Y(h + 560), stroke);
        c.drawLine(X(vx), Y(h + 250), X(vx + 30), Y(h + 620), stroke);
        c.drawLine(X(vx), Y(h + 250), X(vx + 140), Y(h + 520), stroke);
        // books
        double bx = r - w * 0.25;
        int[] bc = {0xFFB5523B, 0xFF2F4858, 0xFFE0C068};
        for (int k = 0; k < 3; k++) rr(c, bx - 160, h + 45 * (k + 1), bx + 160 - k * 30, h + 45 * k, 4, bc[k]);
    }

    private void chairAndLamp(Canvas c, double cx) {
        double l = cx - 650;
        int body = 0xFFB86B4B, dark = 0xFF9A563A;
        rr(c, l + 60, 120, l + 90, 0, 6, 0xFF3B2A1C);
        rr(c, l + 760, 120, l + 790, 0, 6, 0xFF3B2A1C);
        rr(c, l + 80, 1000, l + 770, 380, 120, dark);
        rr(c, l, 520, l + 850, 120, 70, body);
        rr(c, l, 680, l + 140, 120, 70, dark);
        rr(c, l + 710, 680, l + 850, 120, 70, dark);
        // floor lamp
        double lx = cx + 450;
        stroke.setColor(0xFF2A2A2A);
        stroke.setStrokeWidth(Math.max(1, 14 * s));
        c.drawLine(X(lx), Y(0), X(lx), Y(1450), stroke);
        rr(c, lx - 150, 20, lx + 150, 0, 10, 0xFF2A2A2A);
        path.reset();
        path.moveTo(X(lx - 110), Y(1700));
        path.lineTo(X(lx + 110), Y(1700));
        path.lineTo(X(lx + 200), Y(1420));
        path.lineTo(X(lx - 200), Y(1420));
        path.close();
        fill.setColor(0xFFF1E3C4);
        c.drawPath(path, fill);
        // side table with a plant
        double tx = cx + 120;
        rr(c, tx - 220, 560, tx + 220, 520, 8, 0xFF8A5E3C);
        rr(c, tx - 15, 520, tx + 15, 0, 4, 0xFF5A3F2A);
        rr(c, tx - 90, 720, tx + 90, 560, 30, 0xFFD7D0C4);
        fill.setColor(0xFF4F7A45);
        for (int k = 0; k < 5; k++) {
            double a = -0.9 + k * 0.45;
            c.drawCircle(X(tx + Math.sin(a) * 120), Y(780 + Math.cos(a) * 120), Math.max(2, (float) (70 * s)), fill);
        }
    }

    private void bed(Canvas c, double cx) {
        double w = 1800, l = cx - w / 2, r = cx + w / 2;
        rr(c, l - 40, 1100, r + 40, 0, 40, 0xFF5D6B7A);
        rr(c, l, 620, r, 0, 30, 0xFFF4F1EA);
        rr(c, l + 80, 760, cx - 40, 520, 90, 0xFFFFFFFF);
        rr(c, cx + 40, 760, r - 80, 520, 90, 0xFFFFFFFF);
        rr(c, l, 560, r, 0, 30, 0xFFC9B8A0);
        rr(c, l, 560, r, 480, 20, 0xFFB7A48A);
        // bedside tables and lamps
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            double tx = cx + sgn * (w / 2 + 330);
            rr(c, tx - 250, 600, tx + 250, 0, 10, 0xFF8A5E3C);
            rr(c, tx - 20, 900, tx + 20, 600, 6, 0xFF2A2A2A);
            path.reset();
            path.moveTo(X(tx - 90), Y(1080));
            path.lineTo(X(tx + 90), Y(1080));
            path.lineTo(X(tx + 140), Y(880));
            path.lineTo(X(tx - 140), Y(880));
            path.close();
            fill.setColor(0xFFF1E3C4);
            c.drawPath(path, fill);
        }
    }

    // ---------------------------------------------------------------- lighting
    private final Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);

    private void drawLights(Canvas c, Wall w, int width, int height) {
        int save = c.saveLayer(0, 0, width, height, null);
        c.drawColor(0x8C0A0806);
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        for (Item it : w.items) {
            float cxp = X(it.x), cyp = Y(it.y + it.h * 0.15);
            float rad = (float) (Math.max(it.w, it.h) * 0.95 * s) + 4 * dp;
            cut.setShader(new RadialGradient(cxp, cyp, rad, new int[]{0xFF000000, 0xCC000000, 0x00000000},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cxp, cyp, rad, cut);
        }
        cut.setShader(null);
        cut.setXfermode(null);
        c.restoreToCount(save);
        // warm glow and a little picture light above each frame
        for (Item it : w.items) {
            float cxp = X(it.x), cyp = Y(it.top() - it.h * 0.1);
            float rad = (float) (Math.max(it.w, it.h) * 0.7 * s) + 2 * dp;
            fill.setShader(new RadialGradient(cxp, cyp, rad, 0x30FFD9A0, 0x00FFD9A0, Shader.TileMode.CLAMP));
            c.drawCircle(cxp, cyp, rad, fill);
            fill.setShader(null);
            double lw = Math.min(it.w * 0.45, 500);
            rr(c, it.x - lw / 2, it.top() + 120, it.x + lw / 2, it.top() + 85, 18, 0xFF7A6234);
            stroke.setColor(0xFF7A6234);
            stroke.setStrokeWidth(Math.max(1, 8 * s));
            c.drawLine(X(it.x), Y(it.top() + 100), X(it.x), Y(it.top() + 180), stroke);
        }
    }

    /** Renders a wall to a bitmap (thumbnails and export). */
    public static Bitmap render(Context ctx, Wall w, int width, int height) {
        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Painter p = new Painter(ctx);
        p.editing = false;
        p.fit(w, width, height, Math.min(width, height) * 0.03f);
        p.drawScene(c, w, -1, width, height);
        return bmp;
    }
}
