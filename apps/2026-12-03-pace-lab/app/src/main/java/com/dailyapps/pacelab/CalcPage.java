package com.dailyapps.pacelab;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Distance / time / pace solver with quick race chips and derived figures. */
final class CalcPage {
    private final MainActivity a;
    private EditText distEdit, timeEdit, paceEdit;
    private final Button[] solveBtns = new Button[3];
    private int solve; // 0 = time, 1 = pace, 2 = distance
    private boolean updating;

    private double distM, timeS;

    private TextView bigPace, bigLabel;
    private LinearLayout figures, finishes;

    CalcPage(MainActivity a) {
        this.a = a;
    }

    View build() {
        LinearLayout page = new LinearLayout(a);
        page.setOrientation(LinearLayout.VERTICAL);

        // --- solve for selector ---
        LinearLayout c1 = Ui.card(a);
        c1.addView(Ui.heading(a, "Solve for"));
        LinearLayout sr = Ui.row(a);
        String[] names = {"Time", "Pace", "Distance"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            Button b = Ui.button(a, names[i], false);
            b.setOnClickListener(v -> setSolve(idx));
            solveBtns[i] = b;
            LinearLayout.LayoutParams lp = Ui.weight(1);
            lp.setMargins(i == 0 ? 0 : Ui.dp(a, 4), 0, i == 2 ? 0 : Ui.dp(a, 4), 0);
            sr.addView(b, lp);
        }
        c1.addView(sr, Ui.gapBelow(a, 12));

        distEdit = Ui.edit(a, "10", true);
        timeEdit = Ui.edit(a, "h:mm:ss", false);
        paceEdit = Ui.edit(a, "m:ss", false);

        LinearLayout chipsInner = Ui.row(a);
        for (int ri : Pace.CHIP_RACES) {
            final int race = ri;
            Button ch = Ui.chip(a, Pace.RACE_NAMES[ri]);
            ch.setOnClickListener(v -> pickRace(race));
            chipsInner.addView(ch, Ui.margins(a, 0, 0, 6, 0));
        }
        c1.addView(Ui.chipScroller(a, chipsInner), Ui.gapBelow(a, 10));

        c1.addView(Ui.field(a, "Distance", distEdit), Ui.gapBelow(a, 10));
        c1.addView(Ui.field(a, "Time  (h:mm:ss, m:ss or minutes)", timeEdit), Ui.gapBelow(a, 10));
        c1.addView(Ui.field(a, "Pace  (m:ss per unit)", paceEdit));
        page.addView(c1, Ui.gapBelow(a, 12));

        // --- headline ---
        LinearLayout c2 = Ui.card(a);
        bigLabel = Ui.text(a, "", 13, Ui.DIM);
        bigPace = Ui.bold(a, "--", 40, Ui.ACCENT);
        c2.addView(bigLabel);
        c2.addView(bigPace);
        figures = new LinearLayout(a);
        figures.setOrientation(LinearLayout.VERTICAL);
        c2.addView(figures, Ui.matchWrap());
        page.addView(c2, Ui.gapBelow(a, 12));

        // --- finish times at this pace ---
        LinearLayout c3 = Ui.card(a);
        c3.addView(Ui.heading(a, "Finish times at this pace"));
        finishes = new LinearLayout(a);
        finishes.setOrientation(LinearLayout.VERTICAL);
        c3.addView(finishes, Ui.matchWrap());
        LinearLayout btnRow = Ui.row(a);
        Button toSplits = Ui.button(a, "Make splits", true);
        toSplits.setOnClickListener(v -> {
            if (distM > 0 && timeS > 0) {
                a.splits.load(distM, timeS);
                a.showTabFromPage(1);
            } else {
                a.toast("Enter a distance and time first");
            }
        });
        Button toPredict = Ui.button(a, "Predict from this", false);
        toPredict.setOnClickListener(v -> {
            if (distM > 0 && timeS > 0) {
                a.predict.load(distM, timeS);
                a.showTabFromPage(2);
            } else {
                a.toast("Enter a distance and time first");
            }
        });
        LinearLayout.LayoutParams l1 = Ui.weight(1);
        l1.rightMargin = Ui.dp(a, 4);
        LinearLayout.LayoutParams l2 = Ui.weight(1);
        l2.leftMargin = Ui.dp(a, 4);
        btnRow.addView(toSplits, l1);
        btnRow.addView(toPredict, l2);
        LinearLayout.LayoutParams brl = Ui.matchWrap();
        brl.topMargin = Ui.dp(a, 10);
        c3.addView(btnRow, brl);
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
        paceEdit.addTextChangedListener(w);

        // restore
        distM = a.prefs.getFloat("c_dist", 10000f);
        timeS = a.prefs.getFloat("c_time", 3000f);
        solve = a.prefs.getInt("c_solve", 1);
        fillFromModel(true);
        setSolve(solve);
        return page;
    }

