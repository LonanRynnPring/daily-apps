package com.dailyapps.doughmath;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/** Turns a recipe into a timed list of baking steps. */
final class Schedule {
    private Schedule() {}

    static final class Mark {
        final int at; final String text;
        Mark(int at, String text) { this.at = at; this.text = text; }
    }

    static final class Step {
        String name, detail; int minutes; int color;
        final ArrayList<Mark> marks = new ArrayList<>();
        Step(String n, String d, int m, int c) { name = n; detail = d; minutes = Math.max(1, m); color = c; }

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("n", name);
                o.put("d", detail);
                o.put("m", minutes);
                o.put("c", color);
                JSONArray a = new JSONArray();
                for (Mark k : marks) {
                    JSONObject j = new JSONObject();
                    j.put("a", k.at);
                    j.put("t", k.text);
                    a.put(j);
                }
                o.put("k", a);
            } catch (Exception ignored) {}
            return o;
        }

        static Step fromJson(JSONObject o) {
            Step s = new Step(o.optString("n", "Step"), o.optString("d", ""), o.optInt("m", 10), o.optInt("c", Ui.ACCENT));
            JSONArray a = o.optJSONArray("k");
            if (a != null) {
                for (int i = 0; i < a.length(); i++) {
                    JSONObject j = a.optJSONObject(i);
                    if (j != null) s.marks.add(new Mark(j.optInt("a", 0), j.optString("t", "")));
                }
            }
            return s;
        }
    }

    static final int C_STARTER = 0xFFE8A33D, C_MIX = 0xFF8D6E63, C_BULK = 0xFFC0732B, C_SHAPE = 0xFF7E57C2,
            C_PROOF = 0xFF5C9BD1, C_COLD = 0xFF4FA3B5, C_BAKE = 0xFFD84315, C_COOL = 0xFF78909C, C_REST = 0xFFB0A090;

    static ArrayList<Step> build(Recipe r, Recipe.Result res, MainActivity a) {
        ArrayList<Step> steps = new ArrayList<>();
        boolean sour = r.leaven == Recipe.SOURDOUGH && r.starterPct > 0;
        if (sour) {
            double need = res.starterWeight;
            int feed = (int) Math.ceil((need + 20) / 5.0);
            steps.add(new Step("Feed starter",
                    "Feed 1:2:2 (e.g. " + feed + " g starter + " + (feed * 2) + " g flour + " + (feed * 2) + " g water) so you have " +
                            Ui.fmt(need, 0) + " g at its peak. Use when bubbly and doubled.",
                    (int) Math.round(res.starterPeakH * 60), C_STARTER));
        }
        if (r.autolyse) {
            steps.add(new Step("Autolyse", "Mix the flour with most of the water (" + Ui.fmt(res.waterToAdd * 0.92, 0) +
                    " g) until no dry bits remain. Cover and rest.", 45, C_REST));
        }
        String waterLine = "Water at " + a.tempText(res.waterTempC) + " to land the dough at " + a.tempText(r.ddt) + ".";
        String mixDetail = r.autolyse
                ? "Add " + (sour ? "the starter, " : "") + "salt" + (r.usesYeast() ? ", yeast" : "") + (r.extras.isEmpty() ? "" : ", extras") + " and the held-back water. " + waterLine
                : "Combine everything. " + waterLine;
        steps.add(new Step("Mix", mixDetail, r.mixer == 0 ? 15 : 12, C_MIX));

        int bulk = (int) Math.round(res.bulkH * 60);
        if (r.leaven == Recipe.NONE) {
            steps.add(new Step("Rest", "Cover and let the gluten relax.", 30, C_REST));
        } else {
            String bd = "Keep the dough near " + a.tempText(r.ddt) + ". Look for " + (sour ? "about 50–75% rise, a domed jiggly surface and bubbles at the edges." : "roughly doubled in size.");
            if (r.folds > 0) bd = r.folds + " sets of stretch & folds, every 30 min. " + bd;
            Step b = new Step("Bulk ferment", bd, bulk, C_BULK);
            for (int i = 0; i < r.folds; i++) {
                int at = 30 * (i + 1);
                if (at < bulk) b.marks.add(new Mark(at, "Fold " + (i + 1) + " of " + r.folds));
            }
            steps.add(b);
        }

        steps.add(new Step(r.pieces > 1 ? "Divide & pre-shape" : "Pre-shape",
                (r.pieces > 1 ? "Divide into " + r.pieces + " × " + Ui.fmt(r.pieceWeight, 0) + " g. " : "") +
                        "Form loose rounds with a little tension.", 10, C_SHAPE));
        steps.add(new Step("Bench rest", "Leave uncovered or lightly covered so the gluten relaxes.", 25, C_REST));
        steps.add(new Step("Shape", "Final shape, then into a banneton, tray or container.", 10, C_SHAPE));

        if (r.leaven != Recipe.NONE) {
            if (r.retard) {
                steps.add(new Step("Cold retard", "Cover and refrigerate (3–5 °C). Flavour develops and the timing is flexible.",
                        (int) Math.round(r.retardHours * 60), C_COLD));
                if (r.warmupMin > 0)
                    steps.add(new Step("Warm up", "Take out of the fridge and let it come back to room temperature.",
                            (int) Math.round(r.warmupMin), C_PROOF));
            } else {
                steps.add(new Step("Final proof", "Ready when a floured finger poke springs back slowly and leaves a small dent.",
                        (int) Math.round(res.proofH * 60), C_PROOF));
            }
        }
        int preheat = r.bakeTemp >= 280 ? 60 : 45;
        Step last = steps.get(steps.size() - 1);
        last.marks.add(new Mark(Math.max(0, last.minutes - preheat), "Preheat oven to " + a.tempText(r.bakeTemp)));

        steps.add(new Step("Bake", "Bake at " + a.tempText(r.bakeTemp) + " for about " + Ui.fmt(r.bakeMin, 0) + " min.",
                (int) Math.round(r.bakeMin), C_BAKE));
        if (r.coolMin >= 1)
            steps.add(new Step("Cool", "Let it cool on a rack before cutting — the crumb is still setting.",
                    (int) Math.round(r.coolMin), C_COOL));
        return steps;
    }

    static int total(ArrayList<Step> steps) {
        int t = 0;
        for (Step s : steps) t += s.minutes;
        return t;
    }

    static JSONArray toJson(ArrayList<Step> steps) {
        JSONArray a = new JSONArray();
        for (Step s : steps) a.put(s.toJson());
        return a;
    }

    static ArrayList<Step> fromJson(JSONArray a) {
        ArrayList<Step> list = new ArrayList<>();
        if (a == null) return list;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) list.add(Step.fromJson(o));
        }
        return list;
    }
}
