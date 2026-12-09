package com.dailyapps.noiselog;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Vibrator;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements Meter.Listener {
    private static final int REQ_MIC = 7;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private SharedPreferences prefs;
    private float dp;
    private FrameLayout content;
    private final TextView[] tabViews = new TextView[4];
    private int tab = 0;
    private Session detail;

    // settings
    private float calib = 105f;
    private int weighting = 0; // 0 = A, 1 = Z
    private boolean slow = false;
    private boolean alertOn = false;
    private int alertDb = 85;

    // live state
    private Meter meter;
    private boolean listening;
    private int warm;
    private double msF = -1;
    private double lastDbfs = -100;
    private double fastDb;
    private double totalMs, totalSecs, secMs, secMsA, secT;
    private double lMax, lMin = 999, lPeak;
    private double dose;
    private float[] liveSeries = new float[600];
    private int liveN;
    private long startedAt;
    private long lastBuzz;
    private final List<Session> sessions = new ArrayList<>();

    // meter tab views
    private GaugeView gauge;
    private ChartView chart;
    private TextView tvLeq, tvMax, tvMin, tvPeak, btnStart, btnSave, btnWeight, btnTime, tvInfo;

    // dose tab views
    private TextView tvDose, tvDoseSub, tvNow;
    private HBar doseBar;
    private BarsView daysView;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences("noiselog", MODE_PRIVATE);
        calib = prefs.getFloat("calib", 105f);
        weighting = prefs.getInt("weighting", 0);
        slow = prefs.getBoolean("slow", false);
        alertOn = prefs.getBoolean("alertOn", false);
        alertDb = prefs.getInt("alertDb", 85);
        loadSessions();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Lv.BG);

        TextView title = text("Noise Log", 20, Lv.TEXT, true);
        title.setPadding(dp(16), dp(14), dp(16), dp(8));
        root.addView(title, new LinearLayout.LayoutParams(MATCH, WRAP));

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(MATCH, 0, 1f));

        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(Lv.CARD);
        String[] names = {"Meter", "Dose", "Log", "Guide"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView t = text(names[i], 14, Lv.MUTED, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(14), 0, dp(14));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showTab(idx);
                }
            });
            tabViews[i] = t;
            bar.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1f));
        }
        root.addView(bar, new LinearLayout.LayoutParams(MATCH, WRAP));
        setContentView(root);
        showTab(0);
    }

    // ---------- helpers ----------

    private int dp(int v) {
        return (int) (v * dp + 0.5f);
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(rounded(Lv.CARD, 12));
        l.setPadding(dp(14), dp(12), dp(14), dp(12));
        return l;
    }

    private TextView pill(String label, int color, final Runnable action) {
        TextView t = text(label, 15, 0xFF0F1318, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(rounded(color, 24));
        t.setPadding(dp(12), dp(13), dp(12), dp(13));
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        return t;
    }

    private LinearLayout.LayoutParams weight(int marginDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1f);
        p.setMargins(dp(marginDp), 0, dp(marginDp), 0);
        return p;
    }

    private LinearLayout.LayoutParams full(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.topMargin = dp(topDp);
        return p;
    }

    private ScrollView scroller(LinearLayout col) {
        ScrollView sv = new ScrollView(this);
        col.setPadding(dp(12), dp(4), dp(12), dp(16));
        sv.addView(col, new ScrollView.LayoutParams(MATCH, WRAP));
        return sv;
    }

    private LinearLayout statBox(String label, TextView value) {
        LinearLayout c = card();
        c.setPadding(dp(8), dp(10), dp(8), dp(10));
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView l = text(label, 11, Lv.MUTED, true);
        l.setGravity(Gravity.CENTER);
        value.setTextSize(19);
        value.setTextColor(Lv.TEXT);
        value.setTypeface(Typeface.DEFAULT_BOLD);
        value.setGravity(Gravity.CENTER);
        value.setText("--");
        c.addView(l, new LinearLayout.LayoutParams(MATCH, WRAP));
        c.addView(value, new LinearLayout.LayoutParams(MATCH, WRAP));
        return c;
    }

    private String fmtDate(long t) {
        return new SimpleDateFormat("EEE d MMM, HH:mm", Locale.getDefault()).format(new Date(t));
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    // ---------- tabs ----------

    private void showTab(int t) {
        tab = t;
        detail = null;
        for (int i = 0; i < 4; i++) {
            tabViews[i].setTextColor(i == t ? Lv.ACCENT : Lv.MUTED);
        }
        content.removeAllViews();
        gauge = null;
        chart = null;
        tvDose = null;
        tvNow = null;
        View v;
        if (t == 0) v = buildMeter();
        else if (t == 1) v = buildDose();
        else if (t == 2) v = buildLog();
        else v = buildGuide();
        content.addView(v, new FrameLayout.LayoutParams(MATCH, MATCH));
        updateLive();
    }

    @Override
    public void onBackPressed() {
        if (detail != null) showTab(2);
        else super.onBackPressed();
    }

    // ---------- meter tab ----------

    private View buildMeter() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        gauge = new GaugeView(this);
        col.addView(gauge, new LinearLayout.LayoutParams(MATCH, dp(250)));

        LinearLayout stats = new LinearLayout(this);
        tvLeq = new TextView(this);
        tvMax = new TextView(this);
        tvMin = new TextView(this);
        tvPeak = new TextView(this);
        stats.addView(statBox("LEQ avg", tvLeq), weight(3));
        stats.addView(statBox("MAX", tvMax), weight(3));
        stats.addView(statBox("MIN", tvMin), weight(3));
        stats.addView(statBox("PEAK", tvPeak), weight(3));
        col.addView(stats, full(0));

        TextView ct = text("Last 2 minutes, one point per second", 12, Lv.MUTED, false);
        col.addView(ct, full(14));
        chart = new ChartView(this, false);
        chart.setWindow(120);
        col.addView(chart, new LinearLayout.LayoutParams(MATCH, dp(150)));

        LinearLayout toggles = new LinearLayout(this);
        btnWeight = pill("", 0xFF2F3A4A, new Runnable() {
            @Override
            public void run() {
                weighting = 1 - weighting;
                prefs.edit().putInt("weighting", weighting).apply();
                msF = -1;
                updateLive();
            }
        });
        btnTime = pill("", 0xFF2F3A4A, new Runnable() {
            @Override
            public void run() {
                slow = !slow;
                prefs.edit().putBoolean("slow", slow).apply();
                updateLive();
            }
        });
        TextView btnSet = pill("Settings", 0xFF2F3A4A, new Runnable() {
            @Override
            public void run() {
                showSettings();
            }
        });
        btnWeight.setTextColor(Lv.TEXT);
        btnTime.setTextColor(Lv.TEXT);
        btnSet.setTextColor(Lv.TEXT);
        toggles.addView(btnWeight, weight(3));
        toggles.addView(btnTime, weight(3));
        toggles.addView(btnSet, weight(3));
        col.addView(toggles, full(14));

        LinearLayout actions = new LinearLayout(this);
        btnStart = pill("Start", 0xFF3DDC84, new Runnable() {
            @Override
            public void run() {
                if (listening) stopListening();
                else startListening();
                updateLive();
            }
        });
        btnSave = pill("Save", Lv.ACCENT, new Runnable() {
            @Override
            public void run() {
                promptSave();
            }
        });
        TextView btnReset = pill("Reset", 0xFFFF8A3D, new Runnable() {
            @Override
            public void run() {
                resetLive();
                updateLive();
            }
        });
        actions.addView(btnStart, weight(3));
        actions.addView(btnSave, weight(3));
        actions.addView(btnReset, weight(3));
        col.addView(actions, full(10));

        tvInfo = text("", 12, Lv.MUTED, false);
        col.addView(tvInfo, full(12));
        return scroller(col);
    }

    private void updateLive() {
        if (tab == 0 && gauge != null) {
            boolean has = totalSecs > 0.2;
            String unit = weighting == 0 ? "dB(A)" : "dB(Z) flat";
            String label = has ? Lv.describe(fastDb) : (listening ? "Listening..." : "Tap Start");
            gauge.set(has ? fastDb : 30, unit, label, has);
            double leq = leqNow();
            tvLeq.setText(has ? Lv.f1(leq) : "--");
            tvMax.setText(has ? Lv.f1(lMax) : "--");
            tvMin.setText(has && lMin < 900 ? Lv.f1(lMin) : "--");
            tvPeak.setText(has ? Lv.f1(lPeak) : "--");
            chart.setData(liveSeries, liveN);
            btnStart.setText(listening ? "Stop" : (has ? "Resume" : "Start"));
            btnStart.setBackground(rounded(listening ? 0xFFFF4D4D : 0xFF3DDC84, 24));
            btnSave.setAlpha(totalSecs >= 2 ? 1f : 0.4f);
            btnWeight.setText(weighting == 0 ? "A-weighted" : "Z (flat)");
            btnTime.setText(slow ? "Slow (1 s)" : "Fast (125 ms)");
            tvInfo.setText((has ? "Measuring for " + Lv.dur(totalSecs) + ". " : "")
                    + "Calibration offset " + Lv.f1(calib) + " dB"
                    + (alertOn ? ", buzz above " + alertDb + " dB." : ".")
                    + " Phone microphones are not certified meters: calibrate against a reference for accuracy.");
        }
        if (tab == 1 && tvDose != null) updateDose();
    }

    private double leqNow() {
        if (totalSecs <= 0) return 0;
        return toDb(totalMs / totalSecs);
    }

    private double toDb(double ms) {
        return 10 * Math.log10(Math.max(ms, 1e-14)) + calib;
    }

    // ---------- listening ----------

    private void startListening() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        if (listening) return;
        meter = new Meter(this);
        warm = 3;
        msF = -1;
        secMs = 0;
        secMsA = 0;
        secT = 0;
        if (startedAt == 0) startedAt = System.currentTimeMillis();
        listening = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        meter.start();
    }

    private void stopListening() {
        listening = false;
        if (meter != null) meter.stop();
        meter = null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (code == REQ_MIC) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                startListening();
                updateLive();
            } else {
                toast("Microphone permission is needed to measure sound");
            }
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (listening) {
            stopListening();
            updateLive();
        }
    }

    @Override
    public void onError(String message) {
        stopListening();
        toast(message);
        updateLive();
    }

    @Override
    public void onBlock(double msA, double msZ, double peak, double seconds) {
        if (!listening) return;
        if (warm > 0) {
            warm--;
            return;
        }
        double ms = weighting == 0 ? msA : msZ;
        if (msF < 0) msF = ms;
        else {
            double tau = slow ? 1.0 : 0.125;
            msF += (1 - Math.exp(-seconds / tau)) * (ms - msF);
        }
        lastDbfs = 10 * Math.log10(Math.max(msF, 1e-14));
        fastDb = lastDbfs + calib;
        double pk = 20 * Math.log10(Math.max(peak, 1e-7)) + calib;
        if (pk > lPeak) lPeak = pk;
        if (totalSecs > 0.5) {
            if (fastDb > lMax) lMax = fastDb;
            if (fastDb < lMin) lMin = fastDb;
        } else if (fastDb > lMax) {
            lMax = fastDb;
        }
        totalMs += ms * seconds;
        totalSecs += seconds;
        secMs += ms * seconds;
        secMsA += msA * seconds;
        secT += seconds;
        if (secT >= 1.0) {
            float lvl = (float) toDb(secMs / secT);
            double lvlA = toDb(secMsA / secT);
            dose += Lv.doseFor(lvlA, secT);
            if (liveN >= liveSeries.length) liveSeries = Arrays.copyOf(liveSeries, liveSeries.length * 2);
            liveSeries[liveN++] = lvl;
            secMs = 0;
            secMsA = 0;
            secT = 0;
        }
        if (alertOn && fastDb >= alertDb) {
            long now = System.currentTimeMillis();
            if (now - lastBuzz > 1500) {
                lastBuzz = now;
                Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                if (v != null) v.vibrate(200);
            }
        }
        updateLive();
    }

    private void resetLive() {
        msF = -1;
        fastDb = 0;
        totalMs = 0;
        totalSecs = 0;
        secMs = 0;
        secMsA = 0;
        secT = 0;
        lMax = 0;
        lMin = 999;
        lPeak = 0;
        dose = 0;
        liveN = 0;
        startedAt = listening ? System.currentTimeMillis() : 0;
    }

    // ---------- settings ----------

    private void showSettings() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(8), dp(20), dp(0));

        final TextView calText = text("Calibration offset: " + Lv.f1(calib) + " dB", 14, Lv.TEXT, true);
        col.addView(calText);
        final float[] newCal = {calib};
        final SeekBar cal = new SeekBar(this);
        cal.setMax(700);
        cal.setProgress(Math.round((calib - 60f) * 10f));
        cal.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                newCal[0] = 60f + p / 10f;
                calText.setText("Calibration offset: " + Lv.f1(newCal[0]) + " dB");
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        col.addView(cal);

        TextView help = text("Match a reference meter: start measuring a steady sound, type what the "
                + "reference meter reads, then tap Match.", 12, Lv.MUTED, false);
        col.addView(help, full(8));
        LinearLayout row = new LinearLayout(this);
        final EditText ref = new EditText(this);
        ref.setHint("Reference dB");
        ref.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        row.addView(ref, new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView match = text("Match", 15, Lv.ACCENT, true);
        match.setPadding(dp(16), dp(10), dp(8), dp(10));
        match.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!listening || msF < 0) {
                    toast("Start measuring first");
                    return;
                }
                try {
                    float r = Float.parseFloat(ref.getText().toString().trim());
                    float c = (float) (r - lastDbfs);
                    c = Math.max(60f, Math.min(130f, c));
                    newCal[0] = c;
                    cal.setProgress(Math.round((c - 60f) * 10f));
                } catch (Exception e) {
                    toast("Enter a number");
                }
            }
        });
        row.addView(match);
        col.addView(row, full(4));

        final CheckBox alert = new CheckBox(this);
        alert.setText("Buzz when louder than the level below");
        alert.setChecked(alertOn);
        alert.setTextColor(Lv.TEXT);
        col.addView(alert, full(12));
        final int[] newAlert = {alertDb};
        final TextView alText = text("Alert level: " + alertDb + " dB", 14, Lv.TEXT, true);
        col.addView(alText);
        SeekBar al = new SeekBar(this);
        al.setMax(60);
        al.setProgress(alertDb - 60);
        al.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                newAlert[0] = 60 + p;
                alText.setText("Alert level: " + newAlert[0] + " dB");
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        col.addView(al);

        AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert);
        b.setTitle("Settings");
        b.setView(col);
        b.setPositiveButton("Save", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                calib = newCal[0];
                alertOn = alert.isChecked();
                alertDb = newAlert[0];
                prefs.edit().putFloat("calib", calib).putBoolean("alertOn", alertOn)
                        .putInt("alertDb", alertDb).apply();
                updateLive();
            }
        });
        b.setNeutralButton("Defaults", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                calib = 105f;
                prefs.edit().putFloat("calib", calib).apply();
                updateLive();
            }
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    // ---------- saving ----------

    private void promptSave() {
        if (totalSecs < 2) {
            toast("Measure for a few seconds first");
            return;
        }
        final EditText name = new EditText(this);
        name.setText("Session " + new SimpleDateFormat("d MMM HH:mm", Locale.getDefault()).format(new Date()));
        name.setSelectAllOnFocus(true);
        AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert);
        b.setTitle("Save session");
        b.setView(name);
        b.setPositiveButton("Save", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                saveSession(name.getText().toString());
            }
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    private void saveSession(String name) {
        Session s = new Session();
        s.start = startedAt > 0 ? startedAt : System.currentTimeMillis();
        s.dur = (int) Math.round(totalSecs);
        s.leq = (float) leqNow();
        s.lmax = (float) lMax;
        s.lmin = (float) (lMin < 900 ? lMin : leqNow());
        s.lpeak = (float) lPeak;
        s.dose = (float) dose;
        s.name = Session.clean(name).length() == 0 ? "Session" : Session.clean(name);
        int target = Math.min(liveN, 240);
        float[] out = new float[target];
        for (int i = 0; i < target; i++) {
            int a = (int) ((long) i * liveN / target);
            int e = Math.max(a + 1, (int) ((long) (i + 1) * liveN / target));
            float sum = 0;
            for (int k = a; k < e && k < liveN; k++) sum += liveSeries[k];
            out[i] = sum / (e - a);
        }
        s.series = out;
        sessions.add(0, s);
        persistSessions();
        resetLive();
        toast("Saved to Log");
        updateLive();
    }

    private void loadSessions() {
        sessions.clear();
        String all = prefs.getString("sessions", "");
        if (all.length() == 0) return;
        for (String line : all.split("\n")) {
            Session s = Session.decode(line);
            if (s != null) sessions.add(s);
        }
    }

    private void persistSessions() {
        StringBuilder sb = new StringBuilder();
        for (Session s : sessions) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(s.encode());
        }
        prefs.edit().putString("sessions", sb.toString()).apply();
    }

    // ---------- dose tab ----------

    private View buildDose() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout c1 = card();
        c1.addView(text("Today's noise dose", 13, Lv.MUTED, true));
        tvDose = text("0%", 44, Lv.TEXT, true);
        c1.addView(tvDose);
        doseBar = new HBar(this);
        c1.addView(doseBar, new LinearLayout.LayoutParams(MATCH, dp(32)));
        tvDoseSub = text("", 13, Lv.MUTED, false);
        c1.addView(tvDoseSub, full(6));
        col.addView(c1, full(8));

        LinearLayout c2 = card();
        c2.addView(text("At the current level", 13, Lv.MUTED, true));
        tvNow = text("", 16, Lv.TEXT, false);
        c2.addView(tvNow, full(4));
        col.addView(c2, full(10));

        LinearLayout c3 = card();
        c3.addView(text("Last 7 days", 13, Lv.MUTED, true));
        daysView = new BarsView(this);
        c3.addView(daysView, new LinearLayout.LayoutParams(MATCH, dp(170)));
        col.addView(c3, full(10));

        TextView note = text("Dose follows the NIOSH recommendation: 100% is 8 hours at 85 dB(A), "
                + "and every 3 dB louder halves the safe time. Sound below 80 dB(A) does not count. "
                + "Only time you measured and saved here is included, so this is a guide for noisy "
                + "places, not a medical assessment.", 12, Lv.MUTED, false);
        col.addView(note, full(12));
        return scroller(col);
    }

    private long dayStart(long t, int plusDays) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_YEAR, plusDays);
        return c.getTimeInMillis();
    }

    private void updateDose() {
        long now = System.currentTimeMillis();
        double[] vals = new double[7];
        String[] labels = new String[7];
        SimpleDateFormat fmt = new SimpleDateFormat("EEE", Locale.getDefault());
        long today = dayStart(now, 0);
        for (int k = 0; k < 7; k++) {
            long ds = dayStart(now, -(6 - k));
            labels[k] = k == 6 ? "Today" : fmt.format(new Date(ds));
            for (Session s : sessions) {
                if (dayStart(s.start, 0) == ds) vals[k] += s.dose;
            }
        }
        vals[6] += dose;
        double pct = vals[6];
        tvDose.setText(Math.round(pct) + "%");
        tvDose.setTextColor(pct < 50 ? 0xFF3DDC84 : (pct < 100 ? 0xFFFFC857 : 0xFFFF4D4D));
        doseBar.set(pct);
        double used = 0;
        for (Session s : sessions) if (dayStart(s.start, 0) == today) used += s.dur;
        used += totalSecs;
        tvDoseSub.setText(pct >= 100
                ? "You have used up the recommended daily limit. Give your ears a rest."
                : "Measured today: " + Lv.dur(used) + ". The line marks 100% of the recommended daily limit.");
        if (listening && totalSecs > 1) {
            if (fastDb < 80) {
                tvNow.setText(Lv.f1(fastDb) + " dB: below 80 dB(A), no dose building up.");
            } else {
                tvNow.setText(Lv.f1(fastDb) + " dB: the full daily limit would be used in "
                        + Lv.dur(Lv.safeSeconds(fastDb)) + ".");
            }
        } else {
            tvNow.setText("Start the meter to see how long you can stay at the current level.");
        }
        daysView.set(vals, labels);
    }

    // ---------- log tab ----------

    private View buildLog() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        if (sessions.isEmpty()) {
            TextView t = text("No saved sessions yet.\nMeasure a place on the Meter tab, then tap Save.",
                    15, Lv.MUTED, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(60), 0, 0);
            col.addView(t, new LinearLayout.LayoutParams(MATCH, WRAP));
            return scroller(col);
        }
        for (final Session s : sessions) {
            LinearLayout c = card();
            c.addView(text(s.name, 16, Lv.TEXT, true));
            c.addView(text(fmtDate(s.start) + "  -  " + Lv.dur(s.dur), 12, Lv.MUTED, false));
            ChartView mini = new ChartView(this, true);
            mini.setData(s.series, s.series.length);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(MATCH, dp(60));
            mp.topMargin = dp(6);
            c.addView(mini, mp);
            TextView stats = text("Leq " + Lv.f1(s.leq) + "   Max " + Lv.f1(s.lmax)
                    + "   Dose " + Math.round(s.dose) + "%", 13, Lv.color(s.leq), true);
            c.addView(stats, full(6));
            c.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showDetail(s);
                }
            });
            col.addView(c, full(10));
        }
        return scroller(col);
    }

    private void showDetail(final Session s) {
        detail = s;
        content.removeAllViews();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(s.name, 20, Lv.TEXT, true));
        col.addView(text(fmtDate(s.start) + "  -  " + Lv.dur(s.dur), 13, Lv.MUTED, false));

        ChartView ch = new ChartView(this, false);
        ch.setData(s.series, s.series.length);
        col.addView(ch, new LinearLayout.LayoutParams(MATCH, dp(200)));
        TextView hint = text("Touch the chart to read a level. Dashed line: 85 dB.", 11, Lv.MUTED, false);
        col.addView(hint, full(4));

        LinearLayout c = card();
        c.addView(text("Average (Leq): " + Lv.f1(s.leq) + " dB  -  " + Lv.describe(s.leq), 15, Lv.color(s.leq), true));
        c.addView(text("Loudest: " + Lv.f1(s.lmax) + " dB    Quietest: " + Lv.f1(s.lmin) + " dB", 14, Lv.TEXT, false), full(4));
        c.addView(text("Peak: " + Lv.f1(s.lpeak) + " dB", 14, Lv.TEXT, false), full(2));
        c.addView(text("Noise dose: " + Lv.f1(s.dose) + "% of the daily limit", 14, Lv.TEXT, false), full(2));
        col.addView(c, full(12));

        LinearLayout row = new LinearLayout(this);
        TextView rename = pill("Rename", Lv.ACCENT, new Runnable() {
            @Override
            public void run() {
                promptRename(s);
            }
        });
        TextView share = pill("Share CSV", 0xFF3DDC84, new Runnable() {
            @Override
            public void run() {
                shareSession(s);
            }
        });
        TextView del = pill("Delete", 0xFFFF4D4D, new Runnable() {
            @Override
            public void run() {
                confirmDelete(s);
            }
        });
        row.addView(rename, weight(3));
        row.addView(share, weight(3));
        row.addView(del, weight(3));
        col.addView(row, full(12));
        TextView back = pill("Back to Log", 0xFF2F3A4A, new Runnable() {
            @Override
            public void run() {
                showTab(2);
            }
        });
        back.setTextColor(Lv.TEXT);
        col.addView(back, full(10));
        content.addView(scroller(col), new FrameLayout.LayoutParams(MATCH, MATCH));
    }

    private void promptRename(final Session s) {
        final EditText name = new EditText(this);
        name.setText(s.name);
        AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert);
        b.setTitle("Rename session");
        b.setView(name);
        b.setPositiveButton("OK", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                String n = Session.clean(name.getText().toString());
                if (n.length() > 0) s.name = n;
                persistSessions();
                showDetail(s);
            }
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    private void confirmDelete(final Session s) {
        AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert);
        b.setTitle("Delete this session?");
        b.setPositiveButton("Delete", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) {
                sessions.remove(s);
                persistSessions();
                showTab(2);
            }
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    private void shareSession(Session s) {
        StringBuilder sb = new StringBuilder();
        sb.append("Noise Log: ").append(s.name).append('\n');
        sb.append(fmtDate(s.start)).append(", ").append(Lv.dur(s.dur)).append('\n');
        sb.append("Leq ").append(Lv.f1(s.leq)).append(" dB, max ").append(Lv.f1(s.lmax))
                .append(" dB, min ").append(Lv.f1(s.lmin)).append(" dB, dose ")
                .append(Lv.f1(s.dose)).append("%\n\nposition,dB\n");
        for (int i = 0; i < s.series.length; i++) {
            sb.append(i).append(',').append(Lv.f1(s.series[i])).append('\n');
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "Noise Log: " + s.name);
        i.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(i, "Share session"));
    }

    // ---------- guide tab ----------

    private View buildGuide() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout c1 = card();
        c1.addView(text("How loud is it?", 16, Lv.TEXT, true));
        String[][] rows = {
                {"20", "Rustling leaves, whisper"},
                {"30", "Quiet bedroom at night"},
                {"40", "Library, quiet suburb"},
                {"50", "Refrigerator hum, light rain"},
                {"60", "Normal conversation"},
                {"70", "Busy restaurant, vacuum cleaner"},
                {"80", "Heavy traffic, alarm clock"},
                {"90", "Lawn mower, subway train"},
                {"100", "Motorbike, nightclub"},
                {"110", "Chainsaw, rock concert"},
                {"120", "Ambulance siren up close"},
                {"140", "Jet engine, fireworks at arm's length"},
        };
        for (String[] r : rows) {
            LinearLayout line = new LinearLayout(this);
            TextView db = text(r[0] + " dB", 14, Lv.color(Double.parseDouble(r[0])), true);
            line.addView(db, new LinearLayout.LayoutParams(dp(70), WRAP));
            line.addView(text(r[1], 14, Lv.TEXT, false), new LinearLayout.LayoutParams(0, WRAP, 1f));
            c1.addView(line, full(8));
        }
        col.addView(c1, full(8));

        LinearLayout c2 = card();
        c2.addView(text("Safe listening time per day", 16, Lv.TEXT, true));
        int[] levels = {85, 88, 91, 94, 97, 100, 103, 106, 109, 112, 115};
        for (int lv : levels) {
            LinearLayout line = new LinearLayout(this);
            line.addView(text(lv + " dB(A)", 14, Lv.color(lv), true), new LinearLayout.LayoutParams(dp(90), WRAP));
            line.addView(text(Lv.dur(Lv.safeSeconds(lv)), 14, Lv.TEXT, false), new LinearLayout.LayoutParams(0, WRAP, 1f));
            c2.addView(line, full(8));
        }
        col.addView(c2, full(10));

        TextView tips = text("Tips\n"
                + "- Hold the phone still, microphone pointing at the noise, and keep fingers off the mic hole.\n"
                + "- A-weighting follows how the ear hears quiet and loud sounds; use Z (flat) for rumble and bass.\n"
                + "- Leq is the steady level with the same energy as everything you measured.\n"
                + "- Phone microphones flatten out above roughly 100 to 110 dB, so very loud readings are only estimates.\n"
                + "- Calibrate once against a reference meter in Settings, and the offset is remembered.",
                13, Lv.MUTED, false);
        col.addView(tips, full(12));
        return scroller(col);
    }
}
