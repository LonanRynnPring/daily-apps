package com.dailyapps.pacelab;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;

/** Race split planner with even, negative or positive pacing and a pace band. */
final class SplitsPage {
    private final MainActivity a;
    private EditText distEdit, timeEdit;
    private final Button[] intBtns = new Button[5];
    private int interval; // 0 per unit, 1 per 400 m, 2 per 1 km, 3 per mile, 4 per 5 km
    private int strat;     // -20..20 = -10%..+10% in 0.5% steps (positive = negative split)
    private TextView stratLabel, summary;
    private PaceBandView band;
    private LinearLayout table;
    private boolean updating;
    private String shareText = "";

    private static final String[] INT_NAMES = {"Per unit", "400 m", "1 km", "1 mile", "5 km"};

    SplitsPage(MainActivity a) {
        this.a = a;
    }

    View build() {
        LinearLayout page = new LinearLayout(a);
        page.setOrientation(LinearLayout.VERTICAL);

        LinearLayout c1 = Ui.card(a);
        c1.addView(Ui.heading(a, "Race plan"));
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

        distEdit = Ui.edit(a, "42.195", true);
        timeEdit = Ui.edit(a, "3:30:00", false);
        LinearLayout inRow = Ui.row(a);
        LinearLayout.LayoutParams l1 = Ui.weight(1);
        l1.rightMargin = Ui.dp(a, 6);
        LinearLayout.LayoutParams l2 = Ui.weight(1);
        l2.leftMargin = Ui.dp(a, 6);
        inRow.addView(Ui.field(a, "Distance", distEdit), l1);
        inRow.addView(Ui.field(a, "Goal time", timeEdit), l2);
        c1.addView(inRow, Ui.gapBelow(a, 12));

        c1.addView(Ui.text(a, "Split every", 12, Ui.DIM));
        LinearLayout intInner = Ui.row(a);
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            Button b = Ui.chip(a, INT_NAMES[i]);
            b.setOnClickListener(v -> setInterval(idx));
            intBtns[i] = b;
            intInner.addView(b, Ui.margins(a, 0, 4, 6, 0));
        }
        c1.addView(Ui.chipScroller(a, intInner), Ui.gapBelow(a, 12));

        stratLabel = Ui.bold(a, "", 14, Ui.TEXT);
        c1.addView(stratLabel);
        SeekBar sb = new SeekBar(a);
        sb.setMax(40);
        c1.addView(sb, Ui.matchWrap());
        LinearLayout ends = Ui.row(a);
        TextView le = Ui.text(a, "← start fast", 11, Ui.DIM);
        TextView re = Ui.text(a, "finish fast →", 11, Ui.DIM);
        re.setGravity(Gravity.END);
        ends.addView(le, Ui.weight(1));
        ends.addView(re, Ui.weight(1));
        c1.addView(ends, Ui.matchWrap());
        page.addView(c1, Ui.gapBelow(a, 12));

        LinearLayout c2 = Ui.card(a);
        c2.addView(Ui.heading(a, "Pace band"));
        summary = Ui.text(a, "", 14, Ui.TEXT);
        c2.addView(summary, Ui.gapBelow(a, 8));
        band = new PaceBandView(a);
        c2.addView(band, Ui.matchWrap());
        page.addView(c2, Ui.gapBelow(a, 12));

        LinearLayout c3 = Ui.card(a);
        LinearLayout hr = Ui.row(a);
        TextView th = Ui.heading(a, "Splits");
        hr.addView(th, Ui.weight(1));
        Button share = Ui.chip(a, "Share band");
        share.setOnClickListener(v -> {
            if (shareText.isEmpty()) a.toast("Nothing to share yet");
            else a.share("Pace band", shareText);
        });
        hr.addView(share);
        c3.addView(hr, Ui.matchWrap());
        table = new LinearLayout(a);
        table.setOrientation(LinearLayout.VERTICAL);
        c3.addView(table, Ui.matchWrap());
        page.addView(c3, Ui.matchWrap());

