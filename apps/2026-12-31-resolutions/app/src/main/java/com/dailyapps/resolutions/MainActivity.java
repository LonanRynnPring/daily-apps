package com.dailyapps.resolutions;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class MainActivity extends Activity {
    static final int BG = 0xFF14161C;
    static final int CARD = 0xFF1F232C;
    static final int FIELD = 0xFF2C323E;
    static final int TXT = 0xFFEDEFF4;
    static final int DIM = 0xFF8C94A3;
    static final int GOOD = 0xFF66BB6A;
    static final int WARN = 0xFFFFB74D;
    static final int DARKTXT = 0xFF10141A;
    static final int[] PALETTE = {0xFF4DD0C4, 0xFFFFB74D, 0xFFFF7A9A, 0xFF9C8CFF, 0xFF66BB6A, 0xFF5CA8FF, 0xFFFF8A5C, 0xFFE0C84D};

    static final String[][] IDEAS = {
            {"Read 12 books", "1", "12"},
            {"Exercise 3 times a week", "3", "3"},
            {"Call family once a month", "2", "1"},
            {"Cook a new recipe every week", "3", "1"},
            {"Run a 10k", "0", "1"},
            {"Visit 6 new places", "1", "6"},
            {"Write a letter to a friend each month", "2", "1"},
            {"Learn to play a song", "0", "1"},
            {"Drink more water", "4", "0"},
            {"Be kinder to myself", "4", "0"}
    };

    private SharedPreferences prefs;
    private final List<Resolution> list = new ArrayList<Resolution>();
    private int selYear;
    private int screen = 0; // 0 list, 1 detail, 2 form
    private long selId = -1;
    private Resolution draft;
    private boolean draftIsNew;
    private boolean showArchived = false;

    private LinearLayout content;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("resolutions", MODE_PRIVATE);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        selYear = Resolution.yearOf(Resolution.today());
        load();
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(8), 0, dp(40));
        scroll.addView(content);
        setContentView(scroll);
        render();
    }

    @Override
    public void onBackPressed() {
        if (screen != 0) {
            screen = 0;
            render();
            scroll.scrollTo(0, 0);
        } else {
            super.onBackPressed();
        }
    }

    // ------------------------------------------------------------ storage

    private void load() {
        list.clear();
        String s = prefs.getString("list", "");
        if (s.length() > 0) {
            for (String line : s.split("\n")) {
                Resolution r = Resolution.parse(line);
                if (r != null) list.add(r);
            }
        }
    }

    private void save() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(list.get(i).serialize());
        }
        prefs.edit().putString("list", sb.toString()).apply();
    }

    private Resolution find(long id) {
        for (Resolution r : list) if (r.id == id) return r;
        return null;
    }

    // ------------------------------------------------------------ ui helpers

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private TextView bold(String s, float sp, int color) {
        TextView t = text(s, sp, color);
        t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(14));
        l.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(12), dp(6), dp(12), dp(6));
        content.addView(l, lp);
        return l;
    }

    private Button btn(String s, int color, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(14);
        boolean light = color != FIELD && color != 0xFF5A2D35;
        b.setTextColor(light ? DARKTXT : TXT);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(10));
        b.setBackground(g);
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setMinHeight(0);
        b.setMinimumHeight(dp(46));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout rowOf(View... vs) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (View v : vs) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(3), dp(4), dp(3), dp(4));
            r.addView(v, lp);
        }
        return r;
    }

    private EditText edit(String hint, String value, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setInputType(type);
        e.setTextColor(TXT);
        e.setHintTextColor(0xFF6B7380);
        e.setTextSize(16);
        GradientDrawable g = new GradientDrawable();
        g.setColor(FIELD);
        g.setCornerRadius(dp(8));
        e.setBackground(g);
        e.setPadding(dp(10), dp(10), dp(10), dp(10));
        return e;
    }

    private View progressBar(float frac, int color) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF2C323E);
        g.setCornerRadius(dp(5));
        bar.setBackground(g);
        View fill = new View(this);
        GradientDrawable f = new GradientDrawable();
        f.setColor(color);
        f.setCornerRadius(dp(5));
        fill.setBackground(f);
        float fr = Math.max(0f, Math.min(1f, frac));
        bar.addView(fill, new LinearLayout.LayoutParams(0, dp(10), fr));
        bar.addView(new View(this), new LinearLayout.LayoutParams(0, dp(10), 1f - fr));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10));
        lp.setMargins(0, dp(8), 0, dp(4));
        bar.setLayoutParams(lp);
        return bar;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int statusColor(Resolution.Status s) {
        return s.level == 0 ? GOOD : (s.level == 1 ? WARN : DIM);
    }

    private String dateStr(int day) {
        SimpleDateFormat f = new SimpleDateFormat("EEE d MMM yyyy", Locale.getDefault());
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(day * 86400000L));
    }

    private void go(int s) {
        screen = s;
        render();
        scroll.scrollTo(0, 0);
    }

    private void render() {
        content.removeAllViews();
        if (screen == 0) listScreen();
        else if (screen == 1) detailScreen();
        else formScreen();
    }

    // ------------------------------------------------------------ list screen

    private void listScreen() {
        final int today = Resolution.today();
        int cy = Resolution.yearOf(today);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(12), dp(4), dp(12), dp(4));
        Button prev = btn("<", FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selYear--;
                render();
            }
        });
        Button next = btn(">", FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selYear++;
                render();
            }
        });
        TextView title = bold("Resolutions " + selYear, 24, TXT);
        title.setGravity(Gravity.CENTER);
        top.addView(prev, new LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT));
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(next, new LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(top);

        List<Resolution> active = new ArrayList<Resolution>();
        List<Resolution> arch = new ArrayList<Resolution>();
        for (Resolution r : list) {
            if (r.year != selYear) continue;
            if (r.archived) arch.add(r);
            else active.add(r);
        }
        int good = 0, behind = 0;
        for (Resolution r : active) {
            Resolution.Status s = r.status(today);
            if (s.level == 0) good++;
            else if (s.level == 1) behind++;
        }
        String sum;
        if (active.isEmpty()) sum = selYear == cy ? "A fresh start. What do you want this year to hold?" : "Nothing set for " + selYear + " yet.";
        else sum = active.size() + " resolution" + (active.size() == 1 ? "" : "s") + "  \u00b7  " + good + " on track  \u00b7  " + behind + " behind";
        TextView st = text(sum, 14, DIM);
        st.setGravity(Gravity.CENTER);
        st.setPadding(dp(12), 0, dp(12), dp(6));
        content.addView(st);

        LinearLayout addRow = rowOf(btn("+ New resolution", 0xFF4DD0C4, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startForm(null);
            }
        }));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.setMargins(dp(9), 0, dp(9), 0);
        content.addView(addRow, alp);

        if (active.isEmpty()) {
            LinearLayout c = card();
            c.addView(bold("Need ideas?", 16, TXT));
            for (final String[] idea : IDEAS) {
                Button b = btn(idea[0], FIELD, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Resolution d = new Resolution();
                        d.title = idea[0];
                        d.type = Integer.parseInt(idea[1]);
                        d.target = Integer.parseInt(idea[2]);
                        startForm(d);
                    }
                });
                b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, dp(4), 0, 0);
                c.addView(b, lp);
            }
        }

        for (Resolution r : active) addRowCard(r, today, cy);

        if (!arch.isEmpty()) {
            Button tg = btn((showArchived ? "Hide" : "Show") + " archived (" + arch.size() + ")", FIELD, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showArchived = !showArchived;
                    render();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(15), dp(10), dp(15), dp(4));
            content.addView(tg, lp);
            if (showArchived) for (Resolution r : arch) addRowCard(r, today, cy);
        }
    }

    private void addRowCard(final Resolution r, final int today, int cy) {
        Resolution.Status s = r.status(today);
        LinearLayout c = card();
        if (r.archived) c.setAlpha(0.55f);
        c.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selId = r.id;
                go(1);
            }
        });
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(PALETTE[Math.abs(r.color) % PALETTE.length]);
        dot.setBackground(g);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(12), dp(12));
        dlp.setMargins(0, 0, dp(10), 0);
        head.addView(dot, dlp);
        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.addView(bold(r.title, 17, TXT));
        tx.addView(text(r.typeLabel(), 12, DIM));
        head.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!r.archived && r.year == cy) {
            String label;
            boolean undo = false;
            if (r.type == Resolution.ONCE) {
                if (r.isDone()) {
                    label = "Undo";
                    undo = true;
                } else label = "Done";
            } else label = "+1";
            final boolean doUndo = undo;
            Button q = btn(label, doUndo ? FIELD : PALETTE[Math.abs(r.color) % PALETTE.length], new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (doUndo) {
                        r.days.clear();
                    } else {
                        r.days.add(today);
                        Collections.sort(r.days);
                    }
                    save();
                    render();
                }
            });
            head.addView(q, new LinearLayout.LayoutParams(dp(72), ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        c.addView(head);
        if (s.frac >= 0) c.addView(progressBar(s.frac, PALETTE[Math.abs(r.color) % PALETTE.length]));
        c.addView(text(s.text, 13, statusColor(s)));
    }

    // ------------------------------------------------------------ detail screen

    private void detailScreen() {
        final Resolution r = find(selId);
        if (r == null) {
            screen = 0;
            listScreen();
            return;
        }
        final int today = Resolution.today();
        int cy = Resolution.yearOf(today);
        final int col = PALETTE[Math.abs(r.color) % PALETTE.length];
        Resolution.Status s = r.status(today);

        content.addView(rowOfMargin(btn("< All resolutions", FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                go(0);
            }
        })));

        LinearLayout c = card();
        c.addView(bold(r.title, 22, TXT));
        c.addView(text(r.typeLabel() + (r.archived ? "  (archived)" : ""), 13, DIM));
        if (s.frac >= 0) c.addView(progressBar(s.frac, col));
        TextView stt = text(s.text, 15, statusColor(s));
        c.addView(stt);
        int streak = r.streak(today);
        if (streak > 0 && r.type != Resolution.ONCE) {
            String unit = r.type == Resolution.MONTH ? (streak == 1 ? "month" : "months")
                    : (r.type == Resolution.WEEK ? (streak == 1 ? "week" : "weeks") : (streak == 1 ? "day" : "days"));
            TextView sk = text("Streak: " + streak + " " + unit + " in a row", 13, DIM);
            sk.setPadding(0, dp(2), 0, 0);
            c.addView(sk);
        }

        if (!r.archived && r.year == cy) {
            String main;
            if (r.type == Resolution.ONCE) main = r.isDone() ? "Done - log again" : "Mark as done";
            else main = "Check in today";
            Button b1 = btn(main, col, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    r.days.add(today);
                    Collections.sort(r.days);
                    save();
                    toast("Logged");
                    render();
                }
            });
            Button b2 = btn("Pick a day", FIELD, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pickDay(r);
                }
            });
            LinearLayout rr = rowOf(b1, b2);
            c.addView(rr);
        } else if (!r.archived) {
            c.addView(rowOf(btn("Log a day", FIELD, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pickDay(r);
                }
            })));
        }

        // chart
        LinearLayout ch = card();
        BarsView bv = new BarsView(this);
        bv.color = col;
        if (r.type == Resolution.WEEK) {
            ch.addView(bold("Last 12 weeks", 15, TXT));
            int anchor = r.year == cy ? today : Resolution.epoch(r.year, 11, 31);
            int ws0 = Resolution.weekStart(anchor);
            float[] vals = new float[12];
            String[] labs = new String[12];
            for (int i = 0; i < 12; i++) {
                int ws = ws0 - 7 * (11 - i);
                vals[i] = r.countWeek(ws);
                labs[i] = Resolution.domOf(ws) + "/" + (Resolution.monthOf(ws) + 1);
            }
            bv.vals = vals;
            bv.labels = labs;
            bv.target = r.target;
            bv.current = 11;
        } else {
            ch.addView(bold("Month by month", 15, TXT));
            float[] vals = new float[12];
            String[] labs = {"J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D"};
            for (int m = 0; m < 12; m++) {
                vals[m] = r.type == Resolution.OPEN ? countOpenMonth(r, m) : r.countMonth(r.year, m);
            }
            bv.vals = vals;
            bv.labels = labs;
            bv.target = r.type == Resolution.MONTH ? r.target : 0;
            bv.current = r.year == cy ? Resolution.monthOf(today) : -1;
        }
        ch.addView(bv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(150)));
        if (r.type == Resolution.MONTH) ch.addView(text("Dashed line = your monthly target. Faded bars missed it.", 12, DIM));
        if (r.type == Resolution.WEEK) ch.addView(text("Dashed line = your weekly target. Faded bars missed it.", 12, DIM));

        // history
        LinearLayout hi = card();
        hi.addView(bold("History (" + r.days.size() + ")", 15, TXT));
        if (r.days.isEmpty()) hi.addView(text("Nothing logged yet.", 13, DIM));
        int shown = 0;
        for (int i = r.days.size() - 1; i >= 0 && shown < 20; i--, shown++) {
            final int day = r.days.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView d = text(dateStr(day), 14, TXT);
            row.addView(d, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView x = text("remove", 13, 0xFFFF8A8A);
            x.setPadding(dp(10), dp(10), 0, dp(10));
            x.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    r.days.remove(Integer.valueOf(day));
                    save();
                    render();
                }
            });
            row.addView(x);
            hi.addView(row);
        }
        if (r.days.size() > 20) hi.addView(text("Showing the latest 20.", 12, DIM));

        if (r.note.length() > 0) {
            LinearLayout nc = card();
            nc.addView(bold("Why it matters", 15, TXT));
            nc.addView(text(r.note, 14, TXT));
        }

        LinearLayout ac = card();
        ac.addView(rowOf(
                btn("Edit", col, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startForm(r);
                    }
                }),
                btn(r.archived ? "Restore" : "Archive", FIELD, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        r.archived = !r.archived;
                        save();
                        render();
                    }
                })));
        ac.addView(rowOf(
                btn("Carry to " + (r.year + 1), FIELD, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Resolution n = r.copy();
                        n.id = System.currentTimeMillis();
                        n.year = r.year + 1;
                        n.days = new ArrayList<Integer>();
                        n.archived = false;
                        list.add(n);
                        save();
                        toast("Copied to " + n.year + " with a clean slate");
                    }
                }),
                btn("Delete", 0xFF5A2D35, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        new AlertDialog.Builder(MainActivity.this).setTitle("Delete this resolution?")
                                .setMessage("Its whole history will be lost. Archive it instead to keep the record.")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        list.remove(r);
                                        save();
                                        go(0);
                                    }
                                }).show();
                    }
                })));
    }

    private int countOpenMonth(Resolution r, int m) {
        int n = 0;
        for (int d : r.days) {
            if (Resolution.yearOf(d) == r.year && Resolution.monthOf(d) == m) n++;
        }
        return n;
    }

    private View rowOfMargin(View v) {
        LinearLayout r = rowOf(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(9), 0, dp(9), 0);
        r.setLayoutParams(lp);
        return r;
    }

    private void pickDay(final Resolution r) {
        Calendar c = Calendar.getInstance();
        new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker view, int y, int m, int d) {
                int day = Resolution.epoch(y, m, d);
                if (day > Resolution.today()) {
                    toast("That day hasn't happened yet");
                    return;
                }
                r.days.add(day);
                Collections.sort(r.days);
                save();
                toast("Logged " + dateStr(day));
                render();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    // ------------------------------------------------------------ form screen

    private void startForm(Resolution existing) {
        if (existing != null && existing.id != 0) {
            draft = existing.copy();
            draftIsNew = false;
        } else {
            draft = existing != null ? existing : new Resolution();
            draft.year = selYear;
            draft.color = list.size() % PALETTE.length;
            draftIsNew = true;
        }
        go(2);
    }

    private void formScreen() {
        final EditText title;
        final EditText target;
        final EditText note;
        LinearLayout c = card();
        c.addView(bold(draftIsNew ? "New resolution" : "Edit resolution", 20, TXT));
        c.addView(pad(text("What do you want to do?", 12, DIM)));
        title = edit("e.g. Read more books", draft.title, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        c.addView(title);

        c.addView(pad(text("How will you track it?", 12, DIM)));
        String[][] types = {
                {"Just once", "Do it one time this year"},
                {"A number of times this year", "e.g. read 12 books, visit 6 places"},
                {"Every month", "e.g. call family once a month"},
                {"Every week", "e.g. exercise 3 times a week"},
                {"No target", "Just keep it in mind and log when you do it"}
        };
        for (int i = 0; i < types.length; i++) {
            final int ti = i;
            boolean on = draft.type == i;
            LinearLayout o = new LinearLayout(this);
            o.setOrientation(LinearLayout.VERTICAL);
            o.setPadding(dp(12), dp(8), dp(12), dp(8));
            GradientDrawable g = new GradientDrawable();
            g.setColor(on ? 0xFF2F4A57 : FIELD);
            g.setCornerRadius(dp(8));
            if (on) g.setStroke(dp(2), 0xFF4DD0C4);
            o.setBackground(g);
            o.addView(bold(types[i][0], 15, on ? 0xFF4DD0C4 : TXT));
            o.addView(text(types[i][1], 12, DIM));
            o.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    captureDraft();
                    draft.type = ti;
                    if (ti == Resolution.ONCE) draft.target = 1;
                    if (ti == Resolution.OPEN) draft.target = 0;
                    if ((ti == Resolution.YEAR || ti == Resolution.MONTH || ti == Resolution.WEEK) && draft.target < 1) draft.target = 1;
                    render();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(3), 0, dp(3));
            c.addView(o, lp);
        }

        if (draft.type == Resolution.YEAR || draft.type == Resolution.MONTH || draft.type == Resolution.WEEK) {
            String q = draft.type == Resolution.YEAR ? "How many times in the year?"
                    : (draft.type == Resolution.MONTH ? "How many times each month?" : "How many times each week?");
            c.addView(pad(text(q, 12, DIM)));
            target = edit("1", String.valueOf(Math.max(1, draft.target)), InputType.TYPE_CLASS_NUMBER);
            c.addView(target);
        } else {
            target = null;
        }
        targetField = target;
        titleField = title;

        c.addView(pad(text("Why does it matter? (optional)", 12, DIM)));
        note = edit("A reminder to your future self", draft.note, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        c.addView(note);
        noteField = note;

        c.addView(pad(text("Colour", 12, DIM)));
        LinearLayout cr = new LinearLayout(this);
        cr.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < PALETTE.length; i++) {
            final int ci = i;
            TextView sw = text(draft.color == i ? "\u2713" : "", 16, DARKTXT);
            sw.setGravity(Gravity.CENTER);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(PALETTE[i]);
            sw.setBackground(g);
            sw.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    captureDraft();
                    draft.color = ci;
                    render();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(34), 1f);
            lp.setMargins(dp(3), dp(4), dp(3), dp(4));
            cr.addView(sw, lp);
        }
        c.addView(cr);

        c.addView(rowOf(
                btn("Save", 0xFF4DD0C4, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        captureDraft();
                        if (draft.title.trim().length() == 0) {
                            toast("Give it a name first");
                            return;
                        }
                        if (draft.type != Resolution.OPEN && draft.type != Resolution.ONCE && (draft.target < 1 || draft.target > 999)) {
                            toast("Target should be 1-999");
                            return;
                        }
                        draft.title = draft.title.trim();
                        if (draftIsNew) {
                            draft.id = System.currentTimeMillis();
                            list.add(draft);
                            selId = draft.id;
                        } else {
                            for (int i = 0; i < list.size(); i++) {
                                if (list.get(i).id == draft.id) list.set(i, draft);
                            }
                            selId = draft.id;
                        }
                        save();
                        toast("Saved");
                        go(draftIsNew ? 0 : 1);
                    }
                }),
                btn("Cancel", FIELD, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        go(draftIsNew ? 0 : 1);
                    }
                })));
        if (draftIsNew) {
            c.addView(rowOf(btn("Ideas", FIELD, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    captureDraft();
                    String[] names = new String[IDEAS.length];
                    for (int i = 0; i < IDEAS.length; i++) names[i] = IDEAS[i][0];
                    new AlertDialog.Builder(MainActivity.this).setTitle("Pick an idea")
                            .setItems(names, new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                    draft.title = IDEAS[which][0];
                                    draft.type = Integer.parseInt(IDEAS[which][1]);
                                    draft.target = Integer.parseInt(IDEAS[which][2]);
                                    render();
                                }
                            }).show();
                }
            })));
        }
    }

    private EditText titleField, targetField, noteField;

    private TextView pad(TextView t) {
        t.setPadding(0, dp(12), 0, dp(4));
        return t;
    }

    private void captureDraft() {
        if (titleField != null) draft.title = titleField.getText().toString();
        if (noteField != null) draft.note = noteField.getText().toString().replace('|', '/');
        if (targetField != null) {
            try {
                draft.target = Integer.parseInt(targetField.getText().toString().trim());
            } catch (Exception e) {
                draft.target = 0;
            }
        }
    }
}
