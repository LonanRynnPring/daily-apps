package com.dailyapps.loomdraft;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small view-building helpers. */
final class Ui {
    static final int BG = 0xFFF6F1E7;
    static final int INK = 0xFF2B2620;
    static final int MUTED = 0xFF7A7064;
    static final int ACCENT = 0xFF8C3B2B;
    static final int CARD = 0xFFFFFFFF;
    static final int CHIP = 0xFFE9E0CF;

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    static GradientDrawable round(Context c, int fill, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    static TextView chip(Context c, String label, boolean on, View.OnClickListener click) {
        TextView t = text(c, label, 14, on ? Color.WHITE : INK);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 44));
        t.setMinWidth(dp(c, 44));
        t.setPadding(dp(c, 12), dp(c, 6), dp(c, 12), dp(c, 6));
        t.setBackground(round(c, on ? ACCENT : CHIP, 10));
        t.setOnClickListener(click);
        return t;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    /** Add a child to a row with a little spacing. */
    static void add(LinearLayout row, View v) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        int m = dp(row.getContext(), 3);
        p.setMargins(m, m, m, m);
        row.addView(v, p);
    }

    /** Add a child that shares the row width equally. */
    static void addWeighted(LinearLayout row, View v) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        int m = dp(row.getContext(), 3);
        p.setMargins(m, m, m, m);
        row.addView(v, p);
    }

    static boolean isDark(int c) {
        return Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114 < 128000;
    }
}
