package com.dailyapps.doughmath;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/** A dough formula in baker's percentages, plus the maths to turn it into grams and times. */
final class Recipe {
    static final int SOURDOUGH = 0, INSTANT = 1, ACTIVE_DRY = 2, FRESH = 3, NONE = 4;
    static final String[] LEAVEN_NAMES = {"Sourdough starter", "Instant yeast", "Active dry yeast", "Fresh yeast", "None (flatbread)"};
    static final double[] YEAST_MULT = {0, 1.0, 1.33, 3.0, 0};
    static final String[] MIXERS = {"Hand", "Stand mixer", "Spiral"};
    static final double[] FRICTION = {2, 8, 13};

    static final int[] FLOUR_COLORS = {0xFFE9CFA3, 0xFFC99E6B, 0xFFF3E3C3, 0xFFA97C50, 0xFFDDBB8A, 0xFF8C6239};
    static final int WATER_COLOR = 0xFF6FA8DC;
    static final int STARTER_COLOR = 0xFFE8A33D;
    static final int SALT_COLOR = 0xFFAEB4B8;
    static final int YEAST_COLOR = 0xFFD6B25E;
    static final int[] EXTRA_COLORS = {0xFFD9775A, 0xFF9BBF6A, 0xFFB98BC9, 0xFFE5C04F, 0xFF6CB5A9, 0xFFCE6F8F};

    static final class Flour {
        String name; double share;
        Flour(String n, double s) { name = n; share = s; }
    }

    static final class Extra {
        String name; double pct; double water;
        Extra(String n, double p, double w) { name = n; pct = p; water = w; }
    }

    static final class Line {
        final String name; final double grams; final double pct; final int color;
        Line(String n, double g, double p, int c) { name = n; grams = g; pct = p; color = c; }
    }

    static final class Result {
        double totalFlour, total, waterToAdd, trueHyd;
        double starterWeight, starterFlour, starterWater;
        double waterTempC, bulkH, proofH, starterPeakH;
        final ArrayList<Line> lines = new ArrayList<>();
        final ArrayList<String> warnings = new ArrayList<>();
    }

    String name = "My dough";
    int pieces = 1;
    double pieceWeight = 900;
    double waste = 1.5;
    ArrayList<Flour> flours = new ArrayList<>();
    double hydration = 75;
    double salt = 2;
    int leaven = SOURDOUGH;
    double starterPct = 20;
    double starterHyd = 100;
    double yeastPct = 0.7;
    ArrayList<Extra> extras = new ArrayList<>();
    double roomT = 22, flourT = 21, starterT = 24, ddt = 25;
    int mixer = 0;
    boolean autolyse = true;
    int folds = 4;
    boolean retard = true;
    double retardHours = 12;
    double warmupMin = 0;
    double bakeMin = 45, bakeTemp = 240, coolMin = 60;
    String notes = "";

    boolean usesYeast() { return leaven == INSTANT || leaven == ACTIVE_DRY || leaven == FRESH; }

    static double log2(double x) { return Math.log(x) / Math.log(2); }

    /** Fermentation slows by half for roughly every 7 C below 24 C. */
    static double tempFactor(double tC) { return Math.pow(2, (24 - tC) / 7.0); }

    static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

    String leavenShort() {
        switch (leaven) {
            case SOURDOUGH: return "sourdough";
            case INSTANT: return "instant yeast";
            case ACTIVE_DRY: return "active dry";
            case FRESH: return "fresh yeast";
            default: return "unleavened";
        }
    }

    String summary() {
        return Ui.trim(hydration, 1) + "% hydration · " + leavenShort() + " · " + pieces + " × " + Ui.fmt(pieceWeight, 0) + " g";
    }

