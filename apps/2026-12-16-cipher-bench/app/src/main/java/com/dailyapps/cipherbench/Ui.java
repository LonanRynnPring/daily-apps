package com.dailyapps.cipherbench;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared colours and widget builders. */
final class Ui {
    static final int BG = 0xFF10141C, CARD = 0xFF1B2230, FIELD = 0xFF252E40;
    static final int BRASS = 0xFFF2B134, TEXT = 0xFFEAE6DA, MUTED = 0xFF8C96A8;

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable round(Context c, int colour) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(colour);
        d.setCornerRadius(dp(c, 10));
        return d;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    static LinearLayout.LayoutParams full(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, dp(c, 5), 0, dp(c, 5));
        return p;
    }

    static TextView text(Context c, String s, float size, int colour) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(colour);
        return t;
    }

    static TextView heading(Context c, String s) {
        TextView t = text(c, s, 13, BRASS);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(c, 10), 0, dp(c, 2));
        return t;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setBackground(round(c, CARD));
        l.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        return l;
    }

    static Button button(Context c, String label, boolean primary, View.OnClickListener action) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(primary ? BG : TEXT);
        b.setBackground(round(c, primary ? BRASS : FIELD));
        b.setMinHeight(dp(c, 46));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(c, 6), 0, dp(c, 6), 0);
        b.setGravity(Gravity.CENTER);
        b.setOnClickListener(action);
        return b;
    }

    static LinearLayout buttons(Context c, Button... items) {
        LinearLayout r = row(c);
        for (Button b : items) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(dp(c, 3), 0, dp(c, 3), 0);
            r.addView(b, p);
        }
        return r;
    }

    static EditText field(Context c, String hint, String value, int lines) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setText(value);
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        e.setTextSize(16);
        e.setTypeface(Typeface.MONOSPACE);
        e.setBackground(round(c, FIELD));
        e.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        int type = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        if (lines > 1) {
            e.setInputType(type | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            e.setMinLines(lines);
            e.setMaxLines(8);
            e.setGravity(Gravity.TOP);
        } else {
            e.setInputType(type);
        }
        return e;
    }
}
