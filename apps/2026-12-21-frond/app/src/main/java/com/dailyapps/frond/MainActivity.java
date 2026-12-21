package com.dailyapps.frond;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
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
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity {
    static final int BG = 0xFF0E1015, PANEL = 0xFF171A21, CARD = 0xFF222632, SEL = 0xFF2F5B2A;
    static final int TXT = 0xFFE8EAF0, DIM = 0xFF8E95A6, ACC = 0xFF7CE06A;
    static final String[] TAB_NAMES = {"Shapes", "Rules", "Tune", "Look", "Saved"};

    interface Fmt { String f(int v); }
    interface Setter { void set(int v); }
    interface Getter { int get(); }

    class Slider {
        int min;
        String label;
        SeekBar sb;
        TextView tv;
        Fmt fmt;
        Setter set;
        Getter get;

        void setValue(int v) {
            syncing = true;
            sb.setProgress(v - min);
            tv.setText(label + ": " + fmt.f(v));
            syncing = false;
        }
    }

    Store store;
    Design cur;
    Geo geo;
    FrondView fv;
    TextView nameTv, infoTv;
    final LinearLayout[] panels = new LinearLayout[5];
    final TextView[] tabs = new TextView[5];
    int tab = 0;
    ScrollView scroll;
    boolean syncing = false;
    long lastBuildMs = 0;
    final ArrayList<Slider> sliders = new ArrayList<>();
    EditText axiomEt, rulesEt, saveNameEt;
    int surpriseCount = 0;

    int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    GradientDrawable round(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    TextView text(String s, int sizeSp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        t.setTextColor(color);
        return t;
    }

    TextView button(String label, View.OnClickListener l) {
        TextView t = text(label, 14, TXT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(CARD, 10));
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        t.setMinHeight(dp(44));
        t.setOnClickListener(l);
        return t;
    }

    TextView chip(String label, boolean sel, View.OnClickListener l) {
        TextView t = button(label, l);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setBackground(round(sel ? SEL : CARD, 10));
        if (sel) t.setTextColor(ACC);
        return t;
    }

    LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        r.setLayoutParams(lp);
        return r;
    }

    void addWeighted(LinearLayout r, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(3);
        lp.rightMargin = dp(3);
        r.addView(v, lp);
    }

    void addFilled(LinearLayout r) {
        View v = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 1, 1f);
        r.addView(v, lp);
    }

    EditText edit(String hint, boolean multi) {
        EditText e = new EditText(this);
        e.setTextColor(TXT);
        e.setHintTextColor(DIM);
        e.setHint(hint);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setTypeface(Typeface.MONOSPACE);
        e.setBackground(round(CARD, 8));
        e.setPadding(dp(10), dp(8), dp(10), dp(8));
        int type = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        if (multi) {
            type |= InputType.TYPE_TEXT_FLAG_MULTI_LINE;
            e.setMinLines(4);
            e.setGravity(Gravity.TOP);
        } else {
            e.setSingleLine(true);
        }
        e.setInputType(type);
        return e;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        cur = store.loadCurrent();
        if (cur == null) cur = Presets.all().get(0);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        // top bar
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(12), dp(4), dp(8), dp(4));
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        nameTv = text("", 17, ACC);
        nameTv.setTypeface(Typeface.DEFAULT_BOLD);
        nameTv.setSingleLine(true);
        infoTv = text("", 12, DIM);
        infoTv.setSingleLine(true);
        titles.addView(nameTv);
        titles.addView(infoTv);
        top.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView grow = button("Grow", v -> fv.grow());
        TextView sur = button("Surprise", v -> surprise());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.leftMargin = dp(6);
        top.addView(grow, blp);
        top.addView(sur, new LinearLayout.LayoutParams(blp));
        root.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        fv = new FrondView(this);
        root.addView(fv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // tabs
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setBackgroundColor(PANEL);
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            TextView t = text(TAB_NAMES[i], 14, DIM);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(dp(46));
            t.setOnClickListener(v -> showTab(idx));
            tabs[i] = t;
            tabRow.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(tabRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll = new ScrollView(this);
        scroll.setBackgroundColor(PANEL);
        FrameHolder holder = new FrameHolder(this);
        scroll.addView(holder, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        for (int i = 0; i < 5; i++) {
            LinearLayout p = new LinearLayout(this);
            p.setOrientation(LinearLayout.VERTICAL);
            p.setPadding(dp(10), dp(4), dp(10), dp(14));
            panels[i] = p;
            holder.addView(p, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        int ph = (int) (getResources().getDisplayMetrics().heightPixels * 0.36f);
        if (ph < dp(210)) ph = dp(210);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ph));
        setContentView(root);

        buildShapes();
        buildRules();
        buildTune();
        showTab(0);

        sync();
        rebuild(true);

        handleIncoming(getIntent());
    }

    /** Simple vertical container so panels can be toggled. */
    static class FrameHolder extends LinearLayout {
        FrameHolder(Context c) {
            super(c);
            setOrientation(VERTICAL);
        }
    }

    void handleIncoming(Intent in) {
        if (in == null) return;
        if (Intent.ACTION_SEND.equals(in.getAction())) {
            String t = in.getStringExtra(Intent.EXTRA_TEXT);
            if (t != null) {
                Design d = Design.fromCode(t);
                if (d != null) {
                    d.id = 0;
                    loadDesign(d);
                    Toast.makeText(this, "Imported \u201C" + d.name + "\u201D", Toast.LENGTH_SHORT).show();
                }
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        syncFromFields();
        store.saveCurrent(cur);
    }

    // ---------------------------------------------------------------- core

    void rebuild(boolean animate) {
        long t0 = System.currentTimeMillis();
        geo = LSystem.build(cur);
        fv.setGeo(geo, cur.bg, animate);
        lastBuildMs = System.currentTimeMillis() - t0;
        updateInfo();
    }

    void updateInfo() {
        nameTv.setText(cur.name);
        StringBuilder s = new StringBuilder();
        s.append(geo.iters).append(geo.iters == 1 ? " step" : " steps");
        if (geo.iters < geo.wanted) s.append(" (of ").append(geo.wanted).append(", too big)");
        s.append(" \u00B7 ").append(geo.n).append(" lines");
        if (geo.capped) s.append(" (limited)");
        if (geo.n == 0) s.append(" \u00B7 nothing to draw: use F or G");
        infoTv.setText(s.toString());
    }

    void loadDesign(Design d) {
        cur = d.copy();
        if (cur.iter < 1) cur.iter = 1;
        sync();
        rebuild(true);
        if (tab == 3) refreshLook();
        if (tab == 4) refreshSaved();
    }

    void sync() {
        if (axiomEt != null) axiomEt.setText(cur.axiom);
        if (rulesEt != null) rulesEt.setText(cur.rules);
        if (saveNameEt != null) saveNameEt.setText(cur.name);
        for (Slider s : sliders) s.setValue(s.get.get());
    }

    void syncFromFields() {
        // keep any typed-but-unapplied text out of the saved design (only applied text counts)
    }

    void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        View f = getCurrentFocus();
        if (imm != null && f != null) imm.hideSoftInputFromWindow(f.getWindowToken(), 0);
    }

    void showTab(int i) {
        tab = i;
        for (int k = 0; k < 5; k++) {
            panels[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
            tabs[k].setTextColor(k == i ? ACC : DIM);
            tabs[k].setTypeface(k == i ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            tabs[k].setBackgroundColor(k == i ? 0xFF1F2430 : PANEL);
        }
        if (i == 3) refreshLook();
        if (i == 4) refreshSaved();
        scroll.scrollTo(0, 0);
    }

    // ---------------------------------------------------------------- shapes

    void buildShapes() {
        LinearLayout p = panels[0];
        p.removeAllViews();
        TextView hint = text("Pick a starting shape. Everything can be edited afterwards.", 12, DIM);
        p.addView(hint);
        final ArrayList<Design> all = Presets.all();
        LinearLayout r = null;
        for (int i = 0; i < all.size(); i++) {
            if (i % 2 == 0) {
                r = row();
                p.addView(r);
            }
            final Design d = all.get(i);
            TextView b = button(d.name, v -> {
                loadDesign(d);
                Toast.makeText(this, d.name, Toast.LENGTH_SHORT).show();
            });
            addWeighted(r, b);
        }
        TextView surp = button("Surprise me with a random plant", v -> surprise());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        p.addView(surp, lp);
    }

    void surprise() {
        Random r = new Random();
        Design d = new Design();
        surpriseCount++;
        d.name = "Surprise " + surpriseCount;
        String rules;
        if (r.nextBoolean()) {
            String[] bits = {"[+F]", "[-F]", "[+F][-F]", "F", "+F", "-F", "F", "[++F]", "[--F]"};
            StringBuilder sb = new StringBuilder("F=F");
            int k = 4 + r.nextInt(4);
            for (int i = 0; i < k; i++) sb.append(bits[r.nextInt(bits.length)]);
            d.axiom = "F";
            rules = sb.toString();
        } else {
            String[] bits = {"[+X]", "[-X]", "[+X][-X]", "F", "+", "-", "F", "[+FX]", "[-FX]"};
            StringBuilder sb = new StringBuilder("X=F");
            int k = 3 + r.nextInt(3);
            boolean hasX = false;
            for (int i = 0; i < k; i++) {
                String b = bits[r.nextInt(bits.length)];
                if (b.indexOf('X') >= 0) hasX = true;
                sb.append(b);
            }
            if (!hasX) sb.append("[+X]X");
            d.axiom = "X";
            rules = sb.toString();
            if (r.nextBoolean()) rules += "\nF=FF";
        }
        d.rules = rules;
        int best = 2;
        for (int i = 2; i <= 9; i++) {
            int sz = LSystem.sizeAt(d.axiom, d.rules, i);
            if (sz <= 20000) best = i; else break;
        }
        d.iter = best;
        d.angle = Math.round((12f + r.nextFloat() * 33f) * 2f) / 2f;
        d.start = 90f;
        d.angJit = r.nextFloat() * 9f;
        d.lenJit = r.nextFloat() * 0.2f;
        d.shrink = 0.8f + r.nextFloat() * 0.2f;
        d.thick = 1.5f + r.nextFloat() * 2.5f;
        d.taper = 0.7f + r.nextFloat() * 0.25f;
        int[] pals = {0, 1, 2, 3, 4, 6};
        Presets.applyPalette(d, pals[r.nextInt(pals.length)]);
        d.mode = r.nextInt(4) == 0 ? 2 : 0;
        d.tips = r.nextInt(5) < 2;
        d.seed = r.nextInt(100000);
        loadDesign(d);
    }

    // ---------------------------------------------------------------- rules

    void buildRules() {
        LinearLayout p = panels[1];
        p.removeAllViews();
        p.addView(text("Starting string (axiom)", 12, DIM));
        axiomEt = edit("F", false);
        p.addView(axiomEt);
        TextView l2 = text("Rewrite rules, one per line, like F=F[+F]F[-F]F", 12, DIM);
        l2.setPadding(0, dp(8), 0, 0);
        p.addView(l2);
        rulesEt = edit("X=F[+X]F[-X]", true);
        p.addView(rulesEt);
        LinearLayout r = row();
        addWeighted(r, button("Apply and grow", v -> applyRules()));
        p.addView(r);
        TextView help = text("F or G  draw forward\nf  move without drawing\n+ and -  turn by the branch angle\n|  turn around\n[ and ]  start and end a branch\n*  draw a blossom dot\nOther letters (X, A, B...) only help build the shape.\n\nGive one letter several rules and one is picked at random each time, so every plant grows differently. Use the dice on the Tune tab for a new roll.", 12, DIM);
        help.setPadding(0, dp(10), 0, 0);
        p.addView(help);
    }

    void applyRules() {
        String ax = axiomEt.getText().toString().replaceAll("\\s+", "");
        if (ax.length() == 0) {
            Toast.makeText(this, "The axiom can't be empty", Toast.LENGTH_SHORT).show();
            return;
        }
        if (ax.length() > 500) ax = ax.substring(0, 500);
        cur.axiom = ax;
        cur.rules = rulesEt.getText().toString().trim();
        hideKeyboard();
        rebuild(true);
    }

    // ---------------------------------------------------------------- tune

    Slider addSlider(LinearLayout parent, String label, int min, int max, Fmt fmt, Getter get, Setter set) {
        final Slider s = new Slider();
        s.min = min; s.label = label; s.fmt = fmt; s.get = get; s.set = set;
        s.tv = text(label, 13, TXT);
        s.tv.setPadding(0, dp(8), 0, 0);
        s.sb = new SeekBar(this);
        s.sb.setMax(max - min);
        s.sb.setPadding(dp(14), dp(6), dp(14), dp(6));
        s.sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int pr, boolean user) {
                int v = s.min + pr;
                s.tv.setText(s.label + ": " + s.fmt.f(v));
                if (syncing || !user) return;
                s.set.set(v);
                if (lastBuildMs < 60) rebuild(false);
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) { }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                rebuild(false);
            }
        });
        parent.addView(s.tv);
        parent.addView(s.sb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36)));
        sliders.add(s);
        return s;
    }

    void buildTune() {
        LinearLayout p = panels[2];
        p.removeAllViews();
        sliders.clear();
        addSlider(p, "Steps", 1, 14, v -> "" + v, () -> cur.iter, v -> cur.iter = v);
        addSlider(p, "Branch angle", 0, 1800, v -> String.format(Locale.US, "%.1f\u00B0", v / 10f),
                () -> Math.round(cur.angle * 10f), v -> cur.angle = v / 10f);
        addSlider(p, "Grows towards", 0, 359, v -> v + "\u00B0", () -> Math.round(cur.start), v -> cur.start = v);
        addSlider(p, "Angle wobble", 0, 300, v -> String.format(Locale.US, "%.1f\u00B0", v / 10f),
                () -> Math.round(cur.angJit * 10f), v -> cur.angJit = v / 10f);
        addSlider(p, "Length wobble", 0, 50, v -> v + "%", () -> Math.round(cur.lenJit * 100f), v -> cur.lenJit = v / 100f);
        addSlider(p, "Branch shrink", 50, 100, v -> v + "%", () -> Math.round(cur.shrink * 100f), v -> cur.shrink = v / 100f);
        addSlider(p, "Thickness", 2, 100, v -> String.format(Locale.US, "%.1f", v / 10f),
                () -> Math.round(cur.thick * 10f), v -> cur.thick = v / 10f);
        addSlider(p, "Branch taper", 40, 100, v -> v + "%", () -> Math.round(cur.taper * 100f), v -> cur.taper = v / 100f);
        LinearLayout r = row();
        addWeighted(r, button("Roll the dice (new random seed)", v -> {
            cur.seed = new Random().nextInt(1000000);
            rebuild(true);
        }));
        p.addView(r);
        TextView t = text("Wobbles and multi-rule shapes use the seed, so a design always redraws exactly the same until you roll again. Pinch to zoom, drag to pan, double-tap to fit.", 12, DIM);
        t.setPadding(0, dp(8), 0, 0);
        p.addView(t);
    }

    // ---------------------------------------------------------------- look

    void refreshLook() {
        LinearLayout p = panels[3];
        p.removeAllViews();
        p.addView(text("Palette", 12, DIM));
        int sel = Presets.paletteOf(cur);
        LinearLayout r = null;
        for (int i = 0; i < Presets.PALS.length; i++) {
            if (i % 4 == 0) {
                r = row();
                p.addView(r);
            }
            final int idx = i;
            TextView c = chip(Presets.PAL_NAMES[i], sel == i, v -> {
                Presets.applyPalette(cur, idx);
                rebuild(false);
                refreshLook();
            });
            c.setPadding(dp(4), dp(8), dp(4), dp(8));
            GradientDrawable g = round(sel == i ? SEL : CARD, 10);
            g.setStroke(dp(3), Presets.PALS[i][1]);
            c.setBackground(g);
            addWeighted(r, c);
        }
        TextView l2 = text("Colour along the plant", 12, DIM);
        l2.setPadding(0, dp(10), 0, 0);
        p.addView(l2);
        r = null;
        for (int i = 0; i < 4; i++) {
            if (i % 2 == 0) {
                r = row();
                p.addView(r);
            }
            final int idx = i;
            addWeighted(r, chip(Presets.MODE_NAMES[i], cur.mode == i, v -> {
                cur.mode = idx;
                rebuild(false);
                refreshLook();
            }));
        }
        TextView l3 = text("Blossoms", 12, DIM);
        l3.setPadding(0, dp(10), 0, 0);
        p.addView(l3);
        LinearLayout r3 = row();
        addWeighted(r3, chip(cur.tips ? "Blossoms on every branch tip: on" : "Blossoms on every branch tip: off", cur.tips, v -> {
            cur.tips = !cur.tips;
            rebuild(false);
            refreshLook();
        }));
        p.addView(r3);
        TextView l4 = text("Use * in the rules to place a blossom exactly where you want one.", 12, DIM);
        l4.setPadding(0, dp(6), 0, 0);
        p.addView(l4);
    }

    // ---------------------------------------------------------------- saved

    void refreshSaved() {
        LinearLayout p = panels[4];
        p.removeAllViews();
        saveNameEt = edit("Name", false);
        saveNameEt.setTypeface(Typeface.DEFAULT);
        saveNameEt.setText(cur.name);
        p.addView(saveNameEt);
        LinearLayout r = row();
        addWeighted(r, button("Save", v -> saveCurrent()));
        addWeighted(r, button("Export PNG", v -> exportPng()));
        p.addView(r);
        LinearLayout r2 = row();
        addWeighted(r2, button("Share code", v -> shareCode()));
        addWeighted(r2, button("Paste code", v -> pasteCode()));
        p.addView(r2);

        ArrayList<Design> list = store.list();
        TextView head = text(list.isEmpty() ? "Nothing saved yet." : "Your collection (" + list.size() + ")", 12, DIM);
        head.setPadding(0, dp(12), 0, dp(2));
        p.addView(head);
        for (final Design d : list) {
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setBackground(round(CARD, 10));
            item.setPadding(dp(8), dp(8), dp(8), dp(8));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.topMargin = dp(6);
            ImageView iv = new ImageView(this);
            File tf = store.thumb(d.id);
            if (tf.exists()) {
                Bitmap bm = BitmapFactory.decodeFile(tf.getAbsolutePath());
                if (bm != null) iv.setImageBitmap(bm);
            }
            iv.setBackground(round(d.bg, 6));
            item.addView(iv, new LinearLayout.LayoutParams(dp(64), dp(64)));
            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            mid.setPadding(dp(10), 0, dp(6), 0);
            TextView nm = text(d.name, 15, TXT);
            nm.setSingleLine(true);
            TextView sub = text(d.iter + " steps \u00B7 " + String.format(Locale.US, "%.1f", d.angle) + "\u00B0", 12, DIM);
            mid.addView(nm);
            mid.addView(sub);
            item.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView del = button("Delete", v -> {
                store.delete(d.id);
                refreshSaved();
            });
            del.setTextColor(0xFFFF8A80);
            item.addView(del);
            item.setOnClickListener(v -> {
                loadDesign(d);
                Toast.makeText(this, "Opened " + d.name, Toast.LENGTH_SHORT).show();
            });
            p.addView(item, ilp);
        }
    }

    void saveCurrent() {
        String nm = saveNameEt.getText().toString().trim();
        if (nm.length() == 0) nm = "Untitled";
        if (nm.length() > 40) nm = nm.substring(0, 40);
        boolean keepId = cur.id != 0 && store.has(cur.id) && nm.equals(cur.name);
        cur.name = nm;
        if (!keepId) cur.id = System.currentTimeMillis();
        store.put(cur);
        try {
            Bitmap bm = Renderer.render(geo, cur.bg, 192, 192);
            FileOutputStream fo = new FileOutputStream(store.thumb(cur.id));
            bm.compress(Bitmap.CompressFormat.PNG, 100, fo);
            fo.close();
        } catch (Exception e) {
            // thumbnail is optional
        }
        hideKeyboard();
        updateInfo();
        refreshSaved();
        Toast.makeText(this, "Saved \u201C" + nm + "\u201D", Toast.LENGTH_SHORT).show();
    }

    void shareCode() {
        Design c = cur.copy();
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, c.toCode());
        startActivity(Intent.createChooser(i, "Share this Frond"));
    }

    void pasteCode() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData cd = cm.getPrimaryClip();
            String t = null;
            if (cd != null && cd.getItemCount() > 0 && cd.getItemAt(0).getText() != null) {
                t = cd.getItemAt(0).getText().toString();
            }
            Design d = Design.fromCode(t);
            if (d == null) {
                Toast.makeText(this, "Copy a Frond code first", Toast.LENGTH_SHORT).show();
                return;
            }
            d.id = 0;
            loadDesign(d);
            Toast.makeText(this, "Imported \u201C" + d.name + "\u201D", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't read the clipboard", Toast.LENGTH_SHORT).show();
        }
    }

    void exportPng() {
        if (geo == null || geo.n == 0) {
            Toast.makeText(this, "Nothing to export yet", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT < 29) {
            Toast.makeText(this, "PNG export needs Android 10 or newer", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            Bitmap bm = Renderer.render(geo, cur.bg, 1600, 1600);
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, "frond_" + System.currentTimeMillis() + ".png");
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Frond");
            Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (u == null) throw new Exception("no uri");
            OutputStream os = getContentResolver().openOutputStream(u);
            bm.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.close();
            Toast.makeText(this, "Saved to Pictures/Frond", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Export failed", Toast.LENGTH_SHORT).show();
        }
    }
}
