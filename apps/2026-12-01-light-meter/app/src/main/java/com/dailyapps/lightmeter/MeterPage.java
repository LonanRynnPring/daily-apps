package com.dailyapps.lightmeter;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

/** The main incident/manual exposure meter screen. */
final class MeterPage {
    private final MainActivity a;
    private final ScrollView root;
    private final GaugeView gauge;
    private final TextView bigResult, devText, contrastText, eqText, hint;
    private final Button srcSensor, srcManual, holdBtn, modeA, modeS, midBtn;
    private final Stepper isoSt, apSt, shSt, compSt;
    private final SeekBar manualBar;
    private final TextView manualLabel;
    private final LinearLayout manualRow;

    private boolean hold;
    private double heldLux = -1;
    private double markA = Double.NaN, markB = Double.NaN;

    // Results of the last update, for logging / sending to the ND page.
    double curEv100 = Double.NaN;
    double curShutter = Double.NaN;
    String curApLabel = "", curShLabel = "";

    MeterPage(MainActivity act) {
        a = act;
        root = new ScrollView(a);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 14);
        col.setPadding(pad, Ui.dp(a, 4), pad, pad);
        root.addView(col);

        // Source row
        LinearLayout srcRow = Ui.row(a);
        srcSensor = Ui.button(a, "Sensor", false);
        srcManual = Ui.button(a, "Manual EV", false);
        holdBtn = Ui.button(a, "Hold", false);
        srcRow.addView(srcSensor, Ui.weight(a, 3));
        srcRow.addView(srcManual, Ui.weight(a, 3));
        srcRow.addView(holdBtn, Ui.weight(a, 3));
        col.addView(srcRow, Ui.matchWrap(a, 4));
        srcSensor.setOnClickListener(v -> {
            if (!a.hasSensor) { this.hint.setText("This phone has no light sensor – use Manual EV or the Guide."); return; }
            a.source = 0; refresh();
        });
        srcManual.setOnClickListener(v -> { a.source = 1; hold = false; refresh(); });
        holdBtn.setOnClickListener(v -> toggleHold());

