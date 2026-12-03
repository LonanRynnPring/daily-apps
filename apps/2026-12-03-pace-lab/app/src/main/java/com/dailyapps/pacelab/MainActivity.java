package com.dailyapps.pacelab;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    SharedPreferences prefs;
    boolean miles;

    CalcPage calc;
    SplitsPage splits;
    PredictPage predict;
    LogPage log;

    private final String[] tabNames = {"Pace", "Splits", "Predict", "Log"};
    private final Button[] tabs = new Button[4];
    private final ScrollView[] scrollers = new ScrollView[4];
    private Button kmBtn, miBtn;
    private int current;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.CARD);
        prefs = getSharedPreferences("pacelab", MODE_PRIVATE);
        miles = prefs.getBoolean("miles", false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        // header
        LinearLayout header = Ui.row(this);
        int p = Ui.dp(this, 14);
        header.setPadding(p, Ui.dp(this, 10), p, Ui.dp(this, 6));
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = Ui.bold(this, "Pace Lab", 24, Ui.TEXT);
        TextView sub = Ui.text(this, "pace · splits · predictions · log", 12, Ui.DIM);
        titles.addView(title);
        titles.addView(sub);
        header.addView(titles, Ui.weight(1));
        kmBtn = Ui.chip(this, "km");
        miBtn = Ui.chip(this, "mi");
        kmBtn.setOnClickListener(v -> setMiles(false));
        miBtn.setOnClickListener(v -> setMiles(true));
        header.addView(kmBtn, Ui.margins(this, 0, 0, 6, 0));
        header.addView(miBtn);
        root.addView(header, Ui.matchWrap());

        calc = new CalcPage(this);
        splits = new SplitsPage(this);
        predict = new PredictPage(this);
        log = new LogPage(this);
        View[] pages = {calc.build(), splits.build(), predict.build(), log.build()};

        FrameLayout content = new FrameLayout(this);
        for (int i = 0; i < 4; i++) {
            ScrollView sv = new ScrollView(this);
            sv.setFillViewport(true);
            sv.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 16));
            sv.setClipToPadding(false);
            sv.addView(pages[i]);
            scrollers[i] = sv;
            content.addView(sv, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }
        root.addView(content, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout bar = Ui.row(this);
        bar.setBackgroundColor(Ui.CARD);
        bar.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        bar.setGravity(Gravity.CENTER);
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            Button b = Ui.button(this, tabNames[i], false);
            b.setOnClickListener(v -> showTab(idx));
            tabs[i] = b;
            LinearLayout.LayoutParams lp = Ui.weight(1);
            lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            bar.addView(b, lp);
        }
        root.addView(bar, Ui.matchWrap());

        setContentView(root);
        updateUnitButtons();
        showTab(prefs.getInt("tab", 0));
    }

    private void showTab(int idx) {
        if (idx < 0 || idx > 3) idx = 0;
        current = idx;
        for (int i = 0; i < 4; i++) {
            scrollers[i].setVisibility(i == idx ? View.VISIBLE : View.GONE);
            Ui.setSelected(this, tabs[i], i == idx);
        }
        hideKeyboard();
        prefs.edit().putInt("tab", idx).apply();
        if (idx == 2) predict.onShown();
        if (idx == 3) log.onShown();
    }

    void showTabFromPage(int idx) {
        showTab(idx);
    }

    private void setMiles(boolean m) {
        if (m == miles) return;
        miles = m;
        prefs.edit().putBoolean("miles", m).apply();
        updateUnitButtons();
        calc.onUnitChanged();
        splits.onUnitChanged();
        predict.onUnitChanged();
        log.onUnitChanged();
    }

    private void updateUnitButtons() {
        Ui.setSelected(this, kmBtn, !miles);
        Ui.setSelected(this, miBtn, miles);
    }

    double unitM() {
        return miles ? Pace.MILE : 1000.0;
    }

    String unit() {
        return miles ? "mi" : "km";
    }

    String perUnit() {
        return miles ? "/mi" : "/km";
    }

    /** Distance in the current unit, e.g. "10.5 km". */
    String dist(double meters) {
        return Pace.num(meters / unitM(), 2) + " " + unit();
    }

    /** Pace text from seconds per metre, e.g. "4:52 /km". */
    String pace(double secPerM) {
        return Pace.time(secPerM * unitM()) + " " + perUnit();
    }

    String speed(double secPerM) {
        if (!(secPerM > 0)) return "--";
        double unitsPerHour = 3600.0 / (secPerM * unitM());
        return Pace.num(unitsPerHour, 1) + (miles ? " mph" : " km/h");
    }

    void share(String subject, String text) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, subject);
        i.putExtra(Intent.EXTRA_TEXT, text);
        try {
            startActivity(Intent.createChooser(i, "Share"));
        } catch (Exception e) {
            toast("No app to share with");
        }
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    void hideKeyboard() {
        View f = getCurrentFocus();
        if (f != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(f.getWindowToken(), 0);
            f.clearFocus();
        }
    }
}
