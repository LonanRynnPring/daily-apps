package com.dailyapps.doughmath;

import android.app.AlertDialog;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;

/** A journal of bakes with ratings, stats and a pattern-spotting chart. */
final class LogScreen {
    private final MainActivity a;
    private static int chartMode = 0;

    LogScreen(MainActivity a) { this.a = a; }

    View build() {
        JSONArray log = a.store.log();
        LinearLayout col = Ui.vertical(a);
        col.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 24));

        // Stats
        LinearLayout stats = Ui.card(a);
        stats.addView(Ui.title(a, "Your baking"));
        int n = log.length();
        double sumR = 0;
        int month = 0;
        HashMap<String, Integer> counts = new HashMap<>();
        Calendar now = Calendar.getInstance();
        for (int i = 0; i < n; i++) {
            JSONObject e = log.optJSONObject(i);
            if (e == null) continue;
            sumR += e.optInt("rating", 0);
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(e.optLong("t"));
            if (c.get(Calendar.YEAR) == now.get(Calendar.YEAR) && c.get(Calendar.MONTH) == now.get(Calendar.MONTH)) month++;
            String nm = e.optString("name", "");
            Integer k = counts.get(nm);
            counts.put(nm, k == null ? 1 : k + 1);
        }
        String fav = "–";
        int best = 0;
        for (String k : counts.keySet()) if (counts.get(k) > best) { best = counts.get(k); fav = k; }
        LinearLayout sr = Ui.row(a);
        statCell(sr, String.valueOf(n), "bakes");
        statCell(sr, n == 0 ? "–" : Ui.fmt(sumR / n, 1) + "★", "average");
        statCell(sr, String.valueOf(month), "this month");
        stats.addView(sr);
        if (n > 0) stats.addView(Ui.hint(a, "Most baked: " + fav + " (" + best + "×)"));
        Button add = Ui.button(a, "+ Log a bake", true);
        add.setOnClickListener(v -> {
            JSONObject e = new JSONObject();
            Recipe r = a.recipe;
            try {
                e.put("t", System.currentTimeMillis());
                e.put("name", r.name);
                e.put("hyd", Math.round(r.compute().trueHyd * 10) / 10.0);
                e.put("temp", r.ddt);
                e.put("bulk", Math.round(r.compute().bulkH * 10) / 10.0);
                e.put("rating", 4);
                e.put("notes", "");
            } catch (Exception ignored) {}
            editDialog(a, e, -1, a::refresh);
        });
        stats.addView(add, Ui.marginTop(a, 10));
        col.addView(stats);

        // Chart
        LinearLayout cc = Ui.card(a);
        cc.addView(Ui.title(a, "Patterns"));
        cc.addView(Ui.segmented(a, new String[]{"Hydration vs rating", "Temp vs bulk time"}, chartMode, idx -> {
            chartMode = idx;
            a.refresh();
        }));
        ChartView chart = new ChartView(a);
        ArrayList<double[]> pts = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            JSONObject e = log.optJSONObject(i);
            if (e == null) continue;
            if (chartMode == 0) pts.add(new double[]{e.optDouble("hyd", 70), e.optInt("rating", 3)});
            else if (e.optDouble("bulk", 0) > 0) pts.add(new double[]{a.toDisp(e.optDouble("temp", 24)), e.optDouble("bulk", 0)});
        }
        double[] xs = new double[pts.size()], ys = new double[pts.size()];
        for (int i = 0; i < pts.size(); i++) { xs[i] = pts.get(i)[0]; ys[i] = pts.get(i)[1]; }
        if (chartMode == 0) chart.set(xs, ys, "True hydration %", "Rating ★", 1);
        else chart.set(xs, ys, "Dough temperature " + a.tUnit(), "Bulk hours", 1);
        cc.addView(chart, Ui.marginTop(a, 8));
        cc.addView(Ui.hint(a, chartMode == 0
                ? "The line shows whether wetter doughs have been working out for you."
                : "Warmer dough should mean shorter bulk. Use this to tune your own timings."));
        col.addView(cc);

        // Entries, newest first
        if (n > 0) col.addView(a.sectionLabel("History"));
        SimpleDateFormat df = new SimpleDateFormat("EEE d MMM yyyy", Locale.getDefault());
        for (int i = n - 1; i >= 0; i--) {
            final int idx = i;
            final JSONObject e = log.optJSONObject(i);
            if (e == null) continue;
            LinearLayout card = Ui.card(a);
            LinearLayout top = Ui.row(a);
            top.addView(Ui.text(a, e.optString("name", "Bake"), 16, Ui.INK, true), Ui.weight(1f));
            top.addView(Ui.text(a, stars(e.optInt("rating", 0)), 16, Ui.ACCENT, true));
            card.addView(top);
            String line = df.format(new Date(e.optLong("t"))) + " · " + Ui.trim(e.optDouble("hyd", 0), 1) + "% · " +
                    a.tempText(e.optDouble("temp", 24));
            if (e.optDouble("bulk", 0) > 0) line += " · bulk " + Ui.trim(e.optDouble("bulk", 0), 1) + " h";
            card.addView(Ui.hint(a, line));
            String notes = e.optString("notes", "");
            if (!notes.trim().isEmpty()) card.addView(Ui.text(a, notes.trim(), 14, Ui.INK, false));
            card.setOnClickListener(v -> editDialog(a, e, idx, a::refresh));
            col.addView(card);
        }
        if (n == 0) {
            TextView t = Ui.hint(a, "Every bake you log builds up a record of what works in your kitchen: hydration, temperature, timing and how it came out.");
            t.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0);
            col.addView(t);
        } else {
            Button exp = Ui.button(a, "Share log as text", false);
            exp.setOnClickListener(v -> a.share("Bake log", exportText(log)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP);
            lp.setMargins(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), 0);
            col.addView(exp, lp);
        }
        return a.scroll(col);
    }

    private String exportText(JSONArray log) {
        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        StringBuilder sb = new StringBuilder("Date, Recipe, Hydration %, Dough temp C, Bulk h, Rating, Notes\n");
        for (int i = 0; i < log.length(); i++) {
            JSONObject e = log.optJSONObject(i);
            if (e == null) continue;
            sb.append(df.format(new Date(e.optLong("t")))).append(", ")
              .append(e.optString("name", "").replace(",", " ")).append(", ")
              .append(Ui.trim(e.optDouble("hyd", 0), 1)).append(", ")
              .append(Ui.trim(e.optDouble("temp", 0), 1)).append(", ")
              .append(Ui.trim(e.optDouble("bulk", 0), 1)).append(", ")
              .append(e.optInt("rating", 0)).append(", ")
              .append(e.optString("notes", "").replace(",", " ").replace("\n", " ")).append("\n");
        }
        return sb.toString();
    }

    private void statCell(LinearLayout parent, String value, String label) {
        LinearLayout cell = Ui.vertical(a);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setBackground(Ui.round(Ui.ACCENT_SOFT, Ui.dp(a, 12)));
        cell.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 10));
        TextView v = Ui.text(a, value, 20, Ui.ACCENT_DARK, true);
        v.setGravity(Gravity.CENTER);
        TextView l = Ui.text(a, label, 12, Ui.SUB, false);
        l.setGravity(Gravity.CENTER);
        cell.addView(v);
        cell.addView(l);
        LinearLayout.LayoutParams lp = Ui.weight(1f);
        lp.leftMargin = Ui.dp(a, 3);
        lp.rightMargin = Ui.dp(a, 3);
        parent.addView(cell, lp);
    }

    static String stars(int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 5; i++) sb.append(i <= n ? "★" : "☆");
        return sb.toString();
    }

    /** Add (index -1) or edit a log entry. */
    static void editDialog(MainActivity a, JSONObject entry, int index, Runnable onSaved) {
        LinearLayout box = Ui.vertical(a);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 8), Ui.dp(a, 20), 0);
        final EditText name = Ui.edit(a, entry.optString("name", ""), "Recipe");
        box.addView(name);

        final int[] rating = {Math.max(1, Math.min(5, entry.optInt("rating", 4)))};
        final LinearLayout starRow = Ui.row(a);
        starRow.setGravity(Gravity.CENTER);
        final TextView[] starViews = new TextView[5];
        for (int i = 0; i < 5; i++) {
            final int val = i + 1;
            TextView s = Ui.text(a, "★", 34, Ui.ACCENT, false);
            s.setPadding(Ui.dp(a, 6), Ui.dp(a, 4), Ui.dp(a, 6), Ui.dp(a, 4));
            s.setOnClickListener(v -> {
                rating[0] = val;
                for (int k = 0; k < 5; k++) starViews[k].setText(k < val ? "★" : "☆");
            });
            starViews[i] = s;
            starRow.addView(s);
        }
        for (int k = 0; k < 5; k++) starViews[k].setText(k < rating[0] ? "★" : "☆");
        box.addView(starRow);

        final double[] vals = {entry.optDouble("hyd", 70), entry.optDouble("temp", 24), entry.optDouble("bulk", 0)};
        box.addView(new NumField(a, "Hydration", "%", 1, 30, 130, 1, () -> vals[0], v -> vals[0] = v, null));
        double lo = a.unitF ? 32 : 0, hi = a.unitF ? 122 : 50;
        box.addView(new NumField(a, "Dough temp", a.tUnit(), 1, lo, hi, 1, () -> a.toDisp(vals[1]), v -> vals[1] = a.fromDisp(v), null));
        box.addView(new NumField(a, "Bulk time", "h", 0.25, 0, 48, 2, () -> vals[2], v -> vals[2] = v, null));

        final EditText notes = new EditText(a);
        notes.setText(entry.optString("notes", ""));
        notes.setHint("How did it turn out? Crumb, crust, flavour…");
        notes.setMinLines(2);
        notes.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        box.addView(notes);

        android.widget.ScrollView sv = new android.widget.ScrollView(a);
        sv.addView(box);

        AlertDialog.Builder b = new AlertDialog.Builder(a)
                .setTitle(index < 0 ? "Log a bake" : "Edit bake")
                .setView(sv)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        entry.put("name", name.getText().toString().trim().isEmpty() ? "Bake" : name.getText().toString().trim());
                        entry.put("rating", rating[0]);
                        entry.put("hyd", vals[0]);
                        entry.put("temp", vals[1]);
                        entry.put("bulk", vals[2]);
                        entry.put("notes", notes.getText().toString());
                        if (!entry.has("t")) entry.put("t", System.currentTimeMillis());
                    } catch (Exception ignored) {}
                    JSONArray log = a.store.log();
                    if (index < 0 || index >= log.length()) log.put(entry);
                    else {
                        try { log.put(index, entry); } catch (Exception ignored) {}
                    }
                    a.store.saveLog(log);
                    if (onSaved != null) onSaved.run();
                })
                .setNegativeButton("Cancel", null);
        if (index >= 0) {
            b.setNeutralButton("Delete", (d, w) -> {
                JSONArray log = a.store.log();
                JSONArray out = new JSONArray();
                for (int i = 0; i < log.length(); i++) if (i != index) out.put(log.opt(i));
                a.store.saveLog(out);
                if (onSaved != null) onSaved.run();
            });
        }
        b.show();
    }
}
