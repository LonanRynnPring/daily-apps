package com.dailyapps.gearlab;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    static final int BG = 0xFF12161D;
    static final int CARD = 0xFF1C2330;
    static final int FIELD = 0xFF2A3342;
    static final int TXT = 0xFFE8EDF4;
    static final int DIM = 0xFF8A97A8;
    static final int ACC = 0xFFFFB74D;
    static final int TEAL = 0xFF4DD0C4;
    static final int DECIMAL = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;

    private SharedPreferences prefs;
    private Model.Setup cur;
    private Model.Setup cmp;
    private final List<Model.Setup> saved = new ArrayList<Model.Setup>();
    private boolean metric = true;
    private int cadence = 90;
    private int tab = 0;
    private int gearsMode = 0;
    private boolean ladderOnly = false;
    private double climbMass = 85, climbGrade = 8, climbPower = 180, climbCad = 85;
    private double chainstay = 410;
    private double targetSpeed = 30;

    private LinearLayout content;
    private ScrollView scroll;
    private TextView subtitle;
    private TextView[] tabBtns;

    private static class Pick {
        Model.Gear g;
        double cad;
    }

    // ------------------------------------------------------------ lifecycle

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("gearlab", MODE_PRIVATE);
        loadState();
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(16), dp(12), dp(16), dp(6));
        TextView title = text("Gear Lab", 24, ACC);
        title.setTypeface(null, Typeface.BOLD);
        head.addView(title);
        subtitle = text("", 13, DIM);
        head.addView(subtitle);
        root.addView(head);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = {"Build", "Gears", "Speed", "Climb", "Compare"};
        tabBtns = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView t = text(names[i], 14, DIM);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(12), 0, dp(12));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tab = idx;
                    render();
                    scroll.scrollTo(0, 0);
                }
            });
            tabBtns[i] = t;
            tabs.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(tabs);

        scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(4), 0, dp(40));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        render();
    }

    private void loadState() {
        cur = Model.Setup.parse(prefs.getString("cur", null));
        if (cur == null) cur = new Model.Setup();
        String cs = prefs.getString("cmp", "");
        cmp = cs.length() == 0 ? null : Model.Setup.parse(cs);
        saved.clear();
        String sv = prefs.getString("saved", "");
        if (sv.length() > 0) {
            for (String line : sv.split("\n")) {
                Model.Setup s = Model.Setup.parse(line);
                if (s != null) saved.add(s);
            }
        }
        metric = prefs.getBoolean("metric", true);
        cadence = prefs.getInt("cad", 90);
        climbMass = prefs.getFloat("cmass", 85);
        climbGrade = prefs.getFloat("cgrade", 8);
        climbPower = prefs.getFloat("cpower", 180);
        climbCad = prefs.getFloat("ccad", 85);
        chainstay = prefs.getFloat("chainstay", 410);
        targetSpeed = prefs.getFloat("target", 30);
    }

    private void saveState() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < saved.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(saved.get(i).serialize());
        }
        prefs.edit()
                .putString("cur", cur.serialize())
                .putString("cmp", cmp == null ? "" : cmp.serialize())
                .putString("saved", sb.toString())
                .putBoolean("metric", metric)
                .putInt("cad", cadence)
                .putFloat("cmass", (float) climbMass)
                .putFloat("cgrade", (float) climbGrade)
                .putFloat("cpower", (float) climbPower)
                .putFloat("ccad", (float) climbCad)
                .putFloat("chainstay", (float) chainstay)
                .putFloat("target", (float) targetSpeed)
                .apply();
    }

    private void render() {
        content.removeAllViews();
        for (int i = 0; i < tabBtns.length; i++) {
            boolean on = i == tab;
            tabBtns[i].setTextColor(on ? ACC : DIM);
            tabBtns[i].setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
            tabBtns[i].setBackgroundColor(on ? CARD : 0);
        }
        subtitle.setText(cur.name + "   " + cur.summary());
        switch (tab) {
            case 0:
                buildTab();
                break;
            case 1:
                gearsTab();
                break;
            case 2:
                speedTab();
                break;
            case 3:
                climbTab();
                break;
            default:
                compareTab();
                break;
        }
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

    private TextView head(String s) {
        TextView t = text(s, 16, TXT);
        t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, 0, 0, dp(4));
        return t;
    }

    private TextView label(String s) {
        TextView t = text(s, 12, DIM);
        t.setPadding(0, dp(10), 0, dp(3));
        return t;
    }

    private TextView line(String s) {
        TextView t = text(s, 14, TXT);
        t.setPadding(0, dp(3), 0, dp(3));
        return t;
    }

    private TextView mono(String s, int color) {
        TextView t = text(s, 12, color);
        t.setTypeface(Typeface.MONOSPACE);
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
        b.setTextSize(13);
        b.setTextColor(color == ACC || color == TEAL ? 0xFF10141A : TXT);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(10));
        b.setBackground(g);
        b.setPadding(dp(6), 0, dp(6), 0);
        b.setMinHeight(0);
        b.setMinimumHeight(dp(42));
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
        e.setSingleLine(true);
        e.setTextColor(TXT);
        e.setHintTextColor(0xFF6B7788);
        e.setTextSize(15);
        GradientDrawable g = new GradientDrawable();
        g.setColor(FIELD);
        g.setCornerRadius(dp(8));
        e.setBackground(g);
        e.setPadding(dp(10), dp(8), dp(10), dp(8));
        return e;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private static String fmt(double v, int dec) {
        return String.format(Locale.US, "%." + dec + "f", v);
    }

    private static double num(EditText e, double def) {
        try {
            return Double.parseDouble(e.getText().toString().trim().replace(',', '.'));
        } catch (Exception x) {
            return def;
        }
    }

    private String speedStr(double kmh) {
        return metric ? fmt(kmh, 1) + " km/h" : fmt(kmh * 0.621371, 1) + " mph";
    }

    private double speedVal(double kmh) {
        return metric ? kmh : kmh * 0.621371;
    }

    private double kmhAt(Model.Gear g, double cad) {
        return g.dev * cad * 0.06;
    }

    private void pickPreset(String title, final String[][] list, final EditText target) {
        String[] labels = new String[list.length];
        for (int i = 0; i < list.length; i++) labels[i] = list[i][0];
        new AlertDialog.Builder(this).setTitle(title).setItems(labels, new android.content.DialogInterface.OnClickListener() {
            @Override
            public void onClick(android.content.DialogInterface dialog, int which) {
                target.setText(list[which][1]);
            }
        }).show();
    }

    private void share(String subject, String body) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, subject);
        i.putExtra(Intent.EXTRA_TEXT, body);
        startActivity(Intent.createChooser(i, "Share"));
    }

    private String shareText(Model.Setup s) {
        List<Model.Gear> all = s.gears();
        List<Model.Gear> lad = Model.ladder(all);
        Model.Stats st = Model.stats(all, lad);
        StringBuilder sb = new StringBuilder();
        sb.append("Gear Lab - ").append(s.name).append("\n");
        sb.append("Chainrings: ").append(Model.join(s.rings)).append("   Sprockets: ").append(Model.join(s.cogs)).append("\n");
        sb.append("Wheel roll-out ").append((int) s.wheelMm).append(" mm, crank ").append(fmt(s.crankMm, 1)).append(" mm\n");
        sb.append("Range ").append(fmt(st.rangePct, 0)).append("%, average step ").append(fmt(st.avgStep * 100, 1)).append("%\n\n");
        sb.append(String.format(Locale.US, "%-6s %5s %6s %5s %6s\n", "Gear", "Ratio", "Inch", "m", metric ? "km/h" : "mph"));
        for (Model.Gear g : lad) {
            sb.append(String.format(Locale.US, "%-6s %5.2f %6.1f %5.2f %6.1f\n", g.label(), g.ratio, g.inches, g.dev, speedVal(kmhAt(g, cadence))));
        }
        sb.append("(speeds at ").append(cadence).append(" rpm, cross-chained gears left out)");
        return sb.toString();
    }

    // ------------------------------------------------------------ BUILD tab

    private boolean applyFields(EditText name, EditText rings, EditText cogs, EditText circ, EditText crank) {
        int[] r = Model.parseInts(rings.getText().toString(), 3);
        int[] k = Model.parseInts(cogs.getText().toString(), 14);
        if (r == null || k == null) {
            toast("Enter at least one chainring and one sprocket (teeth)");
            return false;
        }
        double w = num(circ, 0);
        if (w < 800 || w > 3000) {
            toast("Wheel roll-out should be 800-3000 mm");
            return false;
        }
        double cr = num(crank, 0);
        if (cr < 80 || cr > 230) {
            toast("Crank length should be 80-230 mm");
            return false;
        }
        String n = name.getText().toString().trim().replace('|', ' ').replace('\n', ' ');
        cur.name = n.length() == 0 ? "My bike" : n;
        cur.rings = r;
        cur.cogs = k;
        cur.wheelMm = w;
        cur.crankMm = cr;
        saveState();
        return true;
    }

    private void addSaved(Model.Setup s) {
        for (int i = 0; i < saved.size(); i++) {
            if (saved.get(i).name.equalsIgnoreCase(s.name)) {
                saved.set(i, s);
                saveState();
                return;
            }
        }
        saved.add(s);
        saveState();
    }

    private String chainText(double cs) {
        int bigR = cur.rings[cur.rings.length - 1];
        int smallR = cur.rings[0];
        int bigC = cur.cogs[cur.cogs.length - 1];
        int smallC = cur.cogs[0];
        double links = Model.chainLinks(cs, bigR, bigC);
        int even = (int) Math.ceil(links);
        if (even % 2 == 1) even++;
        StringBuilder sb = new StringBuilder();
        sb.append("Big-big (").append(bigR).append("T + ").append(bigC).append("T): ")
                .append(fmt(links, 1)).append(" links on the straight-line estimate\n");
        sb.append("Round up to an even number: ").append(even).append(" links\n");
        int cap = (bigR - smallR) + (bigC - smallC);
        sb.append("Derailleur capacity needed: ").append(cap).append("T  (ring spread ")
                .append(bigR - smallR).append(" + sprocket spread ").append(bigC - smallC).append(")\n");
        sb.append("An estimate only: the derailleur takes up slack, so always check on the bike.");
        if (cur.rings.length == 1 && cur.cogs.length == 1) {
            int g = Model.gcd(bigR, bigC);
            int patches = bigC / g;
            sb.append("\n\nSingle speed ").append(bigR).append("x").append(bigC).append(": skid patches ")
                    .append(patches).append(patches == 1 ? " (it always lands on the same spot of the tyre!)" : " spots on the tyre")
                    .append(". Gear ratio ").append(fmt((double) bigR / bigC, 2)).append(".");
        }
        return sb.toString();
    }

    private void buildTab() {
        LinearLayout c = card();
        c.addView(head("Your drivetrain"));
        c.addView(label("Name"));
        final EditText name = edit("Name", cur.name, InputType.TYPE_CLASS_TEXT);
        c.addView(name);
        c.addView(label("Chainrings in teeth (1-3, e.g. 50 34)"));
        final EditText rings = edit("50 34", Model.join(cur.rings), InputType.TYPE_CLASS_TEXT);
        c.addView(rings);
        c.addView(label("Sprockets / cassette in teeth (up to 14)"));
        final EditText cogs = edit("11 12 13 14 ...", Model.join(cur.cogs), InputType.TYPE_CLASS_TEXT);
        c.addView(cogs);
        Button b1 = btn("Chainring presets", FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickPreset("Chainrings", Model.RING_PRESETS, rings);
            }
        });
        Button b2 = btn("Cassette presets", FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickPreset("Cassette / sprockets", Model.COG_PRESETS, cogs);
            }
        });
        c.addView(rowOf(b1, b2));
        c.addView(label("Rolling circumference of the wheel (mm)"));
        final EditText circ = edit("2105", fmt(cur.wheelMm, 0), DECIMAL);
        c.addView(circ);
        Button b3 = btn("Wheel and tyre presets", FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickPreset("Wheel and tyre", Model.WHEELS, circ);
            }
        });
        c.addView(rowOf(b3));
        c.addView(label("Crank length (mm)"));
        final EditText crank = edit("172.5", fmt(cur.crankMm, 1), DECIMAL);
        c.addView(crank);
        TextView hint = text("Presets are typical values. For exact speeds, roll the bike one wheel turn on flat ground and measure it.", 12, DIM);
        hint.setPadding(0, dp(8), 0, 0);
        c.addView(hint);
        Button apply = btn("Apply", ACC, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (applyFields(name, rings, cogs, circ, crank)) {
                    render();
                    toast("Updated. See the Gears tab");
                }
            }
        });
        Button save = btn("Save to my setups", TEAL, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (applyFields(name, rings, cogs, circ, crank)) {
                    addSaved(cur.copy());
                    render();
                    toast("Saved");
                }
            }
        });
        c.addView(rowOf(apply, save));

        // saved setups
        LinearLayout sv = card();
        sv.addView(head("My setups (" + saved.size() + ")"));
        if (saved.isEmpty()) {
            sv.addView(text("Save your bikes here to switch between them or compare them.", 13, DIM));
        }
        for (final Model.Setup s : saved) {
            sv.addView(setupRow(s, true));
        }

        // starters
        LinearLayout st = card();
        st.addView(head("Starter bikes"));
        for (final Model.Setup s : Model.starters()) {
            st.addView(setupRow(s, false));
        }

        // chain tool
        LinearLayout t = card();
        t.addView(head("Chain length and extras"));
        t.addView(label("Chainstay length (mm, axle to axle)"));
        final EditText cs = edit("410", fmt(chainstay, 0), DECIMAL);
        t.addView(cs);
        final TextView out = text(chainText(chainstay), 13, TXT);
        out.setPadding(0, dp(8), 0, 0);
        Button calc = btn("Calculate chain", FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                double v2 = num(cs, 410);
                if (v2 < 250 || v2 > 700) {
                    toast("Chainstay should be 250-700 mm");
                    return;
                }
                chainstay = v2;
                saveState();
                out.setText(chainText(chainstay));
            }
        });
        t.addView(rowOf(calc));
        t.addView(out);
    }

    private View setupRow(final Model.Setup s, final boolean deletable) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(0, dp(8), 0, dp(4));
        TextView n = text(s.name, 15, TXT);
        n.setTypeface(null, Typeface.BOLD);
        r.addView(n);
        r.addView(text(s.summary(), 12, DIM));
        Button load = btn("Load", ACC, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cur = s.copy();
                saveState();
                render();
                toast("Loaded " + s.name);
            }
        });
        Button vs = btn("Compare", FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cmp = s.copy();
                tab = 4;
                saveState();
                render();
            }
        });
        Button sh = btn("Share", FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                share(s.name, shareText(s));
            }
        });
        if (deletable) {
            Button del = btn("Delete", 0xFF5A2D35, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    saved.remove(s);
                    saveState();
                    render();
                }
            });
            r.addView(rowOf(load, vs, sh, del));
        } else {
            r.addView(rowOf(load, vs, sh));
        }
        return r;
    }

    // ------------------------------------------------------------ GEARS tab

    private String rangeWord(double pct) {
        if (pct < 240) return "narrow: great on flat roads, short on hills";
        if (pct < 330) return "moderate: a good all-rounder for rolling roads";
        if (pct < 430) return "wide: copes with long climbs and fast descents";
        return "very wide: one setup for almost anything";
    }

    private String stepWord(double step) {
        double p = step * 100;
        if (p < 6) return "very close steps";
        if (p < 9) return "smooth steps";
        if (p < 12) return "normal steps";
        return "big jumps between gears";
    }

    private void gearsTab() {
        List<Model.Gear> all = cur.gears();
        List<Model.Gear> lad = Model.ladder(all);
        Model.Stats st = Model.stats(all, lad);

        LinearLayout c = card();
        c.addView(head("Your gearing"));
        c.addView(line("Easiest: " + st.low.label() + "  (" + fmt(st.low.inches, 1) + " in, ratio " + fmt(st.low.ratio, 2)
                + ")  " + speedStr(kmhAt(st.low, cadence)) + " at " + cadence + " rpm"));
        c.addView(line("Hardest: " + st.high.label() + "  (" + fmt(st.high.inches, 1) + " in, ratio " + fmt(st.high.ratio, 2)
                + ")  " + speedStr(kmhAt(st.high, cadence)) + " at " + cadence + " rpm"));
        c.addView(line("Range " + fmt(st.rangePct, 0) + "%  -  " + rangeWord(st.rangePct)));
        if (st.steps > 0) {
            c.addView(line("Average step " + fmt(st.avgStep * 100, 1) + "% (" + stepWord(st.avgStep) + "), biggest jump "
                    + fmt(st.maxStep * 100, 1) + "%"));
        }
        c.addView(line(st.usable + " of " + st.total + " gears are usable; " + st.crossCount + " cross-chained; "
                + st.dups + " nearly duplicate another gear (within 3%). The shift ladder below has " + lad.size() + " distinct gears."));
        TextView cadHint = text("Speeds use your cadence of " + cadence + " rpm. Change it on the Speed tab.", 12, DIM);
        cadHint.setPadding(0, dp(4), 0, 0);
        c.addView(cadHint);
        c.addView(rowOf(btn("Share summary", FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                share(cur.name, shareText(cur));
            }
        })));

        LinearLayout ch = card();
        Button bars = btn("Gear bars", gearsMode == 0 ? ACC : FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                gearsMode = 0;
                render();
            }
        });
        Button steps = btn("Shift steps", gearsMode == 1 ? ACC : FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                gearsMode = 1;
                render();
            }
        });
        ch.addView(rowOf(bars, steps));
        ChartView cv = new ChartView(this);
        cv.mode = gearsMode == 0 ? 0 : 2;
        cv.gearsA = all;
        cv.ladder = lad;
        cv.metric = metric;
        cv.cadence = cadence;
        ch.addView(cv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(250)));

        LinearLayout tb = card();
        tb.addView(head(ladderOnly ? "Shift ladder (easiest to hardest)" : "All gears (easiest to hardest)"));
        Button a1 = btn("All gears", ladderOnly ? FIELD : ACC, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ladderOnly = false;
                render();
            }
        });
        Button a2 = btn("Shift ladder", ladderOnly ? ACC : FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ladderOnly = true;
                render();
            }
        });
        tb.addView(rowOf(a1, a2));
        tb.addView(mono(String.format(Locale.US, "%-6s %5s %5s %5s %5s", "Gear", "Ratio", "In", "m", metric ? "km/h" : "mph"), DIM));
        List<Model.Gear> rows = ladderOnly ? lad : all;
        for (Model.Gear g : rows) {
            String flag = g.cross ? " X" : (g.dup ? " =" : "");
            String s = String.format(Locale.US, "%-6s %5.2f %5.1f %5.2f %5.1f%s", g.label(), g.ratio, g.inches, g.dev,
                    speedVal(kmhAt(g, cadence)), flag);
            int col = g.cross ? DIM : ChartView.RING_COLORS[Math.min(g.ri, 2)];
            tb.addView(mono(s, col));
        }
        TextView note = text("X = cross-chained (big ring with big sprocket, or small with small). = is within 3% of the gear below it, so it's redundant. "
                + "'In' is gear inches, 'm' is metres travelled per pedal turn.", 12, DIM);
        note.setPadding(0, dp(8), 0, 0);
        tb.addView(note);
    }

    // ------------------------------------------------------------ SPEED tab

    private void speedTab() {
        final LinearLayout c = card();
        c.addView(head("Speed at your cadence"));
        final TextView cadLabel = text("Cadence: " + cadence + " rpm", 14, TXT);
        c.addView(cadLabel);
        SeekBar sb = new SeekBar(this);
        sb.setMax(100);
        sb.setProgress(cadence - 40);
        c.addView(sb);
        c.addView(rowOf(
                btn("km/h", metric ? ACC : FIELD, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        metric = true;
                        saveState();
                        render();
                    }
                }),
                btn("mph", metric ? FIELD : ACC, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        metric = false;
                        saveState();
                        render();
                    }
                })));
        final LinearLayout matrix = new LinearLayout(this);
        matrix.setOrientation(LinearLayout.VERTICAL);
        c.addView(matrix);
        buildMatrix(matrix);
        TextView note = text("Rows are sprockets (smallest on top), columns are chainrings. Warmer = faster. * marks cross-chained combinations.", 12, DIM);
        note.setPadding(0, dp(8), 0, 0);
        c.addView(note);

        final LinearLayout t = card();
        t.addView(head("What gear for a target speed?"));
        t.addView(label("Target speed (" + (metric ? "km/h" : "mph") + ")"));
        final EditText tgt = edit("30", fmt(targetSpeed, 0), DECIMAL);
        t.addView(tgt);
        final TextView res = text("", 14, TXT);
        res.setPadding(0, dp(8), 0, 0);
        t.addView(rowOf(btn("Find gears", ACC, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                double x = num(tgt, 0);
                if (x < 3 || x > 120) {
                    toast("Pick a speed between 3 and 120");
                    return;
                }
                targetSpeed = x;
                saveState();
                showTarget(res);
            }
        })));
        t.addView(res);
        showTarget(res);

        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                cadence = 40 + progress;
                cadLabel.setText("Cadence: " + cadence + " rpm");
                matrix.removeAllViews();
                buildMatrix(matrix);
                showTarget(res);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                saveState();
            }
        });
    }

    private void buildMatrix(LinearLayout m) {
        List<Model.Gear> all = cur.gears();
        int nr = cur.rings.length, nc = cur.cogs.length;
        Model.Gear[][] grid = new Model.Gear[nr][nc];
        double mn = Double.MAX_VALUE, mx = 0;
        for (Model.Gear g : all) {
            grid[g.ri][g.ci] = g;
            double k = kmhAt(g, cadence);
            mn = Math.min(mn, k);
            mx = Math.max(mx, k);
        }
        LinearLayout hr = new LinearLayout(this);
        hr.setOrientation(LinearLayout.HORIZONTAL);
        hr.addView(cell("", DIM, 0), cellLp(0.7f));
        for (int i = 0; i < nr; i++) {
            hr.addView(cell(grid[i][0].ring + "T", ChartView.RING_COLORS[Math.min(i, 2)], 0), cellLp(1f));
        }
        m.addView(hr);
        for (int j = 0; j < nc; j++) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.addView(cell(grid[0][j].cog + "T", DIM, 0), cellLp(0.7f));
            for (int i = 0; i < nr; i++) {
                Model.Gear g = grid[i][j];
                double k = kmhAt(g, cadence);
                double f = mx > mn ? (k - mn) / (mx - mn) : 0.5;
                int col = Color.rgb((int) (38 + f * 217), (int) (66 + f * 72), (int) (90 - f * 29));
                String s = fmt(speedVal(k), 1) + (g.cross ? "*" : "");
                r.addView(cell(s, g.cross ? 0xAAFFFFFF : WHITE_TEXT, col), cellLp(1f));
            }
            m.addView(r);
        }
    }

    private static final int WHITE_TEXT = 0xFFFFFFFF;

    private LinearLayout.LayoutParams cellLp(float w) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(34), w);
        lp.setMargins(dp(1), dp(1), dp(1), dp(1));
        return lp;
    }

    private TextView cell(String s, int color, int bg) {
        TextView t = text(s, 13, color);
        t.setGravity(Gravity.CENTER);
        if (bg != 0) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(bg);
            g.setCornerRadius(dp(5));
            t.setBackground(g);
        }
        return t;
    }

    private void showTarget(TextView out) {
        double vk = metric ? targetSpeed : targetSpeed / 0.621371;
        List<Model.Gear> lad = Model.ladder(cur.gears());
        List<Pick> picks = new ArrayList<Pick>();
        for (Model.Gear g : lad) {
            Pick p = new Pick();
            p.g = g;
            p.cad = vk / (g.dev * 0.06);
            picks.add(p);
        }
        final double want = cadence;
        Collections.sort(picks, new Comparator<Pick>() {
            @Override
            public int compare(Pick a, Pick b) {
                return Double.compare(Math.abs(a.cad - want), Math.abs(b.cad - want));
            }
        });
        StringBuilder sb = new StringBuilder();
        Pick best = picks.get(0);
        if (best.cad < 55) {
            sb.append("Too fast: even your hardest gear only manages ").append(fmt(best.cad, 0))
                    .append(" rpm at that speed. You would need to freewheel or tuck.\n");
        } else if (best.cad > 125) {
            sb.append("Too slow for your gears: even the easiest gear would spin at ").append(fmt(best.cad, 0)).append(" rpm.\n");
        }
        int shown = Math.min(5, picks.size());
        for (int i = 0; i < shown; i++) {
            Pick p = picks.get(i);
            sb.append(p.g.label()).append("   ").append(fmt(p.cad, 0)).append(" rpm");
            if (i == 0) sb.append("   <- closest to your ").append(cadence).append(" rpm");
            sb.append("\n");
        }
        out.setText(sb.toString().trim());
    }

    // ------------------------------------------------------------ CLIMB tab

    private void climbTab() {
        LinearLayout c = card();
        c.addView(head("Can you climb it?"));
        TextView intro = text("Enter the hill and what you can hold. The physics (gravity, rolling and air drag) tells you your speed and which gear keeps you spinning.", 12, DIM);
        c.addView(intro);
        c.addView(label("Total mass: rider + bike + kit (kg)"));
        final EditText mass = edit("85", fmt(climbMass, 0), DECIMAL);
        c.addView(mass);
        c.addView(label("Gradient (%)"));
        final EditText grade = edit("8", fmt(climbGrade, 1), DECIMAL);
        c.addView(grade);
        c.addView(label("Power you can hold (watts)"));
        final EditText power = edit("180", fmt(climbPower, 0), DECIMAL);
        c.addView(power);
        c.addView(label("Cadence you like (rpm)"));
        final EditText cad = edit("85", fmt(climbCad, 0), DECIMAL);
        c.addView(cad);
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        c.addView(rowOf(btn("Calculate", ACC, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                double m = num(mass, 0), g = num(grade, -99), p = num(power, 0), k = num(cad, 0);
                if (m < 30 || m > 250 || g < 0 || g > 40 || p < 20 || p > 1500 || k < 30 || k > 160) {
                    toast("Check the numbers: mass 30-250 kg, gradient 0-40%, power 20-1500 W, cadence 30-160");
                    return;
                }
                climbMass = m;
                climbGrade = g;
                climbPower = p;
                climbCad = k;
                saveState();
                climbResult(box);
            }
        })));
        LinearLayout r = card();
        r.addView(box);
        climbResult(box);
    }

    private void climbResult(LinearLayout box) {
        box.removeAllViews();
        double th = Math.atan(climbGrade / 100.0);
        double v = Model.solveSpeed(climbPower, climbMass, th);
        double kmh = v * 3.6;
        List<Model.Gear> lad = Model.ladder(cur.gears());
        box.addView(head("On a " + fmt(climbGrade, 1) + "% hill at " + fmt(climbPower, 0) + " W"));
        box.addView(line("You climb at about " + speedStr(kmh) + " (" + fmt(1000.0 / v / 60.0, 1) + " min per km)"));
        box.addView(line("Climb rate " + fmt(v * Math.sin(th) * 3600, 0) + " m/h  (VAM)"));

        List<Pick> picks = new ArrayList<Pick>();
        for (Model.Gear g : lad) {
            Pick p = new Pick();
            p.g = g;
            p.cad = v / g.dev * 60.0;
            picks.add(p);
        }
        final double want = climbCad;
        Collections.sort(picks, new Comparator<Pick>() {
            @Override
            public int compare(Pick a, Pick b) {
                return Double.compare(Math.abs(a.cad - want), Math.abs(b.cad - want));
            }
        });
        Pick best = picks.get(0);
        Model.Gear low = lad.get(0);
        double cadLow = v / low.dev * 60.0;
        if (cadLow < 55) {
            box.addView(line("Too steep for your gearing: even your easiest gear (" + low.label() + ") gives only "
                    + fmt(cadLow, 0) + " rpm at that speed, so you would be grinding."));
        } else {
            double omega = best.cad * 2 * Math.PI / 60.0;
            double torque = climbPower / omega;
            box.addView(line("Best gear: " + best.g.label() + " at " + fmt(best.cad, 0) + " rpm"));
            box.addView(line("Crank torque about " + fmt(torque, 0) + " Nm, average pedal load roughly "
                    + fmt(torque / (cur.crankMm / 1000.0), 0) + " N"));
            StringBuilder sb = new StringBuilder("Gears that work (55-115 rpm): ");
            int cnt = 0;
            for (Pick p : picks) {
                if (p.cad >= 55 && p.cad <= 115) {
                    if (cnt > 0) sb.append(", ");
                    sb.append(p.g.label()).append(" ").append(fmt(p.cad, 0));
                    cnt++;
                    if (cnt >= 6) break;
                }
            }
            if (cnt > 0) box.addView(text(sb.toString(), 13, DIM));
        }

        double v70 = low.dev * 70.0 / 60.0;
        box.addView(label("Power needed in your easiest gear (" + low.label() + ") at 70 rpm = " + speedStr(v70 * 3.6)));
        StringBuilder tb = new StringBuilder();
        int[] gr = {4, 6, 8, 10, 12, 15, 20};
        for (int g : gr) {
            double pw = Model.power(v70, climbMass, Math.atan(g / 100.0));
            tb.append(String.format(Locale.US, "%2d%%  %4.0f W  %s\n", g, pw, pw <= climbPower ? "ok" : "too hard"));
        }
        box.addView(mono(tb.toString().trim(), TXT));
        double mg = Model.maxGrade(climbPower, climbMass, low.dev);
        if (mg < 0) {
            box.addView(line("Even on the flat, 60 rpm in your easiest gear needs more than " + fmt(climbPower, 0) + " W."));
        } else {
            box.addView(line("At 60 rpm in your easiest gear, " + fmt(climbPower, 0) + " W holds roughly " + fmt(mg, 0)
                    + "% (walking pace territory if it's steeper)."));
        }
        TextView note = text("Assumes 97% drivetrain efficiency, no wind, tarmac rolling resistance and a climbing position.", 12, DIM);
        note.setPadding(0, dp(6), 0, 0);
        box.addView(note);
    }

    // ------------------------------------------------------------ COMPARE tab

    private void compareTab() {
        LinearLayout c = card();
        c.addView(head("Compare two setups"));
        c.addView(line("A: " + cur.name));
        c.addView(text(cur.summary(), 12, DIM));
        if (cmp != null) {
            c.addView(line("B: " + cmp.name));
            c.addView(text(cmp.summary(), 12, DIM));
        } else {
            TextView t = text("Pick a second setup to overlay its gears on yours.", 13, DIM);
            t.setPadding(0, dp(6), 0, 0);
            c.addView(t);
        }
        Button choose = btn(cmp == null ? "Choose setup B" : "Change setup B", ACC, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseB();
            }
        });
        if (cmp != null) {
            Button clear = btn("Clear B", FIELD, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cmp = null;
                    saveState();
                    render();
                }
            });
            c.addView(rowOf(choose, clear));
        } else {
            c.addView(rowOf(choose));
        }

        List<Model.Gear> allA = cur.gears();
        List<Model.Gear> ladA = Model.ladder(allA);
        Model.Stats sa = Model.stats(allA, ladA);

        LinearLayout ch = card();
        ChartView cv = new ChartView(this);
        cv.mode = 1;
        cv.gearsA = allA;
        cv.nameA = cur.name;
        if (cmp != null) {
            cv.gearsB = cmp.gears();
            cv.nameB = cmp.name;
        }
        ch.addView(cv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(cmp == null ? 120 : 220)));
        if (cmp == null) return;

        List<Model.Gear> allB = cmp.gears();
        List<Model.Gear> ladB = Model.ladder(allB);
        Model.Stats sb2 = Model.stats(allB, ladB);

        LinearLayout t = card();
        t.addView(head("Side by side"));
        t.addView(mono(String.format(Locale.US, "%-13s %9s %9s", "", "A", "B"), DIM));
        t.addView(mono(row2("Usable gears", sa.usable + "", sb2.usable + ""), TXT));
        t.addView(mono(row2("Distinct", ladA.size() + "", ladB.size() + ""), TXT));
        t.addView(mono(row2("Range %", fmt(sa.rangePct, 0), fmt(sb2.rangePct, 0)), TXT));
        t.addView(mono(row2("Easiest in", fmt(sa.lowIn, 1), fmt(sb2.lowIn, 1)), TXT));
        t.addView(mono(row2("Hardest in", fmt(sa.highIn, 1), fmt(sb2.highIn, 1)), TXT));
        t.addView(mono(row2("Avg step %", fmt(sa.avgStep * 100, 1), fmt(sb2.avgStep * 100, 1)), TXT));
        t.addView(mono(row2("Max step %", fmt(sa.maxStep * 100, 1), fmt(sb2.maxStep * 100, 1)), TXT));
        t.addView(mono(row2("Slowest " + (metric ? "km/h" : "mph"), fmt(speedVal(kmhAt(sa.low, cadence)), 1),
                fmt(speedVal(kmhAt(sb2.low, cadence)), 1)), TXT));
        t.addView(mono(row2("Fastest " + (metric ? "km/h" : "mph"), fmt(speedVal(kmhAt(sa.high, cadence)), 1),
                fmt(speedVal(kmhAt(sb2.high, cadence)), 1)), TXT));
        t.addView(text("Speeds at " + cadence + " rpm (change on the Speed tab).", 12, DIM));

        double lowDiff = sb2.low.ratio / sa.low.ratio - 1;
        double highDiff = sb2.high.ratio / sa.high.ratio - 1;
        StringBuilder v = new StringBuilder();
        v.append("B's easiest gear is ").append(fmt(Math.abs(lowDiff) * 100, 0)).append("% ")
                .append(lowDiff < 0 ? "easier" : "harder").append(" than A's.\n");
        v.append("B's hardest gear is ").append(fmt(Math.abs(highDiff) * 100, 0)).append("% ")
                .append(highDiff < 0 ? "lower (you spin out sooner)" : "taller (more top speed)").append(" than A's.\n");
        double stepDiff = (sb2.avgStep - sa.avgStep) * 100;
        if (Math.abs(stepDiff) < 0.5) v.append("Shift steps feel about the same.");
        else v.append("B's gears are ").append(stepDiff > 0 ? "more widely spaced" : "closer together").append(" on average (")
                .append(fmt(Math.abs(stepDiff), 1)).append(" points).");
        LinearLayout vd = card();
        vd.addView(head("In plain words"));
        vd.addView(line(v.toString()));
        final String shareBody = shareText(cur) + "\n\n----\n\n" + shareText(cmp) + "\n\n" + v;
        vd.addView(rowOf(btn("Share comparison", FIELD, new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                share("Gear Lab comparison", shareBody);
            }
        })));
    }

    private String row2(String a, String b, String c) {
        return String.format(Locale.US, "%-13s %9s %9s", a, b, c);
    }

    private void chooseB() {
        final List<Model.Setup> opts = new ArrayList<Model.Setup>();
        List<String> names = new ArrayList<String>();
        for (Model.Setup s : saved) {
            opts.add(s);
            names.add("Saved: " + s.name);
        }
        for (Model.Setup s : Model.starters()) {
            opts.add(s);
            names.add(s.name);
        }
        new AlertDialog.Builder(this).setTitle("Compare against")
                .setItems(names.toArray(new String[0]), new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        cmp = opts.get(which).copy();
                        saveState();
                        render();
                    }
                }).show();
    }
}
