package com.dailyapps.photowall;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** Automatic arrangements. Positions are worked out relative to each other, then centred on the wall. */
public final class Arrange {
    private Arrange() {}

    public static final double GAP = 60;

    public static void row(Wall w) {
        double x = 0;
        for (Item it : w.items) {
            it.x = x + it.w / 2;
            it.y = 0;
            x += it.w + GAP;
        }
        place(w);
    }

    public static void grid(Wall w) {
        int n = w.items.size();
        if (n == 0) return;
        int cols = (int) Math.ceil(Math.sqrt(n));
        if (n == 2) cols = 2;
        int rows = (n + cols - 1) / cols;
        double[] cw = new double[cols], rh = new double[rows];
        for (int i = 0; i < n; i++) {
            Item it = w.items.get(i);
            cw[i % cols] = Math.max(cw[i % cols], it.w);
            rh[i / cols] = Math.max(rh[i / cols], it.h);
        }
        for (int i = 0; i < n; i++) {
            Item it = w.items.get(i);
            int c = i % cols, r = i / cols;
            double x = 0;
            for (int k = 0; k < c; k++) x += cw[k] + GAP;
            double y = 0;
            for (int k = 0; k < r; k++) y -= rh[k] + GAP;
            it.x = x + cw[c] / 2;
            it.y = y - rh[r] / 2;
        }
        place(w);
    }

    public static void stairs(Wall w) {
        double x = 0;
        for (int i = 0; i < w.items.size(); i++) {
            Item it = w.items.get(i);
            it.x = x + it.w / 2;
            it.y = i * 180;
            x += it.w + GAP * 1.5;
        }
        place(w);
    }

    /** Salon style: biggest piece in the middle, the rest packed around it with even gaps. */
    public static void salon(Wall w, long seed) {
        int n = w.items.size();
        if (n == 0) return;
        Random rnd = new Random(seed);
        List<Item> order = new ArrayList<>(w.items);
        Collections.sort(order, new Comparator<Item>() {
            @Override
            public int compare(Item a, Item b) { return Double.compare(b.w * b.h, a.w * a.h); }
        });
        // keep the biggest first, shuffle the rest a little for variety
        if (order.size() > 2) {
            List<Item> rest = order.subList(1, order.size());
            Collections.shuffle(rest, rnd);
        }
        List<Item> placed = new ArrayList<>();
        Item first = order.get(0);
        first.x = 0;
        first.y = 0;
        placed.add(first);
        double step = 20;
        for (int k = 1; k < order.size(); k++) {
            Item it = order.get(k);
            double minX = 0, maxX = 0, minY = 0, maxY = 0;
            for (Item p : placed) {
                minX = Math.min(minX, p.left()); maxX = Math.max(maxX, p.right());
                minY = Math.min(minY, p.bottom()); maxY = Math.max(maxY, p.top());
            }
            double rangeX0 = minX - it.w - GAP, rangeX1 = maxX + it.w + GAP;
            double rangeY0 = minY - it.h - GAP, rangeY1 = maxY + it.h + GAP;
            double best = Double.MAX_VALUE, bx = 0, by = 0;
            double jitter = rnd.nextDouble() * 0.4 + 0.8;
            for (double cx = rangeX0; cx <= rangeX1; cx += step) {
                for (double cy = rangeY0; cy <= rangeY1; cy += step) {
                    if (!fits(placed, cx, cy, it.w, it.h)) continue;
                    // prefer a wide, compact group: horizontal distance counts less
                    double gx = Math.max(Math.abs(cx) - it.w / 2, 0), gy = Math.max(Math.abs(cy) - it.h / 2, 0);
                    double cost = gx * gx * 0.45 * jitter + gy * gy + 0.02 * (cx * cx + cy * cy);
                    // snuggle: reward lining up edges with a neighbour
                    for (Item p : placed) {
                        if (Math.abs((cy + it.h / 2) - p.top()) < 1 || Math.abs((cy - it.h / 2) - p.bottom()) < 1) cost *= 0.9;
                        if (Math.abs((cx - it.w / 2) - p.left()) < 1 || Math.abs((cx + it.w / 2) - p.right()) < 1) cost *= 0.9;
                    }
                    if (cost < best) { best = cost; bx = cx; by = cy; }
                }
            }
            it.x = bx;
            it.y = by;
            placed.add(it);
        }
        place(w);
    }

    private static boolean fits(List<Item> placed, double cx, double cy, double iw, double ih) {
        for (Item p : placed) {
            if (cx - iw / 2 < p.right() + GAP - 0.01 && cx + iw / 2 > p.left() - GAP + 0.01
                    && cy - ih / 2 < p.top() + GAP - 0.01 && cy + ih / 2 > p.bottom() - GAP + 0.01) return false;
        }
        return true;
    }

    /** Moves the whole group to the middle of the wall: eye level, or just above the furniture. */
    public static void place(Wall w) {
        if (w.items.isEmpty()) return;
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (Item it : w.items) {
            minX = Math.min(minX, it.left()); maxX = Math.max(maxX, it.right());
            minY = Math.min(minY, it.bottom()); maxY = Math.max(maxY, it.top());
        }
        double dx = w.wallW / 2 - (minX + maxX) / 2;
        double dy;
        double ft = w.showRoom() ? w.furnitureTop() : 0;
        if (ft > 0) {
            dy = ft + 230 - minY;
            // don't push a tall group into the ceiling
            if (maxY + dy > w.wallH - 150) dy = Math.max(ft + 120 - minY, w.wallH - 150 - maxY);
        } else {
            dy = Math.min(w.wallH * 0.56, 1450) - (minY + maxY) / 2;
        }
        for (Item it : w.items) {
            it.x = Math.round(it.x + dx);
            it.y = Math.round(it.y + dy);
        }
    }

    public static Wall template(int which, boolean inch) {
        Wall w = new Wall();
        w.inch = inch;
        switch (which) {
            case 1:
                w.name = "Row of three";
                for (int i = 0; i < 3; i++) w.items.add(new Item(400, 500, 1, 60));
                w.furniture = Wall.FURN_SOFA;
                row(w);
                break;
            case 2:
                w.name = "Grid of four";
                for (int i = 0; i < 4; i++) w.items.add(new Item(400, 400, 3, 70));
                w.furniture = Wall.FURN_SIDEBOARD;
                w.color = 0xFF9DAE9A;
                grid(w);
                break;
            case 3:
                w.name = "Salon mix";
                w.items.add(new Item(600, 800, 5, 0));
                w.items.add(new Item(400, 500, 1, 50));
                w.items.add(new Item(300, 400, 2, 40));
                w.items.add(new Item(400, 300, 4, 40));
                w.items.add(new Item(200, 250, 0, 30));
                w.items.add(new Item(300, 300, 6, 40));
                w.items.add(new Item(250, 200, 3, 30));
                w.color = 0xFF2F3B52;
                w.furniture = Wall.FURN_SOFA;
                salon(w, 7);
                break;
            case 4:
                w.name = "Statement piece";
                Item big = new Item(1000, 700, 7, 0);
                w.items.add(big);
                w.color = 0xFFC9785D;
                w.furniture = Wall.FURN_SIDEBOARD;
                place(w);
                break;
            case 5:
                w.name = "Up the stairs";
                for (int i = 0; i < 4; i++) w.items.add(new Item(300, 400, 0, 50));
                w.furniture = Wall.FURN_NONE;
                w.wallW = 4200;
                stairs(w);
                break;
            default:
                w.name = "New wall";
                w.items.add(new Item(500, 700, 1, 60));
                place(w);
                break;
        }
        return w;
    }
}
