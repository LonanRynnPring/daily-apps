package com.dailyapps.sandfall;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.DateFormat;
import java.util.Date;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public class MainActivity extends Activity implements SensorEventListener, SimView.Listener {
    static final int PANEL = 0xFF181822;
    static final int CHIP = 0xFF2A2A3A;
    static final String[] SHAKE_NAMES = {"Shake: stir", "Shake: clear", "Shake: off"};

    SimView sim;
    SharedPreferences prefs;
    SensorManager sm;
    int cat = 0;
    int shakeMode = 0;
    long lastShake = 0;
    float fx = 0, fy = 9.8f;

    LinearLayout catRow, elemRow;
    TextView desc, pauseBtn, speedBtn, brushLabel, tiltBtn, shakeBtn;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(0xFF101018);
        getWindow().setNavigationBarColor(PANEL);
        prefs = getSharedPreferences("sandfall", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(PANEL);

        sim = new SimView(this);
        sim.listener = this;
        sim.tool = prefs.getInt("tool", E.SAND);
        sim.brushIdx = clampI(prefs.getInt("brush", 2), 0, SimView.BRUSHES.length - 1);
        sim.speedIdx = clampI(prefs.getInt("speed", 1), 0, SimView.SPEEDS.length - 1);
        sim.tilt = prefs.getBoolean("tilt", false);
        shakeMode = clampI(prefs.getInt("shake", 0), 0, 2);
        cat = E.categoryOf(sim.tool);
        if (cat < 0) {
            cat = 0;
            sim.tool = E.SAND;
        }
        root.addView(sim, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        catRow = new LinearLayout(this);
        catRow.setPadding(dp(6), dp(6), dp(6), dp(2));
        root.addView(scroller(catRow));
        elemRow = new LinearLayout(this);
        elemRow.setPadding(dp(6), dp(4), dp(6), dp(4));
        root.addView(scroller(elemRow));
        desc = new TextView(this);
        desc.setTextColor(0xFFA0A0C0);
        desc.setTextSize(12);
        desc.setPadding(dp(12), dp(2), dp(12), dp(4));
        desc.setMinLines(2);
        root.addView(desc);

        LinearLayout ctrl = new LinearLayout(this);
        ctrl.setPadding(dp(6), dp(2), dp(6), dp(8));
        root.addView(scroller(ctrl));

        pauseBtn = ctrlBtn(ctrl, "Pause", v -> {
            sim.paused = !sim.paused;
            pauseBtn.setText(sim.paused ? "Play" : "Pause");
        });
        ctrlBtn(ctrl, "Step", v -> {
            if (!sim.paused) {
                sim.paused = true;
                pauseBtn.setText("Play");
            }
            sim.stepOnce++;
        });
        speedBtn = ctrlBtn(ctrl, "", v -> {
            sim.speedIdx = (sim.speedIdx + 1) % SimView.SPEEDS.length;
            updateLabels();
        });
        ctrlBtn(ctrl, "−", v -> {
            if (sim.brushIdx > 0) sim.brushIdx--;
            updateLabels();
        });
        brushLabel = new TextView(this);
        brushLabel.setTextColor(Color.WHITE);
        brushLabel.setGravity(Gravity.CENTER);
        brushLabel.setTextSize(13);
        ctrl.addView(brushLabel, new LinearLayout.LayoutParams(dp(64), dp(44)));
        ctrlBtn(ctrl, "+", v -> {
            if (sim.brushIdx < SimView.BRUSHES.length - 1) sim.brushIdx++;
            updateLabels();
        });
        ctrlBtn(ctrl, "Undo", v -> {
            if (!sim.undo()) toast("Nothing to undo");
        });
        tiltBtn = ctrlBtn(ctrl, "", v -> {
            sim.tilt = !sim.tilt;
            if (!sim.tilt && sim.sim != null) sim.sim.gdir = 0;
            updateLabels();
            if (sim.tilt) toast("Gravity now follows the way you tilt your phone");
        });
        shakeBtn = ctrlBtn(ctrl, "", v -> {
            shakeMode = (shakeMode + 1) % 3;
            updateLabels();
        });
        ctrlBtn(ctrl, "Scenes", v -> chooseScene());
        ctrlBtn(ctrl, "Save", v -> slots(true));
        ctrlBtn(ctrl, "Load", v -> slots(false));
        TextView clr = ctrlBtn(ctrl, "Clear", v -> {
            sim.pushUndo();
            if (sim.sim != null) sim.sim.clear();
        });
        clr.setBackground(box(0xFF7A2626, 0));

        setContentView(root);
        buildCats();
        buildElems();
        updateLabels();
        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
    }

    static int clampI(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    HorizontalScrollView scroller(LinearLayout inner) {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        inner.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(inner);
        return hs;
    }

    GradientDrawable box(int color, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(10));
        if (stroke != 0) g.setStroke(dp(3), stroke);
        return g;
    }

    TextView ctrlBtn(LinearLayout parent, String text, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.WHITE);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), 0, dp(14), 0);
        t.setMinWidth(dp(44));
        t.setBackground(box(CHIP, 0));
        t.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            l.onClick(v);
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        p.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(t, p);
        return t;
    }

    void buildCats() {
        catRow.removeAllViews();
        for (int c = 0; c < E.CATS.length; c++) {
            final int idx = c;
            TextView t = new TextView(this);
            t.setText(E.CATS[c]);
            t.setTextSize(13);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(14), 0, dp(14), 0);
            boolean on = c == cat;
            t.setTextColor(on ? 0xFF101018 : 0xFFB0B0D0);
            t.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            t.setBackground(box(on ? 0xFFE0C068 : 0xFF22222E, 0));
            t.setOnClickListener(v -> {
                cat = idx;
                buildCats();
                buildElems();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
            p.setMargins(dp(3), 0, dp(3), 0);
            catRow.addView(t, p);
        }
    }

    void buildElems() {
        elemRow.removeAllViews();
        for (final int id : E.CAT_ITEMS[cat]) {
            int col = E.toolColor(id);
            TextView t = new TextView(this);
            t.setText(E.toolName(id));
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextSize(14);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(16), 0, dp(16), 0);
            t.setTextColor(isLight(col) ? 0xFF15151C : Color.WHITE);
            t.setBackground(box(col, id == sim.tool ? Color.WHITE : 0));
            t.setOnClickListener(v -> selectTool(id));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48));
            p.setMargins(dp(3), 0, dp(3), 0);
            elemRow.addView(t, p);
        }
        desc.setText(E.toolName(sim.tool) + ": " + E.toolDesc(sim.tool));
    }

    static boolean isLight(int c) {
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        return r * 0.299 + g * 0.587 + b * 0.114 > 150;
    }

    void selectTool(int id) {
        sim.tool = id;
        int c = E.categoryOf(id);
        if (c >= 0 && c != cat) {
            cat = c;
            buildCats();
        }
        buildElems();
    }

    void updateLabels() {
        speedBtn.setText("Speed " + SimView.SPEED_NAMES[sim.speedIdx]);
        brushLabel.setText("Brush " + SimView.BRUSHES[sim.brushIdx]);
        tiltBtn.setText(sim.tilt ? "Tilt: on" : "Tilt: off");
        tiltBtn.setBackground(box(sim.tilt ? 0xFF2E7D5B : CHIP, 0));
        shakeBtn.setText(SHAKE_NAMES[shakeMode]);
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    // ---- scenes and save slots ----

    void chooseScene() {
        new AlertDialog.Builder(this).setTitle("Load a scene")
                .setItems(Scenes.NAMES, (d, w) -> {
                    if (sim.sim == null) return;
                    sim.pushUndo();
                    Scenes.build(sim.sim, w);
                    if (w == 1 && !sim.tilt) toast("Turn on Tilt and flip your phone over");
                    if (w == 3) toast("Bridge the gap in the wire with Metal to set off the fuses");
                })
                .setNegativeButton("Cancel", null).show();
    }

    File slotFile(int n) {
        return new File(getFilesDir(), n == 0 ? "autosave.bin" : "slot" + n + ".bin");
    }

    void slots(final boolean save) {
        final String[] items = new String[3];
        DateFormat df = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
        for (int n = 1; n <= 3; n++) {
            File f = slotFile(n);
            items[n - 1] = "Slot " + n + "  ·  " + (f.exists() ? df.format(new Date(f.lastModified())) : "empty");
        }
        new AlertDialog.Builder(this).setTitle(save ? "Save world to…" : "Load world from…")
                .setItems(items, (d, w) -> {
                    int n = w + 1;
                    if (save) {
                        if (writeWorld(slotFile(n))) toast("Saved to slot " + n);
                        else toast("Could not save");
                    } else {
                        if (!slotFile(n).exists()) {
                            toast("Slot " + n + " is empty");
                            return;
                        }
                        sim.pushUndo();
                        if (readWorld(slotFile(n))) toast("Loaded slot " + n);
                        else toast("Could not load that slot");
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    boolean writeWorld(File f) {
        if (sim.sim == null) return false;
        try {
            DataOutputStream out = new DataOutputStream(new GZIPOutputStream(new FileOutputStream(f)));
            sim.sim.write(out);
            out.close();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    boolean readWorld(File f) {
        if (sim.sim == null || !f.exists()) return false;
        try {
            DataInputStream in = new DataInputStream(new GZIPInputStream(new FileInputStream(f)));
            boolean ok = sim.sim.read(in);
            in.close();
            return ok;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void onReady() {
        if (!readWorld(slotFile(0))) Scenes.build(sim.sim, 0);
    }

    @Override
    public void onPicked(int element) {
        selectTool(element);
        toast("Picked " + E.toolName(element));
    }

    // ---- lifecycle and sensors ----

    @Override
    protected void onResume() {
        super.onResume();
        Sensor a = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (a != null) sm.registerListener(this, a, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override
    protected void onPause() {
        super.onPause();
        sm.unregisterListener(this);
        writeWorld(slotFile(0));
        prefs.edit().putInt("tool", sim.tool).putInt("brush", sim.brushIdx).putInt("speed", sim.speedIdx)
                .putBoolean("tilt", sim.tilt).putInt("shake", shakeMode).apply();
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        float ax = e.values[0], ay = e.values[1], az = e.values[2];
        double g = Math.sqrt(ax * ax + ay * ay + az * az);
        long now = System.currentTimeMillis();
        if (g > 24 && now - lastShake > 900 && shakeMode != 2 && sim.sim != null) {
            lastShake = now;
            if (shakeMode == 0) {
                sim.sim.stir();
            } else {
                sim.pushUndo();
                sim.sim.clear();
            }
            sim.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }
        // low-pass for tilt gravity
        fx += (-ax - fx) * 0.15f;
        fy += (ay - fy) * 0.15f;
        if (!sim.tilt || sim.sim == null) return;
        double mag = Math.sqrt(fx * fx + fy * fy);
        if (mag < 4) return; // phone lying flat: keep the current direction
        double ang = Math.toDegrees(Math.atan2(fy, fx));
        double cur = 90 - 45 * sim.sim.gdir;
        double diff = ang - cur;
        while (diff > 180) diff -= 360;
        while (diff < -180) diff += 360;
        if (Math.abs(diff) > 30) {
            int k = (int) Math.round((90 - ang) / 45.0);
            k = ((k % 8) + 8) % 8;
            sim.sim.gdir = k;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) {}
}
