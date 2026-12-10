package com.dailyapps.cutlist;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Turns a project into optimiser input, and the result into words. No Android classes. */
final class Plan {
    static final int MAX_PIECES = 400;

    final Model.Project project;
    final List<Model.Stock> rack;   // snapshot used for this plan
    Packer.Result result;

    static final class Step {
        int sheet;
        Packer.Cut cut;     // null for "fetch this sheet" and "trim" steps
        String title, detail;
    }

    Plan(Model.Project project, List<Model.Stock> rack) {
        this.project = project;
        this.rack = new ArrayList<>(rack);
    }

    double trimX() { return project.trim; }
    double trimY() { return project.lengths ? 0 : project.trim; }

    void solve() {
        List<Packer.Item> items = new ArrayList<>();
        for (int i = 0; i < project.parts.size(); i++) {
            Model.Part p = project.parts.get(i);
            for (int k = 0; k < p.qty && items.size() < MAX_PIECES; k++) {
                Packer.Item it = new Packer.Item();
                it.part = i;
                it.l = p.l;
                it.w = project.lengths ? 1 : p.w;
                it.canRotate = !project.lengths && !p.grain;
                it.material = p.material;
                items.add(it);
            }
        }
        List<Packer.Bin> bins = new ArrayList<>();
        for (Model.Stock s : project.stock) bins.add(bin(s, false, -1));
        if (project.useRack) {
            for (int i = 0; i < rack.size(); i++) {
                Model.Stock s = rack.get(i);
                if (s.lengths == project.lengths) bins.add(bin(s, true, i));
            }
        }
        result = new Packer(project.kerf, trimX(), trimY()).solve(items, bins, project.seed);
    }

    private Packer.Bin bin(Model.Stock s, boolean fromRack, int index) {
        Packer.Bin b = new Packer.Bin();
        b.material = s.material;
        b.l = s.l;
        b.w = project.lengths ? 1 : s.w;
        b.price = fromRack ? 0 : s.price;
        b.qty = fromRack ? 1 : s.qty;
        b.rack = fromRack;
        b.rackIndex = index;
        return b;
    }

    String size(double l, double w) {
        boolean imp = project.imperial;
        if (project.lengths) return Units.len(l, imp);
        return Units.num(l, imp) + " × " + Units.len(w, imp);
    }

    String partLabel(int i) {
        Model.Part p = project.parts.get(i);
        return Model.letter(i) + (p.name.isEmpty() ? "" : " " + p.name);
    }

    String sheetTitle(int i) {
        Packer.Sheet s = result.sheets.get(i);
        return (project.lengths ? "Length " : "Sheet ") + (i + 1) + ": " + size(s.bin.l, s.bin.w)
                + " " + s.bin.material + (s.bin.rack ? " (from offcut rack)" : "");
    }

