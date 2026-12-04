package com.dailyapps.colourwork;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Helpers for building the wool-toned UI in code. */
final class Ui {
    private Ui() {}

    static final int BG = 0xFF1C1814;
    static final int CARD = 0xFF2A241E;
    static final int CARD2 = 0xFF3A322A;
    static final int ACCENT = 0xFFE8A85C;
    static final int RED = 0xFFE5604F;
    static final int GREEN = 0xFF8CC084;
    static final int TEXT = 0xFFF3ECE2;
    static final int DIM = 0xFFA89B8C;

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

    static Button button(Context c, String s, boolean primary) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setStateListAnimator(null);
        b.setMinHeight(dp(c, 42));
        b.setMinimumHeight(dp(c, 42));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(c, 12), 0, dp(c, 12), 0);
        setSelected(c, b, primary);
        return b;
    }

    static void setSelected(Context c, Button b, boolean on) {
        b.setBackground(round(on ? ACCENT : CARD2, dp(c, 10)));
        b.setTextColor(on ? 0xFF241505 : TEXT);
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, w);
    }

    static LinearLayout.LayoutParams margins(Context c, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = wrap();
        p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return p;
    }

    static EditText number(Context c, String value) {
        EditText e = new EditText(c);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setText(value);
        e.setTextColor(TEXT);
        e.setSelectAllOnFocus(true);
        return e;
    }

    static EditText textField(Context c, String value) {
        EditText e = new EditText(c);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setText(value);
        e.setTextColor(TEXT);
        e.setSelectAllOnFocus(true);
        return e;
    }

    static int parseInt(EditText e, int def) {
        try {
            return (int) Math.round(Double.parseDouble(e.getText().toString().trim()));
        } catch (NumberFormatException ex) {
            return def;
        }
    }

    static float parseFloat(EditText e, float def) {
        try {
            return (float) Double.parseDouble(e.getText().toString().trim());
        } catch (NumberFormatException ex) {
            return def;
        }
    }

    /** Dark or light text that reads well on top of colour c. */
    static int contrast(int c) {
        double l = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c);
        return l > 140 ? 0xFF1A1410 : 0xFFFFFFFF;
    }

    static String hex(int c) {
        return String.format("#%06X", c & 0xFFFFFF);
    }
}
