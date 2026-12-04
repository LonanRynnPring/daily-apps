package com.dailyapps.colourwork;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements ChartView.Listener {
    private Store store;
    private Chart chart;

    private FrameLayout content;
    private final Button[] tabs = new Button[4];
    private final View[] pages = new View[4];
    private int tab = 0;

    // chart page
    private ChartView editor;
    private TextView titleView, statusView;
    private Button undoBtn, redoBtn, symBtn;
    private final Button[] toolBtns = new Button[5];
    private LinearLayout paletteRow;

    // preview page
    private PreviewView preview;
    private Button sideBtn;
    private TextView repsLabel;
    private LinearLayout statsBox;
    private EditText castOnField;

    // knit page
    private ChartView knitChart;
    private TextView knitTitle, knitDir, knitInstr, knitLegend;
    private Button modeBtn;

    // library page
    private LinearLayout libList;

    private int maxFloat = 5;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        store = new Store(this);
        maxFloat = store.getInt("maxFloat", 5);

        String cur = store.currentId();
        if (cur != null) chart = store.load(cur);
        if (chart == null) {
            List<Chart> all = store.all();
            if (all.isEmpty()) {
                Chart[] ps = Motifs.presets();
                for (int i = ps.length - 1; i >= 0; i--) {
                    ps[i].id = "";
                    store.save(ps[i]);
                }
                all = store.all();
            }
            chart = all.get(0);
            store.setCurrent(chart.id);
        }

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout nav = Ui.row(this);
        nav.setBackgroundColor(Ui.CARD);
        int pad = Ui.dp(this, 6);
        nav.setPadding(pad, pad, pad, pad);
        String[] names = {"Chart", "Fabric", "Knit", "Library"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            Button b = Ui.button(this, names[i], false);
            b.setOnClickListener(v -> showTab(idx));
            LinearLayout.LayoutParams lp = Ui.weight(1);
            lp.setMargins(pad / 2, 0, pad / 2, 0);
            nav.addView(b, lp);
            tabs[i] = b;
        }
        root.addView(nav, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);

        pages[0] = buildChartPage();
        pages[1] = buildPreviewPage();
        pages[2] = buildKnitPage();
        pages[3] = buildLibraryPage();
        for (View p : pages) {
            p.setVisibility(View.GONE);
            content.addView(p, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        loadChart(chart);
        showTab(store.getInt("tab", 0));
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (chart != null) store.save(chart);
    }

    private void showTab(int i) {
        if (i < 0 || i > 3) i = 0;
        tab = i;
        store.putInt("tab", i);
        for (int k = 0; k < 4; k++) {
            pages[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
            Ui.setSelected(this, tabs[k], k == i);
        }
        if (i == 2) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (i == 1) refreshPreview();
        if (i == 2) refreshKnit();
        if (i == 3) refreshLibrary();
    }

    private void loadChart(Chart c) {
        chart = c;
        store.setCurrent(c.id);
        editor.setChart(c);
        editor.maxFloat = maxFloat;
        editor.colour = Math.min(1, c.palette.length - 1);
        knitChart.setChart(c);
        knitChart.maxFloat = maxFloat;
        preview.chart = c;
        preview.maxFloat = maxFloat;
        refreshEditorUi();
        if (tab == 1) refreshPreview();
        if (tab == 2) refreshKnit();
    }

    // ================================================================ CHART PAGE

    private View buildChartPage() {
        LinearLayout page = Ui.col(this);
        int p = Ui.dp(this, 8);
        page.setPadding(p, p, p, 0);

        LinearLayout top = Ui.row(this);
        titleView = Ui.bold(this, "", 18, Ui.TEXT);
        titleView.setSingleLine(true);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleView.setPadding(Ui.dp(this, 4), 0, 0, 0);
        titleView.setOnClickListener(v -> renameDialog(chart, this::refreshEditorUi));
        top.addView(titleView, Ui.weight(1));
        undoBtn = Ui.button(this, "↶", false);
        undoBtn.setTextSize(20);
        undoBtn.setOnClickListener(v -> {
            editor.undo();
            afterEdit();
        });
        redoBtn = Ui.button(this, "↷", false);
        redoBtn.setTextSize(20);
        redoBtn.setOnClickListener(v -> {
            editor.redo();
            afterEdit();
        });
        Button more = Ui.button(this, "⋯", false);
        more.setTextSize(20);
        more.setOnClickListener(this::showChartMenu);
        top.addView(undoBtn, Ui.margins(this, 4, 0, 0, 0));
        top.addView(redoBtn, Ui.margins(this, 4, 0, 0, 0));
        top.addView(more, Ui.margins(this, 4, 0, 0, 0));
        page.addView(top);

        editor = new ChartView(this);
        editor.listener = this;
        editor.showFloats = store.getBool("showFloats", true);
        editor.trueRatio = store.getBool("trueRatio", false);
        editor.symbols = store.getBool("symbols", false);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        elp.setMargins(0, p, 0, p);
        page.addView(editor, elp);

        statusView = Ui.text(this, "", 12, Ui.DIM);
        statusView.setPadding(Ui.dp(this, 4), 0, 0, Ui.dp(this, 4));
        page.addView(statusView);

        LinearLayout tools = Ui.row(this);
        String[] tn = {"✎ Pen", "Fill", "Line", "Box", "Pick"};
        for (int i = 0; i < 5; i++) {
            final int t = i;
            Button b = Ui.button(this, tn[i], i == 0);
            b.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            b.setOnClickListener(v -> {
                editor.tool = t;
                refreshTools();
            });
            LinearLayout.LayoutParams lp = Ui.weight(1);
            lp.setMargins(0, 0, Ui.dp(this, 4), 0);
            tools.addView(b, lp);
            toolBtns[i] = b;
        }
        symBtn = Ui.button(this, "", false);
        symBtn.setOnClickListener(v -> {
            editor.sym = (editor.sym + 1) % 4;
            refreshTools();
            editor.invalidate();
        });
        tools.addView(symBtn, Ui.weight(1.2f));
        page.addView(tools);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        paletteRow = Ui.row(this);
        paletteRow.setPadding(0, p, 0, p);
        hs.addView(paletteRow);
        page.addView(hs);
        return page;
    }

    private void refreshTools() {
        for (int i = 0; i < 5; i++) Ui.setSelected(this, toolBtns[i], editor.tool == i);
        String[] s = {"Mirror: off", "Mirror ↔", "Mirror ↕", "Mirror ✚"};
        symBtn.setText(s[editor.sym]);
        Ui.setSelected(this, symBtn, editor.sym != 0);
    }

    private void refreshEditorUi() {
        titleView.setText(chart.name);
        refreshTools();
        refreshPalette();
        refreshStatus();
        undoBtn.setEnabled(editor.canUndo());
        redoBtn.setEnabled(editor.canRedo());
        undoBtn.setAlpha(editor.canUndo() ? 1f : 0.4f);
        redoBtn.setAlpha(editor.canRedo() ? 1f : 0.4f);
    }

    private void refreshPalette() {
        paletteRow.removeAllViews();
        int size = Ui.dp(this, 44);
        for (int i = 0; i < chart.palette.length; i++) {
            final int idx = i;
            TextView sw = new TextView(this);
            sw.setGravity(Gravity.CENTER);
            sw.setText(String.valueOf(Chart.LETTERS.charAt(i)));
            sw.setTypeface(Typeface.DEFAULT_BOLD);
            sw.setTextSize(16);
            int col = chart.palette[i];
            sw.setTextColor(Ui.contrast(col));
            android.graphics.drawable.GradientDrawable g = Ui.round(col, Ui.dp(this, 10));
            if (editor.colour == i) g.setStroke(Ui.dp(this, 3), Ui.ACCENT);
            else g.setStroke(Ui.dp(this, 1), 0x55FFFFFF);
            sw.setBackground(g);
            sw.setOnClickListener(v -> {
                editor.colour = idx;
                if (editor.tool == ChartView.PICK) editor.tool = ChartView.PEN;
                refreshPalette();
                refreshTools();
            });
            sw.setOnLongClickListener(v -> {
                colourDialog(idx);
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(0, 0, Ui.dp(this, 6), 0);
            paletteRow.addView(sw, lp);
        }
        if (chart.palette.length < Chart.MAX_COLOURS) {
            Button add = Ui.button(this, "+ colour", false);
            add.setOnClickListener(v -> {
                int used = chart.palette.length;
                int col = Motifs.SHADES[(used * 5 + 3) % Motifs.SHADES.length];
                editor.pushUndo();
                int idx = chart.addColour(col);
                if (idx >= 0) {
                    editor.colour = idx;
                    afterEdit();
                    colourDialog(idx);
                }
            });
            paletteRow.addView(add, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, size));
        }
        TextView hint = Ui.text(this, "  hold a colour to change it", 11, Ui.DIM);
        paletteRow.addView(hint);
    }

    private void refreshStatus() {
        StringBuilder sb = new StringBuilder();
        sb.append(chart.w).append(" sts × ").append(chart.h).append(" rows");
        int longest = 0;
        StringBuilder bad = new StringBuilder();
        int badCount = 0;
        for (int y = chart.h - 1; y >= 0; y--) {
            longest = Math.max(longest, chart.longestFloat(y));
            if (chart.rowColourCount(y) > 2) {
                badCount++;
                if (badCount <= 4) {
                    if (bad.length() > 0) bad.append(", ");
                    bad.append(chart.rowNumber(y));
                }
            }
        }
        sb.append("  ·  longest float ").append(longest);
        if (longest > maxFloat) sb.append(" ⚠ (max ").append(maxFloat).append(")");
        if (badCount > 0) {
            sb.append("\n⚠ 3+ colours in row ").append(bad);
            if (badCount > 4) sb.append(" …");
        }
        statusView.setText(sb.toString());
        statusView.setTextColor(longest > maxFloat || badCount > 0 ? 0xFFF0B27A : Ui.DIM);
    }

    private void afterEdit() {
        editor.changed();
        knitChart.changed();
        store.save(chart);
        refreshEditorUi();
    }

    @Override
    public void onEdited() {
        knitChart.changed();
        store.save(chart);
        refreshEditorUi();
    }

    @Override
    public void onPicked(int colour) {
        editor.colour = colour;
        editor.tool = ChartView.PEN;
        refreshPalette();
        refreshTools();
    }

    @Override
    public void onRowTapped(int knitRow) {
        if (knitRow < 0 || knitRow >= chart.h) return;
        chart.knitRow = knitRow;
        store.save(chart);
        refreshKnit();
    }

    private void showChartMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        Menu m = pm.getMenu();
        m.add(0, 1, 0, "Resize chart…");
        m.add(0, 2, 0, "Gauge (stitch shape)…");
        m.add(0, 3, 0, "Longest float allowed…");
        m.add(0, 4, 0, (editor.showFloats ? "Hide" : "Show") + " long-float marks");
        m.add(0, 5, 0, (editor.trueRatio ? "Square cells" : "True stitch proportions"));
        m.add(0, 6, 0, (editor.symbols ? "Hide" : "Show") + " symbols");
        m.add(0, 7, 0, "Flip left ↔ right");
        m.add(0, 8, 0, "Flip top ↕ bottom");
        m.add(0, 9, 0, "Shift pattern ←");
        m.add(0, 10, 0, "Shift pattern →");
        m.add(0, 11, 0, "Shift pattern ↑");
        m.add(0, 12, 0, "Shift pattern ↓");
        m.add(0, 13, 0, "Swap colours A ⇄ current");
        m.add(0, 14, 0, "Clear to colour A");
        m.add(0, 15, 0, "Fit to screen");
        m.add(0, 16, 0, "Save chart picture");
        m.add(0, 17, 0, "Save fabric picture");
        m.add(0, 18, 0, "Share chart code");
        m.add(0, 19, 0, "Duplicate chart");
        pm.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1: resizeDialog(); break;
                case 2: gaugeDialog(); break;
                case 3: maxFloatDialog(); break;
                case 4:
                    editor.showFloats = !editor.showFloats;
                    store.putBool("showFloats", editor.showFloats);
                    editor.invalidate();
                    break;
                case 5:
                    editor.trueRatio = !editor.trueRatio;
                    store.putBool("trueRatio", editor.trueRatio);
                    knitChart.trueRatio = editor.trueRatio;
                    editor.invalidate();
                    break;
                case 6:
                    editor.symbols = !editor.symbols;
                    knitChart.symbols = editor.symbols;
                    store.putBool("symbols", editor.symbols);
                    editor.invalidate();
                    break;
                case 7: editor.pushUndo(); chart.flipH(); afterEdit(); break;
                case 8: editor.pushUndo(); chart.flipV(); afterEdit(); break;
                case 9: editor.pushUndo(); chart.shift(-1, 0); afterEdit(); break;
                case 10: editor.pushUndo(); chart.shift(1, 0); afterEdit(); break;
                case 11: editor.pushUndo(); chart.shift(0, -1); afterEdit(); break;
                case 12: editor.pushUndo(); chart.shift(0, 1); afterEdit(); break;
                case 13:
                    if (editor.colour != 0) {
                        editor.pushUndo();
                        chart.swapColours(0, editor.colour);
                        afterEdit();
                    }
                    break;
                case 14:
                    editor.pushUndo();
                    java.util.Arrays.fill(chart.cells, 0);
                    afterEdit();
                    break;
                case 15: editor.resetView(); break;
                case 16: savePicture(chartBitmap(chart), chart.name + " chart"); break;
                case 17:
                    savePicture(PreviewView.render(chart, preview.repsX, preview.repsY, preview.back, maxFloat, 2000),
                            chart.name + " fabric");
                    break;
                case 18: shareCode(chart); break;
                case 19: duplicate(chart); break;
            }
            return true;
        });
        pm.show();
    }

    // ------------------------------------------------------------- dialogs

    private LinearLayout dialogBox() {
        LinearLayout box = Ui.col(this);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 8), p, 0);
        return box;
    }

    private EditText labelled(LinearLayout box, String label, EditText e) {
        box.addView(Ui.text(this, label, 13, Ui.DIM));
        box.addView(e);
        return e;
    }

    private void renameDialog(Chart c, Runnable after) {
        LinearLayout box = dialogBox();
        EditText name = labelled(box, "Name", Ui.textField(this, c.name));
        new AlertDialog.Builder(this)
                .setTitle("Rename chart")
                .setView(box)
                .setPositiveButton("OK", (d, w) -> {
                    String s = name.getText().toString().trim();
                    if (s.length() > 0) {
                        c.name = s;
                        if (c == chart) store.save(chart);
                        else store.save(c);
                    }
                    if (after != null) after.run();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void resizeDialog() {
        LinearLayout box = dialogBox();
        EditText w = labelled(box, "Stitches wide (one repeat)", Ui.number(this, String.valueOf(chart.w)));
        EditText h = labelled(box, "Rows tall", Ui.number(this, String.valueOf(chart.h)));
        box.addView(Ui.text(this, "Stitch 1 / row 1 (bottom right) stays put. Max " + Chart.MAX_SIZE + ".", 12, Ui.DIM));
        new AlertDialog.Builder(this)
                .setTitle("Resize")
                .setView(box)
                .setPositiveButton("Resize", (d, x) -> {
                    editor.pushUndo();
                    chart.resize(Ui.parseInt(w, chart.w), Ui.parseInt(h, chart.h));
                    editor.resetView();
                    afterEdit();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void gaugeDialog() {
        LinearLayout box = dialogBox();
        EditText s = labelled(box, "Stitches per 10 cm", Ui.number(this, fmt(chart.gaugeSts)));
        EditText r = labelled(box, "Rows per 10 cm", Ui.number(this, fmt(chart.gaugeRows)));
        box.addView(Ui.text(this, "Knitted stitches are wider than they are tall. Gauge sets the stitch shape in the "
                + "fabric preview, true-proportion chart view and the size estimates.", 12, Ui.DIM));
        new AlertDialog.Builder(this)
                .setTitle("Gauge")
                .setView(box)
                .setPositiveButton("OK", (d, x) -> {
                    chart.gaugeSts = Math.max(5f, Math.min(80f, Ui.parseFloat(s, chart.gaugeSts)));
                    chart.gaugeRows = Math.max(5f, Math.min(100f, Ui.parseFloat(r, chart.gaugeRows)));
                    afterEdit();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void maxFloatDialog() {
        LinearLayout box = dialogBox();
        EditText f = labelled(box, "Longest float in stitches", Ui.number(this, String.valueOf(maxFloat)));
        box.addView(Ui.text(this, "Strands carried behind more than this many stitches get marked in red "
                + "(5 is a common limit; 7 for fine yarn with catching).", 12, Ui.DIM));
        new AlertDialog.Builder(this)
                .setTitle("Float limit")
                .setView(box)
                .setPositiveButton("OK", (d, x) -> {
                    maxFloat = Math.max(1, Math.min(40, Ui.parseInt(f, maxFloat)));
                    store.putInt("maxFloat", maxFloat);
                    editor.maxFloat = maxFloat;
                    knitChart.maxFloat = maxFloat;
                    preview.maxFloat = maxFloat;
                    afterEdit();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void colourDialog(int idx) {
        final int[] colHolder = {chart.palette[idx]};
        LinearLayout box = dialogBox();
        View swatch = new View(this);
        swatch.setBackground(Ui.round(colHolder[0], Ui.dp(this, 10)));
        box.addView(swatch, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46)));
        TextView name = Ui.text(this, "", 13, Ui.TEXT);
        name.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        box.addView(name);

        float[] hsv = new float[3];
        Color.colorToHSV(colHolder[0], hsv);
        SeekBar hue = new SeekBar(this), sat = new SeekBar(this), val = new SeekBar(this);
        hue.setMax(360);
        sat.setMax(100);
        val.setMax(100);
        final boolean[] lock = {false};
        Runnable show = () -> {
            swatch.setBackground(Ui.round(colHolder[0], Ui.dp(this, 10)));
            name.setText(Motifs.shadeName(colHolder[0]) + "   " + Ui.hex(colHolder[0]));
        };
        Runnable syncBars = () -> {
            float[] h2 = new float[3];
            Color.colorToHSV(colHolder[0], h2);
            lock[0] = true;
            hue.setProgress(Math.round(h2[0]));
            sat.setProgress(Math.round(h2[1] * 100));
            val.setProgress(Math.round(h2[2] * 100));
            lock[0] = false;
        };
        SeekBar.OnSeekBarChangeListener l = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (lock[0]) return;
                colHolder[0] = Color.HSVToColor(new float[]{hue.getProgress(), sat.getProgress() / 100f,
                        val.getProgress() / 100f});
                show.run();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        };
        hue.setOnSeekBarChangeListener(l);
        sat.setOnSeekBarChangeListener(l);
        val.setOnSeekBarChangeListener(l);

        box.addView(Ui.text(this, "Yarn shades", 12, Ui.DIM));
        int per = 8;
        int cell = Ui.dp(this, 32);
        for (int r = 0; r * per < Motifs.SHADES.length; r++) {
            LinearLayout row = Ui.row(this);
            for (int k = r * per; k < Math.min(Motifs.SHADES.length, (r + 1) * per); k++) {
                final int sc = Motifs.SHADES[k];
                View v = new View(this);
                android.graphics.drawable.GradientDrawable g = Ui.round(sc, Ui.dp(this, 6));
                g.setStroke(1, 0x55FFFFFF);
                v.setBackground(g);
                v.setOnClickListener(x -> {
                    colHolder[0] = sc;
                    syncBars.run();
                    show.run();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, cell, 1);
                lp.setMargins(2, 2, 2, 2);
                row.addView(v, lp);
            }
            box.addView(row);
        }
        box.addView(Ui.text(this, "Hue / saturation / brightness", 12, Ui.DIM), Ui.margins(this, 0, 8, 0, 0));
        box.addView(hue);
        box.addView(sat);
        box.addView(val);
        syncBars.run();
        show.run();

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("Colour " + Chart.LETTERS.charAt(idx))
                .setView(sv)
                .setPositiveButton("OK", (d, w) -> {
                    editor.pushUndo();
                    chart.palette[idx] = colHolder[0];
                    afterEdit();
                })
                .setNegativeButton("Cancel", null);
        if (chart.palette.length > 2) {
            b.setNeutralButton("Remove", (d, w) -> {
                editor.pushUndo();
                chart.removeColour(idx, idx == 0 ? 1 : 0);
                if (editor.colour >= chart.palette.length) editor.colour = chart.palette.length - 1;
                afterEdit();
            });
        }
        b.show();
    }

    // ================================================================ FABRIC PAGE

    private View buildPreviewPage() {
        LinearLayout page = Ui.col(this);
        int p = Ui.dp(this, 8);
        page.setPadding(p, p, p, 0);
        preview = new PreviewView(this);
        preview.repsX = store.getInt("repsX", 4);
        preview.repsY = store.getInt("repsY", 2);
        page.addView(preview, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout ctl = Ui.row(this);
        ctl.setPadding(0, p, 0, p);
        sideBtn = Ui.button(this, "Right side", true);
        sideBtn.setOnClickListener(v -> {
            preview.back = !preview.back;
            sideBtn.setText(preview.back ? "Wrong side" : "Right side");
            preview.refresh();
        });
        ctl.addView(sideBtn, Ui.weight(1.3f));
        Button xm = Ui.button(this, "↔−", false), xp = Ui.button(this, "↔+", false);
        Button ym = Ui.button(this, "↕−", false), yp = Ui.button(this, "↕+", false);
        xm.setOnClickListener(v -> changeReps(-1, 0));
        xp.setOnClickListener(v -> changeReps(1, 0));
        ym.setOnClickListener(v -> changeReps(0, -1));
        yp.setOnClickListener(v -> changeReps(0, 1));
        for (Button b : new Button[]{xm, xp, ym, yp}) {
            LinearLayout.LayoutParams lp = Ui.weight(1);
            lp.setMargins(Ui.dp(this, 4), 0, 0, 0);
            ctl.addView(b, lp);
        }
        page.addView(ctl);
        repsLabel = Ui.text(this, "", 12, Ui.DIM);
        page.addView(repsLabel);

        ScrollView sv = new ScrollView(this);
        LinearLayout inner = Ui.col(this);
        inner.setPadding(0, p, 0, p);
        LinearLayout castRow = Ui.row(this);
        castRow.addView(Ui.text(this, "Stitches around / cast on: ", 13, Ui.TEXT));
        castOnField = Ui.number(this, String.valueOf(store.getInt("castOn", 240)));
        castOnField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                int v = Ui.parseInt(castOnField, 0);
                if (v > 0) store.putInt("castOn", v);
                refreshStats();
            }
        });
        castRow.addView(castOnField, Ui.weight(1));
        inner.addView(castRow);
        statsBox = Ui.col(this);
        inner.addView(statsBox);
        sv.addView(inner);
        page.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 230)));
        return page;
    }

    private void changeReps(int dx, int dy) {
        preview.repsX = Math.max(1, Math.min(12, preview.repsX + dx));
        preview.repsY = Math.max(1, Math.min(8, preview.repsY + dy));
        store.putInt("repsX", preview.repsX);
        store.putInt("repsY", preview.repsY);
        refreshPreview();
    }

    private void refreshPreview() {
        preview.chart = chart;
        preview.maxFloat = maxFloat;
        preview.refresh();
        float wcm = chart.w * preview.repsX / chart.gaugeSts * 10f;
        float hcm = chart.h * preview.repsY / chart.gaugeRows * 10f;
        repsLabel.setText(String.format(Locale.US, "%d × %d repeats  ·  this swatch ≈ %.1f × %.1f cm at %s sts / %s rows per 10 cm",
                preview.repsX, preview.repsY, wcm, hcm, fmt(chart.gaugeSts), fmt(chart.gaugeRows)));
        refreshStats();
    }

    private void refreshStats() {
        if (statsBox == null || chart == null) return;
        statsBox.removeAllViews();
        int castOn = Math.max(0, Ui.parseInt(castOnField, 0));
        int[] counts = chart.counts();
        int total = chart.w * chart.h;
        float swCm = 10f / chart.gaugeSts;

        if (castOn > 0) {
            String fit;
            if (castOn % chart.w == 0) fit = "✓ " + castOn + " sts = " + (castOn / chart.w) + " repeats of " + chart.w;
            else {
                int lo = (castOn / chart.w) * chart.w, hi = lo + chart.w;
                fit = "⚠ " + castOn + " isn't a multiple of " + chart.w + ". Nearest: " + (lo > 0 ? lo + " or " : "") + hi;
            }
            TextView ft = Ui.text(this, fit, 13, castOn % chart.w == 0 ? Ui.GREEN : 0xFFF0B27A);
            ft.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 2));
            statsBox.addView(ft);
            float widthCm = castOn / chart.gaugeSts * 10f;
            float bandCm = chart.h / chart.gaugeRows * 10f;
            statsBox.addView(Ui.text(this, String.format(Locale.US,
                    "Circumference ≈ %.1f cm  ·  one band of %d rows ≈ %.1f cm tall", widthCm, chart.h, bandCm), 12, Ui.DIM));
        }
        TextView head = Ui.bold(this, "Colour use (one band" + (castOn > 0 ? " around" : ", one repeat") + ")", 13, Ui.ACCENT);
        head.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        statsBox.addView(head);
        double repeats = castOn > 0 ? castOn / (double) chart.w : 1.0;
        double sumM = 0;
        for (int i = 0; i < chart.palette.length; i++) {
            LinearLayout row = Ui.row(this);
            row.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
            TextView sw = Ui.bold(this, String.valueOf(Chart.LETTERS.charAt(i)), 13, Ui.contrast(chart.palette[i]));
            sw.setGravity(Gravity.CENTER);
            sw.setBackground(Ui.round(chart.palette[i], Ui.dp(this, 6)));
            row.addView(sw, new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
            int floats = chart.floatStitches(i);
            // yarn per knitted stitch is roughly 3 stitch-widths; floats add one width per stitch carried
            double metres = (counts[i] * 3.0 + floats) * swCm / 100.0 * repeats * 1.1;
            sumM += metres;
            String line = String.format(Locale.US, "%s  ·  %d sts (%d%%)  ·  in %d of %d rows\nfloats %d sts/repeat  ·  ≈ %s",
                    Motifs.shadeName(chart.palette[i]), counts[i], total == 0 ? 0 : Math.round(100f * counts[i] / total),
                    chart.rowsUsing(i), chart.h, floats, metresText(metres));
            TextView t = Ui.text(this, line, 12, Ui.TEXT);
            t.setPadding(Ui.dp(this, 10), 0, 0, 0);
            row.addView(t, Ui.weight(1));
            statsBox.addView(row);
        }
        statsBox.addView(Ui.text(this, "Total ≈ " + metresText(sumM)
                + " per band. Rough estimate (±25%), includes floats and 10% spare.", 12, Ui.DIM));
    }

    private static String metresText(double m) {
        if (m < 10) return String.format(Locale.US, "%.1f m", m);
        return String.format(Locale.US, "%.0f m", m);
    }

    // ================================================================ KNIT PAGE

    private View buildKnitPage() {
        LinearLayout page = Ui.col(this);
        int p = Ui.dp(this, 8);
        page.setPadding(p, p, p, 0);

        LinearLayout top = Ui.row(this);
        knitTitle = Ui.bold(this, "", 22, Ui.TEXT);
        top.addView(knitTitle, Ui.weight(1));
        modeBtn = Ui.button(this, "", false);
        modeBtn.setOnClickListener(v -> {
            chart.flat = !chart.flat;
            store.save(chart);
            refreshKnit();
        });
        top.addView(modeBtn);
        page.addView(top);
        knitDir = Ui.text(this, "", 13, Ui.ACCENT);
        page.addView(knitDir);

        knitChart = new ChartView(this);
        knitChart.editable = false;
        knitChart.listener = this;
        knitChart.trueRatio = store.getBool("trueRatio", false);
        knitChart.symbols = store.getBool("symbols", false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        lp.setMargins(0, p, 0, p);
        page.addView(knitChart, lp);

        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(Ui.CARD, Ui.dp(this, 12)));
        card.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        knitInstr = Ui.bold(this, "", 20, Ui.TEXT);
        card.addView(knitInstr);
        knitLegend = Ui.text(this, "", 12, Ui.DIM);
        knitLegend.setPadding(0, Ui.dp(this, 6), 0, 0);
        card.addView(knitLegend);
        page.addView(card);

        LinearLayout btns = Ui.row(this);
        btns.setPadding(0, p, 0, p);
        Button prev = Ui.button(this, "▼ Previous row", false);
        Button next = Ui.button(this, "Next row ▲", true);
        prev.setMinHeight(Ui.dp(this, 60));
        next.setMinHeight(Ui.dp(this, 60));
        next.setTextSize(17);
        prev.setOnClickListener(v -> stepRow(-1));
        next.setOnClickListener(v -> stepRow(1));
        LinearLayout.LayoutParams a = Ui.weight(1);
        a.setMargins(0, 0, Ui.dp(this, 6), 0);
        btns.addView(prev, a);
        btns.addView(next, Ui.weight(1.4f));
        page.addView(btns);
        return page;
    }

    private void stepRow(int d) {
        int r = chart.knitRow + d;
        if (r >= chart.h) {
            r = 0;
            buzz(new long[]{0, 60, 80, 60, 80, 120});
            Toast.makeText(this, "Repeat complete — back to row 1", Toast.LENGTH_SHORT).show();
        } else if (r < 0) {
            r = chart.h - 1;
            buzz(new long[]{0, 25});
        } else buzz(new long[]{0, 25});
        chart.knitRow = r;
        store.save(chart);
        refreshKnit();
    }

    private void refreshKnit() {
        if (chart == null || knitChart == null) return;
        if (chart.knitRow >= chart.h || chart.knitRow < 0) chart.knitRow = 0;
        int r = chart.knitRow;
        knitChart.highlightRow = r;
        knitChart.changed();
        knitTitle.setText((chart.flat ? "Row " : "Round ") + (r + 1) + " of " + chart.h);
        modeBtn.setText(chart.flat ? "Flat" : "In the round");
        boolean rtl = chart.rightToLeft(r);
        String side = chart.flat ? (r % 2 == 0 ? "Right side (knit)" : "Wrong side (purl)") : "Every round is a right-side round";
        int y = chart.yForKnitRow(r);
        int nc = chart.rowColourCount(y);
        int lf = chart.longestFloat(y);
        String warn = "";
        if (nc > 2) warn += "  ·  ⚠ " + nc + " colours";
        if (lf > maxFloat) warn += "  ·  ⚠ float of " + lf + ", catch it";
        knitDir.setText(side + "  ·  read " + (rtl ? "right → left" : "left → right") + warn);
        knitInstr.setText(chart.rowInstructions(r));
        StringBuilder lg = new StringBuilder();
        boolean[] used = new boolean[chart.palette.length];
        for (int x = 0; x < chart.w; x++) {
            int c = chart.get(x, y);
            if (c >= 0 && c < used.length) used[c] = true;
        }
        for (int i = 0; i < chart.palette.length; i++) {
            if (!used[i]) continue;
            if (lg.length() > 0) lg.append("   ");
            lg.append(Chart.LETTERS.charAt(i)).append(" = ").append(Motifs.shadeName(chart.palette[i]));
        }
        int next = (r + 1) % chart.h;
        lg.append("\nNext: ").append(chart.rowInstructions(next));
        lg.append("\nTap any row on the chart to jump to it. Repeat the row instructions all the way ")
                .append(chart.flat ? "across." : "around.");
        knitLegend.setText(lg.toString());
    }

    private void buzz(long[] pattern) {
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(pattern, -1));
            else v.vibrate(pattern, -1);
        } catch (Exception ignored) {
        }
    }

    // ============================================================== LIBRARY PAGE

    private View buildLibraryPage() {
        LinearLayout page = Ui.col(this);
        int p = Ui.dp(this, 8);
        page.setPadding(p, p, p, 0);
        page.addView(Ui.bold(this, "Your charts", 20, Ui.TEXT));
        LinearLayout r1 = Ui.row(this);
        r1.setPadding(0, p, 0, p);
        Button nw = Ui.button(this, "New", true);
        Button gen = Ui.button(this, "Generate", false);
        Button starters = Ui.button(this, "Starters", false);
        Button imp = Ui.button(this, "Import", false);
        nw.setOnClickListener(v -> newDialog());
        gen.setOnClickListener(v -> generateDialog());
        starters.setOnClickListener(v -> startersDialog());
        imp.setOnClickListener(v -> importDialog());
        Button[] bs = {nw, gen, starters, imp};
        for (int i = 0; i < bs.length; i++) {
            LinearLayout.LayoutParams lp = Ui.weight(1);
            if (i > 0) lp.setMargins(Ui.dp(this, 4), 0, 0, 0);
            r1.addView(bs[i], lp);
        }
        page.addView(r1);
        ScrollView sv = new ScrollView(this);
        libList = Ui.col(this);
        sv.addView(libList);
        page.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return page;
    }

    private void refreshLibrary() {
        store.save(chart);
        libList.removeAllViews();
        List<Chart> all = store.all();
        int th = Ui.dp(this, 64);
        for (Chart c : all) {
            LinearLayout row = Ui.row(this);
            boolean cur = c.id.equals(chart.id);
            row.setBackground(Ui.round(cur ? Ui.CARD2 : Ui.CARD, Ui.dp(this, 12)));
            int p = Ui.dp(this, 8);
            row.setPadding(p, p, p, p);
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(PreviewView.render(c, 3, 2, false, maxFloat, 160));
            row.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, 96), th));
            LinearLayout info = Ui.col(this);
            info.setPadding(Ui.dp(this, 12), 0, 0, 0);
            info.addView(Ui.bold(this, c.name + (cur ? "  • open" : ""), 15, Ui.TEXT));
            info.addView(Ui.text(this, c.w + " × " + c.h + "  ·  " + c.palette.length + " colours  ·  "
                    + (c.flat ? "row " : "round ") + (c.knitRow + 1), 12, Ui.DIM));
            LinearLayout dots = Ui.row(this);
            dots.setPadding(0, Ui.dp(this, 4), 0, 0);
            for (int col : c.palette) {
                View d = new View(this);
                d.setBackground(Ui.round(col, Ui.dp(this, 7)));
                LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14));
                dl.setMargins(0, 0, Ui.dp(this, 4), 0);
                dots.addView(d, dl);
            }
            info.addView(dots);
            row.addView(info, Ui.weight(1));
            row.setOnClickListener(v -> {
                store.save(chart);
                Chart fresh = store.load(c.id);
                if (fresh != null) {
                    loadChart(fresh);
                    showTab(0);
                }
            });
            row.setOnLongClickListener(v -> {
                chartOptions(c);
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, Ui.dp(this, 6));
            libList.addView(row, lp);
        }
        TextView hint = Ui.text(this, "Tap to open, hold for rename / duplicate / share / delete.", 12, Ui.DIM);
        hint.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 12));
        libList.addView(hint);
    }

    private void chartOptions(Chart c) {
        String[] items = {"Rename", "Duplicate", "Share chart code", "Delete"};
        new AlertDialog.Builder(this)
                .setTitle(c.name)
                .setItems(items, (d, which) -> {
                    Chart target = c.id.equals(chart.id) ? chart : c;
                    switch (which) {
                        case 0:
                            renameDialog(target, () -> {
                                refreshEditorUi();
                                refreshLibrary();
                            });
                            break;
                        case 1: duplicate(target); break;
                        case 2: shareCode(target); break;
                        case 3: confirmDelete(target); break;
                    }
                })
                .show();
    }

    private void confirmDelete(Chart c) {
        new AlertDialog.Builder(this)
                .setTitle("Delete “" + c.name + "”?")
                .setMessage("This can't be undone. Share its code first if you might want it back.")
                .setPositiveButton("Delete", (d, w) -> {
                    store.delete(c.id);
                    if (c.id.equals(chart.id)) {
                        List<Chart> all = store.all();
                        if (all.isEmpty()) {
                            Chart n = Motifs.presets()[0];
                            n.id = "";
                            store.save(n);
                            all = store.all();
                        }
                        loadChart(all.get(0));
                    }
                    refreshLibrary();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void duplicate(Chart c) {
        Chart d = c.copy();
        d.id = "";
        d.name = c.name + " copy";
        d.knitRow = 0;
        store.save(d);
        loadChart(d);
        Toast.makeText(this, "Duplicated", Toast.LENGTH_SHORT).show();
        if (tab == 3) refreshLibrary();
    }

    private void openNew(Chart c) {
        c.id = "";
        store.save(chart);
        store.save(c);
        loadChart(c);
        showTab(0);
    }

    private void newDialog() {
        LinearLayout box = dialogBox();
        EditText name = labelled(box, "Name", Ui.textField(this, "New chart"));
        EditText w = labelled(box, "Stitches in one repeat", Ui.number(this, "12"));
        EditText h = labelled(box, "Rows", Ui.number(this, "12"));
        box.addView(Ui.text(this, "Palette", 13, Ui.DIM));
        Spinner pal = new Spinner(this);
        pal.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, Motifs.PALETTE_NAMES));
        box.addView(pal);
        new AlertDialog.Builder(this)
                .setTitle("New chart")
                .setView(box)
                .setPositiveButton("Create", (d, x) -> {
                    int cw = Math.max(2, Math.min(Chart.MAX_SIZE, Ui.parseInt(w, 12)));
                    int ch = Math.max(1, Math.min(Chart.MAX_SIZE, Ui.parseInt(h, 12)));
                    Chart c = new Chart(cw, ch);
                    int[] p = Motifs.PALETTES[pal.getSelectedItemPosition()];
                    c.palette = new int[]{p[0], p[1]};
                    String s = name.getText().toString().trim();
                    c.name = s.length() > 0 ? s : "New chart";
                    openNew(c);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void generateDialog() {
        LinearLayout box = dialogBox();
        box.addView(Ui.text(this, "Style", 13, Ui.DIM));
        Spinner style = new Spinner(this);
        style.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, Motifs.STYLES));
        box.addView(style);
        box.addView(Ui.text(this, "Palette", 13, Ui.DIM));
        Spinner pal = new Spinner(this);
        pal.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, Motifs.PALETTE_NAMES));
        box.addView(pal);
        LinearLayout r = Ui.row(this);
        LinearLayout c1 = Ui.col(this), c2 = Ui.col(this), c3 = Ui.col(this);
        EditText w = labelled(c1, "Width", Ui.number(this, "16"));
        EditText h = labelled(c2, "Rows", Ui.number(this, "15"));
        EditText n = labelled(c3, "Colours", Ui.number(this, "3"));
        r.addView(c1, Ui.weight(1));
        r.addView(c2, Ui.weight(1));
        r.addView(c3, Ui.weight(1));
        box.addView(r);
        PreviewView pv = new PreviewView(this);
        pv.repsX = 3;
        pv.repsY = 2;
        pv.maxFloat = maxFloat;
        box.addView(pv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 170)));
        final long[] seed = {System.nanoTime()};
        final Chart[] result = new Chart[1];
        Runnable regen = () -> {
            int cw = Math.max(4, Math.min(48, Ui.parseInt(w, 16)));
            int ch = Math.max(3, Math.min(48, Ui.parseInt(h, 15)));
            int nc = Math.max(2, Math.min(6, Ui.parseInt(n, 3)));
            result[0] = Motifs.generate(style.getSelectedItemPosition(), cw, ch, nc,
                    Motifs.PALETTES[pal.getSelectedItemPosition()], maxFloat, seed[0]);
            pv.chart = result[0];
            pv.refresh();
        };
        regen.run();
        android.widget.AdapterView.OnItemSelectedListener sel = new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                regen.run();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        };
        style.setOnItemSelectedListener(sel);
        pal.setOnItemSelectedListener(sel);
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Generate a motif")
                .setView(sv)
                .setPositiveButton("Use it", (d, x) -> {
                    if (result[0] != null) openNew(result[0]);
                })
                .setNeutralButton("Shuffle", null)
                .setNegativeButton("Cancel", null)
                .create();
        dlg.setOnShowListener(d -> dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            seed[0] = System.nanoTime();
            regen.run();
        }));
        dlg.show();
    }

    private void startersDialog() {
        final Chart[] ps = Motifs.presets();
        String[] names = new String[ps.length];
        for (int i = 0; i < ps.length; i++) names[i] = ps[i].name + "  (" + ps[i].w + "×" + ps[i].h + ")";
        new AlertDialog.Builder(this)
                .setTitle("Add a starter chart")
                .setItems(names, (d, which) -> openNew(ps[which]))
                .show();
    }

    private void importDialog() {
        LinearLayout box = dialogBox();
        EditText code = new EditText(this);
        code.setHint("Paste a COLOURWORK: code");
        code.setTextColor(Ui.TEXT);
        code.setMinLines(3);
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence t = cm.getPrimaryClip().getItemAt(0).getText();
                if (t != null && t.toString().contains("COLOURWORK")) code.setText(t);
            }
        } catch (Exception ignored) {
        }
        box.addView(code);
        new AlertDialog.Builder(this)
                .setTitle("Import chart")
                .setView(box)
                .setPositiveButton("Import", (d, w) -> {
                    Chart c = Chart.fromCode(code.getText().toString());
                    if (c == null) Toast.makeText(this, "That doesn't look like a chart code", Toast.LENGTH_LONG).show();
                    else openNew(c);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void shareCode(Chart c) {
        String code = c.toCode();
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Colourwork chart", code));
        } catch (Exception ignored) {
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, c.name);
        i.putExtra(Intent.EXTRA_TEXT, c.name + " (" + c.w + "×" + c.h + " colourwork chart)\n" + code);
        try {
            startActivity(Intent.createChooser(i, "Share chart code"));
        } catch (Exception e) {
            Toast.makeText(this, "Code copied to clipboard", Toast.LENGTH_SHORT).show();
        }
    }

    // ================================================================ PICTURES

    private Bitmap chartBitmap(Chart c) {
        int cs = Math.max(14, Math.min(40, 1400 / Math.max(c.w, c.h)));
        int margin = 40, labelW = 56, labelH = 40, titleH = 70;
        int legendH = 44 * c.palette.length + 20;
        int gw = c.w * cs, gh = c.h * cs;
        int bw = Math.max(gw + margin * 2 + labelW, 600);
        int bh = titleH + gh + labelH + legendH + margin;
        Bitmap b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(Color.WHITE);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF222222);
        p.setTextSize(34);
        p.setFakeBoldText(true);
        cv.drawText(c.name + "  (" + c.w + " × " + c.h + ")", margin, 48, p);
        p.setFakeBoldText(false);
        int ox = margin, oy = titleH;
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setTextAlign(Paint.Align.CENTER);
        t.setTextSize(cs * 0.7f);
        for (int y = 0; y < c.h; y++)
            for (int x = 0; x < c.w; x++) {
                int ci = c.get(x, y);
                int col = c.palette[Math.min(ci, c.palette.length - 1)];
                p.setColor(col);
                cv.drawRect(ox + x * cs, oy + y * cs, ox + (x + 1) * cs, oy + (y + 1) * cs, p);
                if (ci > 0) {
                    t.setColor(Ui.contrast(col));
                    cv.drawText(String.valueOf(ChartView.SYMBOLS.charAt(ci % ChartView.SYMBOLS.length())),
                            ox + x * cs + cs / 2f, oy + y * cs + cs / 2f + cs * 0.25f, t);
                }
            }
        p.setStyle(Paint.Style.STROKE);
        for (int x = 0; x <= c.w; x++) {
            boolean thick = (c.w - x) % 5 == 0;
            p.setStrokeWidth(thick ? 2.5f : 1f);
            p.setColor(thick ? 0xFF333333 : 0x66000000);
            cv.drawLine(ox + x * cs, oy, ox + x * cs, oy + gh, p);
        }
        for (int y = 0; y <= c.h; y++) {
            boolean thick = (c.h - y) % 5 == 0;
            p.setStrokeWidth(thick ? 2.5f : 1f);
            p.setColor(thick ? 0xFF333333 : 0x66000000);
            cv.drawLine(ox, oy + y * cs, ox + gw, oy + y * cs, p);
        }
        p.setStyle(Paint.Style.FILL);
        Paint lab = new Paint(Paint.ANTI_ALIAS_FLAG);
        lab.setColor(0xFF555555);
        lab.setTextSize(Math.min(22, cs * 0.75f));
        lab.setTextAlign(Paint.Align.CENTER);
        for (int y = 0; y < c.h; y++) {
            int r = c.rowNumber(y);
            if (cs < 18 && r % 5 != 0 && r != 1) continue;
            cv.drawText(String.valueOf(r), ox + gw + labelW / 2f, oy + y * cs + cs * 0.75f, lab);
        }
        for (int x = 0; x < c.w; x++) {
            int st = c.w - x;
            if (cs < 22 && st % 5 != 0 && st != 1) continue;
            cv.drawText(String.valueOf(st), ox + x * cs + cs / 2f, oy + gh + 30, lab);
        }
        int ly = oy + gh + labelH + 10;
        int[] counts = c.counts();
        p.setTextSize(24);
        for (int i = 0; i < c.palette.length; i++) {
            p.setColor(c.palette[i]);
            cv.drawRect(margin, ly, margin + 34, ly + 34, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f);
            p.setColor(0xFF555555);
            cv.drawRect(margin, ly, margin + 34, ly + 34, p);
            p.setStyle(Paint.Style.FILL);
            if (i > 0) {
                t.setTextSize(24);
                t.setColor(Ui.contrast(c.palette[i]));
                cv.drawText(String.valueOf(ChartView.SYMBOLS.charAt(i % ChartView.SYMBOLS.length())),
                        margin + 17, ly + 26, t);
            }
            p.setColor(0xFF222222);
            cv.drawText(Chart.LETTERS.charAt(i) + "  " + Motifs.shadeName(c.palette[i]) + "  " + Ui.hex(c.palette[i])
                    + "   " + counts[i] + " sts", margin + 50, ly + 26, p);
            ly += 44;
        }
        return b;
    }

    private void savePicture(Bitmap bmp, String title) {
        if (Build.VERSION.SDK_INT < 29) {
            Toast.makeText(this, "Saving pictures needs Android 10 or newer", Toast.LENGTH_LONG).show();
            return;
        }
        String fname = title.replaceAll("[^A-Za-z0-9 _-]", "").trim();
        if (fname.length() == 0) fname = "colourwork";
        fname = fname + " " + System.currentTimeMillis() % 100000;
        try {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, fname + ".png");
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Colourwork");
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new IllegalStateException("no uri");
            OutputStream os = getContentResolver().openOutputStream(uri);
            if (os == null) throw new IllegalStateException("no stream");
            bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.close();
            new AlertDialog.Builder(this)
                    .setTitle("Saved")
                    .setMessage("Saved to Pictures/Colourwork.")
                    .setPositiveButton("Share", (d, w) -> {
                        Intent i = new Intent(Intent.ACTION_SEND);
                        i.setType("image/png");
                        i.putExtra(Intent.EXTRA_STREAM, uri);
                        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        try {
                            startActivity(Intent.createChooser(i, "Share picture"));
                        } catch (Exception ignored) {
                        }
                    })
                    .setNegativeButton("Done", null)
                    .show();
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't save: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static String fmt(float f) {
        if (Math.abs(f - Math.round(f)) < 0.01f) return String.valueOf(Math.round(f));
        return String.format(Locale.US, "%.1f", f);
    }
}
