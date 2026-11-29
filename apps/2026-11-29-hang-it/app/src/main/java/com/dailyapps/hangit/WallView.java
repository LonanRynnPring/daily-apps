package com.dailyapps.hangit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/** Draws a wall plan to scale: wall, floor, furniture, frames, hangers and nails. */
public class WallView extends View {

    public interface Listener {
        void onFrameTap(int index);   // -1 for empty space
        void onFrameMoved(int index); // after a drag in Free layout
    }

    private static final int[] ART = {
            0xFFB9D7EA, 0xFFF3C9A9, 0xFFC8E0C0, 0xFFE8C6DE, 0xFFF4E3A1, 0xFFC9C3EC, 0xFFA9DCD4, 0xFFF0B8B8
    };

    private Wall wall;
    private Layout.Plan plan;
    private Listener listener;
    private final boolean thumb;
    private boolean zoom = false;
    private int selected = -1;
    private int highlightNail = -1; // nail number (1-based), -1 none
    private final float dp;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Path path = new Path();

    // transform
    private float s = 1, cx, cy;
    private double rcx, rcy;

    // dragging
    private int touchIndex = -1;
    private boolean dragging = false;
    private float downX, downY;
    private double startX, startTop;
    private double guideX = Double.NaN, guideY = Double.NaN;

    public WallView(Context c, boolean thumbnail) {
        super(c);
        thumb = thumbnail;
        dp = c.getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        dash.setStyle(Paint.Style.STROKE);
        dash.setStrokeWidth(1.5f * dp);
        dash.setPathEffect(new DashPathEffect(new float[]{6 * dp, 4 * dp}, 0));
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    public void setListener(Listener l) { listener = l; }

    public void setWall(Wall w) {
        wall = w;
        refresh();
    }

    public void refresh() {
        plan = wall == null ? null : Layout.compute(wall);
        invalidate();
    }

    public Layout.Plan plan() { return plan; }

    public void setSelected(int i) { selected = i; invalidate(); }
    public int getSelected() { return selected; }
    public void setHighlightNail(int number) { highlightNail = number; invalidate(); }
    public boolean isZoomed() { return zoom; }
    public void setZoom(boolean z) { zoom = z; invalidate(); }

    // ------------------------------------------------------------------ transform
    private void computeTransform() {
        float pad = (thumb ? 6 : 14) * dp;
        float floorPx = (thumb ? 6 : 16) * dp;
        float aw = getWidth() - 2 * pad, ah = getHeight() - 2 * pad - floorPx;
        double x0 = 0, x1 = wall.wallW, y0 = 0, y1 = wall.wallH;
        if (zoom && !thumb && plan != null && wall.frames.size() > 0) {
            double mw = Math.max(300, (plan.maxX - plan.minX) * 0.25);
            double mh = Math.max(300, (plan.maxY - plan.minY) * 0.25);
            x0 = plan.minX - mw; x1 = plan.maxX + mw;
            y0 = Math.max(wall.furniture ? 0 : plan.minY - mh * 2, 0);
            if (wall.furniture) y0 = 0;
            y1 = plan.maxY + mh;
        }
        double rw = Math.max(1, x1 - x0), rh = Math.max(1, y1 - y0);
        s = (float) Math.min(aw / rw, ah / rh);
        if (s <= 0) s = 0.01f;
        rcx = (x0 + x1) / 2;
        rcy = (y0 + y1) / 2;
        cx = getWidth() / 2f;
        cy = pad + ah / 2f;
    }

    private float X(double mm) { return (float) (cx + (mm - rcx) * s); }
    private float Y(double mm) { return (float) (cy - (mm - rcy) * s); }

    // ------------------------------------------------------------------ drawing
    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(0xFFE4DDD0);
        if (wall == null || plan == null || getWidth() == 0) return;
        computeTransform();

        float wl = X(0), wr = X(wall.wallW), wt = Y(wall.wallH), wb = Y(0);

        // wall
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFFF7F2E8);
        c.drawRect(wl, wt, wr, wb, fill);
        // floor
        fill.setColor(0xFFA7795A);
        c.drawRect(wl - 40 * dp, wb, wr + 40 * dp, getHeight(), fill);
        fill.setColor(0x22000000);
        for (float fx = wl - 40 * dp; fx < wr + 40 * dp; fx += Math.max(18 * dp, 600 * s)) c.drawRect(fx, wb, fx + 1 * dp, getHeight(), fill);
        // skirting board
        fill.setColor(0xFFFFFFFF);
        c.drawRect(wl, Y(90), wr, wb, fill);
        stroke.setColor(0x33000000);
        stroke.setStrokeWidth(1 * dp);
        c.drawLine(wl, Y(90), wr, Y(90), stroke);
        c.drawRect(wl, wt, wr, wb, stroke);

