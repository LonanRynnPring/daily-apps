package com.dailyapps.lightmeter;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Shot log grouped by roll / outing, with per-frame notes and sharing. */
final class LogPage {
    private final MainActivity a;
    private final ScrollView root;
    private final LinearLayout list;
    private final TextView rollText, statsText;
    private final Button filterBtn;
    private JSONArray arr;
    private String roll;
    private boolean onlyRoll = true;
    private final SimpleDateFormat df = new SimpleDateFormat("d MMM HH:mm", Locale.getDefault());

    LogPage(MainActivity act) {
        a = act;
        roll = a.prefs.getString("roll", "Roll 1");
        try {
            arr = new JSONArray(a.prefs.getString("log", "[]"));
        } catch (JSONException e) {
            arr = new JSONArray();
        }

        root = new ScrollView(a);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 14);
        col.setPadding(pad, Ui.dp(a, 4), pad, pad);
        root.addView(col);

        LinearLayout c = Ui.card(a);
        c.addView(Ui.heading(a, "Current roll / outing"));
        rollText = Ui.text(a, "", 20, Ui.TEXT);
        rollText.setTypeface(Typeface.DEFAULT_BOLD);
        c.addView(rollText);
        statsText = Ui.text(a, "", 13, Ui.DIM);
        c.addView(statsText);
        LinearLayout r = Ui.row(a);
        Button newRoll = Ui.button(a, "New roll", true);
        Button rename = Ui.button(a, "Rename", false);
        r.addView(newRoll, Ui.weight(a, 3));
        r.addView(rename, Ui.weight(a, 3));
        c.addView(r, Ui.matchWrap(a, 10));
        LinearLayout r2 = Ui.row(a);
        filterBtn = Ui.button(a, "", false);
        Button share = Ui.button(a, "Share", false);
        r2.addView(filterBtn, Ui.weight(a, 3));
        r2.addView(share, Ui.weight(a, 3));
        c.addView(r2, Ui.matchWrap(a, 6));
        col.addView(c, Ui.matchWrap(a, 4));

