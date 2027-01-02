package com.dailyapps.rulegarden;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Random;

public class MainActivity extends Activity {
    static final int BG = 0xFF0E1116, PANEL = 0xFF171B22, TXT = 0xFFE6EAF0, MUTED = 0xFF8A94A3, ACC = 0xFF4FC3F7, BTN = 0xFF232A34;
    static final int[] SEEDS_UNUSED = {};
    static final String[] SEED_NAMES = {"Single", "Random", "Sparse", "Draw"};
    static final int[] WIDTHS = {32, 48, 64, 96, 128, 192, 256};
    static final String[] PRESET_NAMES = {
        "Conway's Life  B3/S23", "HighLife  B36/S23", "Seeds  B2/S", "Day & Night  B3678/S34678",
        "Maze  B3/S12345", "Mazectric  B3/S1234", "Replicator  B1357/S1357", "Diamoeba  B35678/S5678",
        "2x2  B36/S125", "Life without death  B3/S012345678", "34 Life  B34/S34", "Anneal  B4678/S35678"};
    static final String[] PRESET_B = {"3", "36", "2", "3678", "3", "3", "1357", "35678", "36", "3", "34", "4678"};
    static final String[] PRESET_S = {"23", "23", "-", "34678", "12345", "1234", "1357", "5678", "125", "012345678", "34", "35678"};

    SharedPreferences sp;
    LineView lv;
    LifeView fv;
    RuleTable rt;
    SeekBar sb;
    TextView lineInfo, lifeInfo;
    LinearLayout[] panels = new LinearLayout[3];
    Button[] tabs = new Button[3];
    LinearLayout libList;
    Button bMode, bSeed, bWrapL, bGrad, bPalL, bWidth;
    Button bRun, bSpeed, bBrush, bSize, bWrapF, bAge, bPalF;
    Button[] bB = new Button[9];
    Button[] bS = new Button[9];
    boolean syncing = false;
    float dens;
    Random rnd = new Random();

    int dp(float v) {
        return (int) (v * dens + 0.5f);
    }