        TextWatcher w = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {}
            public void afterTextChanged(Editable s) {
                if (!updating) recompute();
            }
        };
        distEdit.addTextChangedListener(w);
        timeEdit.addTextChangedListener(w);

        double dM = a.prefs.getFloat("s_dist", 21097.5f);
        double tS = a.prefs.getFloat("s_time", 6300f);
        interval = a.prefs.getInt("s_int", 0);
        strat = a.prefs.getInt("s_strat", 0);
        sb.setProgress(strat + 20);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                strat = p - 20;
                a.prefs.edit().putInt("s_strat", strat).apply();
                recompute();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        updating = true;
        distEdit.setText(Pace.num(dM / a.unitM(), 3));
        timeEdit.setText(Pace.time(tS));
        updating = false;
        setInterval(interval);
        return page;
    }

    void load(double distM, double timeS) {
        updating = true;
        distEdit.setText(Pace.num(distM / a.unitM(), 3));
        timeEdit.setText(Pace.time(timeS));
        updating = false;
        recompute();
    }

    private void setInterval(int i) {
        interval = i;
        for (int k = 0; k < 5; k++) Ui.setSelected(a, intBtns[k], k == i);
        a.prefs.edit().putInt("s_int", i).apply();
        recompute();
    }

    private double intervalMeters() {
        switch (interval) {
            case 1: return 400;
            case 2: return 1000;
            case 3: return Pace.MILE;
            case 4: return 5000;
            default: return a.unitM();
        }
    }

    private String intervalShort() {
        switch (interval) {
            case 1: return "400m";
            case 2: return "km";
            case 3: return "mi";
            case 4: return "5k";
            default: return a.unit();
        }
    }

    private void recompute() {
        double strategy = strat * 0.5 / 100.0;
        if (strat == 0) stratLabel.setText("Even pace");
        else if (strat > 0) stratLabel.setText("Negative split: 2nd half "
                + Pace.num(strat * 0.5, 1) + "% faster");
        else stratLabel.setText("Positive split: 2nd half "
                + Pace.num(-strat * 0.5, 1) + "% slower");

        table.removeAllViews();
        double d = Pace.parseNum(distEdit.getText().toString());
        double t = Pace.parseTime(timeEdit.getText().toString());
        if (!(d > 0 && t > 0)) {
            summary.setText("Enter a distance and goal time.");
            band.setData(new double[0], new double[0], 1, "", "", "");
            shareText = "";
            return;
        }
        double D = d * a.unitM();
        a.prefs.edit().putFloat("s_dist", (float) D).putFloat("s_time", (float) t).apply();
        double step = intervalMeters();
        if (D / step > 200) step = D / 200; // keep the table sane
        ArrayList<Double> marks = new ArrayList<>();
        for (double m = step; m < D - 0.5; m += step) marks.add(m);
        marks.add(D);

        double avgP = t / D;
        double p1 = 2 * avgP / (2 - strategy);
        double p2 = p1 * (1 - strategy);
        double b = (p2 - p1) / (D / 2);

        int n = marks.size();
        double[] paces = new double[n];
        double[] lens = new double[n];
        double prev = 0, elapsed = 0;
        double fastest = Double.MAX_VALUE, slowest = 0;
        StringBuilder sb = new StringBuilder();
        int ri = Pace.raceIndex(D);
        String raceName = ri >= 0 ? Pace.RACE_NAMES[ri] : a.dist(D);
        sb.append("Pace band: ").append(raceName).append(" in ").append(Pace.time(t))
                .append(" (").append(stratLabel.getText()).append(")\n");

        // header
        LinearLayout hdr = Ui.row(a);
        hdr.addView(cell("#", Ui.DIM, 0.6f, false));
        hdr.addView(cell("At", Ui.DIM, 1.3f, false));
        hdr.addView(cell("Split", Ui.DIM, 1.2f, false));
        hdr.addView(cell("Pace", Ui.DIM, 1.2f, false));
        hdr.addView(cell("Clock", Ui.DIM, 1.4f, false));
        table.addView(hdr, Ui.matchWrap());
        table.addView(Ui.divider(a));

        for (int i = 0; i < n; i++) {
            double x0 = prev, x1 = marks.get(i);
            double h = D / 2;
            double seg = avgP * (x1 - x0) + b / 2 * ((x1 - h) * (x1 - h) - (x0 - h) * (x0 - h));
            elapsed += seg;
            lens[i] = x1 - x0;
            paces[i] = seg / lens[i];
            fastest = Math.min(fastest, paces[i]);
            slowest = Math.max(slowest, paces[i]);
            boolean shortSeg = lens[i] < step - 0.5;
            String at = Pace.num(x1 / a.unitM(), x1 / a.unitM() < 10 ? 2 : 1);
            LinearLayout r = Ui.row(a);
            r.setPadding(0, Ui.dp(a, 3), 0, Ui.dp(a, 3));
            if (i % 2 == 1) r.setBackgroundColor(0x10FFFFFF);
            int pc = paces[i] <= avgP + 1e-9 ? Ui.ACCENT : Ui.ORANGE;
            r.addView(cell(String.valueOf(i + 1), Ui.DIM, 0.6f, false));
            r.addView(cell(at + " " + a.unit(), Ui.TEXT, 1.3f, false));
            r.addView(cell(Pace.time(seg, step < 1000) + (shortSeg ? "*" : ""), Ui.TEXT, 1.2f, true));
            r.addView(cell(Pace.time(paces[i] * a.unitM()), pc, 1.2f, false));
            r.addView(cell(Pace.time(elapsed), Ui.TEXT, 1.4f, true));
            table.addView(r, Ui.matchWrap());
            sb.append(at).append(' ').append(a.unit()).append("  ")
                    .append(Pace.time(elapsed)).append("  (")
                    .append(Pace.time(paces[i] * a.unitM())).append(a.perUnit()).append(")\n");
            prev = x1;
        }
        TextView note = Ui.text(a, "* shorter final split. Paces are " + a.perUnit()
                + ", splits every " + intervalShort() + ".", 11, Ui.DIM);
        note.setPadding(0, Ui.dp(a, 6), 0, 0);
        table.addView(note);

        // exact half times from the linear profile
        double firstHalf = p1 * D / 2;
        double secondHalf = p2 * D / 2;
        summary.setText("Average " + a.pace(avgP) + " · " + a.speed(avgP) + "\n"
                + "1st half " + Pace.time(firstHalf) + " (" + a.pace(p1) + ")\n"
                + "2nd half " + Pace.time(secondHalf) + " (" + a.pace(p2) + ")");
        band.setData(paces, lens, avgP, Pace.time(fastest * a.unitM()),
                Pace.time(slowest * a.unitM()), Pace.time(avgP * a.unitM()));
        sb.append("Halves: ").append(Pace.time(firstHalf)).append(" + ").append(Pace.time(secondHalf));
        shareText = sb.toString();
    }

    private TextView cell(String s, int color, float w, boolean bold) {
        TextView t = bold ? Ui.bold(a, s, 14, color) : Ui.text(a, s, 14, color);
        t.setLayoutParams(Ui.weight(w));
        return t;
    }

    void onUnitChanged() {
        double d = Pace.parseNum(distEdit.getText().toString());
        // the stored value in metres stays exact; refresh the field text
        double dM = a.prefs.getFloat("s_dist", 21097.5f);
        if (d > 0) {
            updating = true;
            distEdit.setText(Pace.num(dM / a.unitM(), 3));
            updating = false;
        }
        recompute();
    }
}