    /** Lines like "2 × 2440 × 1220 mm 18 mm ply" for stock that has to be bought. */
    List<String> shopping() {
        Map<String, Integer> count = new LinkedHashMap<>();
        for (Packer.Sheet s : result.sheets) {
            if (s.bin.rack) continue;
            String key = size(s.bin.l, s.bin.w) + " " + s.bin.material;
            Integer n = count.get(key);
            count.put(key, n == null ? 1 : n + 1);
        }
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : count.entrySet()) out.add(e.getValue() + " × " + e.getKey());
        return out;
    }

    double bandingMm() {
        double total = 0;
        for (Packer.Sheet s : result.sheets) {
            for (Packer.Placed pl : s.parts) {
                Model.Part p = project.parts.get(pl.item.part);
                if (project.lengths) continue;
                total += p.l * Integer.bitCount(p.band & (Model.L1 | Model.L2));
                total += p.w * Integer.bitCount(p.band & (Model.W1 | Model.W2));
            }
        }
        return total;
    }

    /** Leftovers big enough to be worth keeping. */
    List<Model.Stock> offcuts() {
        List<Model.Stock> out = new ArrayList<>();
        for (Packer.Sheet s : result.sheets) {
            for (Packer.Rect f : s.free) {
                double a = f.w, b = f.h;
                if (!keep(a, b)) continue;
                Model.Stock o = new Model.Stock();
                o.material = s.bin.material;
                o.l = a;
                o.w = b;
                o.qty = 1;
                o.lengths = project.lengths;
                out.add(o);
            }
        }
        return out;
    }

    boolean keep(double l, double w) {
        if (project.lengths) return l >= project.keepL;
        // Grain runs along l, so the minimum is checked both ways round.
        return (l >= project.keepL && w >= project.keepW) || (w >= project.keepL && l >= project.keepW);
    }

    List<Step> steps() {
        boolean imp = project.imperial;
        List<Step> out = new ArrayList<>();
        for (int i = 0; i < result.sheets.size(); i++) {
            Packer.Sheet s = result.sheets.get(i);
            Step first = new Step();
            first.sheet = i;
            first.title = s.bin.rack ? "Pull an offcut from the rack" : (project.lengths ? "Take a new length" : "Take a new sheet");
            first.detail = sheetTitle(i) + "\n" + s.parts.size() + " part(s), " + s.cuts.size() + " cut(s)";
            out.add(first);
            if (project.trim > 0) {
                Step t = new Step();
                t.sheet = i;
                t.title = "Trim " + Units.len(project.trim, imp);
                t.detail = project.lengths ? "Square off both ends, removing " + Units.len(project.trim, imp) + " from each."
                        : "Remove " + Units.len(project.trim, imp) + " from all four edges to get clean, square references.";
                out.add(t);
            }
            for (Packer.Cut c : s.cuts) {
                Step st = new Step();
                st.sheet = i;
                st.cut = c;
                st.title = (project.lengths ? "Cut at " : c.alongLength ? "Rip at " : "Crosscut at ") + Units.len(c.at, imp);
                String edge = c.alongLength ? "top edge" : "left end";
                st.detail = "On the " + size(c.piece.w, c.piece.h) + " piece, measure " + Units.len(c.at, imp)
                        + " from the " + edge + " and cut. The blade goes on the far side of the mark.";
                for (Packer.Placed p : s.parts) {
                    double w = c.alongLength ? c.piece.w : c.at, h = c.alongLength ? c.at : c.piece.h;
                    if (near(p.x, c.piece.x) && near(p.y, c.piece.y) && near(p.w, w) && near(p.h, h)) {
                        st.detail += "\n✔ Part " + partLabel(p.item.part) + " is finished: label it.";
                        break;
                    }
                }
                out.add(st);
            }
        }
        return out;
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 0.05; }

    int signature() {
        StringBuilder b = new StringBuilder().append(project.trim);
        for (Packer.Sheet s : result.sheets) {
            b.append('|').append(s.bin.l).append(',').append(s.bin.w);
            for (Packer.Cut c : s.cuts) b.append(';').append(Math.round(c.at * 10)).append(c.alongLength);
        }
        return b.toString().hashCode();
    }

    String text() {
        boolean imp = project.imperial;
        StringBuilder b = new StringBuilder("CUT LIST: ").append(project.name).append("\n\nParts\n");
        for (int i = 0; i < project.parts.size(); i++) {
            Model.Part p = project.parts.get(i);
            b.append(p.qty).append(" × ").append(partLabel(i)).append("  ").append(size(p.l, p.w))
                    .append("  ").append(p.material).append('\n');
        }
        b.append("\nTo buy\n");
        for (String s : shopping()) b.append(s).append('\n');
        if (result.cost > 0) b.append(String.format(Locale.US, "Cost: %.2f\n", result.cost));
        b.append("Kerf: ").append(Units.len(project.kerf, imp)).append('\n');
        for (int i = 0; i < result.sheets.size(); i++) {
            b.append('\n').append(sheetTitle(i)).append('\n');
            for (Packer.Placed p : result.sheets.get(i).parts) {
                b.append("  ").append(partLabel(p.item.part)).append(" at ")
                        .append(Units.num(p.x, imp));
                if (!project.lengths) b.append(", ").append(Units.num(p.y, imp));
                if (p.rotated) b.append(" (turned)");
                b.append('\n');
            }
        }
        if (!result.unplaced.isEmpty()) b.append("\nWARNING: ").append(result.unplaced.size()).append(" part(s) did not fit.\n");
        return b.toString();
    }
}
