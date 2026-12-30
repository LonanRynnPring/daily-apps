package com.dailyapps.lenslab;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    // ---- state ----
    int sensor = 0;
    double focal = 50;
    int apIdx = 12;
    double dist = 3;
    double mp = 24;
    int cocIdx = 1;
    boolean imp = false;
    double baseT = 1.0 / 60;
    int ndStops = 10;
    boolean panelOpen = true;
    int tab = 0;
    final List<String[]> kit = new ArrayList<>(); // name, sensor, focal, ap, dist, mp

    SharedPreferences prefs;
    boolean syncing = false;
    float dm;

    // ---- views ----
    TextView sensorBtn, unitBtn, collapseBtn, focalLabel, apLabel, distLabel;
    SeekBar focalBar, apBar, distBar;
    LinearLayout panelBody;
    FrameLayout content;
    final View[] pages = new View[4];
    final TextView[] tabBtns = new TextView[4];

    // focus tab
    TextView dofHead, dofSub, dofNote;
    TextView stNear, stFar, stHyper, stMag, stCoc, stDiff;
    DofView dofView;
    final TextView[] cocChips = new TextView[3];
    EditText planNear, planFar;
    TextView planOut;

    // view tab
    FovView fovView;
    TextView fovHead, fovStats, sceneOut, frameOut;
    EditText subjW;

    // night tab
    TextView nightHead, nightStats, ndOut, diffOut;
    RuleView ruleView;
    final List<TextView> mpChips = new ArrayList<>();
    final List<TextView> baseChips = new ArrayList<>();
    final List<TextView> ndChips = new ArrayList<>();
    static final double[] MPS = {12, 20, 24, 33, 45, 61};
    static final double[] BASES = {1.0 / 1000, 1.0 / 125, 1.0 / 15, 1.0, 0};
    static final String[] BASE_NAMES = {"1/1000", "1/125", "1/15", "1 s"};
    static final int[] NDS = {3, 6, 10, 13, 16};

    // kit tab
    LinearLayout kitList;

    int dp(float v) { return (int) (v * dm + 0.5f); }

    // ======================================================================
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dm = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences("lenslab", MODE_PRIVATE);
        load();
        getWindow().setStatusBarColor(Optics.BG);
        getWindow().setNavigationBarColor(Optics.BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Optics.BG);
        root.setFitsSystemWindows(true);

        root.addView(buildPanel());
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));
        pages[0] = scroll(buildFocus());
        pages[1] = scroll(buildView());
        pages[2] = scroll(buildNight());
        pages[3] = scroll(buildKit());
        for (View v : pages) content.addView(v);
        root.addView(buildTabBar());
        setContentView(root);
        syncControls();
        showTab(0);
        updateAll();
    }

    // ---------------------------------------------------------------- helpers
    TextView tv(String t, float sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    GradientDrawable bg(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(bg(Optics.CARD, 14));
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(10), dp(6), dp(10), dp(4));
        c.setLayoutParams(lp);
        return c;
    }

    TextView chip(String t, View.OnClickListener l) {
        TextView c = tv(t, 13, Optics.TEXT, false);
        c.setGravity(Gravity.CENTER);
        c.setPadding(dp(12), dp(8), dp(12), dp(8));
        c.setBackground(bg(Optics.CARD2, 18));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        c.setLayoutParams(lp);
        c.setOnClickListener(l);
        return c;
    }

    void mark(TextView c, boolean on) {
        c.setBackground(bg(on ? Optics.AMBER : Optics.CARD2, 18));
        c.setTextColor(on ? 0xFF1A1200 : Optics.TEXT);
    }

    HorizontalScrollView hscroll(LinearLayout row) {
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        h.addView(row);
        return h;
    }

    ScrollView scroll(View inner) {
        ScrollView s = new ScrollView(this);
        s.addView(inner, new ViewGroup.LayoutParams(-1, -2));
        return s;
    }

    TextView statRow(LinearLayout parent, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(5), 0, dp(5));
        TextView a = tv(label, 14, Optics.MUTED, false);
        TextView v = tv("-", 15, Optics.TEXT, true);
        v.setGravity(Gravity.END);
        row.addView(a, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(v, new LinearLayout.LayoutParams(0, -2, 1.3f));
        parent.addView(row);
        return v;
    }

    EditText numberField(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Optics.MUTED);
        e.setTextColor(Optics.TEXT);
        e.setTextSize(16);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setSingleLine(true);
        e.setPadding(dp(12), dp(8), dp(12), dp(8));
        e.setBackground(bg(Optics.CARD2, 10));
        return e;
    }

    void seekStyle(SeekBar s) {
        s.setProgressTintList(ColorStateList.valueOf(Optics.AMBER));
        s.setThumbTintList(ColorStateList.valueOf(Optics.AMBER));
        s.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF3A4D60));
    }

    interface Changed { void on(int progress); }

    SeekBar seek(int max, final Changed ch) {
        SeekBar s = new SeekBar(this);
        s.setMax(max);
        seekStyle(s);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (fromUser && !syncing) ch.on(p);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        return s;
    }

    double parse(EditText e) {
        try {
            String t = e.getText().toString().trim().replace(',', '.');
            if (t.isEmpty()) return Double.NaN;
            return Double.parseDouble(t);
        } catch (Exception ex) {
            return Double.NaN;
        }
    }

    double toM(double v) { return imp ? v / 3.28084 : v; }

    String unitName() { return imp ? "ft" : "m"; }

    // ---------------------------------------------------------------- panel
    View buildPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xFF152230);
        panel.setPadding(dp(12), dp(6), dp(12), dp(6));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = tv("Lens Lab", 20, Optics.AMBER, true);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        sensorBtn = chip("", v -> pickSensor());
        unitBtn = chip("m", v -> {
            imp = !imp;
            save();
            syncControls();
            updateAll();
        });
        collapseBtn = chip("\u25B2", v -> {
            panelOpen = !panelOpen;
            syncControls();
        });
        top.addView(sensorBtn);
        top.addView(unitBtn);
        top.addView(collapseBtn);
        panel.addView(top);

        panelBody = new LinearLayout(this);
        panelBody.setOrientation(LinearLayout.VERTICAL);

        focalLabel = tv("", 14, Optics.TEXT, true);
        panelBody.addView(focalLabel);
        focalBar = seek(1000, p -> {
            double f = 8 * Math.exp(Math.log(100) * p / 1000.0);
            focal = f < 100 ? Math.round(f) : Math.round(f / 5.0) * 5.0;
            changed();
        });
        panelBody.addView(focalBar);
        LinearLayout fr = new LinearLayout(this);
        fr.setOrientation(LinearLayout.HORIZONTAL);
        double[] chipsF = {14, 24, 35, 50, 85, 135, 200, 400};
        for (final double cf : chipsF) {
            fr.addView(chip(String.format(Locale.US, "%.0f", cf), v -> {
                focal = cf;
                changed();
            }));
        }
        panelBody.addView(hscroll(fr));

        apLabel = tv("", 14, Optics.TEXT, true);
        apLabel.setPadding(0, dp(4), 0, 0);
        panelBody.addView(apLabel);
        apBar = seek(Optics.STOPS.length - 1, p -> {
            apIdx = p;
            changed();
        });
        panelBody.addView(apBar);

        distLabel = tv("", 14, Optics.TEXT, true);
        distLabel.setPadding(0, dp(4), 0, 0);
        panelBody.addView(distLabel);
        distBar = seek(1000, p -> {
            double d = 0.2 * Math.exp(Math.log(1000) * p / 1000.0);
            dist = roundSig(d);
            changed();
        });
        panelBody.addView(distBar);
        panel.addView(panelBody);
        return panel;
    }

    double roundSig(double v) {
        if (v <= 0) return v;
        double mag = Math.pow(10, Math.floor(Math.log10(v)) - 1);
        return Math.round(v / mag) * mag;
    }

    void pickSensor() {
        new AlertDialog.Builder(this)
            .setTitle("Sensor size")
            .setItems(Optics.SENSOR_NAMES, (d, which) -> {
                sensor = which;
                changed();
            })
            .show();
    }

    void changed() {
        save();
        syncControls();
        updateAll();
    }

    void syncControls() {
        syncing = true;
        sensorBtn.setText(Optics.SENSOR_SHORT[sensor] + " \u25BE");
        unitBtn.setText(imp ? "ft" : "m");
        collapseBtn.setText(panelOpen ? "\u25B2" : "\u25BC");
        panelBody.setVisibility(panelOpen ? View.VISIBLE : View.GONE);
        double eq = focal * Optics.crop(sensor);
        focalLabel.setText(String.format(Locale.US, "Focal length  %.0f mm   (\u2248 %.0f mm full-frame)", focal, eq));
        apLabel.setText("Aperture  " + Optics.fmtN(Optics.STOPS[apIdx]));
        distLabel.setText("Focus distance  " + Optics.fmtDist(dist, imp));
        focalBar.setProgress((int) Math.round(Math.log(focal / 8.0) / Math.log(100) * 1000));
        apBar.setProgress(apIdx);
        distBar.setProgress((int) Math.round(Math.log(dist / 0.2) / Math.log(1000) * 1000));
        syncing = false;
    }

    // ---------------------------------------------------------------- tabs
    View buildTabBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(0xFF152230);
        String[] names = {"Focus", "View", "Night", "Kit"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView t = tv(names[i], 15, Optics.MUTED, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(14), 0, dp(14));
            t.setOnClickListener(v -> showTab(idx));
            tabBtns[i] = t;
            bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        return bar;
    }

    void showTab(int i) {
        tab = i;
        for (int k = 0; k < 4; k++) {
            pages[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
            tabBtns[k].setTextColor(k == i ? Optics.AMBER : Optics.MUTED);
        }
        if (i == 3) refreshKit();
    }

    // ---------------------------------------------------------------- focus tab
    View buildFocus() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, 0, 0, dp(16));

        LinearLayout c1 = card();
        dofHead = tv("", 22, Optics.TEAL, true);
        dofSub = tv("", 14, Optics.MUTED, false);
        dofNote = tv("", 13, Optics.AMBER, false);
        c1.addView(tv("SHARP ZONE", 11, Optics.MUTED, true));
        c1.addView(dofHead);
        c1.addView(dofSub);
        dofView = new DofView(this);
        c1.addView(dofView, new LinearLayout.LayoutParams(-1, -2));
        c1.addView(dofNote);
        col.addView(c1);

        LinearLayout c2 = card();
        stNear = statRow(c2, "Nearest sharp");
        stFar = statRow(c2, "Farthest sharp");
        stHyper = statRow(c2, "Hyperfocal distance");
        stMag = statRow(c2, "Subject magnification");
        stCoc = statRow(c2, "Blur limit (CoC)");
        stDiff = statRow(c2, "Diffraction");
        c2.addView(tv("Sharpness standard", 12, Optics.MUTED, false));
        LinearLayout cr = new LinearLayout(this);
        cr.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView t = chip(Optics.COC_NAMES[i], v -> {
                cocIdx = idx;
                changed();
            });
            cocChips[i] = t;
            cr.addView(t);
        }
        c2.addView(hscroll(cr));
        TextView hb = chip("Focus at the hyperfocal distance", v -> {
            double[] r = Optics.dof(focal, Optics.STOPS[apIdx], dist, Optics.coc(sensor, cocIdx));
            dist = Math.min(200, roundSig(r[2]));
            changed();
        });
        c2.addView(hb);
        col.addView(c2);

        LinearLayout c3 = card();
        c3.addView(tv("PLANNER", 11, Optics.MUTED, true));
        c3.addView(tv("Need everything from here to there sharp? Enter the nearest and farthest things (leave far empty for infinity) and get where to focus and the widest aperture that works with this lens.", 13, Optics.MUTED, false));
        LinearLayout pr = new LinearLayout(this);
        pr.setOrientation(LinearLayout.HORIZONTAL);
        pr.setPadding(0, dp(8), 0, dp(4));
        planNear = numberField("nearest");
        planFar = numberField("farthest");
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, -2, 1f);
        lp1.setMargins(0, 0, dp(6), 0);
        pr.addView(planNear, lp1);
        pr.addView(planFar, new LinearLayout.LayoutParams(0, -2, 1f));
        c3.addView(pr);
        planOut = tv("", 15, Optics.TEXT, true);
        planOut.setPadding(0, dp(6), 0, 0);
        c3.addView(planOut);
        TextWatcher tw = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable e) { updatePlanner(); }
        };
        planNear.addTextChangedListener(tw);
        planFar.addTextChangedListener(tw);
        col.addView(c3);

        LinearLayout c4 = card();
        c4.addView(tv("HOW TO READ THIS", 11, Optics.MUTED, true));
        c4.addView(tv("The amber line is where you focus. Everything inside the teal zone looks acceptably sharp at the chosen standard; the curve underneath shows how blurry each distance is compared with that limit. Smaller apertures, shorter lenses and greater distances widen the zone. Past the pink H marker focusing closer than the hyperfocal distance stops infinity from being sharp.", 13, Optics.MUTED, false));
        col.addView(c4);
        return col;
    }

    void updateFocus() {
        double n = Optics.STOPS[apIdx];
        double coc = Optics.coc(sensor, cocIdx);
        double[] r = Optics.dof(focal, n, dist, coc);
        boolean inf = Double.isInfinite(r[1]);
        dofHead.setText(Optics.fmtDist(r[0], imp) + "  \u2192  " + Optics.fmtDist(r[1], imp));
        if (inf) {
            dofSub.setText("Sharp all the way to infinity. Nothing beyond the focus point is too blurry.");
        } else {
            double tot = r[1] - r[0];
            double front = dist - r[0];
            double pf = tot > 0 ? 100 * front / tot : 50;
            dofSub.setText("Depth of field " + Optics.fmtDist(tot, imp) + String.format(Locale.US,
                "  \u00B7  %.0f%% in front, %.0f%% behind", pf, 100 - pf));
        }
        dofView.set(focal, n, dist, coc, r, imp);
        stNear.setText(Optics.fmtDist(r[0], imp));
        stFar.setText(Optics.fmtDist(r[1], imp));
        stHyper.setText(Optics.fmtDist(r[2], imp));
        double s = Math.max(dist * 1000, focal * 1.05);
        double m = focal / (s - focal);
        stMag.setText(m >= 0.1 ? String.format(Locale.US, "%.2f\u00D7", m) : String.format(Locale.US, "1 : %.0f", 1 / m));
        stCoc.setText(String.format(Locale.US, "%.1f \u00B5m", coc * 1000));
        double airy = 1.342 * n;
        double pitch = Optics.pitchUm(sensor, mp);
        String dd;
        if (airy > 3 * pitch) dd = String.format(Locale.US, "soft (Airy %.1f \u00B5m)", airy);
        else if (airy > 2 * pitch) dd = String.format(Locale.US, "visible (Airy %.1f \u00B5m)", airy);
        else dd = String.format(Locale.US, "negligible (Airy %.1f \u00B5m)", airy);
        stDiff.setText(dd);
        stDiff.setTextColor(airy > 3 * pitch ? Optics.RED : airy > 2 * pitch ? Optics.AMBER : Optics.TEAL);
        for (int i = 0; i < 3; i++) mark(cocChips[i], i == cocIdx);
        String note = "";
        if (dist * 1000 < focal * 2) note = "Closer than most lenses can focus at this length (macro territory).";
        else if (r[0] <= 0.0005) note = "";
        dofNote.setText(note);
        dofNote.setVisibility(note.isEmpty() ? View.GONE : View.VISIBLE);
        updatePlanner();
    }

    void updatePlanner() {
        double nr = parse(planNear);
        double fr = parse(planFar);
        if (Double.isNaN(nr) || nr <= 0) {
            planOut.setText("Enter the nearest distance (" + unitName() + ").");
            planOut.setTextColor(Optics.MUTED);
            return;
        }
        double near = toM(nr);
        double far = Double.isNaN(fr) || fr <= 0 ? Double.POSITIVE_INFINITY : toM(fr);
        if (far <= near) {
            planOut.setText("Far must be bigger than near.");
            planOut.setTextColor(Optics.RED);
            return;
        }
        double coc = Optics.coc(sensor, cocIdx);
        for (int i = 0; i < Optics.STOPS.length; i++) {
            double n = Optics.STOPS[i];
            double s;
            if (Double.isInfinite(far)) {
                s = (focal * focal / (n * coc) + focal) / 1000.0;
            } else {
                s = 2 * near * far / (near + far);
            }
            double[] r = Optics.dof(focal, n, s, coc);
            if (r[0] <= near * 1.0005 && r[1] >= far * 0.9995) {
                final double fs = s;
                final int ai = i;
                planOut.setText("Focus at " + Optics.fmtDist(s, imp) + " with " + Optics.fmtN(n)
                    + " (sharp " + Optics.fmtDist(r[0], imp) + " \u2192 " + Optics.fmtDist(r[1], imp) + ")");
                planOut.setTextColor(Optics.TEAL);
                planOut.setOnClickListener(v -> {
                    dist = Math.min(200, Math.max(0.2, roundSig(fs)));
                    apIdx = ai;
                    changed();
                });
                return;
            }
        }
        planOut.setOnClickListener(null);
        planOut.setText("Not reachable at " + Optics.fmtF(focal) + " even at "
            + Optics.fmtN(Optics.STOPS[Optics.STOPS.length - 1]) + ". Use a wider lens, a bigger limit, or focus-stack.");
        planOut.setTextColor(Optics.RED);
    }

    // ---------------------------------------------------------------- view tab
    View buildView() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, 0, 0, dp(16));

        LinearLayout c1 = card();
        c1.addView(tv("ANGLE OF VIEW", 11, Optics.MUTED, true));
        fovHead = tv("", 22, Optics.AMBER, true);
        c1.addView(fovHead);
        fovView = new FovView(this);
        c1.addView(fovView, new LinearLayout.LayoutParams(-1, -2));
        fovStats = tv("", 14, Optics.TEXT, false);
        c1.addView(fovStats);
        col.addView(c1);

        LinearLayout c2 = card();
        c2.addView(tv("WHAT FITS AT THIS DISTANCE", 11, Optics.MUTED, true));
        sceneOut = tv("", 16, Optics.TEXT, true);
        sceneOut.setPadding(0, dp(4), 0, dp(2));
        c2.addView(sceneOut);
        c2.addView(tv("Uses the focus distance from the controls above.", 12, Optics.MUTED, false));
        col.addView(c2);

        LinearLayout c3 = card();
        c3.addView(tv("FRAMING HELPER", 11, Optics.MUTED, true));
        c3.addView(tv("How wide is the thing you want to fill the frame? Get the distance to stand with this lens, or the focal length you need from where you are standing.", 13, Optics.MUTED, false));
        LinearLayout fr = new LinearLayout(this);
        fr.setOrientation(LinearLayout.HORIZONTAL);
        fr.setPadding(0, dp(8), 0, dp(4));
        fr.setGravity(Gravity.CENTER_VERTICAL);
        subjW = numberField("subject width");
        fr.addView(subjW, new LinearLayout.LayoutParams(0, -2, 1f));
        fr.addView(tv("  " + "m / ft (as chosen)", 12, Optics.MUTED, false));
        c3.addView(fr);
        frameOut = tv("", 14, Optics.TEXT, false);
        c3.addView(frameOut);
        subjW.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable e) { updateView(); }
        });
        col.addView(c3);
        return col;
    }

    String nearestLens(double f) {
        double best = Optics.LADDER[0];
        for (double l : Optics.LADDER) if (Math.abs(Math.log(l / f)) < Math.abs(Math.log(best / f))) best = l;
        double[] common = {14, 16, 20, 24, 28, 35, 50, 70, 85, 100, 135, 150, 200, 300, 400, 600};
        best = common[0];
        for (double l : common) if (Math.abs(Math.log(l / f)) < Math.abs(Math.log(best / f))) best = l;
        return String.format(Locale.US, "%.0f mm", best);
    }

    void updateView() {
        double sw = Optics.SW[sensor], sh = Optics.SH[sensor];
        double hf = Optics.hFov(sw, focal);
        double vf = Optics.hFov(sh, focal);
        double df = Optics.hFov(Optics.diag(sensor), focal);
        fovHead.setText(String.format(Locale.US, "%.1f\u00B0 wide", hf));
        fovView.set(sw, focal);
        double crop = Optics.crop(sensor);
        String desc;
        double eq = focal * crop;
        if (eq < 24) desc = "ultra-wide";
        else if (eq < 40) desc = "wide";
        else if (eq < 65) desc = "standard";
        else if (eq < 135) desc = "short telephoto / portrait";
        else if (eq < 300) desc = "telephoto";
        else desc = "super-telephoto";
        fovStats.setText(String.format(Locale.US,
            "Horizontal %.1f\u00B0  \u00B7  Vertical %.1f\u00B0  \u00B7  Diagonal %.1f\u00B0\nCrop factor %.2f\u00D7  \u00B7  equivalent to %.0f mm on full frame (%s)",
            hf, vf, df, crop, eq, desc));
        double dmm = Math.max(dist * 1000, focal * 1.05);
        double wm = sw * (dmm - focal) / focal / 1000.0;
        double hm = sh * (dmm - focal) / focal / 1000.0;
        sceneOut.setText(Optics.fmtDist(wm, imp) + " \u00D7 " + Optics.fmtDist(hm, imp)
            + "  at  " + Optics.fmtDist(dist, imp));

        double w = parse(subjW);
        if (Double.isNaN(w) || w <= 0) {
            frameOut.setText("Type a subject width above.");
            frameOut.setTextColor(Optics.MUTED);
        } else {
            double wM = toM(w) * 1000.0;
            double standL = focal * (wM / sw) + focal;
            double standP = focal * (wM / sh) + focal;
            double needF = sw * dmm / (wM + sw);
            double needP = sh * dmm / (wM + sh);
            String t = "With your " + Optics.fmtF(focal) + ":\n  landscape  stand " + Optics.fmtDist(standL / 1000, imp)
                + " away\n  portrait  stand " + Optics.fmtDist(standP / 1000, imp) + " away\n"
                + "From " + Optics.fmtDist(dist, imp) + " you need about:\n  landscape  " + String.format(Locale.US, "%.0f mm", needF)
                + "  (nearest " + nearestLens(needF) + ")\n  portrait  " + String.format(Locale.US, "%.0f mm", needP)
                + "  (nearest " + nearestLens(needP) + ")";
            frameOut.setText(t);
            frameOut.setTextColor(Optics.TEXT);
        }
    }

    // ---------------------------------------------------------------- night tab
    View buildNight() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, 0, 0, dp(16));

        LinearLayout c1 = card();
        c1.addView(tv("STAR SHUTTER LIMIT", 11, Optics.MUTED, true));
        nightHead = tv("", 24, Optics.AMBER, true);
        c1.addView(nightHead);
        c1.addView(tv("Longest exposure before stars smear into trails, at the focal length and aperture above.", 13, Optics.MUTED, false));
        ruleView = new RuleView(this);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.setMargins(0, dp(8), 0, dp(4));
        c1.addView(ruleView, rl);
        nightStats = tv("", 14, Optics.TEXT, false);
        c1.addView(nightStats);
        c1.addView(tv("Camera resolution (megapixels)", 12, Optics.MUTED, false));
        LinearLayout mr = new LinearLayout(this);
        mr.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < MPS.length; i++) {
            final int idx = i;
            TextView t = chip(String.format(Locale.US, "%.0f MP", MPS[i]), v -> {
                mp = MPS[idx];
                changed();
            });
            mpChips.add(t);
            mr.addView(t);
        }
        c1.addView(hscroll(mr));
        col.addView(c1);

        LinearLayout c2 = card();
        c2.addView(tv("ND FILTER EXPOSURE", 11, Optics.MUTED, true));
        c2.addView(tv("Metered shutter speed without the filter", 12, Optics.MUTED, false));
        LinearLayout br = new LinearLayout(this);
        br.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < BASE_NAMES.length; i++) {
            final int idx = i;
            TextView t = chip(BASE_NAMES[i], v -> {
                baseT = BASES[idx];
                changed();
            });
            baseChips.add(t);
            br.addView(t);
        }
        c2.addView(hscroll(br));
        c2.addView(tv("Filter strength", 12, Optics.MUTED, false));
        LinearLayout nr = new LinearLayout(this);
        nr.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < NDS.length; i++) {
            final int idx = i;
            TextView t = chip("ND" + (1 << NDS[i]) + " \u00B7 " + NDS[i] + " st", v -> {
                ndStops = NDS[idx];
                changed();
            });
            ndChips.add(t);
            nr.addView(t);
        }
        c2.addView(hscroll(nr));
        ndOut = tv("", 22, Optics.TEAL, true);
        ndOut.setPadding(0, dp(8), 0, 0);
        c2.addView(ndOut);
        col.addView(c2);

        LinearLayout c3 = card();
        c3.addView(tv("DIFFRACTION CHECK", 11, Optics.MUTED, true));
        diffOut = tv("", 14, Optics.TEXT, false);
        diffOut.setPadding(0, dp(4), 0, 0);
        c3.addView(diffOut);
        col.addView(c3);

        LinearLayout c4 = card();
        c4.addView(tv("ABOUT THE RULES", 11, Optics.MUTED, true));
        c4.addView(tv("The old 500 rule (500 \u00F7 full-frame-equivalent focal length) is too generous for modern high-resolution sensors. The NPF rule also uses the aperture and the size of a pixel: (35\u00D7f-number + 30\u00D7pixel pitch in \u00B5m) \u00F7 focal length. Treat all of them as a guide near the celestial equator; stars near the poles move slower.", 13, Optics.MUTED, false));
        col.addView(c4);
        return col;
    }

    void updateNight() {
        double n = Optics.STOPS[apIdx];
        double pitch = Optics.pitchUm(sensor, mp);
        double crop = Optics.crop(sensor);
        double npf = (35 * n + 30 * pitch) / focal;
        double r500 = 500 / (focal * crop);
        double r300 = 300 / (focal * crop);
        nightHead.setText("NPF  " + Optics.fmtTime(npf));
        ruleView.set(n, pitch, crop, focal);
        nightStats.setText(String.format(Locale.US,
            "Pixel pitch %.2f \u00B5m at %.0f MP\n500 rule: %s    300 rule: %s\nNPF is %s than the 500 rule here.",
            pitch, mp, Optics.fmtTime(r500), Optics.fmtTime(r300), npf < r500 ? "stricter" : "looser"));
        for (int i = 0; i < mpChips.size(); i++) mark(mpChips.get(i), Math.abs(MPS[i] - mp) < 0.5);
        for (int i = 0; i < baseChips.size(); i++) mark(baseChips.get(i), Math.abs(BASES[i] - baseT) < BASES[i] * 1e-4);
        for (int i = 0; i < ndChips.size(); i++) mark(ndChips.get(i), NDS[i] == ndStops);
        double res = baseT * Math.pow(2, ndStops);
        ndOut.setText(Optics.fmtTime(baseT) + "  \u2192  " + Optics.fmtTime(res));
        double airy = 1.342 * n;
        double limitN = pitch * 2 / 1.342;
        diffOut.setText(String.format(Locale.US,
            "At %s the Airy disc is %.1f \u00B5m across, %.1f\u00D7 your pixel pitch. Diffraction starts to cost resolution beyond about %s on this camera.",
            Optics.fmtN(n), airy, airy / pitch, Optics.fmtN(Math.max(1, limitN))));
    }

    // ---------------------------------------------------------------- kit tab
    View buildKit() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, 0, 0, dp(16));
        LinearLayout c1 = card();
        c1.addView(tv("YOUR SETUPS", 11, Optics.MUTED, true));
        c1.addView(tv("Save the current sensor, lens, aperture and focus distance as a named setup (for example \"Portraits\" or \"Milky Way\"), then tap it later to bring it back.", 13, Optics.MUTED, false));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(chip("+ Save current setup", v -> saveDialog()));
        row.addView(chip("Share all", v -> shareKit()));
        c1.addView(hscroll(row));
        col.addView(c1);
        kitList = new LinearLayout(this);
        kitList.setOrientation(LinearLayout.VERTICAL);
        col.addView(kitList);
        return col;
    }

    void saveDialog() {
        final EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setText(String.format(Locale.US, "%.0f mm %s", focal, Optics.fmtN(Optics.STOPS[apIdx])));
        e.setSelectAllOnFocus(true);
        new AlertDialog.Builder(this)
            .setTitle("Name this setup")
            .setView(e)
            .setPositiveButton("Save", (d, w) -> {
                String name = e.getText().toString().trim().replace("|", "/").replace("\n", " ");
                if (name.isEmpty()) name = "Setup";
                kit.add(0, new String[] {name, "" + sensor, "" + focal, "" + apIdx, "" + dist, "" + mp});
                save();
                refreshKit();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    String describe(String[] k) {
        int s = Integer.parseInt(k[1]);
        double f = Double.parseDouble(k[2]);
        int a = Integer.parseInt(k[3]);
        double d = Double.parseDouble(k[4]);
        double[] r = Optics.dof(f, Optics.STOPS[a], d, Optics.coc(s, cocIdx));
        return Optics.SENSOR_SHORT[s] + " \u00B7 " + Optics.fmtF(f) + " " + Optics.fmtN(Optics.STOPS[a])
            + " \u00B7 focus " + Optics.fmtDist(d, imp) + "\nSharp " + Optics.fmtDist(r[0], imp) + " \u2192 " + Optics.fmtDist(r[1], imp);
    }

    void refreshKit() {
        kitList.removeAllViews();
        if (kit.isEmpty()) {
            TextView t = tv("Nothing saved yet.", 14, Optics.MUTED, false);
            t.setPadding(dp(20), dp(16), dp(20), dp(16));
            kitList.addView(t);
            return;
        }
        for (int i = 0; i < kit.size(); i++) {
            final int idx = i;
            final String[] k = kit.get(i);
            LinearLayout c = card();
            c.setOrientation(LinearLayout.HORIZONTAL);
            c.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout txt = new LinearLayout(this);
            txt.setOrientation(LinearLayout.VERTICAL);
            txt.addView(tv(k[0], 16, Optics.TEXT, true));
            String desc;
            try {
                desc = describe(k);
            } catch (Exception ex) {
                desc = "unreadable setup";
            }
            txt.addView(tv(desc, 13, Optics.MUTED, false));
            c.addView(txt, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView del = chip("\u2715", v -> {
                kit.remove(idx);
                save();
                refreshKit();
            });
            c.addView(del);
            c.setOnClickListener(v -> {
                try {
                    sensor = Integer.parseInt(k[1]);
                    focal = Double.parseDouble(k[2]);
                    apIdx = Integer.parseInt(k[3]);
                    dist = Double.parseDouble(k[4]);
                    mp = Double.parseDouble(k[5]);
                    changed();
                    showTab(0);
                } catch (Exception ex) {
                    // ignore corrupt entry
                }
            });
            kitList.addView(c);
        }
    }

    void shareKit() {
        if (kit.isEmpty()) return;
        StringBuilder sb = new StringBuilder("My lens setups (Lens Lab)\n");
        for (String[] k : kit) {
            try {
                sb.append("\n").append(k[0]).append(" - ").append(describe(k).replace("\n", ", "));
            } catch (Exception ex) {
                // skip
            }
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(i, "Share setups"));
    }

    // ---------------------------------------------------------------- state
    void updateAll() {
        updateFocus();
        updateView();
        updateNight();
    }

    void save() {
        StringBuilder sb = new StringBuilder();
        for (String[] k : kit) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(k[0]).append('|').append(k[1]).append('|').append(k[2]).append('|')
                .append(k[3]).append('|').append(k[4]).append('|').append(k[5]);
        }
        prefs.edit()
            .putInt("sensor", sensor)
            .putFloat("focal", (float) focal)
            .putInt("ap", apIdx)
            .putFloat("dist", (float) dist)
            .putFloat("mp", (float) mp)
            .putInt("coc", cocIdx)
            .putBoolean("imp", imp)
            .putFloat("baseT", (float) baseT)
            .putInt("nd", ndStops)
            .putString("kit", sb.toString())
            .apply();
    }

    void load() {
        sensor = Math.max(0, Math.min(Optics.SW.length - 1, prefs.getInt("sensor", 0)));
        focal = Math.max(8, Math.min(800, prefs.getFloat("focal", 50)));
        apIdx = Math.max(0, Math.min(Optics.STOPS.length - 1, prefs.getInt("ap", 12)));
        dist = Math.max(0.2, Math.min(200, prefs.getFloat("dist", 3)));
        mp = prefs.getFloat("mp", 24);
        cocIdx = Math.max(0, Math.min(2, prefs.getInt("coc", 1)));
        imp = prefs.getBoolean("imp", false);
        baseT = prefs.getFloat("baseT", (float) (1.0 / 60));
        ndStops = prefs.getInt("nd", 10);
        String s = prefs.getString("kit", "");
        kit.clear();
        if (s != null && !s.isEmpty()) {
            for (String line : s.split("\n")) {
                String[] p = line.split("\\|");
                if (p.length == 6) kit.add(p);
            }
        }
    }
}
