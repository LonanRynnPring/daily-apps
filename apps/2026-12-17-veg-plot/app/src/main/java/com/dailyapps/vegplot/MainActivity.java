package com.dailyapps.vegplot;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Paint;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.GregorianCalendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity implements BedView.Listener {
    private static final String[] TABS = {"Beds", "Jobs", "Harvest", "Crops", "More"};

    private Plan plan;
    private int year, week, tab, bedIndex;
    private String crop = "lettuce";

    private LinearLayout body;
    private final List<TextView> tabViews = new ArrayList<>();
    private TextView yearLabel;

    // Live parts of the bed screen.
    private BedView bedView;
    private LinearLayout detail;
    private TextView weekLabel;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        plan = Store.load(this);
        GregorianCalendar today = new GregorianCalendar();
        year = plan.currentSeason(today);
        week = clampWeek(plan.weekOf(year, today));
        // Out of season, open on early summer so the plan has something to show.
        if (week < -8 || week > 30) week = 12;
        if (state != null) {
            year = state.getInt("year", year);
            week = state.getInt("week", week);
            tab = state.getInt("tab", 0);
            bedIndex = state.getInt("bed", 0);
            crop = state.getString("crop", crop);
        }

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);

        LinearLayout head = Ui.row(this);
        head.setBackgroundColor(Ui.GREEN);
        head.setPadding(dp(14), dp(8), dp(8), dp(8));
        head.addView(Ui.text(this, "Veg Plot", 20, 0xFFFFFFFF, true), new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(Ui.button(this, "<", false, v -> changeYear(-1)));
        yearLabel = Ui.text(this, "", 16, 0xFFFFFFFF, true);
        yearLabel.setPadding(dp(10), 0, dp(10), 0);
        head.addView(yearLabel);
        head.addView(Ui.button(this, ">", false, v -> changeYear(1)));
        root.addView(head);

        body = Ui.column(this);
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bar = Ui.row(this);
        bar.setBackgroundColor(Ui.CARD);
        for (int i = 0; i < TABS.length; i++) {
            final int n = i;
            TextView t = Ui.text(this, TABS[i], 14, Ui.SOFT, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(16), 0, dp(16));
            t.setOnClickListener(v -> {
                tab = n;
                render();
            });
            tabViews.add(t);
            bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        root.addView(bar);
        setContentView(root);
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("year", year);
        out.putInt("week", week);
        out.putInt("tab", tab);
        out.putInt("bed", bedIndex);
        out.putString("crop", crop);
    }

    private int dp(int v) {
        return Ui.dp(this, v);
    }

    private static int clampWeek(int w) {
        return Math.max(Plan.FIRST_WEEK, Math.min(Plan.LAST_WEEK, w));
    }

    private void save() {
        Store.save(this, plan);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private void changeYear(int by) {
        year += by;
        render();
    }

    private Plan.Bed bed() {
        bedIndex = Math.max(0, Math.min(bedIndex, plan.beds.size() - 1));
        return plan.beds.get(bedIndex);
    }

    private void render() {
        yearLabel.setText(String.valueOf(year));
        for (int i = 0; i < tabViews.size(); i++) {
            tabViews.get(i).setTextColor(i == tab ? Ui.GREEN : Ui.SOFT);
            tabViews.get(i).setBackgroundColor(i == tab ? Ui.PALE : Ui.CARD);
        }
        body.removeAllViews();
        bedView = null;
        if (tab == 0) {
            bedScreen();
            return;
        }
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = Ui.column(this);
        list.setPadding(dp(12), dp(8), dp(12), dp(24));
        scroll.addView(list);
        body.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        if (tab == 1) jobScreen(list);
        else if (tab == 2) harvestScreen(list);
        else if (tab == 3) cropScreen(list);
        else moreScreen(list);
    }

    // ---- Beds ----

    private void bedScreen() {
        Plan.Bed current = bed();
        LinearLayout chips = Ui.row(this);
        chips.setPadding(dp(10), dp(4), dp(10), 0);
        for (int i = 0; i < plan.beds.size(); i++) {
            final int n = i;
            chips.addView(Ui.button(this, plan.beds.get(i).name, i == bedIndex, v -> {
                if (bedIndex == n) editBed(plan.beds.get(n));
                else {
                    bedIndex = n;
                    render();
                }
            }), Ui.chip(this));
        }
        chips.addView(Ui.button(this, "+ Bed", false, v -> editBed(null)), Ui.chip(this));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.addView(chips);
        body.addView(hs);

        LinearLayout pick = Ui.row(this);
        pick.setPadding(dp(10), 0, dp(10), 0);
        Crop c = Crop.get(crop);
        TextView choose = Ui.button(this, "Planting: " + c.name + "  \u25be", false, v -> chooseCrop());
        pick.addView(choose, Ui.chip(this));
        pick.addView(Ui.text(this, "Drag on the soil", 13, Ui.SOFT, false));
        body.addView(pick);

        bedView = new BedView(this);
        bedView.setListener(this);
        body.addView(bedView, new LinearLayout.LayoutParams(-1, 0, 1));

        weekLabel = Ui.text(this, "", 14, Ui.INK, true);
        weekLabel.setGravity(Gravity.CENTER);
        body.addView(weekLabel);
        SeekBar seek = new SeekBar(this);
        seek.setMax(Plan.LAST_WEEK - Plan.FIRST_WEEK);
        seek.setProgress(week - Plan.FIRST_WEEK);
        seek.setPadding(dp(20), dp(10), dp(20), dp(10));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                week = progress + Plan.FIRST_WEEK;
                refreshBed();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        body.addView(seek);

        ScrollView scroll = new ScrollView(this);
        detail = Ui.column(this);
        detail.setPadding(dp(12), 0, dp(12), dp(8));
        scroll.addView(detail);
        body.addView(scroll, new LinearLayout.LayoutParams(-1, dp(170)));
        bedView.show(plan, current, year, week);
        refreshBed();
    }

    private void refreshBed() {
        if (bedView == null) return;
        Plan.Bed b = bed();
        int rel = week;
        weekLabel.setText("Week of " + plan.dateText(year, week) + "  \u00b7  "
                + (rel == 0 ? "last frost" : Math.abs(rel) + " wk " + (rel < 0 ? "before" : "after") + " last frost"));
        bedView.show(plan, b, year, week);
        fillDetail();
    }

    private void fillDetail() {
        detail.removeAllViews();
        final Plan.Planting p = bedView.selected;
        if (p != null && p.bed == bed().id && p.year == year) {
            detail.addView(plantingCard(p), Ui.spaced(this));
        }
        List<Plan.Note> notes = plan.notes(bed().id, year);
        for (Plan.Note n : notes) {
            if (p != null && n.a != p && n.b != p) continue;
            TextView t = Ui.text(this, (n.good ? "+  " : "!  ") + n.text, 13, n.good ? Ui.GREEN : Ui.RED, false);
            t.setPadding(0, dp(3), 0, dp(3));
            detail.addView(t);
        }
        if (p == null) {
            float used = 0;
            for (Plan.Planting q : plan.in(bed().id, year)) {
                if (week >= q.start() && week < q.finish()) used += q.w * (float) q.h;
            }
            int pct = Math.min(100, Math.round(100 * used / (bed().w * (float) bed().h)));
            detail.addView(Ui.text(this, pct + "% of " + bed().name + " is growing this week. Slide to move through "
                    + "the season; dashed blocks are planned for another time. Tap the bed's name again to edit it.",
                    13, Ui.SOFT, false));
        }
    }

    private View plantingCard(final Plan.Planting p) {
        Crop c = p.c();
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, c.name + " \u00b7 " + Plan.count(p) + " plants \u00b7 " + p.w + "x" + p.h + " cm",
                16, Ui.INK, true));
        card.addView(Ui.text(this, "In the ground " + plan.dateText(year, p.start()) + " to "
                + plan.dateText(year, p.finish()) + (p.shift == 0 ? "" : "  (" + (p.shift > 0 ? "+" : "") + p.shift + " wk)"),
                13, Ui.SOFT, false));
        LinearLayout a = Ui.row(this);
        a.addView(Ui.button(this, "Earlier", false, v -> shift(p, -1)), Ui.chip(this));
        a.addView(Ui.button(this, "Later", false, v -> shift(p, 1)), Ui.chip(this));
        a.addView(Ui.button(this, "Delete", false, v -> {
            plan.plantings.remove(p);
            bedView.selected = null;
            save();
            refreshBed();
        }), Ui.chip(this));
        card.addView(a);
        if (plan.clash(p) != null) {
            card.addView(Ui.button(this, "Wait until the soil is free", true, v -> {
                if (plan.fitAfter(p)) {
                    week = clampWeek(p.start());
                    save();
                    render();
                    toast("Moved to " + plan.dateText(year, p.start()));
                } else {
                    toast("Too late in the season for " + p.c().name.toLowerCase(Locale.UK) + ". Move or shrink it.");
                }
            }));
        }
        return card;
    }

    private void shift(Plan.Planting p, int by) {
        int next = p.shift + by;
        if (next > p.c().maxLate || next < -3) {
            toast(by > 0 ? "That is as late as this crop should start" : "That is too early for this crop");
            return;
        }
        p.shift = next;
        save();
        refreshBed();
    }

    @Override
    public void onDrawn(int x, int y, int w, int h) {
        Plan.Planting p = plan.add(bed(), year, crop, x, y, w, h);
        // If something else holds the soil now, try to follow on after it.
        if (plan.clash(p) != null && plan.fitAfter(p)) toast("Scheduled to follow the crop already there");
        if (week < p.start() || week >= p.finish()) week = clampWeek(p.c().pick + p.shift);
        save();
        render();
        bedView.selected = p;
        refreshBed();
    }

    @Override
    public void onSelected(Plan.Planting p) {
        if (bedView != null) fillDetail();
    }

    @Override
    public void onChanged() {
        save();
        refreshBed();
    }

    private void chooseCrop() {
        String[] names = new String[Crop.ALL.length];
        for (int i = 0; i < names.length; i++) {
            Crop c = Crop.ALL[i];
            names[i] = c.name + "  (" + c.inRow + " x " + c.rowGap + " cm)";
        }
        new AlertDialog.Builder(this).setTitle("Choose a crop").setItems(names, (d, which) -> {
            crop = Crop.ALL[which].id;
            render();
        }).show();
    }

    private EditText field(LinearLayout into, String label, String value, boolean number) {
        into.addView(Ui.text(this, label, 13, Ui.SOFT, false));
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setText(value);
        if (number) e.setInputType(InputType.TYPE_CLASS_NUMBER);
        into.addView(e);
        return e;
    }

    private static int number(EditText e, int fallback) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (NumberFormatException x) {
            return fallback;
        }
    }

    /** Adds a bed when {@code b} is null, otherwise edits it. */
    private void editBed(final Plan.Bed b) {
        LinearLayout form = Ui.column(this);
        form.setPadding(dp(20), dp(8), dp(20), 0);
        final EditText name = field(form, "Name", b == null ? "Bed " + (plan.beds.size() + 1) : b.name, false);
        final EditText w = field(form, "Width (cm)", String.valueOf(b == null ? 120 : b.w), true);
        final EditText h = field(form, "Length (cm)", String.valueOf(b == null ? 240 : b.h), true);
        AlertDialog.Builder d = new AlertDialog.Builder(this).setTitle(b == null ? "New bed" : "Edit bed")
                .setView(form)
                .setPositiveButton("Save", (dialog, which) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) n = "Bed";
                    int width = Math.max(30, Math.min(2000, number(w, 120) / 10 * 10));
                    int length = Math.max(30, Math.min(2000, number(h, 240) / 10 * 10));
                    if (b == null) {
                        plan.addBed(n, width, length);
                        bedIndex = plan.beds.size() - 1;
                    } else {
                        b.name = n;
                        b.w = width;
                        b.h = length;
                        // Keep every block inside the new outline.
                        for (Plan.Planting p : plan.plantings) {
                            if (p.bed != b.id) continue;
                            p.w = Math.min(p.w, width);
                            p.h = Math.min(p.h, length);
                            p.x = Math.min(p.x, width - p.w);
                            p.y = Math.min(p.y, length - p.h);
                        }
                    }
                    save();
                    render();
                })
                .setNegativeButton("Cancel", null);
        if (b != null && plan.beds.size() > 1) {
            d.setNeutralButton("Delete", (dialog, which) -> confirm("Delete " + b.name + " and every year of its crops?",
                    () -> {
                        for (int i = plan.plantings.size() - 1; i >= 0; i--) {
                            if (plan.plantings.get(i).bed == b.id) plan.plantings.remove(i);
                        }
                        plan.beds.remove(b);
                        bedIndex = 0;
                        save();
                        render();
                    }));
        }
        d.show();
    }

    private void confirm(String message, final Runnable yes) {
        new AlertDialog.Builder(this).setMessage(message)
                .setPositiveButton("Yes", (DialogInterface d, int which) -> yes.run())
                .setNegativeButton("No", null)
                .show();
    }

    // ---- Jobs ----

    private void jobScreen(LinearLayout list) {
        List<Plan.Job> jobs = plan.jobs(year);
        if (jobs.isEmpty()) {
            list.addView(Ui.text(this, "No jobs for " + year + " yet. Draw some crops on a bed and the sowing, "
                    + "planting and harvest dates appear here.", 15, Ui.SOFT, false));
            return;
        }
        int now = plan.weekOf(year, new GregorianCalendar());
        int due = 0, done = 0;
        for (Plan.Job j : jobs) {
            if ((j.p.done & j.type) != 0) done++;
            else if (j.week <= now + 1) due++;
        }
        list.addView(Ui.text(this, done + " of " + jobs.size() + " done \u00b7 " + due + " due now or overdue",
                15, Ui.INK, true));
        list.addView(Ui.button(this, "Share job list", false, v -> share(jobText())), Ui.spaced(this));
        String month = "";
        SimpleDateFormat monthName = new SimpleDateFormat("MMMM yyyy", Locale.UK);
        for (final Plan.Job j : jobs) {
            String m = monthName.format(plan.date(year, j.week).getTime());
            if (!m.equals(month)) {
                month = m;
                TextView h = Ui.text(this, m, 17, Ui.GREEN, true);
                h.setPadding(0, dp(14), 0, dp(4));
                list.addView(h);
            }
            boolean finished = (j.p.done & j.type) != 0;
            boolean late = !finished && j.week <= now + 1;
            LinearLayout card = Ui.card(this);
            TextView t = Ui.text(this, (finished ? "\u2611  " : "\u2610  ") + j.text, 15,
                    finished ? Ui.SOFT : Ui.INK, false);
            if (finished) t.setPaintFlags(t.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            card.addView(t);
            card.addView(Ui.text(this, "Week of " + plan.dateText(year, j.week) + (late ? "  \u00b7  due" : ""),
                    12, late ? Ui.RED : Ui.SOFT, late));
            card.setOnClickListener(v -> {
                j.p.done ^= j.type;
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                save();
                ScrollView s = (ScrollView) body.getChildAt(0);
                final int y = s.getScrollY();
                render();
                final ScrollView fresh = (ScrollView) body.getChildAt(0);
                fresh.post(() -> fresh.scrollTo(0, y));
            });
            list.addView(card, Ui.spaced(this));
        }
    }

    private String jobText() {
        StringBuilder s = new StringBuilder("Veg Plot jobs " + year + "\n");
        for (Plan.Job j : plan.jobs(year)) {
            s.append((j.p.done & j.type) != 0 ? "[x] " : "[ ] ")
                    .append(plan.dateText(year, j.week)).append("  ").append(j.text).append('\n');
        }
        return s.toString();
    }

    // ---- Harvest ----

    private void harvestScreen(LinearLayout list) {
        // Totals per crop: {expected, picked}.
        Map<String, float[]> totals = new LinkedHashMap<>();
        float expected = 0, picked = 0;
        for (Plan.Planting p : plan.season(year)) {
            if (p.c().kgPerM2 <= 0) continue;
            float[] t = totals.get(p.crop);
            if (t == null) {
                t = new float[2];
                totals.put(p.crop, t);
            }
            t[0] += Plan.expectedKg(p);
            t[1] += p.harvested;
            expected += Plan.expectedKg(p);
            picked += p.harvested;
        }
        if (totals.isEmpty()) {
            list.addView(Ui.text(this, "Plant something for " + year + " to see the expected harvest and log "
                    + "what you pick.", 15, Ui.SOFT, false));
            return;
        }
        list.addView(Ui.text(this, String.format(Locale.UK, "%.1f kg picked of about %.1f kg expected", picked, expected),
                17, Ui.INK, true));
        list.addView(Ui.text(this, "Tap a crop to add what you picked. Estimates assume a fair season.",
                13, Ui.SOFT, false));
        for (Map.Entry<String, float[]> e : totals.entrySet()) {
            final String id = e.getKey();
            float[] t = e.getValue();
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, Crop.get(id).name, 16, Ui.INK, true));
            card.addView(Ui.text(this, String.format(Locale.UK, "%.2f kg of %.1f kg", t[1], t[0]), 13, Ui.SOFT, false));
            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(1000);
            bar.setProgress(t[0] <= 0 ? 0 : Math.min(1000, Math.round(1000 * t[1] / t[0])));
            card.addView(bar, new LinearLayout.LayoutParams(-1, dp(12)));
            card.setOnClickListener(v -> logHarvest(id));
            list.addView(card, Ui.spaced(this));
        }
    }

    private void logHarvest(final String id) {
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        e.setHint("grams (use a minus to correct)");
        new AlertDialog.Builder(this).setTitle("Picked: " + Crop.get(id).name).setView(e)
                .setPositiveButton("Add", (d, which) -> {
                    float kg = number(e, 0) / 1000f;
                    for (Plan.Planting p : plan.season(year)) {
                        if (p.crop.equals(id)) {
                            p.harvested = Math.max(0, p.harvested + kg);
                            break;
                        }
                    }
                    save();
                    render();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---- Crop guide ----

    private void cropScreen(LinearLayout list) {
        list.addView(Ui.text(this, "Dates are for " + year + " from your last frost. Tap a crop to plant it.",
                13, Ui.SOFT, false));
        for (final Crop c : Crop.ALL) {
            LinearLayout card = Ui.card(this);
            LinearLayout title = Ui.row(this);
            View dot = new View(this);
            dot.setBackground(Ui.round(this, c.colour, 8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(16), dp(16));
            lp.rightMargin = dp(8);
            title.addView(dot, lp);
            title.addView(Ui.text(this, c.name, 17, Ui.INK, true));
            card.addView(title);
            card.addView(Ui.text(this, c.family + " \u00b7 " + c.inRow + " cm apart, rows " + c.rowGap + " cm",
                    13, Ui.SOFT, false));
            String dates = (c.indoors == Crop.NONE ? "Sow or plant " + plan.dateText(year, c.out)
                    : "Sow indoors " + plan.dateText(year, c.indoors) + ", out " + plan.dateText(year, c.out))
                    + "\nHarvest " + plan.dateText(year, c.pick) + " to " + plan.dateText(year, c.end);
            card.addView(Ui.text(this, dates, 14, Ui.GREEN, true));
            card.addView(Ui.text(this, c.tip, 13, Ui.INK, false));
            String good = neighbours(c.id, "+"), bad = neighbours(c.id, "-");
            if (!good.isEmpty()) card.addView(Ui.text(this, "Good with: " + good, 13, Ui.GREEN, false));
            if (!bad.isEmpty()) card.addView(Ui.text(this, "Keep from: " + bad, 13, Ui.RED, false));
            card.setOnClickListener(v -> {
                crop = c.id;
                tab = 0;
                render();
            });
            list.addView(card, Ui.spaced(this));
        }
    }

    private static String neighbours(String id, String sign) {
        StringBuilder s = new StringBuilder();
        for (String[] p : Crop.PAIRS) {
            if (!p[2].equals(sign)) continue;
            String other = p[0].equals(id) ? p[1] : p[1].equals(id) ? p[0] : null;
            if (other == null) continue;
            if (s.length() > 0) s.append(", ");
            s.append(Crop.get(other).name.toLowerCase(Locale.UK));
        }
        return s.toString();
    }

    // ---- More ----

    private void moreScreen(LinearLayout list) {
        LinearLayout frost = Ui.card(this);
        frost.addView(Ui.text(this, "Average last spring frost: " + plan.dateText(year, 0), 16, Ui.INK, true));
        frost.addView(Ui.text(this, "Every date in the app is counted from this. The default of 20 April suits much "
                + "of lowland Britain; set your own.", 13, Ui.SOFT, false));
        frost.addView(Ui.button(this, "Change date", true, v -> new DatePickerDialog(this,
                (DatePicker picker, int y, int m, int d) -> {
                    plan.frostMonth = m + 1;
                    plan.frostDay = d;
                    save();
                    render();
                }, year, plan.frostMonth - 1, plan.frostDay).show()), Ui.spaced(this));
        list.addView(frost, Ui.spaced(this));

        LinearLayout rot = Ui.card(this);
        rot.addView(Ui.text(this, "Rotate from " + (year - 1), 16, Ui.INK, true));
        rot.addView(Ui.text(this, "Copies last year's layout into " + year + ", moving each bed's crops on to the "
                + "next bed so families don't sit in the same soil. Needs two or more beds to rotate.",
                13, Ui.SOFT, false));
        rot.addView(Ui.button(this, "Copy and rotate", false, v -> {
            if (plan.season(year - 1).isEmpty()) toast("Nothing planted in " + (year - 1));
            else if (!plan.season(year).isEmpty()) toast(year + " already has crops; remove them first");
            else {
                toast("Copied " + plan.rotateFrom(year) + " blocks");
                save();
                tab = 0;
                render();
            }
        }), Ui.spaced(this));
        list.addView(rot, Ui.spaced(this));

        LinearLayout order = Ui.card(this);
        order.addView(Ui.text(this, "Seed and plant list " + year, 16, Ui.INK, true));
        final String shopping = shoppingText();
        order.addView(Ui.text(this, shopping, 14, Ui.INK, false));
        order.addView(Ui.button(this, "Share list", false, v -> share(shopping)), Ui.spaced(this));
        list.addView(order, Ui.spaced(this));

        LinearLayout back = Ui.card(this);
        back.addView(Ui.text(this, "Backup", 16, Ui.INK, true));
        back.addView(Ui.button(this, "Copy backup", false, v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Veg Plot backup", Store.toJson(plan)));
            toast("Backup copied");
        }), Ui.spaced(this));
        back.addView(Ui.button(this, "Restore from text", false, v -> restore()), Ui.spaced(this));
        list.addView(back, Ui.spaced(this));
    }

    private String shoppingText() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Plan.Planting p : plan.season(year)) {
            Integer n = counts.get(p.crop);
            counts.put(p.crop, (n == null ? 0 : n) + Plan.count(p));
        }
        if (counts.isEmpty()) return "Nothing planted yet.";
        StringBuilder s = new StringBuilder();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (s.length() > 0) s.append('\n');
            // Allow a third extra for failed germination.
            int spare = (e.getValue() * 4 + 2) / 3;
            s.append(Crop.get(e.getKey()).name).append(": ").append(e.getValue())
                    .append(" plants, start about ").append(spare);
        }
        return s.toString();
    }

    private void restore() {
        final EditText e = new EditText(this);
        e.setHint("Paste backup text");
        e.setMaxLines(6);
        new AlertDialog.Builder(this).setTitle("Restore (replaces current plan)").setView(e)
                .setPositiveButton("Restore", (d, which) -> {
                    Plan loaded = Store.fromJson(e.getText().toString().trim());
                    if (loaded == null || loaded.beds.isEmpty()) {
                        toast("That is not a Veg Plot backup");
                        return;
                    }
                    plan = loaded;
                    bedIndex = 0;
                    save();
                    render();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void share(String text) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(i, "Share"));
    }
}
