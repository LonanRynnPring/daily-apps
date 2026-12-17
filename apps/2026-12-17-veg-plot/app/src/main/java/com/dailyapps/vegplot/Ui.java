package com.dailyapps.vegplot;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small view builders shared by the screens. */
final class Ui {
    static final int BG = 0xFFF3F5EC, INK = 0xFF233020, SOFT = 0xFF637059, GREEN = 0xFF2F6B3A,
            PALE = 0xFFE1E8D5, CARD = 0xFFFFFFFF, RED = 0xFFB3261E;

    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable round(Context c, int colour, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(colour);
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    static TextView text(Context c, String s, int size, int colour, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(colour);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static TextView button(Context c, String s, boolean primary, View.OnClickListener l) {
        TextView t = text(c, s, 14, primary ? 0xFFFFFFFF : GREEN, true);
        t.setBackground(round(c, primary ? GREEN : PALE, 20));
        t.setGravity(android.view.Gravity.CENTER);
        t.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
        t.setMinHeight(dp(c, 42));
        t.setOnClickListener(l);
        return t;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(android.view.Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setBackground(round(c, CARD, 14));
        l.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        return l;
    }

    static LinearLayout.LayoutParams spaced(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, dp(c, 4), 0, dp(c, 4));
        return p;
    }

    static LinearLayout.LayoutParams chip(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(0, dp(c, 3), dp(c, 6), dp(c, 3));
        return p;
    }
}