        newRoll.setOnClickListener(v -> askName("New roll", nextRollName(), name -> { roll = name; save(); refresh(); }));
        rename.setOnClickListener(v -> askName("Rename roll", roll, name -> {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && roll.equals(o.optString("roll"))) {
                    try { o.put("roll", name); } catch (JSONException ignored) {}
                }
            }
            roll = name; save(); refresh();
        }));
        filterBtn.setOnClickListener(v -> { onlyRoll = !onlyRoll; refresh(); });
        share.setOnClickListener(v -> share());

        list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        col.addView(list, Ui.matchWrap(a, 8));
    }

    View view() { return root; }

    interface NameCb { void got(String s); }

    private void askName(String title, String def, NameCb cb) {
        final EditText et = new EditText(a);
        et.setText(def);
        et.setSelectAllOnFocus(true);
        new AlertDialog.Builder(a)
                .setTitle(title)
                .setView(et)
                .setPositiveButton("OK", (d, w) -> {
                    String s = et.getText().toString().trim();
                    if (s.length() > 0) cb.got(s);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String nextRollName() {
        int max = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String r = o.optString("roll");
            if (r.startsWith("Roll ")) {
                try { max = Math.max(max, Integer.parseInt(r.substring(5).trim())); } catch (NumberFormatException ignored) {}
            }
        }
        if (roll.startsWith("Roll ")) {
            try { max = Math.max(max, Integer.parseInt(roll.substring(5).trim())); } catch (NumberFormatException ignored) {}
        }
        return "Roll " + (max + 1);
    }

    private int framesIn(String r) {
        int n = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && r.equals(o.optString("roll"))) n++;
        }
        return n;
    }

    void add(JSONObject o) {
        try {
            o.put("roll", roll);
            o.put("frame", framesIn(roll) + 1);
        } catch (JSONException ignored) {}
        arr.put(o);
        save();
        if (a.current == 2) refresh();
        android.widget.Toast.makeText(a, "Logged frame " + o.optInt("frame") + " of " + roll, android.widget.Toast.LENGTH_SHORT).show();
    }

    private void save() {
        a.prefs.edit().putString("log", arr.toString()).putString("roll", roll).apply();
    }

    private boolean visible(JSONObject o) {
        return o != null && (!onlyRoll || roll.equals(o.optString("roll")));
    }

    private String line(JSONObject o) {
        String s = "#" + o.optInt("frame") + "  " + o.optString("ap") + "  " + o.optString("sh") + "  ISO " + o.optString("iso");
        String comp = o.optString("comp");
        if (comp.length() > 0) s += "  (" + comp + ")";
        return s;
    }

    void refresh() {
        rollText.setText(roll);
        int frames = framesIn(roll);
        statsText.setText(frames + (frames == 1 ? " frame" : " frames") + " logged · " + arr.length() + " in total");
        filterBtn.setText(onlyRoll ? "Showing: this roll" : "Showing: all");
        list.removeAllViews();
        int shown = 0;
        double lo = 1e9, hi = -1e9;
        for (int i = arr.length() - 1; i >= 0; i--) {
            final JSONObject o = arr.optJSONObject(i);
            if (!visible(o)) continue;
            final int index = i;
            shown++;
            double ev = o.optDouble("ev", Double.NaN);
            if (!Double.isNaN(ev)) { lo = Math.min(lo, ev); hi = Math.max(hi, ev); }
            LinearLayout item = Ui.card(a);
            TextView t1 = Ui.text(a, line(o), 16, Ui.TEXT);
            t1.setTypeface(Typeface.DEFAULT_BOLD);
            item.addView(t1);
            String meta = df.format(new Date(o.optLong("t"))) + " · EV₁₀₀ " + Exposure.fmt1(ev)
                    + " · " + o.optString("src") + (onlyRoll ? "" : " · " + o.optString("roll"));
            item.addView(Ui.text(a, meta, 12, Ui.DIM));
            String note = o.optString("note");
            if (note.length() > 0) {
                TextView tn = Ui.text(a, note, 14, Ui.ACCENT);
                item.addView(tn, Ui.matchWrap(a, 4));
            }
            item.setOnClickListener(v -> editEntry(o, index));
            list.addView(item, Ui.matchWrap(a, 8));
        }
        if (shown == 0) {
            TextView empty = Ui.text(a, "Nothing logged yet.\nOn the Meter tab, tap “Log this shot” to record each frame with its settings and a note – handy for film where there is no EXIF.", 14, Ui.DIM);
            empty.setPadding(Ui.dp(a, 6), Ui.dp(a, 16), Ui.dp(a, 6), 0);
            list.addView(empty);
        } else if (hi >= lo) {
            statsText.setText(statsText.getText() + "\nLight ranged EV " + Exposure.fmt1(lo) + " – " + Exposure.fmt1(hi) + " across shown frames");
        }
    }

    private void editEntry(JSONObject o, int index) {
        final EditText et = new EditText(a);
        et.setText(o.optString("note"));
        et.setHint("Note");
        new AlertDialog.Builder(a)
                .setTitle(line(o))
                .setView(et)
                .setPositiveButton("Save note", (d, w) -> {
                    try { o.put("note", et.getText().toString().trim()); } catch (JSONException ignored) {}
                    save(); refresh();
                })
                .setNeutralButton("Delete", (d, w) -> {
                    new AlertDialog.Builder(a)
                            .setMessage("Delete this frame?")
                            .setPositiveButton("Delete", (d2, w2) -> { arr.remove(index); save(); refresh(); })
                            .setNegativeButton("Cancel", null)
                            .show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void share() {
        StringBuilder sb = new StringBuilder();
        sb.append(onlyRoll ? roll : "Light Meter log").append('\n');
        String lastRoll = null;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (!visible(o)) continue;
            if (!onlyRoll && !o.optString("roll").equals(lastRoll)) {
                lastRoll = o.optString("roll");
                sb.append("\n== ").append(lastRoll).append(" ==\n");
            }
            sb.append(line(o)).append("  EV ").append(Exposure.fmt1(o.optDouble("ev", 0)))
                    .append("  ").append(df.format(new Date(o.optLong("t"))));
            String note = o.optString("note");
            if (note.length() > 0) sb.append("  – ").append(note);
            sb.append('\n');
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "Exposure log");
        i.putExtra(Intent.EXTRA_TEXT, sb.toString());
        a.startActivity(Intent.createChooser(i, "Share log"));
    }
}
