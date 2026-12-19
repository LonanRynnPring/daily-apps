package com.dailyapps.studscout;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.text.InputType;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String[] TABS = {"Detect", "Scan", "Saved", "Guide"};
    private static final float[] RANGES = {5f, 25f, 100f};
    private static final String[] RANGE_NAMES = {"Fine", "Normal", "Wide"};

    private SharedPreferences prefs;
    private Detector detector;
    private Tone tone = new Tone();
    private final Handler handler = new Handler();
    private FrameLayout content;
    private TextView[] tabViews = new TextView[4];
    private int tab = 0;
    private boolean soundOn, inches, toneRunning;
    private int rangeIdx;
    private float scanLen;
    private List<Scan> saved = new ArrayList<Scan>();
    private int detail = -1;

    // detect views
    private TextView deltaTv, infoTv, statusTv, peakTv;
    private BarView bar;
    private TraceView trace;
    private final float[] histBuf = new float[Detector.HN];
    private boolean wasHot;

    // scan state: 0 idle, 1 recording, 2 finished
    private int scanState;
    private final ArrayList<Float> recV = new ArrayList<Float>();
    private final ArrayList<Long> recT = new ArrayList<Long>();
    private Scan current;
    private float scanRef;
    private ScanView scanView;
    private TextView scanStatus;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            onTick();
            handler.postDelayed(this, 40);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("studscout", MODE_PRIVATE);
        soundOn = prefs.getBoolean("sound", true);
        inches = prefs.getBoolean("inches", false);
        rangeIdx = prefs.getInt("range", 1);
        scanLen = prefs.getFloat("len", 120f);
        saved = Scan.load(prefs);
        detector = new Detector(this);
        detector.follow = prefs.getBoolean("follow", true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Colors.BG);
        root.setKeepScreenOn(true);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(Colors.CARD);
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(TABS[i]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(15);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setPadding(0, dp(16), 0, dp(16));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { detail = -1; showTab(idx); }
            });
            tabViews[i] = t;
            bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        showTab(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        detector.start();
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
        detector.stop();
        stopTone();
        if (scanState == 1) { scanState = 0; recV.clear(); recT.clear(); }
    }

    // ------------------------------------------------------------ helpers
    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView button(String s, int fill, int fg, View.OnClickListener l) {
        TextView t = text(s, 15, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(14), dp(12), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(12));
        t.setBackground(g);
        t.setOnClickListener(l);
        return t;
    }

    private LinearLayout.LayoutParams lp(int w, int h, float wt, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, wt);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Colors.CARD);
        g.setCornerRadius(dp(14));
        l.setBackground(g);
        l.setPadding(dp(14), dp(12), dp(14), dp(12));
        return l;
    }

    private LinearLayout page() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(16), dp(16), dp(16));
        return l;
    }

    private void setScroll(View inner) {
        ScrollView sv = new ScrollView(this);
        sv.addView(inner, new ViewGroup.LayoutParams(-1, -2));
        content.removeAllViews();
        content.addView(sv, new FrameLayout.LayoutParams(-1, -1));
    }

    private String fmtLen(float cm) {
        return inches ? String.format(Locale.US, "%.1f in", cm / 2.54f)
                : String.format(Locale.US, "%.1f cm", cm);
    }

    private void showTab(int t) {
        tab = t;
        for (int i = 0; i < tabViews.length; i++) {
            tabViews[i].setTextColor(i == t ? Colors.ACCENT : Colors.DIM);
        }
        deltaTv = null;
        scanView = null;
        scanStatus = null;
        if (t == 0) buildDetect();
        else if (t == 1) buildScan();
        else if (t == 2) { if (detail >= 0 && detail < saved.size()) buildDetail(); else buildSaved(); }
        else buildGuide();
    }

    private void startTone() {
        if (!toneRunning) { tone.start(); toneRunning = true; }
    }

    private void stopTone() {
        if (toneRunning) { tone.stop(); toneRunning = false; }
    }

    // ------------------------------------------------------------ detect
    private void buildDetect() {
        LinearLayout p = page();
        p.addView(text("Stud Scout", 22, Colors.TEXT, true));
        p.addView(text("Magnetic metal detector for nails, screws and pipes", 13, Colors.DIM, false));

        if (!detector.available()) {
            TextView w = text("This phone has no magnetometer, so metal cannot be sensed.", 15, Colors.BAD, true);
            p.addView(w, lp(-1, -2, 0, 0, 20, 0, 0));
            setScroll(p);
            return;
        }

        deltaTv = text("+0.0 \u00b5T", 54, Colors.TEXT, true);
        deltaTv.setGravity(Gravity.CENTER);
        p.addView(deltaTv, lp(-1, -2, 0, 0, 12, 0, 0));
        statusTv = text("Settling...", 17, Colors.ACCENT, true);
        statusTv.setGravity(Gravity.CENTER);
        p.addView(statusTv, lp(-1, -2, 0, 0, 0, 0, 6));
        bar = new BarView(this);
        p.addView(bar, lp(-1, dp(34), 0, 0, 4, 0, 10));
        trace = new TraceView(this);
        p.addView(trace, lp(-1, dp(170), 0, 0, 0, 0, 8));
        infoTv = text("", 13, Colors.DIM, false);
        p.addView(infoTv);
        peakTv = text("", 13, Colors.DIM, false);
        p.addView(peakTv);

        LinearLayout r1 = new LinearLayout(this);
        for (int i = 0; i < RANGES.length; i++) {
            final int idx = i;
            boolean sel = i == rangeIdx;
            String label = RANGE_NAMES[i] + "\n\u00b1" + (int) RANGES[i];
            TextView b = button(label, sel ? Colors.ACCENT : Colors.CARD2, sel ? 0xFF000000 : Colors.TEXT,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            rangeIdx = idx;
                            prefs.edit().putInt("range", idx).apply();
                            showTab(0);
                        }
                    });
            r1.addView(b, lp(0, -2, 1f, 2, 0, 2, 0));
        }
        p.addView(r1, lp(-1, -2, 0, 0, 14, 0, 0));

        LinearLayout r2 = new LinearLayout(this);
        r2.addView(button("Zero here", Colors.CARD2, Colors.TEXT, new View.OnClickListener() {
            @Override public void onClick(View v) { detector.zero(); }
        }), lp(0, -2, 1f, 2, 0, 2, 0));
        r2.addView(button(detector.follow ? "Follow: on" : "Follow: off",
                detector.follow ? Colors.CARD2 : Colors.BAD, Colors.TEXT, new View.OnClickListener() {
            @Override public void onClick(View v) {
                detector.follow = !detector.follow;
                prefs.edit().putBoolean("follow", detector.follow).apply();
                showTab(0);
            }
        }), lp(0, -2, 1f, 2, 0, 2, 0));
        r2.addView(button(soundOn ? "Sound: on" : "Sound: off", Colors.CARD2, Colors.TEXT,
                new View.OnClickListener() {
            @Override public void onClick(View v) {
                soundOn = !soundOn;
                prefs.edit().putBoolean("sound", soundOn).apply();
                if (!soundOn) stopTone();
                showTab(0);
            }
        }), lp(0, -2, 1f, 2, 0, 2, 0));
        r2.addView(button("Clear peak", Colors.CARD2, Colors.TEXT, new View.OnClickListener() {
            @Override public void onClick(View v) { detector.resetPeak(); }
        }), lp(0, -2, 1f, 2, 0, 2, 0));
        p.addView(r2, lp(-1, -2, 0, 0, 8, 0, 0));

        TextView tip = text("Hold the phone flat to the wall and sweep slowly. Tap Zero on bare wall first, "
                + "or leave Follow on so slow drift is ignored. The tone rises as metal gets closer.",
                13, Colors.DIM, false);
        p.addView(tip, lp(-1, -2, 0, 0, 14, 0, 0));
        setScroll(p);
    }

    private void updateDetect() {
        float range = RANGES[rangeIdx];
        float d = detector.delta;
        boolean settling = detector.samples < 15;
        deltaTv.setText(String.format(Locale.US, "%+.1f \u00b5T", d));
        float lvl = Math.min(1f, Math.abs(d) / range);
        String s;
        int col;
        if (settling) { s = "Settling..."; col = Colors.DIM; }
        else if (lvl < 0.08f) { s = "Nothing detected"; col = Colors.GOOD; }
        else if (lvl < 0.25f) { s = "Faint signal"; col = Colors.ACCENT; }
        else if (lvl < 0.6f) { s = "Metal nearby"; col = Colors.ACCENT; }
        else { s = "Strong metal!"; col = Colors.BAD; }
        statusTv.setText(s);
        statusTv.setTextColor(col);
        bar.value = d;
        bar.range = range;
        bar.invalidate();
        trace.count = detector.copyHist(histBuf);
        trace.vals = histBuf;
        trace.range = range;
        trace.peak = detector.peak;
        trace.invalidate();
        String warn = "";
        if (detector.raw > 120f) warn = "  \u26a0 very strong field: magnet or speaker nearby";
        else if (detector.accuracy <= 1) warn = "  \u26a0 low accuracy: wave the phone in a figure 8";
        infoTv.setText(String.format(Locale.US, "Field %.1f \u00b5T  baseline %.1f%s",
                detector.smooth, detector.baseline, warn));
        peakTv.setText(String.format(Locale.US, "Peak since cleared: %.1f \u00b5T", detector.peak));
        boolean hot = lvl > 0.25f && !settling;
        if (hot && !wasHot) deltaTv.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        wasHot = hot;
    }

    // ------------------------------------------------------------ tick
    private void onTick() {
        if (!detector.available()) return;
        float level = 0f;
        boolean active = false;
        if (tab == 0 && deltaTv != null) {
            updateDetect();
            level = Math.min(1f, Math.abs(detector.delta) / RANGES[rangeIdx]);
            active = detector.samples > 15;
        } else if (scanState == 1) {
            recV.add(detector.smooth);
            recT.add(System.currentTimeMillis());
            if (recV.size() == 4) {
                scanRef = (recV.get(0) + recV.get(1) + recV.get(2) + recV.get(3)) / 4f;
            }
            if (scanRef == 0) scanRef = detector.smooth;
            level = Math.min(1f, Math.abs(detector.smooth - scanRef) / RANGES[rangeIdx]);
            active = true;
            if (tab == 1 && scanView != null && recV.size() > 8) {
                Scan live = new Scan();
                live.mags = Scan.resample(recV, recT);
                scanView.dev = live.deviation();
                scanView.peaks = null;
                scanView.invalidate();
                long secs = (recT.get(recT.size() - 1) - recT.get(0)) / 1000;
                if (scanStatus != null) scanStatus.setText("Recording " + secs + " s... slide the phone along the wall at a steady pace, then tap Stop at the end mark.");
            }
        }
        if (soundOn && active) {
            startTone();
            if (level < 0.06f) tone.set(300f, 0f);
            else tone.set(260f + 1500f * (float) Math.pow(level, 0.6), 0.45f);
        } else {
            tone.set(300f, 0f);
            if (!soundOn) stopTone();
        }
    }

    // ------------------------------------------------------------ scan
    private void buildScan() {
        LinearLayout p = page();
        p.addView(text("Wall scan", 22, Colors.TEXT, true));
        p.addView(text("Slide along a wall to map where the fixings are", 13, Colors.DIM, false));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(text("Scan length", 15, Colors.TEXT, false), lp(0, -2, 1f, 0, 0, 0, 0));
        row.addView(button("\u2212", Colors.CARD2, Colors.TEXT, new View.OnClickListener() {
            @Override public void onClick(View v) { changeLen(-1); }
        }), lp(dp(48), -2, 0, 0, 0, 0, 0));
        final TextView lenTv = text(fmtLen(scanLen), 16, Colors.ACCENT, true);
        lenTv.setGravity(Gravity.CENTER);
        row.addView(lenTv, lp(dp(84), -2, 0, 0, 0, 0, 0));
        row.addView(button("+", Colors.CARD2, Colors.TEXT, new View.OnClickListener() {
            @Override public void onClick(View v) { changeLen(1); }
        }), lp(dp(48), -2, 0, 0, 0, 0, 0));
        row.addView(button(inches ? "in" : "cm", Colors.CARD2, Colors.TEXT, new View.OnClickListener() {
            @Override public void onClick(View v) {
                inches = !inches;
                prefs.edit().putBoolean("inches", inches).apply();
                showTab(1);
            }
        }), lp(dp(52), -2, 0, 8, 0, 0, 0));
        p.addView(row, lp(-1, -2, 0, 0, 14, 0, 0));

        scanView = new ScanView(this);
        scanView.inches = inches;
        scanView.lenCm = scanLen;
        scanView.recording = scanState == 1;
        if (scanState == 2 && current != null) {
            scanView.lenCm = current.lenCm;
            scanView.dev = current.deviation();
            scanView.peaks = Scan.peaks(scanView.dev);
        }
        p.addView(scanView, lp(-1, dp(210), 0, 0, 12, 0, 0));

        scanStatus = text(scanState == 0
                ? "Mark the start of the wall run and the end at the scan length. Hold the phone flat on the wall at the start mark, tap Start, then slide at a steady pace so you reach the end mark when you tap Stop."
                : "", 14, Colors.DIM, false);
        p.addView(scanStatus, lp(-1, -2, 0, 0, 10, 0, 0));

        if (scanState == 0) {
            p.addView(button("Start scan", Colors.ACCENT, 0xFF000000, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    recV.clear();
                    recT.clear();
                    scanRef = 0;
                    scanState = 1;
                    showTab(1);
                }
            }), lp(-1, -2, 0, 0, 12, 0, 0));
        } else if (scanState == 1) {
            p.addView(button("Stop - I'm at the end", Colors.BAD, Colors.TEXT, new View.OnClickListener() {
                @Override public void onClick(View v) { finishScan(); }
            }), lp(-1, -2, 0, 0, 12, 0, 0));
        } else if (current != null) {
            p.addView(resultsCard(current), lp(-1, -2, 0, 0, 10, 0, 0));
            LinearLayout r = new LinearLayout(this);
            r.addView(button("Save scan", Colors.ACCENT, 0xFF000000, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    saved.add(0, current);
                    Scan.save(prefs, saved);
                    scanState = 0;
                    current = null;
                    detail = 0;
                    showTab(2);
                }
            }), lp(0, -2, 1f, 0, 0, 4, 0));
            r.addView(button("Discard", Colors.CARD2, Colors.TEXT, new View.OnClickListener() {
                @Override public void onClick(View v) { scanState = 0; current = null; showTab(1); }
            }), lp(0, -2, 1f, 4, 0, 0, 0));
            p.addView(r, lp(-1, -2, 0, 0, 12, 0, 0));
        }
        setScroll(p);
    }

    private void changeLen(int dir) {
        float step = inches ? 15.24f : 10f;
        scanLen = Math.max(20f, Math.min(500f, scanLen + dir * step));
        prefs.edit().putFloat("len", scanLen).apply();
        scanState = scanState == 1 ? 1 : 0;
        if (scanState != 1) current = null;
        scanState = scanState == 2 ? 0 : scanState;
        showTab(1);
    }

    private void finishScan() {
        if (recV.size() < 10) {
            scanState = 0;
            recV.clear();
            recT.clear();
            showTab(1);
            if (scanStatus != null) scanStatus.setText("That was too short. Start again and slide along the whole wall run.");
            return;
        }
        Scan s = new Scan();
        s.mags = Scan.resample(recV, recT);
        s.lenCm = scanLen;
        s.ts = System.currentTimeMillis();
        s.name = "Wall scan " + (saved.size() + 1);
        current = s;
        scanState = 2;
        recV.clear();
        recT.clear();
        showTab(1);
    }

    private View resultsCard(Scan s) {
        LinearLayout c = card();
        c.addView(text(summaryText(s), 14, Colors.TEXT, false));
        return c;
    }

    private String summaryText(Scan s) {
        List<float[]> pk = s.peaks();
        StringBuilder sb = new StringBuilder();
        if (pk.isEmpty()) {
            sb.append("No clear metal found along this run.\n");
            sb.append("Try the same scan again closer to the wall, or slower. Timber studs held with few nails can be very faint.");
            return sb.toString();
        }
        sb.append(pk.size()).append(pk.size() == 1 ? " fixing line found" : " fixing lines found").append(":\n");
        for (int i = 0; i < pk.size(); i++) {
            float[] q = pk.get(i);
            sb.append(i + 1).append(".  ").append(fmtLen(q[0] * s.lenCm))
                    .append(String.format(Locale.US, "   (%.1f \u00b5T", q[1]));
            sb.append(q[1] > 6f ? ", strong)" : ")");
            if (i > 0) sb.append("   gap ").append(fmtLen((q[0] - pk.get(i - 1)[0]) * s.lenCm));
            sb.append("\n");
        }
        float sp = Scan.medianSpacing(pk, s.lenCm);
        if (sp > 0) {
            sb.append("\nTypical spacing ").append(fmtLen(sp));
            String nm = Scan.spacingName(sp);
            if (nm != null) sb.append(" - looks like studs at ").append(nm).append(" centres");
            sb.append(".");
        }
        return sb.toString().trim();
    }

    // ------------------------------------------------------------ saved
    private void buildSaved() {
        LinearLayout p = page();
        p.addView(text("Saved scans", 22, Colors.TEXT, true));
        if (saved.isEmpty()) {
            p.addView(text("Nothing saved yet. Run a wall scan and tap Save to keep a record of where the studs, pipes and cables are.",
                    14, Colors.DIM, false), lp(-1, -2, 0, 0, 12, 0, 0));
        }
        SimpleDateFormat f = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault());
        for (int i = 0; i < saved.size(); i++) {
            final int idx = i;
            Scan s = saved.get(i);
            LinearLayout c = card();
            c.addView(text(s.name, 17, Colors.TEXT, true));
            c.addView(text(f.format(new Date(s.ts)) + "  \u2022  " + fmtLen(s.lenCm) + "  \u2022  "
                    + s.peaks().size() + " found", 13, Colors.DIM, false));
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { detail = idx; showTab(2); }
            });
            p.addView(c, lp(-1, -2, 0, 0, 10, 0, 0));
        }
        setScroll(p);
    }

    private void buildDetail() {
        final Scan s = saved.get(detail);
        final int idx = detail;
        LinearLayout p = page();
        p.addView(text(s.name, 22, Colors.TEXT, true));
        SimpleDateFormat f = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault());
        p.addView(text(f.format(new Date(s.ts)) + "  \u2022  " + fmtLen(s.lenCm), 13, Colors.DIM, false));
        ScanView v = new ScanView(this);
        v.inches = inches;
        v.lenCm = s.lenCm;
        v.dev = s.deviation();
        v.peaks = Scan.peaks(v.dev);
        p.addView(v, lp(-1, dp(210), 0, 0, 12, 0, 0));
        LinearLayout c = card();
        c.addView(text(summaryText(s), 14, Colors.TEXT, false));
        p.addView(c, lp(-1, -2, 0, 0, 10, 0, 0));

        LinearLayout r = new LinearLayout(this);
        r.addView(button("Share", Colors.ACCENT, 0xFF000000, new View.OnClickListener() {
            @Override public void onClick(View x) {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_SUBJECT, s.name);
                i.putExtra(Intent.EXTRA_TEXT, s.name + " (" + fmtLen(s.lenCm) + ")\n" + summaryText(s));
                startActivity(Intent.createChooser(i, "Share scan"));
            }
        }), lp(0, -2, 1f, 0, 0, 3, 0));
        r.addView(button("Rename", Colors.CARD2, Colors.TEXT, new View.OnClickListener() {
            @Override public void onClick(View x) { rename(s); }
        }), lp(0, -2, 1f, 3, 0, 3, 0));
        r.addView(button("Delete", Colors.BAD, Colors.TEXT, new View.OnClickListener() {
            @Override public void onClick(View x) {
                new AlertDialog.Builder(MainActivity.this)
                        .setMessage("Delete \"" + s.name + "\"?")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                saved.remove(idx);
                                Scan.save(prefs, saved);
                                detail = -1;
                                showTab(2);
                            }
                        }).show();
            }
        }), lp(0, -2, 1f, 3, 0, 0, 0));
        p.addView(r, lp(-1, -2, 0, 0, 12, 0, 0));
        p.addView(button("Back to list", Colors.CARD2, Colors.TEXT, new View.OnClickListener() {
            @Override public void onClick(View x) { detail = -1; showTab(2); }
        }), lp(-1, -2, 0, 0, 10, 0, 0));
        setScroll(p);
    }

    private void rename(final Scan s) {
        final EditText et = new EditText(this);
        et.setText(s.name);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this)
                .setTitle("Rename scan")
                .setView(et)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String n = et.getText().toString().trim();
                        if (n.length() > 0) s.name = n;
                        Scan.save(prefs, saved);
                        showTab(2);
                    }
                }).show();
    }

    // ------------------------------------------------------------ guide
    private void buildGuide() {
        LinearLayout p = page();
        p.addView(text("How it works", 22, Colors.TEXT, true));
        String[][] g = {
                {"What it senses", "Steel nails, screws, metal stud tracks, pipes and cable conduit disturb the Earth's magnetic field. The phone's magnetometer measures the total strength of the field and Stud Scout shows how far it is from the bare-wall baseline. Total strength does not depend on which way the phone points, so you can sweep without worrying about rotation."},
                {"Finding studs", "Timber studs have no metal of their own; you find them by the line of nails or screws holding the plasterboard. Sweep slowly along the wall, flat against it, and note where the tone peaks. Metal stud frames and pipes give a broader, stronger signal."},
                {"Detect tab", "Zero here sets the baseline on bare wall. Follow lets the baseline creep so slow changes (walking about, tilting) fade away while sharp bumps from metal still show. Fine, Normal and Wide set how many microtesla fill the gauge: use Fine for faint nails, Wide near big metal. Phones read the sensor 50 times a second; the trace shows the last six seconds."},
                {"Wall scan", "Pick the scan length, hold the phone flat at the start of the run, tap Start, slide to the end at an even pace and tap Stop. The app spreads the readings evenly along that length, finds peaks and reports where they are, the gaps between them and whether the spacing matches common stud centres such as 16 in or 600 mm. A steady pace matters; a quick practice run helps."},
                {"Where the sensor is", "The magnetometer sits inside the phone, usually near the top. Measure from the same edge of the phone each time and positions are consistent; spacings between fixings are accurate whatever the offset."},
                {"Safety", "This is a hint, not a guarantee. It cannot see plastic pipes, live cables or timber, and electrical conduit may look like a stud. Always check with a proper detector and drill carefully before cutting or drilling near services. Keep magnets, speakers and phone cases with magnetic clasps away from the phone while scanning."},
                {"Calibration", "If the status warns about accuracy, wave the phone through a figure-of-8 in the air for a few seconds. Keep the phone away from laptops, speakers and keys when you zero."},
        };
        for (String[] s : g) {
            LinearLayout c = card();
            c.addView(text(s[0], 16, Colors.ACCENT, true));
            c.addView(text(s[1], 14, Colors.TEXT, false), lp(-1, -2, 0, 0, 4, 0, 0));
            p.addView(c, lp(-1, -2, 0, 0, 10, 0, 0));
        }
        setScroll(p);
    }
}
