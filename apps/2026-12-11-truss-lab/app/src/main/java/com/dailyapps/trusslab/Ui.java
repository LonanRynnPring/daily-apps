package com.dailyapps.trusslab;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small view-building helpers. */
public class Ui {
    public static final int BG = 0xff0a1828, PANEL = 0xff16304c, ACCENT = 0xffffd54f,
            TEXT = 0xffeef3f8, DIM = 0xff9db0c4;

    public static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static TextView text(Context c, String s, float size, int colour) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(colour);
        return t;
    }

    public static GradientDrawable round(Context c, int colour) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(colour);
        d.setCornerRadius(dp(c, 10));
        return d;
    }

    public static TextView button(Context c, String s, View.OnClickListener l) {
        TextView t = text(c, s, 14, TEXT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(c, PANEL));
        t.setPadding(dp(c, 8), dp(c, 11), dp(c, 8), dp(c, 11));
        t.setClickable(true);
        t.setOnClickListener(l);
        return t;
    }

    public static void highlight(TextView button, boolean on) {
        button.setBackground(round(button.getContext(), on ? ACCENT : PANEL));
        button.setTextColor(on ? 0xff10233a : TEXT);
    }

    public static LinearLayout row(Context c, View... views) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (View v : views) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3));
            r.addView(v, lp);
        }
        return r;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static void add(LinearLayout parent, View child, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(parent.getContext(), topDp);
        parent.addView(child, lp);
    }

    public static TextView card(LinearLayout parent, String s) {
        Context c = parent.getContext();
        TextView t = text(c, s, 14, TEXT);
        t.setBackground(round(c, PANEL));
        t.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        t.setLineSpacing(0, 1.15f);
        add(parent, t, 8);
        return t;
    }

    public static void heading(LinearLayout parent, String s) {
        TextView t = text(parent.getContext(), s, 17, ACCENT);
        add(parent, t, 18);
    }
}
