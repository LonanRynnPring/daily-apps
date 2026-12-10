package com.dailyapps.cutlist;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Guillotine cutting-stock optimiser. Every layout it produces can be cut with
 * straight, edge-to-edge saw cuts. Plain Java, no Android classes.
 * x runs along the stock length (the grain), y across the width. Units are mm.
 */
final class Packer {
    private static final double EPS = 0.01;

    static final class Item {
        int part;
        double l, w;
        boolean canRotate;
        String material;
    }

    static final class Bin {
        String material;
        double l, w, price;
        int qty;            // 0 = as many as needed
        boolean rack;       // a saved offcut: free, used once
        int rackIndex = -1;
    }

    static final class Rect {
        final double x, y, w, h;
        Rect(double x, double y, double w, double h) { this.x = x; this.y = y; this.w = w; this.h = h; }
        double area() { return w * h; }
    }

    static final class Placed {
        Item item;
        double x, y, w, h;
        boolean rotated;
    }

    static final class Cut {
        Rect piece;          // the piece on the bench before this cut
        boolean alongLength; // true = rip (parallel to x), false = crosscut
        double at;           // distance from the piece's top or left edge
    }

    static final class Sheet {
        Bin bin;
        final List<Placed> parts = new ArrayList<>();
        final List<Cut> cuts = new ArrayList<>();
        final List<Rect> free = new ArrayList<>();

        double usedArea() {
            double a = 0;
            for (Placed p : parts) a += p.w * p.h;
            return a;
        }
    }

    static final class Result {
        final List<Sheet> sheets = new ArrayList<>();
        final List<Item> unplaced = new ArrayList<>();
        double unplacedArea, cost, boughtArea, totalArea, offcutScore;
        int cutCount;

        boolean betterThan(Result o) {
            if (o == null) return true;
            if (Math.abs(unplacedArea - o.unplacedArea) > 1) return unplacedArea < o.unplacedArea;
            if (Math.abs(cost - o.cost) > 0.001) return cost < o.cost;
            if (Math.abs(boughtArea - o.boughtArea) > 1) return boughtArea < o.boughtArea;
            if (Math.abs(totalArea - o.totalArea) > 1) return totalArea < o.totalArea;
            if (Math.abs(offcutScore - o.offcutScore) > 1e-9) return offcutScore > o.offcutScore;
            return cutCount < o.cutCount;
        }

        double yield() {
            double used = 0;
            for (Sheet s : sheets) used += s.usedArea();
            return totalArea > 0 ? used / totalArea : 0;
        }
    }

    private final double kerf, trimX, trimY;

    Packer(double kerf, double trimX, double trimY) {
        this.kerf = kerf;
        this.trimX = trimX;
        this.trimY = trimY;
    }

    /** Packs each material separately and joins the results. Deterministic for a given seed. */
    Result solve(List<Item> items, List<Bin> bins, long seed) {
        List<String> materials = new ArrayList<>();
        for (Item it : items) if (!materials.contains(it.material)) materials.add(it.material);
        Result all = new Result();
        for (String m : materials) {
            List<Item> mi = new ArrayList<>();
            List<Bin> mb = new ArrayList<>();
            for (Item it : items) if (it.material.equals(m)) mi.add(it);
            for (Bin b : bins) if (b.material.equals(m)) mb.add(b);
            Result r = solveOne(mi, mb, seed);
            all.sheets.addAll(r.sheets);
            all.unplaced.addAll(r.unplaced);
            all.unplacedArea += r.unplacedArea;
            all.cost += r.cost;
            all.boughtArea += r.boughtArea;
            all.totalArea += r.totalArea;
            all.cutCount += r.cutCount;
        }
        return all;
    }

