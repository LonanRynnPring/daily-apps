package com.dailyapps.tessella;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** The workbench: one large tile whose edges can be bent, redrawn or decorated. */
class ShapeView extends View {
    static final int BEND = 0, REDRAW = 1, DELETE = 2, DOODLE = 3, DOT = 4;

    interface Listener {
        /** Called just before the design is changed, so it can be saved for undo. */
        void beforeChange();

        void changed();

        void message(String text);
    }

    private static final int[] EDGE_COLOURS = {0xffffd166, 0xff06d6a0, 0xffef476f, 0xff4cc9f0};

    private Design design;
    private final Listener listener;
    private int mode = BEND;
    int inkColour = 0;
    private float scale, ox, oy;
    private int dragEdge = -1, dragPoint = -1;
    private final List<float[]> trail = new ArrayList<>();
    private Design.Stroke drawing;
    private boolean crosses;
    private final float dp;

    ShapeView(Context context, Design design, Listener listener) {
        super(context);
        this.listener = listener;
        dp = context.getResources().getDisplayMetrics().density;
        setDesign(design);
    }

    void setDesign(Design d) {
        design = d;
        crosses = Geometry.selfCrosses(d);
        dragEdge = -1;
        drawing = null;
        trail.clear();
        invalidate();
    }

    void setMode(int m) {
        mode = m;
        trail.clear();
        invalidate();
    }

    private void layoutTile() {
        float[][] v = Design.vertices(design.type);
        float minX = 9, maxX = -9, minY = 9, maxY = -9;
        for (float[] p : v) {
            minX = Math.min(minX, p[0]);
            maxX = Math.max(maxX, p[0]);
            minY = Math.min(minY, p[1]);
            maxY = Math.max(maxY, p[1]);
        }
        scale = Math.min(getWidth() * 0.62f / (maxX - minX), getHeight() * 0.62f / (maxY - minY));
        ox = getWidth() / 2f - (minX + maxX) / 2 * scale;
        oy = getHeight() / 2f - (minY + maxY) / 2 * scale;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        layoutTile();
        canvas.drawColor(0xff14141c);
        Renderer.Options ghost = new Renderer.Options();
        ghost.alpha = 60;
        ghost.skipHome = true;
        Renderer.draw(canvas, design, ox, oy, scale, getWidth(), getHeight(), ghost);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        List<List<float[]>> curves = Geometry.edgeCurves(design);
        Path path = new Path();
        boolean first = true;
        for (List<float[]> c : curves) {
            for (float[] p : c) {
                if (first) path.moveTo(sx(p), sy(p));
                else path.lineTo(sx(p), sy(p));
                first = false;
            }
        }
        path.close();
        fill.setColor(Renderer.PALETTES[design.palette][0]);
        canvas.drawPath(path, fill);
        Renderer.drawStrokes(canvas, design, Geometry.shift(0, 0), ox, oy, scale, 255, fill, line, path);

        int[] src = Geometry.sources(design.type);
        int[] free = Design.freeEdges(design.type);
        boolean editing = mode <= DELETE;
        for (int e = 0; e < curves.size(); e++) {
            path.rewind();
            List<float[]> c = curves.get(e);
            path.moveTo(sx(c.get(0)), sy(c.get(0)));
            for (float[] p : c) path.lineTo(sx(p), sy(p));
            line.setColor(EDGE_COLOURS[src[e]]);
            boolean isFree = free[src[e]] == e;
            line.setStrokeWidth((isFree ? 4 : 2.5f) * dp);
            line.setPathEffect(isFree ? null : new DashPathEffect(new float[]{8 * dp, 6 * dp}, 0));
            canvas.drawPath(path, line);
        }
        line.setPathEffect(null);

        if (editing) {
            for (int i = 0; i < free.length; i++) {
                List<float[]> c = Geometry.control(design, i);
                for (int k = 1; k <= design.edges.get(i).size(); k++) {
                    float[] p = c.get(k);
                    fill.setColor(mode == DELETE ? 0xffff5555 : 0xffffffff);
                    canvas.drawCircle(sx(p), sy(p), 9 * dp, fill);
                    fill.setColor(EDGE_COLOURS[i]);
                    canvas.drawCircle(sx(p), sy(p), 5 * dp, fill);
                }
            }
            fill.setColor(0xff8888a0);
            for (float[] p : Design.vertices(design.type)) canvas.drawCircle(sx(p), sy(p), 5 * dp, fill);
        }
        if (trail.size() > 1) {
            line.setColor(0xffffffff);
            line.setStrokeWidth(3 * dp);
            path.rewind();
            path.moveTo(trail.get(0)[0], trail.get(0)[1]);
            for (float[] p : trail) path.lineTo(p[0], p[1]);
            canvas.drawPath(path, line);
        }
        if (crosses) {
            fill.setColor(0xffff7777);
            fill.setTextSize(13 * dp);
            fill.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("Edges cross: tiles will overlap", getWidth() / 2f, getHeight() - 8 * dp, fill);
        }
    }

