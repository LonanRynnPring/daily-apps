package com.dailyapps.tunelab;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements AudioIn.Listener {
    private static final int REQ_MIC = 7;
    private static final int BG = 0xFF12141A;
    private static final int PANEL = 0xFF1C2030;
    private static final int ACCENT = 0xFF4FC3F7;
    private static final int TEXT = 0xFFECEFF4;
    private static final int SUB = 0xFF8A93A6;
    private static final int GREEN = 0xFF66BB6A;
    private static final int RED = 0xFFEF5350;
    private static final int YELLOW = 0xFFFFCA28;
    private static final int HOLD_FRAMES = 17;

    private interface Choice { void pick(int i); }

    private final Settings s = new Settings();
    private SharedPreferences prefs;
    private AudioIn audio;
    private final ToneGen tone = new ToneGen();
    private Handler ui;
    private float dp;
    private boolean micGranted;
    private boolean askedMic;
    private boolean audioError;

    private TextView subtitle;
    private final TextView[] tabs = new TextView[4];
    private final View[] pages = new View[4];
    private int page = 0;

    // tuner
    private TunerView tuner;
    private StringBar strings;
    private TextView tuningBtn, stringHint;
    private int holdFrames;
    private int heldString = -1;

    // smoothing
    private final double[] hist = new double[9];
    private int histN = 0, histPos = 0;
    private int silent = 0;

    // practice
    private TraceView trace;
    private TextView intervalTv, statsTv, droneBtn, droneNote, fifthBtn, recBtn;
    private int droneMidi = 57;
    private boolean droneOn, droneFifth;
    private Take current;
    private long recStart;
    private int statFrame;

    // report
    private ReportView report;
    private TextView reportTitle, reportSummary;
    private LinearLayout takeList;
    private final List<Take> takes = new ArrayList<>();
    private int selected = -1;

    // settings
    private LinearLayout settingsBox;

    // calibration
    private boolean calibrating;
    private final List<Double> calib = new ArrayList<>();
    private AlertDialog calibDialog;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        ui = new Handler(Looper.getMainLooper());
        prefs = getSharedPreferences("tunelab", MODE_PRIVATE);
        s.load(prefs);
        takes.addAll(Take.parseList(prefs.getString("takes", "")));
        droneMidi = prefs.getInt("droneMidi", 57);
        audio = new AudioIn(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildUi();
        applySettings(false);
        showPage(prefs.getInt("page", 0));
    }

    // ---------------------------------------------------------------- UI helpers

    private int px(float v) { return Math.round(v * dp); }

    private GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius * dp);
        return g;
    }

    private TextView text(String t, float size, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(size);
        v.setTextColor(color);
        return v;
    }

    private TextView button(String t, View.OnClickListener l) {
        TextView v = text(t, 15, TEXT);
        v.setGravity(Gravity.CENTER);
        v.setPadding(px(14), px(10), px(14), px(10));
        v.setMinHeight(px(46));
        v.setBackground(round(0xFF262B3A, 12));
        v.setOnClickListener(l);
        return v;
    }

    private LinearLayout.LayoutParams lp(int w, int h, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        return p;
    }

    private LinearLayout.LayoutParams margins(LinearLayout.LayoutParams p, int l, int t, int r, int b) {
        p.setMargins(px(l), px(t), px(r), px(b));
        return p;
    }

    private void choose(String title, String[] items, int checked, Choice c) {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(title)
                .setSingleChoiceItems(items, checked, (d, which) -> { d.dismiss(); c.pick(which); })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }

    @SuppressWarnings("deprecation")
    private void buzz(long ms) {
        if (!s.haptic) return;
        try {
            Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            else v.vibrate(ms);
        } catch (Exception ignored) { }
    }

    // ---------------------------------------------------------------- build

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(px(18), px(14), px(18), px(6));
        TextView title = text("Tune Lab", 22, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title);
        subtitle = text("", 13, SUB);
        header.addView(subtitle);
        root.addView(header);

        FrameLayout content = new FrameLayout(this);
        root.addView(content, lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        pages[0] = buildTuner();
        pages[1] = buildPractice();
        pages[2] = buildReport();
        pages[3] = buildSettingsPage();
        for (View v : pages) content.addView(v, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout tabBar = new LinearLayout(this);
        tabBar.setBackgroundColor(PANEL);
        String[] names = {"Tuner", "Practice", "Report", "Settings"};
        for (int i = 0; i < 4; i++) {
            final int k = i;
            TextView t = text(names[i], 14, SUB);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, px(14), 0, px(14));
            t.setOnClickListener(v -> showPage(k));
            tabs[i] = t;
            tabBar.addView(t, lp(0, -2, 1));
        }
        root.addView(tabBar);
        setContentView(root);
    }

    private View buildTuner() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(px(12), px(4), px(12), px(8));

        LinearLayout top = new LinearLayout(this);
        tuningBtn = button("", v -> pickTuning());
        tuningBtn.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        top.addView(tuningBtn, lp(0, -2, 1));
        TextView reset = button("↺", v -> { strings.clearTuned(); strings.setLocked(-1); updateStringHint(); });
        top.addView(reset, margins(lp(px(54), -2, 0), 8, 0, 0, 0));
        p.addView(top);

        tuner = new TunerView(this);
        tuner.setOnClickListener(v -> { if (!micGranted) requestMic(); });
        p.addView(tuner, lp(-1, 0, 1));

        strings = new StringBar(this);
        strings.setListener(this::onStringTap);
        p.addView(strings, lp(-1, px(70), 0));
        stringHint = text("", 12, SUB);
        stringHint.setGravity(Gravity.CENTER);
        stringHint.setPadding(0, px(4), 0, 0);
        p.addView(stringHint);
        return p;
    }

    private View buildPractice() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(px(12), px(4), px(12), px(8));

        trace = new TraceView(this);
        trace.setSettings(s);
        p.addView(trace, lp(-1, 0, 1));

        intervalTv = text("Sing or play a long note. Turn on the drone to practise intervals against it.", 15, TEXT);
        intervalTv.setGravity(Gravity.CENTER);
        intervalTv.setPadding(px(4), px(10), px(4), px(4));
        intervalTv.setMinHeight(px(54));
        p.addView(intervalTv);
        statsTv = text("", 13, SUB);
        statsTv.setGravity(Gravity.CENTER);
        statsTv.setPadding(0, 0, 0, px(8));
        p.addView(statsTv);

        LinearLayout drone = new LinearLayout(this);
        droneBtn = button("Drone off", v -> toggleDrone());
        drone.addView(droneBtn, lp(0, -2, 1.3f));
        TextView minus = button("−", v -> moveDrone(-1));
        drone.addView(minus, margins(lp(0, -2, 0.7f), 6, 0, 0, 0));
        droneNote = button("", v -> pickDroneNote());
        drone.addView(droneNote, margins(lp(0, -2, 1f), 6, 0, 0, 0));
        TextView plus = button("+", v -> moveDrone(1));
        drone.addView(plus, margins(lp(0, -2, 0.7f), 6, 0, 0, 0));
        fifthBtn = button("+5th", v -> { droneFifth = !droneFifth; updateDrone(); });
        drone.addView(fifthBtn, margins(lp(0, -2, 1f), 6, 0, 0, 0));
        p.addView(drone);

        recBtn = button("● Record take", v -> toggleRecord());
        recBtn.setTextColor(RED);
        p.addView(recBtn, margins(lp(-1, -2, 0), 0, 8, 0, 0));
        TextView tip = text("Drone tip: use headphones so the mic only hears you.", 11, SUB);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(0, px(6), 0, 0);
        p.addView(tip);
        return p;
    }

    private View buildReport() {
        ScrollView sv = new ScrollView(this);
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(px(12), px(4), px(12), px(12));
        sv.addView(p);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        reportTitle = text("All takes", 17, TEXT);
        reportTitle.setTypeface(Typeface.DEFAULT_BOLD);
        top.addView(reportTitle, lp(0, -2, 1));
        top.addView(button("Share", v -> shareReport()));
        p.addView(top);

        report = new ReportView(this);
        p.addView(report, margins(lp(-1, px(240), 0), 0, 10, 0, 6));
        reportSummary = text("", 14, TEXT);
        reportSummary.setPadding(px(2), px(4), px(2), px(10));
        p.addView(reportSummary);
        TextView h = text("Takes · tap to view, long-press to delete", 12, SUB);
        h.setPadding(px(2), px(6), 0, px(6));
        p.addView(h);
        takeList = new LinearLayout(this);
        takeList.setOrientation(LinearLayout.VERTICAL);
        p.addView(takeList);
        return sv;
    }

    private View buildSettingsPage() {
        ScrollView sv = new ScrollView(this);
        settingsBox = new LinearLayout(this);
        settingsBox.setOrientation(LinearLayout.VERTICAL);
        settingsBox.setPadding(px(12), px(4), px(12), px(16));
        sv.addView(settingsBox);
        return sv;
    }

    // ---------------------------------------------------------------- pages

    private void showPage(int i) {
        if (i < 0 || i > 3) i = 0;
        if (page == 1 && i != 1 && droneOn) { droneOn = false; tone.stopTone(); updateDrone(); }
        page = i;
        for (int k = 0; k < 4; k++) {
            pages[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
            tabs[k].setTextColor(k == i ? ACCENT : SUB);
            tabs[k].setTypeface(k == i ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (i == 2) refreshReport();
        if (i == 3) buildSettings();
        prefs.edit().putInt("page", i).apply();
    }

    private void applySettings(boolean save) {
        if (save) s.save(prefs);
        audio.gate = s.gate();
        tuner.setTolerance(s.tol());
        tuner.setSmoothing(s.smooth);
        trace.setTolerance(s.tol());
        String t = "A4 = " + fmtA4(s.a4) + " Hz · " + Music.TEMPERAMENTS[s.temperament];
        if (s.temperament > 0) t += " on " + Music.pcName(s.root, s.notation);
        if (s.transpose != 0) t += " · " + Music.TRANSPOSE_NAMES[s.transposeIdx].split(" ")[0];
        subtitle.setText(t);
        tuningBtn.setText("🎸  " + Music.TUNING_NAMES[s.tuning] + "  ▾");
        int[] notes = Music.TUNING_NOTES[s.tuning];
        if (notes.length == 0) {
            strings.setVisibility(View.GONE);
            audio.minFreq = 38f;
        } else {
            strings.setVisibility(View.VISIBLE);
            String[] labels = new String[notes.length];
            for (int i = 0; i < notes.length; i++) labels[i] = Music.nameOct(notes[i], s);
            strings.setLabels(labels);
            int lo = notes[0];
            for (int n : notes) lo = Math.min(lo, n);
            audio.minFreq = (float) Math.max(20, Music.midiFreq(lo, s.a4) * 0.72);
        }
        updateStringHint();
        updateDrone();
        if (s.keepOn) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private static String fmtA4(float a) {
        if (Math.abs(a - Math.round(a)) < 0.05f) return String.valueOf(Math.round(a));
        return String.format(Locale.US, "%.1f", a);
    }

    // ---------------------------------------------------------------- tuner

    private void pickTuning() {
        choose("Instrument & tuning", Music.TUNING_NAMES, s.tuning, i -> {
            s.tuning = i;
            int[] notes = Music.TUNING_NOTES[i];
            String[] labels = new String[notes.length];
            for (int k = 0; k < notes.length; k++) labels[k] = Music.nameOct(notes[k], s);
            strings.setStrings(labels);
            applySettings(true);
        });
    }

    private void updateStringHint() {
        int[] notes = Music.TUNING_NOTES[s.tuning];
        if (notes.length == 0) {
            stringHint.setText("Chromatic: shows the nearest note to whatever you play");
            return;
        }
        int l = strings.getLocked();
        int tuned = 0;
        for (int i = 0; i < notes.length; i++) if (strings.isTuned(i)) tuned++;
        String head = l >= 0 ? "Locked on " + Music.nameOct(notes[l], s) + " · tap it again for auto"
                : "Auto string detect · tap a string to lock & hear it";
        stringHint.setText(head + "   (" + tuned + "/" + notes.length + " ✓)");
    }

    private void onStringTap(int i) {
        int[] notes = Music.TUNING_NOTES[s.tuning];
        if (i < 0 || i >= notes.length) return;
        if (strings.getLocked() == i) {
            strings.setLocked(-1);
        } else {
            strings.setLocked(i);
            if (s.tapTone) tone.pluck((float) Music.targetFreq(notes[i], s), s.toneType == 0 ? 2.2f : 6f);
        }
        holdFrames = 0;
        updateStringHint();
    }

    // ---------------------------------------------------------------- audio

    @Override
    public void onPitch(float freq, float conf, float rms) {
        ui.post(() -> handlePitch(freq));
    }

    @Override
    public void onAudioError() {
        ui.post(() -> {
            audioError = true;
            tuner.setNoSignal("Could not open the microphone");
        });
    }

    private int smoothSize() { return s.smooth == 0 ? 3 : (s.smooth == 2 ? 9 : 5); }

    private double median() {
        double[] t = Arrays.copyOf(hist, histN);
        Arrays.sort(t);
        return t[histN / 2];
    }

    private void handlePitch(float f) {
        long now = SystemClock.uptimeMillis();
        boolean plucking = tone.isPlucking();
        if (f <= 0) {
            silent++;
            if (silent > 5) {
                histN = 0;
                histPos = 0;
                holdFrames = 0;
                heldString = -1;
                if (!audioError) tuner.setNoSignal(plucking ? "♪ Reference tone…" : "Play a note");
                strings.setActive(-1);
            }
            trace.add(now, Float.NaN, 0);
            return;
        }
        silent = 0;
        double mf = Music.freqMidi(f, s.a4);
        int size = smoothSize();
        if (histN > 0 && Math.abs(mf - median()) > 1.5) {
            // sudden jump (new note or octave error): restart the window
            histN = 0;
            histPos = 0;
        }
        if (histN < size) { hist[histN++] = mf; histPos = histN % size; }
        else { hist[histPos] = mf; histPos = (histPos + 1) % size; }
        double m = median();
        double freq = Music.midiFreq(m, s.a4);

        if (calibrating) { collectCalibration(freq); }

        int near = Music.nearest(freq, s);
        double nearCents = Music.cents(freq, Music.targetFreq(near, s));
        trace.add(now, (float) (near + nearCents / 100.0), (float) nearCents);

        if (current != null) {
            current.add(near, nearCents, s.tol());
            if (++statFrame % 6 == 0) updateStats();
        }
        if (page == 1) updateInterval(freq);

        if (plucking) {
            tuner.setNoSignal("♪ Reference tone…");
            return;
        }
        int[] notes = Music.TUNING_NOTES[s.tuning];
        if (notes.length == 0) {
            String l2 = String.format(Locale.US, "%.2f Hz  →  target %.2f Hz", freq, Music.targetFreq(near, s));
            float hold = updateHold(nearCents, -1);
            tuner.setReading(Music.name(near, s), String.valueOf(Music.octave(near + s.transpose)), (float) nearCents,
                    direction(nearCents), l2, hold);
        } else {
            int idx = strings.getLocked();
            if (idx < 0) {
                double best = 1e9;
                for (int i = 0; i < notes.length; i++) {
                    double d = Math.abs(m - notes[i]);
                    if (d < best) { best = d; idx = i; }
                }
            }
            strings.setActive(idx);
            int target = notes[idx];
            double tf = Music.targetFreq(target, s);
            double c = Music.cents(freq, tf);
            float hold = updateHold(c, idx);
            String l2 = String.format(Locale.US, "hearing %s · %.1f Hz → %.1f Hz", Music.nameOct(near, s), freq, tf);
            tuner.setReading(Music.name(target, s), String.valueOf(Music.octave(target + s.transpose)), (float) c,
                    direction(c), l2, hold);
        }
    }

    private String direction(double c) {
        double a = Math.abs(c);
        if (a <= s.tol()) return "In tune";
        if (a >= 100) {
            double semis = a / 100.0;
            return String.format(Locale.US, "%s %.1f semitones", c < 0 ? "Tune up ↑" : "Tune down ↓", semis);
        }
        return c < 0 ? "Flat · tune up ↑" : "Sharp · tune down ↓";
    }

    private float updateHold(double cents, int stringIdx) {
        if (stringIdx != heldString) { heldString = stringIdx; holdFrames = 0; }
        if (Math.abs(cents) <= s.tol()) {
            holdFrames++;
            if (holdFrames == HOLD_FRAMES) {
                if (stringIdx >= 0) {
                    boolean was = strings.isTuned(stringIdx);
                    strings.setTuned(stringIdx, true);
                    if (!was) {
                        int n = strings.count(), t = 0;
                        for (int i = 0; i < n; i++) if (strings.isTuned(i)) t++;
                        if (t == n) { buzz(220); toast("All strings in tune ✓"); }
                        else buzz(40);
                        updateStringHint();
                    }
                } else {
                    buzz(30);
                }
            }
        } else {
            holdFrames = 0;
        }
        return Math.min(1f, holdFrames / (float) HOLD_FRAMES);
    }

    // ---------------------------------------------------------------- practice

    private void moveDrone(int d) {
        droneMidi = Math.max(36, Math.min(72, droneMidi + d));
        updateDrone();
    }

    private void pickDroneNote() {
        String[] names = new String[12];
        for (int i = 0; i < 12; i++) names[i] = Music.pcName(i + s.transpose, s.notation);
        choose("Drone note", names, Music.mod12(droneMidi), i -> {
            droneMidi = droneMidi - Music.mod12(droneMidi) + i;
            updateDrone();
        });
    }

    private void toggleDrone() {
        droneOn = !droneOn;
        if (droneOn) {
            float a = (float) Music.targetFreq(droneMidi, s);
            tone.drone(a, droneFifth ? a * 1.5f : 0);
        } else {
            tone.stopTone();
        }
        updateDrone();
    }

    private void updateDrone() {
        if (droneNote == null) return;
        droneNote.setText(Music.nameOct(droneMidi, s));
        droneBtn.setText(droneOn ? "Drone on" : "Drone off");
        droneBtn.setTextColor(droneOn ? ACCENT : TEXT);
        fifthBtn.setTextColor(droneFifth ? ACCENT : SUB);
        trace.setDrone(droneOn ? droneMidi : -1, droneOn && droneFifth ? droneMidi + 7 : -1);
        if (droneOn) {
            float a = (float) Music.targetFreq(droneMidi, s);
            tone.retune(a, droneFifth ? a * 1.5f : 0);
        }
        prefs.edit().putInt("droneMidi", droneMidi).apply();
    }

    private void updateInterval(double freq) {
        if (!droneOn) {
            int near = Music.nearest(freq, s);
            double c = Music.cents(freq, Music.targetFreq(near, s));
            intervalTv.setText(Music.nameOct(near, s) + "  " + Music.signed(c) + "¢");
            intervalTv.setTextColor(colorFor(c));
            return;
        }
        double fd = Music.targetFreq(droneMidi, s);
        double semis = Music.cents(freq, fd) / 100.0;
        int k = (int) Math.round(semis);
        double devEt = (semis - k) * 100.0;
        double devJust = devEt - Music.justDev(k);
        String name = Music.INTERVALS[Music.mod12(k)];
        int oct = Math.floorDiv(k, 12);
        String where = k < 0 ? " below" : " above";
        if (k == 0) where = "";
        String octs = (oct > 0 && Music.mod12(k) != 0) ? " +" + oct + " oct" : (Music.mod12(k) == 0 && k != 0 ? " (" + Math.abs(k / 12) + " oct)" : "");
        intervalTv.setText(name + where + octs + "\n" + Music.signed(devEt) + "¢ vs equal   ·   "
                + Music.signed(devJust) + "¢ vs pure");
        intervalTv.setTextColor(colorFor(Math.min(Math.abs(devEt), Math.abs(devJust))));
    }

    private int colorFor(double c) {
        double a = Math.abs(c);
        if (a <= s.tol() * 2 + 3) return GREEN;
        if (a <= 20) return YELLOW;
        return RED;
    }

    private void toggleRecord() {
        if (current == null) {
            current = new Take();
            current.time = System.currentTimeMillis();
            recStart = SystemClock.uptimeMillis();
            statFrame = 0;
            recBtn.setText("■ Stop & save take");
            statsTv.setText("Recording…");
        } else {
            Take t = current;
            current = null;
            t.durSec = (int) ((SystemClock.uptimeMillis() - recStart) / 1000);
            recBtn.setText("● Record take");
            if (t.total() < 15) {
                toast("Take too short — nothing was saved");
                statsTv.setText("");
                return;
            }
            takes.add(0, t);
            while (takes.size() > 100) takes.remove(takes.size() - 1);
            saveTakes();
            statsTv.setText(String.format(Locale.US, "Saved: %d%% in tune · average off by %.0f¢ — see Report",
                    Math.round(t.inTunePct()), t.meanAbs()));
            selected = 0;
        }
    }

    private void updateStats() {
        if (current == null) return;
        long sec = (SystemClock.uptimeMillis() - recStart) / 1000;
        statsTv.setText(String.format(Locale.US, "● %d:%02d   in tune %d%%   avg ±%.0f¢   lean %s¢",
                sec / 60, sec % 60, Math.round(current.inTunePct()), current.meanAbs(),
                Music.signed(current.meanSigned())));
    }

    private void saveTakes() { prefs.edit().putString("takes", Take.toList(takes)).apply(); }

    // ---------------------------------------------------------------- report

    private Take reportTake() {
        if (selected >= 0 && selected < takes.size()) return takes.get(selected);
        Take all = new Take();
        for (Take t : takes) all.addAll(t);
        return all;
    }

    private String takeLabel(Take t) {
        String d = new SimpleDateFormat("EEE d MMM, HH:mm", Locale.getDefault()).format(new Date(t.time));
        return String.format(Locale.US, "%s  ·  %d:%02d  ·  %d%% in tune  ·  ±%.0f¢",
                d, t.durSec / 60, t.durSec % 60, Math.round(t.inTunePct()), t.meanAbs());
    }

    private String summary(Take t) {
        if (t.total() < 5) return "No practice data yet. Record a take on the Practice tab: play scales or a piece, and Tune Lab shows which notes you tend to play sharp or flat.";
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "%d%% of the time within ±%.0f¢. Average error %.1f¢, overall lean %s¢.",
                Math.round(t.inTunePct()), s.tol() * 2 + 3, t.meanAbs(), Music.signed1(t.meanSigned())));
        Integer[] order = new Integer[12];
        for (int i = 0; i < 12; i++) order[i] = i;
        final Take tt = t;
        Arrays.sort(order, (a, b) -> Double.compare(Math.abs(tt.mean(b)) * (tt.n[b] >= 10 ? 1 : 0),
                Math.abs(tt.mean(a)) * (tt.n[a] >= 10 ? 1 : 0)));
        int shown = 0;
        for (int i = 0; i < 12 && shown < 3; i++) {
            int pc = order[i];
            double mv = t.mean(pc);
            if (t.n[pc] < 10 || Math.abs(mv) < Math.max(4, s.tol())) break;
            if (shown == 0) sb.append("\nWatch: ");
            else sb.append(", ");
            sb.append(Music.pcName(pc + s.transpose, s.notation)).append(" ")
                    .append(mv > 0 ? "sharp " : "flat ").append(Music.signed(mv)).append("¢");
            shown++;
        }
        if (shown == 0) sb.append("\nNo note stands out as consistently sharp or flat. Nice.");
        return sb.toString();
    }

    private void refreshReport() {
        if (selected >= takes.size()) selected = -1;
        Take t = reportTake();
        reportTitle.setText(selected < 0 ? "All takes (" + takes.size() + ")" : "Take " + (takes.size() - selected));
        report.setData(t, s);
        reportSummary.setText(summary(t));
        takeList.removeAllViews();
        TextView all = rowView("All takes combined", selected < 0);
        all.setOnClickListener(v -> { selected = -1; refreshReport(); });
        takeList.addView(all);
        for (int i = 0; i < takes.size(); i++) {
            final int k = i;
            TextView r = rowView(takeLabel(takes.get(i)), selected == i);
            r.setOnClickListener(v -> { selected = k; refreshReport(); });
            r.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                        .setTitle("Delete this take?")
                        .setMessage(takeLabel(takes.get(k)))
                        .setPositiveButton("Delete", (d, w) -> { takes.remove(k); selected = -1; saveTakes(); refreshReport(); })
                        .setNegativeButton("Cancel", null)
                        .show();
                return true;
            });
            takeList.addView(r);
        }
        if (!takes.isEmpty()) {
            TextView clear = button("Delete all takes", v -> new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle("Delete all takes?")
                    .setPositiveButton("Delete all", (d, w) -> { takes.clear(); selected = -1; saveTakes(); refreshReport(); })
                    .setNegativeButton("Cancel", null)
                    .show());
            clear.setTextColor(RED);
            takeList.addView(clear, margins(lp(-1, -2, 0), 0, 12, 0, 0));
        }
    }

    private TextView rowView(String label, boolean sel) {
        TextView r = text(label, 13, sel ? TEXT : SUB);
        r.setPadding(px(12), px(12), px(12), px(12));
        r.setBackground(round(sel ? 0xFF263A4A : PANEL, 10));
        r.setLayoutParams(margins(lp(-1, -2, 0), 0, 0, 0, 6));
        return r;
    }

    private void shareReport() {
        Take t = reportTake();
        StringBuilder sb = new StringBuilder("Tune Lab intonation report\n");
        sb.append(selected < 0 ? "All takes (" + takes.size() + ")" : takeLabel(t)).append("\n");
        sb.append("A4 = ").append(fmtA4(s.a4)).append(" Hz, ").append(Music.TEMPERAMENTS[s.temperament]).append("\n\n");
        sb.append(summary(t)).append("\n\nPer note (average cents, samples):\n");
        for (int pc = 0; pc < 12; pc++) {
            if (t.n[pc] == 0) continue;
            sb.append(Music.pcName(pc + s.transpose, s.notation)).append(": ")
                    .append(Music.signed1(t.mean(pc))).append("¢  (").append(t.n[pc]).append(")\n");
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, sb.toString());
        try { startActivity(Intent.createChooser(i, "Share report")); } catch (Exception e) { toast("Nothing to share with"); }
    }

    // ---------------------------------------------------------------- settings

    private void section(String t) {
        TextView v = text(t.toUpperCase(Locale.US), 12, ACCENT);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(px(4), px(16), 0, px(6));
        settingsBox.addView(v);
    }

    private void row(String label, String value, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(14), px(12), px(14), px(12));
        r.setMinimumHeight(px(52));
        r.setBackground(round(PANEL, 10));
        r.addView(text(label, 15, TEXT), lp(0, -2, 1));
        TextView v = text(value, 14, ACCENT);
        v.setGravity(Gravity.END);
        r.addView(v, lp(-2, -2, 0));
        r.setOnClickListener(l);
        settingsBox.addView(r, margins(lp(-1, -2, 0), 0, 0, 0, 6));
    }

    private void buildSettings() {
        settingsBox.removeAllViews();
        section("Reference pitch");
        LinearLayout a4 = new LinearLayout(this);
        a4.setGravity(Gravity.CENTER_VERTICAL);
        a4.setPadding(px(10), px(8), px(10), px(8));
        a4.setBackground(round(PANEL, 10));
        a4.addView(button("−1", v -> setA4(s.a4 - 1)));
        a4.addView(button("−.5", v -> setA4(s.a4 - 0.5f)), margins(lp(-2, -2, 0), 6, 0, 0, 0));
        TextView val = text("A4 = " + fmtA4(s.a4) + " Hz", 18, TEXT);
        val.setGravity(Gravity.CENTER);
        val.setTypeface(Typeface.DEFAULT_BOLD);
        a4.addView(val, lp(0, -2, 1));
        a4.addView(button("+.5", v -> setA4(s.a4 + 0.5f)));
        a4.addView(button("+1", v -> setA4(s.a4 + 1)), margins(lp(-2, -2, 0), 6, 0, 0, 0));
        settingsBox.addView(a4, margins(lp(-1, -2, 0), 0, 0, 0, 6));
        LinearLayout presets = new LinearLayout(this);
        float[] ps = {415, 432, 440, 442, 443, 466};
        for (int i = 0; i < ps.length; i++) {
            final float f = ps[i];
            TextView b = button(fmtA4(f), v -> setA4(f));
            b.setTextSize(13);
            if (Math.abs(s.a4 - f) < 0.05f) b.setTextColor(ACCENT);
            presets.addView(b, margins(lp(0, -2, 1), i == 0 ? 0 : 4, 0, 0, 0));
        }
        settingsBox.addView(presets, margins(lp(-1, -2, 0), 0, 0, 0, 6));
        row("Calibrate to an instrument", "Play an A", v -> startCalibration());

        section("Tuning system");
        row("Temperament", Music.TEMPERAMENTS[s.temperament], v -> choose("Temperament", Music.TEMPERAMENTS, s.temperament, i -> {
            s.temperament = i;
            applySettings(true);
            buildSettings();
        }));
        if (s.temperament > 0) {
            String[] roots = new String[12];
            for (int i = 0; i < 12; i++) roots[i] = Music.pcName(i, s.notation);
            row("Temperament key", roots[s.root], v -> choose("Key / root", roots, s.root, i -> {
                s.root = i;
                applySettings(true);
                buildSettings();
            }));
            TextView info = text(temperamentInfo(), 12, SUB);
            info.setPadding(px(6), px(2), px(6), px(8));
            settingsBox.addView(info);
        }
        row("Transposition", Music.TRANSPOSE_NAMES[s.transposeIdx], v -> choose("Show notes for", Music.TRANSPOSE_NAMES, s.transposeIdx, i -> {
            s.transposeIdx = i;
            s.transpose = Music.TRANSPOSE[i];
            applySettings(true);
            buildSettings();
        }));
        row("Note names", Music.NOTATIONS[s.notation], v -> choose("Note names", Music.NOTATIONS, s.notation, i -> {
            s.notation = i;
            applySettings(true);
            buildSettings();
        }));

        section("Detection");
        row("In-tune tolerance", Settings.TOL_NAMES[s.tolIdx], v -> choose("In-tune tolerance", Settings.TOL_NAMES, s.tolIdx, i -> {
            s.tolIdx = i;
            applySettings(true);
            buildSettings();
        }));
        row("Mic sensitivity", Settings.SENS_NAMES[s.sensIdx], v -> choose("Mic sensitivity", Settings.SENS_NAMES, s.sensIdx, i -> {
            s.sensIdx = i;
            applySettings(true);
            buildSettings();
        }));
        row("Needle response", Settings.SMOOTH_NAMES[s.smooth], v -> choose("Needle response", Settings.SMOOTH_NAMES, s.smooth, i -> {
            s.smooth = i;
            applySettings(true);
            buildSettings();
        }));

        section("Sound & feel");
        row("Reference tone", Settings.TONE_NAMES[s.toneType], v -> choose("Reference tone", Settings.TONE_NAMES, s.toneType, i -> {
            s.toneType = i;
            applySettings(true);
            buildSettings();
        }));
        row("Tap a string to hear it", s.tapTone ? "On" : "Off", v -> { s.tapTone = !s.tapTone; applySettings(true); buildSettings(); });
        row("Vibrate when in tune", s.haptic ? "On" : "Off", v -> { s.haptic = !s.haptic; applySettings(true); buildSettings(); });
        row("Keep screen on", s.keepOn ? "On" : "Off", v -> { s.keepOn = !s.keepOn; applySettings(true); buildSettings(); });
        row("Play reference A", fmtA4(s.a4) + " Hz", v -> tone.pluck(s.a4, 3f));

        TextView about = text("Tune Lab listens through the microphone only while it is open; nothing is recorded or sent anywhere. "
                + "Pitch is found with the YIN algorithm (accurate to about ±1 cent on a steady tone).", 12, SUB);
        about.setPadding(px(6), px(16), px(6), 0);
        settingsBox.addView(about);
    }

    private String temperamentInfo() {
        StringBuilder sb = new StringBuilder("Offsets from equal temperament: ");
        for (int i = 0; i < 12; i++) {
            int pc = Music.mod12(s.root + i);
            if (i > 0) sb.append("  ");
            sb.append(Music.pcName(pc, s.notation)).append(" ")
                    .append(Music.signed1(Music.tempOffset(s.temperament, s.root, pc)));
        }
        return sb.toString();
    }

    private void setA4(float f) {
        s.a4 = Math.max(400f, Math.min(480f, Math.round(f * 10) / 10f));
        applySettings(true);
        buildSettings();
    }

    private void startCalibration() {
        if (!micGranted) { requestMic(); return; }
        calib.clear();
        calibrating = true;
        calibDialog = new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Calibrate A4")
                .setMessage("Play and hold any A on your piano, organ or tuning fork. Tune Lab will match its reference pitch to it.")
                .setNegativeButton("Cancel", (d, w) -> calibrating = false)
                .setOnCancelListener(d -> calibrating = false)
                .show();
    }

    private void collectCalibration(double freq) {
        calib.add(freq);
        if (calib.size() < 30) return;
        calibrating = false;
        if (calibDialog != null) { try { calibDialog.dismiss(); } catch (Exception ignored) { } calibDialog = null; }
        double[] v = new double[calib.size()];
        for (int i = 0; i < v.length; i++) v[i] = calib.get(i);
        Arrays.sort(v);
        double f = v[v.length / 2];
        double m = 69 + 12 * Math.log(f / 440.0) / Math.log(2);
        int mi = (int) Math.round(m);
        if (Music.mod12(mi) != 9) {
            toast("That sounded like " + Music.pcName(mi, s.notation) + ", not an A. Try again.");
            return;
        }
        double a4 = f * Math.pow(2, (69 - mi) / 12.0);
        if (a4 < 400 || a4 > 480) { toast("Out of range (400–480 Hz)"); return; }
        s.a4 = (float) (Math.round(a4 * 10) / 10.0);
        applySettings(true);
        if (page == 3) buildSettings();
        toast("A4 set to " + fmtA4(s.a4) + " Hz");
    }

    // ---------------------------------------------------------------- lifecycle & permission

    private void requestMic() {
        askedMic = true;
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
    }

    @Override
    protected void onResume() {
        super.onResume();
        micGranted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        if (micGranted) {
            audioError = false;
            audio.start();
        } else {
            tuner.setNoSignal("Microphone access needed · tap here");
            if (!askedMic) requestMic();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        audio.stop();
        if (current != null) toggleRecord();
        if (droneOn) { droneOn = false; updateDrone(); }
        tone.shutdown();
        calibrating = false;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_MIC) return;
        micGranted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (micGranted) {
            audioError = false;
            audio.start();
            tuner.setNoSignal("Play a note");
        } else {
            tuner.setNoSignal("Microphone access needed · tap here");
        }
    }
}