    Result compute() {
        Result r = new Result();
        double target = pieces * pieceWeight * (1 + waste / 100.0);
        double h = hydration / 100.0, a = salt / 100.0;
        double s = leaven == SOURDOUGH ? starterPct / 100.0 : 0;
        double sh = starterHyd / 100.0;
        double sf = s / (1 + sh);
        double sw = s * sh / (1 + sh);
        double y = usesYeast() ? yeastPct / 100.0 : 0;
        double extraSolids = 0, extraWater = 0;
        for (Extra e : extras) {
            extraSolids += e.pct / 100.0 * (1 - e.water / 100.0);
            extraWater += e.pct / 100.0 * e.water / 100.0;
        }
        if (sf > 0.95) r.warnings.add("Almost all the flour is in the starter — lower the starter %.");
        double perF = 1 + h + a + y + extraSolids;
        double F = target / perF;
        r.totalFlour = F;
        double waterAdd = (h - sw - extraWater) * F;
        if (waterAdd < 0) {
            r.warnings.add("Starter and extras already bring more water than the target hydration, so no water is added. Real hydration is higher.");
            waterAdd = 0;
        }
        r.waterToAdd = waterAdd;
        r.starterWeight = s * F;
        r.starterFlour = sf * F;
        r.starterWater = sw * F;
        r.trueHyd = F > 0 ? (waterAdd + sw * F + extraWater * F) / F * 100 : 0;

        double sumShares = 0;
        for (Flour f : flours) sumShares += Math.max(0, f.share);
        if (flours.isEmpty() || sumShares <= 0) {
            r.warnings.add("Add at least one flour.");
        } else {
            if (Math.abs(sumShares - 100) > 0.05)
                r.warnings.add("Flour shares add up to " + Ui.trim(sumShares, 1) + "%, so they were scaled to 100%.");
            double addedFlour = Math.max(0, 1 - sf) * F;
            for (int i = 0; i < flours.size(); i++) {
                Flour f = flours.get(i);
                double frac = Math.max(0, f.share) / sumShares;
                double g = addedFlour * frac;
                String n = f.name == null || f.name.trim().isEmpty() ? "Flour" : f.name.trim();
                r.lines.add(new Line(n, g, g / F * 100, FLOUR_COLORS[i % FLOUR_COLORS.length]));
            }
        }
        r.lines.add(new Line("Water", waterAdd, waterAdd / F * 100, WATER_COLOR));
        if (leaven == SOURDOUGH && s > 0)
            r.lines.add(new Line("Starter (" + Ui.trim(starterHyd, 0) + "% hyd.)", s * F, s * 100, STARTER_COLOR));
        r.lines.add(new Line("Salt", a * F, salt, SALT_COLOR));
        if (usesYeast() && y > 0)
            r.lines.add(new Line(LEAVEN_NAMES[leaven], y * F, yeastPct, YEAST_COLOR));
        for (int i = 0; i < extras.size(); i++) {
            Extra e = extras.get(i);
            String n = e.name == null || e.name.trim().isEmpty() ? "Extra" : e.name.trim();
            r.lines.add(new Line(n, e.pct / 100.0 * F, e.pct, EXTRA_COLORS[i % EXTRA_COLORS.length]));
        }
        double total = 0;
        for (Line l : r.lines) total += l.grams;
        r.total = total;

        // Desired dough temperature: water = DDT x factors - known temperatures.
        if (leaven == SOURDOUGH && s > 0)
            r.waterTempC = ddt * 4 - (roomT + flourT + starterT + FRICTION[mixer]);
        else
            r.waterTempC = ddt * 3 - (roomT + flourT + FRICTION[mixer]);
        if (r.waterTempC < 1) r.warnings.add("Water would need to be below freezing to hit the dough temperature. Chill the flour or aim lower.");
        else if (r.waterTempC < 6) r.warnings.add("Very cold water needed — use some ice.");
        else if (r.waterTempC > 45) r.warnings.add("Water above 45 °C can harm yeast. Aim for a lower dough temperature or warm the flour.");

        // Fermentation estimates.
        double bulk24;
        if (leaven == SOURDOUGH) {
            bulk24 = sf <= 0.002 ? 18 : 4.5 + 1.4 * log2(0.10 / sf);
        } else if (usesYeast()) {
            double inst = y / YEAST_MULT[leaven];
            bulk24 = inst <= 0.0002 ? 12 : 1.5 + 1.0 * log2(0.01 / inst);
        } else {
            bulk24 = 0.5;
        }
        bulk24 = clamp(bulk24, 0.5, 20);
        r.bulkH = leaven == NONE ? 0.5 : clamp(bulk24 * tempFactor(ddt), 0.5, 30);
        double proofShare = leaven == SOURDOUGH ? 0.5 : 0.6;
        r.proofH = leaven == NONE ? 0 : clamp(bulk24 * proofShare * tempFactor(roomT), 0.33, 14);
        r.starterPeakH = clamp(5 * tempFactor(roomT), 2, 16);

        if (salt < 1.4 && salt > 0) r.warnings.add("Salt under 1.4% will taste flat and weaken the gluten.");
        if (salt > 3.2) r.warnings.add("Salt over 3.2% will slow fermentation and taste salty.");
        if (hydration > 90) r.warnings.add("Over 90% hydration is very slack — handle with wet hands and plenty of folds.");
        if (leaven == SOURDOUGH && starterPct > 40) r.warnings.add("Lots of starter: fermentation will be fast and sour.");
        return r;
    }

