package com.dailyapps.doughmath;

import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Label, minus button, editable number, plus button and unit. */
final class NumField extends LinearLayout {
    interface Getter { double get(); }
    interface Setter { void set(double v); }

    private final EditText edit;
    private final double step, min, max;
    private final int dec;

    NumField(Context c, String label, String unit, double step, double min, double max, int dec,
             Getter getter, Setter setter, Runnable onChange) {
        super(c);
        this.step = step;
        this.min = min;
        this.max = max;
        this.dec = dec;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(0, Ui.dp(c, 3), 0, Ui.dp(c, 3));

        if (label != null) {
            TextView l = Ui.text(c, label, 15, Ui.INK, false);
            addView(l, Ui.weight(1f));
        }
        Button minus = Ui.small(c, "−");
        addView(minus);

        edit = new EditText(c);
        edit.setTextSize(16);
        edit.setTextColor(Ui.INK);
        edit.setSingleLine(true);
        edit.setGravity(Gravity.CENTER);
        edit.setSelectAllOnFocus(true);
        int type = InputType.TYPE_CLASS_NUMBER;
        if (dec > 0) type |= InputType.TYPE_NUMBER_FLAG_DECIMAL;
        if (min < 0) type |= InputType.TYPE_NUMBER_FLAG_SIGNED;
        edit.setInputType(type);
        edit.setText(Ui.trim(getter.get(), dec));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(Ui.dp(c, 78), Ui.WRAP);
        addView(edit, elp);

        Button plus = Ui.small(c, "+");
        addView(plus);

        TextView u = Ui.text(c, unit == null ? "" : unit, 14, Ui.SUB, false);
        u.setPadding(Ui.dp(c, 6), 0, 0, 0);
        u.setMinWidth(Ui.dp(c, 34));
        addView(u);

        edit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int d) {}
            @Override public void afterTextChanged(Editable e) {
                Double v = parse(e.toString());
                if (v != null && v >= NumField.this.min && v <= NumField.this.max) {
                    setter.set(v);
                    if (onChange != null) onChange.run();
                }
            }
        });
        minus.setOnClickListener(v -> bump(-1));
        plus.setOnClickListener(v -> bump(1));
    }

    private static Double parse(String s) {
        try {
            String t = s.trim().replace(',', '.');
            if (t.isEmpty() || t.equals("-") || t.equals(".")) return null;
            return Double.parseDouble(t);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private void bump(int dir) {
        Double cur = parse(edit.getText().toString());
        double c = cur == null ? min : cur;
        double v = Math.round((c + dir * step) / step) * step;
        v = Math.max(min, Math.min(max, v));
        edit.setText(Ui.trim(v, dec));
    }
}
