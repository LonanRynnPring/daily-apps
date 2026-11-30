package com.dailyapps.doughmath;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Plans a bake backwards from a ready time, then guides you through it live. */
final class ScheduleScreen {
    private final MainActivity a;
    private final SimpleDateFormat dayTime = new SimpleDateFormat("EEE HH:mm", Locale.getDefault());
    private final SimpleDateFormat timeOnly = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private int lastStepIndex = -2;

    ScheduleScreen(MainActivity a) { this.a = a; }

    View build() {
        JSONObject act = a.store.active();
        if (act != null) return buildLive(act);
        return buildPlan();
    }

    void tick() {
        JSONObject act = a.store.active();
        if (act == null) {
            if (a.planMode == 0) a.refresh();
            return;
        }
        ArrayList<Schedule.Step> steps = Schedule.fromJson(act.optJSONArray("steps"));
        int idx = currentIndex(act.optLong("start"), steps, System.currentTimeMillis());
        if (lastStepIndex != -2 && idx != lastStepIndex) a.buzz(400);
        a.refresh();
    }

    private static int currentIndex(long start, ArrayList<Schedule.Step> steps, long now) {
        if (now < start) return -1;
        long t = start;
        for (int i = 0; i < steps.size(); i++) {
            long end = t + steps.get(i).minutes * 60000L;
            if (now < end) return i;
            t = end;
        }
        return steps.size();
    }

    // ---------------------------------------------------------------- planner