    private float sx(float[] p) {
        return ox + p[0] * scale;
    }

    private float sy(float[] p) {
        return oy + p[1] * scale;
    }

    private float[] unit(float x, float y) {
        return new float[]{(x - ox) / scale, (y - oy) / scale};
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        float x = ev.getX(), y = ev.getY();
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
            layoutTile();
            down(x, y);
        } else if (action == MotionEvent.ACTION_MOVE) {
            move(x, y);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            up();
        }
        invalidate();
        return true;
    }

    private void down(float x, float y) {
        if (mode == DOT) {
            listener.beforeChange();
            Design.Stroke s = new Design.Stroke();
            s.color = inkColour;
            s.dot = true;
            s.pts.add(unit(x, y));
            design.strokes.add(s);
            listener.changed();
        } else if (mode == DOODLE) {
            listener.beforeChange();
            drawing = new Design.Stroke();
            drawing.color = inkColour;
            drawing.pts.add(unit(x, y));
            design.strokes.add(drawing);
        } else if (mode == REDRAW) {
            trail.clear();
            trail.add(new float[]{x, y});
        } else {
            grab(x, y);
        }
    }

    private void grab(float x, float y) {
        dragEdge = -1;
        float best = 26 * dp;
        for (int i = 0; i < design.edges.size(); i++) {
            List<float[]> c = Geometry.control(design, i);
            for (int k = 1; k <= design.edges.get(i).size(); k++) {
                float dist = (float) Math.hypot(x - sx(c.get(k)), y - sy(c.get(k)));
                if (dist < best) {
                    best = dist;
                    dragEdge = i;
                    dragPoint = k - 1;
                }
            }
        }
        if (dragEdge >= 0) {
            listener.beforeChange();
            if (mode == DELETE) {
                design.edges.get(dragEdge).remove(dragPoint);
                dragEdge = -1;
                crosses = Geometry.selfCrosses(design);
                listener.changed();
            }
            return;
        }
        if (mode == DELETE) return;
        // No handle under the finger: add one on the nearest free edge segment.
        best = 24 * dp;
        int edge = -1, at = 0;
        for (int i = 0; i < design.edges.size(); i++) {
            List<float[]> c = Geometry.control(design, i);
            int segments = design.edges.get(i).size() + 1;
            for (int k = 0; k < segments; k++) {
                float ax = sx(c.get(k)), ay = sy(c.get(k));
                float dx = sx(c.get(k + 1)) - ax, dy = sy(c.get(k + 1)) - ay;
                float len = dx * dx + dy * dy;
                float t = len == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / len));
                float dist = (float) Math.hypot(x - ax - t * dx, y - ay - t * dy);
                if (dist < best) {
                    best = dist;
                    edge = i;
                    at = k;
                }
            }
        }
        if (edge >= 0 && design.edges.get(edge).size() < 14) {
            listener.beforeChange();
            design.edges.get(edge).add(at, new float[]{0, 0});
            dragEdge = edge;
            dragPoint = at;
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            move(x, y);
        }
    }

    private void move(float x, float y) {
        if (drawing != null) {
            float[] u = unit(x, y);
            if (drawing.pts.size() < 200
                    && Geometry.dist(u, drawing.pts.get(drawing.pts.size() - 1)) > 0.015f) {
                drawing.pts.add(u);
            }
        } else if (mode == REDRAW && !trail.isEmpty()) {
            trail.add(new float[]{x, y});
        } else if (dragEdge >= 0) {
            float[][] v = Design.vertices(design.type);
            int e = Design.freeEdges(design.type)[dragEdge];
            float[] u = unit(x, y);
            float[] tn = Geometry.toEdge(v[e], v[(e + 1) % v.length], u[0], u[1]);
            boolean half = Design.isHalf(design.type, dragEdge);
            float[] p = design.edges.get(dragEdge).get(dragPoint);
            p[0] = Math.max(-0.4f, Math.min(half ? 0.65f : 1.4f, tn[0]));
            p[1] = Math.max(-0.75f, Math.min(0.75f, tn[1]));
        }
    }

    private void up() {
        if (drawing != null) {
            drawing = null;
            listener.changed();
        } else if (mode == REDRAW) {
            applyTrail();
            trail.clear();
        } else if (dragEdge >= 0) {
            dragEdge = -1;
            crosses = Geometry.selfCrosses(design);
            listener.changed();
        }
    }

    /** Turns a finger trail drawn between two corners into the shape of that edge. */
    private void applyTrail() {
        if (trail.size() < 4) return;
        float[][] v = Design.vertices(design.type);
        int[] free = Design.freeEdges(design.type);
        float[] start = trail.get(0), end = trail.get(trail.size() - 1);
        int best = -1;
        boolean reverse = false;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < free.length; i++) {
            float[] a = v[free[i]], b = v[(free[i] + 1) % v.length];
            float forward = (float) (Math.hypot(start[0] - sx(a), start[1] - sy(a))
                    + Math.hypot(end[0] - sx(b), end[1] - sy(b)));
            float backward = (float) (Math.hypot(start[0] - sx(b), start[1] - sy(b))
                    + Math.hypot(end[0] - sx(a), end[1] - sy(a)));
            if (Math.min(forward, backward) < bestDist) {
                bestDist = Math.min(forward, backward);
                best = i;
                reverse = backward < forward;
            }
        }
        if (best < 0 || bestDist > 140 * dp) {
            listener.message("Draw from one corner to the next along a solid edge");
            return;
        }
        float length = 0;
        for (int i = 1; i < trail.size(); i++) length += Geometry.dist(trail.get(i - 1), trail.get(i));
        boolean half = Design.isHalf(design.type, best);
        // A half-turn edge only needs the first half of the trail.
        float usable = half ? length / 2 : length;
        int count = half ? 4 : 9;
        float[] a = v[free[best]], b = v[(free[best] + 1) % v.length];
        List<float[]> points = new ArrayList<>();
        float walked = 0;
        int next = 1;
        int size = trail.size();
        for (int i = 1; i < size && next <= count; i++) {
            float[] p = trail.get(reverse ? size - i : i - 1);
            float[] q = trail.get(reverse ? size - 1 - i : i);
            float seg = Geometry.dist(p, q);
            while (next <= count && seg > 0 && walked + seg >= usable * next / (count + 1)) {
                float f = (usable * next / (count + 1) - walked) / seg;
                float[] u = unit(p[0] + (q[0] - p[0]) * f, p[1] + (q[1] - p[1]) * f);
                float[] tn = Geometry.toEdge(a, b, u[0], u[1]);
                points.add(new float[]{Math.max(-0.4f, Math.min(half ? 0.65f : 1.4f, tn[0])),
                        Math.max(-0.75f, Math.min(0.75f, tn[1]))});
                next++;
            }
            walked += seg;
        }
        if (points.isEmpty()) return;
        listener.beforeChange();
        design.edges.get(best).clear();
        design.edges.get(best).addAll(points);
        crosses = Geometry.selfCrosses(design);
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        listener.changed();
    }
}