        // eye level guide
        if (!thumb && wall.anchor == Wall.ANCHOR_EYE && wall.mode != Wall.FREE) {
            dash.setColor(0x553B6EA5);
            c.drawLine(wl, Y(wall.centreH), wr, Y(wall.centreH), dash);
            label(c, "middle " + Units.fmt(wall.centreH, wall.inch), wl + 50 * dp, Y(wall.centreH), 0xFF3B6EA5, 0xEEF7F2E8);
        }

        if (wall.furniture) drawFurniture(c);

        // frames
        for (int i = 0; i < wall.frames.size(); i++) drawFrame(c, i);

        // nails
        for (Layout.Nail n : plan.nails) drawNail(c, n);

        // measurements for the focused nail
        if (!thumb) {
            Layout.Nail focus = null;
            for (Layout.Nail n : plan.nails) {
                if (highlightNail > 0 ? n.number == highlightNail : (selected >= 0 && n.frame == selected)) { focus = n; break; }
            }
            if (focus != null) drawMeasure(c, focus);
        }

        // drag guides
        if (dragging) {
            dash.setColor(0xFFD9338F);
            if (!Double.isNaN(guideX)) c.drawLine(X(guideX), wt, X(guideX), wb, dash);
            if (!Double.isNaN(guideY)) c.drawLine(wl, Y(guideY), wr, Y(guideY), dash);
        }
    }

    private void drawFurniture(Canvas c) {
        double l = wall.groupX - wall.furnW / 2, r = wall.groupX + wall.furnW / 2, h = wall.furnH;
        double arm = Math.min(wall.furnW * 0.08, 180);
        int col = 0xFF8EA2B4, dark = 0xFF6F8497;
        fill.setStyle(Paint.Style.FILL);
        // legs
        fill.setColor(0xFF5A4636);
        float legW = Math.max(2 * dp, 40 * s);
        c.drawRect(X(l + arm * 0.5) - legW / 2, Y(h * 0.12), X(l + arm * 0.5) + legW / 2, Y(0), fill);
        c.drawRect(X(r - arm * 0.5) - legW / 2, Y(h * 0.12), X(r - arm * 0.5) + legW / 2, Y(0), fill);
        // back
        fill.setColor(dark);
        rf.set(X(l + arm * 0.6), Y(h), X(r - arm * 0.6), Y(h * 0.45));
        c.drawRoundRect(rf, 10 * s + 2, 10 * s + 2, fill);
        // seat
        fill.setColor(col);
        rf.set(X(l), Y(h * 0.55), X(r), Y(h * 0.12));
        c.drawRoundRect(rf, 8 * s + 2, 8 * s + 2, fill);
        // arms
        fill.setColor(dark);
        rf.set(X(l), Y(h * 0.72), X(l + arm), Y(h * 0.12));
        c.drawRoundRect(rf, 30 * s + 2, 30 * s + 2, fill);
        rf.set(X(r - arm), Y(h * 0.72), X(r), Y(h * 0.12));
        c.drawRoundRect(rf, 30 * s + 2, 30 * s + 2, fill);
        if (!thumb) {
            dash.setColor(0x55000000);
            c.drawLine(X(l), Y(h + wall.furnGap), X(r), Y(h + wall.furnGap), dash);
        }
    }

    private void drawFrame(Canvas c, int i) {
        Frame f = wall.frames.get(i);
        float l = X(plan.left[i]), t = Y(plan.top[i]), r = X(plan.left[i] + f.w), b = Y(plan.top[i] - f.h);
        boolean off = plan.left[i] < -0.5 || plan.left[i] + f.w > wall.wallW + 0.5 || plan.top[i] > wall.wallH + 0.5 || plan.top[i] - f.h < -0.5;

        // wire behind the frame
        if (!thumb && f.hanger == Frame.WIRE) {
            float nx = X(plan.left[i] + f.w / 2), ny = Y(plan.top[i] - f.drop);
            float ay = Y(plan.top[i] - f.drop - Math.min(f.h * 0.18, 120));
            stroke.setColor(0x99606060);
            stroke.setStrokeWidth(1.2f * dp);
            c.drawLine(nx, ny, X(plan.left[i] + f.w * 0.12), ay, stroke);
            c.drawLine(nx, ny, X(plan.left[i] + f.w * 0.88), ay, stroke);
        }

        // shadow
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0x28000000);
        float sh = Math.max(1.5f * dp, 12 * s);
        c.drawRect(l + sh, t + sh, r + sh, b + sh, fill);
        // moulding
        fill.setColor(f.color);
        c.drawRect(l, t, r, b, fill);
        float bt = Math.max(1.5f * dp, (float) (Math.min(f.w, f.h) * 0.06 * s));
        float mat = Math.max(1f * dp, (float) (Math.min(f.w, f.h) * 0.11 * s));
        boolean light = Color.red(f.color) + Color.green(f.color) + Color.blue(f.color) > 560;
        fill.setColor(light ? 0xFFFFFFFF : 0xFFFBFAF6);
        c.drawRect(l + bt, t + bt, r - bt, b - bt, fill);
        if (light) {
            stroke.setColor(0x33000000);
            stroke.setStrokeWidth(1 * dp);
            c.drawRect(l, t, r, b, stroke);
        }
        // artwork: soft colour with a simple horizon
        float al = l + bt + mat, at = t + bt + mat, ar = r - bt - mat, ab = b - bt - mat;
        if (ar > al && ab > at) {
            int art = ART[i % ART.length];
            fill.setColor(art);
            c.drawRect(al, at, ar, ab, fill);
            fill.setColor(0x22000000);
            path.reset();
            float hy = at + (ab - at) * 0.62f;
            path.moveTo(al, hy);
            path.quadTo(al + (ar - al) * 0.3f, hy - (ab - at) * 0.18f, al + (ar - al) * 0.55f, hy - (ab - at) * 0.04f);
            path.quadTo(al + (ar - al) * 0.8f, hy + (ab - at) * 0.06f, ar, hy - (ab - at) * 0.1f);
            path.lineTo(ar, ab);
            path.lineTo(al, ab);
            path.close();
            c.drawPath(path, fill);
            if (!thumb) {
                float ts = Math.min(15 * dp, Math.min(ar - al, ab - at) * 0.35f);
                if (ts > 7 * dp) {
                    text.setTextSize(ts);
                    text.setColor(0xCC2A2A2A);
                    c.drawText(ellipsize(f.label, ar - al - 4 * dp), (al + ar) / 2, (at + ab) / 2 + ts * 0.35f, text);
                }
            }
        }
        if (off) {
            stroke.setColor(0xFFE0453A);
            stroke.setStrokeWidth(2 * dp);
            c.drawRect(l, t, r, b, stroke);
        }
        if (i == selected && !thumb) {
            stroke.setColor(0xFF2E7DF6);
            stroke.setStrokeWidth(3 * dp);
            c.drawRect(l - 3 * dp, t - 3 * dp, r + 3 * dp, b + 3 * dp, stroke);
        }
    }

    private void drawNail(Canvas c, Layout.Nail n) {
        float x = X(n.x), y = Y(n.y);
        boolean done = n.number <= 63 && (wall.doneMask & (1L << (n.number - 1))) != 0;
        boolean hi = n.number == highlightNail;
        float rad = (thumb ? 2.2f : (hi ? 6.5f : 4.5f)) * dp;
        fill.setStyle(Paint.Style.FILL);
        if (hi) {
            fill.setColor(0x44E0453A);
            c.drawCircle(x, y, rad * 2.4f, fill);
        }
        fill.setColor(0xFFFFFFFF);
        c.drawCircle(x, y, rad + 1.5f * dp, fill);
        fill.setColor(done ? 0xFF2E9E5B : 0xFFE0453A);
        c.drawCircle(x, y, rad, fill);
        if (!thumb) {
            String t = String.valueOf(n.number);
            text.setTextSize(10.5f * dp);
            float tw = text.measureText(t) + 8 * dp;
            float bx = x + rad + 2 * dp, by = y - rad - 15 * dp;
            rf.set(bx, by, bx + Math.max(tw, 16 * dp), by + 15 * dp);
            fill.setColor(done ? 0xFF2E9E5B : 0xFF2B2B2B);
            c.drawRoundRect(rf, 7.5f * dp, 7.5f * dp, fill);
            text.setColor(0xFFFFFFFF);
            c.drawText(t, rf.centerX(), rf.bottom - 4 * dp, text);
        }
    }

    private void drawMeasure(Canvas c, Layout.Nail n) {
        float x = X(n.x), y = Y(n.y);
        dash.setColor(0xFF2E7DF6);
        float refY = wall.fromCeiling ? Y(wall.wallH) : Y(0);
        c.drawLine(x, y, x, refY, dash);
        c.drawLine(X(0), y, x, y, dash);
        double h = Layout.measuredHeight(wall, n);
        label(c, (wall.fromCeiling ? "down " : "up ") + Units.fmt(h, wall.inch), x, (y + refY) / 2, 0xFFFFFFFF, 0xFF2E7DF6);
        float lx = Math.max(X(0), 0) + (x - Math.max(X(0), 0)) / 2;
        label(c, "across " + Units.fmt(n.x, wall.inch), lx, y, 0xFFFFFFFF, 0xFF2E7DF6);
    }

    private void label(Canvas c, String t, float x, float y, int fg, int bg) {
        text.setTextSize(11.5f * dp);
        float w = text.measureText(t) + 12 * dp, h = 18 * dp;
        float l = Math.max(2 * dp, Math.min(getWidth() - w - 2 * dp, x - w / 2));
        float top = Math.max(2 * dp, Math.min(getHeight() - h - 2 * dp, y - h / 2));
        rf.set(l, top, l + w, top + h);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(bg);
        c.drawRoundRect(rf, h / 2, h / 2, fill);
        text.setColor(fg);
        c.drawText(t, rf.centerX(), rf.bottom - 5 * dp, text);
    }

    private String ellipsize(String s, float max) {
        if (text.measureText(s) <= max) return s;
        for (int k = s.length() - 1; k > 0; k--) {
            String t = s.substring(0, k) + "…";
            if (text.measureText(t) <= max) return t;
        }
        return "";
    }

    // ------------------------------------------------------------------ touch
    private int hit(float px, float py) {
        if (plan == null) return -1;
        float slop = 6 * dp;
        for (int i = wall.frames.size() - 1; i >= 0; i--) {
            Frame f = wall.frames.get(i);
            if (px >= X(plan.left[i]) - slop && px <= X(plan.left[i] + f.w) + slop
                    && py >= Y(plan.top[i]) - slop && py <= Y(plan.top[i] - f.h) + slop) return i;
        }
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (thumb || wall == null) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX(); downY = e.getY();
                touchIndex = hit(downX, downY);
                dragging = false;
                if (touchIndex >= 0) {
                    startX = plan.left[touchIndex];
                    startTop = plan.top[touchIndex];
                }
                getParent().requestDisallowInterceptTouchEvent(touchIndex >= 0 && wall.mode == Wall.FREE);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (touchIndex >= 0 && wall.mode == Wall.FREE) {
                    float dx = e.getX() - downX, dy = e.getY() - downY;
                    if (!dragging && Math.hypot(dx, dy) > 8 * dp) {
                        dragging = true;
                        selected = touchIndex;
                    }
                    if (dragging) {
                        drag(startX + dx / s, startTop - dy / s);
                        refresh();
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    dragging = false;
                    invalidate();
                    if (listener != null) listener.onFrameMoved(touchIndex);
                } else if (listener != null) {
                    listener.onFrameTap(touchIndex);
                }
                touchIndex = -1;
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                touchIndex = -1;
                invalidate();
                return true;
        }
        return super.onTouchEvent(e);
    }

    /** Moves a frame in Free layout, snapping to neighbours, the gap and the eye-level line. */
    private void drag(double nx, double ntop) {
        Frame f = wall.frames.get(touchIndex);
        double thr = 10 * dp / s;
        double g = wall.gap;
        double bestX = nx, bestDX = thr;
        double bestT = ntop, bestDT = thr;
        guideX = Double.NaN;
        guideY = Double.NaN;

        // horizontal candidates: [left edge value, guide line x]
        double[][] cxs = new double[2 + 5 * wall.frames.size()][];
        int k = 0;
        cxs[k++] = new double[]{wall.groupX - f.w / 2, wall.groupX};
        cxs[k++] = new double[]{wall.wallW / 2 - f.w / 2, wall.wallW / 2};
        double[][] cts = new double[1 + 5 * wall.frames.size()][];
        int m = 0;
        cts[m++] = new double[]{wall.centreH + f.h / 2, wall.centreH};
        for (int j = 0; j < wall.frames.size(); j++) {
            if (j == touchIndex) continue;
            Frame o = wall.frames.get(j);
            double ol = o.x, orr = o.x + o.w, ot = o.top, ob = o.top - o.h;
            cxs[k++] = new double[]{ol, ol};
            cxs[k++] = new double[]{orr - f.w, orr};
            cxs[k++] = new double[]{orr + g, orr + g};
            cxs[k++] = new double[]{ol - g - f.w, ol - g};
            cxs[k++] = new double[]{(ol + orr) / 2 - f.w / 2, (ol + orr) / 2};
            cts[m++] = new double[]{ot, ot};
            cts[m++] = new double[]{ob + f.h, ob};
            cts[m++] = new double[]{ob - g, ob - g};
            cts[m++] = new double[]{ot + g + f.h, ot + g};
            cts[m++] = new double[]{(ot + ob) / 2 + f.h / 2, (ot + ob) / 2};
        }
        for (int q = 0; q < k; q++) {
            double d = Math.abs(cxs[q][0] - nx);
            if (d < bestDX) { bestDX = d; bestX = cxs[q][0]; guideX = cxs[q][1]; }
        }
        for (int q = 0; q < m; q++) {
            double d = Math.abs(cts[q][0] - ntop);
            if (d < bestDT) { bestDT = d; bestT = cts[q][0]; guideY = cts[q][1]; }
        }
        // whole millimetres keep the measurements tidy
        f.x = Math.round(bestX);
        f.top = Math.round(bestT);
    }
}
