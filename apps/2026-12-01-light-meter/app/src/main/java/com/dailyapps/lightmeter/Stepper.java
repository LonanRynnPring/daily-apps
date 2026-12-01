package com.dailyapps.lightmeter;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A labelled "‹ value ›" control. Tapping the value opens a picker. */
final class Stepper extends LinearLayout {
    interface Listener { void onStep(int dir); }

    final TextView title;
    final TextView value;
    Runnable onTap;

    Stepper(Context c, String t, Listener l) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackground(Ui.round(Ui.CARD2, Ui.dp(c, 12)));
        int p = Ui.dp(c, 4);
        setPadding(Ui.dp(c, 12), p, p, p);

        title = Ui.text(c, t, 13, Ui.DIM);
        title.setMinWidth(Ui.dp(c, 88));

        Button minus = Ui.button(c, "−", false);
        minus.setTextSize(22);
        minus.setBackground(Ui.round(Ui.CARD, Ui.dp(c, 10)));
        minus.setOnClickListener(v -> l.onStep(-1));

        value = Ui.text(c, "", 21, Ui.TEXT);
        value.setGravity(Gravity.CENTER);
        value.setTypeface(Typeface.DEFAULT_BOLD);
        value.setOnClickListener(v -> { if (onTap != null) onTap.run(); });

        Button plus = Ui.button(c, "+", false);
        plus.setTextSize(22);
        plus.setBackground(Ui.round(Ui.CARD, Ui.dp(c, 10)));
        plus.setOnClickListener(v -> l.onStep(1));

        int s = Ui.dp(c, 48);
        addView(title, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        addView(minus, new LayoutParams(s, s));
        addView(value, new LayoutParams(0, s, 1f));
        addView(plus, new LayoutParams(s, s));
    }

    void setValue(String s) { value.setText(s); }

    void setActive(boolean on) { value.setTextColor(on ? Ui.ACCENT : Ui.TEXT); }
}
