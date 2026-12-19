package com.dailyapps.drinklog;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class MainActivity extends Activity {
    private static final String[] TABS = {"Add", "Log", "Christmas"};
    private static final String[] P_NAME = {"Pint of beer", "Pint of cider", "Small wine", "Large wine",
            "Prosecco", "Spirit shot", "Bottle of beer", "Gin & tonic"};
    private static final float[] P_ML = {568, 568, 125, 250, 125, 25, 330, 50};
    private static final float[] P_ABV = {4.5f, 4.5f, 12.5f, 12.5f, 11f, 40f, 5f, 40f};
    private static final int XMAS_START = 20261220, XMAS_END = 20270102;

    private static final int BG = 0xFF10151C, CARD = 0xFF1B2330, CARD2 = 0xFF263245;
    private static final int ACCENT = 0xFFFFB300, TEXT = 0xFFE8EDF3, DIM = 0xFF8A97A8;
    private static final int GOOD = 0xFF4CAF50, BAD = 0xFFEF5350;

    private Store store;
    private FrameLayout content;
    private TextView[] tabViews = new TextView[3];
    private int selDay;
    private String fName = "", fMl = "", fAbv = "", fCount = "1";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(getSharedPreferences("drinklog", MODE_PRIVATE));
        selDay = Store.today();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(CARD);
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(TABS[i]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(15);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setPadding(0, dp(16), 0, dp(16));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showTab(idx); }
            });
            tabViews[i] = t;
            bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        showTab(0);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView button(String s, int fill, int fg, View.OnClickListener l) {
        TextView t = text(s, 15, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(14), dp(12), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(12));
        t.setBackground(g);
        t.setOnClickListener(l);
        return t;
    }

    private LinearLayout.LayoutParams lp(int w, int h, float wt, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, wt);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(14));
        l.setBackground(g);
        l.setPadding(dp(14), dp(12), dp(14), dp(12));
        return l;
    }

    private LinearLayout page() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(16), dp(16), dp(16));
        return l;
    }

    private void setScroll(View inner) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(false);
        sv.addView(inner, new ViewGroup.LayoutParams(-1, -2));
        content.removeAllViews();
        content.addView(sv, new FrameLayout.LayoutParams(-1, -1));
    }

    private EditText field(String hint, String val, boolean number) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(val);
        e.setTextColor(TEXT);
        e.setHintTextColor(DIM);
        e.setSingleLine(true);
        e.setInputType(number ? (InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL)
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        return e;
    }

    private void showTab(int t) {
        for (int i = 0; i < tabViews.length; i++) tabViews[i].setTextColor(i == t ? ACCENT : DIM);
        if (t == 0) buildAdd();
        else if (t == 1) buildLog();
        else buildXmas();
    }

    private static float num(String s) {
        try { return Float.parseFloat(s.trim()); } catch (Exception e) { return 0f; }
    }

    // ------------------------------------------------------------ add
    private View summaryCard() {
        int today = Store.today();
        LinearLayout c = card();
        float u = store.unitsOn(today);
        int days = store.drinkingDaysInWeek(today);
        float wk = store.unitsInWeek(today);
        c.addView(text("Today", 13, DIM, false));
        TextView big = text(Store.fmt(u) + " / 2 units", 30, u > Store.DAY_LIMIT + 0.05f ? BAD : TEXT, true);
        c.addView(big);
        String msg;
        int col = GOOD;
        if (u > Store.DAY_LIMIT + 0.05f) { msg = "Over today's limit by " + Store.fmt(u - Store.DAY_LIMIT) + " units"; col = BAD; }
        else if (store.overPlan(today)) { msg = "This is a 3rd drinking day this week"; col = BAD; }
        else if (u > 0) { msg = Store.fmt(Math.max(0, Store.DAY_LIMIT - u)) + " units left today"; col = ACCENT; }
        else if (days >= Store.DAYS_PER_WEEK) { msg = "No drinking days left this week. Today is a dry day."; col = ACCENT; }
        else { msg = "Dry so far today"; }
        TextView m = text(msg, 15, col, true);
        c.addView(m);
        c.addView(text("This week (Mon-Sun): " + days + " of " + Store.DAYS_PER_WEEK + " drinking days, "
                + Store.fmt(wk) + " of 4 units", 14, TEXT, false), lp(-1, -2, 0, 0, 8, 0, 0));
        return c;
    }

    private void buildAdd() {
        LinearLayout p = page();
        p.addView(text("Drink Log", 22, TEXT, true));
        p.addView(text("Plan: 2 units, on 2 days a week", 13, DIM, false));
        p.addView(summaryCard(), lp(-1, -2, 0, 0, 12, 0, 0));

        LinearLayout f = card();
        f.addView(text("Add a drink", 16, ACCENT, true));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        hs.addView(chips);
        final EditText name = field("Drink (e.g. Pint of lager)", fName, false);
        final EditText ml = field("Amount in ml", fMl, true);
        final EditText abv = field("Alcohol %", fAbv, true);
        final EditText cnt = field("How many", fCount, true);
        final TextView preview = text("", 16, TEXT, true);
        final Runnable upd = new Runnable() {
            @Override public void run() {
                float u = Math.max(1, num(cnt.getText().toString())) * num(ml.getText().toString())
                        * num(abv.getText().toString()) / 1000f;
                preview.setText(Store.fmt(u) + " units");
            }
        };
        for (int i = 0; i < P_NAME.length; i++) {
            final int k = i;
            TextView chip = button(P_NAME[i], CARD2, TEXT, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    name.setText(P_NAME[k]);
                    ml.setText(String.valueOf((int) P_ML[k]));
                    abv.setText(P_ABV[k] == (int) P_ABV[k] ? String.valueOf((int) P_ABV[k]) : String.valueOf(P_ABV[k]));
                    cnt.setText("1");
                }
            });
            chip.setTextSize(13);
            chip.setPadding(dp(12), dp(8), dp(12), dp(8));
            chips.addView(chip, lp(-2, -2, 0, 0, 0, 6, 0));
        }
        f.addView(hs, lp(-1, -2, 0, 0, 8, 0, 4));
        f.addView(name);
        LinearLayout r = new LinearLayout(this);
        r.addView(ml, lp(0, -2, 1.2f, 0, 0, 4, 0));
        r.addView(abv, lp(0, -2, 1f, 4, 0, 4, 0));
        r.addView(cnt, lp(0, -2, 0.8f, 4, 0, 0, 0));
        f.addView(r);
        TextWatcher tw = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { upd.run(); }
            @Override public void afterTextChanged(Editable s) { }
        };
        ml.addTextChangedListener(tw);
        abv.addTextChangedListener(tw);
        cnt.addTextChangedListener(tw);
        upd.run();
        f.addView(preview, lp(-1, -2, 0, 0, 6, 0, 0));

        LinearLayout dr = new LinearLayout(this);
        dr.setGravity(Gravity.CENTER_VERTICAL);
        final TextView dayTv = text(dayText(), 16, TEXT, true);
        dayTv.setGravity(Gravity.CENTER);
        dr.addView(button("\u25c0", CARD2, TEXT, new View.OnClickListener() {
            @Override public void onClick(View v) { selDay = Store.addDays(selDay, -1); dayTv.setText(dayText()); }
        }), lp(dp(52), -2, 0, 0, 0, 0, 0));
        dr.addView(dayTv, lp(0, -2, 1f, 0, 0, 0, 0));
        dr.addView(button("\u25b6", CARD2, TEXT, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (selDay < Store.today()) selDay = Store.addDays(selDay, 1);
                dayTv.setText(dayText());
            }
        }), lp(dp(52), -2, 0, 0, 0, 0, 0));
        f.addView(dr, lp(-1, -2, 0, 0, 10, 0, 0));

        f.addView(button("Add to log", ACCENT, 0xFF000000, new View.OnClickListener() {
            @Override public void onClick(View v) {
                float mlv = num(ml.getText().toString()), av = num(abv.getText().toString());
                if (mlv <= 0 || av <= 0) {
                    Toast.makeText(MainActivity.this, "Enter an amount in ml and an alcohol %", Toast.LENGTH_SHORT).show();
                    return;
                }
                Entry e = new Entry();
                e.name = name.getText().toString().trim();
                if (e.name.length() == 0) e.name = "Drink";
                e.ml = mlv;
                e.abv = av;
                e.count = Math.max(1, (int) num(cnt.getText().toString()));
                e.day = selDay;
                e.ts = System.currentTimeMillis();
                store.add(e);
                fName = ""; fMl = ""; fAbv = ""; fCount = "1";
                String warn = store.overPlan(e.day) ? " - over plan!" : "";
                Toast.makeText(MainActivity.this, "Added " + Store.fmt(e.units()) + " units" + warn, Toast.LENGTH_LONG).show();
                showTab(0);
            }
        }), lp(-1, -2, 0, 0, 10, 0, 0));
        p.addView(f, lp(-1, -2, 0, 0, 12, 0, 0));
        setScroll(p);
    }

    private String dayText() {
        return selDay == Store.today() ? "Today (" + Store.label(selDay) + ")" : Store.label(selDay);
    }

    // ------------------------------------------------------------ log
    private void buildLog() {
        LinearLayout p = page();
        p.addView(text("Log", 22, TEXT, true));
        if (store.entries.isEmpty()) {
            p.addView(text("No drinks logged yet.", 14, DIM, false), lp(-1, -2, 0, 0, 10, 0, 0));
        } else {
            p.addView(button("Share log as text", CARD2, TEXT, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("text/plain");
                    i.putExtra(Intent.EXTRA_TEXT, store.shareText());
                    startActivity(Intent.createChooser(i, "Share log"));
                }
            }), lp(-1, -2, 0, 0, 10, 0, 0));
        }
        int last = -1;
        LinearLayout group = null;
        for (final Entry e : store.entries) {
            if (e.day != last) {
                last = e.day;
                group = card();
                boolean over = store.overPlan(e.day);
                TextView h = text(Store.label(e.day) + "  -  " + Store.fmt(store.unitsOn(e.day)) + " units"
                        + (over ? "  (over plan)" : ""), 16, over ? BAD : GOOD, true);
                group.addView(h);
                p.addView(group, lp(-1, -2, 0, 0, 10, 0, 0));
            }
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            String d = e.name + (e.count > 1 ? " x" + e.count : "") + "\n" + Math.round(e.ml) + " ml, "
                    + Store.fmt(e.abv) + "%  =  " + Store.fmt(e.units()) + " units";
            row.addView(text(d, 14, TEXT, false), lp(0, -2, 1f, 0, 0, 0, 0));
            TextView del = text("Delete", 13, DIM, true);
            del.setPadding(dp(12), dp(10), dp(4), dp(10));
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setMessage("Delete " + e.name + " on " + Store.label(e.day) + "?")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface x, int w) {
                                    store.remove(e);
                                    showTab(1);
                                }
                            }).show();
                }
            });
            row.addView(del);
            group.addView(row, lp(-1, -2, 0, 0, 8, 0, 0));
        }
        setScroll(p);
    }

    // ------------------------------------------------------------ christmas
    private void buildXmas() {
        LinearLayout p = page();
        p.addView(text("Christmas", 22, TEXT, true));
        p.addView(text(Store.label(XMAS_START) + " to " + Store.label(XMAS_END), 13, DIM, false));

        int n = 0;
        for (int d = XMAS_START; d <= XMAS_END; d = Store.addDays(d, 1)) n++;
        float[] u = new float[n];
        boolean[] over = new boolean[n];
        String[] lab = new String[n];
        float total = 0;
        int drinkDays = 0, overDays = 0, i = 0;
        for (int d = XMAS_START; d <= XMAS_END; d = Store.addDays(d, 1)) {
            u[i] = store.unitsOn(d);
            over[i] = store.overPlan(d);
            lab[i] = String.valueOf(d % 100);
            total += u[i];
            if (u[i] > 0) drinkDays++;
            if (over[i]) overDays++;
            i++;
        }
        float allowance = n / 7f * 4f;
        LinearLayout c = card();
        c.addView(text("Total units", 13, DIM, false));
        c.addView(text(Store.fmt(total) + " units", 32, total > allowance ? BAD : TEXT, true));
        c.addView(text("Plan allows about " + Store.fmt(allowance) + " units over these " + n
                + " days (4 a week).", 13, DIM, false));
        c.addView(text(drinkDays + " drinking days   \u2022   " + overDays + " days over plan",
                15, overDays > 0 ? BAD : GOOD, true), lp(-1, -2, 0, 0, 8, 0, 0));
        float diff = allowance - total;
        c.addView(text(diff >= 0 ? Store.fmt(diff) + " units still in hand" : Store.fmt(-diff) + " units over the plan",
                15, diff >= 0 ? GOOD : BAD, true), lp(-1, -2, 0, 0, 4, 0, 0));
        p.addView(c, lp(-1, -2, 0, 0, 12, 0, 0));

        BarsView bars = new BarsView(this);
        bars.units = u;
        bars.over = over;
        bars.labels = lab;
        p.addView(bars, lp(-1, dp(200), 0, 0, 12, 0, 0));
        p.addView(text("Red bars are days over 2 units, or a third drinking day in a Mon-Sun week. "
                + "Axis numbers are the date.", 12, DIM, false), lp(-1, -2, 0, 0, 8, 0, 0));
        p.addView(text("1 unit = 10 ml of pure alcohol. Units = ml x ABV% / 1000, e.g. a pint of 4.5% beer is 2.6 units.",
                12, DIM, false), lp(-1, -2, 0, 0, 8, 0, 0));
        setScroll(p);
    }
}