    private Result solveOne(List<Item> items, List<Bin> bins, long seed) {
        Random rnd = new Random(seed);
        List<List<Item>> orders = new ArrayList<>();
        for (int s = 0; s < 5; s++) {
            final int mode = s;
            List<Item> o = new ArrayList<>(items);
            Collections.sort(o, new Comparator<Item>() {
                @Override public int compare(Item a, Item b) {
                    int c = Double.compare(key(b, mode), key(a, mode));
                    return c != 0 ? c : Double.compare(b.l * b.w, a.l * a.w);
                }
            });
            orders.add(o);
        }
        Result best = null;
        List<Item> bestOrder = orders.get(0);
        int bestFit = 0, bestSplit = 0, bestPref = 0;
        for (int p = 0; p < 3; p++)
            for (List<Item> o : orders)
                for (int f = 0; f < 4; f++)
                    for (int s = 0; s < 5; s++) {
                        Result r = attempt(o, bins, f, s, p, rnd);
                        if (r.betterThan(best)) {
                            best = r; bestOrder = o; bestFit = f; bestSplit = s; bestPref = p;
                        }
                    }
        int rounds = Math.max(600, Math.min(15000, 400000 / Math.max(1, items.size())));
        for (int i = 0; i < rounds && items.size() > 1; i++) {
            List<Item> o = new ArrayList<>(bestOrder);
            int swaps = 1 + rnd.nextInt(4);
            for (int k = 0; k < swaps; k++) {
                int a = rnd.nextInt(o.size()), b = rnd.nextInt(o.size());
                if (rnd.nextBoolean()) Collections.swap(o, a, b);
                else o.add(b, o.remove(a));
            }
            int f = rnd.nextInt(3) == 0 ? rnd.nextInt(4) : bestFit;
            int s = rnd.nextInt(3) == 0 ? rnd.nextInt(6) : bestSplit;
            int p = rnd.nextInt(4) == 0 ? rnd.nextInt(4) : bestPref;
            Result r = attempt(o, bins, f, s, p, rnd);
            if (r.betterThan(best)) {
                best = r; bestOrder = o; bestFit = f; bestSplit = s; bestPref = p;
            }
        }
        return best;
    }

    private static double key(Item i, int mode) {
        switch (mode) {
            case 0: return i.l * i.w;
            case 1: return Math.max(i.l, i.w);
            case 2: return i.w;
            case 3: return i.l;
            default: return i.l + i.w;
        }
    }

    private Result attempt(List<Item> order, List<Bin> bins, int fit, int split, int pref, Random rnd) {
        Result res = new Result();
        int[] used = new int[bins.size()];
        for (Item it : order) {
            Sheet bestSheet = null;
            int bestRect = -1;
            boolean bestRot = false;
            double bestScore = Double.MAX_VALUE;
            for (Sheet sh : res.sheets) {
                for (int i = 0; i < sh.free.size(); i++) {
                    Rect f = sh.free.get(i);
                    for (int rot = 0; rot < 2; rot++) {
                        if (rot == 1 && !it.canRotate) break;
                        double pw = rot == 0 ? it.l : it.w, ph = rot == 0 ? it.w : it.l;
                        if (pw > f.w + EPS || ph > f.h + EPS) continue;
                        double score = score(f, pw, ph, fit);
                        if (score < bestScore) {
                            bestScore = score; bestSheet = sh; bestRect = i; bestRot = rot == 1;
                        }
                    }
                }
            }
            if (bestSheet == null) {
                int b = chooseBin(it, bins, used, pref, rnd);
                if (b < 0) {
                    res.unplaced.add(it);
                    res.unplacedArea += it.l * it.w;
                    continue;
                }
                used[b]++;
                Bin bin = bins.get(b);
                bestSheet = new Sheet();
                bestSheet.bin = bin;
                bestSheet.free.add(new Rect(trimX, trimY, bin.l - 2 * trimX, bin.w - 2 * trimY));
                res.sheets.add(bestSheet);
                bestRect = 0;
                Rect f = bestSheet.free.get(0);
                boolean straight = it.l <= f.w + EPS && it.w <= f.h + EPS;
                boolean turned = it.canRotate && it.w <= f.w + EPS && it.l <= f.h + EPS;
                bestRot = !straight || (turned && score(f, it.w, it.l, fit) < score(f, it.l, it.w, fit));
            }
            place(bestSheet, bestRect, it, bestRot, split, rnd);
        }
        double sumSq = 0;
        for (Sheet s : res.sheets) {
            double area = s.bin.l * s.bin.w;
            res.totalArea += area;
            if (!s.bin.rack) {
                res.boughtArea += area;
                res.cost += s.bin.price;
            }
            for (Rect f : s.free) {
                double q = f.area() / area;
                sumSq += q * q;
            }
            res.cutCount += s.cuts.size();
        }
        res.offcutScore = sumSq;
        return res;
    }

