package com.dailyapps.pacelab;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;

/** Run log with weekly chart, totals, personal bests and CSV import/export. */
final class LogPage {
    static final class Run {
        long date;
        double meters;
        double seconds;
        int type;
        String note = "";
    }

    static final String[] TYPES = {"Easy", "Long", "Tempo", "Intervals", "Race"};
    static final int[] TYPE_COLORS = {Ui.BLUE, Ui.ACCENT, 0xFFFFD54F, Ui.ORANGE, Ui.RED};

    private final MainActivity a;
    private final ArrayList<Run> runs = new ArrayList<>();
    private final SimpleDateFormat dayFmt = new SimpleDateFormat("EEE d MMM yyyy", Locale.getDefault());
    private final SimpleDateFormat shortFmt = new SimpleDateFormat("d MMM", Locale.getDefault());
    private final SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    private TextView statWeek, statMonth, statTotal, statStreak;
    private ChartView chart;
    private Button dateBtn;
    private EditText distEdit, timeEdit, noteEdit;
    private final Button[] typeBtns = new Button[TYPES.length];
    private TextView livePace;
    private LinearLayout pbList, history;
    private long newDate;
    private int newType;

    LogPage(MainActivity a) {
        this.a = a;
    }

    View build() {
        load();
        LinearLayout page = new LinearLayout(a);
        page.setOrientation(LinearLayout.VERTICAL);

        // stats
        LinearLayout c0 = Ui.card(a);
        LinearLayout sr1 = Ui.row(a);
        statWeek = stat(sr1, "This week");
        statMonth = stat(sr1, "This month");
        c0.addView(sr1, Ui.gapBelow(a, 10));
        LinearLayout sr2 = Ui.row(a);
        statTotal = stat(sr2, "All time");
        statStreak = stat(sr2, "Week streak");
        c0.addView(sr2, Ui.gapBelow(a, 12));
        chart = new ChartView(a);
        c0.addView(chart, Ui.matchWrap());
        page.addView(c0, Ui.gapBelow(a, 12));

        // add run
        LinearLayout c1 = Ui.card(a);
        c1.addView(Ui.heading(a, "Log a run"));
        newDate = startOfDay(System.currentTimeMillis());
        dateBtn = Ui.button(a, "", false);
        dateBtn.setOnClickListener(v -> pickDate());
        c1.addView(dateBtn, Ui.gapBelow(a, 10));
        distEdit = Ui.edit(a, "8", true);
        timeEdit = Ui.edit(a, "45:00", false);
        LinearLayout inRow = Ui.row(a);
        LinearLayout.LayoutParams l1 = Ui.weight(1);
        l1.rightMargin = Ui.dp(a, 6);
        LinearLayout.LayoutParams l2 = Ui.weight(1);
        l2.leftMargin = Ui.dp(a, 6);
        LinearLayout distField = Ui.field(a, "Distance", distEdit);
        inRow.addView(distField, l1);
        inRow.addView(Ui.field(a, "Time", timeEdit), l2);
        c1.addView(inRow, Ui.gapBelow(a, 8));
        livePace = Ui.text(a, "", 13, Ui.ACCENT);
        c1.addView(livePace, Ui.gapBelow(a, 8));
        LinearLayout typeInner = Ui.row(a);
        for (int i = 0; i < TYPES.length; i++) {
            final int idx = i;
            Button b = Ui.chip(a, TYPES[i]);
            b.setOnClickListener(v -> setType(idx));
            typeBtns[i] = b;
            typeInner.addView(b, Ui.margins(a, 0, 0, 6, 0));
        }
        c1.addView(Ui.chipScroller(a, typeInner), Ui.gapBelow(a, 10));
        noteEdit = Ui.edit(a, "Note (route, shoes, how it felt)", false);
        noteEdit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        noteEdit.setTextSize(15);
        noteEdit.setTypeface(null);
        c1.addView(noteEdit, Ui.gapBelow(a, 10));
        Button save = Ui.button(a, "Save run", true);
        save.setOnClickListener(v -> saveNew());
        c1.addView(save, Ui.matchWrap());
        page.addView(c1, Ui.gapBelow(a, 12));

        TextWatcher w = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {}
            public void afterTextChanged(Editable s) {
                updateLivePace();
            }
        };
        distEdit.addTextChangedListener(w);
        timeEdit.addTextChangedListener(w);