    String shareText() {
        Result r = compute();
        StringBuilder sb = new StringBuilder();
        sb.append(name).append("\n");
        sb.append(pieces).append(" × ").append(Ui.fmt(pieceWeight, 0)).append(" g, ")
          .append(Ui.trim(hydration, 1)).append("% hydration (true ").append(Ui.fmt(r.trueHyd, 1)).append("%)\n\n");
        for (Line l : r.lines) {
            sb.append("• ").append(l.name).append(": ").append(Ui.grams(l.grams))
              .append(" (").append(Ui.trim(l.pct, 2)).append("%)\n");
        }
        sb.append("Total: ").append(Ui.grams(r.total)).append("\n\n");
        sb.append("Dough temp ").append(Ui.fmt(ddt, 0)).append(" °C · water at ").append(Ui.fmt(r.waterTempC, 0)).append(" °C\n");
        sb.append("Bulk ≈ ").append(Ui.duration((int) Math.round(r.bulkH * 60)));
        if (retard) sb.append(" · cold retard ").append(Ui.trim(retardHours, 1)).append(" h");
        else if (leaven != NONE) sb.append(" · proof ≈ ").append(Ui.duration((int) Math.round(r.proofH * 60)));
        sb.append("\nBake ").append(Ui.fmt(bakeMin, 0)).append(" min at ").append(Ui.fmt(bakeTemp, 0)).append(" °C\n");
        if (notes != null && !notes.trim().isEmpty()) sb.append("\n").append(notes.trim()).append("\n");
        sb.append("\nMade with Dough Math");
        return sb.toString();
    }

    JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("name", name);
            o.put("pieces", pieces);
            o.put("pieceWeight", pieceWeight);
            o.put("waste", waste);
            JSONArray fl = new JSONArray();
            for (Flour f : flours) {
                JSONObject j = new JSONObject();
                j.put("n", f.name);
                j.put("s", f.share);
                fl.put(j);
            }
            o.put("flours", fl);
            o.put("hydration", hydration);
            o.put("salt", salt);
            o.put("leaven", leaven);
            o.put("starterPct", starterPct);
            o.put("starterHyd", starterHyd);
            o.put("yeastPct", yeastPct);
            JSONArray ex = new JSONArray();
            for (Extra e : extras) {
                JSONObject j = new JSONObject();
                j.put("n", e.name);
                j.put("p", e.pct);
                j.put("w", e.water);
                ex.put(j);
            }
            o.put("extras", ex);
            o.put("roomT", roomT);
            o.put("flourT", flourT);
            o.put("starterT", starterT);
            o.put("ddt", ddt);
            o.put("mixer", mixer);
            o.put("autolyse", autolyse);
            o.put("folds", folds);
            o.put("retard", retard);
            o.put("retardHours", retardHours);
            o.put("warmupMin", warmupMin);
            o.put("bakeMin", bakeMin);
            o.put("bakeTemp", bakeTemp);
            o.put("coolMin", coolMin);
            o.put("notes", notes);
        } catch (Exception ignored) {
        }
        return o;
    }

    static Recipe fromJson(JSONObject o) {
        Recipe r = new Recipe();
        r.name = o.optString("name", r.name);
        r.pieces = o.optInt("pieces", r.pieces);
        r.pieceWeight = o.optDouble("pieceWeight", r.pieceWeight);
        r.waste = o.optDouble("waste", r.waste);
        JSONArray fl = o.optJSONArray("flours");
        if (fl != null) {
            for (int i = 0; i < fl.length(); i++) {
                JSONObject j = fl.optJSONObject(i);
                if (j != null) r.flours.add(new Flour(j.optString("n", "Flour"), j.optDouble("s", 100)));
            }
        }
        r.hydration = o.optDouble("hydration", r.hydration);
        r.salt = o.optDouble("salt", r.salt);
        r.leaven = o.optInt("leaven", r.leaven);
        if (r.leaven < 0 || r.leaven > NONE) r.leaven = SOURDOUGH;
        r.starterPct = o.optDouble("starterPct", r.starterPct);
        r.starterHyd = o.optDouble("starterHyd", r.starterHyd);
        r.yeastPct = o.optDouble("yeastPct", r.yeastPct);
        JSONArray ex = o.optJSONArray("extras");
        if (ex != null) {
            for (int i = 0; i < ex.length(); i++) {
                JSONObject j = ex.optJSONObject(i);
                if (j != null) r.extras.add(new Extra(j.optString("n", "Extra"), j.optDouble("p", 0), j.optDouble("w", 0)));
            }
        }
        r.roomT = o.optDouble("roomT", r.roomT);
        r.flourT = o.optDouble("flourT", r.flourT);
        r.starterT = o.optDouble("starterT", r.starterT);
        r.ddt = o.optDouble("ddt", r.ddt);
        r.mixer = o.optInt("mixer", r.mixer);
        if (r.mixer < 0 || r.mixer > 2) r.mixer = 0;
        r.autolyse = o.optBoolean("autolyse", r.autolyse);
        r.folds = o.optInt("folds", r.folds);
        r.retard = o.optBoolean("retard", r.retard);
        r.retardHours = o.optDouble("retardHours", r.retardHours);
        r.warmupMin = o.optDouble("warmupMin", r.warmupMin);
        r.bakeMin = o.optDouble("bakeMin", r.bakeMin);
        r.bakeTemp = o.optDouble("bakeTemp", r.bakeTemp);
        r.coolMin = o.optDouble("coolMin", r.coolMin);
        r.notes = o.optString("notes", "");
        return r;
    }

    Recipe copy() { return fromJson(toJson()); }
}
