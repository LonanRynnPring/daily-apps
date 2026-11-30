package com.dailyapps.doughmath;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    static final int TAB_RECIPE = 0, TAB_SCHEDULE = 1, TAB_LOG = 2, TAB_LIBRARY = 3;
    private static final String[] TAB_NAMES = {"Recipe", "Schedule", "Bake log", "Library"};

    Store store;
    Recipe recipe;
    boolean unitF;

    // Planner state for the schedule screen.
    int planMode = 0;
    long readyAt = 0;

    private FrameLayout content;
    private final Button[] tabs = new Button[4];
    private int tab = 0;
    private ScrollView currentScroll;
    private final int[] scrolls = new int[4];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ScheduleScreen scheduleScreen;
    private boolean resumed;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (tab == TAB_SCHEDULE && scheduleScreen != null) scheduleScreen.tick();
            handler.postDelayed(this, 15000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        recipe = store.loadCurrent();
        unitF = store.unitF();
        getWindow().setStatusBarColor(Ui.ACCENT_DARK);

        LinearLayout root = Ui.vertical(this);
        root.setBackgroundColor(Ui.BG);

        LinearLayout header = Ui.row(this);
        header.setBackgroundColor(Ui.ACCENT_DARK);
        header.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        TextView logo = Ui.text(this, "◐", 24, 0xFFF3DFC6, true);
        logo.setPadding(0, 0, Ui.dp(this, 10), 0);
        header.addView(logo);
        LinearLayout ht = Ui.vertical(this);
        ht.addView(Ui.text(this, "Dough Math", 20, 0xFFFFFFFF, true));
        ht.addView(Ui.text(this, "Baker's percentages, timing and a bake journal", 12, 0xFFF3DFC6, false));
        header.addView(ht);
        root.addView(header, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));

        LinearLayout bar = Ui.row(this);
        bar.setBackgroundColor(Ui.CARD);
        bar.setElevation(Ui.dp(this, 8));
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(TAB_NAMES[i]);
            b.setAllCaps(false);
            b.setTextSize(13);
            b.setStateListAnimator(null);
            b.setMinHeight(Ui.dp(this, 46));
            b.setMinimumHeight(Ui.dp(this, 46));
            b.setPadding(0, 0, 0, 0);
            b.setOnClickListener(v -> showTab(idx));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f);
            lp.leftMargin = Ui.dp(this, 3);
            lp.rightMargin = Ui.dp(this, 3);
            bar.addView(b, lp);
            tabs[i] = b;
        }
        root.addView(bar, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        setContentView(root);

        int start = store.lastTab();
        if (store.active() != null) start = TAB_SCHEDULE;
        showTab(start);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, 15000);
        if (tab == TAB_SCHEDULE) refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        handler.removeCallbacks(ticker);
        store.saveCurrent(recipe);
    }

    boolean isResumedNow() { return resumed; }

    void showTab(int t) {
        if (currentScroll != null) scrolls[tab] = currentScroll.getScrollY();
        tab = t;
        store.setLastTab(t);
        currentScroll = null;
        content.removeAllViews();
        View v;
        scheduleScreen = null;
        switch (t) {
            case TAB_SCHEDULE:
                scheduleScreen = new ScheduleScreen(this);
                v = scheduleScreen.build();
                break;
            case TAB_LOG:
                v = new LogScreen(this).build();
                break;
            case TAB_LIBRARY:
                v = new LibraryScreen(this).build();
                break;
            default:
                v = new RecipeScreen(this).build();
                break;
        }
        content.addView(v, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        final ScrollView sv = currentScroll;
        final int y = scrolls[t];
        if (sv != null) sv.post(() -> sv.scrollTo(0, y));
        for (int i = 0; i < 4; i++) {
            boolean on = i == t;
            tabs[i].setTextColor(on ? 0xFFFFFFFF : Ui.ACCENT_DARK);
            tabs[i].setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            tabs[i].setBackground(on ? Ui.round(Ui.ACCENT, Ui.dp(this, 12)) : Ui.round(Ui.CARD, Ui.dp(this, 12)));
        }
        boolean keepOn = t == TAB_SCHEDULE && store.active() != null;
        if (keepOn) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    /** Rebuild the current tab, keeping the scroll position. */
    void refresh() { showTab(tab); }

    /** Wraps a column in a ScrollView that remembers its position per tab. */
    ScrollView scroll(View inner) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.addView(inner, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        currentScroll = sv;
        return sv;
    }

    void loadRecipe(Recipe r) {
        recipe = r;
        store.saveCurrent(r);
        scrolls[TAB_RECIPE] = 0;
        showTab(TAB_RECIPE);
    }

    double toDisp(double c) { return unitF ? c * 9.0 / 5.0 + 32 : c; }

    double fromDisp(double d) { return unitF ? (d - 32) * 5.0 / 9.0 : d; }

    String tUnit() { return unitF ? "°F" : "°C"; }

    String tempText(double c) { return Ui.fmt(toDisp(c), 0) + " " + tUnit(); }

    void share(String subject, String body) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, subject);
        i.putExtra(Intent.EXTRA_TEXT, body);
        try {
            startActivity(Intent.createChooser(i, "Share"));
        } catch (Exception ignored) {
        }
    }

    void buzz(long ms) {
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            else v.vibrate(ms);
        } catch (Exception ignored) {
        }
    }

    TextView sectionLabel(String s) {
        TextView t = Ui.text(this, s.toUpperCase(), 12, Ui.SUB, true);
        t.setLetterSpacing(0.08f);
        t.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 2));
        t.setGravity(Gravity.START);
        return t;
    }
}
