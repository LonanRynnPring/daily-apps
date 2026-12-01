package com.dailyapps.lightmeter;

import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/** ND filter maths, film reciprocity correction and a bulb exposure countdown. */
final class NdPage {
    static final int[] STOPS = {1, 2, 3, 6, 10, 15};
    static final String[] STOP_NAMES = {"ND2\n1 stop", "ND4\n2 stops", "ND8\n3 stops", "ND64\n6 stops", "ND1000\n10 stops", "ND32k\n15 stops"};

    private final MainActivity a;
    private final ScrollView root;
    private final Stepper baseSt;
    private final Button[] chips = new Button[STOPS.length];
    private final TextView totalText, resultText, corrText, tableText;
    private final Button filmBtn, startBtn;
    private final RingView ring;

    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean running;
    private long leadEnd, endAt, totalMs;
    private int lastBeep;
    private boolean opened;

    NdPage(MainActivity act) {
        a = act;
        root = new ScrollView(a);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 14);
        col.setPadding(pad, Ui.dp(a, 4), pad, pad);
        root.addView(col);

        LinearLayout c1 = Ui.card(a);
        c1.addView(Ui.heading(a, "Metered exposure (no filter)"));
        baseSt = new Stepper(a, "Shutter", dir -> {
            int i = Exposure.nearestSh(a.ndBase, true);
            i = Exposure.step(i, dir, Exposure.SH_LABELS.length, a.thirds);
            a.ndBase = Exposure.shValue(i);
            refresh();
        });
        baseSt.onTap = () -> a.pickFrom("Metered shutter", Exposure.SH_LABELS,
                Exposure.nearestSh(a.ndBase, true), w -> { a.ndBase = Exposure.shValue(w); refresh(); });
        c1.addView(baseSt, Ui.matchWrap(a, 2));
        Button useMeter = Ui.button(a, "Use current meter reading", false);
        useMeter.setOnClickListener(v -> {
            if (Double.isNaN(a.meter.curShutter)) {
                Toast.makeText(a, "No meter reading yet", Toast.LENGTH_SHORT).show();
                return;
            }
            a.ndBase = a.meter.curShutter;
            refresh();
        });
        c1.addView(useMeter, Ui.matchWrap(a, 8));
        col.addView(c1, Ui.matchWrap(a, 4));