        // personal bests
        LinearLayout c2 = Ui.card(a);
        c2.addView(Ui.heading(a, "Personal bests"));
        pbList = new LinearLayout(a);
        pbList.setOrientation(LinearLayout.VERTICAL);
        c2.addView(pbList, Ui.matchWrap());
        page.addView(c2, Ui.gapBelow(a, 12));

        // history
        LinearLayout c3 = Ui.card(a);
        LinearLayout hr = Ui.row(a);
        hr.addView(Ui.heading(a, "History"), Ui.weight(1));
        Button exp = Ui.chip(a, "Export");
        exp.setOnClickListener(v -> exportCsv());
        Button imp = Ui.chip(a, "Import");
        imp.setOnClickListener(v -> importDialog());
        hr.addView(exp, Ui.margins(a, 0, 0, 6, 0));
        hr.addView(imp);
        c3.addView(hr, Ui.matchWrap());
        history = new LinearLayout(a);
        history.setOrientation(LinearLayout.VERTICAL);
        c3.addView(history, Ui.matchWrap());
        page.addView(c3, Ui.matchWrap());

        setType(a.prefs.getInt("l_type", 0));
        updateDateBtn();
        refresh();
        return page;
    }

    private TextView stat(LinearLayout parent, String label) {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.text(a, label, 12, Ui.DIM));
        TextView v = Ui.bold(a, "--", 22, Ui.TEXT);
        col.addView(v);
        parent.addView(col, Ui.weight(1));
        return v;
    }

    void onShown() {
        refresh();
    }

    void onUnitChanged() {
        refresh();
        updateLivePace();
    }

    private void setType(int t) {
        if (t < 0 || t >= TYPES.length) t = 0;
        newType = t;
        for (int i = 0; i < TYPES.length; i++) Ui.setSelected(a, typeBtns[i], i == t);
        a.prefs.edit().putInt("l_type", t).apply();
    }

    private void updateDateBtn() {
        long today = startOfDay(System.currentTimeMillis());
        String prefix = newDate == today ? "Today · " : "";
        dateBtn.setText("📅  " + prefix + dayFmt.format(new Date(newDate)));
    }

    private void pickDate() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(newDate);
        DatePickerDialog d = new DatePickerDialog(a, (view, y, m, day) -> {
            Calendar n = Calendar.getInstance();
            n.clear();
            n.set(y, m, day, 12, 0, 0);
            newDate = startOfDay(n.getTimeInMillis());
            updateDateBtn();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        d.getDatePicker().setMaxDate(System.currentTimeMillis());
        d.show();
    }

    private void updateLivePace() {
        double d = Pace.parseNum(distEdit.getText().toString());
        double t = Pace.parseTime(timeEdit.getText().toString());
        if (d > 0 && t > 0) {
            double spm = t / (d * a.unitM());
            livePace.setText("Pace " + a.pace(spm) + " · " + a.speed(spm));
        } else {
            livePace.setText("Distance in " + a.unit() + ", time as h:mm:ss or m:ss");
        }
    }

    private void saveNew() {
        double d = Pace.parseNum(distEdit.getText().toString());
        double t = Pace.parseTime(timeEdit.getText().toString());
        if (!(d > 0 && t > 0)) {
            a.toast("Enter a distance and a time");
            return;
        }
        Run r = new Run();
        r.date = newDate;
        r.meters = d * a.unitM();
        r.seconds = t;
        r.type = newType;
        r.note = noteEdit.getText().toString().trim();
        int pbBefore = pbIndexBeaten(r);
        runs.add(r);
        sortRuns();
        persist();
        distEdit.setText("");
        timeEdit.setText("");
        noteEdit.setText("");
        a.hideKeyboard();
        refresh();
        if (pbBefore >= 0) a.toast("New personal best for " + Pace.RACE_NAMES[pbBefore] + "! 🎉");
        else a.toast("Run saved");
    }

    /** Returns the race index if this run beats (or sets) a PB, else -1. */
    private int pbIndexBeaten(Run r) {
        int ri = Pace.raceIndex(r.meters);
        if (ri < 0) return -1;
        for (Run o : runs) {
            if (Pace.raceIndex(o.meters) == ri && o.seconds / o.meters <= r.seconds / r.meters) return -1;
        }
        return ri;
    }

    private void refresh() {
        if (history == null) return;
        double u = a.unitM();
        long now = System.currentTimeMillis();
        long weekStart = startOfWeek(now);
        Calendar mc = Calendar.getInstance();
        mc.setTimeInMillis(startOfDay(now));
        mc.set(Calendar.DAY_OF_MONTH, 1);
        long monthStart = mc.getTimeInMillis();
        double wk = 0, mo = 0, tot = 0;
        int wkRuns = 0, moRuns = 0;
        for (Run r : runs) {
            tot += r.meters;
            if (r.date >= weekStart) {
                wk += r.meters;
                wkRuns++;
            }
            if (r.date >= monthStart) {
                mo += r.meters;
                moRuns++;
            }
        }
        statWeek.setText(Pace.num(wk / u, 1) + " " + a.unit() + "  ·  " + wkRuns);
        statMonth.setText(Pace.num(mo / u, 1) + " " + a.unit() + "  ·  " + moRuns);
        statTotal.setText(Pace.num(tot / u, 0) + " " + a.unit() + "  ·  " + runs.size());

        // weekly chart data and streak
        int weeks = 12;
        double[] wd = new double[weeks];
        double[] wt = new double[weeks];
        double[] wp = new double[weeks];
        String[] labels = new String[weeks];
        long[] starts = new long[weeks + 1];
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(weekStart);
        c.add(Calendar.DAY_OF_YEAR, -7 * (weeks - 1));
        for (int i = 0; i <= weeks; i++) {
            starts[i] = c.getTimeInMillis();
            if (i < weeks) labels[i] = shortFmt.format(new Date(starts[i]));
            c.add(Calendar.DAY_OF_YEAR, 7);
        }
        for (Run r : runs) {
            for (int i = 0; i < weeks; i++) {
                if (r.date >= starts[i] && r.date < starts[i + 1]) {
                    wd[i] += r.meters;
                    wt[i] += r.seconds;
                }
            }
        }
        for (int i = 0; i < weeks; i++) {
            wp[i] = wd[i] > 0 ? wt[i] / wd[i] * u : 0;
            wd[i] = wd[i] / u;
        }
        chart.setData(wd, wp, labels, a.unit());
        statStreak.setText(streakWeeks(weekStart) + " wk");

        // personal bests
        pbList.removeAllViews();
        int shown = 0;
        for (int ri = 0; ri < Pace.RACE_M.length; ri++) {
            Run best = null;
            for (Run r : runs) {
                if (Pace.raceIndex(r.meters) != ri) continue;
                if (best == null || r.seconds / r.meters < best.seconds / best.meters) best = r;
            }
            if (best == null) continue;
            shown++;
            double norm = best.seconds / best.meters * Pace.RACE_M[ri];
            LinearLayout row = Ui.row(a);
            row.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 4));
            row.addView(Ui.bold(a, Pace.RACE_NAMES[ri], 15, Ui.ACCENT), Ui.weight(1));
            row.addView(Ui.bold(a, Pace.time(norm), 15, Ui.TEXT), Ui.weight(1));
            TextView dt = Ui.text(a, shortFmt.format(new Date(best.date)) + " · VDOT "
                    + Pace.num(Pace.vdot(Pace.RACE_M[ri], norm), 1), 12, Ui.DIM);
            row.addView(dt, Ui.weight(1.3f));
            pbList.addView(row, Ui.matchWrap());
        }
        if (shown == 0) {
            pbList.addView(Ui.text(a, "Log a run over a standard distance (5K, 10K, half…) "
                    + "and your best time shows here.", 13, Ui.DIM));
        }

        // history list
        history.removeAllViews();
        if (runs.isEmpty()) {
            history.addView(Ui.text(a, "No runs yet. Your log stays on this phone; "
                    + "use Export to back it up.", 13, Ui.DIM));
        }
        int limit = Math.min(runs.size(), 150);
        for (int i = 0; i < limit; i++) {
            final Run r = runs.get(i);
            LinearLayout item = new LinearLayout(a);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
            View stripe = new View(a);
            stripe.setBackground(Ui.round(TYPE_COLORS[r.type], Ui.dp(a, 3)));
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Ui.dp(a, 5),
                    LinearLayout.LayoutParams.MATCH_PARENT);
            sl.rightMargin = Ui.dp(a, 10);
            item.addView(stripe, sl);
            LinearLayout col = new LinearLayout(a);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout top = Ui.row(a);
            top.addView(Ui.bold(a, a.dist(r.meters), 16, Ui.TEXT), Ui.weight(1));
            top.addView(Ui.bold(a, Pace.time(r.seconds), 16, Ui.TEXT));
            col.addView(top, Ui.matchWrap());
            LinearLayout bot = Ui.row(a);
            bot.addView(Ui.text(a, shortFmt.format(new Date(r.date)) + " · " + TYPES[r.type], 12, Ui.DIM),
                    Ui.weight(1));
            bot.addView(Ui.text(a, a.pace(r.seconds / r.meters), 12, Ui.ACCENT));
            col.addView(bot, Ui.matchWrap());
            if (r.note != null && !r.note.isEmpty()) col.addView(Ui.text(a, r.note, 12, Ui.DIM));
            item.addView(col, Ui.weight(1));
            item.setOnClickListener(v -> runMenu(r));
            history.addView(item, Ui.matchWrap());
            if (i < limit - 1) history.addView(Ui.divider(a));
        }
        if (runs.size() > limit) {
            history.addView(Ui.text(a, "+ " + (runs.size() - limit) + " older runs (in Export)", 12, Ui.DIM));
        }
    }

    private int streakWeeks(long weekStart) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(weekStart);
        int streak = 0;
        boolean first = true;
        for (int i = 0; i < 520; i++) {
            long s = c.getTimeInMillis();
            Calendar e = (Calendar) c.clone();
            e.add(Calendar.DAY_OF_YEAR, 7);
            long end = e.getTimeInMillis();
            boolean any = false;
            for (Run r : runs) {
                if (r.date >= s && r.date < end) {
                    any = true;
                    break;
                }
            }
            if (any) streak++;
            else if (!first) break;
            // an empty current week does not break the streak yet
            first = false;
            c.add(Calendar.DAY_OF_YEAR, -7);
        }
        return streak;
    }

    private void runMenu(Run r) {
        String title = a.dist(r.meters) + " in " + Pace.time(r.seconds);
        String[] opts = {"Predict races from this run", "Make splits at this pace", "Delete run"};
        new AlertDialog.Builder(a)
                .setTitle(title)
                .setItems(opts, (d, which) -> {
                    if (which == 0) {
                        a.predict.load(r.meters, r.seconds);
                        a.showTabFromPage(2);
                    } else if (which == 1) {
                        a.splits.load(r.meters, r.seconds);
                        a.showTabFromPage(1);
                    } else {
                        new AlertDialog.Builder(a)
                                .setMessage("Delete this run?")
                                .setPositiveButton("Delete", (d2, w2) -> {
                                    runs.remove(r);
                                    persist();
                                    refresh();
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    }
                })
                .show();
    }

    /** The logged run with the highest VDOT (1.5 km or longer), or null. */
    Run bestVdotRun() {
        Run best = null;
        double bv = 0;
        for (Run r : runs) {
            if (r.meters < 1500 || r.seconds < 180) continue;
            double v = Pace.vdot(r.meters, r.seconds);
            if (v > bv && v < 90) {
                bv = v;
                best = r;
            }
        }
        return best;
    }

    // ---------- import / export ----------

    private void exportCsv() {
        if (runs.isEmpty()) {
            a.toast("No runs to export");
            return;
        }
        StringBuilder sb = new StringBuilder("date,distance_km,time,type,note\n");
        for (Run r : runs) {
            sb.append(isoFmt.format(new Date(r.date))).append(',')
                    .append(Pace.num(r.meters / 1000.0, 3)).append(',')
                    .append(Pace.time(r.seconds)).append(',')
                    .append(TYPES[r.type]).append(',')
                    .append(r.note == null ? "" : r.note.replace(',', ';').replace('\n', ' '))
                    .append('\n');
        }
        a.share("Pace Lab run log", sb.toString());
    }

    private void importDialog() {
        final EditText e = new EditText(a);
        e.setHint("date,distance_km,time,type,note\n2026-11-30,10,48:12,Race,Parkrun x2");
        e.setMinLines(5);
        e.setTextSize(13);
        int p = Ui.dp(a, 16);
        LinearLayout box = new LinearLayout(a);
        box.setPadding(p, p / 2, p, 0);
        box.addView(e, Ui.matchWrap());
        new AlertDialog.Builder(a)
                .setTitle("Import runs (CSV)")
                .setMessage("Paste lines exported from Pace Lab. Duplicates are skipped.")
                .setView(box)
                .setPositiveButton("Import", (d, w) -> importCsv(e.getText().toString()))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void importCsv(String text) {
        int added = 0, bad = 0;
        String[] lines = text.split("\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.toLowerCase(Locale.US).startsWith("date")) continue;
            String[] f = line.split(",", 5);
            if (f.length < 3) {
                bad++;
                continue;
            }
            try {
                Date dt = isoFmt.parse(f[0].trim());
                double km = Pace.parseNum(f[1]);
                double t = Pace.parseTime(f[2]);
                if (dt == null || km <= 0 || t <= 0) {
                    bad++;
                    continue;
                }
                Run r = new Run();
                r.date = startOfDay(dt.getTime());
                r.meters = km * 1000.0;
                r.seconds = t;
                r.type = 0;
                if (f.length > 3) {
                    for (int i = 0; i < TYPES.length; i++) {
                        if (TYPES[i].equalsIgnoreCase(f[3].trim())) r.type = i;
                    }
                }
                r.note = f.length > 4 ? f[4].trim() : "";
                boolean dup = false;
                for (Run o : runs) {
                    if (o.date == r.date && Math.abs(o.meters - r.meters) < 5
                            && Math.abs(o.seconds - r.seconds) < 1) {
                        dup = true;
                        break;
                    }
                }
                if (!dup) {
                    runs.add(r);
                    added++;
                }
            } catch (ParseException ex) {
                bad++;
            }
        }
        sortRuns();
        persist();
        refresh();
        a.toast("Imported " + added + " run" + (added == 1 ? "" : "s")
                + (bad > 0 ? " (" + bad + " lines skipped)" : ""));
    }

    // ---------- storage ----------

    private void sortRuns() {
        Collections.sort(runs, (x, y) -> Long.compare(y.date, x.date));
    }

    private void load() {
        runs.clear();
        String s = a.prefs.getString("runs", "[]");
        try {
            JSONArray arr = new JSONArray(s);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Run r = new Run();
                r.date = o.getLong("d");
                r.meters = o.getDouble("m");
                r.seconds = o.getDouble("s");
                r.type = Math.max(0, Math.min(TYPES.length - 1, o.optInt("t", 0)));
                r.note = o.optString("n", "");
                runs.add(r);
            }
        } catch (Exception e) {
            // corrupt data: start fresh but keep the raw string for safety
            a.prefs.edit().putString("runs_backup", s).apply();
        }
        sortRuns();
    }

    private void persist() {
        JSONArray arr = new JSONArray();
        try {
            for (Run r : runs) {
                JSONObject o = new JSONObject();
                o.put("d", r.date);
                o.put("m", r.meters);
                o.put("s", r.seconds);
                o.put("t", r.type);
                o.put("n", r.note == null ? "" : r.note);
                arr.put(o);
            }
        } catch (Exception e) {
            return;
        }
        a.prefs.edit().putString("runs", arr.toString()).apply();
    }

    static long startOfDay(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    static long startOfWeek(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(startOfDay(t));
        int dow = c.get(Calendar.DAY_OF_WEEK); // Sunday = 1
        int back = (dow + 5) % 7;             // days since Monday
        c.add(Calendar.DAY_OF_YEAR, -back);
        return c.getTimeInMillis();
    }
}
