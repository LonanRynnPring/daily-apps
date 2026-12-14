package com.dailyapps.tessella;

import java.util.ArrayList;
import java.util.List;

/** The maths: builds the tile outline from its free edges and lays copies out over the plane. */
final class Geometry {
    private Geometry() {
    }

    /** Affine transform {a, b, c, d, tx, ty}: x' = ax + by + tx, y' = cx + dy + ty. */
    static float[] shift(float x, float y) {
        return new float[]{1, 0, 0, 1, x, y};
    }

    static float[] rotate(float[] pivot, double angle) {
        float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
        return new float[]{c, -s, s, c,
                pivot[0] - c * pivot[0] + s * pivot[1],
                pivot[1] - s * pivot[0] - c * pivot[1]};
    }

    private static float[] rotateFromTo(float[] pivot, float[] from, float[] to) {
        double a = Math.atan2(to[1] - pivot[1], to[0] - pivot[0])
                - Math.atan2(from[1] - pivot[1], from[0] - pivot[0]);
        return rotate(pivot, a);
    }

    static float[] apply(float[] m, float[] p) {
        return new float[]{m[0] * p[0] + m[1] * p[1] + m[4], m[2] * p[0] + m[3] * p[1] + m[5]};
    }

    /** World position of an (along, outward) point on the edge a to b. */
    static float[] onEdge(float[] a, float[] b, float t, float n) {
        float dx = b[0] - a[0], dy = b[1] - a[1];
        return new float[]{a[0] + t * dx - n * dy, a[1] + t * dy + n * dx};
    }

    static float[] toEdge(float[] a, float[] b, float x, float y) {
        float dx = b[0] - a[0], dy = b[1] - a[1];
        float len = dx * dx + dy * dy;
        return new float[]{((x - a[0]) * dx + (y - a[1]) * dy) / len,
                (-(x - a[0]) * dy + (y - a[1]) * dx) / len};
    }

    /** Control polyline of one free edge, from its first corner to its last. */
    static List<float[]> control(Design d, int freeIndex) {
        float[][] v = Design.vertices(d.type);
        int e = Design.freeEdges(d.type)[freeIndex];
        float[] a = v[e], b = v[(e + 1) % v.length];
        List<float[]> pts = d.edges.get(freeIndex);
        List<float[]> out = new ArrayList<>();
        out.add(a);
        for (float[] p : pts) out.add(onEdge(a, b, p[0], p[1]));
        if (Design.isHalf(d.type, freeIndex)) {
            out.add(onEdge(a, b, 0.5f, 0));
            for (int i = pts.size() - 1; i >= 0; i--) {
                out.add(onEdge(a, b, 1 - pts.get(i)[0], -pts.get(i)[1]));
            }
        }
        out.add(b);
        return out;
    }

    /** For each polygon edge, the index of the free edge it is copied from. */
    static int[] sources(int type) {
        int[] free = Design.freeEdges(type);
        int[] src = new int[Design.vertices(type).length];
        for (int i = 0; i < free.length; i++) src[free[i]] = i;
        switch (type) {
            case Design.SLIDE:
            case Design.GLIDE:
                src[2] = 0;
                src[1] = 1;
                break;
            case Design.PINWHEEL:
                src[3] = 0;
                src[1] = 1;
                break;
            case Design.HEX_SLIDE:
                src[3] = 0;
                src[4] = 1;
                src[5] = 2;
                break;
            case Design.HEX_SPIN:
                src[1] = 0;
                src[3] = 1;
                src[5] = 2;
                break;
            case Design.TRI_SPIN:
                src[2] = 0;
                break;
            default:
                break;
        }
        return src;
    }

    private static float[] mapping(int type, int edge) {
        float[][] v = Design.vertices(type);
        switch (type) {
            case Design.SLIDE:
                return edge == 2 ? shift(0, 1) : shift(1, 0);
            case Design.GLIDE:
                return edge == 2 ? new float[]{-1, 0, 0, 1, 1, 1} : shift(1, 0);
            case Design.PINWHEEL:
                return edge == 3 ? rotateFromTo(v[0], v[1], v[3]) : rotateFromTo(v[2], v[3], v[1]);
            case Design.HEX_SLIDE: {
                int s = edge - 3;
                return shift(-(v[s][0] + v[s + 1][0]), -(v[s][1] + v[s + 1][1]));
            }
            case Design.HEX_SPIN:
                return rotateFromTo(v[edge], v[edge - 1], v[(edge + 1) % 6]);
            default:
                return rotateFromTo(v[0], v[1], v[2]);
        }
    }

    /** The sampled curve of every polygon edge, each running corner to corner. */
    static List<List<float[]>> edgeCurves(Design d) {
        float[][] v = Design.vertices(d.type);
        int[] free = Design.freeEdges(d.type);
        int[] src = sources(d.type);
        List<List<float[]>> result = new ArrayList<>();
        for (int e = 0; e < v.length; e++) {
            List<float[]> c = control(d, src[e]);
            if (free[src[e]] != e) {
                float[] m = mapping(d.type, e);
                List<float[]> moved = new ArrayList<>();
                for (float[] p : c) moved.add(apply(m, p));
                float[] first = moved.get(0), last = moved.get(moved.size() - 1);
                if (dist(first, v[e]) > dist(last, v[e])) {
                    List<float[]> rev = new ArrayList<>();
                    for (int i = moved.size() - 1; i >= 0; i--) rev.add(moved.get(i));
                    moved = rev;
                }
                c = moved;
            }
            result.add(d.smooth ? smooth(c) : c);
        }
        return result;
    }

