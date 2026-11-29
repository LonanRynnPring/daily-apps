package com.dailyapps.photowall;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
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
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int HOME = 0, EDITOR = 1, GALLERY = 2;
    private static final int REQ_PHOTO = 1, REQ_FILL = 2, REQ_WALL = 3;

    private static final int BG = 0xFFF3F0EA, INK = 0xFF24221F, SOFT = 0xFF777068, CARD = 0xFFFFFFFF,
            ACCENT = 0xFF2E7DF6, LINE = 0xFFE2DDD3, RED = 0xFFC93B2F;

    private static final int[] WALL_COLORS = {
            0xFFF2EFE8, 0xFFD9D4C7, 0xFFBFB7A8, 0xFF9DAE9A, 0xFF6E8B74, 0xFFA9C1CF, 0xFF2F3B52, 0xFF1F2A2E,
            0xFFC9785D, 0xFFE3B98F, 0xFFE8D7A9, 0xFFD6A7A1, 0xFF7B4B5A, 0xFF4A4A48, 0xFFB5523B, 0xFF8A5E3C
    };
    private static final int[] MAT_COLORS = {0xFFFAF8F3, 0xFFF0E8D8, 0xFFBDBAB3, 0xFF1E1E1E, 0xFF2F3B52, 0xFF9DAE9A};
    private static final String[] MAT_NAMES = {"White", "Cream", "Grey", "Black", "Navy", "Sage"};

    private Store store;
    private List<Wall> walls;
    private Wall cur;
    private int screen = HOME;
    private float dp;

    private GalleryView gallery;
    private TextView info;
    private LinearLayout tools;
    private final List<String> history = new ArrayList<>();
    private int histIdx = -1;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        store = new Store(this);
        walls = store.load();
        Photos.cleanUp(this, walls);
        getWindow().setStatusBarColor(0xFFE8E3D9);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        showHome();
    }

    @Override
    protected void onPause() {
        super.onPause();
        persist();
        if (cur != null && screen != HOME) saveThumb(cur);
    }

    @Override
    public void onBackPressed() {
        if (screen == GALLERY) showEditor();
        else if (screen == EDITOR) leaveEditor();
        else super.onBackPressed();
    }

    private void persist() { store.saveAll(walls); }

    private boolean defaultInch() {
        String c = Locale.getDefault().getCountry();
        return store.getBool("inch", "US".equals(c) || "LR".equals(c) || "MM".equals(c));
    }

    // ================================================================== UI helpers
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private int px(float v) { return Math.round(v * dp); }

    private TextView tv(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private GradientDrawable round(int color, float r, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(r * dp);
        if (stroke != 0) g.setStroke(px(1), stroke);
        return g;
    }

    private Button btn(String s, int style, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setMinHeight(px(44));
        b.setMinimumHeight(px(44));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(px(16), 0, px(16), 0);
        b.setStateListAnimator(null);
        if (style == 0) { b.setTextColor(0xFFFFFFFF); b.setBackground(round(INK, 22, 0)); }
        else if (style == 1) { b.setTextColor(INK); b.setBackground(round(CARD, 22, LINE)); }
        else if (style == 2) { b.setTextColor(INK); b.setBackground(round(0x00000000, 22, 0)); }
        else { b.setTextColor(0xFFFFFFFF); b.setBackground(round(ACCENT, 22, 0)); }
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

    private LinearLayout.LayoutParams lp(int w, int h, float weight) { return new LinearLayout.LayoutParams(w, h, weight); }

    private LinearLayout.LayoutParams lpm(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(px(l), px(t), px(r), px(b));
        return p;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private String len(double mm, boolean inch) {
        if (inch) {
            double in = Math.round(mm / 25.4 * 4) / 4.0;
            return (in == Math.rint(in) ? String.valueOf((long) in) : String.valueOf(in));
        }
        double cm = Math.round(mm) / 10.0;
        return cm == Math.rint(cm) ? String.valueOf((long) cm) : String.format(Locale.US, "%.1f", cm);
    }

    private String unit(boolean inch) { return inch ? "in" : "cm"; }

    private double parseLen(String s, boolean inch) {
        try {
            double v = Double.parseDouble(s.trim().replace(',', '.'));
            return inch ? v * 25.4 : v * 10;
        } catch (Exception e) {
            return Double.NaN;
        }
    }

    private interface StrCb { void on(String s); }

    private void askText(String title, String value, final StrCb cb) {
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

    // ================================================================== HOME
    private void showHome() {
        screen = HOME;
        cur = null;
        gallery = null;
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        LinearLayout list = col();
        list.setPadding(px(16), px(22), px(16), px(24));
        sv.addView(list);

        list.addView(tv("Photo Wall", 32, INK, true));
        TextView sub = tv("Put your own photos in frames on a wall and see how it looks before you hang anything.", 15, SOFT, false);
        sub.setPadding(0, px(2), 0, px(16));
        list.addView(sub);
        list.addView(btn("+ New wall", 0, new View.OnClickListener() {
            @Override
            public void onClick(View v) { newWall(); }
        }), lp(MATCH, px(52), 0));

        if (walls.isEmpty()) {
            LinearLayout empty = col();
            empty.setBackground(round(CARD, 16, LINE));
            empty.setPadding(px(18), px(18), px(18), px(18));
            empty.addView(tv("Your walls will appear here", 17, INK, true));
            TextView t = tv("Pick a starting layout, double-tap a frame to fill it with a photo from your phone, "
                    + "then try different frames, mats, wall colours and arrangements. Or photograph your real wall and use it as the background.", 14, SOFT, false);
            t.setPadding(0, px(6), 0, 0);
            empty.addView(t);
            list.addView(empty, lpm(MATCH, WRAP, 0, 18, 0, 0));
        } else {
            TextView h = tv("YOUR WALLS", 12, SOFT, true);
            h.setPadding(px(2), px(22), 0, px(8));
            list.addView(h);
        }
        int thumbW = getResources().getDisplayMetrics().widthPixels - px(32);
        for (final Wall w : walls) {
            LinearLayout card = col();
            card.setBackground(round(CARD, 16, LINE));
            card.setPadding(px(8), px(8), px(8), px(10));
            ImageView iv = new ImageView(this);
            Bitmap thumb = Photos.loadThumb(this, w);
            if (thumb == null) {
                thumb = Painter.render(this, w, 720, 450);
                Photos.saveThumb(this, w, thumb);
            }
            iv.setImageBitmap(thumb);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(iv, lp(MATCH, Math.round((thumbW - px(16)) * 450f / 720f), 0));
            LinearLayout r = row();
            r.setPadding(px(6), px(8), px(4), 0);
            LinearLayout txt = col();
            txt.addView(tv(w.name, 17, INK, true));
            int filled = 0;
            for (Item it : w.items) if (!it.photo.isEmpty()) filled++;
            txt.addView(tv(w.items.size() + (w.items.size() == 1 ? " frame" : " frames") + " · " + filled + " with photos", 13, SOFT, false));
            r.addView(txt, lp(0, WRAP, 1));
            card.addView(r);
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { openWall(w); }
            });
            card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) { wallMenu(w); return true; }
            });
            list.addView(card, lpm(MATCH, WRAP, 0, 0, 0, 12));
        }
        if (!walls.isEmpty()) {
            TextView tip = tv("Long-press a wall to rename, copy or delete it.", 12, SOFT, false);
            tip.setPadding(px(2), 0, 0, 0);
            list.addView(tip);
        }
        setContentView(sv);
    }

    private void newWall() {
        final String[] names = {"Blank wall (one frame)", "Row of three over a sofa", "Grid of four", "Salon mix (7 frames)", "One statement piece", "Up the stairs"};
        new AlertDialog.Builder(this).setTitle("Start with")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        Wall w = Arrange.template(which, defaultInch());
                        walls.add(0, w);
                        persist();
                        openWall(w);
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    private void wallMenu(final Wall w) {
        new AlertDialog.Builder(this).setTitle(w.name)
                .setItems(new String[]{"Rename", "Duplicate", "Delete"}, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            askText("Rename wall", w.name, new StrCb() {
                                @Override
                                public void on(String s) { w.name = s; persist(); showHome(); }
                            });
                        } else if (which == 1) {
                            Wall c = Store.duplicate(w);
                            walls.add(0, c);
                            persist();
                            showHome();
                        } else {
                            new AlertDialog.Builder(MainActivity.this).setTitle("Delete \"" + w.name + "\"?")
                                    .setMessage("The photos stay on your phone; only this wall is removed.")
                                    .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface dd, int i) {
                                            walls.remove(w);
                                            persist();
                                            Photos.cleanUp(MainActivity.this, walls);
                                            showHome();
                                        }
                                    }).setNegativeButton("Cancel", null).show();
                        }
                    }
                }).show();
    }

    private void openWall(Wall w) {
        cur = w;
        history.clear();
        histIdx = -1;
        snapshot();
        showEditor();
    }

    private void leaveEditor() {
        if (cur != null) {
            cur.updated = System.currentTimeMillis();
            persist();
            saveThumb(cur);
            Collections.sort(walls, new Comparator<Wall>() {
                @Override
                public int compare(Wall x, Wall y) { return Long.compare(y.updated, x.updated); }
            });
        }
        showHome();
    }

    private void saveThumb(Wall w) {
        try {
            Photos.saveThumb(this, w, Painter.render(this, w, 720, 450));
        } catch (Throwable ignored) {
        }
    }

    // ================================================================== undo
    private void snapshot() {
        try {
            String s = Store.toJson(cur).toString();
            if (histIdx >= 0 && history.get(histIdx).equals(s)) return;
            while (history.size() > histIdx + 1) history.remove(history.size() - 1);
            history.add(s);
            if (history.size() > 40) history.remove(0);
            histIdx = history.size() - 1;
        } catch (Exception ignored) {
        }
    }

    private void undo() {
        if (histIdx <= 0) { toast("Nothing to undo"); return; }
        histIdx--;
        try {
            Wall w = Store.fromJson(new org.json.JSONObject(history.get(histIdx)));
            int i = walls.indexOf(cur);
            if (i >= 0) walls.set(i, w);
            cur = w;
            gallery.setWall(cur);
            changedNoSnapshot();
        } catch (Exception ignored) {
        }
    }

    /** Call after any change. */
    private void changed() {
        snapshot();
        changedNoSnapshot();
    }

    private void changedNoSnapshot() {
        cur.updated = System.currentTimeMillis();
        persist();
        if (gallery != null) gallery.invalidate();
        refreshTools();
    }

    // ================================================================== EDITOR
    private void showEditor() {
        screen = EDITOR;
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        LinearLayout root = col();
        root.setBackgroundColor(BG);

        LinearLayout bar = row();
        bar.setBackgroundColor(0xFFE8E3D9);
        bar.setPadding(px(4), px(4), px(6), px(4));
        Button back = btn("‹", 2, new View.OnClickListener() {
            @Override
            public void onClick(View v) { leaveEditor(); }
        });
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        back.setContentDescription("Back");
        bar.addView(back, lp(px(52), px(48), 0));
        TextView title = tv(cur.name, 18, INK, true);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askText("Rename wall", cur.name, new StrCb() {
                    @Override
                    public void on(String s) { cur.name = s; persist(); showEditor(); }
                });
            }
        });
        bar.addView(title, lp(0, WRAP, 1));
        bar.addView(btn("Share", 2, new View.OnClickListener() {
            @Override
            public void onClick(View v) { shareMenu(); }
        }));
        bar.addView(btn("View ▶", 3, new View.OnClickListener() {
            @Override
            public void onClick(View v) { showGallery(); }
        }), lp(WRAP, px(40), 0));
        root.addView(bar);

        int keepSel = gallery != null ? gallery.getSelected() : -1;
        gallery = new GalleryView(this);
        gallery.setWall(cur);
        if (keepSel < cur.items.size()) gallery.setSelected(keepSel);
        gallery.setListener(new GalleryView.Listener() {
            @Override
            public void onSelect(int index) {
                if (index < 0) gallery.setAdjust(false);
                refreshTools();
            }

            @Override
            public void onChanged() { changed(); }

            @Override
            public void onDoubleTap(int index) {
                gallery.setSelected(index);
                pickPhoto();
            }

            @Override
            public void onFocus(int index) { refreshTools(); }
        });
        root.addView(gallery, lp(MATCH, 0, 1));

        info = tv("", 13, SOFT, false);
        info.setPadding(px(14), px(8), px(14), px(2));
        info.setSingleLine(true);
        info.setEllipsize(android.text.TextUtils.TruncateAt.END);
        root.addView(info);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        tools = row();
        tools.setPadding(px(10), px(6), px(10), px(12));
        hs.addView(tools);
        root.addView(hs);

        setContentView(root);
        refreshTools();
    }

    private Item sel() {
        int i = gallery == null ? -1 : gallery.getSelected();
        return i >= 0 && i < cur.items.size() ? cur.items.get(i) : null;
    }

    private void tool(String label, boolean on, View.OnClickListener l) {
        Button b = btn(label, on ? 3 : 1, l);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tools.addView(b, lpm(WRAP, px(44), 0, 0, 8, 0));
    }

    private void refreshTools() {
        if (tools == null || gallery == null || screen != EDITOR) return;
        tools.removeAllViews();
        final Item it = sel();
        boolean in = cur.inch;
        if (it == null) {
            int filled = 0;
            for (Item x : cur.items) if (!x.photo.isEmpty()) filled++;
            info.setText(cur.items.size() + " frames · " + filled + " with photos · tap a frame to select it, double-tap to add a photo");
            tool("+ Frame", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) { addFrame(); }
            });
            tool("+ Photos", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) { pickMany(); }
            });
            tool("Wall", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) { wallDialog(); }
            });
            tool("Arrange", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) { arrangeDialog(); }
            });
            tool(cur.lights ? "Lights on" : "Lights off", cur.lights, new View.OnClickListener() {
                @Override
                public void onClick(View v) { cur.lights = !cur.lights; changed(); }
            });
            if (gallery.isZoomed()) tool("Fit", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    gallery.resetZoom();
                    tools.postDelayed(new Runnable() {
                        @Override
                        public void run() { refreshTools(); }
                    }, 450);
                }
            });
        } else {
            String mat = it.style == Painter.CANVAS ? "" : (it.mat > 0 ? " · " + len(it.mat, in) + " " + unit(in) + " mat" : " · no mat");
            info.setText(len(it.w, in) + " × " + len(it.h, in) + " " + unit(in) + " · " + Painter.STYLE_NAMES[Math.max(0, Math.min(Painter.STYLE_NAMES.length - 1, it.style))]
                    + mat + (it.filter > 0 ? " · " + Painter.FILTER_NAMES[it.filter] : "") + " · pinch to resize");
            tool(it.photo.isEmpty() ? "Add photo" : "Photo", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) { pickPhoto(); }
            });
            if (!it.photo.isEmpty()) {
                tool("Adjust", gallery.isAdjust(), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { gallery.setAdjust(!gallery.isAdjust()); refreshTools(); }
                });
            }
            tool("Size", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) { sizeDialog(it); }
            });
            tool("Frame", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) { styleDialog(it); }
            });
            if (it.style != Painter.CANVAS) tool("Mat", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) { matDialog(it); }
            });
            if (!it.photo.isEmpty()) {
                tool("Filter", false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) { filterDialog(it); }
                });
                tool("Rotate", false, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        it.rot = (it.rot + 1) % 4;
                        it.px = 0; it.py = 0;
                        changed();
                    }
                });
            }
            tool("Copy", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Item c = it.copy();
                    c.x = it.x + it.w + Arrange.GAP;
                    if (c.right() > cur.wallW) { c.x = it.x; c.y = it.y - it.h - Arrange.GAP; }
                    cur.items.add(c);
                    gallery.setSelected(cur.items.size() - 1);
                    changed();
                }
            });
            tool("Front", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    int i = cur.items.indexOf(it);
                    cur.items.remove(i);
                    cur.items.add(it);
                    gallery.setSelected(cur.items.size() - 1);
                    changed();
                }
            });
            tool("Delete", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cur.items.remove(it);
                    gallery.setSelected(-1);
                    gallery.setAdjust(false);
                    changed();
                }
            });
        }
        tool("Undo", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) { undo(); }
        });
    }

    private void addFrame() {
        Item n;
        Item last = cur.items.isEmpty() ? null : cur.items.get(cur.items.size() - 1);
        if (last != null) {
            n = last.copy();
            n.photo = "";
            n.zoom = 1; n.px = 0; n.py = 0; n.rot = 0; n.filter = 0;
            n.x = last.x + last.w + Arrange.GAP;
            if (n.right() > cur.wallW) { n.x = cur.wallW / 2; n.y = last.y - last.h - Arrange.GAP; }
        } else {
            n = new Item(400, 500, 1, 50);
            n.x = cur.wallW / 2;
            n.y = 1450;
        }
        cur.items.add(n);
        gallery.setSelected(cur.items.size() - 1);
        changed();
    }

    // ------------------------------------------------------------------ photos
    private Intent imageIntent(boolean multiple) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        if (multiple) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        return i;
    }

    private void pickPhoto() {
        if (sel() == null) return;
        try {
            startActivityForResult(imageIntent(false), REQ_PHOTO);
        } catch (Exception e) {
            toast("No photo picker found on this phone.");
        }
    }

    private void pickMany() {
        try {
            startActivityForResult(imageIntent(true), REQ_FILL);
        } catch (Exception e) {
            toast("No photo picker found on this phone.");
        }
    }

    private void pickWallPhoto() {
        try {
            startActivityForResult(imageIntent(false), REQ_WALL);
        } catch (Exception e) {
            toast("No photo picker found on this phone.");
        }
    }

    @Override
    protected void onActivityResult(final int req, int result, final Intent data) {
        super.onActivityResult(req, result, data);
        if (result != RESULT_OK || data == null || cur == null) return;
        final List<Uri> uris = new ArrayList<>();
        ClipData clip = data.getClipData();
        if (clip != null) {
            for (int k = 0; k < clip.getItemCount(); k++) if (clip.getItemAt(k).getUri() != null) uris.add(clip.getItemAt(k).getUri());
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        if (uris.isEmpty()) return;
        final Wall target = cur;
        final int selIdx = gallery != null ? gallery.getSelected() : -1;
        toast(uris.size() > 1 ? "Adding " + uris.size() + " photos…" : "Adding photo…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<String> names = new ArrayList<>();
                String err = null;
                for (Uri u : uris) {
                    try {
                        names.add(Photos.importUri(MainActivity.this, u, req == REQ_WALL ? 2400 : 1600));
                    } catch (Throwable t) {
                        err = t.getMessage();
                    }
                }
                final String fe = err;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (names.isEmpty()) { toast("Couldn't add that photo" + (fe != null ? ": " + fe : "")); return; }
                        if (cur != target) return;
                        if (req == REQ_WALL) applyWallPhoto(names.get(0));
                        else if (req == REQ_PHOTO) applyPhoto(selIdx, names.get(0));
                        else fillPhotos(names);
                    }
                });
            }
        }).start();
    }

    private void putPhoto(Item it, String name) {
        boolean wasEmpty = it.photo.isEmpty();
        it.photo = name;
        it.zoom = 1; it.px = 0; it.py = 0; it.rot = 0;
        Bitmap b = Photos.get(this, name);
        if (b != null && wasEmpty) {
            // turn an empty frame to match the photo's shape
            boolean photoWide = b.getWidth() > b.getHeight() * 1.1;
            boolean photoTall = b.getHeight() > b.getWidth() * 1.1;
            if ((photoWide && it.h > it.w) || (photoTall && it.w > it.h)) {
                double t = it.w; it.w = it.h; it.h = t;
            }
        }
    }

    private void applyPhoto(int idx, String name) {
        if (idx < 0 || idx >= cur.items.size()) return;
        putPhoto(cur.items.get(idx), name);
        if (gallery != null) gallery.setSelected(idx);
        changed();
    }

    private void fillPhotos(List<String> names) {
        List<Item> empty = new ArrayList<>();
        for (Item it : cur.items) if (it.photo.isEmpty()) empty.add(it);
        Collections.sort(empty, new Comparator<Item>() {
            @Override
            public int compare(Item a, Item b) { return Double.compare(a.x, b.x); }
        });
        int k = 0;
        for (; k < names.size() && k < empty.size(); k++) putPhoto(empty.get(k), names.get(k));
        int added = 0;
        int[] styles = {1, 2, 0, 3, 6};
        for (; k < names.size(); k++, added++) {
            Item n = new Item(added % 3 == 0 ? 400 : 300, added % 3 == 0 ? 500 : 400, styles[added % styles.length], 40);
            putPhoto(n, names.get(k));
            cur.items.add(n);
        }
        if (added > 0) {
            Arrange.salon(cur, System.currentTimeMillis());
            toast("Added " + added + " new frames and arranged the wall.");
        }
        changed();
    }

    private void applyWallPhoto(String name) {
        cur.bgPhoto = name;
        cur.bg = Wall.BG_PHOTO;
        Bitmap b = Photos.get(this, name);
        if (b != null) cur.wallH = cur.wallW * b.getHeight() / (double) b.getWidth();
        changed();
        askPhotoWidth();
    }

    private void askPhotoWidth() {
        final boolean in = cur.inch;
        LinearLayout box = col();
        box.setPadding(px(20), px(8), px(20), 0);
        box.addView(tv("How wide is the part of the wall your photo shows? Measure something in the photo, like a sofa, "
                + "or the space between two corners. This makes frames appear at their real size.", 14, SOFT, false));
        LinearLayout r = row();
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setText(len(cur.wallW, in));
        e.setSelectAllOnFocus(true);
        r.addView(e, lp(0, WRAP, 1));
        r.addView(tv(" " + unit(in), 16, SOFT, false));
        box.addView(r);
        new AlertDialog.Builder(this).setTitle("Width of your photo").setView(box)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        double v = parseLen(e.getText().toString(), in);
                        if (Double.isNaN(v) || v < 300) { toast("That seems too small; keeping " + len(cur.wallW, in) + " " + unit(in)); return; }
                        setPhotoWidth(v);
                    }
                }).setNegativeButton("Skip", null).show();
    }

    private void setPhotoWidth(double v) {
        double k = v / cur.wallW;
        cur.wallW = v;
        Bitmap b = Photos.get(this, cur.bgPhoto);
        cur.wallH = b != null ? v * b.getHeight() / (double) b.getWidth() : cur.wallH * k;
        // keep frames in the same place in the picture
        for (Item it : cur.items) { it.x *= k; it.y *= k; }
        changed();
    }

    // ------------------------------------------------------------------ frame dialogs
    private void sizeDialog(final Item it) {
        final boolean in = cur.inch;
        final double[][] sizes = in
                ? new double[][]{{5, 7}, {8, 10}, {8.5, 11}, {11, 14}, {12, 16}, {16, 20}, {18, 24}, {24, 36}, {12, 12}, {20, 20}}
                : new double[][]{{13, 18}, {20, 25}, {21, 30}, {30, 40}, {40, 50}, {50, 70}, {60, 80}, {70, 100}, {30, 30}, {50, 50}};
        final boolean landscape = it.w > it.h;
        String[] labels = new String[sizes.length + 2];
        for (int k = 0; k < sizes.length; k++) {
            double a = sizes[k][0], b = sizes[k][1];
            String n = (landscape ? fmtNum(b) + " × " + fmtNum(a) : fmtNum(a) + " × " + fmtNum(b)) + " " + unit(in);
            if (!in && a == 21 && b == 30) n += "  (A4)";
            labels[k] = n;
        }
        labels[sizes.length] = landscape ? "Turn upright" : "Turn sideways";
        labels[sizes.length + 1] = "Custom size…";
        new AlertDialog.Builder(this).setTitle("Frame size (outside edge)")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (which < sizes.length) {
                            double mul = in ? 25.4 : 10;
                            double a = sizes[which][0] * mul, b = sizes[which][1] * mul;
                            if (landscape) { it.w = b; it.h = a; } else { it.w = a; it.h = b; }
                            changed();
                        } else if (which == sizes.length) {
                            double t = it.w; it.w = it.h; it.h = t;
                            changed();
                        } else {
                            customSize(it);
                        }
                    }
                }).show();
    }

    private String fmtNum(double v) { return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v); }

    private void customSize(final Item it) {
        final boolean in = cur.inch;
        LinearLayout box = row();
        box.setPadding(px(20), px(8), px(20), 0);
        final EditText ew = new EditText(this), eh = new EditText(this);
        ew.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        eh.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        ew.setText(len(it.w, in));
        eh.setText(len(it.h, in));
        ew.setHint("Width");
        eh.setHint("Height");
        box.addView(ew, lp(0, WRAP, 1));
        box.addView(tv("  ×  ", 16, SOFT, false));
        box.addView(eh, lp(0, WRAP, 1));
        box.addView(tv(" " + unit(in), 16, SOFT, false));
        new AlertDialog.Builder(this).setTitle("Custom size").setView(box)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        double a = parseLen(ew.getText().toString(), in), b = parseLen(eh.getText().toString(), in);
                        if (Double.isNaN(a) || Double.isNaN(b) || a < 50 || b < 50 || a > 5000 || b > 5000) { toast("Enter a width and height"); return; }
                        it.w = a;
                        it.h = b;
                        changed();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    /** A little preview of one frame style, using the frame's own photo. */
    private View styleTile(final Item it, final int style, final boolean on) {
        LinearLayout c = col();
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(px(6), px(6), px(6), px(6));
        c.setBackground(round(on ? 0xFFE3EDFD : 0x00000000, 12, on ? ACCENT : 0));
        View v = new View(this) {
            final Painter p = new Painter(MainActivity.this);

            @Override
            protected void onDraw(Canvas cv) {
                Item t = it.copy();
                t.style = style;
                double ratio = it.w / it.h;
                t.h = 500;
                t.w = 500 * ratio;
                if (t.w > 500) { t.w = 500; t.h = 500 / ratio; }
                t.mat = it.mat * 500 / Math.max(it.w, it.h);
                t.x = 0;
                t.y = 0;
                p.editing = false;
                p.s = (float) (getHeight() * 0.8 / 500);
                p.ox = getWidth() / 2f;
                p.oy = getHeight() / 2f;
                cv.drawColor(cur.bg == Wall.BG_PHOTO ? 0xFFD9D4C7 : cur.color);
                p.drawItem(cv, t, false);
            }
        };
        c.addView(v, lp(px(88), px(88), 0));
        TextView l = tv(Painter.STYLE_NAMES[style], 12, INK, on);
        l.setGravity(Gravity.CENTER);
        c.addView(l, lp(px(92), WRAP, 0));
        return c;
    }

    private void styleDialog(final Item it) {
        ScrollView sv = new ScrollView(this);
        LinearLayout grid = col();
        grid.setPadding(px(10), px(8), px(10), px(8));
        sv.addView(grid);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Frame").setView(sv)
                .setNegativeButton("Close", null).create();
        LinearLayout r = null;
        for (int k = 0; k < Painter.STYLE_NAMES.length; k++) {
            if (k % 3 == 0) {
                r = row();
                r.setGravity(Gravity.CENTER);
                grid.addView(r);
            }
            final int style = k;
            View tile = styleTile(it, k, k == it.style);
            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    it.style = style;
                    changed();
                    d.dismiss();
                }
            });
            r.addView(tile);
        }
        TextView all = tv("Use this frame on every picture", 14, ACCENT, true);
        all.setPadding(px(10), px(14), px(10), px(6));
        all.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                for (Item x : cur.items) x.style = it.style;
                changed();
                d.dismiss();
                toast("Every frame is now " + Painter.STYLE_NAMES[it.style]);
            }
        });
        grid.addView(all);
        d.show();
    }

    private void matDialog(final Item it) {
        final boolean in = cur.inch;
        final LinearLayout box = col();
        box.setPadding(px(20), px(8), px(20), px(4));
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Mat (the card border)").setView(box)
                .setPositiveButton("Done", null).create();
        final Runnable fill = new Runnable() {
            @Override
            public void run() {
                box.removeAllViews();
                final Runnable self = this;
                box.addView(tv("Width", 12, SOFT, true));
                LinearLayout widths = row();
                final double[] mm = {0, 30, 50, 80, 120};
                String[] names = in ? new String[]{"None", "1 in", "2 in", "3 in", "4¾ in"} : new String[]{"None", "3 cm", "5 cm", "8 cm", "12 cm"};
                for (int k = 0; k < mm.length; k++) {
                    final double v = mm[k];
                    boolean on = Math.abs(it.mat - v) < 1;
                    Button b = btn(names[k], on ? 0 : 1, new View.OnClickListener() {
                        @Override
                        public void onClick(View vv) { it.mat = v; changed(); self.run(); }
                    });
                    b.setPadding(px(8), 0, px(8), 0);
                    b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                    widths.addView(b, lpm(0, px(40), 0, 4, 4, 4));
                    ((LinearLayout.LayoutParams) b.getLayoutParams()).weight = 1;
                }
                box.addView(widths);
                TextView ct = tv("Colour", 12, SOFT, true);
                ct.setPadding(0, px(12), 0, px(4));
                box.addView(ct);
                LinearLayout cols = row();
                for (int k = 0; k < MAT_COLORS.length; k++) {
                    final int c = MAT_COLORS[k];
                    View v = new View(MainActivity.this);
                    GradientDrawable g = round(c, 18, 0);
                    g.setStroke(px(c == it.matColor ? 3 : 1), c == it.matColor ? ACCENT : 0x33000000);
                    v.setBackground(g);
                    v.setContentDescription(MAT_NAMES[k]);
                    v.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View vv) { it.matColor = c; if (it.mat < 1) it.mat = 50; changed(); self.run(); }
                    });
                    cols.addView(v, lpm(px(36), px(36), 0, 0, 8, 0));
                }
                box.addView(cols);
                TextView all = tv("Use this mat on every picture", 14, ACCENT, true);
                all.setPadding(0, px(16), 0, px(4));
                all.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        for (Item x : cur.items) { x.mat = it.mat; x.matColor = it.matColor; }
                        changed();
                        toast("Mat copied to every frame");
                    }
                });
                box.addView(all);
            }
        };
        fill.run();
        d.show();
    }

    private void filterDialog(final Item it) {
        new AlertDialog.Builder(this).setTitle("Photo look")
                .setSingleChoiceItems(Painter.FILTER_NAMES, it.filter, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) { it.filter = which; changed(); }
                })
                .setPositiveButton("Done", null)
                .setNeutralButton("All photos", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        for (Item x : cur.items) x.filter = it.filter;
                        changed();
                    }
                }).show();
    }

    // ------------------------------------------------------------------ wall dialog
    private void wallDialog() {
        final LinearLayout box = col();
        box.setPadding(px(20), px(6), px(20), px(4));
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Wall").setView(sv).setPositiveButton("Done", null).create();
        final Runnable fill = new Runnable() {
            @Override
            public void run() {
                box.removeAllViews();
                final Runnable self = this;
                final boolean in = cur.inch;
                head(box, "Background");
                box.addView(chips(Wall.BG_NAMES, cur.bg, new IntCb() {
                    @Override
                    public void on(int v) {
                        if (v == Wall.BG_PHOTO) {
                            d.dismiss();
                            if (cur.bgPhoto.isEmpty()) pickWallPhoto();
                            else {
                                cur.bg = v;
                                changed();
                                new AlertDialog.Builder(MainActivity.this).setTitle("Your wall photo")
                                        .setItems(new String[]{"Keep this photo", "Choose a different photo", "Set its real width"}, new DialogInterface.OnClickListener() {
                                            @Override
                                            public void onClick(DialogInterface dd, int w) {
                                                if (w == 1) pickWallPhoto();
                                                else if (w == 2) askPhotoWidth();
                                            }
                                        }).show();
                            }
                            return;
                        }
                        if (cur.bg == Wall.BG_PHOTO) { cur.wallW = 3200; cur.wallH = 2600; Arrange.place(cur); }
                        cur.bg = v;
                        if (v == Wall.BG_BRICK && cur.color == 0xFFD9D4C7) cur.color = 0xFFB5523B;
                        if (v == Wall.BG_WOOD && cur.color == 0xFFD9D4C7) cur.color = 0xFF8A5E3C;
                        changed();
                        self.run();
                    }
                }));
                if (cur.bg != Wall.BG_PHOTO) {
                    head(box, cur.bg == Wall.BG_BRICK ? "Brick colour" : cur.bg == Wall.BG_WOOD ? "Wood colour" : "Colour");
                    LinearLayout r1 = row(), r2 = row();
                    for (int k = 0; k < WALL_COLORS.length; k++) {
                        final int c = WALL_COLORS[k];
                        View v = new View(MainActivity.this);
                        GradientDrawable g = round(c, 16, 0);
                        g.setStroke(px(c == cur.color ? 3 : 1), c == cur.color ? ACCENT : 0x33000000);
                        v.setBackground(g);
                        v.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View vv) { cur.color = c; changed(); self.run(); }
                        });
                        (k < 8 ? r1 : r2).addView(v, lpm(0, px(32), 0, 0, 6, 6));
                        ((LinearLayout.LayoutParams) v.getLayoutParams()).weight = 1;
                    }
                    box.addView(r1);
                    box.addView(r2);
                    if (cur.bg == Wall.BG_PATTERN) {
                        head(box, "Pattern");
                        box.addView(chips(Wall.PATTERN_NAMES, cur.pattern, new IntCb() {
                            @Override
                            public void on(int v) { cur.pattern = v; changed(); self.run(); }
                        }));
                    }
                    head(box, "Floor");
                    box.addView(chips(Wall.FLOOR_NAMES, cur.floor, new IntCb() {
                        @Override
                        public void on(int v) { cur.floor = v; changed(); self.run(); }
                    }));
                    head(box, "Furniture");
                    box.addView(chips(Wall.FURN_NAMES, cur.furniture, new IntCb() {
                        @Override
                        public void on(int v) { cur.furniture = v; changed(); self.run(); }
                    }));
                    head(box, "Wall size");
                    LinearLayout sz = row();
                    sz.addView(btn(len(cur.wallW, in) + " " + unit(in) + " wide", 1, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) { wallSize(true, self); }
                    }), lp(0, px(44), 1));
                    sz.addView(new View(MainActivity.this), lp(px(8), 1, 0));
                    sz.addView(btn(len(cur.wallH, in) + " " + unit(in) + " high", 1, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) { wallSize(false, self); }
                    }), lp(0, px(44), 1));
                    box.addView(sz);
                } else {
                    TextView t = tv("Frames are drawn at real size on your photo. If they look too big or small, set the photo's real width.", 13, SOFT, false);
                    t.setPadding(0, px(8), 0, px(4));
                    box.addView(t);
                    box.addView(btn("Photo shows " + len(cur.wallW, in) + " " + unit(in) + " across", 1, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) { d.dismiss(); askPhotoWidth(); }
                    }), lpm(MATCH, px(44), 0, 4, 0, 4));
                    box.addView(btn("Choose a different photo", 1, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) { d.dismiss(); pickWallPhoto(); }
                    }), lpm(MATCH, px(44), 0, 4, 0, 4));
                }
                head(box, "Units");
                box.addView(chips(new String[]{"Centimetres", "Inches"}, in ? 1 : 0, new IntCb() {
                    @Override
                    public void on(int v) { cur.inch = v == 1; store.putBool("inch", cur.inch); changed(); self.run(); }
                }));
            }
        };
        fill.run();
        d.show();
    }

    private void wallSize(final boolean width, final Runnable after) {
        final boolean in = cur.inch;
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setText(len(width ? cur.wallW : cur.wallH, in));
        e.setSelectAllOnFocus(true);
        FrameLayout f = new FrameLayout(this);
        f.setPadding(px(20), px(8), px(20), 0);
        f.addView(e);
        new AlertDialog.Builder(this).setTitle((width ? "Wall width" : "Wall height") + " (" + unit(in) + ")").setView(f)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        double v = parseLen(e.getText().toString(), in);
                        if (Double.isNaN(v) || v < 1000 || v > 20000) { toast("Enter a size between 1 and 20 m"); return; }
                        if (width) {
                            double dx = v / 2 - cur.wallW / 2;
                            cur.wallW = v;
                            for (Item it : cur.items) it.x += dx;
                        } else {
                            cur.wallH = v;
                        }
                        changed();
                        after.run();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    private interface IntCb { void on(int v); }

    private void head(LinearLayout box, String s) {
        TextView t = tv(s, 12, SOFT, true);
        t.setPadding(0, px(14), 0, px(6));
        box.addView(t);
    }

    /** Wrapping chip group (rows of up to three). */
    private View chips(String[] names, int selected, final IntCb cb) {
        LinearLayout c = col();
        LinearLayout r = null;
        int perRow = names.length <= 4 ? names.length : 3;
        for (int k = 0; k < names.length; k++) {
            if (k % perRow == 0) { r = row(); c.addView(r); }
            final int idx = k;
            Button b = btn(names[k], k == selected ? 0 : 1, new View.OnClickListener() {
                @Override
                public void onClick(View v) { cb.on(idx); }
            });
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            b.setPadding(px(6), 0, px(6), 0);
            r.addView(b, lpm(0, px(40), 0, 0, 6, 6));
            ((LinearLayout.LayoutParams) b.getLayoutParams()).weight = 1;
        }
        // pad the last row so buttons keep the same width
        int rem = names.length % perRow;
        if (rem != 0 && r != null) for (int k = rem; k < perRow; k++) r.addView(new View(this), lpm(0, px(40), 0, 0, 6, 6));
        if (r != null) for (int k = 0; k < r.getChildCount(); k++) ((LinearLayout.LayoutParams) r.getChildAt(k).getLayoutParams()).weight = 1;
        return c;
    }

    // ------------------------------------------------------------------ arrange
    private void arrangeDialog() {
        if (cur.items.isEmpty()) { toast("Add a frame first"); return; }
        new AlertDialog.Builder(this).setTitle("Arrange")
                .setItems(new String[]{"Salon (shuffle — tap again for another)", "Neat row", "Grid", "Up the stairs", "Centre the group"},
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int which) {
                                switch (which) {
                                    case 0: Arrange.salon(cur, System.nanoTime()); break;
                                    case 1: Arrange.row(cur); break;
                                    case 2: Arrange.grid(cur); break;
                                    case 3: Arrange.stairs(cur); break;
                                    default: Arrange.place(cur); break;
                                }
                                changed();
                            }
                        }).show();
    }

    // ------------------------------------------------------------------ share
    private void shareMenu() {
        new AlertDialog.Builder(this).setTitle("Share")
                .setItems(new String[]{"Share a picture of this wall", "Save picture to Pictures"}, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) { exportImage(which == 0); }
                }).show();
    }

    private void exportImage(boolean share) {
        if (Build.VERSION.SDK_INT < 29) {
            toast("Saving pictures needs Android 10 or newer.");
            return;
        }
        try {
            Bitmap bmp = Painter.render(this, cur, 2400, 1600);
            Uri uri = saveBitmap(bmp);
            if (share) {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("image/png");
                i.putExtra(Intent.EXTRA_STREAM, uri);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(i, "Share wall"));
            } else {
                toast("Saved to Pictures/Photo Wall");
            }
        } catch (Throwable t) {
            toast("Couldn't save the picture.");
        }
    }

    private Uri saveBitmap(Bitmap bmp) throws Exception {
        ContentResolver cr = getContentResolver();
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.MediaColumns.DISPLAY_NAME, "photowall_" + System.currentTimeMillis() + ".png");
        cv.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
        if (Build.VERSION.SDK_INT >= 29) {
            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Photo Wall");
            cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
        }
        Uri uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
        if (uri == null) throw new Exception("no entry");
        OutputStream os = cr.openOutputStream(uri);
        if (os == null) throw new Exception("no stream");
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

    // ================================================================== GALLERY MODE
    private void showGallery() {
        screen = GALLERY;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF111111);
        final GalleryView gv = new GalleryView(this);
        gv.setWall(cur);
        gv.setViewMode(true);
        root.addView(gv, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout bar = row();
        bar.setPadding(px(8), px(8), px(8), px(8));
        Button back = btn("✕", 2, new View.OnClickListener() {
            @Override
            public void onClick(View v) { showEditor(); }
        });
        back.setTextColor(0xFFFFFFFF);
        back.setBackground(round(0x66000000, 22, 0));
        back.setContentDescription("Close");
        bar.addView(back, lp(px(44), px(44), 0));
        bar.addView(new View(this), lp(0, 1, 1));
        final Button lights = btn(cur.lights ? "Lights on" : "Lights off", 2, null);
        lights.setTextColor(0xFFFFFFFF);
        lights.setBackground(round(0x66000000, 22, 0));
        lights.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cur.lights = !cur.lights;
                persist();
                lights.setText(cur.lights ? "Lights on" : "Lights off");
                gv.invalidate();
            }
        });
        bar.addView(lights, lp(WRAP, px(44), 0));
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP);
        root.addView(bar, tl);

        final TextView hint = tv("Tap a picture to step closer · swipe to walk along the wall", 13, 0xDDFFFFFF, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(px(16), px(10), px(16), px(18));
        root.addView(hint, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM));
        gv.setListener(new GalleryView.Listener() {
            @Override public void onSelect(int index) {}
            @Override public void onChanged() {}
            @Override public void onDoubleTap(int index) {}

            @Override
            public void onFocus(int index) {
                if (index < 0) hint.setText("Tap a picture to step closer · swipe to walk along the wall");
                else {
                    Item it = cur.items.get(index);
                    boolean in = cur.inch;
                    hint.setText(len(it.w, in) + " × " + len(it.h, in) + " " + unit(in) + " · " + Painter.STYLE_NAMES[it.style]
                            + " · swipe for the next one, tap to step back");
                }
            }
        });
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        setContentView(root);
    }
}
