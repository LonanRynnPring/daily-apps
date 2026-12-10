package com.dailyapps.cutlist;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class Model {
    /** Edge banding bits: two long (length) edges and two end (width) edges. */
    static final int L1 = 1, L2 = 2, W1 = 4, W2 = 8;

    static final class Part {
        String name = "";
        String material = "";
        double l, w;
        int qty = 1;
        boolean grain;
        int band;

        JSONObject json() throws JSONException {
            return new JSONObject().put("n", name).put("m", material).put("l", l).put("w", w)
                    .put("q", qty).put("g", grain).put("b", band);
        }

        static Part from(JSONObject o) {
            Part p = new Part();
            p.name = o.optString("n");
            p.material = o.optString("m");
            p.l = o.optDouble("l", 100);
            p.w = o.optDouble("w", 1);
            p.qty = o.optInt("q", 1);
            p.grain = o.optBoolean("g");
            p.band = o.optInt("b");
            return p;
        }
    }

    /** Stock you can buy, or (in the rack) an offcut you already own. */
    static final class Stock {
        String material = "";
        double l, w, price;
        int qty;
        boolean lengths;

        JSONObject json() throws JSONException {
            return new JSONObject().put("m", material).put("l", l).put("w", w)
                    .put("p", price).put("q", qty).put("x", lengths);
        }

        static Stock from(JSONObject o) {
            Stock s = new Stock();
            s.material = o.optString("m");
            s.l = o.optDouble("l", 2440);
            s.w = o.optDouble("w", 1);
            s.price = o.optDouble("p", 0);
            s.qty = o.optInt("q", 0);
            s.lengths = o.optBoolean("x");
            return s;
        }
    }

    static final class Project {
        String name = "Project";
        boolean lengths, imperial, useRack = true;
        double kerf = 3, trim = 0, keepL = 250, keepW = 100;
        int seed = 1;
        int step;              // shop mode position
        int stepSignature;     // layout the position belongs to
        boolean done;
        final List<Part> parts = new ArrayList<>();
        final List<Stock> stock = new ArrayList<>();

        int pieceCount() {
            int n = 0;
            for (Part p : parts) n += p.qty;
            return n;
        }

        JSONObject json() throws JSONException {
            JSONArray pa = new JSONArray(), sa = new JSONArray();
            for (Part p : parts) pa.put(p.json());
            for (Stock s : stock) sa.put(s.json());
            return new JSONObject().put("name", name).put("lengths", lengths).put("imperial", imperial)
                    .put("rack", useRack).put("kerf", kerf).put("trim", trim).put("keepL", keepL)
                    .put("keepW", keepW).put("seed", seed).put("step", step).put("sig", stepSignature)
                    .put("done", done).put("parts", pa).put("stock", sa);
        }

        static Project from(JSONObject o) {
            Project p = new Project();
            p.name = o.optString("name", "Project");
            p.lengths = o.optBoolean("lengths");
            p.imperial = o.optBoolean("imperial");
            p.useRack = o.optBoolean("rack", true);
            p.kerf = o.optDouble("kerf", 3);
            p.trim = o.optDouble("trim", 0);
            p.keepL = o.optDouble("keepL", 250);
            p.keepW = o.optDouble("keepW", 100);
            p.seed = o.optInt("seed", 1);
            p.step = o.optInt("step");
            p.stepSignature = o.optInt("sig");
            p.done = o.optBoolean("done");
            JSONArray pa = o.optJSONArray("parts"), sa = o.optJSONArray("stock");
            if (pa != null) for (int i = 0; i < pa.length(); i++) {
                JSONObject x = pa.optJSONObject(i);
                if (x != null) p.parts.add(Part.from(x));
            }
            if (sa != null) for (int i = 0; i < sa.length(); i++) {
                JSONObject x = sa.optJSONObject(i);
                if (x != null) p.stock.add(Stock.from(x));
            }
            return p;
        }
    }

    static String letter(int i) {
        String s = String.valueOf((char) ('A' + i % 26));
        return i < 26 ? s : s + (i / 26 + 1);
    }

    private static void part(Project p, String name, String mat, double l, double w, int q, boolean grain, int band) {
        Part x = new Part();
        x.name = name; x.material = mat; x.l = l; x.w = w; x.qty = q; x.grain = grain; x.band = band;
        p.parts.add(x);
    }

    private static void stock(Project p, String mat, double l, double w, int q, double price) {
        Stock s = new Stock();
        s.material = mat; s.l = l; s.w = w; s.qty = q; s.price = price; s.lengths = p.lengths;
        p.stock.add(s);
    }

    static final String[] TEMPLATES = {
            "Blank sheet project (mm)", "Blank sheet project (inches)",
            "Blank lengths project (mm)", "Blank lengths project (inches)",
            "Example: bookcase", "Example: planter boxes (timber)", "Example: drawer boxes (inches)"};

    static Project template(int which) {
        Project p = new Project();
        p.imperial = which == 1 || which == 3 || which == 6;
        p.lengths = which == 2 || which == 3 || which == 5;
        if (p.imperial) { p.kerf = 3.175; p.keepL = 254; p.keepW = 101.6; }
        if (p.lengths) { p.keepL = 300; p.keepW = 0; }
        if (which == 0) {
            p.name = "New project";
            stock(p, "18 mm ply", 2440, 1220, 0, 0);
        } else if (which == 1) {
            p.name = "New project";
            stock(p, "3/4\" ply", 96 * Units.IN, 48 * Units.IN, 0, 0);
        } else if (which == 2) {
            p.name = "New project";
            stock(p, "Timber", 2400, 1, 0, 0);
        } else if (which == 3) {
            p.name = "New project";
            stock(p, "Timber", 96 * Units.IN, 1, 0, 0);
        } else if (which == 4) {
            p.name = "Bookcase";
            p.trim = 5;
            part(p, "Side", "18 mm ply", 1800, 300, 2, true, L1);
            part(p, "Top and bottom", "18 mm ply", 764, 300, 2, true, L1);
            part(p, "Shelf", "18 mm ply", 762, 280, 4, true, L1);
            part(p, "Plinth", "18 mm ply", 764, 80, 1, false, 0);
            part(p, "Back panel", "6 mm ply", 1800, 800, 1, false, 0);
            stock(p, "18 mm ply", 2440, 1220, 0, 48);
            stock(p, "6 mm ply", 2440, 1220, 0, 22);
        } else if (which == 5) {
            p.name = "Planter boxes";
            part(p, "Long board", "150×22 board", 900, 1, 12, true, 0);
            part(p, "End board", "150×22 board", 306, 1, 12, true, 0);
            part(p, "Corner post", "45×45 post", 450, 1, 8, true, 0);
            stock(p, "150×22 board", 2400, 1, 0, 9);
            stock(p, "150×22 board", 3000, 1, 0, 11);
            stock(p, "45×45 post", 2400, 1, 0, 7);
        } else {
            p.name = "Drawer boxes";
            double in = Units.IN;
            part(p, "Drawer side", "1/2\" ply", 18 * in, 5 * in, 8, true, L1);
            part(p, "Front and back", "1/2\" ply", 14.5 * in, 5 * in, 8, true, L1);
            part(p, "Bottom", "1/4\" ply", 17.5 * in, 14.5 * in, 4, false, 0);
            stock(p, "1/2\" ply", 60 * in, 60 * in, 0, 35);
            stock(p, "1/4\" ply", 48 * in, 48 * in, 0, 18);
        }
        return p;
    }
}