        LinearLayout c2 = Ui.card(a);
        c2.addView(Ui.heading(a, "Filters (tap to stack)"));
        LinearLayout r1 = Ui.row(a), r2 = Ui.row(a);
        for (int i = 0; i < STOPS.length; i++) {
            final int bit = i;
            Button b = Ui.button(a, STOP_NAMES[i], false);
            b.setTextSize(13);
            b.setOnClickListener(v -> { a.ndMask ^= (1 << bit); a.buzz(10); refresh(); });
            chips[i] = b;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(a, 60), 1f);
            lp.leftMargin = Ui.dp(a, 3); lp.rightMargin = Ui.dp(a, 3);
            (i < 3 ? r1 : r2).addView(b, lp);
        }
        c2.addView(r1);
        c2.addView(r2, Ui.matchWrap(a, 6));
        totalText = Ui.text(a, "", 14, Ui.TEXT);
        c2.addView(totalText, Ui.matchWrap(a, 8));
        c2.addView(Ui.text(a, "Film (reciprocity failure)", 13, Ui.DIM), Ui.matchWrap(a, 10));
        filmBtn = Ui.button(a, "", false);
        filmBtn.setOnClickListener(v -> a.pickFrom("Film stock", Exposure.filmNames(), a.filmIdx,
                w -> { a.filmIdx = w; refresh(); }));
        c2.addView(filmBtn, Ui.matchWrap(a, 4));
        col.addView(c2, Ui.matchWrap(a, 12));

        LinearLayout c3 = Ui.card(a);
        c3.addView(Ui.heading(a, "Exposure"));
        resultText = Ui.text(a, "", 30, Ui.TEXT);
        resultText.setTypeface(Typeface.DEFAULT_BOLD);
        corrText = Ui.text(a, "", 13, Ui.DIM);
        c3.addView(resultText);
        c3.addView(corrText);
        ring = new RingView(a);
        c3.addView(ring, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 220)));
        startBtn = Ui.button(a, "Start bulb timer", true);
        startBtn.setOnClickListener(v -> { if (running) stop(true); else start(); });
        c3.addView(startBtn, Ui.matchWrap(a, 8));
        c3.addView(Ui.text(a, "3-2-1 beeps, a buzz when to open the shutter, beeps over the last 5 seconds and a long buzz to close.", 12, Ui.DIM), Ui.matchWrap(a, 6));
        col.addView(c3, Ui.matchWrap(a, 12));

        LinearLayout c4 = Ui.card(a);
        c4.addView(Ui.heading(a, "Quick table for this reading"));
        tableText = Ui.text(a, "", 14, Ui.TEXT);
        tableText.setTypeface(Typeface.MONOSPACE);
        c4.addView(tableText);
        c4.addView(Ui.text(a, "Reciprocity factors are approximate published values. Bracket long exposures (+1 stop) to be safe.", 12, Ui.DIM), Ui.matchWrap(a, 8));
        col.addView(c4, Ui.matchWrap(a, 12));
    }

    View view() { return root; }

    private int totalStops() {
        int s = 0;
        for (int i = 0; i < STOPS.length; i++) if ((a.ndMask & (1 << i)) != 0) s += STOPS[i];
        return s;
    }

    private double correctedTime() {
        double tm = a.ndBase * Math.pow(2, totalStops());
        return Exposure.FILMS[a.filmIdx].correct(tm);
    }

    void refresh() {
        int si = Exposure.nearestSh(a.ndBase, true);
        boolean exact = Math.abs(Exposure.log2(Exposure.shValue(si) / a.ndBase)) < 0.02;
        baseSt.setValue(exact ? Exposure.SH_LABELS[si] : Exposure.formatTime(a.ndBase));
        for (int i = 0; i < STOPS.length; i++) Ui.setSelected(a, chips[i], (a.ndMask & (1 << i)) != 0);
        int total = totalStops();
        totalText.setText(total == 0 ? "No filter" : "Total: " + total + " stops  (×" + String.format(Locale.US, "%,d", 1L << total) + " light reduction)");
        Exposure.Film film = Exposure.FILMS[a.filmIdx];
        filmBtn.setText(film.name);

        double tm = a.ndBase * Math.pow(2, total);
        double tc = film.correct(tm);
        resultText.setText(Exposure.formatTime(tc));
        if (tc > tm * 1.01) {
            corrText.setText("Metered with filters: " + Exposure.formatTime(tm) + "  →  +"
                    + Exposure.fmt1(Exposure.log2(tc / tm)) + " stops for " + film.name);
        } else if (tm < 1) {
            corrText.setText("Short enough to set on the camera's shutter dial.");
        } else {
            corrText.setText(tm > 30 ? "Set the camera to Bulb and use the timer below." : "Set on the camera, or use Bulb with the timer.");
        }

        StringBuilder sb = new StringBuilder();
        int[] rows = {0, 3, 6, 10, 13, 15};
        for (int s : rows) {
            double m = a.ndBase * Math.pow(2, s);
            double c = film.correct(m);
            sb.append(String.format(Locale.US, "%2d stops  %-9s", s, Exposure.formatTime(m)));
            if (c > m * 1.01) sb.append("→ ").append(Exposure.formatTime(c));
            sb.append('\n');
        }
        tableText.setText(sb.toString().trim());
        if (!running) idleRing(tc);
    }

    private void idleRing(double tc) {
        ring.set(0f, Exposure.formatTime(tc), "ready", Ui.ACCENT);
        startBtn.setText("Start bulb timer");
    }

    private void start() {
        double tc = correctedTime();
        if (tc < 1) {
            Toast.makeText(a, "Under a second – use the camera's own shutter", Toast.LENGTH_SHORT).show();
            return;
        }
        if (tc > 6 * 3600) {
            Toast.makeText(a, "Over 6 hours – that's beyond this timer", Toast.LENGTH_SHORT).show();
            return;
        }
        running = true;
        opened = false;
        totalMs = Math.round(tc * 1000);
        long now = SystemClock.elapsedRealtime();
        leadEnd = now + 3000;
        endAt = leadEnd + totalMs;
        lastBeep = 99;
        a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        startBtn.setText("Stop");
        h.post(tick);
    }

    void stop(boolean byUser) {
        if (!running) return;
        running = false;
        h.removeCallbacks(tick);
        a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (byUser) idleRing(correctedTime());
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            long now = SystemClock.elapsedRealtime();
            if (now < leadEnd) {
                int sec = (int) Math.ceil((leadEnd - now) / 1000.0);
                if (sec != lastBeep) { lastBeep = sec; a.beep(80, false); }
                ring.set(0f, String.valueOf(sec), "get ready", Ui.DIM);
                h.postDelayed(this, 50);
                return;
            }
            if (!opened) {
                opened = true;
                lastBeep = 99;
                a.beep(250, true);
                a.buzz(250);
            }
            long left = endAt - now;
            if (left <= 0) {
                running = false;
                a.beep(900, true);
                a.buzz(900);
                a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                ring.set(1f, "Close!", "exposure complete", Ui.GREEN);
                startBtn.setText("Start bulb timer");
                return;
            }
            int sec = (int) Math.ceil(left / 1000.0);
            if (sec <= 5 && sec != lastBeep) { lastBeep = sec; a.beep(100, false); }
            float frac = 1f - left / (float) totalMs;
            ring.set(frac, Exposure.formatTime(left / 1000.0 < 1 ? 1 : Math.ceil(left / 1000.0)), "shutter open", Ui.RED);
            h.postDelayed(this, 50);
        }
    };
}
