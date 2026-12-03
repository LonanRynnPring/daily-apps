package com.dailyapps.pacelab;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** Race predictions (Daniels VDOT and Riegel), heat adjustment and training paces. */
final class PredictPage {
    private final MainActivity a;
    private EditText distEdit, timeEdit;
    private TextView vdotBig, vdotLevel, kLabel, tempLabel;
    private LinearLayout preds, training;
    private Button bestBtn;
    private int kProg;   // Riegel exponent = 1.00 + kProg/100
    private int temp;    // degrees C
    private boolean updating;
    private String shareText = "";

    PredictPage(MainActivity a) {
        this.a = a;
    }

    View build() {
        LinearLayout page = new LinearLayout(a);
        page.setOrientation(LinearLayout.VERTICAL);

        LinearLayout c1 = Ui.card(a);
        c1.addView(Ui.heading(a, "A recent race or hard effort"));
        LinearLayout chipsInner = Ui.row(a);
        for (int ri : Pace.CHIP_RACES) {
            final int race = ri;
            Button ch = Ui.chip(a, Pace.RACE_NAMES[ri]);
            ch.setOnClickListener(v -> {
                updating = true;
                distEdit.setText(Pace.num(Pace.RACE_M[race] / a.unitM(), 3));
                updating = false;
                recompute();
            });
            chipsInner.addView(ch, Ui.margins(a, 0, 0, 6, 0));
        }
        c1.addView(Ui.chipScroller(a, chipsInner), Ui.gapBelow(a, 10));
        distEdit = Ui.edit(a, "5", true);
        timeEdit = Ui.edit(a, "25:00", false);
        LinearLayout inRow = Ui.row(a);
        LinearLayout.LayoutParams l1 = Ui.weight(1);
        l1.rightMargin = Ui.dp(a, 6);
        LinearLayout.LayoutParams l2 = Ui.weight(1);
        l2.leftMargin = Ui.dp(a, 6);
        inRow.addView(Ui.field(a, "Distance", distEdit), l1);
        inRow.addView(Ui.field(a, "Time", timeEdit), l2);
        c1.addView(inRow, Ui.gapBelow(a, 10));
        bestBtn = Ui.button(a, "Use my best run from the log", false);
        bestBtn.setOnClickListener(v -> useBest());
        c1.addView(bestBtn, Ui.matchWrap());
        page.addView(c1, Ui.gapBelow(a, 12));

        LinearLayout c2 = Ui.card(a);
        LinearLayout vr = Ui.row(a);
        LinearLayout vcol = new LinearLayout(a);
        vcol.setOrientation(LinearLayout.VERTICAL);
        vcol.addView(Ui.text(a, "Your VDOT", 13, Ui.DIM));
        vdotBig = Ui.bold(a, "--", 44, Ui.ORANGE);
        vcol.addView(vdotBig);
        vdotLevel = Ui.text(a, "", 13, Ui.TEXT);
        vcol.addView(vdotLevel);
        vr.addView(vcol, Ui.weight(1));
        Button share = Ui.chip(a, "Share");
        share.setOnClickListener(v -> {
            if (shareText.isEmpty()) a.toast("Nothing to share yet");
            else a.share("Race predictions", shareText);
        });
        vr.addView(share);
        c2.addView(vr, Ui.gapBelow(a, 10));

        kLabel = Ui.text(a, "", 13, Ui.DIM);
        c2.addView(kLabel);
        SeekBar kb = new SeekBar(a);
        kb.setMax(14);
        c2.addView(kb, Ui.gapBelow(a, 6));
        tempLabel = Ui.text(a, "", 13, Ui.DIM);
        c2.addView(tempLabel);
        SeekBar tb = new SeekBar(a);
        tb.setMax(40);
        c2.addView(tb, Ui.gapBelow(a, 10));

        LinearLayout hdr = Ui.row(a);
        hdr.addView(cell("Race", Ui.DIM, 1.2f, false));
        hdr.addView(cell("VDOT", Ui.DIM, 1.2f, false));
        hdr.addView(cell("Riegel", Ui.DIM, 1.2f, false));
        hdr.addView(cell("Pace", Ui.DIM, 1.1f, false));
        c2.addView(hdr, Ui.matchWrap());
        c2.addView(Ui.divider(a));
        preds = new LinearLayout(a);
        preds.setOrientation(LinearLayout.VERTICAL);
        c2.addView(preds, Ui.matchWrap());
        page.addView(c2, Ui.gapBelow(a, 12));

        LinearLayout c3 = Ui.card(a);
        c3.addView(Ui.heading(a, "Training paces"));
        training = new LinearLayout(a);
        training.setOrientation(LinearLayout.VERTICAL);
        c3.addView(training, Ui.matchWrap());
        page.addView(c3, Ui.matchWrap());

        kProg = a.prefs.getInt("p_k", 6);
        temp = a.prefs.getInt("p_temp", 12);
        kb.setProgress(kProg - 1);
        tb.setProgress(temp + 5);
        kb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                kProg = p + 1;
                a.prefs.edit().putInt("p_k", kProg).apply();
                recompute();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        tb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                temp = p - 5;
                a.prefs.edit().putInt("p_temp", temp).apply();
                recompute();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });

        TextWatcher w = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {}
            public void afterTextChanged(Editable s) {
                if (!updating) recompute();
            }
        };
        distEdit.addTextChangedListener(w);
        timeEdit.addTextChangedListener(w);

        double dM = a.prefs.getFloat("p_dist", 5000f);
        double tS = a.prefs.getFloat("p_time", 1500f);
        load(dM, tS);
        return page;
    }

    void load(double distM, double timeS) {
        updating = true;
        distEdit.setText(Pace.num(distM / a.unitM(), 3));
        timeEdit.setText(Pace.time(timeS));
        updating = false;
        recompute();
    }

    void onShown() {
        bestBtn.setVisibility(a.log.bestVdotRun() != null ? View.VISIBLE : View.GONE);
    }

    private void useBest() {
        LogPage.Run r = a.log.bestVdotRun();
        if (r == null) {
            a.toast("Log some runs of 1.5 km or more first");
            return;
        }
        load(r.meters, r.seconds);
        a.toast("Using " + a.dist(r.meters) + " in " + Pace.time(r.seconds));
    }

    /** Rough slowdown fraction for running a race of this duration in the heat. */
    private double heatFactor(double sec) {
        if (temp <= 12) return 0;
        double scale = Math.max(0.25, Math.min(1.2, sec / 7200.0));
        return 0.0035 * (temp - 12) * scale;
    }

    private void recompute() {
        double k = 1.0 + kProg / 100.0;
        kLabel.setText("Riegel fatigue exponent " + Pace.num(k, 2)
                + (kProg == 6 ? " (classic)" : kProg < 6 ? " (endurance-strong)" : " (speed-strong)"));
        tempLabel.setText("Race-day temperature " + temp + "°C"
                + (temp > 12 ? " · times adjusted for heat" : " · no heat penalty"));
        preds.removeAllViews();
        training.removeAllViews();

        double d = Pace.parseNum(distEdit.getText().toString());
        double t = Pace.parseTime(timeEdit.getText().toString());
        double dM = d * a.unitM();
        if (!(d > 0 && t > 0) || dM < 1000 || t < 150) {
            vdotBig.setText("--");
            vdotLevel.setText("Enter a race of at least 1 km");
            shareText = "";
            return;
        }
        double v = Pace.vdot(dM, t);
        if (!(v > 15 && v < 90)) {
            vdotBig.setText("--");
            vdotLevel.setText("That time looks out of range");
            shareText = "";
            return;
        }
        a.prefs.edit().putFloat("p_dist", (float) dM).putFloat("p_time", (float) t).apply();
        vdotBig.setText(Pace.num(v, 1));
        vdotLevel.setText(Pace.level(v) + " · from " + a.dist(dM) + " in " + Pace.time(t));

        StringBuilder sb = new StringBuilder();
        sb.append("Predictions from ").append(a.dist(dM)).append(" in ").append(Pace.time(t))
                .append(" (VDOT ").append(Pace.num(v, 1)).append(")");
        if (temp > 12) sb.append(", ").append(temp).append("°C");
        sb.append("\n");

        for (int i = 0; i < Pace.RACE_M.length; i++) {
            double rm = Pace.RACE_M[i];
            double tv = Pace.timeFor(v, rm);
            double tr = Pace.riegel(t, dM, rm, k);
            tv *= 1 + heatFactor(tv);
            tr *= 1 + heatFactor(tr);
            boolean same = Math.abs(rm - dM) / rm < 0.01;
            int col = same ? Ui.ACCENT : Ui.TEXT;
            LinearLayout r = Ui.row(a);
            r.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 4));
            if (i % 2 == 1) r.setBackgroundColor(0x10FFFFFF);
            r.addView(cell(Pace.RACE_NAMES[i], col, 1.2f, same));
            r.addView(cell(Pace.time(tv), Ui.TEXT, 1.2f, true));
            r.addView(cell(Pace.time(tr), Ui.DIM, 1.2f, false));
            r.addView(cell(Pace.time(tv / rm * a.unitM()), Ui.ACCENT, 1.1f, false));
            preds.addView(r, Ui.matchWrap());
            sb.append(Pace.RACE_NAMES[i]).append(": ").append(Pace.time(tv))
                    .append(" (").append(Pace.time(tv / rm * a.unitM())).append(a.perUnit()).append(")\n");
        }

        // training paces (Daniels-style intensities)
        double easyFast = Pace.paceAtFraction(v, 0.74);
        double easySlow = Pace.paceAtFraction(v, 0.62);
        double marathon = Pace.timeFor(v, 42195) / 42195;
        double threshold = Pace.paceAtFraction(v, 0.88);
        double interval = Pace.paceAtFraction(v, 0.975);
        double rep = Pace.timeFor(v, Pace.MILE) / Pace.MILE;
        addZone("Easy / long", Pace.time(easyFast * a.unitM()) + "–" + Pace.time(easySlow * a.unitM())
                + " " + a.perUnit(), "Conversational. Most of your weekly running.", Ui.BLUE);
        addZone("Marathon", a.pace(marathon), "Steady, controlled. Long-run segments.", Ui.ACCENT);
        addZone("Threshold", a.pace(threshold) + " · " + Pace.time(threshold * 400) + "/400m",
                "Comfortably hard, ~1 hour race effort. 20 min tempos or cruise intervals.", 0xFFFFD54F);
        addZone("Interval", a.pace(interval) + " · " + Pace.time(interval * 400) + "/400m",
                "Hard, 3–5 min reps with equal jog recovery. Builds VO2max.", Ui.ORANGE);
        addZone("Repetition", Pace.time(rep * 200, true) + "/200m · " + Pace.time(rep * 400) + "/400m",
                "Fast and relaxed, short reps with full recovery. Speed and economy.", Ui.RED);
        sb.append("Easy ").append(Pace.time(easyFast * a.unitM())).append("-")
                .append(Pace.time(easySlow * a.unitM())).append(a.perUnit())
                .append(", Threshold ").append(Pace.time(threshold * a.unitM())).append(a.perUnit())
                .append(", Interval ").append(Pace.time(interval * 400)).append("/400m");
        shareText = sb.toString();
    }

    private void addZone(String name, String pace, String desc, int color) {
        LinearLayout z = new LinearLayout(a);
        z.setOrientation(LinearLayout.HORIZONTAL);
        z.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
        View stripe = new View(a);
        stripe.setBackground(Ui.round(color, Ui.dp(a, 3)));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Ui.dp(a, 5),
                LinearLayout.LayoutParams.MATCH_PARENT);
        sl.rightMargin = Ui.dp(a, 10);
        z.addView(stripe, sl);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top = Ui.row(a);
        top.addView(Ui.bold(a, name, 15, color), Ui.weight(1));
        top.addView(Ui.bold(a, pace, 15, Ui.TEXT));
        col.addView(top, Ui.matchWrap());
        col.addView(Ui.text(a, desc, 12, Ui.DIM));
        z.addView(col, Ui.weight(1));
        training.addView(z, Ui.matchWrap());
    }

    private TextView cell(String s, int color, float w, boolean bold) {
        TextView t = bold ? Ui.bold(a, s, 14, color) : Ui.text(a, s, 14, color);
        t.setLayoutParams(Ui.weight(w));
        return t;
    }

    void onUnitChanged() {
        double dM = a.prefs.getFloat("p_dist", 5000f);
        double t = Pace.parseTime(timeEdit.getText().toString());
        if (t > 0) load(dM, t);
        else recompute();
    }
}
