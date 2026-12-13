package com.dailyapps.ideainbox;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Colours and small view builders. */
final class Ui {
    static final int BG = 0xFFF6F3EC;
    static final int CARD = 0xFFFFFFFF;
    static final int INK = 0xFF23212B;
    static final int MUTED = 0xFF6D6978;
    static final int ACCENT = 0xFF4B3FBF;
    static final int SOFT = 0xFFE7E4F8;
    static final int WARN = 0xFF8A5200;
    static final int WARN_BG = 0xFFFFEFCF;

    final Context context;

    Ui(Context context) {
        this.context = context;
    }

    int dp(float v) {
        return Math.round(v * context.getResources().getDisplayMetrics().density);
    }

    GradientDrawable round(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    TextView text(String value, float sp, int color) {
        TextView t = new TextView(context);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.1f);
        return t;
    }

    TextView bold(String value, float sp, int color) {
        TextView t = text(value, sp, color);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    Button button(String label, boolean primary) {
        Button b = new Button(context);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(primary ? 0xFFFFFFFF : ACCENT);
        b.setStateListAnimator(null);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        b.setPadding(dp(14), dp(6), dp(14), dp(6));
        b.setGravity(Gravity.CENTER);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33808080),
                round(primary ? ACCENT : SOFT, 12), null));
        return b;
    }

    EditText field(String hint, int lines) {
        EditText e = new EditText(context);
        e.setHint(hint);
        e.setTextSize(16);
        e.setTextColor(INK);
        e.setHintTextColor(MUTED);
        e.setBackground(round(0xFFF1EFF8, 10));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setMinLines(lines);
        e.setGravity(Gravity.TOP | Gravity.START);
        return e;
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(context);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(context);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    LinearLayout card() {
        LinearLayout l = column();
        l.setBackground(round(CARD, 16));
        l.setPadding(dp(14), dp(12), dp(14), dp(12));
        l.setElevation(dp(1));
        return l;
    }

    LinearLayout.LayoutParams full(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(topDp);
        return p;
    }

    LinearLayout.LayoutParams weight(int leftDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        p.leftMargin = dp(leftDp);
        return p;
    }
}