    private static double score(Rect f, double pw, double ph, int fit) {
        double dw = f.w - pw, dh = f.h - ph;
        switch (fit) {
            case 0: return f.area() - pw * ph;
            case 1: return Math.min(dw, dh) * 100000 + Math.max(dw, dh);
            case 2: return Math.max(dw, dh) * 100000 + Math.min(dw, dh);
            default: return f.x * 100000 + f.y;
        }
    }

    private int chooseBin(Item it, List<Bin> bins, int[] used, int pref, Random rnd) {
        int best = -1;
        double bestKey = Double.MAX_VALUE;
        for (int i = 0; i < bins.size(); i++) {
            Bin b = bins.get(i);
            if (b.qty > 0 && used[i] >= b.qty) continue;
            double w = b.l - 2 * trimX, h = b.w - 2 * trimY;
            boolean fits = (it.l <= w + EPS && it.w <= h + EPS)
                    || (it.canRotate && it.w <= w + EPS && it.l <= h + EPS);
            if (!fits) continue;
            double area = b.l * b.w;
            double key;
            if (pref == 0) key = area;
            else if (pref == 1) key = b.price / area * 1e9 - area * 1e-9;
            else if (pref == 2) key = -area;
            else key = rnd.nextDouble();
            if (b.rack) key -= 1e12;   // use up saved offcuts first
            if (key < bestKey) { bestKey = key; best = i; }
        }
        return best;
    }

    private void place(Sheet s, int index, Item it, boolean rot, int split, Random rnd) {
        Rect f = s.free.remove(index);
        double pw = rot ? it.w : it.l, ph = rot ? it.l : it.w;
        Placed p = new Placed();
        p.item = it; p.x = f.x; p.y = f.y; p.w = pw; p.h = ph; p.rotated = rot;
        s.parts.add(p);

        double dw = f.w - pw, dh = f.h - ph;
        boolean ripFirst;
        switch (split) {
            case 0: ripFirst = dw <= dh; break;
            case 1: ripFirst = dw > dh; break;
            case 2: ripFirst = f.w * Math.max(0, dh - kerf) >= Math.max(0, dw - kerf) * f.h; break;
            case 3: ripFirst = true; break;
            case 4: ripFirst = false; break;
            default: ripFirst = rnd.nextBoolean();
        }
        double rightW = dw - kerf, belowH = dh - kerf;
        if (ripFirst) {
            if (dh > EPS) addCut(s, f, true, ph);
            if (dw > EPS) addCut(s, new Rect(f.x, f.y, f.w, ph), false, pw);
            if (belowH > EPS) s.free.add(new Rect(f.x, f.y + ph + kerf, f.w, belowH));
            if (rightW > EPS) s.free.add(new Rect(f.x + pw + kerf, f.y, rightW, ph));
        } else {
            if (dw > EPS) addCut(s, f, false, pw);
            if (dh > EPS) addCut(s, new Rect(f.x, f.y, pw, f.h), true, ph);
            if (rightW > EPS) s.free.add(new Rect(f.x + pw + kerf, f.y, rightW, f.h));
            if (belowH > EPS) s.free.add(new Rect(f.x, f.y + ph + kerf, pw, belowH));
        }
    }

    private static void addCut(Sheet s, Rect piece, boolean alongLength, double at) {
        Cut c = new Cut();
        c.piece = piece; c.alongLength = alongLength; c.at = at;
        s.cuts.add(c);
    }
}