    void setBg(View v, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(8));
        g.setColor(on ? ACC : BTN);
        v.setBackground(g);
        if (v instanceof Button) ((Button) v).setTextColor(on ? BG : TXT);
    }

    Button btn(String t, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setPadding(dp(2), 0, dp(2), 0);
        b.setMinHeight(0);
        b.setMinimumHeight(dp(40));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setSingleLine(true);
        setBg(b, false);
        b.setOnClickListener(l);
        return b;
    }

    TextView text(String t, int size, int color) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setTextSize(size);
        tv.setTextColor(color);
        return tv;
    }

    LinearLayout row(View... vs) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (View v : vs) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
            r.addView(v, lp);
        }
        return r;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dens = getResources().getDisplayMetrics().density;
        sp = getSharedPreferences("rulegarden", MODE_PRIVATE);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(6), dp(28), dp(6), dp(4));

        LinearLayout tabRow = new LinearLayout(this);
        String[] tn = {"Lines", "Life", "Library"};
        for (int i = 0; i < 3; i++) {
            final int ix = i;
            tabs[i] = btn(tn[i], v -> selectTab(ix));
            tabs[i].setTextSize(14);
        }
        tabRow = row(tabs[0], tabs[1], tabs[2]);
        root.addView(tabRow);

        FrameLayout host = new FrameLayout(this);
        root.addView(host, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        panels[0] = buildLines();
        panels[1] = buildLife();
        panels[2] = buildLibrary();
        for (LinearLayout p : panels) {
            host.addView(p, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        setContentView(root);

        lv.applyCode(sp.getString("cur_line", "LINE t=0 r=30 c=777 w=128 s=0 rs=12345 wrap=1 g=1 p=0"));
        fv.applyCode(sp.getString("cur_life", "LIFE B=3 S=23 wrap=1 cols=60 p=0 age=1 cells=-"));
        syncLine();
        syncLife();
        selectTab(sp.getInt("tab", 0));
    }

    @Override
    protected void onPause() {
        super.onPause();
        fv.setRunning(false);
        bRun.setText("Run");
        setBg(bRun, false);
        sp.edit().putString("cur_line", lv.getCode()).putString("cur_life", fv.getCode()).apply();
    }

    void selectTab(int i) {
        for (int k = 0; k < 3; k++) {
            panels[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
            setBg(tabs[k], k == i);
        }
        sp.edit().putInt("tab", i).apply();
        if (i == 2) rebuildLibrary();
    }

    // ---------------------------------------------------------------- Lines

    LinearLayout buildLines() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        lv = new LineView(this);
        lv.onChange = () -> updateLineInfo();
        p.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        lineInfo = text("", 12, MUTED);
        lineInfo.setPadding(dp(4), dp(4), dp(4), 0);
        p.addView(lineInfo);
        rt = new RuleTable(this);
        rt.onChange = () -> {
            int v = rt.getValue();
            if (lv.tot) lv.code = v; else lv.rule = v;
            syncLine();
            lv.regen(true);
        };
        p.addView(rt, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(74)));
        sb = new SeekBar(this);
        sb.setMax(255);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int v, boolean user) {
                if (!user || syncing) return;
                if (lv.tot) lv.code = v; else lv.rule = v;
                syncLine();
                lv.regen(false);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                lv.regen(true);
            }
        });
        p.addView(sb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36)));

        bMode = btn("", v -> {
            lv.tot = !lv.tot;
            syncLine();
            lv.regen(true);
        });
        bSeed = btn("", v -> {
            lv.seed = (lv.seed + 1) % 4;
            if (lv.seed == 1 || lv.seed == 2) lv.rs = rnd.nextLong() & 0xFFFFFFL;
            syncLine();
            lv.regen(true);
        });
        bWrapL = btn("", v -> {
            lv.wrap = !lv.wrap;
            syncLine();
            lv.regen(true);
        });
        bGrad = btn("", v -> {
            lv.grad = !lv.grad;
            syncLine();
            lv.regen(false);
        });
        bPalL = btn("", v -> {
            lv.pal = (lv.pal + 1) % CA.PALS.length;
            syncLine();
            lv.regen(false);
        });
        p.addView(row(bMode, bSeed, bWrapL, bGrad, bPalL));

        bWidth = btn("", v -> {
            int ix = 0;
            for (int i = 0; i < WIDTHS.length; i++) if (WIDTHS[i] == lv.width) ix = i;
            lv.width = WIDTHS[(ix + 1) % WIDTHS.length];
            syncLine();
            lv.regen(true);
        });
        Button bRand = btn("Random", v -> {
            if (lv.tot) lv.code = rnd.nextInt(2187); else lv.rule = rnd.nextInt(256);
            if (lv.seed == 1 || lv.seed == 2) lv.rs = rnd.nextLong() & 0xFFFFFFL;
            syncLine();
            lv.regen(true);
        });
        Button bMut = btn("Mutate", v -> {
            if (lv.tot) {
                rt.setTable(true, lv.code);
                int k = rnd.nextInt(7);
                rt.out[k] = (rt.out[k] + 1 + rnd.nextInt(2)) % 3;
                lv.code = rt.getValue();
            } else {
                lv.rule ^= 1 << rnd.nextInt(8);
            }
            syncLine();
            lv.regen(true);
        });
        p.addView(row(bWidth, bRand, bMut));
        Button bSave = btn("Save", v -> {
            addLibrary(lv.getCode());
            Toast.makeText(this, "Saved to Library", Toast.LENGTH_SHORT).show();
        });
        Button bShare = btn("Share", v -> share(lv.getCode()));
        Button bPng = btn("Save PNG", v -> exportPng());
        p.addView(row(bSave, bShare, bPng));
        return p;
    }

    void syncLine() {
        syncing = true;
        rt.pal = lv.pal;
        rt.setTable(lv.tot, lv.tot ? lv.code : lv.rule);
        sb.setMax(lv.tot ? 2186 : 255);
        sb.setProgress(lv.tot ? lv.code : lv.rule);
        syncing = false;
        bMode.setText(lv.tot ? "3 colours" : "2 colours");
        setBg(bMode, lv.tot);
        bSeed.setText("Seed: " + SEED_NAMES[lv.seed]);
        bWrapL.setText(lv.wrap ? "Wrap" : "Edge");
        setBg(bWrapL, lv.wrap);
        bGrad.setText("Fade");
        setBg(bGrad, lv.grad && !lv.tot);
        bPalL.setText(CA.PAL_NAMES[lv.pal]);
        bWidth.setText("Cells " + lv.width);
    }

    void updateLineInfo() {
        int v = lv.tot ? lv.code : lv.rule;
        lineInfo.setText((lv.tot ? "Code " : "Rule ") + v + " \u00b7 " + CA.ruleNote(lv.tot, v)
            + " \u00b7 last row " + lv.density() + "% live. Tap boxes to edit the rule table."
            + (lv.seed == 1 || lv.seed == 2 ? " Tap the picture to re-roll the seed." : ""));
    }

    // ---------------------------------------------------------------- Life

    LinearLayout buildLife() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        fv = new LifeView(this);
        fv.onInfo = () -> syncLifeInfo();
        p.addView(fv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        lifeInfo = text("", 12, MUTED);
        lifeInfo.setPadding(dp(4), dp(4), dp(4), 0);
        p.addView(lifeInfo);

        p.addView(ruleRow("Born", bB, true));
        p.addView(ruleRow("Survive", bS, false));

        bRun = btn("Run", v -> {
            fv.setRunning(!fv.running);
            syncLife();
        });
        Button bStep = btn("Step", v -> {
            fv.setRunning(false);
            fv.step();
            syncLife();
        });
        Button bRand = btn("Random", v -> fv.randomFill());
        Button bClear = btn("Clear", v -> fv.clear());
        bSpeed = btn("", v -> {
            fv.speedIdx = (fv.speedIdx + 1) % LifeView.DELAY.length;
            syncLife();
        });
        p.addView(row(bRun, bStep, bRand, bClear, bSpeed));

        Button bPre = btn("Rules\u2026", v -> new AlertDialog.Builder(this).setTitle("Life-like rules")
            .setItems(PRESET_NAMES, (d, i) -> {
                java.util.Arrays.fill(fv.B, false);
                java.util.Arrays.fill(fv.S, false);
                for (char ch : PRESET_B[i].toCharArray()) if (ch >= '0' && ch <= '8') fv.B[ch - '0'] = true;
                for (char ch : PRESET_S[i].toCharArray()) if (ch >= '0' && ch <= '8') fv.S[ch - '0'] = true;
                syncLife();
            }).show());
        bBrush = btn("", v -> {
            fv.brush = (fv.brush + 1) % LifeView.BRUSHES.length;
            syncLife();
        });
        bSize = btn("", v -> {
            int ix = 0;
            for (int i = 0; i < LifeView.COLS.length; i++) if (LifeView.COLS[i] == fv.cols) ix = i;
            fv.setCols(LifeView.COLS[(ix + 1) % LifeView.COLS.length]);
            syncLife();
        });
        bWrapF = btn("", v -> {
            fv.wrap = !fv.wrap;
            syncLife();
        });
        bAge = btn("Age glow", v -> {
            fv.ageCol = !fv.ageCol;
            fv.invalidate();
            syncLife();
        });
        p.addView(row(bPre, bBrush, bSize, bWrapF, bAge));

        bPalF = btn("", v -> {
            fv.pal = (fv.pal + 1) % CA.PALS.length;
            fv.invalidate();
            syncLife();
        });
        Button bSave = btn("Save", v -> {
            addLibrary(fv.getCode());
            Toast.makeText(this, "Saved to Library", Toast.LENGTH_SHORT).show();
        });
        Button bShare = btn("Share", v -> share(fv.getCode()));
        p.addView(row(bPalF, bSave, bShare));
        return p;
    }

    LinearLayout ruleRow(String label, Button[] arr, boolean born) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = text(label, 12, MUTED);
        r.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f));
        for (int i = 0; i < 9; i++) {
            final int k = i;
            Button b = btn(String.valueOf(i), v -> {
                boolean[] a = born ? fv.B : fv.S;
                a[k] = !a[k];
                syncLife();
            });
            b.setMinimumHeight(dp(34));
            arr[i] = b;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(dp(1), dp(1), dp(1), dp(1));
            r.addView(b, lp);
        }
        return r;
    }

    void syncLife() {
        for (int i = 0; i < 9; i++) {
            setBg(bB[i], fv.B[i]);
            setBg(bS[i], fv.S[i]);
        }
        bRun.setText(fv.running ? "Pause" : "Run");
        setBg(bRun, fv.running);
        bSpeed.setText("Speed " + (fv.speedIdx + 1));
        bBrush.setText(LifeView.BRUSH_NAMES[fv.brush]);
        setBg(bBrush, fv.brush != 0);
        bSize.setText("Grid " + fv.cols);
        bWrapF.setText(fv.wrap ? "Wrap" : "Edge");
        setBg(bWrapF, fv.wrap);
        setBg(bAge, fv.ageCol);
        bPalF.setText("Colour: " + CA.PAL_NAMES[fv.pal]);
        syncLifeInfo();
    }

    void syncLifeInfo() {
        if (lifeInfo == null) return;
        lifeInfo.setText(fv.ruleText() + " \u00b7 generation " + fv.gens + " \u00b7 " + fv.population()
            + " alive \u00b7 " + (fv.brush == 0 ? "draw with a finger" : "tap to stamp a " + LifeView.BRUSH_NAMES[fv.brush].toLowerCase()));
    }

    // ---------------------------------------------------------------- Library

    LinearLayout buildLibrary() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        Button imp = btn("Import from clipboard", v -> importClipboard());
        Button all = btn("Share all", v -> {
            ArrayList<String[]> l = loadLibrary();
            StringBuilder s = new StringBuilder();
            for (String[] e : l) s.append(e[1]).append('\n');
            if (s.length() == 0) Toast.makeText(this, "Nothing saved yet", Toast.LENGTH_SHORT).show();
            else share(s.toString().trim());
        });
        p.addView(row(imp, all));
        TextView hint = text("Saved patterns are shared as one line of text. Paste lines you receive back in with Import.", 12, MUTED);
        hint.setPadding(dp(4), dp(2), dp(4), dp(4));
        p.addView(hint);
        ScrollView sv = new ScrollView(this);
        libList = new LinearLayout(this);
        libList.setOrientation(LinearLayout.VERTICAL);
        sv.addView(libList);
        p.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return p;
    }

    ArrayList<String[]> loadLibrary() {
        ArrayList<String[]> out = new ArrayList<>();
        String raw = sp.getString("lib", "");
        if (raw.isEmpty()) return out;
        for (String line : raw.split("\n")) {
            int k = line.indexOf('\u0001');
            if (k > 0) out.add(new String[]{line.substring(0, k), line.substring(k + 1)});
        }
        return out;
    }

    void saveLibrary(ArrayList<String[]> l) {
        StringBuilder s = new StringBuilder();
        for (String[] e : l) s.append(e[0]).append('\u0001').append(e[1]).append('\n');
        sp.edit().putString("lib", s.toString()).apply();
    }

    String describe(String code) {
        java.util.HashMap<String, String> m = CA.kv(code);
        if (code.startsWith("LINE")) {
            boolean tot = CA.gi(m, "t", 0) == 1;
            return (tot ? "3-colour code " + CA.gi(m, "c", 0) : "Rule " + CA.gi(m, "r", 0))
                + " \u00b7 " + CA.gi(m, "w", 128) + " cells \u00b7 " + SEED_NAMES[Math.max(0, Math.min(3, CA.gi(m, "s", 0)))] + " seed";
        }
        String b = m.get("B"), s = m.get("S");
        return "Life B" + (b == null || b.equals("-") ? "" : b) + "/S" + (s == null || s.equals("-") ? "" : s)
            + (m.containsKey("cells") && !"-".equals(m.get("cells")) ? " \u00b7 with pattern" : "");
    }

    void addLibrary(String code) {
        ArrayList<String[]> l = loadLibrary();
        String name = describe(code).replace("\u00b7", "-");
        l.add(0, new String[]{name, code.replace('\n', ' ')});
        saveLibrary(l);
    }

    void rebuildLibrary() {
        libList.removeAllViews();
        ArrayList<String[]> l = loadLibrary();
        if (l.isEmpty()) {
            TextView t = text("Nothing saved yet. Use Save on the Lines or Life tab.", 14, MUTED);
            t.setPadding(dp(8), dp(24), dp(8), 0);
            libList.addView(t);
            return;
        }
        for (int i = 0; i < l.size(); i++) {
            final int ix = i;
            final String code = l.get(i)[1];
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(6), dp(6), dp(6), dp(6));
            GradientDrawable g = new GradientDrawable();
            g.setColor(PANEL);
            g.setCornerRadius(dp(10));
            r.setBackground(g);

            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (code.startsWith("LINE")) {
                iv.setImageBitmap(thumb(code));
            } else {
                iv.setImageBitmap(lifeThumb());
            }
            r.addView(iv, new LinearLayout.LayoutParams(dp(64), dp(64)));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(10), 0, dp(6), 0);
            col.addView(text(l.get(i)[0], 14, TXT));
            col.addView(text(code.length() > 70 ? code.substring(0, 70) + "\u2026" : code, 10, MUTED));
            r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            Button open = btn("Open", v -> {
                if (code.startsWith("LINE")) {
                    lv.applyCode(code);
                    syncLine();
                    selectTab(0);
                } else {
                    fv.setRunning(false);
                    fv.applyCode(code);
                    syncLife();
                    selectTab(1);
                }
            });
            Button sh = btn("Share", v -> share(code));
            Button del = btn("\u2715", v -> {
                ArrayList<String[]> cur = loadLibrary();
                if (ix < cur.size()) cur.remove(ix);
                saveLibrary(cur);
                rebuildLibrary();
            });
            LinearLayout bc = new LinearLayout(this);
            bc.setOrientation(LinearLayout.VERTICAL);
            bc.addView(open, new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
            bc.addView(sh, new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(bc);
            r.addView(del, new LinearLayout.LayoutParams(dp(40), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(2), dp(3), dp(2), dp(3));
            libList.addView(r, lp);
        }
    }

    Bitmap thumb(String code) {
        java.util.HashMap<String, String> m = CA.kv(code);
        boolean tot = CA.gi(m, "t", 0) == 1;
        int pal = Math.max(0, Math.min(CA.PALS.length - 1, CA.gi(m, "p", 0)));
        boolean[] cu = new boolean[CA.CUSTOM_N];
        String cs = m.get("cu");
        if (cs != null && !cs.equals("-")) {
            for (String t : cs.split(",")) {
                try {
                    int i = Integer.parseInt(t);
                    if (i >= 0 && i < CA.CUSTOM_N) cu[i] = true;
                } catch (Exception ignored) {
                }
            }
        }
        int seed = Math.max(0, Math.min(3, CA.gi(m, "s", 0)));
        byte[][] g = CA.lines(tot, Math.max(0, Math.min(255, CA.gi(m, "r", 30))), Math.max(0, Math.min(2186, CA.gi(m, "c", 0))),
            64, seed, CA.gl(m, "rs", 1), cu, CA.gi(m, "wrap", 1) == 1, 64);
        return CA.render(g, 2f, pal, CA.gi(m, "g", 1) == 1, tot);
    }

    Bitmap lifeThumb() {
        byte[][] g = new byte[16][16];
        int[][] glider = {{0, 1}, {1, 2}, {2, 0}, {2, 1}, {2, 2}};
        for (int[] c : glider) g[4 + c[0] * 2][4 + c[1] * 2] = 1;
        return CA.render(g, 6f, 0, false, false);
    }

    void importClipboard() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        int n = 0;
        try {
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                if (cs != null) {
                    for (String line : cs.toString().split("\n")) {
                        String t = line.trim();
                        if (t.startsWith("LINE ") || t.startsWith("LIFE ")) {
                            addLibrary(t);
                            n++;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        Toast.makeText(this, n == 0 ? "No LINE/LIFE codes found on the clipboard" : "Imported " + n, Toast.LENGTH_SHORT).show();
        rebuildLibrary();
    }

    void share(String s) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, s);
        startActivity(Intent.createChooser(i, "Share"));
    }

    // ---------------------------------------------------------------- PNG

    void exportPng() {
        int w = lv.width;
        int cell = Math.max(1, 1080 / w);
        int rows = Math.min(2000, 1920 / cell);
        byte[][] g = CA.lines(lv.tot, lv.rule, lv.code, w, lv.seed, lv.rs, lv.custom, lv.wrap, rows);
        Bitmap bm = CA.render(g, cell, lv.pal, lv.grad, lv.tot);
        String name = "rule-garden-" + (lv.tot ? "c" + lv.code : "r" + lv.rule) + "-" + (System.currentTimeMillis() / 1000) + ".png";
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/RuleGarden");
                Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                OutputStream os = getContentResolver().openOutputStream(u);
                bm.compress(Bitmap.CompressFormat.PNG, 100, os);
                os.close();
                Toast.makeText(this, "Saved to Pictures/RuleGarden", Toast.LENGTH_LONG).show();
            } else {
                File dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
                File f = new File(dir, name);
                FileOutputStream os = new FileOutputStream(f);
                bm.compress(Bitmap.CompressFormat.PNG, 100, os);
                os.close();
                Toast.makeText(this, "Saved " + f.getAbsolutePath(), Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Could not save the image", Toast.LENGTH_SHORT).show();
        }
    }
}
