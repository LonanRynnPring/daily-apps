package com.dailyapps.doughmath;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** Small helpers for building a consistent UI in code. */
final class Ui {
    static final int BG = 0xFFF6EFE4;
    static final int CARD = 0xFFFFFFFF;
    static final int INK = 0xFF3B2A1A;
    static final int SUB = 0xFF8A7560;
    static final int ACCENT = 0xFFC0732B;
    static final int ACCENT_DARK = 0xFF7E4512;
    static final int ACCENT_SOFT = 0xFFF3DFC6;
    static final int LINE = 0xFFE7DCCB;
    static final int WARN = 0xFFB3261E;
    static final int WARN_SOFT = 0xFFFBE4E1;
    static final int GOOD = 0xFF2E7D32;

    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    interface IntCallback { void call(int value); }

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    static GradientDrawable outline(int fill, int stroke, float radiusPx, int strokePx) {
        GradientDrawable g = round(fill, radiusPx);
        g.setStroke(strokePx, stroke);
        return g;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(CARD, dp(c, 14)));
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        l.setElevation(dp(c, 2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.setMargins(dp(c, 12), dp(c, 6), dp(c, 12), dp(c, 6));
        l.setLayoutParams(lp);
        return l;
    }

    static LinearLayout vertical(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static TextView title(Context c, String s) {
        TextView t = text(c, s, 18, INK, true);
        t.setPadding(0, 0, 0, dp(c, 6));
        return t;
    }

    static TextView hint(Context c, String s) {
        TextView t = text(c, s, 13, SUB, false);
        t.setPadding(0, dp(c, 2), 0, dp(c, 4));
        return t;
    }

    static Button button(Context c, String s, boolean primary) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinHeight(dp(c, 46));
        b.setMinimumHeight(dp(c, 46));
        b.setStateListAnimator(null);
        if (primary) {
            b.setTextColor(0xFFFFFFFF);
            b.setBackground(round(ACCENT, dp(c, 12)));
        } else {
            b.setTextColor(ACCENT_DARK);
            b.setBackground(outline(ACCENT_SOFT, LINE, dp(c, 12), dp(c, 1)));
        }
        b.setPadding(dp(c, 12), 0, dp(c, 12), 0);
        return b;
    }

    static Button small(Context c, String s) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(18);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(ACCENT_DARK);
        b.setStateListAnimator(null);
        b.setBackground(round(ACCENT_SOFT, dp(c, 10)));
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 42), dp(c, 42));
        b.setLayoutParams(lp);
        return b;
    }

    static EditText edit(Context c, String value, String hint) {
        EditText e = new EditText(c);
        e.setText(value);
        e.setHint(hint);
        e.setTextSize(16);
        e.setTextColor(INK);
        e.setSingleLine(true);
        return e;
    }

    static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, WRAP, w);
    }

    static LinearLayout.LayoutParams marginTop(Context c, int dpTop) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.topMargin = dp(c, dpTop);
        return lp;
    }

    static View dot(Context c, int color, int sizeDp) {
        View v = new View(c);
        v.setBackground(round(color, dp(c, sizeDp)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp));
        lp.rightMargin = dp(c, 8);
        v.setLayoutParams(lp);
        return v;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, Math.max(1, dp(c, 1)));
        lp.topMargin = dp(c, 4);
        lp.bottomMargin = dp(c, 4);
        v.setLayoutParams(lp);
        return v;
    }

    /** A row of toggle buttons; exactly one is selected. */
    static LinearLayout segmented(Context c, String[] options, int selected, IntCallback cb) {
        LinearLayout l = row(c);
        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            Button b = new Button(c);
            b.setText(options[i]);
            b.setAllCaps(false);
            b.setTextSize(14);
            b.setStateListAnimator(null);
            b.setMinHeight(dp(c, 42));
            b.setMinimumHeight(dp(c, 42));
            b.setPadding(dp(c, 4), 0, dp(c, 4), 0);
            boolean on = i == selected;
            b.setTextColor(on ? 0xFFFFFFFF : ACCENT_DARK);
            b.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            b.setBackground(on ? round(ACCENT, dp(c, 10)) : round(ACCENT_SOFT, dp(c, 10)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(c, 42), 1f);
            if (i > 0) lp.leftMargin = dp(c, 6);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> cb.call(idx));
            l.addView(b);
        }
        return l;
    }

    static String fmt(double v, int dec) {
        if (dec <= 0) return String.valueOf(Math.round(v));
        return String.format(Locale.US, "%." + dec + "f", v);
    }

    /** Format and drop trailing zeros, for editable fields. */
    static String trim(double v, int dec) {
        String s = fmt(v, dec);
        if (s.indexOf('.') >= 0) {
            while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
            if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        }
        if (s.equals("-0")) s = "0";
        return s;
    }

    static String grams(double g) {
        double a = Math.abs(g);
        if (a >= 100) return fmt(g, 0) + " g";
        if (a >= 10) return fmt(g, 1) + " g";
        return fmt(g, 2) + " g";
    }

    static String duration(int minutes) {
        if (minutes < 60) return minutes + " min";
        int h = minutes / 60, m = minutes % 60;
        if (m == 0) return h + " h";
        return h + " h " + m + " min";
    }
}