    private void setSolve(int s) {
        solve = s;
        for (int i = 0; i < 3; i++) Ui.setSelected(a, solveBtns[i], i == s);
        EditText[] eds = {timeEdit, paceEdit, distEdit};
        for (int i = 0; i < 3; i++) {
            boolean solved = i == s;
            eds[i].setEnabled(!solved);
            eds[i].setTextColor(solved ? Ui.ACCENT : Ui.TEXT);
            eds[i].setBackground(Ui.round(solved ? 0xFF13302A : Ui.CARD2, Ui.dp(a, 10)));
        }
        a.prefs.edit().putInt("c_solve", s).apply();
        recompute();
    }

    private void pickRace(int race) {
        if (solve == 2) setSolve(0);
        updating = true;
        distEdit.setText(Pace.num(Pace.RACE_M[race] / a.unitM(), 3));
        updating = false;
        recompute();
    }

    /** Writes model values into the text fields. */
    private void fillFromModel(boolean all) {
        updating = true;
        if (distM > 0) distEdit.setText(Pace.num(distM / a.unitM(), 3));
        if (timeS > 0) timeEdit.setText(Pace.time(timeS));
        if (distM > 0 && timeS > 0) paceEdit.setText(Pace.time(timeS / distM * a.unitM()));
        updating = false;
    }

    private void recompute() {
        double d = Pace.parseNum(distEdit.getText().toString());
        double t = Pace.parseTime(timeEdit.getText().toString());
        double p = Pace.parseTime(paceEdit.getText().toString());
        double dM = d > 0 ? d * a.unitM() : -1;
        double pSpm = p > 0 ? p / a.unitM() : -1;
        updating = true;
        if (solve == 0) {
            if (dM > 0 && pSpm > 0) {
                distM = dM;
                timeS = dM * pSpm;
                timeEdit.setText(Pace.time(timeS));
            } else {
                timeEdit.setText("");
                distM = -1;
            }
        } else if (solve == 1) {
            if (dM > 0 && t > 0) {
                distM = dM;
                timeS = t;
                paceEdit.setText(Pace.time(t / dM * a.unitM()));
            } else {
                paceEdit.setText("");
                distM = -1;
            }
        } else {
            if (t > 0 && pSpm > 0) {
                timeS = t;
                distM = t / pSpm;
                distEdit.setText(Pace.num(distM / a.unitM(), 3));
            } else {
                distEdit.setText("");
                distM = -1;
            }
        }
        updating = false;
        if (distM > 0 && timeS > 0) {
            a.prefs.edit().putFloat("c_dist", (float) distM).putFloat("c_time", (float) timeS).apply();
        }
        showResults();
    }

    private void showResults() {
        figures.removeAllViews();
        finishes.removeAllViews();
        if (!(distM > 0 && timeS > 0)) {
            bigLabel.setText("Fill in two of the three fields");
            bigPace.setText("--");
            return;
        }
        double spm = timeS / distM;
        int ri = Pace.raceIndex(distM);
        String what = ri >= 0 ? Pace.RACE_NAMES[ri] : a.dist(distM);
        bigLabel.setText(what + " in " + Pace.time(timeS));
        bigPace.setText(a.pace(spm));

        figures.addView(Ui.kv(a, "Per km", Pace.time(spm * 1000) + " /km", Ui.TEXT));
        figures.addView(Ui.kv(a, "Per mile", Pace.time(spm * Pace.MILE) + " /mi", Ui.TEXT));
        figures.addView(Ui.kv(a, "Speed", Pace.num(3.6 / spm, 2) + " km/h · "
                + Pace.num(3600.0 / (spm * Pace.MILE), 2) + " mph", Ui.TEXT));
        figures.addView(Ui.kv(a, "400 m lap", Pace.time(spm * 400, true), Ui.TEXT));
        figures.addView(Ui.kv(a, "200 m", Pace.time(spm * 200, true), Ui.TEXT));
        figures.addView(Ui.kv(a, "100 m", Pace.time(spm * 100, true), Ui.TEXT));
        double v = Pace.vdot(distM, timeS);
        if (timeS >= 180 && timeS <= 6 * 3600 && v > 10 && v < 90) {
            figures.addView(Ui.kv(a, "VDOT (if a race)", Pace.num(v, 1), Ui.ORANGE));
        }

        for (int i = 0; i < Pace.RACE_M.length; i++) {
            if (Pace.RACE_M[i] < 1000) continue;
            int col = Math.abs(Pace.RACE_M[i] - distM) < 1 ? Ui.ACCENT : Ui.TEXT;
            finishes.addView(Ui.kv(a, Pace.RACE_NAMES[i], Pace.time(spm * Pace.RACE_M[i]), col));
        }
    }

    void onUnitChanged() {
        fillFromModel(true);
        recompute();
    }
}
