package com.dailyapps.cutlist;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    static final int BG = 0xFFF4EFE6, CARD = 0xFFFFFFFF, INK = 0xFF2B2118, MUTED = 0xFF7A6D5E,
            WOOD = 0xFF8A5A2B, WOOD_DARK = 0xFF5E3B19, WARN = 0xFFB4441C, GOOD = 0xFF2F6B36;

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context c, String s, float sp, int colour) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(colour);
        return t;
    }

    static TextView heading(Context c, String s) {
        TextView t = text(c, s, 17, INK);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(c, 10), 0, dp(c, 4));
        return t;
    }

    static GradientDrawable round(Context c, int fill, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    static Button button(Context c, String s, boolean primary, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(primary ? 0xFFFFFFFF : WOOD_DARK);
        b.setBackground(round(c, primary ? WOOD : 0xFFE9DCC8, 10));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(c, 48));
        b.setMinimumHeight(dp(c, 48));
        b.setPadding(dp(c, 12), dp(c, 6), dp(c, 12), dp(c, 6));
        b.setOnClickListener(l);
        return b;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setBackground(round(c, CARD, 12));
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        return l;
    }

    /** Full-width child with a gap above. */
    static void add(LinearLayout parent, View child) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(parent.getContext(), 8);
        parent.addView(child, lp);
    }

    /** Equal-width children side by side. */
    static LinearLayout row(Context c, View... views) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < views.length; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i > 0) lp.leftMargin = dp(c, 8);
            l.addView(views[i], lp);
        }
        return l;
    }

    static EditText field(LinearLayout parent, String label, String value, boolean number) {
        Context c = parent.getContext();
        parent.addView(text(c, label, 13, MUTED));
        EditText e = new EditText(c);
        e.setSingleLine(true);
        e.setText(value);
        e.setSelectAllOnFocus(true);
        if (number) e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        parent.addView(e, new LinearLayout.LayoutParams(-1, -2));
        return e;
    }

    static CheckBox check(LinearLayout parent, String label, boolean on) {
        CheckBox b = new CheckBox(parent.getContext());
        b.setText(label);
        b.setChecked(on);
        b.setMinHeight(dp(parent.getContext(), 44));
        parent.addView(b);
        return b;
    }
}
