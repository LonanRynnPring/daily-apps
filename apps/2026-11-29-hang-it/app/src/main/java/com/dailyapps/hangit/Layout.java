package com.dailyapps.hangit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Works out where every frame sits on the wall and where each nail goes. */
public final class Layout {
    private Layout() {}

    public static class Nail {
        public double x, y;      // x from the wall's left edge, y above the floor
        public int frame;        // index into wall.frames
        public String which;     // "", "left ring" or "right ring"
        public int number;       // 1-based, after sorting left to right
    }

    public static class Plan {
        public double[] left, top;          // per frame: left edge x, top edge height above floor
        public final List<Nail> nails = new ArrayList<>();
        public double minX, maxX, minY, maxY; // bounding box of all frames
        public final List<String> warnings = new ArrayList<>();

        public double right(Wall w, int i) { return left[i] + w.frames.get(i).w; }
        public double bottom(Wall w, int i) { return top[i] - w.frames.get(i).h; }
    }

    public static Plan compute(Wall w) {
        int n = w.frames.size();
        Plan p = new Plan();
        p.left = new double[n];
        p.top = new double[n];
        if (n == 0) return p;

        if (w.mode == Wall.FREE) {
            for (int i = 0; i < n; i++) {
                Frame f = w.frames.get(i);
                p.left[i] = f.x;
                p.top[i] = f.top;
            }
        } else {
            // local coordinates: x to the right, y up; centre placed later
            double[] lx = new double[n], ly = new double[n]; // left, top in local coords
            if (w.mode == Wall.GRID) {
                int cols = Math.max(1, Math.min(w.cols, n));
                int rows = (n + cols - 1) / cols;
                double[] colW = new double[cols];
                double[] rowH = new double[rows];
                for (int i = 0; i < n; i++) {
                    Frame f = w.frames.get(i);
                    colW[i % cols] = Math.max(colW[i % cols], f.w);
                    rowH[i / cols] = Math.max(rowH[i / cols], f.h);
                }
                double[] colX = new double[cols];
                double acc = 0;
                for (int c = 0; c < cols; c++) { colX[c] = acc; acc += colW[c] + w.gap; }
                double[] rowTop = new double[rows];
                acc = 0;
                for (int r = 0; r < rows; r++) { rowTop[r] = -acc; acc += rowH[r] + w.gap; }
                for (int i = 0; i < n; i++) {
                    Frame f = w.frames.get(i);
                    int c = i % cols, r = i / cols;
                    lx[i] = colX[c] + (colW[c] - f.w) / 2;
                    ly[i] = rowTop[r] - (rowH[r] - f.h) / 2;
                }
            } else {
                double x = 0;
                for (int i = 0; i < n; i++) {
                    Frame f = w.frames.get(i);
                    lx[i] = x;
                    x += f.w + w.gap;
                    if (w.mode == Wall.STAIRS) {
                        ly[i] = i * w.stairRise + f.h / 2; // centres climb by stairRise
                    } else if (w.align == Wall.ALIGN_TOPS) {
                        ly[i] = 0;
                    } else if (w.align == Wall.ALIGN_BOTTOMS) {
                        ly[i] = f.h;
                    } else {
                        ly[i] = f.h / 2;
                    }
                }
            }
            double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                Frame f = w.frames.get(i);
                minX = Math.min(minX, lx[i]);
                maxX = Math.max(maxX, lx[i] + f.w);
                maxY = Math.max(maxY, ly[i]);
                minY = Math.min(minY, ly[i] - f.h);
            }
            double dx = w.groupX - (minX + maxX) / 2;
            double dy;
            if (w.anchor == Wall.ANCHOR_FURNITURE) {
                dy = (w.furnH + w.furnGap) - minY;
            } else {
                dy = w.centreH - (minY + maxY) / 2;
            }
            for (int i = 0; i < n; i++) {
                p.left[i] = lx[i] + dx;
                p.top[i] = ly[i] + dy;
            }
        }

