package com.dailyapps.loomdraft;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.BitmapShader;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity {
    private static final String[] TABS = {"Draft", "Cloth", "Weave", "Plan", "Saved"};

    private Draft draft;
    private final ArrayDeque<Draft> undo = new ArrayDeque<>();
    private SharedPreferences prefs;
    private SharedPreferences library;
    private LinearLayout tabs;
    private LinearLayout body;
    private int tab = 0;
    private DraftView draftView;
    private boolean drawMode;
    private int color;
    private boolean back;
    private int zoom = 2;
    private boolean threadingMode;
    private int pickAt;
    private int endAt;
    private final Random random = new Random();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Ui.ACCENT);
        prefs = getSharedPreferences("loom", MODE_PRIVATE);
        library = getSharedPreferences("drafts", MODE_PRIVATE);
        String saved = prefs.getString("current", null);
        if (saved != null) {
            try {
                draft = Draft.fromWif(saved);
            } catch (IllegalArgumentException e) {
                draft = null;
            }
        }
        if (draft == null) draft = Draft.preset(3);
        pickAt = prefs.getInt("pick", 0);
        endAt = prefs.getInt("end", 0);

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        tabs = Ui.row(this);
        tabs.setPadding(dp(4), dp(4), dp(4), dp(4));
        root.addView(tabs);
        body = Ui.column(this);
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
        show(state == null ? 0 : state.getInt("tab", 0));
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    @Override
    protected void onPause() {
        super.onPause();
        save();
    }

    private void save() {
        prefs.edit().putString("current", draft.toWif()).putInt("pick", pickAt).putInt("end", endAt).apply();
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private void show(int which) {
        tab = which;
        tabs.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int n = i;
            TextView t = Ui.chip(this, TABS[i], i == tab, v -> show(n));
            t.setPadding(0, 0, 0, 0);
            Ui.addWeighted(tabs, t);
        }
        body.removeAllViews();
        draftView = null;
        if (tab == 2) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (tab == 0) draftScreen();
        else if (tab == 1) clothScreen();
        else if (tab == 2) weaveScreen();
        else if (tab == 3) planScreen();
        else savedScreen();
    }

    private LinearLayout strip() {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(this);
        row.setPadding(dp(4), 0, dp(4), 0);
        scroll.addView(row);
        body.addView(scroll);
        return row;
    }

    private void pushUndo() {
        undo.push(draft.copy());
        while (undo.size() > 60) undo.removeLast();
    }

    /** Apply a change from a button or menu, then rebuild the screen. */
    private void change(Runnable r) {
        pushUndo();
        r.run();
        save();
        show(tab);
    }

    private void choose(String title, String[] items, final Chosen c) {
        new AlertDialog.Builder(this).setTitle(title)
                .setItems(items, (d, which) -> c.pick(which)).show();
    }

    private interface Chosen {
        void pick(int which);
    }

    // ---------------------------------------------------------------- draft tab

    private void draftScreen() {
        LinearLayout tools = strip();
        Ui.add(tools, Ui.chip(this, "Patterns", false, v -> choose("Start from a pattern", Draft.PRESETS,
                w -> change(() -> {
                    draft = Draft.preset(w);
                    pickAt = endAt = 0;
                }))));
        Ui.add(tools, Ui.chip(this, "Undo", false, v -> {
            if (undo.isEmpty()) {
                toast("Nothing to undo");
                return;
            }
            draft = undo.pop();
            save();
            show(0);
        }));
        Ui.add(tools, Ui.chip(this, drawMode ? "Drag: draws" : "Drag: pans", drawMode, v -> {
            drawMode = !drawMode;
            show(0);
        }));
        Ui.add(tools, Ui.chip(this, "Fit", false, v -> {
            if (draftView != null) draftView.fit();
        }));
        Ui.add(tools, Ui.chip(this, "Threading…", false, v -> choose("Threading order", Draft.THREADINGS,
                w -> change(() -> draft.makeThreading(w, random)))));
        Ui.add(tools, Ui.chip(this, "Tie-up…", false, v -> choose("Tie-up", Draft.TIEUPS,
                w -> change(() -> draft.makeTieup(w, random)))));
        Ui.add(tools, Ui.chip(this, "Treadling…", false, v -> choose("Treadling order", Draft.TREADLINGS,
                w -> change(() -> draft.makeTreadling(w, random)))));
        Ui.add(tools, Ui.chip(this, "Stripes…", false, v -> stripeDialog()));
        Ui.add(tools, Ui.chip(this, "Surprise me", false, v -> change(this::surprise)));
        Ui.add(tools, Ui.chip(this, "?", false, v -> help()));

        draftView = new DraftView(this);
        draftView.draft = draft;
        draftView.drawMode = drawMode;
        draftView.color = color;
        final TextView stats = Ui.text(this, "", 13, Ui.MUTED);
        draftView.setListener(new DraftView.Listener() {
            @Override
            public void onBeforeEdit() {
                pushUndo();
            }

            @Override
            public void onEdited() {
                save();
                stats.setText(analysis());
            }
        });
        body.addView(draftView, new LinearLayout.LayoutParams(-1, 0, 1f));
        draftView.post(draftView::fit);

        stats.setText(analysis());
        stats.setPadding(dp(10), dp(4), dp(10), dp(2));
        body.addView(stats);

        LinearLayout swatches = Ui.row(this);
        swatches.setPadding(dp(4), 0, dp(4), 0);
        for (int i = 0; i < Draft.COLORS; i++) {
            final int n = i;
            TextView s = new TextView(this);
            s.setGravity(Gravity.CENTER);
            s.setText(i == color ? "●" : "");
            s.setTextSize(18);
            s.setTextColor(Ui.isDark(draft.palette[i]) ? Color.WHITE : Ui.INK);
            s.setMinHeight(dp(44));
            s.setBackground(Ui.round(this, draft.palette[i], 8));
            s.setOnClickListener(v -> {
                if (color == n) {
                    editColor(n);
                } else {
                    color = n;
                    show(0);
                }
            });
            Ui.addWeighted(swatches, s);
        }
        body.addView(swatches);

        LinearLayout sizes = strip();
        stepper(sizes, "Shafts", draft.shafts, 2, v -> draft.setShafts(v));
        stepper(sizes, "Treadles", draft.treadles, 2, v -> draft.setTreadles(v));
        stepper(sizes, "Ends", draft.ends(), 4, v -> draft.setEnds(v));
        stepper(sizes, "Picks", draft.picks(), 4, v -> draft.setPicks(v));
    }

    private void stepper(LinearLayout row, String name, int value, int step, final Chosen set) {
        Ui.add(row, Ui.chip(this, "−", false, v -> change(() -> set.pick(value - (step == 4 ? 4 : 1)))));
        Ui.add(row, Ui.text(this, name + " " + value, 14, Ui.INK));
        Ui.add(row, Ui.chip(this, "+", false, v -> change(() -> set.pick(value + (step == 4 ? 4 : 1)))));
    }

    private static String floatText(int n) {
        return n < 0 ? "loose!" : String.valueOf(n);
    }

    private String analysis() {
        int a = draft.longestFloat(true, true);
        int b = draft.longestFloat(false, true);
        int c = draft.longestFloat(true, false);
        int d = draft.longestFloat(false, false);
        String s = "Longest float  face: warp " + floatText(a) + ", weft " + floatText(b)
                + "  ·  back: warp " + floatText(c) + ", weft " + floatText(d)
                + "  ·  " + draft.warpPercent() + "% warp shows";
        if (a < 0 || b < 0 || c < 0 || d < 0) s += "\n⚠ Some threads never interlace: this would fall apart.";
        else if (Math.max(Math.max(a, b), Math.max(c, d)) > 7) s += "\n⚠ Long floats may snag.";
        return s;
    }

    private void surprise() {
        draft.name = "Surprise";
        if (draft.shafts < 4) draft.setShafts(4);
        draft.makeThreading(random.nextInt(Draft.THREADINGS.length), random);
        draft.makeTieup(random.nextBoolean() ? 1 : random.nextInt(Draft.TIEUPS.length - 1), random);
        draft.makeTreadling(random.nextInt(4), random);
        int a = random.nextInt(Draft.COLORS);
        int b = (a + 1 + random.nextInt(Draft.COLORS - 1)) % Draft.COLORS;
        int c = random.nextInt(Draft.COLORS);
        int n = 1 << random.nextInt(4);
        Draft.stripes(draft.warpColor, n, a, n, random.nextBoolean() ? a : c);
        Draft.stripes(draft.weftColor, n, b, n, random.nextBoolean() ? b : c);
    }

    private void stripeDialog() {
        final String[] counts = {"Solid", "1 and 1", "2 and 2", "4 and 4", "8 and 8", "6 and 2"};
        final int[][] sizes = {{1, 0}, {1, 1}, {2, 2}, {4, 4}, {8, 8}, {6, 2}};
        choose("Stripes in selected colour " + (color + 1) + " with…", counts, w -> {
            if (w == 0) {
                stripeTarget(sizes[0], color);
                return;
            }
            String[] others = new String[Draft.COLORS];
            for (int i = 0; i < others.length; i++) {
                int col = draft.palette[i];
                others[i] = "Colour " + (i + 1) + String.format(Locale.US, "  (#%06X)", col & 0xFFFFFF);
            }
            choose("Second colour", others, o -> stripeTarget(sizes[w], o));
        });
    }

    private void stripeTarget(final int[] size, final int second) {
        choose("Apply to", new String[]{"Warp", "Weft", "Both"}, w -> change(() -> {
            if (w != 1) Draft.stripes(draft.warpColor, size[0], color, size[1], second);
            if (w != 0) Draft.stripes(draft.weftColor, size[0], color, size[1], second);
        }));
    }

    private void editColor(final int slot) {
        final float[] hsv = new float[3];
        Color.colorToHSV(draft.palette[slot], hsv);
        LinearLayout box = Ui.column(this);
        box.setPadding(dp(20), dp(8), dp(20), dp(8));
        final View preview = new View(this);
        preview.setBackgroundColor(draft.palette[slot]);
        box.addView(preview, new LinearLayout.LayoutParams(-1, dp(60)));
        String[] names = {"Hue", "Saturation", "Brightness"};
        final int[] max = {359, 100, 100};
        for (int i = 0; i < 3; i++) {
            final int n = i;
            box.addView(Ui.text(this, names[i], 13, Ui.MUTED));
            SeekBar bar = new SeekBar(this);
            bar.setMax(max[i]);
            bar.setProgress(Math.round(i == 0 ? hsv[0] : hsv[i] * 100));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar s, int p, boolean user) {
                    hsv[n] = n == 0 ? p : p / 100f;
                    preview.setBackgroundColor(Color.HSVToColor(hsv));
                }

                @Override
                public void onStartTrackingTouch(SeekBar s) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar s) {
                }
            });
            box.addView(bar, new LinearLayout.LayoutParams(-1, dp(40)));
        }
        new AlertDialog.Builder(this).setTitle("Yarn colour " + (slot + 1)).setView(box)
                .setPositiveButton("Use", (d, w) -> change(() -> draft.palette[slot] = Color.HSVToColor(hsv)))
                .setNegativeButton("Cancel", null).show();
    }

    private void help() {
        new AlertDialog.Builder(this).setTitle("Reading a weaving draft")
                .setMessage("Top row: colour of each warp thread (end 1 is on the right).\n\n"
                        + "Threading (top): which shaft each warp thread passes through. Shaft 1 is the bottom row.\n\n"
                        + "Tie-up (top right): which shafts each treadle lifts.\n\n"
                        + "Treadling (right): which treadle you press for each weft pick, top to bottom. "
                        + "The far right column is the weft colour.\n\n"
                        + "Drawdown (main area): the cloth that results.\n\n"
                        + "Tap any cell to edit. Tap a colour to select it, tap it again to change it, "
                        + "then tap the colour row or column to apply. Pinch to zoom. Switch Drag to draws "
                        + "to sketch a threading or treadling profile with your finger.")
                .setPositiveButton("OK", null).show();
    }

    // ---------------------------------------------------------------- cloth tab

    private void clothScreen() {
        LinearLayout tools = strip();
        Ui.add(tools, Ui.chip(this, "Face", !back, v -> {
            back = false;
            show(1);
        }));
        Ui.add(tools, Ui.chip(this, "Back", back, v -> {
            back = true;
            show(1);
        }));
        Ui.add(tools, Ui.chip(this, "Zoom −", false, v -> {
            zoom = Math.max(1, zoom - 1);
            show(1);
        }));
        Ui.add(tools, Ui.chip(this, "Zoom +", false, v -> {
            zoom = Math.min(6, zoom + 1);
            show(1);
        }));
        Ui.add(tools, Ui.chip(this, "Save picture", false, v -> savePicture()));
        ClothView cloth = new ClothView(this);
        body.addView(cloth, new LinearLayout.LayoutParams(-1, 0, 1f));
        cloth.show(draft, back, zoom);
        TextView info = Ui.text(this, draft.name + " · repeat " + draft.ends() + " × " + draft.picks()
                + " · " + draft.shafts + " shafts\n" + analysis(), 13, Ui.MUTED);
        info.setPadding(dp(10), dp(6), dp(10), dp(6));
        body.addView(info);
    }

    private void savePicture() {
        if (Build.VERSION.SDK_INT < 29) {
            toast("Saving pictures needs Android 10 or newer");
            return;
        }
        Bitmap tile = ClothView.render(draft, back, 12);
        Bitmap out = Bitmap.createBitmap(1600, 1600, Bitmap.Config.ARGB_8888);
        Paint p = new Paint();
        p.setShader(new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        new Canvas(out).drawRect(0, 0, 1600, 1600, p);
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.MediaColumns.DISPLAY_NAME, "loom-draft-" + System.currentTimeMillis() + ".png");
        cv.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
        cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/LoomDraft");
        try {
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new IllegalStateException();
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                out.compress(Bitmap.CompressFormat.PNG, 100, os);
            }
            toast("Saved to Pictures/LoomDraft");
        } catch (Exception e) {
            toast("Could not save the picture");
        }
    }

    // ---------------------------------------------------------------- weave tab

    private void weaveScreen() {
        LinearLayout tools = strip();
        Ui.add(tools, Ui.chip(this, "Weaving picks", !threadingMode, v -> {
            threadingMode = false;
            show(2);
        }));
        Ui.add(tools, Ui.chip(this, "Threading heddles", threadingMode, v -> {
            threadingMode = true;
            show(2);
        }));
        Ui.add(tools, Ui.chip(this, "Start over", false, v -> {
            if (threadingMode) endAt = 0;
            else pickAt = 0;
            show(2);
        }));
        final TextView where = Ui.text(this, "", 16, Ui.MUTED);
        where.setGravity(Gravity.CENTER);
        body.addView(where);
        final WeaveView view = new WeaveView(this);
        body.addView(view, new LinearLayout.LayoutParams(-1, 0, 1f));
        final Runnable refresh = () -> {
            // pickAt counts picks woven since the start, so repeats can be tracked.
            if (threadingMode) {
                endAt = Draft.clamp(endAt, 0, draft.ends() - 1);
                where.setText("Warp end " + (endAt + 1) + " of " + draft.ends() + " (from the right)");
                view.show(draft, endAt, true);
            } else {
                pickAt = Math.max(0, pickAt);
                int inRepeat = pickAt % draft.picks();
                where.setText("Pick " + (inRepeat + 1) + " of " + draft.picks() + "  ·  repeat "
                        + (pickAt / draft.picks() + 1) + "  ·  " + pickAt + " woven");
                view.show(draft, inRepeat, false);
            }
        };
        LinearLayout nav = Ui.row(this);
        TextView prev = Ui.chip(this, "◀ Back", false, v -> {
            if (threadingMode) endAt--;
            else pickAt--;
            refresh.run();
            save();
        });
        TextView next = Ui.chip(this, "Next ▶", true, v -> {
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            if (threadingMode) {
                if (endAt >= draft.ends() - 1) toast("That was the last warp end in the repeat");
                endAt++;
            } else {
                pickAt++;
                if (pickAt % draft.picks() == 0) toast("Repeat complete");
            }
            refresh.run();
            save();
        });
        prev.setTextSize(20);
        next.setTextSize(24);
        prev.setMinHeight(dp(88));
        next.setMinHeight(dp(88));
        Ui.addWeighted(nav, prev);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 2f);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        nav.addView(next, lp);
        body.addView(nav);
        refresh.run();
    }

    // ---------------------------------------------------------------- plan tab

    private boolean metric() {
        return prefs.getBoolean("metric", true);
    }

    private void planScreen() {
        final boolean cm = metric();
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = Ui.column(this);
        box.setPadding(dp(14), dp(6), dp(14), dp(20));
        scroll.addView(box);
        body.addView(scroll);

        LinearLayout units = Ui.row(this);
        Ui.add(units, Ui.chip(this, "Centimetres", cm, v -> {
            prefs.edit().putBoolean("metric", true).apply();
            show(3);
        }));
        Ui.add(units, Ui.chip(this, "Inches", !cm, v -> {
            prefs.edit().putBoolean("metric", false).apply();
            show(3);
        }));
        box.addView(units);

        String u = cm ? "cm" : "in";
        String suffix = cm ? "_cm" : "_in";
        final String[] keys = {"width" + suffix, "length" + suffix, "items", "sett" + suffix,
                "ppu" + suffix, "waste" + suffix, "takeup", "shrink"};
        String[] labels = {"Finished width (" + u + ")", "Finished length of each piece (" + u + ")",
                "Number of pieces", "Sett: warp ends per " + u, "Weft picks per " + u,
                "Loom waste (" + u + ")", "Take-up (%)", "Shrinkage when washed (%)"};
        float[] defaults = cm ? new float[]{25, 180, 1, 6, 6, 70, 8, 8} : new float[]{10, 70, 1, 15, 15, 27, 8, 8};
        final EditText[] fields = new EditText[keys.length];
        final TextView result = Ui.text(this, "", 15, Ui.INK);
        final Runnable calc = () -> result.setText(plan(fields, cm));
        for (int i = 0; i < keys.length; i++) {
            final String key = keys[i];
            LinearLayout row = Ui.row(this);
            row.addView(Ui.text(this, labels[i], 14, Ui.INK), new LinearLayout.LayoutParams(0, -2, 1f));
            EditText f = new EditText(this);
            f.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            f.setText(trim(prefs.getFloat(key, defaults[i])));
            f.setGravity(Gravity.END);
            f.setSelectAllOnFocus(true);
            row.addView(f, new LinearLayout.LayoutParams(dp(90), -2));
            box.addView(row);
            fields[i] = f;
            f.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {
                }

                @Override
                public void onTextChanged(CharSequence s, int a, int b, int c) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    prefs.edit().putFloat(key, num(f)).apply();
                    calc.run();
                }
            });
        }
        result.setBackground(Ui.round(this, Ui.CARD, 12));
        result.setPadding(dp(14), dp(12), dp(14), dp(12));
        result.setTextIsSelectable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        box.addView(result, lp);
        LinearLayout share = Ui.row(this);
        Ui.add(share, Ui.chip(this, "Share this plan", true,
                v -> send("Weaving plan: " + draft.name, result.getText().toString())));
        box.addView(share);
        calc.run();
    }

    private static String trim(float f) {
        return f == Math.round(f) ? String.valueOf(Math.round(f)) : String.valueOf(f);
    }

    private static float num(EditText f) {
        try {
            float v = Float.parseFloat(f.getText().toString());
            return Math.max(0, Math.min(v, 100000));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String plan(EditText[] f, boolean cm) {
        float width = num(f[0]);
        float length = num(f[1]);
        int items = Math.max(1, Math.round(num(f[2])));
        float sett = num(f[3]);
        float ppu = num(f[4]);
        float waste = num(f[5]);
        float takeup = num(f[6]) / 100f;
        float shrink = num(f[7]) / 100f;
        if (width <= 0 || length <= 0 || sett <= 0 || ppu <= 0) return "Fill in width, length, sett and picks.";
        float reedWidth = width * (1 + shrink);
        int ends = (int) Math.ceil(reedWidth * sett - 0.001f);
        float wovenEach = length * (1 + shrink);
        float warpLength = items * wovenEach * (1 + takeup) + waste;
        int picksEach = (int) Math.ceil(wovenEach * ppu - 0.001f);
        float pickLength = reedWidth * (1 + takeup);
        float per = cm ? 100f : 36f;
        String big = cm ? "m" : "yd";
        String u = cm ? "cm" : "in";

        int[] warpEnds = new int[Draft.COLORS];
        for (int i = 0; i < ends; i++) warpEnds[draft.warpColor[i % draft.ends()]]++;
        float[] weft = new float[Draft.COLORS];
        for (int i = 0; i < picksEach; i++) weft[draft.weftColor[i % draft.picks()]] += pickLength * items;

        StringBuilder b = new StringBuilder();
        b.append(String.format(Locale.US, "Warp: %d ends, %.2f %s long\nWidth in reed: %.1f %s\n",
                ends, warpLength / per, big, reedWidth, u));
        b.append(String.format(Locale.US, "Pattern repeats across: %.2f\nPicks per piece: %d\n",
                ends / (float) draft.ends(), picksEach));
        b.append("\nYARN TO BUY (no spare)\n");
        float total = 0;
        for (int c = 0; c < Draft.COLORS; c++) {
            float wa = warpEnds[c] * warpLength / per;
            float we = weft[c] / per;
            if (wa + we <= 0) continue;
            total += wa + we;
            b.append(String.format(Locale.US, "Colour %d (#%06X): %.0f %s  (warp %.0f, weft %.0f)\n",
                    c + 1, draft.palette[c] & 0xFFFFFF, Math.ceil(wa + we), big, wa, we));
        }
        b.append(String.format(Locale.US, "Total: %.0f %s\n", Math.ceil(total), big));
        b.append("\nHEDDLES PER SHAFT\n");
        int[] heddles = new int[draft.shafts];
        for (int i = 0; i < ends; i++) {
            int s = draft.threading[i % draft.ends()];
            if (s >= 0) heddles[s]++;
        }
        for (int s = 0; s < draft.shafts; s++) b.append("Shaft ").append(s + 1).append(": ").append(heddles[s]).append('\n');
        return b.toString();
    }

    private void send(String subject, String text) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, subject);
        i.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(i, "Share"));
    }

    // ---------------------------------------------------------------- saved tab

    private void savedScreen() {
        LinearLayout tools = strip();
        Ui.add(tools, Ui.chip(this, "Save current", true, v -> saveDialog()));
        Ui.add(tools, Ui.chip(this, "Share as WIF", false, v -> send(draft.name + ".wif", draft.toWif())));
        Ui.add(tools, Ui.chip(this, "Import WIF", false, v -> importDialog()));
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = Ui.column(this);
        list.setPadding(dp(10), dp(6), dp(10), dp(20));
        scroll.addView(list);
        body.addView(scroll);
        List<String> names = new ArrayList<>(library.getAll().keySet());
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        if (names.isEmpty()) {
            list.addView(Ui.text(this, "No saved drafts yet. Design something, then tap Save current.\n\n"
                    + "WIF is the standard weaving draft format, so you can move drafts to and from "
                    + "other weaving software by copying the text.", 15, Ui.MUTED));
        }
        for (String name : names) {
            final Draft d;
            try {
                d = Draft.fromWif(library.getString(name, ""));
            } catch (IllegalArgumentException e) {
                continue;
            }
            LinearLayout card = Ui.row(this);
            card.setBackground(Ui.round(this, Ui.CARD, 12));
            card.setPadding(dp(10), dp(10), dp(10), dp(10));
            ClothView thumb = new ClothView(this);
            thumb.show(d, false, 0.5f);
            card.addView(thumb, new LinearLayout.LayoutParams(dp(72), dp(72)));
            TextView t = Ui.text(this, name + "\n" + d.shafts + " shafts · " + d.ends() + " × " + d.picks(),
                    15, Ui.INK);
            t.setPadding(dp(12), 0, 0, 0);
            card.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
            card.setOnClickListener(v -> {
                pushUndo();
                draft = d;
                draft.name = name;
                pickAt = endAt = 0;
                save();
                show(0);
            });
            card.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this).setTitle("Delete " + name + "?")
                        .setPositiveButton("Delete", (dg, w) -> {
                            library.edit().remove(name).apply();
                            show(4);
                        })
                        .setNegativeButton("Keep", null).show();
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(8);
            list.addView(card, lp);
        }
        if (!names.isEmpty()) {
            list.addView(Ui.text(this, "Tap to open (Undo on the Draft tab brings back what you had). "
                    + "Long-press to delete.", 13, Ui.MUTED));
        }
    }

    private void saveDialog() {
        final EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setText(draft.name);
        name.setSelectAllOnFocus(true);
        new AlertDialog.Builder(this).setTitle("Save draft as").setView(name)
                .setPositiveButton("Save", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.length() == 0) n = "Untitled";
                    draft.name = n;
                    library.edit().putString(n, draft.toWif()).apply();
                    save();
                    show(4);
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void importDialog() {
        final EditText text = new EditText(this);
        text.setHint("Paste the contents of a .wif file");
        text.setMinLines(5);
        text.setMaxLines(10);
        text.setGravity(Gravity.TOP);
        new AlertDialog.Builder(this).setTitle("Import WIF").setView(text)
                .setPositiveButton("Import", (d, w) -> {
                    try {
                        Draft imported = Draft.fromWif(text.getText().toString());
                        pushUndo();
                        draft = imported;
                        pickAt = endAt = 0;
                        save();
                        show(0);
                    } catch (IllegalArgumentException e) {
                        toast(e.getMessage());
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }
}
