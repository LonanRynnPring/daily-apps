package com.dailyapps.barolog;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity implements SensorEventListener {
    static final int BG = 0xFF0E1726, CARD = 0xFF182438, ACC = 0xFF4FC3F7, TXT = 0xFFE8EEF7, DIM = 0xFF8FA3BF;
    static final int GOOD = 0xFF66BB6A, WARN = 0xFFFFB74D, BAD = 0xFFEF5350;

    SensorManager sm;
    Sensor pressure;
    final Handler handler = new Handler(Looper.getMainLooper());
    final Random rnd = new Random();
    float dens;

    // live readings
    double smoothP = 0, altP = 0;
    int readings = 0;
    long lastSampleMin = -1;
    long lastReadingMs = 0;

    // altitude tab state
    double zeroP = 0;
    boolean recording = false;
    long recStart = 0, lastPointMs = 0;
    double anchor = 0, asc = 0, desc = 0, recMax = -1e9, recMin = 1e9;
    final ArrayList<Float> recAlts = new ArrayList<>();

    int tab = 0;
    int rangeIdx = 1;
    FrameLayoutHolder holder;
    LinearLayout content;

    // views refreshed live
    TextView tvBig, tvStation, tvTrend, tvForecast, tvDetail, tvBanner;
    TextView tvRel, tvAbs, tvAsc, tvDesc, tvElapsed, tvFloors, tvRange;
    LineChart chartNow, chartTrend, chartAlt;
    LinearLayout[] tabBtns = new LinearLayout[4];

    static class FrameLayoutHolder {
    }

    final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (Store.demo) {
                long nowMin = System.currentTimeMillis() / 60000L;
                double sec = System.currentTimeMillis() / 1000.0;
                onReading(demoP(nowMin) + 0.35 * Math.sin(sec / 9.0) + (rnd.nextDouble() - 0.5) * 0.03);
            }
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    static double demoP(double min) {
        return 1008.0 + 7.0 * Math.sin(min / 260.0) + 1.5 * Math.sin(min / 37.0) - 0.002 * 0;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dens = getResources().getDisplayMetrics().density;
        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        pressure = sm.getDefaultSensor(Sensor.TYPE_PRESSURE);
        Store.init(this, pressure == null);
        if (Store.demo) {
            long now = System.currentTimeMillis() / 60000L;
            for (long m = now - 1440; m < now; m += 5) Store.hist.add(new double[]{m, demoP(m)});
        }
        zeroP = getSharedPreferences("barolog", MODE_PRIVATE).getFloat("zeroP", 0f);
        if (Store.keepOn) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (pressure != null) sm.registerListener(this, pressure, SensorManager.SENSOR_DELAY_NORMAL);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(0xFF121E31);
        String[] names = {"Now", "Trend", "Altitude", "Walks"};
        String[] icons = {"\u25CE", "\u2248", "\u25B2", "\u2630"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout t = new LinearLayout(this);
            t.setOrientation(LinearLayout.VERTICAL);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(8), 0, dp(8));
            TextView ic = tv(icons[i], 18, DIM, false);
            ic.setGravity(Gravity.CENTER);
            TextView nm = tv(names[i], 12, DIM, false);
            nm.setGravity(Gravity.CENTER);
            t.addView(ic);
            t.addView(nm);
            t.setOnClickListener(v -> showTab(idx));
            tabBtns[i] = t;
            bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        showTab(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (pressure != null) sm.unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        if (e.values != null && e.values.length > 0) onReading(e.values[0]);
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) {
    }

    // ---------------------------------------------------------------- data

    void onReading(double p) {
        if (p < 300 || p > 1100) return;
        long now = System.currentTimeMillis();
        lastReadingMs = now;
        readings++;
        if (smoothP == 0) {
            smoothP = p;
            altP = p;
        } else {
            smoothP += 0.12 * (p - smoothP);
            altP += 0.08 * (p - altP);
        }
        long min = now / 60000L;
        if (readings >= 3 && !Store.demo && (lastSampleMin < 0 || min - lastSampleMin >= 5)) {
            lastSampleMin = min;
            Store.addSample(min, smoothP);
        }
        if (zeroP == 0 && readings >= 3) {
            zeroP = altP;
            getSharedPreferences("barolog", MODE_PRIVATE).edit().putFloat("zeroP", (float) zeroP).apply();
        }
        if (recording && zeroP > 0) {
            double alt = relAlt();
            if (Math.abs(alt - anchor) >= 2.0) {
                if (alt > anchor) asc += alt - anchor;
                else desc += anchor - alt;
                anchor = alt;
            }
            if (alt > recMax) recMax = alt;
            if (alt < recMin) recMin = alt;
            if (now - lastPointMs >= 5000 && recAlts.size() < 6000) {
                lastPointMs = now;
                recAlts.add((float) alt);
            }
        }
    }

    double relAlt() {
        if (zeroP <= 0 || altP <= 0) return 0;
        return Store.altFromPressure(altP, zeroP);
    }

    double nowMin() {
        return System.currentTimeMillis() / 60000L;
    }

    double[][] series(long rangeMin) {
        long now = System.currentTimeMillis() / 60000L;
        ArrayList<double[]> pts = new ArrayList<>();
        for (double[] s : Store.hist) {
            if (now - s[0] <= rangeMin) pts.add(s);
        }
        int step = Math.max(1, pts.size() / 300);
        ArrayList<Double> xl = new ArrayList<>(), yl = new ArrayList<>();
        for (int i = 0; i < pts.size(); i += step) {
            xl.add(pts.get(i)[0] * 60000.0);
            yl.add(Store.pConv(Store.mslp(pts.get(i)[1])));
        }
        if (smoothP > 0 && !pts.isEmpty()) {
            xl.add(System.currentTimeMillis() + 0.0);
            yl.add(Store.pConv(Store.mslp(smoothP)));
        }
        double[] xs = new double[xl.size()], ys = new double[yl.size()];
        for (int i = 0; i < xs.length; i++) {
            xs[i] = xl.get(i);
            ys[i] = yl.get(i);
        }
        return new double[][]{xs, ys};
    }

    String[] forecast(double p, double tr) {
        if (Double.isNaN(tr)) {
            if (p >= 1022) return new String[]{"High pressure", "Settled, fair weather is likely. Keep the app running a few hours to see which way the pressure is heading."};
            if (p >= 1009) return new String[]{"Average pressure", "Not much to say from level alone. Leave the app running for a trend (needs about an hour of readings)."};
            return new String[]{"Low pressure", "Unsettled weather is more likely. Leave the app running for a trend (needs about an hour of readings)."};
        }
        if (tr <= -6) return new String[]{"Storm warning", "Pressure is crashing (" + String.format(Locale.US, "%.1f", tr) + " hPa in 3 h). Expect strong winds and heavy rain soon. Secure loose items and avoid exposed ground."};
        if (tr <= -3) return new String[]{"Deteriorating fast", "Rapid fall: wind and rain are probable within hours, especially if pressure is below 1010 hPa."};
        if (tr <= -1) {
            if (p < 1010) return new String[]{"Rain likely", "Falling steadily from an already low level: cloud thickening, rain or showers likely."};
            return new String[]{"Turning cloudier", "A gentle fall from a decent level: clouding over, fair weather may give way to showers later."};
        }
        if (tr < 1) {
            if (p >= 1022) return new String[]{"Settled and fair", "High and steady: stable, dry weather continues."};
            if (p >= 1009) return new String[]{"Little change", "Steady middling pressure: the weather holds roughly as it is."};
            return new String[]{"Unsettled", "Steady but low: changeable, showery weather persists."};
        }
        if (tr < 3) return new String[]{"Improving", "Pressure is rising: skies clearing and conditions getting better."};
        return new String[]{"Clearing fast", "Rapid rise: clearing, often cooler and breezy, and it may stay gusty for a while."};
    }

    // ---------------------------------------------------------------- ui helpers

    int dp(int v) {
        return (int) (v * dens + 0.5f);
    }

    TextView tv(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(14));
        l.setBackground(g);
        l.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(12), dp(6), dp(12), dp(6));
        l.setLayoutParams(lp);
        return l;
    }

    TextView button(String s, int color, View.OnClickListener cl) {
        TextView t = tv(s, 14, color == ACC || color == GOOD || color == WARN ? 0xFF0E1726 : TXT, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(10));
        t.setBackground(g);
        t.setPadding(dp(14), dp(10), dp(14), dp(10));
        t.setOnClickListener(cl);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(46));
        lp.setMargins(dp(3), dp(4), dp(3), dp(4));
        t.setLayoutParams(lp);
        return t;
    }

    EditText field(String hint, String val) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(val);
        e.setTextColor(TXT);
        e.setHintTextColor(DIM);
        e.setTextSize(16);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        return e;
    }

    LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    void showTab(int t) {
        tab = t;
        tvBig = tvStation = tvTrend = tvForecast = tvDetail = tvBanner = null;
        tvRel = tvAbs = tvAsc = tvDesc = tvElapsed = tvFloors = tvRange = null;
        chartNow = chartTrend = chartAlt = null;
        for (int i = 0; i < 4; i++) {
            int c = i == t ? ACC : DIM;
            for (int k = 0; k < tabBtns[i].getChildCount(); k++) ((TextView) tabBtns[i].getChildAt(k)).setTextColor(c);
        }
        content.removeAllViews();
        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, dp(8), 0, dp(16));
        sv.addView(body, new ViewGroup.LayoutParams(-1, -2));
        content.addView(sv, new LinearLayout.LayoutParams(-1, -1));
        if (Store.demo) {
            LinearLayout bn = card();
            tvBanner = tv("No pressure sensor found on this phone. Showing a simulated demo barometer so you can explore the app.", 12, WARN, false);
            bn.addView(tvBanner);
            body.addView(bn);
        }
        if (t == 0) buildNow(body);
        else if (t == 1) buildTrend(body);
        else if (t == 2) buildAlt(body);
        else buildWalks(body);
        refresh();
    }

    // ---------------------------------------------------------------- Now tab

    void buildNow(LinearLayout body) {
        LinearLayout c = card();
        c.addView(tv("SEA-LEVEL PRESSURE", 11, DIM, true));
        tvBig = tv("--", 52, TXT, true);
        c.addView(tvBig);
        tvStation = tv("", 12, DIM, false);
        c.addView(tvStation);
        tvTrend = tv("", 16, ACC, true);
        tvTrend.setPadding(0, dp(8), 0, 0);
        c.addView(tvTrend);
        body.addView(c);

        LinearLayout f = card();
        f.addView(tv("OUTLOOK", 11, DIM, true));
        tvForecast = tv("", 22, TXT, true);
        f.addView(tvForecast);
        tvDetail = tv("", 13, DIM, false);
        tvDetail.setPadding(0, dp(4), 0, 0);
        f.addView(tvDetail);
        body.addView(f);

        LinearLayout g = card();
        g.addView(tv("LAST 6 HOURS", 11, DIM, true));
        chartNow = new LineChart(this);
        g.addView(chartNow, new LinearLayout.LayoutParams(-1, dp(170)));
        body.addView(g);

        LinearLayout s = card();
        s.addView(tv("CALIBRATE", 11, DIM, true));
        s.addView(tv("A phone only measures pressure where it is. To compare with weather maps it is converted to sea level, so it needs to know your height. Do either one:", 12, DIM, false));
        LinearLayout r1 = row();
        final EditText altE = field("my altitude", Store.altM == 0 ? "" : String.format(Locale.US, "%.0f", Store.aConv(Store.altM)));
        r1.addView(tv("Altitude (" + Store.aName() + ")", 13, TXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
        r1.addView(altE, new LinearLayout.LayoutParams(0, -2, 1f));
        r1.addView(button("Set", ACC, v -> {
            try {
                String txt = altE.getText().toString().trim();
                double a = txt.isEmpty() ? 0 : Double.parseDouble(txt);
                if (Store.aUnit == 1) a = a / 3.28084;
                if (a < -400 || a > 8000) {
                    toast("Altitude should be between -400 m and 8000 m");
                    return;
                }
                Store.altM = a;
                if (smoothP > 0) Store.seaRef = Store.mslp(smoothP);
                Store.saveSettings();
                toast("Altitude saved");
                showTab(0);
            } catch (Exception ex) {
                toast("Enter a number");
            }
        }));
        s.addView(r1);
        LinearLayout r2 = row();
        final EditText refE = field("from a weather report", "");
        r2.addView(tv("Sea level now (hPa)", 13, TXT, false), new LinearLayout.LayoutParams(0, -2, 1f));
        r2.addView(refE, new LinearLayout.LayoutParams(0, -2, 1f));
        r2.addView(button("Match", ACC, v -> {
            try {
                double ref = Double.parseDouble(refE.getText().toString().trim());
                if (ref < 900 || ref > 1090 || smoothP <= 0) {
                    toast("Enter 900-1090 hPa (and wait for a reading)");
                    return;
                }
                Store.altM = Store.altFromPressure(smoothP, ref);
                Store.seaRef = ref;
                Store.saveSettings();
                toast("Your altitude works out at " + String.format(Locale.US, "%.0f", Store.aConv(Store.altM)) + " " + Store.aName());
                showTab(0);
            } catch (Exception ex) {
                toast("Enter a number");
            }
        }));
        s.addView(r2);
        LinearLayout r3 = row();
        r3.addView(button("Pressure unit: " + Store.pName(), CARD + 0x101010, v -> {
            Store.pUnit = (Store.pUnit + 1) % 4;
            Store.saveSettings();
            showTab(0);
        }));
        r3.addView(button("Height: " + Store.aName(), CARD + 0x101010, v -> {
            Store.aUnit = 1 - Store.aUnit;
            Store.saveSettings();
            showTab(0);
        }));
        s.addView(r3);
        LinearLayout r4 = row();
        r4.addView(button(Store.keepOn ? "Keep screen on: ON" : "Keep screen on: off", Store.keepOn ? GOOD : CARD + 0x101010, v -> {
            Store.keepOn = !Store.keepOn;
            Store.saveSettings();
            if (Store.keepOn) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            showTab(0);
        }));
        s.addView(r4);
        s.addView(tv("Tip: the app only logs while it is open. Leave it running on a charger on a windowsill, or with the screen kept on, to build a proper weather record. Carrying the phone up or down stairs changes the reading, so keep it at one height for forecasting.", 12, DIM, false));
        body.addView(s);
    }

    // ---------------------------------------------------------------- Trend tab

    static final String[] RANGE_NAMES = {"6 h", "24 h", "3 days", "7 days"};
    static final long[] RANGE_MIN = {360, 1440, 4320, 10080};

    void buildTrend(LinearLayout body) {
        LinearLayout c = card();
        LinearLayout chips = row();
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView b = button(RANGE_NAMES[i], idx == rangeIdx ? ACC : CARD + 0x101010, v -> {
                rangeIdx = idx;
                showTab(1);
            });
            chips.addView(b);
        }
        c.addView(chips);
        chartTrend = new LineChart(this);
        c.addView(chartTrend, new LinearLayout.LayoutParams(-1, dp(240)));
        c.addView(tv("Touch the chart to read a value.", 11, DIM, false));
        body.addView(c);

        LinearLayout st = card();
        st.addView(tv("SUMMARY", 11, DIM, true));
        tvRange = tv("", 14, TXT, false);
        st.addView(tvRange);
        body.addView(st);

        LinearLayout ac = card();
        LinearLayout r = row();
        r.addView(button("Share CSV", ACC, v -> shareCsv()));
        r.addView(button("Clear history", BAD, v -> new AlertDialog.Builder(this)
                .setTitle("Clear pressure history?")
                .setMessage("This deletes all logged readings.")
                .setPositiveButton("Clear", (d, w) -> {
                    Store.clearHist();
                    lastSampleMin = -1;
                    showTab(1);
                })
                .setNegativeButton("Cancel", null).show()));
        ac.addView(r);
        ac.addView(tv("Rules of thumb: a fall of 1-3 hPa in three hours means weather is turning; more than 6 hPa means a storm. A rise brings clearing.", 12, DIM, false));
        body.addView(ac);
    }

    void shareCsv() {
        StringBuilder sb = new StringBuilder("time,station_hPa,sea_level_hPa\n");
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        for (double[] s : Store.hist) {
            sb.append(f.format(new Date((long) (s[0] * 60000.0)))).append(',')
                    .append(String.format(Locale.US, "%.2f", s[1])).append(',')
                    .append(String.format(Locale.US, "%.2f", Store.mslp(s[1]))).append('\n');
        }
        share(sb.toString(), "Baro Log pressure history");
    }

    void share(String text, String subject) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, text);
        i.putExtra(Intent.EXTRA_SUBJECT, subject);
        startActivity(Intent.createChooser(i, "Share"));
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    // ---------------------------------------------------------------- Altitude tab

    void buildAlt(LinearLayout body) {
        LinearLayout c = card();
        c.addView(tv("HEIGHT CHANGE FROM ZERO POINT", 11, DIM, true));
        tvRel = tv("--", 48, TXT, true);
        c.addView(tvRel);
        tvAbs = tv("", 13, DIM, false);
        c.addView(tvAbs);
        LinearLayout r = row();
        r.addView(button("Set zero here", ACC, v -> {
            if (altP > 0) {
                zeroP = altP;
                getSharedPreferences("barolog", MODE_PRIVATE).edit().putFloat("zeroP", (float) zeroP).apply();
                anchor = 0;
                toast("Zero set");
            }
        }));
        r.addView(button(recording ? "Stop walk" : "Start walk", recording ? BAD : GOOD, v -> {
            if (recording) stopWalk();
            else startWalk();
        }));
        c.addView(r);
        body.addView(c);

        LinearLayout s = card();
        s.addView(tv("THIS WALK", 11, DIM, true));
        tvElapsed = tv("", 14, TXT, false);
        tvAsc = tv("", 20, GOOD, true);
        tvDesc = tv("", 20, WARN, true);
        tvFloors = tv("", 13, DIM, false);
        s.addView(tvElapsed);
        s.addView(tvAsc);
        s.addView(tvDesc);
        s.addView(tvFloors);
        body.addView(s);

        LinearLayout g = card();
        g.addView(tv("PROFILE", 11, DIM, true));
        chartAlt = new LineChart(this);
        chartAlt.setLineColor(GOOD);
        g.addView(chartAlt, new LinearLayout.LayoutParams(-1, dp(200)));
        body.addView(g);

        LinearLayout h = card();
        h.addView(tv("Press Start walk and carry the phone: climbs and descents of 2 m or more are added up so small wobbles do not count. Weather changes drift the zero slowly, so re-zero at known heights on long outings. Works best in an outside pocket or a hand; keep the app open and the screen on (see Now tab).", 12, DIM, false));
        body.addView(h);
    }

    void startWalk() {
        if (altP <= 0) {
            toast("Waiting for a pressure reading");
            return;
        }
        zeroP = altP;
        recording = true;
        recStart = System.currentTimeMillis();
        lastPointMs = 0;
        anchor = 0;
        asc = 0;
        desc = 0;
        recMax = 0;
        recMin = 0;
        recAlts.clear();
        recAlts.add(0f);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        showTab(2);
    }

    void stopWalk() {
        recording = false;
        if (!Store.keepOn) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (recAlts.size() < 3) {
            toast("Walk too short to save");
            showTab(2);
            return;
        }
        final EditText et = new EditText(this);
        et.setText("Walk " + new SimpleDateFormat("d MMM HH:mm", Locale.getDefault()).format(new Date(recStart)));
        new AlertDialog.Builder(this)
                .setTitle("Save walk")
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    Store.Hike k = new Store.Hike();
                    k.name = et.getText().toString().trim().isEmpty() ? "Walk" : et.getText().toString().trim();
                    k.start = recStart;
                    k.durS = (int) ((System.currentTimeMillis() - recStart) / 1000L);
                    k.asc = asc;
                    k.desc = desc;
                    k.max = recMax;
                    k.min = recMin;
                    k.alts = new float[recAlts.size()];
                    for (int i = 0; i < k.alts.length; i++) k.alts[i] = recAlts.get(i);
                    Store.hikes.add(0, k);
                    Store.saveHikes();
                    toast("Saved");
                    showTab(3);
                })
                .setNegativeButton("Discard", (d, w) -> showTab(2))
                .show();
    }

    // ---------------------------------------------------------------- Walks tab

    void buildWalks(LinearLayout body) {
        if (Store.hikes.isEmpty()) {
            LinearLayout c = card();
            c.addView(tv("No saved walks yet. Record one on the Altitude tab: total climb, total descent, highest and lowest points and a height profile are kept here.", 14, DIM, false));
            body.addView(c);
            return;
        }
        for (int i = 0; i < Store.hikes.size(); i++) {
            final Store.Hike k = Store.hikes.get(i);
            LinearLayout c = card();
            c.addView(tv(k.name, 17, TXT, true));
            c.addView(tv(new SimpleDateFormat("EEE d MMM yyyy, HH:mm", Locale.getDefault()).format(new Date(k.start)) + "  \u2022  " + fmtDur(k.durS), 12, DIM, false));
            c.addView(tv("\u2191 " + Store.fmtA(k.asc) + " " + Store.aName() + "   \u2193 " + Store.fmtA(k.desc) + " " + Store.aName(), 16, ACC, true));
            c.addView(tv("High " + Store.fmtA(k.max) + "  Low " + Store.fmtA(k.min) + " " + Store.aName() + " from start", 12, DIM, false));
            LineChart lc = new LineChart(this);
            lc.setLineColor(GOOD);
            double[] xs = new double[k.alts.length], ys = new double[k.alts.length];
            for (int j = 0; j < xs.length; j++) {
                xs[j] = k.alts.length > 1 ? (double) j * k.durS / (k.alts.length - 1) : 0;
                ys[j] = Store.aConv(k.alts[j]);
            }
            lc.setData(xs, ys, 1, 0, Store.aUnit == 1 ? 20 : 6, Store.aName());
            c.addView(lc, new LinearLayout.LayoutParams(-1, dp(140)));
            LinearLayout r = row();
            r.addView(button("Share", ACC, v -> share(k.name + "\n" + fmtDur(k.durS) + "\nClimb " + Store.fmtA(k.asc) + " " + Store.aName()
                    + ", descent " + Store.fmtA(k.desc) + " " + Store.aName() + "\nHighest " + Store.fmtA(k.max) + ", lowest " + Store.fmtA(k.min) + " " + Store.aName() + " relative to start", k.name)));
            r.addView(button("Delete", BAD, v -> new AlertDialog.Builder(this)
                    .setTitle("Delete this walk?")
                    .setPositiveButton("Delete", (d, w) -> {
                        Store.hikes.remove(k);
                        Store.saveHikes();
                        showTab(3);
                    })
                    .setNegativeButton("Cancel", null).show()));
            c.addView(r);
            body.addView(c);
        }
    }

    String fmtDur(int s) {
        if (s >= 3600) return (s / 3600) + " h " + ((s % 3600) / 60) + " min";
        return (s / 60) + " min " + (s % 60) + " s";
    }

    // ---------------------------------------------------------------- refresh

    void refresh() {
        if (tab == 0) refreshNow();
        else if (tab == 1) refreshTrend();
        else if (tab == 2) refreshAlt();
    }

    void refreshNow() {
        if (tvBig == null) return;
        if (smoothP <= 0) {
            tvBig.setText("--");
            tvStation.setText("Waiting for the pressure sensor...");
            tvTrend.setText("");
            tvForecast.setText("");
            tvDetail.setText("");
            return;
        }
        double m = Store.mslp(smoothP);
        tvBig.setText(Store.fmtP(m) + " " + Store.pName());
        tvStation.setText("Measured here: " + Store.fmtP(smoothP) + " " + Store.pName() + " at " + Store.fmtA(Store.altM) + " " + Store.aName()
                + (Store.altM == 0 ? " (set your altitude below for true sea-level values)" : ""));
        double tr = Store.trend3h((long) nowMin(), smoothP);
        String[] fc = forecast(m, tr);
        if (Double.isNaN(tr)) {
            tvTrend.setText("Trend: gathering data...");
            tvTrend.setTextColor(DIM);
        } else {
            String arrow = tr >= 3 ? "\u21D1 Rising fast" : tr >= 1 ? "\u2191 Rising" : tr > -1 ? "\u2192 Steady" : tr > -3 ? "\u2193 Falling" : "\u21D3 Falling fast";
            double shown = Store.pConv(tr);
            tvTrend.setText(arrow + "  " + String.format(Locale.US, "%+." + Store.pDec() + "f", shown) + " " + Store.pName() + " / 3 h");
            tvTrend.setTextColor(tr <= -3 ? BAD : tr <= -1 ? WARN : tr >= 1 ? GOOD : ACC);
        }
        tvForecast.setText(fc[0]);
        tvDetail.setText(fc[1]);
        if (chartNow != null) {
            double[][] s = series(360);
            chartNow.setData(s[0], s[1], 0, Store.pDec(), Store.pConv(2.0) - Store.pConv(0), Store.pName());
        }
    }

    void refreshTrend() {
        if (chartTrend == null) return;
        double[][] s = series(RANGE_MIN[rangeIdx]);
        chartTrend.setData(s[0], s[1], 0, Store.pDec(), Store.pConv(2.0) - Store.pConv(0), Store.pName());
        int n = s[1].length;
        if (n < 2) {
            tvRange.setText("Not enough readings yet in this range. A reading is logged every 5 minutes while the app is open.");
            return;
        }
        double mn = 1e9, mx = -1e9;
        for (double v : s[1]) {
            mn = Math.min(mn, v);
            mx = Math.max(mx, v);
        }
        double change = s[1][n - 1] - s[1][0];
        String u = " " + Store.pName();
        String fm = "%." + Store.pDec() + "f";
        tvRange.setText("Highest  " + String.format(Locale.US, fm, mx) + u + "\nLowest   " + String.format(Locale.US, fm, mn) + u
                + "\nChange   " + String.format(Locale.US, "%+." + Store.pDec() + "f", change) + u
                + "\nReadings " + n + "  (total stored: " + Store.hist.size() + ")");
    }

    void refreshAlt() {
        if (tvRel == null) return;
        if (altP <= 0) {
            tvRel.setText("--");
            return;
        }
        double rel = relAlt();
        tvRel.setText(String.format(Locale.US, "%+.1f", Store.aConv(rel)) + " " + Store.aName());
        double abs = Store.altFromPressure(altP, Store.seaRef);
        tvAbs.setText("Estimated height above sea level: " + String.format(Locale.US, "%.0f", Store.aConv(abs)) + " " + Store.aName()
                + (Store.altM == 0 ? "  (calibrate on the Now tab)" : ""));
        long el = recording ? (System.currentTimeMillis() - recStart) / 1000L : 0;
        tvElapsed.setText(recording ? "Recording... " + fmtDur((int) el) : "Not recording");
        tvAsc.setText("\u2191 Climb  " + Store.fmtA(asc) + " " + Store.aName());
        tvDesc.setText("\u2193 Descent  " + Store.fmtA(desc) + " " + Store.aName());
        tvFloors.setText(String.format(Locale.US, "About %.0f floors climbed, %.0f descended (3 m each)", asc / 3.0, desc / 3.0));
        if (chartAlt != null) {
            int n = recAlts.size();
            double[] xs = new double[n], ys = new double[n];
            for (int i = 0; i < n; i++) {
                xs[i] = i * 5.0;
                ys[i] = Store.aConv(recAlts.get(i));
            }
            chartAlt.setData(xs, ys, 1, 0, Store.aUnit == 1 ? 20 : 6, Store.aName());
        }
    }
}
