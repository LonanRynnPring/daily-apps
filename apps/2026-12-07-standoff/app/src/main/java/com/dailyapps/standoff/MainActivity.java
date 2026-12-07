package com.dailyapps.standoff;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

public class MainActivity extends Activity {
    private static final int BG = 0xFF0E1224, CARD = 0xFF1A2038, ACCENT = 0xFFFF5252, MUTED = 0xFFB8C0D8;

    private Store store;
    private GameView game;
    private float dp;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        store = new Store(this);
        showMenu();
    }

    private int d(int v) { return (int) (v * dp); }

    private GradientDrawable box(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusDp * dp);
        return g;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout.LayoutParams lp(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = d(top);
        return p;
    }

    private TextView bigButton(String s, int color, View.OnClickListener l) {
        TextView t = text(s, 20, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(box(color, 16));
        t.setPadding(d(16), d(20), d(16), d(20));
        t.setOnClickListener(l);
        return t;
    }

    private interface Sel { void on(int i); }

    private LinearLayout segmented(String[] labels, int selected, final Sel cb) {
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] tv = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            TextView t = text(labels[i], 15, Color.WHITE, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(d(8), d(12), d(8), d(12));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p.leftMargin = i == 0 ? 0 : d(6);
            t.setLayoutParams(p);
            tv[i] = t;
            row.addView(t);
        }
        applySel(tv, selected);
        for (int i = 0; i < tv.length; i++) {
            final int idx = i;
            tv[i].setOnClickListener(v -> {
                applySel(tv, idx);
                cb.on(idx);
            });
        }
        return row;
    }

    private void applySel(TextView[] tv, int sel) {
        for (int i = 0; i < tv.length; i++) {
            tv[i].setBackground(box(i == sel ? ACCENT : 0xFF2A3150, 10));
            tv[i].setTextColor(i == sel ? Color.WHITE : MUTED);
        }
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(box(CARD, 16));
        c.setPadding(d(16), d(14), d(16), d(16));
        return c;
    }

    private String secs(long ms) { return ms <= 0 ? "-" : String.format(Locale.US, "%.1f s", ms / 1000f); }

    private void showMenu() {
        game = null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(0);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(d(18), d(36), d(18), d(28));
        sv.addView(root);

        TextView title = text("STANDOFF", 38, Color.WHITE, true);
        title.setLetterSpacing(0.12f);
        root.addView(title);
        root.addView(text("A game of chicken for two thumbs. The phone buzzes harder and louder the longer you hold. Let go first and you lose.", 15, MUTED, false), lp(6));

        root.addView(bigButton("Duel  •  2 players", ACCENT, v -> startGame(0)), lp(22));
        root.addView(bigButton("Solo endurance", 0xFF3949AB, v -> startGame(1)), lp(10));

        LinearLayout set = card();
        root.addView(set, lp(18));
        set.addView(text("Buzz ramp-up", 14, MUTED, true));
        set.addView(segmented(new String[]{"Gentle 90s", "Normal 45s", "Brutal 20s"}, store.getInt("speed", 1),
                i -> store.putInt("speed", i)), lp(6));
        set.addView(text("Match length (duel)", 14, MUTED, true), lp(14));
        set.addView(segmented(new String[]{"1 round", "Best of 3", "Best of 5"}, store.getInt("bestof", 1),
                i -> store.putInt("bestof", i)), lp(6));
        set.addView(text("Mind games (random surges and lulls)", 14, MUTED, true), lp(14));
        set.addView(segmented(new String[]{"Off", "On"}, store.getBool("mind", true) ? 1 : 0,
                i -> store.putBool("mind", i == 1)), lp(6));
        set.addView(text("Vibration", 14, MUTED, true), lp(14));
        set.addView(segmented(new String[]{"Off", "On"}, store.getBool("vib", true) ? 1 : 0,
                i -> store.putBool("vib", i == 1)), lp(6));
        set.addView(text("Sound", 14, MUTED, true), lp(14));
        set.addView(segmented(new String[]{"Off", "On"}, store.getBool("snd", true) ? 1 : 0,
                i -> store.putBool("snd", i == 1)), lp(6));

        LinearLayout how = card();
        root.addView(how, lp(14));
        how.addView(text("How to play", 16, Color.WHITE, true));
        how.addView(text("Lay the phone flat between you. Blue sits at the bottom, Pink at the top (upside down for them). "
                + "Both players put a finger on their pad; when both are down a 3-2-1 countdown starts. "
                + "Then the buzz begins: gentle at first, then pitch, volume, shaking and vibration all climb. "
                + "The first player to lift their finger loses the round. Mind games adds sudden surges and fake-out lulls "
                + "to test your nerve. Solo mode just times how long you can take it.", 14, MUTED, false), lp(6));

        LinearLayout st = card();
        root.addView(st, lp(14));
        st.addView(text("Stats", 16, Color.WHITE, true));
        int rounds = store.getInt("rounds", 0);
        long total = store.getLong("totalMs", 0);
        String s = "Rounds played: " + rounds
                + "\nDuel wins: Blue " + store.getInt("winsBlue", 0) + "  •  Pink " + store.getInt("winsPink", 0)
                + "\nLongest duel hold: " + secs(store.getLong("longestDuel", 0))
                + "\nSolo best: " + secs(store.getLong("soloBest", 0))
                + "  (" + store.getInt("soloRuns", 0) + " runs)"
                + "\nTotal time held: " + String.format(Locale.US, "%.1f min", total / 60000f);
        st.addView(text(s, 14, MUTED, false), lp(6));
        TextView reset = text("Reset stats", 14, ACCENT, true);
        reset.setPadding(0, d(12), 0, 0);
        reset.setOnClickListener(v -> {
            store.resetStats();
            showMenu();
        });
        st.addView(reset);

        setContentView(sv);
    }

    private void startGame(int mode) {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        game = new GameView(this, store, mode, this::exitGame);
        setContentView(game);
    }

    private void exitGame() {
        if (game != null) game.shutdown();
        showMenu();
    }

    @Override
    public void onBackPressed() {
        if (game != null) exitGame();
        else super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (game != null) exitGame();
    }
}
