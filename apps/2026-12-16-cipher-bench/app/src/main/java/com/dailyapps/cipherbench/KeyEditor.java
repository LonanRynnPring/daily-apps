package com.dailyapps.cipherbench;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Hand-finish a substitution: tap two cipher letters to swap what they stand for. */
final class KeyEditor {
    private final Context context;
    private final String cipher;
    private final char[] plain = new char[26]; // plain[cipher letter]
    private final char[] original;
    private final Button[] tiles = new Button[26];
    private final int[] counts;
    private TextView preview, status;
    private int chosen = -1;

    KeyEditor(Context context, String cipher, String alphabet) {
        this.context = context;
        this.cipher = cipher;
        for (int i = 0; i < 26; i++) plain[alphabet.charAt(i) - 'A'] = (char) ('A' + i);
        original = plain.clone();
        counts = Analysis.counts(cipher);
    }

    String alphabet() {
        char[] a = new char[26];
        for (int c = 0; c < 26; c++) a[plain[c] - 'A'] = (char) ('A' + c);
        return new String(a);
    }

    String reading() { return Ciphers.substitute(cipher, alphabet(), true); }

    View view() {
        LinearLayout root = Ui.column(context);
        root.addView(Ui.heading(context, "KEY: coded letter above, its meaning below"), Ui.full(context));
        root.addView(Ui.text(context, "Tap one tile, then another, to swap their meanings. The small number is how often the coded letter appears.", 13, Ui.MUTED));
        LinearLayout line = null;
        for (int i = 0; i < 26; i++) {
            if (i % 7 == 0) {
                line = Ui.row(context);
                root.addView(line);
            }
            final int letter = i;
            tiles[i] = Ui.button(context, "", false, new View.OnClickListener() {
                @Override public void onClick(View v) { tap(letter); }
            });
            tiles[i].setTypeface(Typeface.MONOSPACE);
            tiles[i].setTextSize(13);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(context, 66), 1);
            p.setMargins(3, 3, 3, 3);
            line.addView(tiles[i], p);
        }
        for (int i = 26; i < 28; i++) line.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1));
        status = Ui.text(context, "", 14, Ui.BRASS);
        root.addView(status, Ui.full(context));
        preview = Ui.text(context, "", 17, Ui.TEXT);
        preview.setTypeface(Typeface.MONOSPACE);
        preview.setTextIsSelectable(true);
        LinearLayout card = Ui.card(context);
        card.addView(preview);
        root.addView(card, Ui.full(context));
        root.addView(Ui.button(context, "Reset to solver's key", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                System.arraycopy(original, 0, plain, 0, 26);
                chosen = -1;
                refresh();
            }
        }), Ui.full(context));
        refresh();
        return root;
    }

    private void tap(int i) {
        if (chosen < 0) chosen = i;
        else {
            char x = plain[i];
            plain[i] = plain[chosen];
            plain[chosen] = x;
            chosen = -1;
        }
        refresh();
    }

    private void refresh() {
        for (int i = 0; i < 26; i++) {
            tiles[i].setText((char) ('A' + i) + " " + counts[i] + "\n" + Character.toLowerCase(plain[i]));
            tiles[i].setBackground(Ui.round(context, i == chosen ? Ui.BRASS : Ui.FIELD));
            tiles[i].setTextColor(i == chosen ? Ui.BG : counts[i] == 0 ? Ui.MUTED : Ui.TEXT);
        }
        String r = reading();
        preview.setText(r);
        status.setText("Reads like English: " + Lang.confidence(r) + "%");
    }
}
