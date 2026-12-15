package com.dailyapps.boxpress;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Orthographic 3D view of the pieces folding up. Drag to turn it. */
public class FoldView extends View {
    private static final class Face {
        Panel panel;
        float[] screen;
        float depth;
        boolean outside;
        float light;
    }

    private static final class Group {
        final List<Face> faces = new ArrayList<>();
        float depth;
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private List<Piece> pieces = new ArrayList<>();
    private BoxSpec spec = new BoxSpec();
    private float fold = 1f;
    private float yaw = -0.55f, pitch = 0.55f;
    private float lastX, lastY;
    private boolean interactive = true;

    public FoldView(Context context) {
        super(context);
    }

    public void show(BoxSpec s, List<Piece> list) {
        spec = s;
        pieces = list;
        invalidate();
    }

    public void setFold(float f) {
        fold = Math.max(0, Math.min(1, f));
        invalidate();
    }

    public float getFold() {
        return fold;
    }

    public void setThumbnail() {
        interactive = false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!interactive) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            yaw += (e.getX() - lastX) * 0.01f;
            pitch = Math.max(-1.5f, Math.min(1.5f, pitch + (e.getY() - lastY) * 0.008f));
            invalidate();
        }
        lastX = e.getX();
        lastY = e.getY();
        return true;
    }

    private static float ease(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    /** Position of a point of the flat sheet after the panel and its parents have folded. */
    private float[] folded(Piece piece, Panel panel, float x, float y) {
        float px = x, py = y, pz = 0;
        int stages = piece.stages();
        for (Panel p = panel; p != null && p.parent != null; p = p.parent) {
            float a = p.angle * ease(fold * stages - p.stage);
            float dx = p.bx - p.ax, dy = p.by - p.ay;
            float len = (float) Math.hypot(dx, dy);
            if (len == 0) continue;
            dx /= len;
            dy /= len;
            float vx = px - p.ax, vy = py - p.ay, vz = pz;
            float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            float dot = dx * vx + dy * vy;
            px = p.ax + vx * cos + (dy * vz) * sin + dx * dot * (1 - cos);
            py = p.ay + vy * cos + (-dx * vz) * sin + dy * dot * (1 - cos);
            pz = vz * cos + (dx * vy - dy * vx) * sin;
        }
        return new float[]{px, py, pz};
    }

    private List<Group> layout() {
        List<Group> groups = new ArrayList<>();
        float t = ease(fold);
        // While flat the pieces sit side by side; they move into place as they fold.
        float total = 0;
        for (Piece p : pieces) {
            float[] b = p.bounds();
            total += b[2] - b[0] + 10;
        }
        float cursor = -total / 2;
        float cosY = (float) Math.cos(yaw), sinY = (float) Math.sin(yaw);
        float cosP = (float) Math.cos(pitch), sinP = (float) Math.sin(pitch);
        for (Piece piece : pieces) {
            float[] b = piece.bounds();
            Panel root = piece.panels.get(0);
            float rx = root.cx(), ry = root.cy();
            float flatShift = cursor - (b[0] - rx);
            float flatMid = (b[1] + b[3]) / 2 - ry;
            cursor += b[2] - b[0] + 10;
            Group group = new Group();
            for (Panel panel : piece.panels) {
                int n = panel.pts.length / 2;
                Face face = new Face();
                face.panel = panel;
                face.screen = new float[n * 2];
                float[][] world = new float[n][];
                for (int i = 0; i < n; i++) {
                    float[] m = folded(piece, panel, panel.pts[i * 2], panel.pts[i * 2 + 1]);
                    float x = m[0] - rx, y = m[1] - ry, z = m[2];
                    // Side by side while flat, moving into the assembled position as it folds.
                    float wx = x + piece.ox * t + flatShift * (1 - t);
                    float wy, wz;
                    if (piece.stand == Piece.STAND_UPRIGHT) {
                        wy = -y + flatMid * (1 - t);
                        wz = z;
                    } else if (piece.stand == Piece.STAND_BASE_DOWN) {
                        wy = -z + piece.oy * t;
                        wz = -y + piece.oz * t + flatMid * (1 - t);
                    } else {
                        wy = z + piece.oy * t;
                        wz = y + piece.oz * t - flatMid * (1 - t);
                    }
                    float x1 = wx * cosY - wz * sinY;
                    float z1 = wx * sinY + wz * cosY;
                    float y2 = wy * cosP - z1 * sinP;
                    float z2 = wy * sinP + z1 * cosP;
                    world[i] = new float[]{x1, y2, z2};
                    face.screen[i * 2] = x1;
                    face.screen[i * 2 + 1] = -y2;
                    face.depth += z2 / n;
                }
                // Winding on screen compared with winding on the sheet tells which side shows.
                double flatArea = area(panel.pts), screenArea = area(face.screen);
                face.outside = flatArea * screenArea > 0;
                float ux = world[1][0] - world[0][0], uy = world[1][1] - world[0][1],
                        uz = world[1][2] - world[0][2];
                float vx = world[n - 1][0] - world[0][0], vy = world[n - 1][1] - world[0][1],
                        vz = world[n - 1][2] - world[0][2];
                float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
                float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (nl == 0) nl = 1;
                face.light = 0.68f + 0.32f * Math.abs(nz * 0.8f + ny * 0.45f - nx * 0.25f) / nl;
                face.light = Math.min(1, face.light);
                group.faces.add(face);
                group.depth += face.depth;
            }
            group.depth /= Math.max(1, group.faces.size());
            // Faces seen from inside are behind faces seen from outside on a box.
            Collections.sort(group.faces, (p, q) -> Float.compare(key(p), key(q)));
            groups.add(group);
        }
        Collections.sort(groups, (p, q) -> Float.compare(p.depth, q.depth));
        return groups;
    }

    private static float key(Face f) {
        float k = f.depth;
        if (f.outside) k += 100000;
        if (f.panel.flap) k += f.outside ? -2000 : 2000;
        return k;
    }

    private static double area(float[] p) {
        double a = 0;
        int n = p.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            a += (double) p[i * 2] * p[j * 2 + 1] - (double) p[j * 2] * p[i * 2 + 1];
        }
        return a;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (pieces.isEmpty() || getWidth() == 0) return;
        List<Group> groups = layout();
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (Group g : groups) {
            for (Face f : g.faces) {
                for (int i = 0; i < f.screen.length; i += 2) {
                    minX = Math.min(minX, f.screen[i]);
                    maxX = Math.max(maxX, f.screen[i]);
                    minY = Math.min(minY, f.screen[i + 1]);
                    maxY = Math.max(maxY, f.screen[i + 1]);
                }
            }
        }
        float scale = 0.9f * Math.min(getWidth() / Math.max(1, maxX - minX),
                getHeight() / Math.max(1, maxY - minY));
        float dx = getWidth() / 2f - (minX + maxX) / 2 * scale;
        float dy = getHeight() / 2f - (minY + maxY) / 2 * scale;
        float density = getResources().getDisplayMetrics().density;
        for (Group g : groups) {
            for (Face f : g.faces) {
                for (int i = 0; i < f.screen.length; i += 2) {
                    f.screen[i] = f.screen[i] * scale + dx;
                    f.screen[i + 1] = f.screen[i + 1] * scale + dy;
                }
                drawFace(canvas, f, density);
            }
        }
    }

    private void drawFace(Canvas canvas, Face f, float density) {
        Path path = new Path();
        path.moveTo(f.screen[0], f.screen[1]);
        for (int i = 2; i < f.screen.length; i += 2) path.lineTo(f.screen[i], f.screen[i + 1]);
        path.close();
        paint.reset();
        paint.setAntiAlias(true);
        boolean drawn = false;
        if (f.outside) {
            float[] p = f.panel.pts;
            float[] src = {p[0], p[1], p[2], p[3], p[4], p[5]};
            float[] dst = {f.screen[0], f.screen[1], f.screen[2], f.screen[3],
                    f.screen[4], f.screen[5]};
            if (Math.abs(area(dst)) > 4 && Art.affine(matrix, src, dst)) {
                canvas.save();
                canvas.concat(matrix);
                Art.decorate(canvas, f.panel, spec, paint);
                canvas.restore();
                drawn = true;
            }
        }
        if (!drawn) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(f.outside ? Art.base(spec.colour) : 0xFFE9DCC3);
            canvas.drawPath(path, paint);
        }
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(((int) ((1 - f.light) * 200)) << 24);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(density);
        paint.setColor(0x80402A10);
        canvas.drawPath(path, paint);
    }
}
