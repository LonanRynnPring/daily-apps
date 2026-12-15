package com.dailyapps.boxpress;

import java.util.ArrayList;
import java.util.List;

/** One separately cut part of a design, such as a lid or a drawer. */
public class Piece {
    /** Ways of standing the flat sheet up in 3D space. */
    public static final int STAND_UPRIGHT = 0;
    public static final int STAND_BASE_DOWN = 1;
    public static final int STAND_BASE_UP = 2;

    public final String name;
    public final List<Panel> panels = new ArrayList<>();
    public int stand = STAND_BASE_DOWN;
    /** Position of this piece in the assembled 3D view. */
    public float ox, oy, oz;

    public Piece(String name) {
        this.name = name;
    }

    public Panel add(Panel p) {
        panels.add(p);
        return p;
    }

    public int stages() {
        int m = 0;
        for (Panel p : panels) m = Math.max(m, p.stage);
        return m + 1;
    }

    /** minX, minY, maxX, maxY of the flat outline. */
    public float[] bounds() {
        float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (Panel p : panels) {
            for (int i = 0; i < p.pts.length; i += 2) {
                b[0] = Math.min(b[0], p.pts[i]);
                b[1] = Math.min(b[1], p.pts[i + 1]);
                b[2] = Math.max(b[2], p.pts[i]);
                b[3] = Math.max(b[3], p.pts[i + 1]);
            }
        }
        return b;
    }

    /**
     * Line segments to cut (x1,y1,x2,y2): every panel edge minus the parts that are folds.
     */
    public List<float[]> cutLines() {
        List<float[]> out = new ArrayList<>();
        for (Panel p : panels) {
            int n = p.pts.length / 2;
            for (int i = 0; i < n; i++) {
                float x1 = p.pts[i * 2], y1 = p.pts[i * 2 + 1];
                float x2 = p.pts[((i + 1) % n) * 2], y2 = p.pts[((i + 1) % n) * 2 + 1];
                subtractFolds(x1, y1, x2, y2, out);
            }
        }
        return out;
    }

    private void subtractFolds(float x1, float y1, float x2, float y2, List<float[]> out) {
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.05f) return;
        float ux = dx / len, uy = dy / len;
        List<float[]> spans = new ArrayList<>();
        spans.add(new float[]{0, len});
        for (Panel h : panels) {
            if (h.parent == null) continue;
            float offA = (h.ax - x1) * uy - (h.ay - y1) * ux;
            float offB = (h.bx - x1) * uy - (h.by - y1) * ux;
            if (Math.abs(offA) > 0.05f || Math.abs(offB) > 0.05f) continue;
            float ta = (h.ax - x1) * ux + (h.ay - y1) * uy;
            float tb = (h.bx - x1) * ux + (h.by - y1) * uy;
            float lo = Math.min(ta, tb), hi = Math.max(ta, tb);
            List<float[]> next = new ArrayList<>();
            for (float[] s : spans) {
                if (hi <= s[0] || lo >= s[1]) {
                    next.add(s);
                    continue;
                }
                if (lo > s[0] + 0.05f) next.add(new float[]{s[0], lo});
                if (hi < s[1] - 0.05f) next.add(new float[]{hi, s[1]});
            }
            spans = next;
        }
        for (float[] s : spans) {
            out.add(new float[]{x1 + ux * s[0], y1 + uy * s[0], x1 + ux * s[1], y1 + uy * s[1]});
        }
    }
}
