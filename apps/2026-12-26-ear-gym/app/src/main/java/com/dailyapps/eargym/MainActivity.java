package com.dailyapps.eargym;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Random;

public class MainActivity extends Activity {
    static final int BG = 0xFF14161C;
    static final int CARD = 0xFF1F232D;
    static final int ACCENT = 0xFFFFB454;
    static final int MUTED = 0xFF9AA3B2;
    static final int GOOD = 0xFF2E9E6B;
    static final int BAD = 0xFFC74B55;
    static final int BTN = 0xFF2C3240;

    static final String[] DIR_NAMES = {"Ascending", "Descending", "Together", "Mixed"};
    static final String[] CHORD_STYLES = {"Block", "Arpeggio", "Mixed"};
    static final String[] ROOT_NAMES = {"Random root", "Always C"};

    private Stats st;
    private FrameLayout host;
    private final Random rnd = new Random();
    private int screen = 0; // 0 home, 1 drill, 2 items, 3 stats

    // drill state
    private int mode;
    private int[] pool;
    private int cur = -1;
    private int last = -1;
    private int root = 60;
    private int style = 0;
    private boolean answered;
    private int qn, qc, streak, bestStreak;
    private ArrayList<double[]> lastEvents;
    private int guessItem = -1;
    private TextView headerInfo, feedback;
    private Button[] answerBtns;
    private Button nextBtn, guessBtn;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        st = new Stats(this);
        host = new FrameLayout(this);
        host.setBackgroundColor(BG);
        setContentView(host);
        showHome();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Synth.stop();
    }

    @Override
    public void onBackPressed() {
        if (screen == 0) {
            super.onBackPressed();
        } else {
            Synth.stop();
            showHome();
        }
    }

    // ---------- helpers ----------

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button button(String s, int color, int textColor) {
        Button bt = new Button(this);
        bt.setText(s);
        bt.setAllCaps(false);
        bt.setTextColor(textColor);
        bt.setTextSize(15);
        setBg(bt, color);
        bt.setMinHeight(dp(52));
        return bt;
    }

    private void setBg(View v, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(12));
        v.setBackground(g);
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(14), dp(16), dp(14));
        setBg(l, CARD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        l.setLayoutParams(lp);
        return l;
    }

    private LinearLayout.LayoutParams wrapParams(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(top), 0, 0);
        return lp;
    }

    private LinearLayout page() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(28), dp(16), dp(24));
        return l;
    }

    private void setScreen(LinearLayout content) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.addView(content);
        host.removeAllViews();
        host.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private int enabledCount(int m) {
        return Integer.bitCount(st.mask(m) & ((1 << Drill.count(m)) - 1));
    }

    // ---------- home ----------

    private void showHome() {
        screen = 0;
        LinearLayout p = page();
        p.addView(text("Ear Gym", 30, ACCENT, true));
        int ds = st.dayStreak();
        p.addView(text("Train your ear in a few minutes a day", 14, MUTED, false));
        TextView sum = text(st.total() + " answers logged  \u2022  " + ds + " day streak", 13, MUTED, false);
        sum.setPadding(0, dp(4), 0, dp(16));
        p.addView(sum);

        for (int m = 0; m < 3; m++) {
            final int mm = m;
            LinearLayout c = card();
            c.addView(text(Drill.MODE_TITLES[m], 20, Color.WHITE, true));
            c.addView(text(Drill.MODE_SUB[m], 13, MUTED, false));
            c.addView(text(enabledCount(m) + " of " + Drill.count(m) + " items active  \u2022  accuracy "
                    + accuracyText(m), 13, ACCENT, false), wrapParams(6));
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            Button go = button("Start", ACCENT, 0xFF1A1200);
            Button items = button("Choose items", BTN, Color.WHITE);
            LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            a.setMargins(0, 0, dp(6), 0);
            LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            b2.setMargins(dp(6), 0, 0, 0);
            row.addView(go, a);
            row.addView(items, b2);
            c.addView(row, wrapParams(10));
            go.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    startDrill(mm);
                }
            });
            items.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    showItems(mm);
                }
            });
            p.addView(c);
        }

        LinearLayout set = card();
        set.addView(text("Settings (tap to change)", 15, Color.WHITE, true));
        set.addView(cycler("Sound", Synth.TIMBRES, "timbre", 0), wrapParams(8));
        set.addView(cycler("Intervals play", DIR_NAMES, "dir", 0), wrapParams(6));
        set.addView(cycler("Chords play", CHORD_STYLES, "chord", 0), wrapParams(6));
        set.addView(cycler("Starting note", ROOT_NAMES, "root", 0), wrapParams(6));
        p.addView(set);

        Button stats = button("Progress & weak spots", BTN, Color.WHITE);
        stats.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showStats();
            }
        });
        p.addView(stats, wrapParams(0));
        setScreen(p);
    }

    private Button cycler(final String label, final String[] opts, final String key, int def) {
        final Button bt = button("", BTN, Color.WHITE);
        bt.setMinHeight(dp(44));
        bt.setText(label + ":  " + opts[Math.min(st.setting(key, def), opts.length - 1)]);
        bt.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                int n = (st.setting(key, 0) + 1) % opts.length;
                st.setSetting(key, n);
                bt.setText(label + ":  " + opts[n]);
            }
        });
        return bt;
    }

    private String accuracyText(int m) {
        int n = 0, c = 0;
        for (int i = 0; i < Drill.count(m); i++) {
            n += st.attempts(m, i);
            c += st.correct(m, i);
        }
        if (n == 0) return "--";
        return (100 * c / n) + "%";
    }

    // ---------- item chooser ----------

    private void showItems(final int m) {
        screen = 2;
        LinearLayout p = page();
        p.addView(text(Drill.MODE_TITLES[m] + ": choose items", 22, ACCENT, true));
        p.addView(text("Start with a few and add more as you improve. At least two must stay on.", 13, MUTED, false));
        LinearLayout list = card();
        list.setLayoutParams(wrapParams(14));
        final int n = Drill.count(m);
        for (int i = 0; i < n; i++) {
            final int idx = i;
            CheckBox cb = new CheckBox(this);
            cb.setText(Drill.NAMES[m][i]);
            cb.setTextColor(Color.WHITE);
            cb.setTextSize(16);
            cb.setMinHeight(dp(48));
            cb.setChecked((st.mask(m) & (1 << i)) != 0);
            cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton v, boolean on) {
                    int mask = st.mask(m);
                    int nm = on ? (mask | (1 << idx)) : (mask & ~(1 << idx));
                    if (Integer.bitCount(nm & ((1 << n) - 1)) < 2) {
                        v.setChecked(true);
                        return;
                    }
                    st.setMask(m, nm);
                }
            });
            list.addView(cb);
        }
        p.addView(list);
        Button done = button("Done", ACCENT, 0xFF1A1200);
        done.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showHome();
            }
        });
        p.addView(done, wrapParams(0));
        setScreen(p);
    }

    // ---------- drill ----------

    private void startDrill(int m) {
        mode = m;
        int mask = st.mask(m);
        ArrayList<Integer> l = new ArrayList<Integer>();
        for (int i = 0; i < Drill.count(m); i++) {
            if ((mask & (1 << i)) != 0) l.add(i);
        }
        pool = new int[l.size()];
        for (int i = 0; i < pool.length; i++) pool[i] = l.get(i);
        qn = 0;
        qc = 0;
        streak = 0;
        bestStreak = 0;
        cur = -1;
        last = -1;
        st.touchDay();
        showDrill();
        nextQuestion();
    }

    private void showDrill() {
        screen = 1;
        LinearLayout p = page();
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(Drill.MODE_TITLES[mode], 20, ACCENT, true);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button end = button("Finish", BTN, Color.WHITE);
        end.setMinHeight(dp(40));
        end.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finishSession();
            }
        });
        top.addView(end, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        p.addView(top);

        headerInfo = text("", 13, MUTED, false);
        headerInfo.setPadding(0, dp(4), 0, dp(10));
        p.addView(headerInfo);

        Button replay = button("\u25B6  Play again", ACCENT, 0xFF1A1200);
        replay.setTextSize(18);
        replay.setMinHeight(dp(64));
        replay.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (lastEvents != null) Synth.play(lastEvents, st.setting("timbre", 0));
            }
        });
        p.addView(replay, wrapParams(0));

        feedback = text("What do you hear?", 15, Color.WHITE, false);
        feedback.setGravity(Gravity.CENTER);
        feedback.setMinHeight(dp(64));
        feedback.setPadding(0, dp(10), 0, dp(10));
        p.addView(feedback);

        answerBtns = new Button[pool.length];
        int cols = mode == 0 ? 3 : 2;
        LinearLayout row = null;
        for (int i = 0; i < pool.length; i++) {
            if (i % cols == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                p.addView(row, wrapParams(6));
            }
            final int pos = i;
            Button bt = button(Drill.NAMES[mode][pool[i]], BTN, Color.WHITE);
            bt.setTextSize(14);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(3), 0, dp(3), 0);
            row.addView(bt, lp);
            bt.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    answer(pos);
                }
            });
            answerBtns[i] = bt;
        }
        // pad the last row so buttons keep an equal width
        if (row != null) {
            int rem = pool.length % cols;
            if (rem != 0) {
                for (int k = rem; k < cols; k++) {
                    View sp = new View(this);
                    row.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
                }
            }
        }

        guessBtn = button("Hear what you chose", BTN, Color.WHITE);
        guessBtn.setVisibility(View.GONE);
        guessBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (guessItem >= 0) {
                    Synth.play(Drill.build(mode, guessItem, root, style), st.setting("timbre", 0));
                }
            }
        });
        p.addView(guessBtn, wrapParams(14));

        nextBtn = button("Next  \u203A", GOOD, Color.WHITE);
        nextBtn.setVisibility(View.GONE);
        nextBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                nextQuestion();
            }
        });
        p.addView(nextBtn, wrapParams(8));
        setScreen(p);
        updateHeader();
    }

    private void updateHeader() {
        String s = "Question " + (answered ? qn : qn + 1) + "  \u2022  " + qc + " correct  \u2022  streak " + streak;
        headerInfo.setText(s);
    }

    private int pickItem() {
        if (pool.length == 1) return pool[0];
        double[] w = new double[pool.length];
        double sum = 0;
        for (int i = 0; i < pool.length; i++) {
            int n = st.attempts(mode, pool[i]);
            int c = st.correct(mode, pool[i]);
            double acc = (c + 1.0) / (n + 2.0);
            w[i] = 1.0 + 3.0 * (1.0 - acc);
            if (pool[i] == last) w[i] = 0;
            sum += w[i];
        }
        double r = rnd.nextDouble() * sum;
        for (int i = 0; i < pool.length; i++) {
            r -= w[i];
            if (r <= 0 && w[i] > 0) return pool[i];
        }
        return pool[pool.length - 1];
    }

    private void nextQuestion() {
        answered = false;
        guessItem = -1;
        cur = pickItem();
        last = cur;
        if (st.setting("root", 0) == 1) {
            root = 60;
        } else {
            root = 50 + rnd.nextInt(13);
        }
        if (mode == 0) {
            int d = st.setting("dir", 0);
            style = d == 3 ? rnd.nextInt(3) : d;
            if (style != 2 && d == 3 && rnd.nextInt(4) == 0) style = 2;
            // a descending octave or harmonic stay valid; keep the low note audible
            if (style == 1) root += 5;
        } else if (mode == 1) {
            int c = st.setting("chord", 0);
            style = c == 2 ? rnd.nextInt(2) : c;
        } else {
            style = 0;
        }
        lastEvents = Drill.build(mode, cur, root, style);
        for (int i = 0; i < answerBtns.length; i++) {
            setBg(answerBtns[i], BTN);
            answerBtns[i].setEnabled(true);
        }
        feedback.setTextColor(Color.WHITE);
        feedback.setText("What do you hear?");
        nextBtn.setVisibility(View.GONE);
        guessBtn.setVisibility(View.GONE);
        updateHeader();
        Synth.play(lastEvents, st.setting("timbre", 0));
    }

    private void answer(int pos) {
        if (answered) return;
        answered = true;
        int guess = pool[pos];
        guessItem = guess;
        st.record(mode, cur, guess);
        qn++;
        boolean ok = guess == cur;
        if (ok) {
            qc++;
            streak++;
            if (streak > bestStreak) bestStreak = streak;
        } else {
            streak = 0;
        }
        for (int i = 0; i < pool.length; i++) {
            answerBtns[i].setEnabled(false);
            if (pool[i] == cur) setBg(answerBtns[i], GOOD);
            else if (i == pos) setBg(answerBtns[i], BAD);
        }
        String hint = Drill.HINTS[mode][cur];
        if (ok) {
            feedback.setTextColor(0xFF7BE0A8);
            feedback.setText("Correct: " + Drill.NAMES[mode][cur] + "\n" + hint);
        } else {
            feedback.setTextColor(0xFFFF8C94);
            feedback.setText("It was " + Drill.NAMES[mode][cur] + " (you chose " + Drill.NAMES[mode][guess] + ")\n" + hint);
            guessBtn.setVisibility(View.VISIBLE);
        }
        nextBtn.setVisibility(View.VISIBLE);
        updateHeader();
    }

    private void finishSession() {
        Synth.stop();
        if (qn == 0) {
            showHome();
            return;
        }
        LinearLayout p = page();
        p.addView(text("Session complete", 26, ACCENT, true));
        LinearLayout c = card();
        c.setLayoutParams(wrapParams(14));
        c.addView(text(qc + " / " + qn + " correct  (" + (100 * qc / qn) + "%)", 22, Color.WHITE, true));
        c.addView(text("Best streak: " + bestStreak, 15, MUTED, false), wrapParams(6));
        String weak = weakestText(mode);
        if (weak != null) c.addView(text(weak, 14, Color.WHITE, false), wrapParams(10));
        p.addView(c);
        Button again = button("Another session", ACCENT, 0xFF1A1200);
        again.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startDrill(mode);
            }
        });
        p.addView(again, wrapParams(0));
        Button home = button("Home", BTN, Color.WHITE);
        home.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showHome();
            }
        });
        p.addView(home, wrapParams(8));
        screen = 0;
        setScreen(p);
    }

    private String weakestText(int m) {
        int worst = -1;
        double wa = 2;
        for (int i = 0; i < Drill.count(m); i++) {
            int n = st.attempts(m, i);
            if (n < 3) continue;
            double a = (double) st.correct(m, i) / n;
            if (a < wa) {
                wa = a;
                worst = i;
            }
        }
        if (worst < 0 || wa >= 0.9) return null;
        return "Weakest spot overall: " + Drill.NAMES[m][worst] + " (" + (int) (wa * 100) + "% over "
                + st.attempts(m, worst) + " tries). The drill will now serve it more often.";
    }

    // ---------- stats ----------

    private void showStats() {
        screen = 3;
        LinearLayout p = page();
        p.addView(text("Progress", 26, ACCENT, true));
        p.addView(text("Bars show accuracy per item. Weak items come up more often in drills.", 13, MUTED, false));
        for (int m = 0; m < 3; m++) {
            LinearLayout c = card();
            c.setLayoutParams(wrapParams(14));
            c.addView(text(Drill.MODE_TITLES[m] + "  \u2022  " + accuracyText(m), 17, Color.WHITE, true));
            for (int i = 0; i < Drill.count(m); i++) {
                c.addView(new BarView(this, m, i), new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
            }
            p.addView(c);
        }
        Button reset = button("Reset all progress", BTN, 0xFFFF8C94);
        reset.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Reset progress?")
                        .setMessage("This clears every score and your day streak.")
                        .setPositiveButton("Reset", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                st.resetAll();
                                showStats();
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        });
        p.addView(reset, wrapParams(0));
        Button back = button("Back", ACCENT, 0xFF1A1200);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showHome();
            }
        });
        p.addView(back, wrapParams(8));
        setScreen(p);
    }

    private class BarView extends View {
        private final int m, item;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        BarView(Activity a, int m, int item) {
            super(a);
            this.m = m;
            this.item = item;
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth();
            int n = st.attempts(m, item);
            int ok = st.correct(m, item);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setTextSize(dp(13));
            c.drawText(Drill.NAMES[m][item], 0, dp(14), paint);
            paint.setColor(MUTED);
            paint.setTextSize(dp(11));
            String right = n == 0 ? "no data" : (100 * ok / n) + "%  (" + n + ")";
            c.drawText(right, w - paint.measureText(right), dp(14), paint);
            // bar
            r.set(0, dp(20), w, dp(28));
            paint.setColor(0xFF2C3240);
            c.drawRoundRect(r, dp(4), dp(4), paint);
            if (n > 0) {
                float f = (float) ok / n;
                r.set(0, dp(20), Math.max(dp(6), w * f), dp(28));
                paint.setColor(f > 0.8f ? GOOD : (f > 0.5f ? ACCENT : BAD));
                c.drawRoundRect(r, dp(4), dp(4), paint);
            }
            // most common confusion
            int bestG = -1, bestC = 0;
            for (int g = 0; g < Drill.count(m); g++) {
                if (g == item) continue;
                int x = st.confusion(m, item, g);
                if (x > bestC) {
                    bestC = x;
                    bestG = g;
                }
            }
            if (bestG >= 0) {
                paint.setColor(0xFFFF8C94);
                paint.setTextSize(dp(10));
                c.drawText("often heard as " + Drill.NAMES[m][bestG] + " (" + bestC + "x)", 0, dp(40), paint);
            }
        }
    }
}
