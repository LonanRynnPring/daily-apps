package com.dailyapps.mandalapad;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.SweepGradient;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.OutputStream;
import java.text.DateFormat;
import java.util.Date;

public class MainActivity extends Activity {
    private static final int PANEL = 0xFF161422;
    private static final int ACCENT = 0xFF7B6CFF;
    private static final int GREY = 0xFF2C2940;

    private static final int[][] PALETTES = {
            {0xFFFF2D95, 0xFFFF9F1C, 0xFFFFE74C, 0xFF2EF2A0, 0xFF25D0FF, 0xFF7B6CFF, 0xFFC86BFF, 0xFFFFFFFF},
            {0xFFF6A6B2, 0xFFF9C784, 0xFFFBEFA0, 0xFFB7E4C7, 0xFFA9DEF9, 0xFFC3B1E1, 0xFFFFD6E8, 0xFFF5F5F5},
            {0xFF8C3B2A, 0xFFC8782A, 0xFFE3B04B, 0xFF7A8450, 0xFF3F6B5B, 0xFF2E4A62, 0xFF5C3A55, 0xFFEFE6D2},
            {0xFFFFFFFF, 0xFFD9D9D9, 0xFF9E9E9E, 0xFFE8C170, 0xFFB8860B, 0xFF5E5E5E, 0xFF222222, 0xFF000000}
    };
    private static final String[] PALETTE_NAMES = {"Neon", "Pastel", "Earth", "Mono & gold"};
    private static final int[] BGS = {0xFF0B0B14, 0xFF1B1030, 0xFF0D2B3E, 0xFFF4EFE3, 0xFF050505, 0xFF2A0E14};

    private MandalaView mv;
    private LinearLayout mainRoot;
    private LinearLayout swatchRow;
    private TextView segLabel, widthLabel, hint;
    private SeekBar segBar, widthBar;
    private Button mirrorBtn, glowBtn, dotsBtn, guidesBtn, paletteBtn;
    private int paletteIdx = 0;
    private int bgIdx = 0;
    private int selSwatch = 0; // 0..7 colours, 8 rainbow
    private boolean inGallery = false;
    private Swatch[] swatches = new Swatch[9];

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private static class Swatch extends View {
        int color;
        boolean rainbow;
        boolean selected;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Swatch(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth();
            float h = getHeight();
            float r = Math.min(w, h) / 2f - 6f;
            p.setStyle(Paint.Style.FILL);
            if (rainbow) {
                p.setShader(new SweepGradient(w / 2f, h / 2f,
                        new int[]{0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000}, null));
            } else {
                p.setShader(null);
                p.setColor(color);
            }
            cv.drawCircle(w / 2f, h / 2f, r, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(selected ? 5f : 2f);
            p.setColor(selected ? 0xFFFFFFFF : 0x66FFFFFF);
            cv.drawCircle(w / 2f, h / 2f, r + (selected ? 3f : 0f), p);
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mv = new MandalaView(this);
        File cur = Store.current(this);
        if (cur.exists()) mv.doc = Store.read(cur);
        mv.listener = new MandalaView.Listener() {
            @Override
            public void onChanged() {
                updateHint();
            }
        };
        buildMain();
        syncFromDoc();
        showMain();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Store.write(Store.current(this), mv.doc);
    }

    @Override
    public void onBackPressed() {
        if (inGallery) {
            showMain();
        } else {
            super.onBackPressed();
        }
    }

    private Button btn(String text, int bg) {
        Button bt = new Button(this);
        bt.setText(text);
        bt.setAllCaps(false);
        bt.setTextColor(Color.WHITE);
        bt.setTextSize(14);
        bt.setMinHeight(dp(44));
        bt.setMinimumHeight(dp(44));
        bt.setMinWidth(dp(48));
        bt.setMinimumWidth(dp(48));
        bt.setPadding(dp(12), 0, dp(12), 0);
        paint(bt, bg);
        return bt;
    }

    private void paint(View v, int bg) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(dp(12));
        v.setBackground(g);
    }

    private void toggle(Button bt, boolean on) {
        paint(bt, on ? ACCENT : GREY);
    }

    private LinearLayout.LayoutParams lp(int w, int h, float weight, int margin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.setMargins(margin, margin, margin, margin);
        return p;
    }

    private TextView label(String t) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setTextColor(0xFFC9C5E0);
        tv.setTextSize(14);
        return tv;
    }