        p.minX = Double.MAX_VALUE; p.maxX = -Double.MAX_VALUE; p.minY = Double.MAX_VALUE; p.maxY = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            Frame f = w.frames.get(i);
            p.minX = Math.min(p.minX, p.left[i]);
            p.maxX = Math.max(p.maxX, p.left[i] + f.w);
            p.maxY = Math.max(p.maxY, p.top[i]);
            p.minY = Math.min(p.minY, p.top[i] - f.h);
            double ny = p.top[i] - f.drop;
            double cx = p.left[i] + f.w / 2;
            if (f.hanger == Frame.TWO_RINGS) {
                double s = Math.min(f.ringSpacing, f.w);
                p.nails.add(nail(cx - s / 2, ny, i, "left ring"));
                p.nails.add(nail(cx + s / 2, ny, i, "right ring"));
            } else {
                p.nails.add(nail(cx, ny, i, ""));
            }
        }
        Collections.sort(p.nails, new Comparator<Nail>() {
            @Override
            public int compare(Nail a, Nail b) {
                if (Math.abs(a.x - b.x) > 0.5) return Double.compare(a.x, b.x);
                return Double.compare(b.y, a.y);
            }
        });
        for (int k = 0; k < p.nails.size(); k++) p.nails.get(k).number = k + 1;

        // warnings
        if (p.minX < 0 || p.maxX > w.wallW) p.warnings.add("Some frames run past the side of the wall.");
        if (p.maxY > w.wallH) p.warnings.add("Some frames go above the ceiling.");
        if (p.minY < 0) p.warnings.add("Some frames go below the floor.");
        if (w.furniture) {
            double fl = w.groupX - w.furnW / 2, fr = w.groupX + w.furnW / 2;
            for (int i = 0; i < n; i++) {
                double l = p.left[i], r = l + w.frames.get(i).w, b = p.top[i] - w.frames.get(i).h;
                if (r > fl && l < fr && b < w.furnH) { p.warnings.add("A frame dips behind the furniture."); break; }
            }
        }
        outer:
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                Frame a = w.frames.get(i), b = w.frames.get(j);
                boolean ox = p.left[i] < p.left[j] + b.w - 1 && p.left[j] < p.left[i] + a.w - 1;
                boolean oy = p.top[i] - a.h < p.top[j] - 1 && p.top[j] - b.h < p.top[i] - 1;
                if (ox && oy) { p.warnings.add("Frames " + a.label + " and " + b.label + " overlap."); break outer; }
            }
        }
        return p;
    }

    private static Nail nail(double x, double y, int frame, String which) {
        Nail nl = new Nail();
        nl.x = x; nl.y = y; nl.frame = frame; nl.which = which;
        return nl;
    }

    /** Height of a nail as the user measures it (from floor or ceiling). */
    public static double measuredHeight(Wall w, Nail n) {
        return w.fromCeiling ? w.wallH - n.y : n.y;
    }

    /** Copies the computed positions into the frames, ready for the Free layout. */
    public static void freeze(Wall w) {
        Plan p = compute(w);
        for (int i = 0; i < w.frames.size(); i++) {
            w.frames.get(i).x = p.left[i];
            w.frames.get(i).top = p.top[i];
        }
    }

    /** Plain-text plan for sharing. */
    public static String describe(Wall w) {
        Plan p = compute(w);
        boolean in = w.inch;
        StringBuilder sb = new StringBuilder();
        sb.append("Hang It: ").append(w.name).append('\n');
        sb.append("Wall ").append(Units.fmt(w.wallW, in)).append(" wide x ").append(Units.fmt(w.wallH, in)).append(" high, ")
                .append(Wall.MODE_NAMES[w.mode].toLowerCase()).append(" layout\n\n");
        sb.append("Frames:\n");
        for (int i = 0; i < w.frames.size(); i++) {
            Frame f = w.frames.get(i);
            sb.append("- ").append(f.label).append(": ").append(Units.num(f.w, in)).append(" x ").append(Units.fmt(f.h, in))
                    .append(", ").append(f.hanger == Frame.TWO_RINGS ? "two D-rings " + Units.fmt(f.ringSpacing, in) + " apart" : "wire/hook")
                    .append(", hanger ").append(Units.fmt(f.drop, in)).append(" below top\n");
        }
        sb.append("\nNails (left to right). Across = from the left edge of the wall; up = from the ")
                .append(w.fromCeiling ? "ceiling, measured down" : "floor").append(":\n");
        Nail prev = null;
        for (Nail nl : p.nails) {
            Frame f = w.frames.get(nl.frame);
            sb.append(nl.number).append(". ").append(f.label).append(nl.which.isEmpty() ? "" : " (" + nl.which + ")")
                    .append(": across ").append(Units.fmt(nl.x, in))
                    .append(w.fromCeiling ? ", down " : ", up ").append(Units.fmt(measuredHeight(w, nl), in));
            if (prev != null) {
                sb.append("  [").append(relative(prev, nl, in)).append(" from nail ").append(prev.number).append("]");
            }
            sb.append('\n');
            prev = nl;
        }
        for (String s : p.warnings) sb.append("\nNote: ").append(s);
        return sb.toString();
    }

    /** e.g. "45 cm right, 3 cm up" */
    public static String relative(Nail from, Nail to, boolean in) {
        double dx = to.x - from.x, dy = to.y - from.y;
        boolean sameX = Math.abs(dx) < 0.5, sameY = Math.abs(dy) < 0.5;
        if (sameX && sameY) return "same spot";
        if (sameX) return Units.fmt(Math.abs(dy), in) + (dy > 0 ? " straight up" : " straight down");
        StringBuilder sb = new StringBuilder();
        sb.append(Units.fmt(Math.abs(dx), in)).append(dx >= 0 ? " right" : " left");
        if (!sameY) sb.append(", ").append(Units.fmt(Math.abs(dy), in)).append(dy > 0 ? " up" : " down");
        else sb.append(", same height");
        return sb.toString();
    }
}