    static float dist(float[] a, float[] b) {
        return (float) Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    /** Catmull-Rom spline through the control points. */
    private static List<float[]> smooth(List<float[]> c) {
        List<float[]> out = new ArrayList<>();
        int n = c.size();
        for (int i = 0; i < n - 1; i++) {
            float[] p0 = c.get(Math.max(0, i - 1)), p1 = c.get(i), p2 = c.get(i + 1),
                    p3 = c.get(Math.min(n - 1, i + 2));
            for (int s = 0; s < 6; s++) {
                float t = s / 6f, t2 = t * t, t3 = t2 * t;
                float[] q = new float[2];
                for (int k = 0; k < 2; k++) {
                    q[k] = 0.5f * (2 * p1[k] + (p2[k] - p0[k]) * t
                            + (2 * p0[k] - 5 * p1[k] + 4 * p2[k] - p3[k]) * t2
                            + (3 * p1[k] - p0[k] - 3 * p2[k] + p3[k]) * t3);
                }
                out.add(q);
            }
        }
        out.add(c.get(n - 1));
        return out;
    }

    static boolean selfCrosses(Design d) {
        List<float[]> o = new ArrayList<>();
        for (List<float[]> e : edgeCurves(d)) o.addAll(e.subList(0, e.size() - 1));
        int n = o.size();
        for (int i = 0; i < n; i++) {
            float[] a = o.get(i), b = o.get((i + 1) % n);
            for (int j = i + 2; j < n; j++) {
                if (i == 0 && j == n - 1) continue;
                float[] c = o.get(j), e = o.get((j + 1) % n);
                if (side(a, b, c) * side(a, b, e) < -1e-12f && side(c, e, a) * side(c, e, b) < -1e-12f) {
                    return true;
                }
            }
        }
        return false;
    }

    private static float side(float[] a, float[] b, float[] p) {
        return (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0]);
    }

    static class Placement {
        final float[] m;
        final int color;

        Placement(float[] m, int color) {
            this.m = m;
            this.color = color;
        }
    }

    private static float[] then(float[] m, float x, float y) {
        float[] r = m.clone();
        r[4] += x;
        r[5] += y;
        return r;
    }

    /** All tile copies whose centre falls in the given rectangle (tile units), with a margin. */
    static List<Placement> tiling(int type, float left, float top, float right, float bottom) {
        List<Placement> out = new ArrayList<>();
        float[][] v = Design.vertices(type);
        float[] centre = new float[2];
        for (float[] p : v) {
            centre[0] += p[0] / v.length;
            centre[1] += p[1] / v.length;
        }
        float reach = Math.max(Math.max(Math.abs(left), Math.abs(right)),
                Math.max(Math.abs(top), Math.abs(bottom)));
        int n = (int) (reach * 1.6f) + 3;
        float margin = 1.8f;
        float root3 = 1.7320508f;
        for (int i = -n; i <= n; i++) {
            for (int j = -n; j <= n; j++) {
                List<Placement> cell = new ArrayList<>();
                int parity = (i + j) & 1;
                switch (type) {
                    case Design.SLIDE:
                        cell.add(new Placement(shift(i, j), parity));
                        break;
                    case Design.GLIDE:
                        cell.add(new Placement((j & 1) == 0 ? shift(i, j)
                                : new float[]{-1, 0, 0, 1, i + 1, j}, parity));
                        break;
                    case Design.HALFTURN:
                        cell.add(new Placement(parity == 0 ? shift(i, j)
                                : new float[]{-1, 0, 0, -1, i + 1, j + 1}, parity));
                        break;
                    case Design.PINWHEEL:
                        for (int k = 0; k < 4; k++) {
                            cell.add(new Placement(then(rotate(v[0], k * Math.PI / 2), 2 * i, 2 * j), k % 2));
                        }
                        break;
                    case Design.HEX_SLIDE:
                        cell.add(new Placement(shift(1.5f * i, root3 / 2 * i + root3 * j),
                                Math.floorMod(i - j, 3)));
                        break;
                    case Design.HEX_SPIN:
                        for (int k = 0; k < 3; k++) {
                            cell.add(new Placement(then(rotate(v[1], k * 2 * Math.PI / 3),
                                    1.5f * i + 3f * j, 1.5f * root3 * i), k));
                        }
                        break;
                    default:
                        for (int k = 0; k < 6; k++) {
                            cell.add(new Placement(then(rotate(v[0], k * Math.PI / 3),
                                    1.5f * i, root3 / 2 * i + root3 * j), k % 2));
                        }
                        break;
                }
                for (Placement p : cell) {
                    float[] c = apply(p.m, centre);
                    if (c[0] > left - margin && c[0] < right + margin
                            && c[1] > top - margin && c[1] < bottom + margin) {
                        out.add(p);
                    }
                }
            }
        }
        return out;
    }
}
