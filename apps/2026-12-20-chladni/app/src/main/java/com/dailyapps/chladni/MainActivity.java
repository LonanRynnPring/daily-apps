package com.dailyapps.chladni;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MainActivity extends Activity implements SensorEventListener {
    private static final int BG = 0xFF101218;
    private static final int PANEL = 0xFF1B1E27;
    private static final int ACCENT = 0xFFFFB347;
    private static final int TEXT = 0xFFE9E6DF;
    private static final int DIM = 0xFF9A9CA6;

    private SharedPreferences prefs;
    private PlateView plate;
    private Tone tone = new Tone();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();

    private int shape = Plate.SQUARE;
    private int m = 3, n = 4;
    private int mixPct = 100;
    private int theme = 0;
    private int strengthPct = 70;
    private int sandCount = 9000;
    private boolean sound = false;
    private int volPct = 50;
    private boolean field = false;
    private boolean sweeping = false;
    private int sweepIdx = 0;
    private long lastShake = 0;

    private TextView readout, mLabel, nLabel, mVal, nVal, mixLabel, strengthLabel, sandLabel, volLabel;
    private Button squareBtn, circleBtn, soundBtn, sweepBtn, fieldBtn, themeBtn;
    private LinearLayout savedList;
    private final View[] pages = new View[3];
    private final Button[] tabs = new Button[3];
    private SensorManager sensors;
    private boolean uiReady = false;

    private final Runnable sweepTick = new Runnable() {
        @Override
        public void run() {
            if (!sweeping) return;
            List<int[]> list = Plate.modeList(shape);
            sweepIdx = (sweepIdx + 1) % list.size();
            int[] mm = list.get(sweepIdx);
            m = mm[0];
            n = mm[1];
            applyMode(true);
            handler.postDelayed(this, 2600);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("chladni", MODE_PRIVATE);
        shape = prefs.getInt("shape", 0);
        m = prefs.getInt("m", 3);
        n = prefs.getInt("n", 4);
        mixPct = prefs.getInt("mix", 100);
        theme = prefs.getInt("theme", 0);
        strengthPct = prefs.getInt("strength", 70);
        sandCount = prefs.getInt("sand", 9000);
        volPct = prefs.getInt("vol", 50);
        field = prefs.getBoolean("field", false);
        clampMode();
        sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        buildUi();
        uiReady = true;
        applyMode(false);
        refreshSaved();
        showPage(0);
    }

    // ---------------------------------------------------------------- UI helpers
    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button button(String s, View.OnClickListener l) {
        Button bt = new Button(this);
        bt.setText(s);
        bt.setAllCaps(false);
        bt.setTextColor(TEXT);
        bt.setTextSize(14);
        bt.setMinHeight(dp(44));
        bt.setMinimumHeight(dp(44));
        bt.setPadding(dp(10), 0, dp(10), 0);
        bt.setBackground(round(0xFF2C303C, 10));
        bt.setOnClickListener(l);
        return bt;
    }

    private GradientDrawable round(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private void mark(Button bt, boolean on) {
        bt.setBackground(round(on ? ACCENT : 0xFF2C303C, 10));
        bt.setTextColor(on ? 0xFF1A1206 : TEXT);
    }

    private LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(8);
        r.setLayoutParams(p);
        return r;
    }

    private void addWeighted(LinearLayout r, View v) {
        LinearLayout.LayoutParams p = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.leftMargin = dp(3);
        p.rightMargin = dp(3);
        r.addView(v, p);
    }

    private SeekBar seek(int max, int progress, SeekBar.OnSeekBarChangeListener l) {
        SeekBar s = new SeekBar(this);
        s.setMax(max);
        s.setProgress(progress);
        s.setOnSeekBarChangeListener(l);
        return s;
    }

    // ---------------------------------------------------------------- UI build
    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        TextView title = text("Chladni", 20, ACCENT, true);
        title.setPadding(dp(16), dp(12), dp(16), dp(4));
        root.addView(title);

        FrameLayout frame = new FrameLayout(this);
        root.addView(frame, lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        pages[0] = buildPlatePage();
        pages[1] = buildSavedPage();
        pages[2] = buildGuidePage();
        for (View v : pages) frame.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(PANEL);
        String[] names = {"Plate", "Saved", "Guide"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            Button t = button(names[i], new View.OnClickListener() {
                @Override
                public void onClick(View v) { showPage(idx); }
            });
            t.setBackground(round(PANEL, 0));
            tabs[i] = t;
            LinearLayout.LayoutParams p = lp(0, dp(52), 1f);
            bar.addView(t, p);
        }
        root.addView(bar);
        setContentView(root);
    }

    private void showPage(int idx) {
        for (int i = 0; i < 3; i++) {
            pages[i].setVisibility(i == idx ? View.VISIBLE : View.GONE);
            tabs[i].setTextColor(i == idx ? ACCENT : DIM);
        }
        if (idx == 1) refreshSaved();
    }

    private View buildPlatePage() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), 0, dp(12), dp(16));
        sv.addView(col);

        plate = new PlateView(this);
        plate.setTheme(theme);
        plate.setStrength(strengthPct / 100f);
        plate.setCount(sandCount);
        plate.setShowField(field);
        col.addView(plate, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        readout = text("", 15, TEXT, true);
        readout.setPadding(dp(4), dp(8), dp(4), 0);
        col.addView(readout);

        LinearLayout r1 = row();
        squareBtn = button("Square plate", new View.OnClickListener() {
            @Override
            public void onClick(View v) { setShape(Plate.SQUARE); }
        });
        circleBtn = button("Round plate", new View.OnClickListener() {
            @Override
            public void onClick(View v) { setShape(Plate.CIRCLE); }
        });
        addWeighted(r1, squareBtn);
        addWeighted(r1, circleBtn);
        col.addView(r1);

        // steppers
        LinearLayout r2 = row();
        r2.setBackground(round(PANEL, 12));
        r2.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout mBox = stepper(true);
        LinearLayout nBox = stepper(false);
        r2.addView(mBox, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r2.addView(nBox, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(r2);

        mixLabel = text("", 13, DIM, false);
        mixLabel.setPadding(dp(4), dp(10), 0, 0);
        col.addView(mixLabel);
        col.addView(seek(200, mixPct + 100, new SimpleSeek() {
            @Override
            void changed(int p) {
                mixPct = p - 100;
                applyMode(false);
            }
        }));

        strengthLabel = text("", 13, DIM, false);
        strengthLabel.setPadding(dp(4), dp(6), 0, 0);
        col.addView(strengthLabel);
        col.addView(seek(100, strengthPct, new SimpleSeek() {
            @Override
            void changed(int p) {
                strengthPct = p;
                plate.setStrength(p / 100f);
                updateTone();
                updateLabels();
            }
        }));

        sandLabel = text("", 13, DIM, false);
        sandLabel.setPadding(dp(4), dp(6), 0, 0);
        col.addView(sandLabel);
        col.addView(seek(100, (sandCount - 1000) * 100 / 15000, new SimpleSeek() {
            @Override
            void changed(int p) {
                sandCount = 1000 + p * 150;
                plate.setCount(sandCount);
                updateLabels();
            }
        }));

        volLabel = text("", 13, DIM, false);
        volLabel.setPadding(dp(4), dp(6), 0, 0);
        col.addView(volLabel);
        col.addView(seek(100, volPct, new SimpleSeek() {
            @Override
            void changed(int p) {
                volPct = p;
                updateTone();
                updateLabels();
            }
        }));

        LinearLayout r3 = row();
        soundBtn = button("Sound", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sound = !sound;
                if (sound) startTone(); else tone.stop();
                updateButtons();
            }
        });
        sweepBtn = button("Sweep", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sweeping = !sweeping;
                handler.removeCallbacks(sweepTick);
                if (sweeping) {
                    sweepIdx = nearestIndex();
                    handler.postDelayed(sweepTick, 1200);
                }
                updateButtons();
            }
        });
        fieldBtn = button("Vibration map", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                field = !field;
                plate.setShowField(field);
                updateButtons();
            }
        });
        addWeighted(r3, soundBtn);
        addWeighted(r3, sweepBtn);
        addWeighted(r3, fieldBtn);
        col.addView(r3);

        LinearLayout r4 = row();
        addWeighted(r4, button("Shake sand", new View.OnClickListener() {
            @Override
            public void onClick(View v) { plate.scatter(); }
        }));
        addWeighted(r4, button("Random mode", new View.OnClickListener() {
            @Override
            public void onClick(View v) { randomMode(); }
        }));
        themeBtn = button("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                theme = (theme + 1) % PlateView.PLATE.length;
                plate.setTheme(theme);
                updateButtons();
            }
        });
        addWeighted(r4, themeBtn);
        col.addView(r4);

        LinearLayout r5 = row();
        addWeighted(r5, button("Save pattern", new View.OnClickListener() {
            @Override
            public void onClick(View v) { savePattern(); }
        }));
        addWeighted(r5, button("Export PNG", new View.OnClickListener() {
            @Override
            public void onClick(View v) { exportPng(); }
        }));
        col.addView(r5);

        TextView tip = text("Tip: drag a finger across the plate to drop more sand, or shake the phone to scatter it.", 12, DIM, false);
        tip.setPadding(dp(4), dp(10), dp(4), 0);
        col.addView(tip);
        return sv;
    }

    private LinearLayout stepper(final boolean isM) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView lab = text("", 12, DIM, false);
        lab.setGravity(Gravity.CENTER);
        TextView val = text("", 26, TEXT, true);
        val.setGravity(Gravity.CENTER);
        if (isM) { mLabel = lab; mVal = val; } else { nLabel = lab; nVal = val; }
        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        Button minus = button("-", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isM) m--; else n--;
                clampMode();
                applyMode(true);
            }
        });
        Button plus = button("+", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isM) m++; else n++;
                clampMode();
                applyMode(true);
            }
        });
        LinearLayout.LayoutParams bp = lp(0, dp(48), 1f);
        bp.leftMargin = dp(4);
        bp.rightMargin = dp(4);
        btns.addView(minus, bp);
        btns.addView(plus, lp(0, dp(48), 1f));
        box.addView(lab);
        box.addView(val);
        box.addView(btns, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private abstract class SimpleSeek implements SeekBar.OnSeekBarChangeListener {
        abstract void changed(int p);

        @Override
        public void onProgressChanged(SeekBar s, int p, boolean user) {
            if (user && uiReady) changed(p);
        }

        @Override
        public void onStartTrackingTouch(SeekBar s) { }

        @Override
        public void onStopTrackingTouch(SeekBar s) { }
    }

    // ---------------------------------------------------------------- mode logic
    private void clampMode() {
        int maxM = Plate.maxM(shape), maxN = Plate.maxN(shape);
        if (m < 0) m = 0;
        if (m > maxM) m = maxM;
        if (n < 1) n = 1;
        if (n > maxN) n = maxN;
    }

    private void setShape(int s) {
        if (s == shape) return;
        shape = s;
        clampMode();
        sweepIdx = 0;
        applyMode(true);
    }

    private void randomMode() {
        List<int[]> list = Plate.modeList(shape);
        int[] mm = list.get(rnd.nextInt(Math.min(list.size(), 45)));
        m = mm[0];
        n = mm[1];
        mixPct = rnd.nextInt(201) - 100;
        applyMode(true);
    }

    private int nearestIndex() {
        List<int[]> list = Plate.modeList(shape);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i)[0] == m && list.get(i)[1] == n) return i;
        }
        return 0;
    }

    private void applyMode(boolean scatterHint) {
        clampMode();
        plate.setMode(shape, m, n, mixPct / 100f);
        updateTone();
        updateLabels();
        updateButtons();
    }

    private double soundHz() { return Plate.fold(Plate.freq(shape, m, n)); }

    private void startTone() {
        updateTone();
        tone.start();
    }

    private void updateTone() {
        tone.freq = (float) soundHz();
        tone.gain = 0.5f * (volPct / 100f) * (0.15f + 0.85f * strengthPct / 100f);
    }

    private void updateLabels() {
        if (!uiReady || readout == null) return;
        double hz = Plate.freq(shape, m, n);
        double sh = soundHz();
        String s = (shape == Plate.SQUARE ? "Square " : "Round ") + "mode (" + m + ", " + n + ")  -  " + Math.round(hz) + " Hz";
        if (Math.abs(sh - hz) > 0.5) s += "\nplays as " + Math.round(sh) + " Hz  (" + Plate.noteName(sh) + ")";
        else s += "  (" + Plate.noteName(sh) + ")";
        if (shape == Plate.SQUARE && m == n) s += "\nm = n gives one fixed pattern, so blend has no effect";
        readout.setText(s);
        if (shape == Plate.SQUARE) {
            mLabel.setText("m  (waves along x)");
            nLabel.setText("n  (waves along y)");
            mixLabel.setText("Blend of the two mirrored waves: " + mixPct + "%  (negative = diagonal, positive = grid)");
        } else {
            mLabel.setText("m  (nodal diameters)");
            nLabel.setText("n  (nodal rings)");
            mixLabel.setText("Rotation of the pattern: " + mixPct + "%");
        }
        mVal.setText(String.valueOf(m));
        nVal.setText(String.valueOf(n));
        strengthLabel.setText("Vibration strength: " + strengthPct + "%");
        sandLabel.setText("Sand grains: " + sandCount);
        volLabel.setText("Volume: " + volPct + "%");
    }

    private void updateButtons() {
        if (!uiReady || squareBtn == null) return;
        mark(squareBtn, shape == Plate.SQUARE);
        mark(circleBtn, shape == Plate.CIRCLE);
        mark(soundBtn, sound);
        mark(sweepBtn, sweeping);
        mark(fieldBtn, field);
        themeBtn.setText(PlateView.THEME_NAMES[theme]);
    }

    // ---------------------------------------------------------------- saved patterns
    private List<int[]> loadSaved() {
        List<int[]> out = new ArrayList<int[]>();
        String raw = prefs.getString("saved", "");
        if (raw.length() == 0) return out;
        for (String line : raw.split("\n")) {
            String[] p = line.split("\\|");
            if (p.length < 5) continue;
            try {
                out.add(new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                        Integer.parseInt(p[3]), Integer.parseInt(p[4])});
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    private void storeSaved(List<int[]> list) {
        StringBuilder sb = new StringBuilder();
        for (int[] e : list) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(e[0]).append('|').append(e[1]).append('|').append(e[2]).append('|').append(e[3]).append('|').append(e[4]);
        }
        prefs.edit().putString("saved", sb.toString()).apply();
    }

    private void savePattern() {
        List<int[]> list = loadSaved();
        for (int[] e : list) {
            if (e[0] == shape && e[1] == m && e[2] == n && e[3] == mixPct) {
                Toast.makeText(this, "Already saved", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        list.add(0, new int[]{shape, m, n, mixPct, theme});
        while (list.size() > 80) list.remove(list.size() - 1);
        storeSaved(list);
        Toast.makeText(this, "Saved to your collection", Toast.LENGTH_SHORT).show();
    }

    private Bitmap thumb(int[] e) {
        int gs = 72;
        float[] g = Plate.grid(e[0], e[1], e[2], e[3] / 100f, gs);
        int t = Math.max(0, Math.min(PlateView.PLATE.length - 1, e[4]));
        int[] px = new int[gs * gs];
        for (int j = 0; j < gs; j++) {
            for (int i = 0; i < gs; i++) {
                if (e[0] == Plate.CIRCLE) {
                    float u = 2f * (i + 0.5f) / gs - 1f, v = 2f * (j + 0.5f) / gs - 1f;
                    if (u * u + v * v > 1f) { px[j * gs + i] = 0; continue; }
                }
                float a = Math.abs(g[j * gs + i]);
                px[j * gs + i] = a < 0.09f ? PlateView.SAND[t] : PlateView.PLATE[t];
            }
        }
        Bitmap bm = Bitmap.createBitmap(gs, gs, Bitmap.Config.ARGB_8888);
        bm.setPixels(px, 0, gs, 0, 0, gs, gs);
        return bm;
    }

    private View buildSavedPage() {
        ScrollView sv = new ScrollView(this);
        savedList = new LinearLayout(this);
        savedList.setOrientation(LinearLayout.VERTICAL);
        savedList.setPadding(dp(12), dp(4), dp(12), dp(16));
        sv.addView(savedList);
        return sv;
    }

    private void refreshSaved() {
        if (savedList == null) return;
        savedList.removeAllViews();
        final List<int[]> list = loadSaved();
        if (list.isEmpty()) {
            TextView t = text("Nothing saved yet. Find a pattern you like on the Plate tab and press Save pattern.", 14, DIM, false);
            t.setPadding(dp(4), dp(16), dp(4), 0);
            savedList.addView(t);
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            final int[] e = list.get(i);
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setBackground(round(PANEL, 12));
            r.setPadding(dp(8), dp(8), dp(8), dp(8));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.topMargin = dp(8);
            r.setLayoutParams(rp);

            ImageView iv = new ImageView(this);
            iv.setImageBitmap(thumb(e));
            iv.setScaleType(ImageView.ScaleType.FIT_XY);
            r.addView(iv, new LinearLayout.LayoutParams(dp(72), dp(72)));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setPadding(dp(12), 0, dp(8), 0);
            info.addView(text((e[0] == Plate.SQUARE ? "Square " : "Round ") + "(" + e[1] + ", " + e[2] + ")", 16, TEXT, true));
            double hz = Plate.freq(e[0], e[1], e[2]);
            info.addView(text(Math.round(hz) + " Hz  -  " + PlateView.THEME_NAMES[Math.max(0, Math.min(3, e[4]))], 12, DIM, false));
            r.addView(info, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Button load = button("Open", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    shape = e[0];
                    m = e[1];
                    n = e[2];
                    mixPct = e[3];
                    theme = Math.max(0, Math.min(3, e[4]));
                    plate.setTheme(theme);
                    plate.setMode(shape, m, n, mixPct / 100f);
                    plate.scatter();
                    applyMode(true);
                    showPage(0);
                }
            });
            Button del = button("X", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    List<int[]> cur = loadSaved();
                    if (idx < cur.size()) cur.remove(idx);
                    storeSaved(cur);
                    refreshSaved();
                }
            });
            r.addView(load, new LinearLayout.LayoutParams(dp(72), dp(44)));
            LinearLayout.LayoutParams dpm = new LinearLayout.LayoutParams(dp(44), dp(44));
            dpm.leftMargin = dp(6);
            r.addView(del, dpm);
            savedList.addView(r);
        }
    }

    // ---------------------------------------------------------------- guide
    private View buildGuidePage() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(8), dp(16), dp(24));
        sv.addView(col);
        String[][] items = {
                {"What you are seeing", "In 1787 Ernst Chladni scattered sand on a metal plate and drew a violin bow along its edge. The plate shook, and the sand bounced away from the parts moving most and settled on the lines that stay still. Those still lines are called nodal lines, and each pitch the plate likes to ring at has its own pattern."},
                {"Modes", "A mode is one way the plate can vibrate. On the square plate m and n count the waves across it; swapping them gives the mirror pattern, and the blend slider mixes the two, from a tidy grid to diagonal lattices. On the round plate m counts nodal diameters and n counts nodal rings, and the slider rotates the pattern."},
                {"Pitch", "Higher modes have more lines and a higher pitch. The frequencies here are scaled to be pleasant: they keep the true ratios between modes, so sweeping upward gives the real rising scale of overtones of a plate. Very low or very high pitches are folded by octaves so a phone speaker can play them."},
                {"Controls", "Vibration strength sets how violently the sand hops. Low strength shows sand slowly crawling to the lines; zero freezes it. Drag across the plate to pour in more sand, or shake the phone to scatter everything and start again. Sweep walks through the modes from low to high pitch automatically. The vibration map tints areas that move up (orange) or down (blue) in opposite phase."},
                {"Saving", "Save pattern keeps the mode, blend and colours in your collection. Export PNG writes a large picture to your Pictures folder (Pictures/Chladni)."},
                {"Note", "This is a simplified model. Real plates depend on material, thickness and where they are clamped, but the shapes follow the same maths and look very much like the real thing."}
        };
        for (String[] it : items) {
            TextView h = text(it[0], 16, ACCENT, true);
            h.setPadding(0, dp(14), 0, dp(4));
            col.addView(h);
            col.addView(text(it[1], 14, TEXT, false));
        }
        return sv;
    }

    // ---------------------------------------------------------------- export
    private void exportPng() {
        try {
            Bitmap bm = plate.render(1440);
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, "chladni_" + System.currentTimeMillis() + ".png");
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Chladni");
            Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (u == null) throw new Exception("no uri");
            OutputStream os = getContentResolver().openOutputStream(u);
            bm.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.close();
            Toast.makeText(this, "Saved to Pictures/Chladni", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Export failed", Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------------------------------------------------------- lifecycle & sensors
    @Override
    protected void onResume() {
        super.onResume();
        Sensor acc = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (acc != null) sensors.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME);
        if (sound) startTone();
        if (sweeping) {
            handler.removeCallbacks(sweepTick);
            handler.postDelayed(sweepTick, 1500);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensors.unregisterListener(this);
        tone.stop();
        handler.removeCallbacks(sweepTick);
        prefs.edit()
                .putInt("shape", shape).putInt("m", m).putInt("n", n).putInt("mix", mixPct)
                .putInt("theme", theme).putInt("strength", strengthPct).putInt("sand", sandCount)
                .putInt("vol", volPct).putBoolean("field", field)
                .apply();
    }

    @Override
    public void onSensorChanged(SensorEvent ev) {
        float x = ev.values[0], y = ev.values[1], z = ev.values[2];
        double g = Math.sqrt(x * x + y * y + z * z) / 9.81;
        long now = System.currentTimeMillis();
        if (g > 2.2 && now - lastShake > 900) {
            lastShake = now;
            plate.scatter();
        }
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) { }
}
