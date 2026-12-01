package com.dailyapps.lightmeter;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small helpers for building the dark "darkroom" UI in code. */
final class Ui {
    private Ui() {}

    static final int BG = 0xFF111214;
    static final int CARD = 0xFF1C1D21;
    static final int CARD2 = 0xFF2A2B31;
    static final int ACCENT = 0xFFFFB300;
    static final int RED = 0xFFEF5350;
    static final int GREEN = 0xFF66BB6A;
    static final int TEXT = 0xFFEEEEEE;
    static final int DIM = 0xFF9EA0A6;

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

    static TextView heading(Context c, String s) {
        TextView t = text(c, s, 15, ACCENT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, 0, 0, dp(c, 8));
        return t;
    }

    static Button button(Context c, String s, boolean primary) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(primary ? 0xFF000000 : TEXT);
        b.setBackground(round(primary ? ACCENT : CARD2, dp(c, 12)));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(c, 48));
        b.setMinimumHeight(dp(c, 48));
        b.setPadding(dp(c, 12), 0, dp(c, 12), 0);
        return b;
    }

    static void setSelected(Context c, Button b, boolean on) {
        b.setBackground(round(on ? ACCENT : CARD2, dp(c, 12)));
        b.setTextColor(on ? 0xFF000000 : TEXT);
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

    static LinearLayout.LayoutParams matchWrap(Context c, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, topDp);
        return lp;
    }

    static LinearLayout.LayoutParams weight(Context c, int sideDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(c, 48), 1f);
        lp.leftMargin = dp(c, sideDp);
        lp.rightMargin = dp(c, sideDp);
        return lp;
    }
}
