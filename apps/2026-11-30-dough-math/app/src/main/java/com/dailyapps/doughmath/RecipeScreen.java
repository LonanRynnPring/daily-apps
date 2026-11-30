package com.dailyapps.doughmath;

import android.app.AlertDialog;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;

/** The formula editor with live results. */
final class RecipeScreen {
    private final MainActivity a;
    private final Recipe r;
    private TextView sTotal, sHyd, sWater, sBulk;
    private LinearLayout table, warnBox;
    private CompositionBar bar;

    private static final String[] EXTRA_NAMES = {"Milk", "Whole egg", "Egg yolk", "Butter", "Olive oil", "Honey", "Sugar",
            "Diastatic malt", "Seeds / grains", "Cheese", "Yogurt", "Mashed potato", "Raisins / dried fruit", "Custom"};
    private static final double[] EXTRA_WATER = {87, 75, 50, 16, 0, 17, 0, 0, 0, 40, 85, 80, 15, 0};
    private static final double[] EXTRA_PCT = {20, 20, 10, 10, 3, 5, 5, 0.5, 10, 10, 15, 15, 20, 5};

    RecipeScreen(MainActivity a) {
        this.a = a;
        this.r = a.recipe;
    }

    View build() {
        LinearLayout outer = Ui.vertical(a);

        LinearLayout strip = Ui.row(a);
        strip.setBackgroundColor(Ui.ACCENT);
        strip.setPadding(Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
        sTotal = stat(strip, "total dough");
        sHyd = stat(strip, "true hydration");
        sWater = stat(strip, "water temp");
        sBulk = stat(strip, "bulk ≈");
        outer.addView(strip, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));

        LinearLayout col = Ui.vertical(a);
        col.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 24));
        col.addView(resultsCard());
        col.addView(a.sectionLabel("Batch"));
        col.addView(batchCard());
        col.addView(a.sectionLabel("Flours"));
        col.addView(floursCard());
        col.addView(a.sectionLabel("Dough"));
        col.addView(doughCard());
        col.addView(a.sectionLabel("Extras"));
        col.addView(extrasCard());
        col.addView(a.sectionLabel("Temperature"));
        col.addView(tempCard());
        col.addView(a.sectionLabel("Process"));
        col.addView(processCard());
        col.addView(a.sectionLabel("Notes"));
        col.addView(notesCard());
        col.addView(actionsCard());
        outer.addView(a.scroll(col), new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        recompute();
        return outer;
    }

    private TextView stat(LinearLayout parent, String label) {
        LinearLayout cell = Ui.vertical(a);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView v = Ui.text(a, "–", 17, 0xFFFFFFFF, true);
        v.setGravity(Gravity.CENTER);
        TextView l = Ui.text(a, label, 11, 0xFFFBE9D6, false);
        l.setGravity(Gravity.CENTER);
        cell.addView(v);
        cell.addView(l);
        parent.addView(cell, Ui.weight(1f));
        return v;
    }

    private void recompute() {
        Recipe.Result res = r.compute();
        sTotal.setText(Ui.fmt(res.total, 0) + " g");
        sHyd.setText(Ui.fmt(res.trueHyd, 1) + "%");
        sWater.setText(a.tempText(res.waterTempC));
        sBulk.setText(r.leaven == Recipe.NONE ? "–" : Ui.duration((int) Math.round(res.bulkH * 60)));

        bar.setLines(res.lines);
        table.removeAllViews();
        LinearLayout head = Ui.row(a);
        head.addView(Ui.text(a, "Ingredient", 12, Ui.SUB, true), Ui.weight(1f));
        TextView hg = Ui.text(a, "Weight", 12, Ui.SUB, true);
        hg.setGravity(Gravity.END);
        head.addView(hg, new LinearLayout.LayoutParams(Ui.dp(a, 90), Ui.WRAP));
        TextView hp = Ui.text(a, "Baker's %", 12, Ui.SUB, true);
        hp.setGravity(Gravity.END);
        head.addView(hp, new LinearLayout.LayoutParams(Ui.dp(a, 76), Ui.WRAP));
        table.addView(head);
        table.addView(Ui.divider(a));
        for (Recipe.Line l : res.lines) {
            LinearLayout row = Ui.row(a);
            row.setPadding(0, Ui.dp(a, 5), 0, Ui.dp(a, 5));
            row.addView(Ui.dot(a, l.color, 12));
            row.addView(Ui.text(a, l.name, 15, Ui.INK, false), Ui.weight(1f));
            TextView g = Ui.text(a, Ui.grams(l.grams), 16, Ui.INK, true);
            g.setGravity(Gravity.END);
            row.addView(g, new LinearLayout.LayoutParams(Ui.dp(a, 90), Ui.WRAP));
            TextView p = Ui.text(a, Ui.trim(l.pct, 2) + "%", 14, Ui.SUB, false);
            p.setGravity(Gravity.END);
            row.addView(p, new LinearLayout.LayoutParams(Ui.dp(a, 76), Ui.WRAP));
            table.addView(row);
        }
        table.addView(Ui.divider(a));
        LinearLayout tot = Ui.row(a);
        tot.addView(Ui.text(a, "Total", 15, Ui.INK, true), Ui.weight(1f));
        TextView tg = Ui.text(a, Ui.grams(res.total), 16, Ui.ACCENT_DARK, true);
        tg.setGravity(Gravity.END);
        tot.addView(tg, new LinearLayout.LayoutParams(Ui.dp(a, 90), Ui.WRAP));
        tot.addView(new View(a), new LinearLayout.LayoutParams(Ui.dp(a, 76), 1));
        table.addView(tot);

        StringBuilder info = new StringBuilder();
        info.append("Total flour ").append(Ui.grams(res.totalFlour));
        if (r.leaven == Recipe.SOURDOUGH && res.starterWeight > 0)
            info.append(" (").append(Ui.grams(res.starterFlour)).append(" from the starter, plus ")
                .append(Ui.grams(res.starterWater)).append(" water)");
        info.append(". Use water at ").append(a.tempText(res.waterTempC)).append(" for a ")
            .append(a.tempText(r.ddt)).append(" dough.");
        if (r.leaven != Recipe.NONE) {
            info.append(" Bulk ≈ ").append(Ui.duration((int) Math.round(res.bulkH * 60)));
            if (r.retard) info.append(", then ").append(Ui.trim(r.retardHours, 1)).append(" h cold retard.");
            else info.append(", proof ≈ ").append(Ui.duration((int) Math.round(res.proofH * 60))).append(".");
        }
        TextView it = Ui.hint(a, info.toString());
        it.setPadding(0, Ui.dp(a, 8), 0, 0);
        table.addView(it);

        warnBox.removeAllViews();
        warnBox.setVisibility(res.warnings.isEmpty() ? View.GONE : View.VISIBLE);
        for (String w : res.warnings) {
            TextView t = Ui.text(a, "⚠ " + w, 13, Ui.WARN, false);
            t.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 2));
            warnBox.addView(t);
        }
    }

    private View resultsCard() {
        LinearLayout c = Ui.card(a);
        LinearLayout tr = Ui.row(a);
        TextView t = Ui.title(a, r.name);
        tr.addView(t, Ui.weight(1f));
        c.addView(tr);
        bar = new CompositionBar(a);
        c.addView(bar, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        table = Ui.vertical(a);
        table.setPadding(0, Ui.dp(a, 10), 0, 0);
        c.addView(table);
        warnBox = Ui.vertical(a);
        warnBox.setBackground(Ui.round(Ui.WARN_SOFT, Ui.dp(a, 10)));
        warnBox.setPadding(Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8));
        c.addView(warnBox, Ui.marginTop(a, 10));
        return c;
    }

    private View batchCard() {
        LinearLayout c = Ui.card(a);
        EditText name = Ui.edit(a, r.name, "Recipe name");
        name.addTextChangedListener(new Watch() {
            @Override public void afterTextChanged(Editable e) { r.name = e.toString(); }
        });
        c.addView(name);
        c.addView(new NumField(a, "Pieces", "", 1, 1, 200, 0, () -> r.pieces, v -> r.pieces = (int) Math.round(v), this::recompute));
        c.addView(new NumField(a, "Weight each", "g", 10, 10, 10000, 0, () -> r.pieceWeight, v -> r.pieceWeight = v, this::recompute));
        c.addView(new NumField(a, "Extra for losses", "%", 0.5, 0, 20, 1, () -> r.waste, v -> r.waste = v, this::recompute));
        LinearLayout btns = Ui.row(a);
        Button fit = Ui.button(a, "Fit to flour I have", false);
        fit.setOnClickListener(v -> fitDialog());
        btns.addView(fit, Ui.weight(1f));
        Button half = Ui.button(a, "½", false);
        half.setOnClickListener(v -> { r.pieceWeight = Math.max(10, Math.round(r.pieceWeight / 2)); a.refresh(); });
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(Ui.dp(a, 56), Ui.WRAP);
        hlp.leftMargin = Ui.dp(a, 8);
        btns.addView(half, hlp);
        Button dbl = Ui.button(a, "×2", false);
        dbl.setOnClickListener(v -> { r.pieces = Math.min(200, r.pieces * 2); a.refresh(); });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(a, 56), Ui.WRAP);
        dlp.leftMargin = Ui.dp(a, 8);
        btns.addView(dbl, dlp);
        c.addView(btns, Ui.marginTop(a, 8));
        return c;
    }

    private void fitDialog() {
        final EditText e = new EditText(a);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setHint("Flour available in grams");
        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 8), Ui.dp(a, 20), 0);
        box.addView(Ui.hint(a, "Scales the piece weight so the whole batch (including any flour inside the starter) uses exactly this much flour."));
        box.addView(e);
        new AlertDialog.Builder(a)
                .setTitle("Fit to my flour")
                .setView(box)
                .setPositiveButton("Scale", (d, w) -> {
                    try {
                        double have = Double.parseDouble(e.getText().toString().replace(',', '.'));
                        double need = r.compute().totalFlour;
                        if (have > 0 && need > 0) {
                            r.pieceWeight = Math.max(10, Math.floor(r.pieceWeight * have / need));
                            a.refresh();
                        }
                    } catch (Exception ex) {
                        Toast.makeText(a, "Enter a number of grams", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private View floursCard() {
        LinearLayout c = Ui.card(a);
        c.addView(Ui.hint(a, "Shares of the total flour. They should add up to 100%."));
        for (int i = 0; i < r.flours.size(); i++) {
            final Recipe.Flour f = r.flours.get(i);
            LinearLayout row = Ui.row(a);
            row.addView(Ui.dot(a, Recipe.FLOUR_COLORS[i % Recipe.FLOUR_COLORS.length], 12));
            EditText n = Ui.edit(a, f.name, "Flour name");
            n.addTextChangedListener(new Watch() {
                @Override public void afterTextChanged(Editable e) { f.name = e.toString(); recompute(); }
            });
            row.addView(n, Ui.weight(1f));
            Button del = Ui.small(a, "✕");
            del.setOnClickListener(v -> { r.flours.remove(f); a.refresh(); });
            row.addView(del);
            c.addView(row);
            c.addView(new NumField(a, "Share", "%", 5, 0, 100, 1, () -> f.share, v -> f.share = v, this::recompute));
            if (i < r.flours.size() - 1) c.addView(Ui.divider(a));
        }
        Button add = Ui.button(a, "+ Add flour", false);
        add.setOnClickListener(v -> {
            final String[] names = {"Bread flour", "All-purpose flour", "Tipo 00", "Whole wheat", "Spelt", "Dark rye", "Light rye", "Semolina", "Einkorn", "Custom"};
            new AlertDialog.Builder(a).setTitle("Add flour").setItems(names, (d, w) -> {
                double used = 0;
                for (Recipe.Flour x : r.flours) used += x.share;
                double share = Math.max(0, 100 - used);
                if (share <= 0) share = 10;
                r.flours.add(new Recipe.Flour(w == names.length - 1 ? "" : names[w], share));
                a.refresh();
            }).show();
        });
        c.addView(add, Ui.marginTop(a, 8));
        return c;
    }

    private View doughCard() {
        LinearLayout c = Ui.card(a);
        c.addView(new NumField(a, "Hydration", "%", 1, 30, 130, 1, () -> r.hydration, v -> r.hydration = v, this::recompute));
        c.addView(Ui.hint(a, "All the water, including what is in the starter, milk, eggs etc., as a % of total flour."));
        c.addView(new NumField(a, "Salt", "%", 0.1, 0, 6, 2, () -> r.salt, v -> r.salt = v, this::recompute));
        Button lv = Ui.button(a, "Leaven: " + Recipe.LEAVEN_NAMES[r.leaven] + "  ▾", false);
        lv.setOnClickListener(v -> new AlertDialog.Builder(a).setTitle("Leaven")
                .setSingleChoiceItems(Recipe.LEAVEN_NAMES, r.leaven, (d, w) -> {
                    int old = r.leaven;
                    boolean oldY = r.usesYeast();
                    r.leaven = w;
                    if (r.usesYeast()) {
                        if (oldY) r.yeastPct = r.yeastPct / Recipe.YEAST_MULT[old] * Recipe.YEAST_MULT[w];
                        else if (r.yeastPct <= 0) r.yeastPct = 0.7 * Recipe.YEAST_MULT[w];
                        r.yeastPct = Math.round(r.yeastPct * 100) / 100.0;
                    }
                    if (w == Recipe.SOURDOUGH && r.starterPct <= 0) r.starterPct = 20;
                    d.dismiss();
                    a.refresh();
                }).show());
        c.addView(lv, Ui.marginTop(a, 8));
        if (r.leaven == Recipe.SOURDOUGH) {
            c.addView(new NumField(a, "Starter", "%", 1, 0, 100, 1, () -> r.starterPct, v -> r.starterPct = v, this::recompute));
            c.addView(new NumField(a, "Starter hydration", "%", 5, 40, 250, 0, () -> r.starterHyd, v -> r.starterHyd = v, this::recompute));
            c.addView(Ui.hint(a, "Starter % is the starter's weight against total flour. A 100% starter is equal flour and water."));
        } else if (r.usesYeast()) {
            c.addView(new NumField(a, Recipe.LEAVEN_NAMES[r.leaven], "%", 0.05, 0, 6, 2, () -> r.yeastPct, v -> r.yeastPct = v, this::recompute));
            c.addView(Ui.hint(a, "Switching yeast type converts the amount (instant 1 : active dry 1.33 : fresh 3)."));
        }
        return c;
    }

    private View extrasCard() {
        LinearLayout c = Ui.card(a);
        if (r.extras.isEmpty())
            c.addView(Ui.hint(a, "Oil, sugar, eggs, seeds… Water inside wet extras counts towards hydration automatically."));
        for (int i = 0; i < r.extras.size(); i++) {
            final Recipe.Extra e = r.extras.get(i);
            LinearLayout row = Ui.row(a);
            row.addView(Ui.dot(a, Recipe.EXTRA_COLORS[i % Recipe.EXTRA_COLORS.length], 12));
            EditText n = Ui.edit(a, e.name, "Ingredient");
            n.addTextChangedListener(new Watch() {
                @Override public void afterTextChanged(Editable ed) { e.name = ed.toString(); recompute(); }
            });
            row.addView(n, Ui.weight(1f));
            Button del = Ui.small(a, "✕");
            del.setOnClickListener(v -> { r.extras.remove(e); a.refresh(); });
            row.addView(del);
            c.addView(row);
            c.addView(new NumField(a, "Amount", "%", 0.5, 0, 200, 2, () -> e.pct, v -> e.pct = v, this::recompute));
            c.addView(new NumField(a, "Water in it", "%", 5, 0, 100, 0, () -> e.water, v -> e.water = v, this::recompute));
            if (i < r.extras.size() - 1) c.addView(Ui.divider(a));
        }
        Button add = Ui.button(a, "+ Add extra", false);
        add.setOnClickListener(v -> new AlertDialog.Builder(a).setTitle("Add extra").setItems(EXTRA_NAMES, (d, w) -> {
            String n = w == EXTRA_NAMES.length - 1 ? "" : EXTRA_NAMES[w];
            r.extras.add(new Recipe.Extra(n, EXTRA_PCT[w], EXTRA_WATER[w]));
            a.refresh();
        }).show());
        c.addView(add, Ui.marginTop(a, 8));
        return c;
    }

    private View tempCard() {
        LinearLayout c = Ui.card(a);
        c.addView(Ui.segmented(a, new String[]{"°C", "°F"}, a.unitF ? 1 : 0, idx -> {
            a.unitF = idx == 1;
            a.store.setUnitF(a.unitF);
            a.refresh();
        }));
        String u = a.tUnit();
        double step = 1;
        double lo = a.unitF ? 14 : -10, hi = a.unitF ? 122 : 50;
        c.addView(new NumField(a, "Room", u, step, lo, hi, 1, () -> a.toDisp(r.roomT), v -> r.roomT = a.fromDisp(v), this::recompute));
        c.addView(new NumField(a, "Flour", u, step, lo, hi, 1, () -> a.toDisp(r.flourT), v -> r.flourT = a.fromDisp(v), this::recompute));
        if (r.leaven == Recipe.SOURDOUGH)
            c.addView(new NumField(a, "Starter", u, step, lo, hi, 1, () -> a.toDisp(r.starterT), v -> r.starterT = a.fromDisp(v), this::recompute));
        c.addView(new NumField(a, "Target dough", u, step, lo, hi, 1, () -> a.toDisp(r.ddt), v -> r.ddt = a.fromDisp(v), this::recompute));
        TextView mt = Ui.text(a, "Mixing (adds friction heat)", 14, Ui.INK, false);
        mt.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 4));
        c.addView(mt);
        c.addView(Ui.segmented(a, Recipe.MIXERS, r.mixer, idx -> { r.mixer = idx; a.refresh(); }));
        c.addView(Ui.hint(a, "Water temperature is worked out so the mixed dough lands on your target, which also sets the fermentation estimate."));
        return c;
    }

    private View processCard() {
        LinearLayout c = Ui.card(a);
        c.addView(toggle("Autolyse (45 min rest before mixing)", r.autolyse, on -> { r.autolyse = on; }));
        c.addView(new NumField(a, "Stretch & folds", "sets", 1, 0, 10, 0, () -> r.folds, v -> r.folds = (int) Math.round(v), null));
        if (r.leaven != Recipe.NONE) {
            c.addView(toggle("Cold retard in the fridge", r.retard, on -> { r.retard = on; a.refresh(); }));
            if (r.retard) {
                c.addView(new NumField(a, "Retard time", "h", 1, 1, 96, 1, () -> r.retardHours, v -> r.retardHours = v, this::recompute));
                c.addView(new NumField(a, "Warm up after", "min", 15, 0, 360, 0, () -> r.warmupMin, v -> r.warmupMin = v, null));
            }
        }
        c.addView(new NumField(a, "Bake time", "min", 1, 1, 240, 0, () -> r.bakeMin, v -> r.bakeMin = v, null));
        double bLo = a.unitF ? 200 : 90, bHi = a.unitF ? 950 : 510;
        c.addView(new NumField(a, "Oven", a.tUnit(), 5, bLo, bHi, 0, () -> a.toDisp(r.bakeTemp), v -> r.bakeTemp = a.fromDisp(v), null));
        c.addView(new NumField(a, "Cool before cutting", "min", 5, 0, 600, 0, () -> r.coolMin, v -> r.coolMin = v, null));
        return c;
    }

    interface BoolCallback { void call(boolean on); }

    private View toggle(String label, boolean value, BoolCallback cb) {
        Switch s = new Switch(a);
        s.setText(label);
        s.setTextSize(15);
        s.setTextColor(Ui.INK);
        s.setChecked(value);
        s.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
        s.setOnCheckedChangeListener((b, on) -> cb.call(on));
        return s;
    }

    private View notesCard() {
        LinearLayout c = Ui.card(a);
        EditText n = new EditText(a);
        n.setText(r.notes);
        n.setHint("Method notes, oven tips, what to try next time…");
        n.setTextSize(15);
        n.setTextColor(Ui.INK);
        n.setMinLines(3);
        n.setGravity(Gravity.TOP | Gravity.START);
        n.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        n.addTextChangedListener(new Watch() {
            @Override public void afterTextChanged(Editable e) { r.notes = e.toString(); }
        });
        c.addView(n);
        return c;
    }

    private View actionsCard() {
        LinearLayout c = Ui.card(a);
        LinearLayout row1 = Ui.row(a);
        Button save = Ui.button(a, "Save to library", true);
        save.setOnClickListener(v -> saveToLibrary());
        row1.addView(save, Ui.weight(1f));
        Button share = Ui.button(a, "Share", false);
        share.setOnClickListener(v -> a.share(r.name, r.shareText()));
        LinearLayout.LayoutParams slp = Ui.weight(1f);
        slp.leftMargin = Ui.dp(a, 8);
        row1.addView(share, slp);
        c.addView(row1);
        LinearLayout row2 = Ui.row(a);
        Button plan = Ui.button(a, "Plan this bake ▶", false);
        plan.setOnClickListener(v -> a.showTab(MainActivity.TAB_SCHEDULE));
        row2.addView(plan, Ui.weight(1f));
        Button fresh = Ui.button(a, "New blank", false);
        fresh.setOnClickListener(v -> new AlertDialog.Builder(a).setTitle("Start a new recipe?")
                .setMessage("Unsaved changes to “" + r.name + "” will be lost.")
                .setPositiveButton("New", (d, w) -> {
                    Recipe n = new Recipe();
                    n.name = "New dough";
                    n.flours.add(new Recipe.Flour("Bread flour", 100));
                    a.loadRecipe(n);
                })
                .setNegativeButton("Cancel", null).show());
        LinearLayout.LayoutParams flp = Ui.weight(1f);
        flp.leftMargin = Ui.dp(a, 8);
        row2.addView(fresh, flp);
        c.addView(row2, Ui.marginTop(a, 8));
        return c;
    }

    private void saveToLibrary() {
        String nm = r.name == null ? "" : r.name.trim();
        if (nm.isEmpty()) {
            Toast.makeText(a, "Give the recipe a name first", Toast.LENGTH_SHORT).show();
            return;
        }
        ArrayList<Recipe> list = a.store.recipes();
        int found = -1;
        for (int i = 0; i < list.size(); i++) if (list.get(i).name.trim().equalsIgnoreCase(nm)) found = i;
        if (found >= 0) {
            final int idx = found;
            new AlertDialog.Builder(a).setTitle("Replace “" + nm + "”?")
                    .setMessage("A saved recipe already has this name.")
                    .setPositiveButton("Replace", (d, w) -> {
                        list.set(idx, r.copy());
                        a.store.saveRecipes(list);
                        Toast.makeText(a, "Saved", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("Cancel", null).show();
        } else {
            list.add(0, r.copy());
            a.store.saveRecipes(list);
            Toast.makeText(a, "Saved to your library", Toast.LENGTH_SHORT).show();
        }
    }

    /** TextWatcher with empty defaults. */
    abstract static class Watch implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
        @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
    }
}
