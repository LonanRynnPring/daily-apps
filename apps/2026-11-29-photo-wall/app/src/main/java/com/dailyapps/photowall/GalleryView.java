package com.dailyapps.photowall;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The wall editor canvas. One finger drags a frame (snapping to its neighbours),
 * two fingers resize it; in Adjust mode they move and zoom the photo instead.
 * On empty wall, pinch zooms the view. Gallery mode taps zoom in on a picture.
 */
public class GalleryView extends View {

    public interface Listener {
        void onSelect(int index);
        void onChanged();
        void onDoubleTap(int index);
        void onFocus(int index); // gallery mode: picture zoomed in on, or -1
    }

    private static final int NONE = 0, MOVE = 1, PAN_PHOTO = 2, PINCH_ITEM = 3, PINCH_PHOTO = 4, PAN = 5, PINCH_VIEW = 6, WAIT = 7;

    private final Painter p;
    private final float dp;
    private Wall wall;
    private Listener listener;
    private int selected = -1;
    private boolean adjust = false;
    private boolean viewMode = false;
    private int focus = -1;

    // camera
    private float s0 = 1, z = 1;
    private double baseCX, baseCY, camX = Double.NaN, camY = Double.NaN;
    private ValueAnimator anim;

    // gesture state
    private int mode = NONE, touchIdx = -1, lastTapIdx = -2;
    private float downX, downY, lastX, lastY, startDist, startZ;
    private long lastTapT = 0;
    private boolean moved;
    private double startX, startY, startW, startH, startZoomPhoto, startPX, startPY, pinchWX, pinchWY;
    private double guideX = Double.NaN, guideY = Double.NaN;

    private final Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();

    public GalleryView(Context c) {
        super(c);
        p = new Painter(c);
        dp = c.getResources().getDisplayMetrics().density;
        dash.setStyle(Paint.Style.STROKE);
        dash.setStrokeWidth(1.5f * dp);
        dash.setColor(0xFFE0338F);
        dash.setPathEffect(new DashPathEffect(new float[]{6 * dp, 4 * dp}, 0));
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setTextSize(13 * dp);
        text.setColor(0xFFFFFFFF);
        pill.setColor(0xCC222222);
    }

    public void setListener(Listener l) { listener = l; }
    public void setWall(Wall w) {
        boolean same = wall != null && w != null && wall.id.equals(w.id);
        wall = w;
        if (!same) { camX = Double.NaN; z = 1; }
        if (selected >= (w == null ? 0 : w.items.size())) selected = -1;
        invalidate();
    }
    public int getSelected() { return selected; }
    public void setSelected(int i) { selected = i; invalidate(); }
    public boolean isAdjust() { return adjust; }
    public void setAdjust(boolean a) { adjust = a; invalidate(); }
    public boolean isViewMode() { return viewMode; }
    public int getFocus() { return focus; }

    public void setViewMode(boolean v) {
        viewMode = v;
        p.editing = !v;
        focus = -1;
        animateTo(1, baseCX, baseCY);
        invalidate();
    }

    public void resetZoom() { animateTo(1, baseCX, baseCY); }
    public boolean isZoomed() { return z > 1.01f; }

    // ---------------------------------------------------------------- camera
    private void updateTransform() {
        int w = getWidth(), h = getHeight();
        p.fit(wall, w, h, (viewMode ? 10 : 14) * dp);
        s0 = p.s;
        baseCX = (w / 2f - p.ox) / s0;
        baseCY = (p.oy - h / 2f) / s0;
        if (Double.isNaN(camX)) { camX = baseCX; camY = baseCY; z = 1; }
        p.s = s0 * z;
        p.ox = (float) (w / 2f - camX * p.s);
        p.oy = (float) (h / 2f + camY * p.s);
    }

