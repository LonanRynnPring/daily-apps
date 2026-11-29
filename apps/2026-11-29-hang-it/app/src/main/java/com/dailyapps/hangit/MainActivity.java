package com.dailyapps.hangit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int HOME = 0, EDITOR = 1, NAILS = 2, HANG = 3, LEVEL = 4;

    private static final int BG = 0xFFF4EFE6, INK = 0xFF2B2622, SOFT = 0xFF7A6F66, CARD = 0xFFFFFFFF,
            ACCENT = 0xFFC8553D, LINE = 0xFFE3DACB, BLUE = 0xFF2E7DF6, RED = 0xFFC93B2F, GREEN = 0xFF2E9E5B;

    private static final int[] SWATCH = {0xFF1F1F1F, 0xFF3B2F2A, 0xFFB08A5B, 0xFFF2F0EA, 0xFFB8933E, 0xFFA9ADB3, 0xFF26395E, 0xFF8E2F2F};
    private static final String[] SWATCH_NAMES = {"Black", "Walnut", "Oak", "White", "Gold", "Silver", "Navy", "Red"};

    private Store store;
    private List<Wall> walls;
    private Wall cur;
    private int screen = HOME;
    private int hangReturn = EDITOR, levelReturn = HOME;
    private int hangIndex = 0;
    private float dp;

    private WallView editorView;
    private LinearLayout editorPanel;
    private TextView editorStatus;
    private LevelView levelView;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        store = new Store(this);
        walls = store.load();
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(0xFFE9E1D3);
            if (Build.VERSION.SDK_INT >= 23) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
        showHome();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (screen == LEVEL && levelView != null) levelView.start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (levelView != null) levelView.stop();
        persist();
    }

    @Override
    public void onBackPressed() {
        switch (screen) {
            case EDITOR: showHome(); break;
            case NAILS: showEditor(); break;
            case HANG: if (hangReturn == NAILS) showNails(); else showEditor(); break;
            case LEVEL: leaveLevel(); break;
            default: super.onBackPressed();
        }
    }

    private void persist() { store.saveAll(walls); }

    /** Call after anything that moves nails. */
    private void changed() {
        if (cur != null) {
            cur.doneMask = 0;
            cur.updated = System.currentTimeMillis();
        }
        persist();
    }

    private boolean defaultInch() {
        String c = Locale.getDefault().getCountry();
        boolean imperial = "US".equals(c) || "LR".equals(c) || "MM".equals(c);
        return store.getBool("inch", imperial);
    }

    private void keepScreenOn(boolean on) {
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    // ================================================================== small UI helpers
    private int px(float v) { return Math.round(v * dp); }

    private TextView tv(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private GradientDrawable round(int color, float radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusDp * dp);
        if (strokeColor != 0) g.setStroke(px(1), strokeColor);
        return g;
    }

    private Button btn(String s, int style, View.OnClickListener l) {
        // style: 0 primary, 1 secondary, 2 quiet
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setMinHeight(px(48));
        b.setMinimumHeight(px(48));
        b.setPadding(px(16), 0, px(16), 0);
        if (Build.VERSION.SDK_INT >= 21) b.setStateListAnimator(null);
        if (style == 0) { b.setTextColor(0xFFFFFFFF); b.setBackground(round(ACCENT, 24, 0)); }
        else if (style == 1) { b.setTextColor(INK); b.setBackground(round(CARD, 24, LINE)); }
        else { b.setTextColor(ACCENT); b.setBackground(round(0x00000000, 24, 0)); }
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout col() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    private LinearLayout.LayoutParams lpm(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(px(l), px(t), px(r), px(b));
        return p;
    }

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private LinearLayout topBar(String title, View.OnClickListener back, View.OnClickListener titleClick) {
        LinearLayout bar = row();
        bar.setBackgroundColor(0xFFE9E1D3);
        bar.setPadding(px(4), px(4), px(8), px(4));
        if (back != null) {
            Button b = btn("‹", 2, back);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
            b.setTextColor(INK);
            b.setContentDescription("Back");
            bar.addView(b, lp(px(52), px(48), 0));
        }
        TextView t = tv(title, 19, INK, true);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(back == null ? px(12) : 0, 0, 0, 0);
        if (titleClick != null) t.setOnClickListener(titleClick);
        bar.addView(t, lp(0, WRAP, 1));
        return bar;
    }

    private Button barButton(String s, View.OnClickListener l) {
        Button b = btn(s, 2, l);
        b.setPadding(px(10), 0, px(10), 0);
        return b;
    }

    /** A row of toggle buttons; returns the container. */
    private LinearLayout segmented(String[] names, int selected, final IntCallback cb) {
        LinearLayout seg = row();
        seg.setBackground(round(0xFFEDE6DA, 22, 0));
        seg.setPadding(px(3), px(3), px(3), px(3));
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView t = tv(names[i], 14, i == selected ? 0xFFFFFFFF : INK, true);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(px(40));
            if (i == selected) t.setBackground(round(INK, 20, 0));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { cb.on(idx); }
            });
            seg.addView(t, lp(0, px(40), 1));
        }
        return seg;
    }

    private interface IntCallback { void on(int v); }
    private interface LenCallback { void on(double mm); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private EditText numberField(double mm, boolean inch, boolean allowNegative) {
        EditText e = new EditText(this);
        e.setText(Units.edit(mm, inch));
        // inches need a space and a slash for fractions, so use plain text there
        if (inch) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        else e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | (allowNegative ? InputType.TYPE_NUMBER_FLAG_SIGNED : 0));
        e.setSelectAllOnFocus(true);
        return e;
    }

    private void askLength(String title, String help, double mm, final boolean allowNegative, final double min, final LenCallback cb) {
        final boolean inch = cur != null ? cur.inch : defaultInch();
        LinearLayout box = col();
        box.setPadding(px(20), px(8), px(20), 0);
        if (help != null) {
            TextView h = tv(help, 14, SOFT, false);
            h.setPadding(0, 0, 0, px(8));
            box.addView(h);
        }
        LinearLayout r = row();
        final EditText e = numberField(mm, inch, allowNegative);
        r.addView(e, lp(0, WRAP, 1));
        r.addView(tv(" " + Units.unit(inch), 16, SOFT, false));
        box.addView(r);
        if (inch) {
            TextView h = tv("Fractions work too, e.g. 12 3/8", 12, SOFT, false);
            box.addView(h);
        }
        final AlertDialog d = new AlertDialog.Builder(this).setTitle(title).setView(box)
                .setPositiveButton("OK", null).setNegativeButton("Cancel", null).create();
        d.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface di) {
                d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        double val = Units.parse(e.getText().toString(), inch);
                        if (Double.isNaN(val) || (!allowNegative && val < min)) {
                            e.setError("Enter a number" + (allowNegative ? "" : " of at least " + Units.fmt(min, inch)));
                            return;
                        }
                        d.dismiss();
                        cb.on(val);
                    }
                });
            }
        });
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
        e.requestFocus();
    }

    private void askText(String title, String value, final StrCallback cb) {
        final EditText e = new EditText(this);
        e.setText(value);
        e.setSingleLine(true);
        e.setSelectAllOnFocus(true);
        FrameLayout f = new FrameLayout(this);
        f.setPadding(px(20), px(8), px(20), 0);
        f.addView(e);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(title).setView(f)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface di, int w) {
                        String s = e.getText().toString().trim();
                        if (!s.isEmpty()) cb.on(s);
                    }
                }).setNegativeButton("Cancel", null).create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
        e.requestFocus();
    }

    private interface StrCallback { void on(String s); }

    // ================================================================== HOME
    private void showHome() {
        screen = HOME;
        keepScreenOn(false);
        cur = null;
        LinearLayout root = col();
        root.setBackgroundColor(BG);

        ScrollView sv = new ScrollView(this);
        LinearLayout list = col();
        list.setPadding(px(16), px(20), px(16), px(24));
        sv.addView(list);

        list.addView(tv("Hang It", 32, INK, true));
        TextView sub = tv("Plan a picture wall, then get the exact spot for every nail.", 15, SOFT, false);
        sub.setPadding(0, px(2), 0, px(16));
        list.addView(sub);

        LinearLayout acts = row();
        acts.addView(btn("+ New wall", 0, new View.OnClickListener() {
            @Override
            public void onClick(View v) { newWallDialog(); }
        }), lp(0, px(50), 1));
        View sp = new View(this);
        acts.addView(sp, lp(px(10), 1, 0));
        acts.addView(btn("Bubble level", 1, new View.OnClickListener() {
            @Override
            public void onClick(View v) { levelReturn = HOME; showLevel(); }
        }), lp(0, px(50), 1));
        list.addView(acts);

        TextView h = tv(walls.isEmpty() ? "" : "Your walls", 13, SOFT, true);
        h.setPadding(px(2), px(22), 0, px(8));
        list.addView(h);

        if (walls.isEmpty()) {
            LinearLayout empty = col();
            empty.setBackground(round(CARD, 16, LINE));
            empty.setPadding(px(18), px(18), px(18), px(18));
            empty.addView(tv("No walls yet", 17, INK, true));
            TextView t = tv("Start with a template like a row of three or a staircase, then change the frames to match yours. "
                    + "Hang It works out where each nail goes, allowing for the wire or D-rings on the back.", 14, SOFT, false);
            t.setPadding(0, px(6), 0, 0);
            empty.addView(t);
            list.addView(empty, lpm(MATCH, WRAP, 0, 8, 0, 0));
        }

        for (final Wall w : walls) {
            LinearLayout card = row();
            card.setBackground(round(CARD, 16, LINE));
            card.setPadding(px(10), px(10), px(12), px(10));
            WallView thumb = new WallView(this, true);
            thumb.setWall(w);
            card.addView(thumb, lp(px(120), px(90), 0));
            LinearLayout info = col();
            info.setPadding(px(12), 0, 0, 0);
            info.addView(tv(w.name, 17, INK, true));
            Layout.Plan p = Layout.compute(w);
            int done = Long.bitCount(w.doneMask);
            String meta = w.frames.size() + (w.frames.size() == 1 ? " frame" : " frames") + " · " + Wall.MODE_NAMES[w.mode]
                    + " · " + p.nails.size() + (p.nails.size() == 1 ? " nail" : " nails");
            info.addView(tv(meta, 13, SOFT, false));
            String st = done > 0 ? (done >= p.nails.size() ? "All hung" : done + " of " + p.nails.size() + " nails in")
                    : "Edited " + DateFormat.getMediumDateFormat(this).format(new java.util.Date(w.updated));
            info.addView(tv(st, 13, done > 0 && done >= p.nails.size() ? GREEN : SOFT, false));
            card.addView(info, lp(0, WRAP, 1));
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { cur = w; showEditor(); }
            });
            card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) { wallMenu(w); return true; }
            });
            list.addView(card, lpm(MATCH, WRAP, 0, 0, 0, 10));
        }
        if (!walls.isEmpty()) {
            TextView tip = tv("Long-press a wall to rename, copy or delete it.", 12, SOFT, false);
            tip.setPadding(px(2), px(4), 0, 0);
            list.addView(tip);
        }

        root.addView(sv, lp(MATCH, 0, 1));
        setContentView(root);
    }

    private void newWallDialog() {
        final String[] names = {"Blank (one frame)", "Row of three", "Grid of six", "Staircase", "Over the sofa"};
        new AlertDialog.Builder(this).setTitle("Start from")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        Wall w = Wall.template(which, defaultInch());
                        walls.add(0, w);
                        cur = w;
                        persist();
                        showEditor();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    private void wallMenu(final Wall w) {
        new AlertDialog.Builder(this).setTitle(w.name)
                .setItems(new String[]{"Rename", "Duplicate", "Delete"}, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            askText("Rename wall", w.name, new StrCallback() {
                                @Override
                                public void on(String s) { w.name = s; persist(); showHome(); }
                            });
                        } else if (which == 1) {
                            walls.add(0, duplicate(w));
                            persist();
                            showHome();
                        } else {
                            confirmDelete(w);
                        }
                    }
                }).show();
    }

    private Wall duplicate(Wall w) {
        try {
            Wall c = Store.fromJson(Store.toJson(w));
            c.id = String.valueOf(System.currentTimeMillis());
            c.name = w.name + " copy";
            c.doneMask = 0;
            c.updated = System.currentTimeMillis();
            return c;
        } catch (Exception e) {
            return Wall.template(0, w.inch);
        }
    }

    private void confirmDelete(final Wall w) {
        new AlertDialog.Builder(this).setTitle("Delete \"" + w.name + "\"?")
                .setMessage("This removes the plan and its frames.")
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int i) {
                        walls.remove(w);
                        persist();
                        showHome();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    // ================================================================== EDITOR
    private void showEditor() {
        screen = EDITOR;
        keepScreenOn(false);
        LinearLayout root = col();
        root.setBackgroundColor(BG);

        LinearLayout bar = topBar(cur.name, new View.OnClickListener() {
            @Override
            public void onClick(View v) { showHome(); }
        }, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askText("Rename wall", cur.name, new StrCallback() {
                    @Override
                    public void on(String s) { cur.name = s; persist(); showEditor(); }
                });
            }
        });
        bar.addView(barButton("Share", new View.OnClickListener() {
            @Override
            public void onClick(View v) { shareMenu(); }
        }));
        bar.addView(barButton("More", new View.OnClickListener() {
            @Override
            public void onClick(View v) { editorMore(); }
        }));
        root.addView(bar);

        editorView = new WallView(this, false);
        editorView.setWall(cur);
        editorView.setListener(new WallView.Listener() {
            @Override
            public void onFrameTap(int index) {
                if (index < 0) { editorView.setSelected(-1); updateStatus(); return; }
                editorView.setSelected(index);
                frameDialog(index);
            }

            @Override
            public void onFrameMoved(int index) {
                changed();
                updateStatus();
            }
        });
        int h = Math.round(getResources().getDisplayMetrics().heightPixels * 0.42f);
        root.addView(editorView, lp(MATCH, h, 0));

        LinearLayout statusRow = row();
        statusRow.setPadding(px(14), px(4), px(6), px(4));
        statusRow.setBackgroundColor(0xFFEFE8DC);
        editorStatus = tv("", 13, SOFT, false);
        statusRow.addView(editorStatus, lp(0, WRAP, 1));
        final Button zoomBtn = barButton(editorView.isZoomed() ? "Whole wall" : "Zoom in", null);
        zoomBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editorView.setZoom(!editorView.isZoomed());
                zoomBtn.setText(editorView.isZoomed() ? "Whole wall" : "Zoom in");
            }
        });
        statusRow.addView(zoomBtn, lp(WRAP, px(40), 0));
        root.addView(statusRow);

        ScrollView sv = new ScrollView(this);
        editorPanel = col();
        editorPanel.setPadding(px(16), px(12), px(16), px(16));
        sv.addView(editorPanel);
        root.addView(sv, lp(MATCH, 0, 1));

        LinearLayout bottom = row();
        bottom.setPadding(px(16), px(8), px(16), px(12));
        bottom.setBackgroundColor(BG);
        bottom.addView(btn("Nail list", 1, new View.OnClickListener() {
            @Override
            public void onClick(View v) { showNails(); }
        }), lp(0, px(50), 1));
        bottom.addView(new View(this), lp(px(10), 1, 0));
        bottom.addView(btn("Start hanging", 0, new View.OnClickListener() {
            @Override
            public void onClick(View v) { hangReturn = EDITOR; startHanging(); }
        }), lp(0, px(50), 1));
        root.addView(bottom);

        setContentView(root);
        fillPanel();
        updateStatus();
    }

    private void refreshEditor() {
        editorView.refresh();
        fillPanel();
        updateStatus();
    }

    private void updateStatus() {
        if (editorStatus == null) return;
        Layout.Plan p = editorView.plan();
        if (p != null && !p.warnings.isEmpty()) {
            editorStatus.setText("⚠ " + p.warnings.get(0));
            editorStatus.setTextColor(RED);
        } else {
            int n = p == null ? 0 : p.nails.size();
            String s = cur.mode == Wall.FREE ? "Drag frames. They snap to each other and the gap." : "Tap a frame to change it.";
            editorStatus.setText(n + (n == 1 ? " nail · " : " nails · ") + s);
            editorStatus.setTextColor(SOFT);
        }
    }

    private void section(String title) {
        TextView t = tv(title, 13, SOFT, true);
        t.setPadding(px(2), px(16), 0, px(6));
        editorPanel.addView(t);
    }

    private void settingRow(LinearLayout parent, String label, String value, View.OnClickListener l) {
        LinearLayout r = row();
        r.setMinimumHeight(px(48));
        r.setPadding(px(14), 0, px(14), 0);
        r.addView(tv(label, 15, INK, false), lp(0, WRAP, 1));
        TextView v = tv(value, 15, BLUE, true);
        r.addView(v);
        r.setOnClickListener(l);
        parent.addView(r, lp(MATCH, px(50), 0));
    }

    private LinearLayout group() {
        LinearLayout g = col();
        g.setBackground(round(CARD, 14, LINE));
        editorPanel.addView(g, lp(MATCH, WRAP, 0));
        return g;
    }

    private void divider(LinearLayout g) {
        View v = new View(this);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams p = lp(MATCH, Math.max(1, px(1) / 2 + 1), 0);
        p.setMargins(px(14), 0, 0, 0);
        g.addView(v, p);
    }

    private void fillPanel() {
        editorPanel.removeAllViews();
        final boolean in = cur.inch;

        section("LAYOUT");
        editorPanel.addView(segmented(Wall.MODE_NAMES, cur.mode, new IntCallback() {
            @Override
            public void on(int v) {
                if (v == cur.mode) return;
                if (v == Wall.FREE) Layout.freeze(cur);
                cur.mode = v;
                changed();
                refreshEditor();
            }
        }), lp(MATCH, WRAP, 0));

        // frames strip
        section("FRAMES");
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = row();
        for (int i = 0; i < cur.frames.size(); i++) {
            final int idx = i;
            Frame f = cur.frames.get(i);
            LinearLayout chip = row();
            chip.setBackground(round(CARD, 14, idx == editorView.getSelected() ? BLUE : LINE));
            chip.setPadding(px(10), px(8), px(12), px(8));
            View sw = new View(this);
            GradientDrawable g = round(f.color, 4, 0x33000000);
            sw.setBackground(g);
            chip.addView(sw, lp(px(18), px(24), 0));
            LinearLayout t = col();
            t.setPadding(px(8), 0, 0, 0);
            t.addView(tv(f.label, 14, INK, true));
            t.addView(tv(Units.num(f.w, in) + " × " + Units.num(f.h, in), 12, SOFT, false));
            chip.addView(t);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { editorView.setSelected(idx); frameDialog(idx); }
            });
            strip.addView(chip, lpm(WRAP, px(56), 0, 0, 8, 0));
        }
        Button add = btn("+ Add", 1, new View.OnClickListener() {
            @Override
            public void onClick(View v) { addFrame(); }
        });
        strip.addView(add, lp(WRAP, px(56), 0));
        hs.addView(strip);
        editorPanel.addView(hs);

        // arrangement settings
        if (cur.mode != Wall.FREE) {
            section("SPACING");
            LinearLayout g = group();
            settingRow(g, "Gap between frames", Units.fmt(cur.gap, in), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askLength("Gap between frames", "Designers usually use 5 to 10 cm (2 to 4 in).", cur.gap, false, 0, new LenCallback() {
                        @Override
                        public void on(double mm) { cur.gap = mm; changed(); refreshEditor(); }
                    });
                }
            });
            if (cur.mode == Wall.ROW) {
                divider(g);
                final String[] al = {"Centres", "Tops", "Bottoms"};
                settingRow(g, "Line up", al[cur.align], new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        new AlertDialog.Builder(MainActivity.this).setTitle("Line frames up by")
                                .setSingleChoiceItems(al, cur.align, new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface d, int w) { cur.align = w; d.dismiss(); changed(); refreshEditor(); }
                                }).show();
                    }
                });
            } else if (cur.mode == Wall.GRID) {
                divider(g);
                settingRow(g, "Columns", String.valueOf(cur.cols), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        final String[] opts = {"1", "2", "3", "4", "5", "6"};
                        new AlertDialog.Builder(MainActivity.this).setTitle("Columns")
                                .setSingleChoiceItems(opts, Math.max(0, Math.min(5, cur.cols - 1)), new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface d, int w) { cur.cols = w + 1; d.dismiss(); changed(); refreshEditor(); }
                                }).show();
                    }
                });
            } else if (cur.mode == Wall.STAIRS) {
                divider(g);
                settingRow(g, "Each frame climbs", Units.fmt(cur.stairRise, in), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        askLength("Each frame climbs", "How much higher each frame's middle sits than the one before. "
                                + "Match your stairs' rise (about 18 cm / 7 in). Use a minus number to step down instead.",
                                cur.stairRise, true, 0, new LenCallback() {
                                    @Override
                                    public void on(double mm) { cur.stairRise = mm; changed(); refreshEditor(); }
                                });
                    }
                });
            }

            section("PLACEMENT");
            editorPanel.addView(segmented(new String[]{"Eye level", "Above furniture"}, cur.anchor, new IntCallback() {
                @Override
                public void on(int v) {
                    cur.anchor = v;
                    if (v == Wall.ANCHOR_FURNITURE) cur.furniture = true;
                    changed();
                    refreshEditor();
                }
            }), lpm(MATCH, WRAP, 0, 0, 0, 8));
            LinearLayout pg = group();
            if (cur.anchor == Wall.ANCHOR_EYE) {
                settingRow(pg, "Middle of the group", Units.fmt(cur.centreH, in) + " up", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        askLength("Middle of the group", "Galleries hang the middle of a picture at about 145 cm (57 in) above the floor.",
                                cur.centreH, false, 0, new LenCallback() {
                                    @Override
                                    public void on(double mm) { cur.centreH = mm; changed(); refreshEditor(); }
                                });
                    }
                });
                divider(pg);
            } else {
                settingRow(pg, "Space above furniture", Units.fmt(cur.furnGap, in), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        askLength("Space above furniture", "Leave about 20 to 25 cm (8 to 10 in) between the furniture and the lowest frame.",
                                cur.furnGap, false, 0, new LenCallback() {
                                    @Override
                                    public void on(double mm) { cur.furnGap = mm; changed(); refreshEditor(); }
                                });
                    }
                });
                divider(pg);
            }
            settingRow(pg, "Middle across", Units.fmt(cur.groupX, in) + " from left", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askLength("Middle across", "Where the middle of the group (and the furniture) sits, measured from the left edge of the wall. "
                            + "Middle of the wall is " + Units.fmt(cur.wallW / 2, cur.inch) + ".", cur.groupX, false, 0, new LenCallback() {
                        @Override
                        public void on(double mm) { cur.groupX = mm; changed(); refreshEditor(); }
                    });
                }
            });
        }

        section("FURNITURE");
        LinearLayout fg = group();
        if (cur.anchor != Wall.ANCHOR_FURNITURE || cur.mode == Wall.FREE) {
            settingRow(fg, "Show sofa or sideboard", cur.furniture ? "On" : "Off", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cur.furniture = !cur.furniture;
                    if (!cur.furniture && cur.anchor == Wall.ANCHOR_FURNITURE) cur.anchor = Wall.ANCHOR_EYE;
                    changed();
                    refreshEditor();
                }
            });
        }
        if (cur.furniture) {
            if (fg.getChildCount() > 0) divider(fg);
            settingRow(fg, "Furniture width", Units.fmt(cur.furnW, in), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askLength("Furniture width", "A group usually looks best at about two thirds of the furniture's width.", cur.furnW, false, 10, new LenCallback() {
                        @Override
                        public void on(double mm) { cur.furnW = mm; changed(); refreshEditor(); }
                    });
                }
            });
            divider(fg);
            settingRow(fg, "Furniture height", Units.fmt(cur.furnH, in), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    askLength("Furniture height", "Floor to the top of the sofa back or sideboard.", cur.furnH, false, 10, new LenCallback() {
                        @Override
                        public void on(double mm) { cur.furnH = mm; changed(); refreshEditor(); }
                    });
                }
            });
            if (cur.mode != Wall.FREE && !cur.frames.isEmpty()) {
                Layout.Plan p = editorView.plan();
                double ratio = (p.maxX - p.minX) / Math.max(1, cur.furnW);
                TextView note = tv(String.format(Locale.US, "Your group is %d%% of the furniture's width%s", Math.round(ratio * 100),
                        ratio < 0.55 ? " (a little narrow)." : ratio > 0.9 ? " (a little wide)." : ", a good balance."), 12, SOFT, false);
                note.setPadding(px(4), px(6), 0, 0);
                editorPanel.addView(note);
            }
        }

        section("WALL");
        LinearLayout wg = group();
        settingRow(wg, "Wall width", Units.fmt(cur.wallW, in), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askLength("Wall width", "Corner to corner, or door frame to corner.", cur.wallW, false, 100, new LenCallback() {
                    @Override
                    public void on(double mm) {
                        boolean centred = Math.abs(cur.groupX - cur.wallW / 2) < 1;
                        cur.wallW = mm;
                        if (centred) cur.groupX = mm / 2;
                        changed();
                        refreshEditor();
                    }
                });
            }
        });
        divider(wg);
        settingRow(wg, "Wall height", Units.fmt(cur.wallH, in), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askLength("Wall height", "Floor to ceiling.", cur.wallH, false, 100, new LenCallback() {
                    @Override
                    public void on(double mm) { cur.wallH = mm; changed(); refreshEditor(); }
                });
            }
        });

        section("MEASURE");
        editorPanel.addView(segmented(new String[]{"Centimetres", "Inches"}, in ? 1 : 0, new IntCallback() {
            @Override
            public void on(int v) {
                cur.inch = v == 1;
                store.putBool("inch", cur.inch);
                persist();
                refreshEditor();
            }
        }), lpm(MATCH, WRAP, 0, 0, 0, 8));
        editorPanel.addView(segmented(new String[]{"Heights from floor", "From ceiling"}, cur.fromCeiling ? 1 : 0, new IntCallback() {
            @Override
            public void on(int v) {
                cur.fromCeiling = v == 1;
                persist();
                refreshEditor();
            }
        }), lp(MATCH, WRAP, 0));
        TextView tip = tv("Measuring down from the ceiling is handy when a sofa is in the way of the floor.", 12, SOFT, false);
        tip.setPadding(px(4), px(6), 0, 0);
        editorPanel.addView(tip);
    }

    private void addFrame() {
        Frame f;
        if (cur.frames.isEmpty()) {
            f = new Frame("A", 400, 500, 80, SWATCH[1]);
        } else {
            Frame last = cur.frames.get(cur.frames.size() - 1);
            f = last.copy();
            f.label = nextLabel();
        }
        if (cur.mode == Wall.FREE) {
            Layout.Plan p = editorView.plan();
            if (cur.frames.isEmpty()) {
                f.x = cur.groupX - f.w / 2;
                f.top = cur.centreH + f.h / 2;
            } else {
                f.x = p.maxX + cur.gap;
                f.top = p.maxY;
                if (f.x + f.w > cur.wallW) { f.x = p.minX; f.top = p.minY - cur.gap; }
            }
        }
        cur.frames.add(f);
        changed();
        editorView.setSelected(cur.frames.size() - 1);
        refreshEditor();
        frameDialog(cur.frames.size() - 1);
    }

    private String nextLabel() {
        for (char ch = 'A'; ch <= 'Z'; ch++) {
            boolean used = false;
            for (Frame f : cur.frames) if (f.label.equals(String.valueOf(ch))) used = true;
            if (!used) return String.valueOf(ch);
        }
        return "Frame " + (cur.frames.size() + 1);
    }

    // ------------------------------------------------------------------ frame dialog
    private void frameDialog(final int idx) {
        final Frame f = cur.frames.get(idx);
        final boolean in = cur.inch;
        final int[] hanger = {f.hanger};
        final int[] color = {f.color};

        ScrollView sv = new ScrollView(this);
        final LinearLayout box = col();
        box.setPadding(px(20), px(8), px(20), px(4));
        sv.addView(box);

        box.addView(tv("Name", 12, SOFT, true));
        final EditText name = new EditText(this);
        name.setText(f.label);
        name.setSingleLine(true);
        box.addView(name);

        LinearLayout sizes = row();
        LinearLayout wc = col();
        wc.addView(tv("Width (" + Units.unit(in) + ")", 12, SOFT, true));
        final EditText ew = numberField(f.w, in, false);
        wc.addView(ew);
        LinearLayout hc = col();
        hc.addView(tv("Height (" + Units.unit(in) + ")", 12, SOFT, true));
        final EditText eh = numberField(f.h, in, false);
        hc.addView(eh);
        sizes.addView(wc, lp(0, WRAP, 1));
        sizes.addView(new View(this), lp(px(12), 1, 0));
        sizes.addView(hc, lp(0, WRAP, 1));
        LinearLayout.LayoutParams sp = lp(MATCH, WRAP, 0);
        sp.topMargin = px(8);
        box.addView(sizes, sp);
        TextView sizeTip = tv("Outside edge of the frame.", 12, SOFT, false);
        box.addView(sizeTip);

        TextView ht = tv("Hanger on the back", 12, SOFT, true);
        ht.setPadding(0, px(14), 0, px(6));
        box.addView(ht);
        final LinearLayout hangerHolder = col();
        box.addView(hangerHolder);

        final TextView dropLabel = tv("", 12, SOFT, true);
        dropLabel.setPadding(0, px(10), 0, 0);
        box.addView(dropLabel);
        final EditText ed = numberField(f.drop, in, false);
        box.addView(ed);
        final TextView dropTip = tv("", 12, SOFT, false);
        box.addView(dropTip);

        final TextView ringLabel = tv("Distance between the D-rings (" + Units.unit(in) + ")", 12, SOFT, true);
        ringLabel.setPadding(0, px(10), 0, 0);
        box.addView(ringLabel);
        final EditText er = numberField(f.ringSpacing, in, false);
        box.addView(er);

        final Runnable syncHanger = new Runnable() {
            @Override
            public void run() {
                hangerHolder.removeAllViews();
                final Runnable self = this;
                hangerHolder.addView(segmented(new String[]{"Wire or hook", "Two D-rings"}, hanger[0], new IntCallback() {
                    @Override
                    public void on(int v) { hanger[0] = v; self.run(); }
                }));
                boolean rings = hanger[0] == Frame.TWO_RINGS;
                dropLabel.setText((rings ? "Top of frame to top of D-rings" : "Top of frame to wire") + " (" + Units.unit(in) + ")");
                dropTip.setText(rings ? "Measure from the top edge down to the inside top of a ring, where it rests on the nail."
                        : "Pull the wire up tight towards the top, as it will hang, and measure from the top edge down to it. "
                        + "For a sawtooth or keyhole, measure to its top.");
                ringLabel.setVisibility(rings ? View.VISIBLE : View.GONE);
                er.setVisibility(rings ? View.VISIBLE : View.GONE);
            }
        };
        syncHanger.run();

        TextView ct = tv("Frame colour", 12, SOFT, true);
        ct.setPadding(0, px(14), 0, px(6));
        box.addView(ct);
        final LinearLayout swatches = row();
        final Runnable syncColor = new Runnable() {
            @Override
            public void run() {
                swatches.removeAllViews();
                for (int i = 0; i < SWATCH.length; i++) {
                    final int c = SWATCH[i];
                    View v = new View(MainActivity.this);
                    GradientDrawable g = round(c, 15, 0);
                    g.setStroke(px(c == color[0] ? 3 : 1), c == color[0] ? BLUE : 0x33000000);
                    v.setBackground(g);
                    v.setContentDescription(SWATCH_NAMES[i]);
                    final Runnable self = this;
                    v.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View vv) { color[0] = c; self.run(); }
                    });
                    swatches.addView(v, lpm(px(30), px(30), 0, 0, 6, 0));
                }
            }
        };
        syncColor.run();
        HorizontalScrollView shs = new HorizontalScrollView(this);
        shs.addView(swatches);
        box.addView(shs);

        // quick actions
        LinearLayout quick = row();
        quick.setPadding(0, px(14), 0, 0);
        box.addView(quick);

        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Frame " + f.label).setView(sv)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Delete", null).create();

        View.OnClickListener moveLeft = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (idx > 0) {
                    Frame t = cur.frames.remove(idx);
                    cur.frames.add(idx - 1, t);
                    editorView.setSelected(idx - 1);
                    changed();
                    refreshEditor();
                }
                d.dismiss();
            }
        };
        View.OnClickListener moveRight = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (idx < cur.frames.size() - 1) {
                    Frame t = cur.frames.remove(idx);
                    cur.frames.add(idx + 1, t);
                    editorView.setSelected(idx + 1);
                    changed();
                    refreshEditor();
                }
                d.dismiss();
            }
        };
        View.OnClickListener dup = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Frame c = f.copy();
                c.label = nextLabel();
                if (cur.mode == Wall.FREE) { c.x = f.x + f.w + cur.gap; c.top = f.top; }
                cur.frames.add(idx + 1, c);
                editorView.setSelected(idx + 1);
                changed();
                refreshEditor();
                d.dismiss();
            }
        };
        if (cur.mode != Wall.FREE) {
            quick.addView(btn("◀ Move", 1, moveLeft), lpm(0, px(44), 0, 0, 6, 0));
            ((LinearLayout.LayoutParams) quick.getChildAt(0).getLayoutParams()).weight = 1;
            Button mr = btn("Move ▶", 1, moveRight);
            quick.addView(mr, lpm(0, px(44), 0, 0, 6, 0));
            ((LinearLayout.LayoutParams) mr.getLayoutParams()).weight = 1;
        }
        Button db = btn("Duplicate", 1, dup);
        quick.addView(db, lpm(0, px(44), 0, 0, 0, 0));
        ((LinearLayout.LayoutParams) db.getLayoutParams()).weight = 1;

        d.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface di) {
                d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        double w = Units.parse(ew.getText().toString(), in);
                        double h = Units.parse(eh.getText().toString(), in);
                        double dr = Units.parse(ed.getText().toString(), in);
                        double rs = Units.parse(er.getText().toString(), in);
                        if (Double.isNaN(w) || w < 10) { ew.setError("Enter the width"); return; }
                        if (Double.isNaN(h) || h < 10) { eh.setError("Enter the height"); return; }
                        if (Double.isNaN(dr) || dr < 0) { ed.setError("Enter a number"); return; }
                        if (dr >= h) { ed.setError("Must be less than the height"); return; }
                        boolean rings = hanger[0] == Frame.TWO_RINGS;
                        if (rings && (Double.isNaN(rs) || rs <= 0)) { er.setError("Enter the spacing"); return; }
                        if (rings && rs > w) { er.setError("Can't be wider than the frame"); return; }
                        String nm = name.getText().toString().trim();
                        if (!nm.isEmpty()) f.label = nm;
                        if (cur.mode == Wall.FREE) {
                            // keep the frame centred where it was
                            f.x += (f.w - w) / 2;
                            f.top += (h - f.h) / 2;
                        }
                        f.w = w; f.h = h; f.drop = dr; f.hanger = hanger[0];
                        if (rings) f.ringSpacing = rs;
                        f.color = color[0];
                        changed();
                        refreshEditor();
                        d.dismiss();
                    }
                });
                d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (cur.frames.size() <= 1) { toast("A wall needs at least one frame."); return; }
                        cur.frames.remove(idx);
                        editorView.setSelected(-1);
                        changed();
                        refreshEditor();
                        d.dismiss();
                    }
                });
                d.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(RED);
            }
        });
        d.show();
    }

    private void editorMore() {
        new AlertDialog.Builder(this).setTitle(cur.name)
                .setItems(new String[]{"Rename", "Duplicate wall", "Centre the group on the wall", "Bubble level", "Delete wall"},
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface di, int which) {
                                if (which == 0) {
                                    askText("Rename wall", cur.name, new StrCallback() {
                                        @Override
                                        public void on(String s) { cur.name = s; persist(); showEditor(); }
                                    });
                                } else if (which == 1) {
                                    Wall c = duplicate(cur);
                                    walls.add(0, c);
                                    cur = c;
                                    persist();
                                    showEditor();
                                    toast("Copied. You're now editing the copy.");
                                } else if (which == 2) {
                                    centreGroup();
                                } else if (which == 3) {
                                    levelReturn = EDITOR;
                                    showLevel();
                                } else {
                                    new AlertDialog.Builder(MainActivity.this).setTitle("Delete \"" + cur.name + "\"?")
                                            .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                                                @Override
                                                public void onClick(DialogInterface d, int i) {
                                                    walls.remove(cur);
                                                    persist();
                                                    showHome();
                                                }
                                            }).setNegativeButton("Cancel", null).show();
                                }
                            }
                        }).show();
    }

    private void centreGroup() {
        if (cur.mode == Wall.FREE) {
            Layout.Plan p = Layout.compute(cur);
            double dx = cur.wallW / 2 - (p.minX + p.maxX) / 2;
            for (Frame f : cur.frames) f.x += dx;
        }
        cur.groupX = cur.wallW / 2;
        changed();
        refreshEditor();
    }

    private void shareMenu() {
        new AlertDialog.Builder(this).setTitle("Share")
                .setItems(new String[]{"Share nail list as text", "Share picture of the plan", "Save picture to Pictures"},
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int which) {
                                if (which == 0) shareText();
                                else exportImage(which == 1);
                            }
                        }).show();
    }

    private void shareText() {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "Hang It: " + cur.name);
        i.putExtra(Intent.EXTRA_TEXT, Layout.describe(cur));
        startActivity(Intent.createChooser(i, "Share nail list"));
    }

    private void exportImage(final boolean share) {
        if (Build.VERSION.SDK_INT < 29) {
            toast("Saving pictures needs Android 10 or newer. Sharing the nail list as text works on every phone.");
            return;
        }
        try {
            int w = 1600, h = (int) Math.max(900, Math.min(2400, 1600 * cur.wallH / Math.max(1, cur.wallW) + 160));
            WallView v = new WallView(this, false);
            v.setWall(cur);
            v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            v.layout(0, 0, w, h);
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            v.draw(c);
            Uri uri = saveBitmap(bmp);
            if (share) {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("image/png");
                i.putExtra(Intent.EXTRA_STREAM, uri);
                i.putExtra(Intent.EXTRA_TEXT, Layout.describe(cur));
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(i, "Share plan"));
            } else {
                toast("Saved to Pictures/Hang It");
            }
        } catch (Throwable t) {
            toast("Couldn't save the picture.");
        }
    }

    private Uri saveBitmap(Bitmap bmp) throws Exception {
        String name = "hangit_" + System.currentTimeMillis() + ".png";
        ContentResolver cr = getContentResolver();
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        cv.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
        if (Build.VERSION.SDK_INT >= 29) {
            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Hang It");
            cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
        }
        Uri uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
        if (uri == null) throw new Exception("no media store entry");
        OutputStream os = cr.openOutputStream(uri);
        if (os == null) throw new Exception("cannot open output");
        try {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        } finally {
            os.close();
        }
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues done = new ContentValues();
            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
            cr.update(uri, done, null, null);
        }
        return uri;
    }

    // ================================================================== NAIL LIST
    private void showNails() {
        screen = NAILS;
        keepScreenOn(false);
        final boolean in = cur.inch;
        LinearLayout root = col();
        root.setBackgroundColor(BG);
        LinearLayout bar = topBar("Nails · " + cur.name, new View.OnClickListener() {
            @Override
            public void onClick(View v) { showEditor(); }
        }, null);
        bar.addView(barButton("Share", new View.OnClickListener() {
            @Override
            public void onClick(View v) { shareText(); }
        }));
        root.addView(bar);

        ScrollView sv = new ScrollView(this);
        LinearLayout list = col();
        list.setPadding(px(16), px(12), px(16), px(16));
        sv.addView(list);
        Layout.Plan p = Layout.compute(cur);

        TextView how = tv("Across is measured from the left edge of the wall. " + (cur.fromCeiling
                ? "Down is measured from the ceiling." : "Up is measured from the floor.")
                + " Each nail also shows how far it is from the one before, so you can measure nail to nail.", 14, SOFT, false);
        how.setPadding(px(2), 0, 0, px(10));
        list.addView(how);

        for (String w : p.warnings) {
            TextView t = tv("⚠ " + w, 14, RED, true);
            t.setBackground(round(0xFFFBE7E3, 12, 0));
            t.setPadding(px(12), px(10), px(12), px(10));
            list.addView(t, lpm(MATCH, WRAP, 0, 0, 0, 8));
        }

        Layout.Nail prev = null;
        for (int k = 0; k < p.nails.size(); k++) {
            final int nk = k;
            Layout.Nail n = p.nails.get(k);
            Frame f = cur.frames.get(n.frame);
            boolean done = n.number <= 63 && (cur.doneMask & (1L << (n.number - 1))) != 0;
            LinearLayout card = row();
            card.setBackground(round(CARD, 14, LINE));
            card.setPadding(px(12), px(12), px(12), px(12));
            TextView num = tv(done ? "✓" : String.valueOf(n.number), 16, 0xFFFFFFFF, true);
            num.setGravity(Gravity.CENTER);
            num.setBackground(round(done ? GREEN : 0xFFE0453A, 18, 0));
            card.addView(num, lp(px(36), px(36), 0));
            LinearLayout info = col();
            info.setPadding(px(12), 0, 0, 0);
            info.addView(tv(f.label + (n.which.isEmpty() ? "" : " · " + n.which), 15, INK, true));
            info.addView(tv("across " + Units.fmt(n.x, in) + (cur.fromCeiling ? " · down " : " · up ")
                    + Units.fmt(Layout.measuredHeight(cur, n), in), 16, INK, false));
            if (prev != null) info.addView(tv("from nail " + prev.number + ": " + Layout.relative(prev, n, in), 13, SOFT, false));
            card.addView(info, lp(0, WRAP, 1));
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { hangReturn = NAILS; hangIndex = nk; showHang(); }
            });
            list.addView(card, lpm(MATCH, WRAP, 0, 0, 0, 8));
            prev = n;
        }

        LinearLayout tips = col();
        tips.setBackground(round(0xFFEDE6DA, 14, 0));
        tips.setPadding(px(14), px(12), px(14), px(12));
        tips.addView(tv("Tips", 14, INK, true));
        tips.addView(tv("• Mark each spot with a pencil cross before you drill or hammer.\n"
                + "• Put a strip of masking tape over the spot so the plaster doesn't crack.\n"
                + "• Check for pipes and cables before drilling, especially straight above and below sockets and switches.\n"
                + "• Once a frame is up, stand the phone on top of it and use the level.", 13, SOFT, false));
        list.addView(tips, lpm(MATCH, WRAP, 0, 8, 0, 0));

        root.addView(sv, lp(MATCH, 0, 1));
        LinearLayout bottom = row();
        bottom.setPadding(px(16), px(8), px(16), px(12));
        bottom.addView(btn("Start hanging", 0, new View.OnClickListener() {
            @Override
            public void onClick(View v) { hangReturn = NAILS; startHanging(); }
        }), lp(0, px(50), 1));
        root.addView(bottom);
        setContentView(root);
    }

    // ================================================================== HANG MODE
    private void startHanging() {
        Layout.Plan p = Layout.compute(cur);
        hangIndex = 0;
        for (int k = 0; k < p.nails.size() && k < 63; k++) {
            if ((cur.doneMask & (1L << k)) == 0) { hangIndex = k; break; }
        }
        showHang();
    }

    private void showHang() {
        screen = HANG;
        keepScreenOn(true);
        final boolean in = cur.inch;
        final Layout.Plan p = Layout.compute(cur);
        if (p.nails.isEmpty()) { showEditor(); return; }
        hangIndex = Math.max(0, Math.min(p.nails.size() - 1, hangIndex));
        final Layout.Nail n = p.nails.get(hangIndex);
        final Frame f = cur.frames.get(n.frame);
        final boolean done = n.number <= 63 && (cur.doneMask & (1L << (n.number - 1))) != 0;

        LinearLayout root = col();
        root.setBackgroundColor(BG);
        LinearLayout bar = topBar("Nail " + n.number + " of " + p.nails.size(), new View.OnClickListener() {
            @Override
            public void onClick(View v) { onBackPressed(); }
        }, null);
        bar.addView(barButton("Level", new View.OnClickListener() {
            @Override
            public void onClick(View v) { levelReturn = HANG; showLevel(); }
        }));
        root.addView(bar);

        WallView wv = new WallView(this, false);
        wv.setWall(cur);
        wv.setZoom(true);
        wv.setHighlightNail(n.number);
        root.addView(wv, lp(MATCH, Math.round(getResources().getDisplayMetrics().heightPixels * 0.34f), 0));

        ScrollView sv = new ScrollView(this);
        LinearLayout body = col();
        body.setPadding(px(16), px(14), px(16), px(8));
        sv.addView(body);

        body.addView(tv(f.label + (n.which.isEmpty() ? "" : " · " + n.which), 16, SOFT, true));
        body.addView(bigMeasure("ACROSS", Units.fmt(n.x, in), "from the left edge of the wall"));
        body.addView(bigMeasure(cur.fromCeiling ? "DOWN" : "UP", Units.fmt(Layout.measuredHeight(cur, n), in),
                cur.fromCeiling ? "from the ceiling" : "from the floor"));
        if (hangIndex > 0) {
            Layout.Nail pv = p.nails.get(hangIndex - 1);
            TextView rel = tv("Or from nail " + pv.number + ": " + Layout.relative(pv, n, in), 15, INK, false);
            rel.setBackground(round(0xFFEDE6DA, 12, 0));
            rel.setPadding(px(12), px(10), px(12), px(10));
            body.addView(rel, lpm(MATCH, WRAP, 0, 10, 0, 0));
        }
        if (n.which.equals("left ring")) {
            body.addView(note("The right ring's nail goes " + Units.fmt(Math.min(f.ringSpacing, f.w), in) + " to the right, at the same height."));
        }
        if (f.hanger == Frame.WIRE && f.w > 600) {
            body.addView(note("Wide frame: two nails about a third of the width apart keep it straighter. Set the frame to Two D-rings to plan that."));
        }
        root.addView(sv, lp(MATCH, 0, 1));

        LinearLayout bottom = row();
        bottom.setPadding(px(16), px(8), px(16), px(12));
        bottom.addView(btn("‹ Prev", 1, new View.OnClickListener() {
            @Override
            public void onClick(View v) { if (hangIndex > 0) { hangIndex--; showHang(); } }
        }), lp(0, px(54), 1));
        bottom.addView(new View(this), lp(px(10), 1, 0));
        Button main = btn(done ? "Not done yet" : "Nail is in ✓", done ? 1 : 0, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (n.number <= 63) cur.doneMask ^= (1L << (n.number - 1));
                persist();
                boolean nowDone = (cur.doneMask & (1L << (n.number - 1))) != 0;
                if (nowDone) {
                    int all = Math.min(63, p.nails.size());
                    if (Long.bitCount(cur.doneMask) >= all) {
                        allDone();
                        return;
                    }
                    if (hangIndex < p.nails.size() - 1) hangIndex++;
                }
                showHang();
            }
        });
        bottom.addView(main, lp(0, px(54), 2));
        bottom.addView(new View(this), lp(px(10), 1, 0));
        bottom.addView(btn("Next ›", 1, new View.OnClickListener() {
            @Override
            public void onClick(View v) { if (hangIndex < p.nails.size() - 1) { hangIndex++; showHang(); } }
        }), lp(0, px(54), 1));
        root.addView(bottom);
        setContentView(root);
    }

    private View bigMeasure(String what, String value, String from) {
        LinearLayout r = col();
        r.setBackground(round(CARD, 14, LINE));
        r.setPadding(px(14), px(10), px(14), px(12));
        r.addView(tv(what, 12, BLUE, true));
        r.addView(tv(value, 34, INK, true));
        r.addView(tv(from, 13, SOFT, false));
        r.setLayoutParams(lpm(MATCH, WRAP, 0, 10, 0, 0));
        return r;
    }

    private View note(String s) {
        TextView t = tv(s, 13, SOFT, false);
        t.setPadding(px(2), px(10), 0, 0);
        return t;
    }

    private void allDone() {
        new AlertDialog.Builder(this).setTitle("All nails are in")
                .setMessage("Hang the frames, then stand the phone on top of each one to get it perfectly level.")
                .setPositiveButton("Open level", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) { levelReturn = EDITOR; showLevel(); }
                })
                .setNegativeButton("Done", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) { showEditor(); }
                }).show();
    }

    // ================================================================== LEVEL
    private void showLevel() {
        screen = LEVEL;
        keepScreenOn(true);
        LinearLayout root = col();
        root.setBackgroundColor(0xFF1E2A26);
        LinearLayout bar = row();
        bar.setBackgroundColor(0xFF16201D);
        bar.setPadding(px(4), px(4), px(8), px(4));
        Button back = btn("‹", 2, new View.OnClickListener() {
            @Override
            public void onClick(View v) { leaveLevel(); }
        });
        back.setTextColor(0xFFFFFFFF);
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        back.setContentDescription("Back");
        bar.addView(back, lp(px(52), px(48), 0));
        bar.addView(tv("Bubble level", 19, 0xFFFFFFFF, true), lp(0, WRAP, 1));
        levelView = new LevelView(this, store);
        Button cal = btn("Set zero", 2, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this).setTitle("Set zero")
                        .setMessage("Rest the phone on something you know is level, in the position you'll use it, then tap Set. "
                                + "Phones aren't always perfectly square, so this makes readings more exact.")
                        .setPositiveButton("Set", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) { levelView.calibrate(); toast("Zero set for this position."); }
                        })
                        .setNeutralButton("Reset", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) { levelView.resetCalibration(); toast("Back to factory zero."); }
                        })
                        .setNegativeButton("Cancel", null).show();
            }
        });
        cal.setTextColor(0xFF9FE3B8);
        bar.addView(cal);
        root.addView(bar);
        root.addView(levelView, lp(MATCH, 0, 1));
        setContentView(root);
        levelView.start();
    }

    private void leaveLevel() {
        if (levelView != null) levelView.stop();
        levelView = null;
        if (levelReturn == HANG && cur != null) showHang();
        else if (levelReturn == EDITOR && cur != null) showEditor();
        else showHome();
    }
}
