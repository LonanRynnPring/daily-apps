package com.dailyapps.pacelab;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Helpers for building the dark track-themed UI in code. */
final class Ui {
    private Ui() {}

    static final int BG = 0xFF0E1318;
    static final int CARD = 0xFF19212A;
    static final int CARD2 = 0xFF26313C;
    static final int ACCENT = 0xFF19E3A1;
    static final int ORANGE = 0xFFFF7A45;
    static final int BLUE = 0xFF4FA3FF;
    static final int RED = 0xFFFF5A5F;
    static final int TEXT = 0xFFEEF2F5;
    static final int DIM = 0xFF8C99A6;

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    static TextView bold(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static TextView heading(Context c, String s) {
        TextView t = bold(c, s, 15, ACCENT);
        t.setPadding(0, 0, 0, dp(c, 8));
        return t;
    }

    static Button button(Context c, String s, boolean primary) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setStateListAnimator(null);
        b.setMinHeight(dp(c, 46));
        b.setMinimumHeight(dp(c, 46));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        setSelected(c, b, primary);
        return b;
    }

    static void setSelected(Context c, Button b, boolean on) {
        b.setBackground(round(on ? ACCENT : CARD2, dp(c, 12)));
        b.setTextColor(on ? 0xFF04140E : TEXT);
    }

    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(CARD, dp(c, 16)));
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, w);
    }

    static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams gapBelow(Context c, int dpGap) {
        LinearLayout.LayoutParams lp = matchWrap();
        lp.bottomMargin = dp(c, dpGap);
        return lp;
    }

    static LinearLayout.LayoutParams margins(Context c, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return lp;
    }

    static EditText edit(Context c, String hint, boolean decimal) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(0xFF5D6A77);
        e.setTextColor(TEXT);
        e.setTextSize(20);
        e.setSingleLine(true);
        e.setTypeface(Typeface.DEFAULT_BOLD);
        e.setBackground(round(CARD2, dp(c, 10)));
        int p = dp(c, 10);
        e.setPadding(p, p, p, p);
        if (decimal) {
            e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        } else {
            // times need ':' so use a plain text keyboard with no suggestions
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                    | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        }
        return e;
    }

    /** A labelled input: small caption above the field. */
    static LinearLayout field(Context c, String label, View input) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        TextView t = text(c, label, 12, DIM);
        t.setPadding(dp(c, 2), 0, 0, dp(c, 4));
        l.addView(t);
        l.addView(input, matchWrap());
        return l;
    }

    /** A horizontally scrolling row for chips. Add chips to the returned inner layout. */
    static HorizontalScrollView chipScroller(Context c, LinearLayout inner) {
        HorizontalScrollView h = new HorizontalScrollView(c);
        h.setHorizontalScrollBarEnabled(false);
        h.addView(inner);
        return h;
    }

    static Button chip(Context c, String s) {
        Button b = button(c, s, false);
        b.setTextSize(13);
        b.setMinHeight(dp(c, 38));
        b.setMinimumHeight(dp(c, 38));
        b.setPadding(dp(c, 12), 0, dp(c, 12), 0);
        return b;
    }

    /** A two-column label/value line used in result tables. */
    static LinearLayout kv(Context c, String k, String v, int valueColor) {
        LinearLayout r = row(c);
        r.setPadding(0, dp(c, 5), 0, dp(c, 5));
        TextView kt = text(c, k, 15, DIM);
        TextView vt = bold(c, v, 16, valueColor);
        vt.setGravity(Gravity.END);
        r.addView(kt, weight(1));
        r.addView(vt, weight(1));
        return r;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(0xFF2A3540);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1))));
        return v;
    }
}