    private View buildPlan() {
        Recipe r = a.recipe;
        Recipe.Result res = r.compute();
        ArrayList<Schedule.Step> steps = Schedule.build(r, res, a);
        int total = Schedule.total(steps);
        long now = System.currentTimeMillis();
        if (a.readyAt <= 0) a.readyAt = defaultReady(now, total);
        long start = a.planMode == 0 ? now : a.readyAt - total * 60000L;

        LinearLayout col = Ui.vertical(a);
        col.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 24));

        LinearLayout head = Ui.card(a);
        head.addView(Ui.title(a, r.name));
        head.addView(Ui.hint(a, r.summary()));
        head.addView(Ui.segmented(a, new String[]{"Start now", "Ready by…"}, a.planMode, idx -> {
            a.planMode = idx;
            a.refresh();
        }));
        if (a.planMode == 1) {
            Button pick = Ui.button(a, "Ready at " + dayTime.format(new Date(a.readyAt)) + "  ✎", false);
            pick.setOnClickListener(v -> pickReady());
            head.addView(pick, Ui.marginTop(a, 8));
            if (start < now) {
                TextView w = Ui.text(a, "⚠ That is too soon — the earliest finish is " +
                        dayTime.format(new Date(now + total * 60000L)) + ". Try a cold retard or a warmer dough.", 13, Ui.WARN, false);
                w.setPadding(0, Ui.dp(a, 8), 0, 0);
                head.addView(w);
            }
        }
        TextView span = Ui.text(a, "Start " + dayTime.format(new Date(start)) + "  →  ready " +
                dayTime.format(new Date(start + total * 60000L)), 15, Ui.INK, true);
        span.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 4));
        head.addView(span);
        TimelineView tl = new TimelineView(a);
        tl.set(steps, start, -1);
        head.addView(tl, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        Button go = Ui.button(a, a.planMode == 0 ? "Start this bake now" : "Lock in this schedule", true);
        go.setOnClickListener(v -> begin(steps, a.planMode == 0 ? System.currentTimeMillis() : a.readyAt - total * 60000L));
        head.addView(go, Ui.marginTop(a, 10));
        col.addView(head);

        col.addView(a.sectionLabel("Steps"));
        long t = start;
        for (Schedule.Step s : steps) {
            col.addView(stepCard(s, t, 0));
            t += s.minutes * 60000L;
        }
        TextView note = Ui.hint(a, "Times are estimates from the dough and room temperatures. Watch the dough, not the clock.");
        note.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0);
        col.addView(note);
        return a.scroll(col);
    }

    private static long defaultReady(long now, int totalMin) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now + totalMin * 60000L);
        // Round up to the next nice hour between 8:00 and 20:00.
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.HOUR_OF_DAY, 1);
        int h = c.get(Calendar.HOUR_OF_DAY);
        if (h < 8) c.set(Calendar.HOUR_OF_DAY, 8);
        else if (h > 20) {
            c.add(Calendar.DAY_OF_MONTH, 1);
            c.set(Calendar.HOUR_OF_DAY, 8);
        }
        return c.getTimeInMillis();
    }

    private void pickReady() {
        final Calendar c = Calendar.getInstance();
        c.setTimeInMillis(a.readyAt);
        new DatePickerDialog(a, (view, y, m, d) -> {
            c.set(Calendar.YEAR, y);
            c.set(Calendar.MONTH, m);
            c.set(Calendar.DAY_OF_MONTH, d);
            new TimePickerDialog(a, (tv, hh, mm) -> {
                c.set(Calendar.HOUR_OF_DAY, hh);
                c.set(Calendar.MINUTE, mm);
                c.set(Calendar.SECOND, 0);
                c.set(Calendar.MILLISECOND, 0);
                a.readyAt = c.getTimeInMillis();
                a.refresh();
            }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void begin(ArrayList<Schedule.Step> steps, long start) {
        Recipe r = a.recipe;
        JSONObject o = new JSONObject();
        try {
            o.put("start", start);
            o.put("name", r.name);
            o.put("hyd", r.compute().trueHyd);
            o.put("ddt", r.ddt);
            o.put("weight", r.pieces * r.pieceWeight);
            o.put("steps", Schedule.toJson(steps));
        } catch (Exception ignored) {}
        a.store.saveActive(o);
        a.buzz(60);
        a.refresh();
    }

    // ---------------------------------------------------------------- live

    private View buildLive(JSONObject act) {
        ArrayList<Schedule.Step> steps = Schedule.fromJson(act.optJSONArray("steps"));
        long start = act.optLong("start", System.currentTimeMillis());
        long now = System.currentTimeMillis();
        int idx = currentIndex(start, steps, now);
        lastStepIndex = idx;
        int total = Schedule.total(steps);

        LinearLayout col = Ui.vertical(a);
        col.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 24));

        LinearLayout head = Ui.card(a);
        head.setBackground(Ui.round(0xFFFFF8EF, Ui.dp(a, 14)));
        TextView nm = Ui.text(a, act.optString("name", "Bake") + " · in progress", 13, Ui.SUB, true);
        head.addView(nm);

        long stepStart = start;
        for (int i = 0; i < Math.min(Math.max(idx, 0), steps.size()); i++) stepStart += steps.get(i).minutes * 60000L;

        if (idx < 0) {
            head.addView(Ui.text(a, "Starts in " + Ui.duration(minutesUntil(now, start)), 26, Ui.INK, true));
            head.addView(Ui.hint(a, "First step: " + (steps.isEmpty() ? "–" : steps.get(0).name) + " at " + dayTime.format(new Date(start))));
        } else if (idx >= steps.size()) {
            head.addView(Ui.text(a, "All done — enjoy!", 26, Ui.GOOD, true));
            head.addView(Ui.hint(a, "Finished " + dayTime.format(new Date(start + total * 60000L)) + ". Log how it turned out to spot patterns over time."));
        } else {
            Schedule.Step s = steps.get(idx);
            long end = stepStart + s.minutes * 60000L;
            TextView label = Ui.text(a, "Step " + (idx + 1) + " of " + steps.size(), 12, Ui.SUB, false);
            head.addView(label);
            TextView sn = Ui.text(a, s.name, 26, s.color, true);
            head.addView(sn);
            head.addView(Ui.text(a, Ui.duration(minutesUntil(now, end)) + " left · until " + timeOnly.format(new Date(end)), 18, Ui.INK, true));
            TextView d = Ui.text(a, s.detail, 14, Ui.INK, false);
            d.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 2));
            head.addView(d);
            int elapsedMin = (int) ((now - stepStart) / 60000L);
            for (Schedule.Mark m : s.marks) {
                long mt = stepStart + m.at * 60000L;
                boolean past = m.at <= elapsedMin;
                TextView mk = Ui.text(a, (past ? "✓ " : "○ ") + timeOnly.format(new Date(mt)) + "  " + m.text, 14,
                        past ? Ui.SUB : Ui.ACCENT_DARK, !past);
                mk.setPadding(0, Ui.dp(a, 2), 0, 0);
                head.addView(mk);
            }
        }
        TimelineView tl = new TimelineView(a);
        tl.set(steps, start, now);
        head.addView(tl, Ui.marginTop(a, 6));

        LinearLayout b1 = Ui.row(a);
        Button done = Ui.button(a, idx < 0 ? "Start now" : "Step done ▶", true);
        done.setEnabled(idx < steps.size());
        done.setOnClickListener(v -> stepDone(act, steps, start));
        b1.addView(done, Ui.weight(2f));
        Button plus = Ui.button(a, "+15m", false);
        plus.setOnClickListener(v -> adjust(act, steps, start, 15));
        LinearLayout.LayoutParams plp = Ui.weight(1f);
        plp.leftMargin = Ui.dp(a, 6);
        b1.addView(plus, plp);
        Button minus = Ui.button(a, "−15m", false);
        minus.setOnClickListener(v -> adjust(act, steps, start, -15));
        LinearLayout.LayoutParams mlp = Ui.weight(1f);
        mlp.leftMargin = Ui.dp(a, 6);
        b1.addView(minus, mlp);
        head.addView(b1, Ui.marginTop(a, 10));
        if (idx < 0 || idx >= steps.size()) { plus.setEnabled(false); minus.setEnabled(false); }

        LinearLayout b2 = Ui.row(a);
        Button fin = Ui.button(a, "Finish & log", false);
        fin.setOnClickListener(v -> finish(act, steps));
        b2.addView(fin, Ui.weight(1f));
        Button cancel = Ui.button(a, "Cancel bake", false);
        cancel.setTextColor(Ui.WARN);
        cancel.setOnClickListener(v -> new AlertDialog.Builder(a).setTitle("Cancel this bake?")
                .setMessage("The schedule will be cleared. Nothing is logged.")
                .setPositiveButton("Cancel bake", (dd, w) -> { a.store.saveActive(null); a.refresh(); })
                .setNegativeButton("Keep going", null).show());
        LinearLayout.LayoutParams clp = Ui.weight(1f);
        clp.leftMargin = Ui.dp(a, 6);
        b2.addView(cancel, clp);
        head.addView(b2, Ui.marginTop(a, 8));
        col.addView(head);

        col.addView(a.sectionLabel("All steps"));
        long t = start;
        for (int i = 0; i < steps.size(); i++) {
            int state = i < idx ? 1 : (i == idx ? 2 : 0);
            col.addView(stepCard(steps.get(i), t, state));
            t += steps.get(i).minutes * 60000L;
        }
        return a.scroll(col);
    }

    private static int minutesUntil(long now, long then) {
        return (int) Math.max(0, Math.ceil((then - now) / 60000.0));
    }

    private void save(JSONObject act, ArrayList<Schedule.Step> steps, long start) {
        try {
            act.put("start", start);
            act.put("steps", Schedule.toJson(steps));
        } catch (Exception ignored) {}
        a.store.saveActive(act);
    }

    private void stepDone(JSONObject act, ArrayList<Schedule.Step> steps, long start) {
        long now = System.currentTimeMillis();
        int idx = currentIndex(start, steps, now);
        if (idx < 0) {
            save(act, steps, now);
        } else if (idx < steps.size()) {
            long stepStart = start;
            for (int i = 0; i < idx; i++) stepStart += steps.get(i).minutes * 60000L;
            int elapsed = (int) Math.max(1, Math.ceil((now - stepStart) / 60000.0));
            Schedule.Step s = steps.get(idx);
            s.minutes = Math.max(1, Math.min(s.minutes, elapsed));
            // Make sure "now" lands in the next step, not at the very end of this one.
            long newEnd = stepStart + s.minutes * 60000L;
            if (newEnd > now) {
                long shift = newEnd - now;
                save(act, steps, start - shift);
            } else {
                save(act, steps, start);
            }
        }
        a.buzz(50);
        a.refresh();
    }

    private void adjust(JSONObject act, ArrayList<Schedule.Step> steps, long start, int delta) {
        long now = System.currentTimeMillis();
        int idx = currentIndex(start, steps, now);
        if (idx < 0 || idx >= steps.size()) return;
        long stepStart = start;
        for (int i = 0; i < idx; i++) stepStart += steps.get(i).minutes * 60000L;
        int elapsed = (int) ((now - stepStart) / 60000L);
        Schedule.Step s = steps.get(idx);
        s.minutes = Math.max(elapsed + 1, s.minutes + delta);
        save(act, steps, start);
        a.refresh();
    }

    private void finish(JSONObject act, ArrayList<Schedule.Step> steps) {
        double bulkH = 0;
        for (Schedule.Step s : steps) if (s.name.startsWith("Bulk")) bulkH = s.minutes / 60.0;
        JSONObject e = new JSONObject();
        try {
            e.put("t", System.currentTimeMillis());
            e.put("name", act.optString("name", "Bake"));
            e.put("hyd", Math.round(act.optDouble("hyd", 70) * 10) / 10.0);
            e.put("temp", act.optDouble("ddt", 24));
            e.put("bulk", Math.round(bulkH * 10) / 10.0);
            e.put("rating", 4);
            e.put("notes", "");
        } catch (Exception ignored) {}
        LogScreen.editDialog(a, e, -1, () -> {
            a.store.saveActive(null);
            a.showTab(MainActivity.TAB_LOG);
        });
    }

    // ---------------------------------------------------------------- shared

    /** state: 0 upcoming, 1 done, 2 current. */
    private View stepCard(Schedule.Step s, long start, int state) {
        LinearLayout card = Ui.card(a);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(0, 0, Ui.dp(a, 14), 0);
        if (state == 2) card.setBackground(Ui.outline(Ui.CARD, s.color, Ui.dp(a, 14), Ui.dp(a, 2)));
        View stripe = new View(a);
        stripe.setBackground(Ui.round(state == 1 ? Ui.LINE : s.color, Ui.dp(a, 4)));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Ui.dp(a, 6), Ui.MATCH);
        slp.setMargins(Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10));
        card.addView(stripe, slp);

        LinearLayout body = Ui.vertical(a);
        body.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 10));
        LinearLayout top = Ui.row(a);
        TextView time = Ui.text(a, dayTime.format(new Date(start)), 13, Ui.SUB, true);
        top.addView(time, Ui.weight(1f));
        TextView dur = Ui.text(a, Ui.duration(s.minutes), 13, Ui.SUB, false);
        dur.setGravity(Gravity.END);
        top.addView(dur);
        body.addView(top);
        String prefix = state == 1 ? "✓ " : (state == 2 ? "▶ " : "");
        body.addView(Ui.text(a, prefix + s.name, 17, state == 1 ? Ui.SUB : Ui.INK, true));
        if (state != 1) {
            TextView d = Ui.text(a, s.detail, 13, Ui.INK, false);
            d.setPadding(0, Ui.dp(a, 2), 0, 0);
            body.addView(d);
            for (Schedule.Mark m : s.marks) {
                TextView mk = Ui.text(a, "• " + timeOnly.format(new Date(start + m.at * 60000L)) + "  " + m.text, 13, Ui.ACCENT_DARK, false);
                body.addView(mk);
            }
        }
        card.addView(body, Ui.weight(1f));
        return card;
    }
}
