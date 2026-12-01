package com.dailyapps.lightmeter;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity implements SensorEventListener {
    SharedPreferences prefs;
    private SensorManager sm;
    private Sensor light;
    boolean hasSensor;

    MeterPage meter;
    NdPage nd;
    LogPage log;
    GuidePage guide;

    private FrameLayout content;
    private Button[] tabs;
    private View[] pages;
    int current = 0;

    // Shared settings / state
    int isoIdx, apIdx, shIdx, mode, compThirds, calibThirds, cIdx, source;
    boolean thirds;
    float manualEv;
    double ndBase;
    int ndMask, filmIdx;
    double lastLux = -1;

    private ToneGenerator tone;
    private Vibrator vib;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window win = getWindow();
        win.setStatusBarColor(Ui.BG);
        win.setNavigationBarColor(Ui.BG);

        prefs = getSharedPreferences("lightmeter", MODE_PRIVATE);
        isoIdx = prefs.getInt("iso", 12);
        apIdx = prefs.getInt("ap", 18);
        shIdx = prefs.getInt("sh", 36);
        mode = prefs.getInt("mode", 0);
        compThirds = prefs.getInt("comp", 0);
        calibThirds = prefs.getInt("calib", 0);
        cIdx = prefs.getInt("cidx", 0);
        source = prefs.getInt("source", 0);
        thirds = prefs.getBoolean("thirds", true);
        manualEv = prefs.getFloat("manualEv", 12f);
        ndBase = Double.longBitsToDouble(prefs.getLong("ndBase", Double.doubleToLongBits(1.0 / 125)));
        ndMask = prefs.getInt("ndMask", 1 << 4);
        filmIdx = prefs.getInt("film", 0);
        if (isoIdx < 0 || isoIdx >= Exposure.ISO_LABELS.length) isoIdx = 12;
        if (apIdx < 0 || apIdx >= Exposure.AP_LABELS.length) apIdx = 18;
        if (shIdx < 0 || shIdx >= Exposure.SH_LABELS.length) shIdx = 36;
        if (filmIdx < 0 || filmIdx >= Exposure.FILMS.length) filmIdx = 0;
        if (cIdx < 0 || cIdx >= Exposure.C_VALUES.length) cIdx = 0;

        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        light = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_LIGHT);
        hasSensor = light != null;
        if (!hasSensor) source = 1;

        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        try {
            tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 90);
        } catch (RuntimeException e) {
            tone = null;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        LinearLayout header = Ui.row(this);
        header.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 4));
        TextView title = Ui.text(this, "Light Meter", 22, Ui.TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button gear = Ui.button(this, "Calibrate", false);
        gear.setTextSize(13);
        gear.setOnClickListener(v -> showSettings());
        header.addView(gear, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40)));
        root.addView(header);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        meter = new MeterPage(this);
        nd = new NdPage(this);
        log = new LogPage(this);
        guide = new GuidePage(this);
        pages = new View[]{meter.view(), nd.view(), log.view(), guide.view()};
        for (View p : pages) {
            p.setVisibility(View.GONE);
            content.addView(p, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }

        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 8));
        bar.setBackgroundColor(Ui.CARD);
        String[] names = {"Meter", "Long / ND", "Log", "Guide"};
        tabs = new Button[names.length];
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            Button b = Ui.button(this, names[i], false);
            b.setTextSize(13);
            b.setOnClickListener(v -> showTab(idx));
            tabs[i] = b;
            bar.addView(b, Ui.weight(this, 3));
        }
        root.addView(bar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        setContentView(root);
        showTab(prefs.getInt("tab", 0));
        if (!hasSensor) {
            Toast.makeText(this, "No light sensor found – using manual EV", Toast.LENGTH_LONG).show();
        }
    }

    void showTab(int i) {
        if (i < 0 || i >= pages.length) i = 0;
        current = i;
        for (int k = 0; k < pages.length; k++) {
            pages[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
            Ui.setSelected(this, tabs[k], k == i);
        }
        if (i == 0) meter.refresh();
        if (i == 1) nd.refresh();
        if (i == 2) log.refresh();
        if (i == 3) guide.refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (light != null) sm.registerListener(this, light, SensorManager.SENSOR_DELAY_UI);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (light != null) sm.unregisterListener(this);
        save();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        nd.stop(false);
        if (tone != null) tone.release();
    }

    void save() {
        prefs.edit()
                .putInt("iso", isoIdx).putInt("ap", apIdx).putInt("sh", shIdx)
                .putInt("mode", mode).putInt("comp", compThirds).putInt("calib", calibThirds)
                .putInt("cidx", cIdx).putInt("source", source).putBoolean("thirds", thirds)
                .putFloat("manualEv", manualEv)
                .putLong("ndBase", Double.doubleToLongBits(ndBase))
                .putInt("ndMask", ndMask).putInt("film", filmIdx).putInt("tab", current)
                .apply();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        lastLux = event.values[0];
        meter.onLux(lastLux);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    /** EV100 straight from the sensor with calibration applied, or NaN. */
    double sensorEv100(double lux) {
        if (lux < 0) return Double.NaN;
        return Exposure.ev100FromLux(lux, Exposure.C_VALUES[cIdx]) + calibThirds / 3.0;
    }

    void buzz(long ms) {
        if (vib == null || !vib.hasVibrator()) return;
        if (Build.VERSION.SDK_INT >= 26) {
            vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } else {
            vib.vibrate(ms);
        }
    }

    void beep(int ms, boolean high) {
        if (tone == null) return;
        try {
            tone.startTone(high ? ToneGenerator.TONE_PROP_BEEP2 : ToneGenerator.TONE_PROP_BEEP, ms);
        } catch (RuntimeException ignored) {}
    }

    void pickFrom(String title, String[] items, int checked, java.util.function.IntConsumer onPick) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(items, checked, (d, which) -> { d.dismiss(); onPick.accept(which); })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        box.setPadding(p, p, p, p);
        box.setBackgroundColor(Ui.CARD);

        TextView info = Ui.text(this,
                "Phone light sensors vary a lot. Compare with a camera or handheld meter "
                        + "and nudge the offset until they agree, or type in the EV the other meter reads.",
                13, Ui.DIM);
        box.addView(info);

        final Stepper[] holder = new Stepper[1];
        final Stepper calibStepper = new Stepper(this, "Offset", dir -> {
            calibThirds = Math.max(-30, Math.min(30, calibThirds + dir));
            holder[0].setValue(Exposure.compLabel(calibThirds) + " EV");
            meter.refresh();
        });
        holder[0] = calibStepper;
        calibStepper.setValue(Exposure.compLabel(calibThirds) + " EV");
        box.addView(calibStepper, Ui.matchWrap(this, 12));

        Button match = Ui.button(this, "Match a reference EV…", false);
        match.setOnClickListener(v -> {
            if (lastLux < 0) {
                Toast.makeText(this, "No sensor reading yet", Toast.LENGTH_SHORT).show();
                return;
            }
            final EditText et = new EditText(this);
            et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
            et.setHint("EV at ISO 100, e.g. 12.3");
            new AlertDialog.Builder(this)
                    .setTitle("Reference EV₁₀₀")
                    .setView(et)
                    .setPositiveButton("Set", (d, w) -> {
                        try {
                            double target = Double.parseDouble(et.getText().toString().trim());
                            double raw = Exposure.ev100FromLux(lastLux, Exposure.C_VALUES[cIdx]);
                            calibThirds = (int) Math.max(-30, Math.min(30, Math.round((target - raw) * 3)));
                            calibStepper.setValue(Exposure.compLabel(calibThirds) + " EV");
                            meter.refresh();
                        } catch (NumberFormatException e) {
                            Toast.makeText(this, "Not a number", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        box.addView(match, Ui.matchWrap(this, 8));

        TextView cl = Ui.text(this, "Incident calibration constant (C)", 13, Ui.DIM);
        box.addView(cl, Ui.matchWrap(this, 14));
        final Button cBtn = Ui.button(this, Exposure.C_NAMES[cIdx], false);
        cBtn.setOnClickListener(v -> pickFrom("Calibration constant", Exposure.C_NAMES, cIdx, which -> {
            cIdx = which;
            cBtn.setText(Exposure.C_NAMES[cIdx]);
            meter.refresh();
        }));
        box.addView(cBtn, Ui.matchWrap(this, 6));

        TextView sl = Ui.text(this, "Scale steps", 13, Ui.DIM);
        box.addView(sl, Ui.matchWrap(this, 14));
        LinearLayout stepsRow = Ui.row(this);
        final Button full = Ui.button(this, "Full stops", false);
        final Button third = Ui.button(this, "1/3 stops", false);
        Ui.setSelected(this, full, !thirds);
        Ui.setSelected(this, third, thirds);
        full.setOnClickListener(v -> {
            thirds = false;
            apIdx = Exposure.nearestAp(Exposure.apValue(apIdx), false);
            shIdx = Exposure.nearestSh(Exposure.shValue(shIdx), false);
            isoIdx = Exposure.nearestIso(Exposure.isoValue(isoIdx), false);
            compThirds = Math.round(compThirds / 3f) * 3;
            Ui.setSelected(this, full, true);
            Ui.setSelected(this, third, false);
            meter.refresh();
        });
        third.setOnClickListener(v -> {
            thirds = true;
            Ui.setSelected(this, full, false);
            Ui.setSelected(this, third, true);
            meter.refresh();
        });
        stepsRow.addView(full, Ui.weight(this, 3));
        stepsRow.addView(third, Ui.weight(this, 3));
        box.addView(stepsRow, Ui.matchWrap(this, 6));

        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(box);
        new AlertDialog.Builder(this)
                .setTitle("Calibration & settings")
                .setView(sv)
                .setPositiveButton("Done", (d, w) -> save())
                .show();
    }
}
