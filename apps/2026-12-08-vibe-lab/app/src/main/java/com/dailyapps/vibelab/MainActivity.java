package com.dailyapps.vibelab;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    static final int BG = 0xFF0E1116, PANEL = 0xFF171C24, PANEL2 = 0xFF222A35;
    static final int TXT = 0xFFE6EDF3, MUTED = 0xFF8B98A5, TEAL = 0xFF4FD1C5, AMBER = 0xFFF6AD55;

    static final String[] VIEWS = {"Spectrum", "Waterfall", "Trace"};
    static final String[] AXES = {"X", "Y", "Z", "All axes"};
    static final int[] RANGES = {0, 10, 25, 50, 100, 200};
    static final int[] WINS = {256, 512, 1024, 2048};
    static final String[] WIN_NAMES = {"Quick", "Normal", "Fine", "Ultra"};
    static final String[] AVG_NAMES = {"Off", "Low", "Medium", "High"};
    static final float[] AVG_ALPHA = {1f, 0.5f, 0.25f, 0.1f};

    private Analyzer an;
    private Store store;
    private PlotView plot;
    private final Handler h = new Handler(Looper.getMainLooper());

    private TextView tvHz, tvRpm, tvAmp, tvRms, tvPeaks, tvStatus;
    private Button bView, bAxis, bRange, bWin, bAvg, bScale, bHold, bFreeze, bRec, bRef;
    private LinearLayout liveTab, savedTab, savedList;
    private ScrollView guideTab;
    private Button tLive, tSaved, tGuide;

    private int viewMode = 0, axis = 3, rangeIdx = 0, winIdx = 1, avgIdx = 1;
    private boolean log = false, holdOn = false, frozen = false;
    private float[] avg, holdArr;
    private long capEnd = 0;
    private double[] capSum;
    private int capCount;
    private double capRms;
    private double capFs, capDf;
    private Store.Rec ref;
    private Analyzer.Result last;

    private float d;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            step();
            h.postDelayed(this, 100);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        an = new Analyzer(this);
        store = new Store(this);
        buildUi();
        updateLabels();
        refreshSaved();
    }

    @Override
    protected void onResume() {
        super.onResume();
        an.reset();
        avg = null;
        holdArr = null;
        an.start();
        h.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(tick);
        an.stop();
    }

    // ---------------------------------------------------------------- UI

    private int dp(float v) {
        return (int) (v * d + 0.5f);
    }

    private GradientDrawable round(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(r * d);
        return g;
    }

    private Button btn(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(TXT);
        b.setTextSize(12.5f);
        b.setBackground(round(PANEL2, 10));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(4), 0, dp(4), 0);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout row(Button... bs) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (Button x : bs) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            r.addView(x, lp);
        }
        return r;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout readout(String label, TextView[] holder, int slot, int color) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setBackground(round(PANEL, 12));
        TextView v = text("--", 21, color, true);
        v.setGravity(Gravity.CENTER);
        TextView l = text(label, 10.5f, MUTED, false);
        l.setGravity(Gravity.CENTER);
        c.addView(v);
        c.addView(l);
        holder[slot] = v;
        return c;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(8), dp(8), dp(8), dp(4));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("Vibe Lab", 20, TXT, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tLive = btn("Live", new View.OnClickListener() {
            public void onClick(View v) { showTab(0); }
        });
        tSaved = btn("Saved", new View.OnClickListener() {
            public void onClick(View v) { showTab(1); }
        });
        tGuide = btn("Guide", new View.OnClickListener() {
            public void onClick(View v) { showTab(2); }
        });
        for (Button t : new Button[]{tLive, tSaved, tGuide}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(64), dp(34));
            lp.setMargins(dp(3), 0, dp(3), 0);
            head.addView(t, lp);
        }
        root.addView(head, new LinearLayout.LayoutParams(-1, dp(44)));

        FrameLayout body = new FrameLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));

        // ---- live tab
        liveTab = new LinearLayout(this);
        liveTab.setOrientation(LinearLayout.VERTICAL);
        TextView[] ro = new TextView[4];
        LinearLayout reads = new LinearLayout(this);
        reads.setOrientation(LinearLayout.HORIZONTAL);
        int[] cols = {TEAL, TEAL, AMBER, TXT};
        String[] labs = {"PEAK Hz", "RPM", "PEAK mg", "RMS mg"};
        for (int i = 0; i < 4; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(54), 1f);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            reads.addView(readout(labs[i], ro, i, cols[i]), lp);
        }
        tvHz = ro[0];
        tvRpm = ro[1];
        tvAmp = ro[2];
        tvRms = ro[3];
        liveTab.addView(reads, new LinearLayout.LayoutParams(-1, -2));

        plot = new PlotView(this);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, 0, 1f);
        plp.setMargins(dp(3), dp(3), dp(3), dp(3));
        liveTab.addView(plot, plp);

        tvStatus = text("", 11.5f, MUTED, false);
        tvStatus.setPadding(dp(6), 0, dp(6), 0);
        liveTab.addView(tvStatus);
        tvPeaks = text("", 12, TXT, false);
        tvPeaks.setTypeface(Typeface.MONOSPACE);
        tvPeaks.setPadding(dp(6), dp(2), dp(6), dp(2));
        tvPeaks.setMinLines(4);
        liveTab.addView(tvPeaks);

        bView = btn("", new View.OnClickListener() {
            public void onClick(View v) {
                viewMode = (viewMode + 1) % 3;
                plot.mode = viewMode;
                updateLabels();
            }
        });
        bAxis = btn("", new View.OnClickListener() {
            public void onClick(View v) {
                axis = (axis + 1) % 4;
                resetAvg();
                updateLabels();
            }
        });
        bRange = btn("", new View.OnClickListener() {
            public void onClick(View v) {
                rangeIdx = (rangeIdx + 1) % RANGES.length;
                updateLabels();
            }
        });
        bWin = btn("", new View.OnClickListener() {
            public void onClick(View v) {
                winIdx = (winIdx + 1) % WINS.length;
                resetAvg();
                updateLabels();
            }
        });
        bAvg = btn("", new View.OnClickListener() {
            public void onClick(View v) {
                avgIdx = (avgIdx + 1) % AVG_NAMES.length;
                updateLabels();
            }
        });
        bScale = btn("", new View.OnClickListener() {
            public void onClick(View v) {
                log = !log;
                plot.logScale = log;
                updateLabels();
            }
        });
        bHold = btn("", new View.OnClickListener() {
            public void onClick(View v) {
                holdOn = !holdOn;
                holdArr = null;
                plot.hold = null;
                updateLabels();
            }
        });
        bFreeze = btn("", new View.OnClickListener() {
            public void onClick(View v) {
                frozen = !frozen;
                updateLabels();
            }
        });
        bRec = btn("", new View.OnClickListener() {
            public void onClick(View v) {
                if (capEnd > 0) {
                    capEnd = 0;
                } else {
                    capEnd = System.currentTimeMillis() + 5000;
                    capSum = null;
                    capCount = 0;
                    capRms = 0;
                }
                updateLabels();
            }
        });
        bRef = btn("", new View.OnClickListener() {
            public void onClick(View v) {
                setRef(null);
            }
        });
        liveTab.addView(row(bView, bAxis, bRange));
        liveTab.addView(row(bWin, bAvg, bScale));
        liveTab.addView(row(bHold, bFreeze, bRec, bRef));
        body.addView(liveTab, new FrameLayout.LayoutParams(-1, -1));

        // ---- saved tab
        savedTab = new LinearLayout(this);
        savedTab.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        savedList = new LinearLayout(this);
        savedList.setOrientation(LinearLayout.VERTICAL);
        sv.addView(savedList, new ViewGroup.LayoutParams(-1, -2));
        savedTab.addView(sv, new LinearLayout.LayoutParams(-1, -1));
        body.addView(savedTab, new FrameLayout.LayoutParams(-1, -1));

        // ---- guide tab
        guideTab = new ScrollView(this);
        TextView g = text(GUIDE, 14, TXT, false);
        g.setLineSpacing(0, 1.15f);
        g.setPadding(dp(10), dp(10), dp(10), dp(20));
        guideTab.addView(g);
        body.addView(guideTab, new FrameLayout.LayoutParams(-1, -1));

        setContentView(root);
        showTab(0);
    }

    private void showTab(int t) {
        liveTab.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        savedTab.setVisibility(t == 1 ? View.VISIBLE : View.GONE);
        guideTab.setVisibility(t == 2 ? View.VISIBLE : View.GONE);
        tLive.setBackground(round(t == 0 ? 0xFF2B6F69 : PANEL2, 10));
        tSaved.setBackground(round(t == 1 ? 0xFF2B6F69 : PANEL2, 10));
        tGuide.setBackground(round(t == 2 ? 0xFF2B6F69 : PANEL2, 10));
        if (t == 1) refreshSaved();
    }

    private void resetAvg() {
        avg = null;
        holdArr = null;
        plot.hold = null;
    }

    private void updateLabels() {
        bView.setText("View: " + VIEWS[viewMode]);
        bAxis.setText("Axis: " + AXES[axis]);
        bRange.setText(RANGES[rangeIdx] == 0 ? "Range: auto" : "0-" + RANGES[rangeIdx] + " Hz");
        bWin.setText("Detail: " + WIN_NAMES[winIdx]);
        bAvg.setText("Smooth: " + AVG_NAMES[avgIdx]);
        bScale.setText(log ? "Scale: log" : "Scale: linear");
        bHold.setText(holdOn ? "Peak hold: on" : "Peak hold");
        bHold.setBackground(round(holdOn ? 0xFF7A5A1E : PANEL2, 10));
        bFreeze.setText(frozen ? "Resume" : "Freeze");
        bFreeze.setBackground(round(frozen ? 0xFF2B6F69 : PANEL2, 10));
        bRec.setText(capEnd > 0 ? "Rec..." : "Rec 5 s");
        bRec.setBackground(round(capEnd > 0 ? 0xFF8A2F2F : PANEL2, 10));
        bRef.setText(ref == null ? "No ref" : "Ref x");
        bRef.setBackground(round(ref == null ? PANEL2 : 0xFF5B3F8C, 10));
        bRef.setEnabled(ref != null);
    }

    private void setRef(Store.Rec r) {
        ref = r;
        plot.refPts = r == null ? null : r.pts;
        plot.refNyq = r == null ? 0 : r.nyq;
        updateLabels();
    }

    // ---------------------------------------------------------------- analysis

    private void step() {
        if (!an.available) {
            tvStatus.setText("No accelerometer found on this device.");
            plot.message = "No accelerometer";
            plot.invalidate();
            return;
        }
        if (frozen) return;
        Analyzer.Result r = an.compute(axis, WINS[winIdx]);
        if (r == null) {
            int pct = (int) (an.warm * 100);
            plot.message = "Collecting samples... " + pct + "%";
            tvStatus.setText(plot.message);
            plot.invalidate();
            return;
        }
        last = r;
        float alpha = AVG_ALPHA[avgIdx];
        if (avg == null || avg.length != r.amp.length) {
            avg = r.amp.clone();
        } else {
            for (int k = 0; k < avg.length; k++) avg[k] = alpha * r.amp[k] + (1 - alpha) * avg[k];
        }
        if (holdOn) {
            if (holdArr == null || holdArr.length != avg.length) holdArr = avg.clone();
            else for (int k = 0; k < avg.length; k++) if (avg[k] > holdArr[k]) holdArr[k] = avg[k];
            plot.hold = holdArr;
        } else {
            plot.hold = null;
        }
        double fmax = RANGES[rangeIdx] == 0 ? r.nyq : Math.min(RANGES[rangeIdx], r.nyq);
        plot.fmax = fmax;
        plot.trace = r.trace;
        plot.traceFs = r.fs;
        Analyzer.Peak[] peaks = Analyzer.findPeaks(avg, r.df, 5);
        plot.peaks = peaks;
        plot.setSpectrum(avg, r.df);

        if (peaks.length > 0) {
            tvHz.setText(String.format(Locale.US, "%.1f", peaks[0].f));
            tvRpm.setText(String.format(Locale.US, "%.0f", peaks[0].f * 60));
            tvAmp.setText(Analyzer.mg(peaks[0].a));
        } else {
            tvHz.setText("--");
            tvRpm.setText("--");
            tvAmp.setText("--");
        }
        tvRms.setText(Analyzer.mg(r.rms));
        tvStatus.setText(String.format(Locale.US, "Sample rate %.0f Hz  |  range to %.0f Hz  |  resolution %.2f Hz  |  %s",
                r.fs, r.nyq, r.fs / r.window, r.fs < 150 ? "tip: sensor rate is limited" : "good rate"));
        tvPeaks.setText(peakText(peaks));

        if (capEnd > 0) accumulate(r);
    }

    private String peakText(Analyzer.Peak[] peaks) {
        StringBuilder sb = new StringBuilder();
        if (peaks.length == 0) {
            sb.append("No clear vibration peak.\nPut the phone on the machine, flat\nand still, then watch the spectrum.");
            return sb.toString();
        }
        double f0 = peaks[0].f;
        for (int i = 0; i < peaks.length && i < 4; i++) {
            Analyzer.Peak p = peaks[i];
            sb.append(String.format(Locale.US, "%d. %6.1f Hz %6.0f rpm %7s mg", i + 1, p.f, p.f * 60, Analyzer.mg(p.a)));
            if (i > 0) {
                double ratio = p.f / f0;
                long nr = Math.round(ratio);
                if (nr >= 2 && Math.abs(ratio - nr) < 0.04 * nr) sb.append("  = ").append(nr).append("x #1");
                else if (ratio > 0.3 && ratio < 0.7 && Math.abs(1 / ratio - 2) < 0.1) sb.append("  = 1/2 of #1");
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    private void accumulate(Analyzer.Result r) {
        if (capSum == null || capSum.length != r.amp.length) {
            capSum = new double[r.amp.length];
            capCount = 0;
            capRms = 0;
        }
        for (int k = 0; k < r.amp.length; k++) capSum[k] += (double) r.amp[k] * r.amp[k];
        capCount++;
        capRms += r.rms;
        capFs = r.fs;
        capDf = r.df;
        long left = capEnd - System.currentTimeMillis();
        if (left > 0) {
            bRec.setText("Rec " + (left / 1000 + 1) + " s");
            return;
        }
        capEnd = 0;
        float[] a = new float[capSum.length];
        for (int k = 0; k < a.length; k++) a[k] = (float) Math.sqrt(capSum[k] / capCount);
        Analyzer.Peak[] pk = Analyzer.findPeaks(a, capDf, 1);
        final Store.Rec rec = new Store.Rec();
        rec.time = System.currentTimeMillis();
        rec.name = "Vibration " + new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(rec.time));
        if (pk.length > 0) {
            rec.peakF = pk[0].f;
            rec.peakA = pk[0].a;
        }
        rec.rms = capRms / capCount;
        rec.axis = AXES[axis];
        rec.nyq = capFs / 2;
        int n = 256;
        rec.pts = new float[n];
        for (int i = 0; i < n; i++) {
            int k0 = (int) ((long) i * (a.length - 1) / n);
            int k1 = (int) ((long) (i + 1) * (a.length - 1) / n);
            float m = 0;
            for (int k = k0; k <= k1 && k < a.length; k++) if (a[k] > m) m = a[k];
            rec.pts[i] = m;
        }
        updateLabels();
        askName(rec, true);
    }

    private void askName(final Store.Rec rec, final boolean isNew) {
        final EditText et = new EditText(this);
        et.setText(rec.name);
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setSelectAllOnFocus(true);
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(isNew ? "Save measurement" : "Rename");
        b.setMessage(isNew ? rec.summary() : null);
        b.setView(et);
        b.setPositiveButton("Save", new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dlg, int w) {
                String s = et.getText().toString().trim();
                if (s.length() > 0) rec.name = s;
                if (isNew) store.add(rec);
                else store.save();
                refreshSaved();
            }
        });
        b.setNegativeButton(isNew ? "Discard" : "Cancel", null);
        b.show();
    }

    // ---------------------------------------------------------------- saved

    private void refreshSaved() {
        savedList.removeAllViews();
        if (store.all().isEmpty()) {
            TextView t = text("No saved measurements yet.\n\nOn the Live tab press Rec 5 s while the phone sits on a machine. The averaged spectrum is saved here, and you can overlay it later as a reference to see whether a repair or balancing job helped.", 14, MUTED, false);
            t.setPadding(dp(12), dp(16), dp(12), dp(16));
            savedList.addView(t);
            return;
        }
        SimpleDateFormat sdf = new SimpleDateFormat("d MMM yyyy HH:mm", Locale.getDefault());
        for (final Store.Rec r : store.all()) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(round(PANEL, 12));
            card.setPadding(dp(12), dp(10), dp(12), dp(6));
            card.addView(text(r.name, 16, TXT, true));
            card.addView(text(sdf.format(new Date(r.time)), 11.5f, MUTED, false));
            TextView s = text(r.summary(), 12.5f, TEAL, false);
            s.setPadding(0, dp(4), 0, dp(4));
            card.addView(s);
            card.addView(row(
                    btn("Compare", new View.OnClickListener() {
                        public void onClick(View v) {
                            setRef(r);
                            showTab(0);
                        }
                    }),
                    btn("Rename", new View.OnClickListener() {
                        public void onClick(View v) {
                            askName(r, false);
                        }
                    }),
                    btn("Share", new View.OnClickListener() {
                        public void onClick(View v) {
                            share(r);
                        }
                    }),
                    btn("Delete", new View.OnClickListener() {
                        public void onClick(View v) {
                            if (ref == r) setRef(null);
                            store.remove(r);
                            refreshSaved();
                        }
                    })));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(dp(3), dp(4), dp(3), dp(4));
            savedList.addView(card, lp);
        }
    }

    private void share(Store.Rec r) {
        StringBuilder sb = new StringBuilder();
        sb.append("Vibe Lab - ").append(r.name).append('\n');
        sb.append(new SimpleDateFormat("d MMM yyyy HH:mm", Locale.getDefault()).format(new Date(r.time))).append('\n');
        sb.append(r.summary()).append("\n\nfrequency_hz,amplitude_mg\n");
        for (int i = 0; i < r.pts.length; i++) {
            sb.append(String.format(Locale.US, "%.2f,%.3f\n", r.nyq * (i + 0.5) / r.pts.length, r.pts[i]));
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "Vibe Lab: " + r.name);
        i.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(i, "Share measurement"));
    }

    static final String GUIDE =
            "HOW IT WORKS\n"
            + "Your phone's accelerometer samples hundreds of times a second. Vibe Lab resamples that into an even stream, applies a Hann window and runs an FFT to show how strongly each frequency is shaking the phone (in milli-g). The tallest peak is read out as Hz and as RPM (Hz x 60).\n\n"
            + "GOOD THINGS TO MEASURE\n"
            + "- Washing machine spin: lay the phone flat on the lid. The big peak is the drum speed. A tall peak at that speed means an unbalanced load.\n"
            + "- Fans, extractor fans, PC and server fans: the peak is the rotation rate, with blade-pass peaks at multiples.\n"
            + "- Car idle: tape or wedge the phone on the dash or bonnet. A four-stroke engine's main firing frequency is RPM/60 x (cylinders/2).\n"
            + "- Drills, pumps, compressors, bike trainers, treadmills, sub-woofers on a shelf, floors near a road.\n\n"
            + "TIPS\n"
            + "- Put the phone flat and firm, screen up, on a hard surface. Soft surfaces damp the vibration.\n"
            + "- Axis 'All' combines X, Y and Z so orientation does not matter. Pick one axis to find the direction of the shaking.\n"
            + "- Detail sets the window: Ultra resolves close peaks (about 0.1 Hz) but reacts slower; Quick reacts fast.\n"
            + "- Smooth averages successive spectra to calm noisy readings. Peak hold keeps the highest value seen at each frequency, great for a run-up or coast-down.\n"
            + "- Waterfall scrolls time downwards, so a sweep shows as a bright diagonal line.\n"
            + "- Touch the plot to read a frequency, double-tap to clear the cursor.\n"
            + "- Rec 5 s averages five seconds and saves it. Use Compare in Saved to overlay it in purple and check a before-and-after.\n\n"
            + "LIMITS\n"
            + "Phones sample at 100-500 Hz, so you can see up to half that rate. Higher frequencies fold back (alias) to lower ones. The rate is shown under the plot. The numbers are for guidance only, not a calibrated instrument.\n";
}