    private void buildMain() {
        mainRoot = new LinearLayout(this);
        mainRoot.setOrientation(LinearLayout.VERTICAL);
        mainRoot.setBackgroundColor(0xFF0E0C18);

        // top bar
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(10), dp(8), dp(10), dp(4));
        TextView title = new TextView(this);
        title.setText("Mandala Pad");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button undo = btn("\u21B6", GREY);
        undo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                mv.undo();
            }
        });
        Button redo = btn("\u21B7", GREY);
        redo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                mv.redoStroke();
            }
        });
        Button replay = btn("\u25B6 Replay", GREY);
        replay.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                mv.replay();
            }
        });
        top.addView(undo, lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(2)));
        top.addView(redo, lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(2)));
        top.addView(replay, lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(2)));
        mainRoot.addView(top);

        mainRoot.addView(mv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        hint = label("");
        hint.setGravity(Gravity.CENTER);
        hint.setTextSize(12);
        hint.setPadding(0, dp(4), 0, dp(2));
        mainRoot.addView(hint);

        ScrollView sv = new ScrollView(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(6), dp(12), dp(16));
        sv.addView(panel);
        mainRoot.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // symmetry
        segLabel = label("Segments: 8");
        panel.addView(segLabel);
        LinearLayout segRow = new LinearLayout(this);
        segRow.setGravity(Gravity.CENTER_VERTICAL);
        segBar = new SeekBar(this);
        segBar.setMax(22);
        segBar.setProgress(6);
        segBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int p, boolean user) {
                segLabel.setText("Segments: " + (p + 2));
                if (user) {
                    mv.doc.segments = p + 2;
                    mv.rebuild();
                }
            }

            public void onStartTrackingTouch(SeekBar sb) {
            }

            public void onStopTrackingTouch(SeekBar sb) {
            }
        });
        segRow.addView(segBar, new LinearLayout.LayoutParams(0, dp(44), 1f));
        mirrorBtn = btn("Mirror", ACCENT);
        mirrorBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                mv.doc.mirror = !mv.doc.mirror;
                toggle(mirrorBtn, mv.doc.mirror);
                mv.rebuild();
            }
        });
        segRow.addView(mirrorBtn);
        panel.addView(segRow);

        // colours
        panel.addView(label("Colour"));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        swatchRow = new LinearLayout(this);
        swatchRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 9; i++) {
            final int idx = i;
            Swatch s = new Swatch(this);
            s.rainbow = i == 8;
            s.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    selectSwatch(idx);
                }
            });
            swatches[i] = s;
            swatchRow.addView(s, new LinearLayout.LayoutParams(dp(48), dp(48)));
        }
        hs.addView(swatchRow);
        panel.addView(hs);
        applyPalette();
        selectSwatch(0);

        LinearLayout row2 = new LinearLayout(this);
        paletteBtn = btn("Palette: Neon", GREY);
        paletteBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                paletteIdx = (paletteIdx + 1) % PALETTES.length;
                applyPalette();
                selectSwatch(selSwatch == 8 ? 8 : selSwatch);
            }
        });
        Button bgBtn = btn("Background", GREY);
        bgBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                bgIdx = (bgIdx + 1) % BGS.length;
                mv.doc.bg = BGS[bgIdx];
                mv.rebuild();
            }
        });
        row2.addView(paletteBtn, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f, dp(2)));
        row2.addView(bgBtn, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f, dp(2)));
        panel.addView(row2);

        // brush
        widthLabel = label("Brush size");
        widthLabel.setPadding(0, dp(8), 0, 0);
        panel.addView(widthLabel);
        widthBar = new SeekBar(this);
        widthBar.setMax(100);
        widthBar.setProgress(22);
        widthBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int p, boolean user) {
                mv.width = 0.003f + p / 100f * 0.04f;
            }

            public void onStartTrackingTouch(SeekBar sb) {
            }

            public void onStopTrackingTouch(SeekBar sb) {
            }
        });
        mv.width = 0.003f + 22 / 100f * 0.04f;
        panel.addView(widthBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));

        LinearLayout row3 = new LinearLayout(this);
        glowBtn = btn("Glow", ACCENT);
        glowBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                mv.glow = !mv.glow;
                toggle(glowBtn, mv.glow);
            }
        });
        dotsBtn = btn("Dots", GREY);
        dotsBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                mv.type = mv.type == 0 ? 1 : 0;
                toggle(dotsBtn, mv.type == 1);
            }
        });
        guidesBtn = btn("Guides", ACCENT);
        guidesBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                mv.guides = !mv.guides;
                toggle(guidesBtn, mv.guides);
                mv.invalidate();
            }
        });
        row3.addView(glowBtn, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f, dp(2)));
        row3.addView(dotsBtn, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f, dp(2)));
        row3.addView(guidesBtn, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f, dp(2)));
        panel.addView(row3);

        // actions
        LinearLayout row4 = new LinearLayout(this);
        row4.setPadding(0, dp(8), 0, 0);
        Button save = btn("Save", 0xFF2E8B57);
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (mv.doc.strokes.isEmpty()) {
                    Toast.makeText(MainActivity.this, "Draw something first", Toast.LENGTH_SHORT).show();
                    return;
                }
                Store.saveNew(MainActivity.this, mv.doc);
                Toast.makeText(MainActivity.this, "Saved to gallery", Toast.LENGTH_SHORT).show();
            }
        });
        Button gal = btn("Gallery", GREY);
        gal.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showGallery();
            }
        });
        Button exp = btn("Export PNG", GREY);
        exp.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                exportPng();
            }
        });
        row4.addView(save, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f, dp(2)));
        row4.addView(gal, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f, dp(2)));
        row4.addView(exp, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f, dp(2)));
        panel.addView(row4);

        Button clear = btn("Clear canvas", 0xFF8B2E3C);
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setMessage("Clear the canvas? (Save first if you want to keep it.)")
                        .setPositiveButton("Clear", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                mv.clearAll();
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        });
        panel.addView(clear, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(2)));

        TextView tip = label("Tip: change Segments or Mirror after drawing \u2013 the whole design re-forms. Dots mode stamps beads; the rainbow swatch shifts hue along each stroke.");
        tip.setTextSize(12);
        tip.setPadding(0, dp(10), 0, 0);
        panel.addView(tip);
    }

    private void applyPalette() {
        for (int i = 0; i < 8; i++) {
            swatches[i].color = PALETTES[paletteIdx][i];
            swatches[i].invalidate();
        }
        if (paletteBtn != null) paletteBtn.setText("Palette: " + PALETTE_NAMES[paletteIdx]);
    }

    private void selectSwatch(int idx) {
        selSwatch = idx;
        for (int i = 0; i < 9; i++) {
            swatches[i].selected = i == idx;
            swatches[i].invalidate();
        }
        if (idx == 8) {
            mv.rainbow = true;
        } else {
            mv.rainbow = false;
            mv.color = swatches[idx].color;
        }
    }

    private void syncFromDoc() {
        segBar.setProgress(mv.doc.segments - 2);
        segLabel.setText("Segments: " + mv.doc.segments);
        toggle(mirrorBtn, mv.doc.mirror);
        toggle(glowBtn, mv.glow);
        toggle(dotsBtn, mv.type == 1);
        toggle(guidesBtn, mv.guides);
        for (int i = 0; i < BGS.length; i++) if (BGS[i] == mv.doc.bg) bgIdx = i;
        updateHint();
    }

    private void updateHint() {
        int n = mv.doc.strokes.size();
        hint.setText(n == 0
                ? "Draw anywhere in the circle \u2013 your stroke repeats around the centre"
                : n + (n == 1 ? " stroke" : " strokes") + " \u00B7 " + (mv.doc.segments * (mv.doc.mirror ? 2 : 1)) + "-fold symmetry");
    }

    private void showMain() {
        inGallery = false;
        setContentView(mainRoot);
        syncFromDoc();
    }

    private void showGallery() {
        inGallery = true;
        Store.write(Store.current(this), mv.doc);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0E0C18);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(10), dp(8), dp(10), dp(8));
        Button back = btn("\u2190 Back", GREY);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showMain();
            }
        });
        TextView t = new TextView(this);
        t.setText("  Gallery");
        t.setTextColor(Color.WHITE);
        t.setTextSize(20);
        Button nb = btn("New blank", ACCENT);
        nb.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Doc d = new Doc();
                d.segments = mv.doc.segments;
                d.mirror = mv.doc.mirror;
                d.bg = mv.doc.bg;
                mv.setDoc(d);
                showMain();
            }
        });
        top.addView(back);
        top.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(nb);
        root.addView(top);

        ScrollView sv = new ScrollView(this);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(8), 0, dp(8), dp(16));
        sv.addView(grid);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        File[] files = Store.list(this);
        if (files.length == 0) {
            TextView e = label("Nothing saved yet. Draw a mandala and tap Save \u2013 long-press a saved design here to delete it.");
            e.setPadding(dp(12), dp(24), dp(12), 0);
            grid.addView(e);
        }
        int thumb = (getResources().getDisplayMetrics().widthPixels - dp(40)) / 2;
        LinearLayout row = null;
        for (int i = 0; i < files.length; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                grid.addView(row);
            }
            final File f = files[i];
            Doc d = Store.read(f);
            Bitmap bm = Bitmap.createBitmap(Math.max(64, thumb), Math.max(64, thumb), Bitmap.Config.ARGB_8888);
            Painter.renderAll(new Canvas(bm), bm.getWidth(), d);
            FrameLayout cell = new FrameLayout(this);
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bm);
            cell.addView(iv, new FrameLayout.LayoutParams(bm.getWidth(), bm.getHeight()));
            TextView cap = new TextView(this);
            long ts = 0;
            try {
                ts = Long.parseLong(f.getName().substring(2, f.getName().length() - 4));
            } catch (Exception ex) {
                ts = f.lastModified();
            }
            cap.setText(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(ts)));
            cap.setTextColor(0xFFFFFFFF);
            cap.setBackgroundColor(0x99000000);
            cap.setTextSize(11);
            cap.setPadding(dp(6), dp(2), dp(6), dp(2));
            FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.LEFT);
            cell.addView(cap, cp);
            cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    mv.setDoc(Store.read(f));
                    showMain();
                }
            });
            cell.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setMessage("Delete this design?")
                            .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                                public void onClick(DialogInterface dlg, int w) {
                                    f.delete();
                                    showGallery();
                                }
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                    return true;
                }
            });
            row.addView(cell, lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(4)));
        }
        setContentView(root);
    }

    private void exportPng() {
        if (mv.doc.strokes.isEmpty()) {
            Toast.makeText(this, "Draw something first", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT < 29) {
            Toast.makeText(this, "PNG export needs Android 10 or newer \u2013 use Save to keep it in the gallery", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            Bitmap bm = mv.render(1440);
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, "mandala_" + System.currentTimeMillis() + ".png");
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/MandalaPad");
            Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (u == null) throw new Exception("no uri");
            OutputStream os = getContentResolver().openOutputStream(u);
            bm.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.close();
            Toast.makeText(this, "Saved to Pictures/MandalaPad", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Export failed", Toast.LENGTH_SHORT).show();
        }
    }
}