    private void animateTo(final float tz, final double tx, final double ty) {
        if (anim != null) anim.cancel();
        if (Double.isNaN(camX) || getWidth() == 0) { z = tz; camX = tx; camY = ty; invalidate(); return; }
        final float fz = z;
        final double fx = camX, fy = camY;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(420);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float t = (Float) a.getAnimatedValue();
                // zoom geometrically so it feels even
                z = (float) (fz * Math.pow(tz / fz, t));
                camX = fx + (tx - fx) * t;
                camY = fy + (ty - fy) * t;
                invalidate();
            }
        });
        anim.start();
    }

    private void focusOn(int idx) {
        if (idx < 0 || idx >= wall.items.size()) {
            focus = -1;
            animateTo(1, baseCX, baseCY);
        } else {
            Item it = wall.items.get(idx);
            focus = idx;
            float tz = (float) Math.min(getWidth() * 0.82 / (it.w * s0), getHeight() * 0.72 / (it.h * s0));
            tz = Math.max(1f, Math.min(12f, tz));
            animateTo(tz, it.x, it.y);
        }
        if (listener != null) listener.onFocus(focus);
    }

    private List<Integer> leftToRight() {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < wall.items.size(); i++) order.add(i);
        Collections.sort(order, new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                Item x = wall.items.get(a), y = wall.items.get(b);
                if (Math.abs(x.x - y.x) > 50) return Double.compare(x.x, y.x);
                return Double.compare(y.y, x.y);
            }
        });
        return order;
    }

    /** Gallery mode: step to the next (+1) or previous (-1) picture. */
    public void step(int dir) {
        if (wall.items.isEmpty()) return;
        List<Integer> order = leftToRight();
        int pos = order.indexOf(focus);
        if (pos < 0) pos = dir > 0 ? -1 : order.size();
        int np = pos + dir;
        if (np < 0 || np >= order.size()) { focusOn(-1); return; }
        focusOn(order.get(np));
    }

    // ---------------------------------------------------------------- drawing
    @Override
    protected void onDraw(Canvas c) {
        if (wall == null || getWidth() == 0) return;
        updateTransform();
        p.drawScene(c, wall, viewMode ? -1 : selected, getWidth(), getHeight());
        if (mode == MOVE && moved) {
            if (!Double.isNaN(guideX)) c.drawLine(p.X(guideX), 0, p.X(guideX), getHeight(), dash);
            if (!Double.isNaN(guideY)) c.drawLine(0, p.Y(guideY), getWidth(), p.Y(guideY), dash);
        }
        if (!viewMode && selected >= 0 && selected < wall.items.size()) {
            Item it = wall.items.get(selected);
            if (mode == PINCH_ITEM) label(c, size(it.w) + " × " + size(it.h) + " " + (wall.inch ? "in" : "cm"), p.X(it.x), p.Y(it.top()) - 22 * dp);
            else if (adjust) label(c, "Drag to move the photo · pinch to zoom", getWidth() / 2f, 22 * dp);
        }
    }

    private String size(double mm) {
        if (wall.inch) {
            double in = Math.round(mm / 25.4 * 4) / 4.0;
            return in == Math.rint(in) ? String.valueOf((long) in) : String.valueOf(in);
        }
        double cm = Math.round(mm) / 10.0;
        return cm == Math.rint(cm) ? String.valueOf((long) cm) : String.valueOf(cm);
    }

    private void label(Canvas c, String s, float x, float y) {
        float w = text.measureText(s) + 20 * dp, h = 26 * dp;
        float l = Math.max(4 * dp, Math.min(getWidth() - w - 4 * dp, x - w / 2));
        float t = Math.max(4 * dp, y - h / 2);
        rf.set(l, t, l + w, t + h);
        c.drawRoundRect(rf, h / 2, h / 2, pill);
        c.drawText(s, rf.centerX(), rf.bottom - 8.5f * dp, text);
    }

    // ---------------------------------------------------------------- touch
    private int hit(float x, float y) {
        if (wall == null) return -1;
        float slop = 6 * dp;
        for (int i = wall.items.size() - 1; i >= 0; i--) {
            Item it = wall.items.get(i);
            if (x >= p.X(it.left()) - slop && x <= p.X(it.right()) + slop && y >= p.Y(it.top()) - slop && y <= p.Y(it.bottom()) + slop) return i;
        }
        return -1;
    }

    private static float dist(MotionEvent e) {
        float dx = e.getX(0) - e.getX(1), dy = e.getY(0) - e.getY(1);
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (wall == null) return false;
        float x = e.getX(0), y = e.getY(0);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                if (anim != null) anim.cancel();
                downX = lastX = x;
                downY = lastY = y;
                moved = false;
                touchIdx = hit(x, y);
                getParent().requestDisallowInterceptTouchEvent(true);
                if (viewMode) { mode = PAN; return true; }
                if (touchIdx >= 0) {
                    Item it = wall.items.get(touchIdx);
                    if (adjust && touchIdx == selected) {
                        mode = PAN_PHOTO;
                        startPX = it.px;
                        startPY = it.py;
                    } else {
                        if (touchIdx != selected) {
                            selected = touchIdx;
                            if (listener != null) listener.onSelect(selected);
                        }
                        mode = MOVE;
                        startX = it.x;
                        startY = it.y;
                    }
                } else {
                    mode = PAN;
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_POINTER_DOWN: {
                if (e.getPointerCount() != 2) return true;
                startDist = dist(e);
                if (startDist < 10 * dp) return true;
                moved = true;
                if (viewMode) {
                    mode = WAIT;
                } else if ((mode == MOVE || mode == PAN_PHOTO) && selected >= 0) {
                    Item it = wall.items.get(selected);
                    if (adjust) {
                        mode = PINCH_PHOTO;
                        startZoomPhoto = it.zoom;
                    } else {
                        mode = PINCH_ITEM;
                        it.x = startX;
                        it.y = startY;
                        startW = it.w;
                        startH = it.h;
                    }
                } else {
                    mode = PINCH_VIEW;
                    startZ = z;
                    float mx = (e.getX(0) + e.getX(1)) / 2, my = (e.getY(0) + e.getY(1)) / 2;
                    pinchWX = (mx - p.ox) / p.s;
                    pinchWY = (p.oy - my) / p.s;
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (!moved && Math.hypot(x - downX, y - downY) > 8 * dp) moved = true;
                switch (mode) {
                    case MOVE:
                        if (moved) drag(startX + (x - downX) / p.s, startY - (y - downY) / p.s);
                        break;
                    case PAN_PHOTO: {
                        Item it = wall.items.get(selected);
                        Bitmap b = Photos.get(getContext(), it.photo);
                        if (b != null) {
                            float[] sl = p.slack(it, b);
                            if (sl[0] > 0.5f) it.px = clamp1(startPX + (x - downX) / sl[0]);
                            if (sl[1] > 0.5f) it.py = clamp1(startPY + (y - downY) / sl[1]);
                        }
                        break;
                    }
                    case PINCH_ITEM:
                        if (e.getPointerCount() >= 2) {
                            Item it = wall.items.get(selected);
                            double f = dist(e) / startDist;
                            double nw = Math.max(60, Math.min(wall.wallW, startW * f));
                            double nh = startH * nw / startW;
                            if (nh < 60) { nh = 60; nw = startW * nh / startH; }
                            it.w = Math.round(nw / 5) * 5;
                            it.h = Math.round(nh / 5) * 5;
                        }
                        break;
                    case PINCH_PHOTO:
                        if (e.getPointerCount() >= 2) {
                            Item it = wall.items.get(selected);
                            it.zoom = Math.max(1, Math.min(6, startZoomPhoto * dist(e) / startDist));
                        }
                        break;
                    case PAN:
                        if (!viewMode && z > 1.001f) {
                            camX -= (x - lastX) / p.s;
                            camY += (y - lastY) / p.s;
                        }
                        break;
                    case PINCH_VIEW:
                        if (e.getPointerCount() >= 2) {
                            z = Math.max(1f, Math.min(8f, startZ * dist(e) / startDist));
                            float mx = (e.getX(0) + e.getX(1)) / 2, my = (e.getY(0) + e.getY(1)) / 2;
                            float ns = s0 * z;
                            camX = pinchWX - (mx - getWidth() / 2f) / ns;
                            camY = pinchWY + (my - getHeight() / 2f) / ns;
                            if (z <= 1.001f) { camX = baseCX; camY = baseCY; }
                        }
                        break;
                    default:
                        break;
                }
                lastX = x;
                lastY = y;
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_POINTER_UP: {
                if (mode == PINCH_ITEM || mode == PINCH_PHOTO) {
                    if (listener != null) listener.onChanged();
                } else if (mode == PINCH_VIEW && !viewMode) {
                    if (listener != null) listener.onFocus(-2); // view zoom changed
                }
                mode = WAIT;
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP: {
                long now = System.currentTimeMillis();
                if (viewMode) {
                    float dx = x - downX, dy = y - downY;
                    if (!moved) {
                        int h = hit(x, y);
                        if (h >= 0 && h != focus) focusOn(h);
                        else focusOn(-1);
                    } else if (mode == PAN && Math.abs(dx) > 60 * dp && Math.abs(dx) > Math.abs(dy)) {
                        step(dx < 0 ? 1 : -1);
                    }
                } else if (mode == MOVE || mode == PAN_PHOTO) {
                    if (moved) {
                        if (listener != null) listener.onChanged();
                    } else {
                        if (now - lastTapT < 320 && lastTapIdx == touchIdx && listener != null) {
                            listener.onDoubleTap(touchIdx);
                            lastTapT = 0;
                        } else {
                            lastTapT = now;
                            lastTapIdx = touchIdx;
                        }
                    }
                } else if (mode == PAN && !moved) {
                    if (selected >= 0) {
                        selected = -1;
                        if (listener != null) listener.onSelect(-1);
                    }
                    lastTapIdx = -2;
                }
                mode = NONE;
                guideX = Double.NaN;
                guideY = Double.NaN;
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                mode = NONE;
                invalidate();
                return true;
            default:
                return true;
        }
    }

    private static double clamp1(double v) { return Math.max(-1, Math.min(1, v)); }

    /** Drags the selected frame, snapping its edges and centre to other frames, the gap, and the wall centre. */
    private void drag(double nx, double ny) {
        Item it = wall.items.get(selected);
        double thr = 8 * dp / p.s, g = Arrange.GAP;
        double bx = nx, bdx = thr, by = ny, bdy = thr;
        guideX = Double.NaN;
        guideY = Double.NaN;
        // candidates for the centre x, with the guide line to show
        List<double[]> cx = new ArrayList<>();
        List<double[]> cy = new ArrayList<>();
        cx.add(new double[]{wall.wallW / 2, wall.wallW / 2});
        cy.add(new double[]{1450, 1450});
        for (int j = 0; j < wall.items.size(); j++) {
            if (j == selected) continue;
            Item o = wall.items.get(j);
            cx.add(new double[]{o.x, o.x});
            cx.add(new double[]{o.left() + it.w / 2, o.left()});
            cx.add(new double[]{o.right() - it.w / 2, o.right()});
            cx.add(new double[]{o.right() + g + it.w / 2, o.right() + g});
            cx.add(new double[]{o.left() - g - it.w / 2, o.left() - g});
            cy.add(new double[]{o.y, o.y});
            cy.add(new double[]{o.top() - it.h / 2, o.top()});
            cy.add(new double[]{o.bottom() + it.h / 2, o.bottom()});
            cy.add(new double[]{o.bottom() - g - it.h / 2, o.bottom() - g});
            cy.add(new double[]{o.top() + g + it.h / 2, o.top() + g});
        }
        for (double[] cnd : cx) {
            double d = Math.abs(cnd[0] - nx);
            if (d < bdx) { bdx = d; bx = cnd[0]; guideX = cnd[1]; }
        }
        for (double[] cnd : cy) {
            double d = Math.abs(cnd[0] - ny);
            if (d < bdy) { bdy = d; by = cnd[0]; guideY = cnd[1]; }
        }
        it.x = Math.round(bx);
        it.y = Math.round(by);
    }
}
