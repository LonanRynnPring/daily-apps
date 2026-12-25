package com.dailyapps.clinometer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity implements SensorEventListener {
    static final int BG = 0xFF10151C, CARD = 0xFF1A222D, CARD2 = 0xFF232D3A;
    static final int ACC = 0xFFFFB300, TEXT = 0xFFE8EDF2, MUTED = 0xFF8A97A6;
    static final int GOOD = 0xFF4CD08A, RED = 0xFFFF6B6B, BLUE = 0xFF4DA3FF;

    interface Txt { void on(String s); }

    Store store;
    SensorManager sm;
    Sensor acc;
    Vibrator vib;
    float[] g = new float[3];
    boolean haveG = false;
    double rawAngle = 0, angle = 0, offset = 0;
    double[] buf = new double[16];
    int bufN = 0, bufI = 0, tick = 0;
    long lastBuzz = 0;
    boolean wasPos = true;

    FrameLayout content;
    TextView[] tabs = new TextView[3];
    int tab = 0, mode = 0;

    double capTop = Double.NaN, capBase = Double.NaN, held = Double.NaN;
    String distStr = "", knownStr = "", nameStr = "";
    double calRaw1 = Double.NaN;
    String lastMain = "", lastDetail = "";
    boolean lastOk = false;

    ClinoView dial;
    DiagramView diagram;
    TextView resMain, resDetail, capInfo, sDeg, sPct, sRatio, sPitch, sRise, sNote, calStatus;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        offset = store.offset();
        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(CARD);
        String[] names = {"Measure", "Log", "Settings"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(names[i]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(15);
            t.setPadding(0, dp(15), 0, dp(15));
            t.setOnClickListener(v -> showTab(idx));
            tabs[i] = t;
            bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        showTab(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (acc != null) sm.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override
    protected void onPause() {
        super.onPause();
        sm.unregisterListener(this);
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) { }

    @Override
    public void onSensorChanged(SensorEvent e) {
        if (e.sensor.getType() != Sensor.TYPE_ACCELEROMETER) return;
        float k = 0.2f;
        if (!haveG) {
            g[0] = e.values[0]; g[1] = e.values[1]; g[2] = e.values[2];
            haveG = true;
        } else {
            for (int i = 0; i < 3; i++) g[i] += k * (e.values[i] - g[i]);
        }
        double raw;
        if (store.axis() == 0) {
            raw = Math.toDegrees(Math.atan2(g[1], Math.hypot(g[0], g[2])));
        } else {
            raw = Math.toDegrees(Math.atan2(g[0], Math.hypot(g[1], g[2])));
        }
        rawAngle = raw;
        buf[bufI] = raw;
        bufI = (bufI + 1) % buf.length;
        if (bufN < buf.length) bufN++;
        angle = raw - offset;

        boolean pos = angle >= 0;
        if (pos != wasPos && Math.abs(angle) < 1.0) {
            wasPos = pos;
            buzz(12);
        } else if (Math.abs(angle) >= 1.0) {
            wasPos = pos;
        }
        tick++;
        if (tick % 2 == 0) updateLive();
    }

    void buzz(int ms) {
        long now = System.currentTimeMillis();
        if (now - lastBuzz < 250 || vib == null) return;
        lastBuzz = now;
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vib.vibrate(ms);
            }
        } catch (Exception ex) {
            // ignore
        }
    }

    void updateLive() {
        if (tab == 0) {
            if (dial != null) dial.setAngle(angle);
            if (mode == 1) updateSlope();
        } else if (tab == 2 && calStatus != null) {
            // nothing live needed
        }
    }

    double sampleRaw() {
        if (bufN == 0) return Double.NaN;
        double s = 0;
        for (int i = 0; i < bufN; i++) s += buf[i];
        return s / bufN;
    }

    double sampleSpread() {
        if (bufN < 2) return 0;
        double m = sampleRaw(), s = 0;
        for (int i = 0; i < bufN; i++) s += (buf[i] - m) * (buf[i] - m);
        return Math.sqrt(s / bufN);
    }

    // ---------- helpers ----------

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    boolean nan(double d) { return Double.isNaN(d); }

    String fmt(double v) {
        double a = Math.abs(v);
        if (a >= 100) return String.format(Locale.US, "%.0f", v);
        if (a >= 10) return String.format(Locale.US, "%.1f", v);
        return String.format(Locale.US, "%.2f", v);
    }

    String len(double m) {
        if (store.imperial()) return fmt(m * 3.28084) + " ft";
        return fmt(m) + " m";
    }

    String unit() { return store.imperial() ? "ft" : "m"; }

    double parseLen(String s) {
        try {
            double v = Double.parseDouble(s.trim().replace(',', '.'));
            return store.imperial() ? v / 3.28084 : v;
        } catch (Exception e) {
            return Double.NaN;
        }
    }

    String deg(double a) { return nan(a) ? "\u2013" : String.format(Locale.US, "%+.1f\u00B0", a); }

    GradientDrawable bg(int color, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(dp(radiusDp));
        return gd;
    }

    TextView label(String t, float size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    TextView btn(String t, int bgc, int fg, View.OnClickListener l) {
        TextView b = new TextView(this);
        b.setText(t);
        b.setTextColor(fg);
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(50));
        b.setPadding(dp(10), dp(8), dp(10), dp(8));
        b.setBackground(bg(bgc, 12));
        b.setOnClickListener(l);
        return b;
    }

    LinearLayout.LayoutParams lp(int w, int h, float weight, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(bg(CARD, 14));
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        return c;
    }

    EditText edit(String hint, String init, boolean numeric, final Txt cb) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(init);
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        e.setTextSize(17);
        e.setSingleLine(true);
        e.setInputType(numeric ? (InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL)
                : InputType.TYPE_CLASS_TEXT);
        e.setBackground(bg(CARD2, 10));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) { cb.on(s.toString()); }
        });
        return e;
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    void showTab(int i) {
        tab = i;
        for (int k = 0; k < 3; k++) {
            tabs[k].setTextColor(k == i ? ACC : MUTED);
            tabs[k].setTypeface(k == i ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        dial = null; diagram = null; resMain = null; resDetail = null; capInfo = null;
        sDeg = null; sPct = null; sRatio = null; sPitch = null; sRise = null; sNote = null; calStatus = null;
        content.removeAllViews();
        View v = i == 0 ? buildMeasure() : (i == 1 ? buildLog() : buildSettings());
        content.addView(v, new FrameLayout.LayoutParams(-1, -1));
        if (i == 0) refresh();
    }

    LinearLayout page() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(14), dp(14), dp(20));
        return col;
    }

    ScrollView scroll(LinearLayout col) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(false);
        sv.addView(col, new ViewGroup.LayoutParams(-1, -2));
        return sv;
    }

    // ---------- Measure ----------

    View buildMeasure() {
        LinearLayout col = page();
        dial = new ClinoView(this);
        dial.setBackground(bg(CARD, 14));
        col.addView(dial, lp(-1, dp(190), 0, 0, 0, 0, 10));
        if (acc == null) {
            col.addView(label("No accelerometer found on this device.", 14, RED, false));
        }

        LinearLayout chips = new LinearLayout(this);
        String[] mn = {"Height", "Slope", "Distance"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView c = btn(mn[i], i == mode ? ACC : CARD2, i == mode ? BG : TEXT, v -> {
                mode = idx;
                capTop = Double.NaN; capBase = Double.NaN; held = Double.NaN;
                showTab(0);
            });
            chips.addView(c, lp(0, -2, 1f, i == 0 ? 0 : 4, 0, i == 2 ? 0 : 4, 0));
        }
        col.addView(chips, lp(-1, -2, 0, 0, 0, 0, 10));

        if (mode == 1) buildSlopePanel(col); else buildHeightDistPanel(col);
        return scroll(col);
    }

    void buildHeightDistPanel(LinearLayout col) {
        final boolean hm = mode == 0;
        String tip = hm
                ? "Stand a known distance from the tree or building. Sight along the phone's "
                + (store.axis() == 0 ? "top end" : "right side")
                + " at the TOP and tap Capture top. For best accuracy also capture the BASE."
                : "Stand so an object of known height (a person, a door, a fence post) is in view. "
                + "Capture its top and its base to get your distance from it.";
        TextView tv = label(tip, 13, MUTED, false);
        col.addView(tv, lp(-1, -2, 0, 2, 0, 2, 8));

        col.addView(label(hm ? "Distance to object (" + unit() + ")" : "Known object height (" + unit() + ")",
                13, TEXT, true), lp(-1, -2, 0, 2, 0, 0, 4));
        EditText e = edit(hm ? "e.g. 20" : "e.g. 1.75", hm ? distStr : knownStr, true, s -> {
            if (hm) distStr = s; else knownStr = s;
            refresh();
        });
        col.addView(e, lp(-1, -2, 0, 0, 0, 0, 10));

        LinearLayout r = new LinearLayout(this);
        r.addView(btn("\u25B2 Capture top", BLUE, BG, v -> capture(true)), lp(0, -2, 1f, 0, 0, 4, 0));
        r.addView(btn("\u25BC Capture base", GOOD, BG, v -> capture(false)), lp(0, -2, 1f, 4, 0, 0, 0));
        col.addView(r, lp(-1, -2, 0, 0, 0, 0, 8));

        LinearLayout r2 = new LinearLayout(this);
        r2.setGravity(Gravity.CENTER_VERTICAL);
        capInfo = label("", 14, TEXT, false);
        r2.addView(capInfo, new LinearLayout.LayoutParams(0, -2, 1f));
        r2.addView(btn("Clear", CARD2, TEXT, v -> {
            capTop = Double.NaN; capBase = Double.NaN; refresh();
        }), lp(dp(90), -2, 0, 0, 0, 0, 0));
        col.addView(r2, lp(-1, -2, 0, 2, 0, 0, 10));

        LinearLayout res = card();
        resMain = label("\u2014", 30, ACC, true);
        resDetail = label("", 13, MUTED, false);
        res.addView(resMain);
        res.addView(resDetail, lp(-1, -2, 0, 0, 4, 0, 8));
        diagram = new DiagramView(this);
        res.addView(diagram, lp(-1, dp(210), 0, 0, 0, 0, 0));
        col.addView(res, lp(-1, -2, 0, 0, 0, 0, 10));

        col.addView(saveRow(), lp(-1, -2, 0, 0, 0, 0, 0));
    }

    View saveRow() {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        EditText n = edit("Label (optional)", nameStr, false, s -> nameStr = s);
        r.addView(n, lp(0, -2, 1f, 0, 0, 8, 0));
        r.addView(btn("Save", ACC, BG, v -> saveCurrent()), lp(dp(100), -2, 0, 0, 0, 0, 0));
        return r;
    }

    void saveCurrent() {
        if (!lastOk) { toast("Nothing to save yet"); return; }
        String type = mode == 0 ? "Height" : (mode == 1 ? "Slope" : "Distance");
        String title = nameStr.trim().isEmpty() ? type : nameStr.trim();
        store.add(type, title, lastMain, lastDetail);
        toast("Saved to log");
    }

    void capture(boolean top) {
        if (bufN < 3) { toast("Waiting for the sensor\u2026"); return; }
        double a = sampleRaw() - offset;
        if (sampleSpread() > 1.0) toast("Unsteady \u2014 hold still and retry for best accuracy");
        if (top) capTop = a; else capBase = a;
        buzz(30);
        refresh();
    }

    void buildSlopePanel(LinearLayout col) {
        col.addView(label("Lay the phone along a surface, or sight along its "
                + (store.axis() == 0 ? "top end" : "right side")
                + " up a slope. Tap Hold to freeze the reading.", 13, MUTED, false), lp(-1, -2, 0, 2, 0, 2, 8));
        LinearLayout res = card();
        sDeg = kv(res, "Angle");
        sPct = kv(res, "Grade");
        sRatio = kv(res, "Ratio");
        sPitch = kv(res, "Roof pitch");
        sRise = kv(res, store.imperial() ? "Rise per 10 ft" : "Rise per metre");
        sNote = label("", 13, ACC, false);
        res.addView(sNote, lp(-1, -2, 0, 0, 8, 0, 0));
        col.addView(res, lp(-1, -2, 0, 0, 0, 0, 10));

        LinearLayout r = new LinearLayout(this);
        r.addView(btn(nan(held) ? "Hold" : "Release", nan(held) ? BLUE : CARD2, nan(held) ? BG : TEXT, v -> {
            if (nan(held)) {
                if (bufN < 3) return;
                held = sampleRaw() - offset;
                buzz(30);
            } else {
                held = Double.NaN;
            }
            showTab(0);
        }), lp(0, -2, 1f, 0, 0, 4, 0));
        col.addView(r, lp(-1, -2, 0, 0, 0, 0, 10));
        col.addView(saveRow(), lp(-1, -2, 0, 0, 0, 0, 0));
    }

    TextView kv(LinearLayout parent, String key) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(label(key, 14, MUTED, false), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView v = label("", 20, TEXT, true);
        v.setGravity(Gravity.END);
        r.addView(v, new LinearLayout.LayoutParams(0, -2, 1.4f));
        parent.addView(r, lp(-1, -2, 0, 0, 5, 0, 5));
        return v;
    }

    void updateSlope() {
        if (sDeg == null) return;
        double a = nan(held) ? angle : held;
        double ca = Math.max(-89.5, Math.min(89.5, a));
        double t = Math.tan(Math.toRadians(ca));
        double pct = t * 100;
        String ratio;
        if (Math.abs(t) < 0.002) ratio = "level";
        else ratio = (t < 0 ? "\u2212" : "") + "1 : " + fmt(1.0 / Math.abs(t));
        String pitch = String.format(Locale.US, "%.1f / 12", t * 12);
        String rise = store.imperial()
                ? String.format(Locale.US, "%.1f in", t * 120)
                : String.format(Locale.US, "%.1f cm", t * 100);
        sDeg.setText(String.format(Locale.US, "%+.1f\u00B0", a));
        sPct.setText(String.format(Locale.US, "%+.1f %%", pct));
        sRatio.setText(ratio);
        sPitch.setText(pitch);
        sRise.setText(rise);
        double ap = Math.abs(pct);
        String note;
        if (ap < 0.5) note = "Level";
        else if (ap <= 5) note = "Gentle \u2014 within a 1:20 accessible walkway";
        else if (ap <= 8.33) note = "Ramp \u2014 within the usual 1:12 accessible maximum";
        else if (ap <= 15) note = "Steep path or driveway";
        else if (ap <= 35) note = "Very steep \u2014 hill or low-pitch roof";
        else if (ap <= 70) note = "Scramble, stairs or a steep roof";
        else note = "Near vertical";
        sNote.setText(note);
        lastOk = true;
        lastMain = String.format(Locale.US, "%+.1f\u00B0 (%+.1f %%)", a, pct);
        lastDetail = "Ratio " + ratio + " \u00B7 pitch " + pitch;
    }

    void refresh() {
        if (tab != 0) return;
        if (dial != null) {
            if (mode == 1) dial.setMarks(held, Double.NaN, !nan(held));
            else dial.setMarks(capTop, capBase, false);
        }
        if (mode == 1) { updateSlope(); return; }
        if (resMain == null) return;
        capInfo.setText("Top " + deg(capTop) + "    Base " + deg(capBase));
        lastOk = false;
        String main = "\u2014", detail;
        boolean ok = false;
        double eye = store.eyeH();
        if (mode == 0) {
            double d = parseLen(distStr);
            if (nan(d) || d <= 0) {
                detail = "Enter the distance to the object.";
            } else if (nan(capTop)) {
                detail = "Sight the top of the object and tap Capture top.";
            } else if (capTop >= 88 || (!nan(capBase) && capBase >= capTop)) {
                detail = "Check the angles \u2014 the top must be above the base.";
            } else {
                double tt = Math.tan(Math.toRadians(capTop));
                double bY, h;
                String how;
                if (!nan(capBase)) {
                    bY = d * Math.tan(Math.toRadians(capBase));
                    h = d * tt - bY;
                    how = "From top and base angles.";
                } else {
                    bY = -eye;
                    h = d * tt + eye;
                    how = "Base assumed level with your feet (eye height " + len(eye) + "). Capture the base for better accuracy.";
                }
                if (h <= 0) {
                    detail = "Check the angles \u2014 the top must be above the base.";
                } else {
                    ok = true;
                    main = "Height " + len(h);
                    detail = "Distance " + len(d) + " \u00B7 top " + deg(capTop)
                            + (nan(capBase) ? "" : " \u00B7 base " + deg(capBase)) + "\n" + how;
                    diagram.set(d, d * tt, bY, eye, capTop, nan(capBase) ? 0 : capBase, !nan(capBase), len(h), "d = " + len(d));
                }
            }
        } else {
            double hk = parseLen(knownStr);
            if (nan(hk) || hk <= 0) {
                detail = "Enter the height of the object you can see.";
            } else if (nan(capTop) || nan(capBase)) {
                detail = "Capture both the top and the base of the object.";
            } else {
                double tt = Math.tan(Math.toRadians(Math.min(capTop, 88)));
                double tb = Math.tan(Math.toRadians(Math.max(capBase, -88)));
                double dd = tt - tb;
                if (dd <= 0.01) {
                    detail = "Check the angles \u2014 the top must be above the base.";
                } else {
                    double dist = hk / dd;
                    double eyeEst = -tb * dist;
                    ok = true;
                    main = "Distance " + len(dist);
                    detail = "Object " + len(hk) + " \u00B7 top " + deg(capTop) + " \u00B7 base " + deg(capBase)
                            + (eyeEst > 0 ? "\nYour eye is about " + len(eyeEst) + " above the base." : "");
                    diagram.set(dist, dist * tt, dist * tb, eyeEst > 0 ? eyeEst : 0, capTop, capBase, true,
                            len(hk), "d = " + len(dist));
                }
            }
        }
        if (!ok) diagram.clear();
        resMain.setText(main);
        resDetail.setText(detail);
        lastOk = ok;
        lastMain = main;
        lastDetail = detail.replace("\n", " ");
    }

    // ---------- Log ----------

    View buildLog() {
        LinearLayout col = page();
        col.addView(label("Log", 26, TEXT, true), lp(-1, -2, 0, 2, 0, 0, 8));
        final JSONArray arr = store.log();
        if (arr.length() == 0) {
            col.addView(label("Nothing saved yet. Take a measurement and tap Save.", 14, MUTED, false));
            return scroll(col);
        }
        LinearLayout r = new LinearLayout(this);
        r.addView(btn("Share all", ACC, BG, v -> shareAll()), lp(0, -2, 1f, 0, 0, 4, 0));
        r.addView(btn("Clear all", CARD2, RED, v -> new AlertDialog.Builder(this)
                .setTitle("Clear the whole log?")
                .setPositiveButton("Clear", (d, w) -> { store.clearLog(); showTab(1); })
                .setNegativeButton("Cancel", null).show()), lp(0, -2, 1f, 4, 0, 0, 0));
        col.addView(r, lp(-1, -2, 0, 0, 0, 0, 10));

        SimpleDateFormat df = new SimpleDateFormat("d MMM yyyy HH:mm", Locale.getDefault());
        for (int i = arr.length() - 1; i >= 0; i--) {
            final int idx = i;
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            LinearLayout c = card();
            LinearLayout top = new LinearLayout(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(label(o.optString("title"), 16, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1f));
            TextView x = label("\u2715", 18, MUTED, false);
            x.setPadding(dp(14), dp(6), dp(4), dp(6));
            x.setOnClickListener(v -> { store.remove(idx); showTab(1); });
            top.addView(x);
            c.addView(top);
            c.addView(label(o.optString("main"), 20, ACC, true));
            c.addView(label(o.optString("detail"), 13, MUTED, false));
            c.addView(label(o.optString("type") + " \u00B7 " + df.format(new Date(o.optLong("t"))), 12, MUTED, false),
                    lp(-1, -2, 0, 0, 4, 0, 0));
            col.addView(c, lp(-1, -2, 0, 0, 0, 0, 8));
        }
        return scroll(col);
    }

    void shareAll() {
        JSONArray arr = store.log();
        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        StringBuilder sb = new StringBuilder("Clinometer log\n");
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            sb.append(df.format(new Date(o.optLong("t")))).append(" | ")
                    .append(o.optString("title")).append(" | ")
                    .append(o.optString("main")).append(" | ")
                    .append(o.optString("detail")).append("\n");
        }
        Intent in = new Intent(Intent.ACTION_SEND);
        in.setType("text/plain");
        in.putExtra(Intent.EXTRA_SUBJECT, "Clinometer log");
        in.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(in, "Share log"));
    }

    // ---------- Settings ----------

    View buildSettings() {
        LinearLayout col = page();
        col.addView(label("Settings", 26, TEXT, true), lp(-1, -2, 0, 2, 0, 0, 8));

        LinearLayout u = card();
        u.addView(label("Units", 15, TEXT, true));
        LinearLayout ur = new LinearLayout(this);
        boolean imp = store.imperial();
        ur.addView(btn("Metric (m)", !imp ? ACC : CARD2, !imp ? BG : TEXT, v -> {
            store.setImperial(false); showTab(2);
        }), lp(0, -2, 1f, 0, 0, 4, 0));
        ur.addView(btn("Imperial (ft)", imp ? ACC : CARD2, imp ? BG : TEXT, v -> {
            store.setImperial(true); showTab(2);
        }), lp(0, -2, 1f, 4, 0, 0, 0));
        u.addView(ur, lp(-1, -2, 0, 0, 8, 0, 0));
        col.addView(u, lp(-1, -2, 0, 0, 0, 0, 10));

        LinearLayout e = card();
        e.addView(label("Your eye height (" + unit() + ")", 15, TEXT, true));
        e.addView(label("Used when the base of an object is not captured.", 12, MUTED, false));
        double shown = store.imperial() ? store.eyeH() * 3.28084 : store.eyeH();
        e.addView(edit("1.6", String.format(Locale.US, "%.2f", shown), true, s -> {
            double m = parseLen(s);
            if (!nan(m) && m > 0.3 && m < 3) store.setEyeH(m);
        }), lp(-1, -2, 0, 0, 8, 0, 0));
        col.addView(e, lp(-1, -2, 0, 0, 0, 0, 10));

        LinearLayout a = card();
        a.addView(label("Aiming edge", 15, TEXT, true));
        a.addView(label("Which part of the phone you sight along.", 12, MUTED, false));
        LinearLayout ar = new LinearLayout(this);
        int ax = store.axis();
        ar.addView(btn("Top end", ax == 0 ? ACC : CARD2, ax == 0 ? BG : TEXT, v -> {
            store.setAxis(0); bufN = 0; held = Double.NaN; capTop = Double.NaN; capBase = Double.NaN; showTab(2);
        }), lp(0, -2, 1f, 0, 0, 4, 0));
        ar.addView(btn("Right side", ax == 1 ? ACC : CARD2, ax == 1 ? BG : TEXT, v -> {
            store.setAxis(1); bufN = 0; held = Double.NaN; capTop = Double.NaN; capBase = Double.NaN; showTab(2);
        }), lp(0, -2, 1f, 4, 0, 0, 0));
        a.addView(ar, lp(-1, -2, 0, 0, 8, 0, 0));
        col.addView(a, lp(-1, -2, 0, 0, 0, 0, 10));

        LinearLayout cal = card();
        cal.addView(label("Calibrate zero", 15, TEXT, true));
        cal.addView(label("Place the phone flat on any surface and tap Step 1. Then turn it 180\u00B0 on the "
                + "same spot and tap Step 2. The surface doesn't need to be perfectly level.", 12, MUTED, false));
        calStatus = label("Current offset: " + String.format(Locale.US, "%+.2f\u00B0", offset), 13, ACC, false);
        cal.addView(calStatus, lp(-1, -2, 0, 0, 6, 0, 6));
        LinearLayout cr = new LinearLayout(this);
        final TextView[] step = new TextView[1];
        step[0] = btn(nan(calRaw1) ? "Step 1" : "Step 2", BLUE, BG, v -> {
            if (bufN < 3) { toast("Waiting for the sensor\u2026"); return; }
            if (nan(calRaw1)) {
                calRaw1 = sampleRaw();
                step[0].setText("Step 2");
                calStatus.setText("Now turn the phone 180\u00B0 on the same spot and tap Step 2.");
            } else {
                offset = (calRaw1 + sampleRaw()) / 2.0;
                store.setOffset(offset);
                calRaw1 = Double.NaN;
                step[0].setText("Step 1");
                calStatus.setText("Calibrated. Offset " + String.format(Locale.US, "%+.2f\u00B0", offset));
                buzz(30);
            }
        });
        cr.addView(step[0], lp(0, -2, 1f, 0, 0, 4, 0));
        cr.addView(btn("Reset", CARD2, TEXT, v -> {
            offset = 0; store.setOffset(0); calRaw1 = Double.NaN; showTab(2);
        }), lp(0, -2, 1f, 4, 0, 0, 0));
        cal.addView(cr);
        col.addView(cal, lp(-1, -2, 0, 0, 0, 0, 10));

        col.addView(label("Accuracy tips: brace your elbows, hold still for a second before capturing "
                + "(the reading is averaged over about 0.3 s), and keep the phone out of its case if the case "
                + "is thick or tapered. Accuracy is typically within about 1\u00B0, so results at long range "
                + "are estimates.", 12, MUTED, false), lp(-1, -2, 0, 2, 0, 2, 0));
        return scroll(col);
    }
}