        gauge = new GaugeView(a);
        gauge.setOnClickListener(v -> toggleHold());
        col.addView(gauge, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 230)));

        manualRow = new LinearLayout(a);
        manualRow.setOrientation(LinearLayout.VERTICAL);
        manualLabel = Ui.text(a, "", 13, Ui.DIM);
        manualBar = new SeekBar(a);
        manualBar.setMax(270);
        manualBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (fromUser) { a.manualEv = (p - 60) / 10f; update(); }
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        manualRow.addView(manualLabel);
        manualRow.addView(manualBar, Ui.matchWrap(a, 2));
        col.addView(manualRow, Ui.matchWrap(a, 0));

        // Result card
        LinearLayout res = Ui.card(a);
        bigResult = Ui.text(a, "", 34, Ui.TEXT);
        bigResult.setTypeface(Typeface.DEFAULT_BOLD);
        bigResult.setGravity(Gravity.CENTER);
        devText = Ui.text(a, "", 13, Ui.DIM);
        devText.setGravity(Gravity.CENTER);
        res.addView(bigResult);
        res.addView(devText);
        col.addView(res, Ui.matchWrap(a, 8));

        hint = Ui.text(a, "", 12, Ui.DIM);
        hint.setGravity(Gravity.CENTER);
        col.addView(hint, Ui.matchWrap(a, 6));

        // Mode toggles
        LinearLayout modeRow = Ui.row(a);
        modeA = Ui.button(a, "Aperture priority", false);
        modeS = Ui.button(a, "Shutter priority", false);
        modeRow.addView(modeA, Ui.weight(a, 3));
        modeRow.addView(modeS, Ui.weight(a, 3));
        col.addView(modeRow, Ui.matchWrap(a, 10));
        modeA.setOnClickListener(v -> { a.mode = 0; update(); });
        modeS.setOnClickListener(v -> { a.mode = 1; update(); });

        isoSt = new Stepper(a, "ISO", dir -> {
            a.isoIdx = Exposure.step(a.isoIdx, dir, Exposure.ISO_LABELS.length, a.thirds); update();
        });
        isoSt.onTap = () -> a.pickFrom("ISO", Exposure.ISO_LABELS, a.isoIdx, w -> { a.isoIdx = w; update(); });
        col.addView(isoSt, Ui.matchWrap(a, 10));

        apSt = new Stepper(a, "Aperture", dir -> {
            a.mode = 0;
            a.apIdx = Exposure.step(a.apIdx, dir, Exposure.AP_LABELS.length, a.thirds); update();
        });
        apSt.onTap = () -> a.pickFrom("Aperture", prefixed("f/", Exposure.AP_LABELS), a.apIdx, w -> { a.mode = 0; a.apIdx = w; update(); });
        col.addView(apSt, Ui.matchWrap(a, 8));

        shSt = new Stepper(a, "Shutter", dir -> {
            a.mode = 1;
            // "+" means faster shutter, which is the next index.
            a.shIdx = Exposure.step(a.shIdx, dir, Exposure.SH_LABELS.length, a.thirds); update();
        });
        shSt.onTap = () -> a.pickFrom("Shutter speed", Exposure.SH_LABELS, a.shIdx, w -> { a.mode = 1; a.shIdx = w; update(); });
        col.addView(shSt, Ui.matchWrap(a, 8));

        compSt = new Stepper(a, "Comp.", dir -> {
            a.compThirds = Exposure.stepComp(a.compThirds, dir, a.thirds); update();
        });
        compSt.onTap = () -> { a.compThirds = 0; update(); };
        col.addView(compSt, Ui.matchWrap(a, 8));

        LinearLayout actions = Ui.row(a);
        Button logBtn = Ui.button(a, "Log this shot", true);
        Button ndBtn = Ui.button(a, "Send to Long / ND", false);
        actions.addView(logBtn, Ui.weight(a, 3));
        actions.addView(ndBtn, Ui.weight(a, 3));
        col.addView(actions, Ui.matchWrap(a, 12));
        logBtn.setOnClickListener(v -> logShot());
        ndBtn.setOnClickListener(v -> {
            if (Double.isNaN(curShutter)) return;
            a.ndBase = curShutter;
            a.showTab(1);
        });

        // Contrast card
        LinearLayout cc = Ui.card(a);
        cc.addView(Ui.heading(a, "Scene contrast"));
        cc.addView(Ui.text(a, "Meter the shadows and the highlights to see how many stops the scene spans.", 12, Ui.DIM));
        LinearLayout cr = Ui.row(a);
        Button ma = Ui.button(a, "Mark shadows", false);
        Button mb = Ui.button(a, "Mark highlights", false);
        cr.addView(ma, Ui.weight(a, 3));
        cr.addView(mb, Ui.weight(a, 3));
        cc.addView(cr, Ui.matchWrap(a, 8));
        contrastText = Ui.text(a, "", 14, Ui.TEXT);
        cc.addView(contrastText, Ui.matchWrap(a, 8));
        midBtn = Ui.button(a, "Expose for the midpoint", false);
        cc.addView(midBtn, Ui.matchWrap(a, 8));
        ma.setOnClickListener(v -> { markA = curEv100; a.buzz(15); updateContrast(); });
        mb.setOnClickListener(v -> { markB = curEv100; a.buzz(15); updateContrast(); });
        midBtn.setOnClickListener(v -> {
            if (Double.isNaN(markA) || Double.isNaN(markB)) return;
            a.source = 1;
            a.manualEv = (float) ((markA + markB) / 2.0);
            hold = false;
            refresh();
        });
        col.addView(cc, Ui.matchWrap(a, 14));

        // Equivalent exposures
        LinearLayout ec = Ui.card(a);
        ec.addView(Ui.heading(a, "Equivalent exposures"));
        eqText = Ui.text(a, "", 15, Ui.TEXT);
        eqText.setTypeface(Typeface.MONOSPACE);
        ec.addView(eqText);
        col.addView(ec, Ui.matchWrap(a, 14));

        updateContrast();
    }

    View view() { return root; }

    private static String[] prefixed(String p, String[] in) {
        String[] out = new String[in.length];
        for (int i = 0; i < in.length; i++) out[i] = p + in[i];
        return out;
    }

    private void toggleHold() {
        if (a.source != 0) return;
        if (!hold && a.lastLux < 0) return;
        hold = !hold;
        heldLux = a.lastLux;
        a.buzz(hold ? 30 : 12);
        update();
    }

    void onLux(double lux) {
        if (a.source == 0 && !hold) update();
    }

    double ev100() {
        if (a.source == 1) return a.manualEv;
        return a.sensorEv100(hold ? heldLux : a.lastLux);
    }

    void refresh() { update(); }

    void update() {
        boolean manual = a.source == 1;
        Ui.setSelected(a, srcSensor, !manual);
        Ui.setSelected(a, srcManual, manual);
        holdBtn.setEnabled(!manual);
        holdBtn.setAlpha(manual ? 0.4f : 1f);
        Ui.setSelected(a, holdBtn, hold && !manual);
        holdBtn.setText(hold && !manual ? "Held" : "Hold");
        Ui.setSelected(a, modeA, a.mode == 0);
        Ui.setSelected(a, modeS, a.mode == 1);
        manualRow.setVisibility(manual ? View.VISIBLE : View.GONE);
        manualBar.setProgress(Math.round(a.manualEv * 10f) + 60);
        manualLabel.setText("Manual EV₁₀₀: " + Exposure.fmt1(a.manualEv) + "   (drag, or pick a scene in Guide)");

        isoSt.setValue(Exposure.ISO_LABELS[a.isoIdx]);
        compSt.setValue(Exposure.compLabel(a.compThirds) + " EV");
        compSt.setActive(a.compThirds != 0);
        apSt.setActive(a.mode == 0);
        shSt.setActive(a.mode == 1);
        gauge.setHeld(hold && !manual);

        double ev = ev100();
        curEv100 = ev;
        if (Double.isNaN(ev)) {
            gauge.setEv(Double.NaN);
            gauge.setSub("waiting for sensor…");
            bigResult.setText("—");
            devText.setText("Point the screen towards the camera from where your subject stands.");
            apSt.setValue("f/" + Exposure.AP_LABELS[a.apIdx]);
            shSt.setValue(Exposure.SH_LABELS[a.shIdx]);
            eqText.setText("");
            curShutter = Double.NaN;
            return;
        }
        gauge.setEv(ev);
        if (manual) gauge.setSub("manual");
        else gauge.setSub(Exposure.formatLux(hold ? heldLux : a.lastLux));
        hint.setText(manual ? "Manual EV mode" :
                "Incident metering: hold the phone at the subject, screen facing the camera.");

        double iso = Exposure.isoValue(a.isoIdx);
        double evT = ev + Exposure.log2(iso / 100.0) - a.compThirds / 3.0;
        double pow = Math.pow(2, evT);

        if (a.mode == 0) {
            double n = Exposure.apValue(a.apIdx);
            double t = n * n / pow;
            curShutter = t;
            curApLabel = "f/" + Exposure.AP_LABELS[a.apIdx];
            apSt.setValue(curApLabel);
            double longest = Exposure.shValue(0), shortest = Exposure.shValue(Exposure.SH_LABELS.length - 1);
            if (t > longest * 1.12) {
                curShLabel = Exposure.formatTime(t);
                shSt.setValue("Bulb");
                bigResult.setText(curApLabel + "   " + curShLabel);
                devText.setText("Longer than 30 s – use Bulb. Send to Long / ND for a timer and film correction.");
                devText.setTextColor(Ui.ACCENT);
            } else if (t < shortest / 1.12) {
                curShLabel = Exposure.formatTime(t);
                shSt.setValue("1/8000");
                bigResult.setText(curApLabel + "   " + curShLabel);
                devText.setText("Too bright for 1/8000 – stop down, lower ISO or add an ND filter.");
                devText.setTextColor(Ui.RED);
            } else {
                int si = Exposure.nearestSh(t, a.thirds);
                a.shIdx = si;
                curShLabel = Exposure.SH_LABELS[si];
                shSt.setValue(curShLabel);
                bigResult.setText(curApLabel + "   " + curShLabel);
                double dev = Exposure.log2(Exposure.shValue(si) / t);
                setDev(dev, "exact " + Exposure.formatTime(t));
            }
        } else {
            double t = Exposure.shValue(a.shIdx);
            curShutter = t;
            curShLabel = Exposure.SH_LABELS[a.shIdx];
            shSt.setValue(curShLabel);
            double n = Math.sqrt(t * pow);
            int ai = Exposure.nearestAp(n, a.thirds);
            a.apIdx = ai;
            curApLabel = "f/" + Exposure.AP_LABELS[ai];
            apSt.setValue(curApLabel);
            bigResult.setText(curApLabel + "   " + curShLabel);
            if (n < Exposure.apValue(0) / 1.12) {
                devText.setText("Not enough light – slow the shutter or raise ISO (needs f/" + Exposure.fmt1(n) + ").");
                devText.setTextColor(Ui.RED);
            } else if (n > Exposure.apValue(Exposure.AP_LABELS.length - 1) * 1.12) {
                devText.setText("Too bright – use a faster shutter, lower ISO or an ND filter.");
                devText.setTextColor(Ui.RED);
            } else {
                double dev = 2 * Exposure.log2(n / Exposure.apValue(ai));
                setDev(dev, "exact f/" + Exposure.fmt1(n));
            }
        }
        updateEquivalents(pow);
        updateContrast();
    }

    private void setDev(double dev, String exact) {
        if (Math.abs(dev) < 0.05) {
            devText.setText("Spot on · " + exact);
            devText.setTextColor(Ui.GREEN);
        } else {
            devText.setText(Exposure.signed1(dev) + " EV vs. metered (" + (dev > 0 ? "brighter" : "darker") + ") · " + exact);
            devText.setTextColor(Ui.DIM);
        }
    }

    private void updateEquivalents(double pow) {
        StringBuilder sb = new StringBuilder();
        double longest = Exposure.shValue(0), shortest = Exposure.shValue(Exposure.SH_LABELS.length - 1);
        int count = 0;
        for (int i = 0; i < Exposure.AP_LABELS.length; i += 3) {
            double n = Exposure.apValue(i);
            double t = n * n / pow;
            String sh;
            if (t > longest * 1.12) sh = Exposure.formatTime(t) + " (bulb)";
            else if (t < shortest / 1.12) continue;
            else sh = Exposure.SH_LABELS[Exposure.nearestSh(t, true)];
            String ap = "f/" + Exposure.AP_LABELS[i];
            sb.append(String.format(java.util.Locale.US, "%-7s %s", ap, sh));
            sb.append(count % 2 == 1 ? "\n" : "     ");
            count++;
            if (t > 3600) break;
        }
        eqText.setText(count == 0 ? "Too bright for any standard setting." : sb.toString().trim());
    }

    private void updateContrast() {
        if (Double.isNaN(markA) && Double.isNaN(markB)) {
            contrastText.setText("No marks yet.");
            midBtn.setEnabled(false);
            midBtn.setAlpha(0.4f);
            return;
        }
        String s = "Shadows: " + (Double.isNaN(markA) ? "—" : "EV " + Exposure.fmt1(markA))
                + "    Highlights: " + (Double.isNaN(markB) ? "—" : "EV " + Exposure.fmt1(markB));
        boolean both = !Double.isNaN(markA) && !Double.isNaN(markB);
        midBtn.setEnabled(both);
        midBtn.setAlpha(both ? 1f : 0.4f);
        if (both) {
            double range = Math.abs(markB - markA);
            String verdict;
            if (range <= 5) verdict = "Fits slide film (≈5 stops) and everything else.";
            else if (range <= 8) verdict = "Fine for digital and negative film; too much for slide film.";
            else if (range <= 11) verdict = "Negative film can hold this; digital may clip – expose to protect highlights.";
            else verdict = "Very contrasty – add fill light, use a grad filter or bracket.";
            s += "\nRange: " + Exposure.fmt1(range) + " stops\n" + verdict;
        }
        contrastText.setText(s);
    }

    private void logShot() {
        if (Double.isNaN(curEv100)) return;
        final EditText et = new EditText(a);
        et.setHint("Note (subject, place, lens…)");
        new AlertDialog.Builder(a)
                .setTitle("Log " + curApLabel + "  " + curShLabel)
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    JSONObject o = new JSONObject();
                    try {
                        o.put("t", System.currentTimeMillis());
                        o.put("ev", Math.round(curEv100 * 10) / 10.0);
                        o.put("iso", Exposure.ISO_LABELS[a.isoIdx]);
                        o.put("ap", curApLabel);
                        o.put("sh", curShLabel);
                        o.put("comp", a.compThirds == 0 ? "" : Exposure.compLabel(a.compThirds));
                        o.put("src", a.source == 0 ? "sensor" : "manual");
                        o.put("note", et.getText().toString().trim());
                    } catch (JSONException ignored) {}
                    a.log.add(o);
                    a.buzz(20);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
