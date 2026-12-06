package com.dailyapps.whistler;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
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
import android.widget.Toast;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity {
    private static final int BG = 0xFF0F1720, CARD = 0xFF1A2633, ACCENT = 0xFF3DDBD9, TEXT = 0xFFE8EEF4,
            DIM = 0xFF8DA0B3, WARM = 0xFFFFB454, RED = 0xFFFF5C6C, BTN = 0xFF263748;
    private static final int SCREEN_HOME = 0, SCREEN_RESULT = 1, SCREEN_LIB = 2;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private float density;
    private SharedPreferences prefs;
    private FrameLayout content;
    private int screen = SCREEN_HOME;

    // recording
    private final WhistleIn rec = new WhistleIn();
    private final Synth synth = new Synth();
    private LiveView live;
    private TextView status;
    private Button recBtn;
    private boolean recording;
    private int scanned;
    private int lastVoiced = -1;
    private int sens = 1;
    private boolean autoStop = true;

    // current take
    private List<Note> notes = new ArrayList<>();
    private float[] trace;
    private int traceN;
    private double t0, offset;
    private String name = "";
    private int bpm = 100;
    private boolean snap = true;
    private int inst = 0;
    private List<KeyFinder.Cand> cands = new ArrayList<>();
    private int keySel;
    private int selNote = -1;
    private long takeId = -1;
    private boolean showDegrees = true;

    // result widgets
    private RollView roll;
    private LinearLayout keyBox;
    private TextView melody, selInfo, bpmText;
    private Button playBtn;
    private Button saveBtn;
    private boolean playingScale;
    private double[] playMap;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        density = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences("whistler", MODE_PRIVATE);
        sens = prefs.getInt("sens", 1);
        autoStop = prefs.getBoolean("autostop", true);
        inst = prefs.getInt("inst", 0);
        snap = prefs.getBoolean("snap", true);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        content = new FrameLayout(this);
        content.setBackgroundColor(BG);
        setContentView(content);
        showHome();
        ui.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (recording) cancelRecording();
        stopPlay();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    public void onBackPressed() {
        if (recording) { cancelRecording(); return; }
        if (screen != SCREEN_HOME) { stopPlay(); showHome(); return; }
        super.onBackPressed();
    }

    // ---------------------------------------------------------------- helpers
    private int dp(float v) { return (int) (v * density + 0.5f); }

    private TextView tv(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private GradientDrawable round(int c, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(c);
        g.setCornerRadius(dp(r));
        return g;
    }

    private Button btn(String s, int bg, int fg, View.OnClickListener l) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(s);
        b.setTextColor(fg);
        b.setTextSize(14);
        b.setBackground(round(bg, 10));
        b.setMinHeight(0);
        b.setMinimumHeight(dp(44));
        b.setMinWidth(0);
        b.setMinimumWidth(dp(44));
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(14), dp(12), dp(14), dp(12));
        l.setBackground(round(CARD, 14));
        return l;
    }

    private LinearLayout.LayoutParams lp(int w, int h, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(top);
        return p;
    }

    private LinearLayout.LayoutParams weight(int left) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.leftMargin = dp(left);
        return p;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout screenRoot() {
        content.removeAllViews();
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(22), dp(16), dp(24));
        sv.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return col;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    // ---------------------------------------------------------------- home
    private void showHome() {
        screen = SCREEN_HOME;
        stopPlay();
        roll = null;
        LinearLayout col = screenRoot();
        col.addView(tv("Whistler", 30, ACCENT));
        ((TextView) col.getChildAt(0)).setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(tv("Whistle a tune. Get the notes and the key.", 14, DIM));

        LinearLayout c = card();
        c.setPadding(0, 0, 0, 0);
        live = new LiveView(this);
        live.setSource(rec);
        c.addView(live, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(250)));
        col.addView(c, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 16));

        status = tv("Tap the button and whistle a tune", 15, TEXT);
        status.setGravity(Gravity.CENTER);
        col.addView(status, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 14));

        recBtn = new Button(this);
        recBtn.setAllCaps(false);
        recBtn.setTextSize(28);
        recBtn.setTextColor(Color.WHITE);
        recBtn.setOnClickListener(v -> toggleRecord());
        LinearLayout.LayoutParams rp = lp(dp(84), dp(84), 10);
        rp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(recBtn, rp);
        styleRecBtn();

        LinearLayout opts = card();
        opts.addView(tv("Sensitivity (raise it if your whistle is quiet)", 12, DIM));
        LinearLayout r1 = row();
        final String[] sn = {"Low", "Medium", "High"};
        final Button[] sb = new Button[3];
        for (int i = 0; i < 3; i++) {
            final int k = i;
            sb[i] = btn(sn[i], i == sens ? ACCENT : BTN, i == sens ? 0xFF0B1118 : TEXT, v -> {
                sens = k;
                prefs.edit().putInt("sens", k).apply();
                for (int j = 0; j < 3; j++) {
                    sb[j].setBackground(round(j == sens ? ACCENT : BTN, 10));
                    sb[j].setTextColor(j == sens ? 0xFF0B1118 : TEXT);
                }
            });
            r1.addView(sb[i], weight(i == 0 ? 0 : 8));
        }
        opts.addView(r1, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 6));
        final Button auto = btn(autoStop ? "Auto-stop after a pause: ON" : "Auto-stop after a pause: OFF",
                BTN, TEXT, null);
        auto.setOnClickListener(v -> {
            autoStop = !autoStop;
            prefs.edit().putBoolean("autostop", autoStop).apply();
            auto.setText(autoStop ? "Auto-stop after a pause: ON" : "Auto-stop after a pause: OFF");
        });
        opts.addView(auto, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 8));
        col.addView(opts, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 16));

        LinearLayout r2 = row();
        int saved = Store.load(prefs).size();
        r2.addView(btn("Library (" + saved + ")", BTN, TEXT, v -> showLibrary()), weight(0));
        r2.addView(btn("Try a demo tune", BTN, TEXT, v -> loadDemo()), weight(10));
        col.addView(r2, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 12));

        TextView tips = tv("Tips: whistle clearly with one note at a time, ideally 5 to 40 seconds. Tongue repeated notes (\"too too\") "
                + "so they come out separate. Whistling is relative pitch, so Whistler also works out how far you drift from "
                + "concert tuning and corrects for it before naming the key.", 12, DIM);
        col.addView(tips, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 16));
    }

    private void styleRecBtn() {
        if (recBtn == null) return;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(recording ? 0xFF3A4656 : RED);
        recBtn.setBackground(g);
        recBtn.setText(recording ? "■" : "●");
    }

    private void toggleRecord() {
        if (recording) { finishRecording(); return; }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7);
            return;
        }
        startRecording();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == 7) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) startRecording();
            else toast("Microphone permission is needed to hear your whistle");
        }
    }

    private void startRecording() {
        if (screen != SCREEN_HOME) return;
        rec.gate = sens == 0 ? 0.02f : (sens == 1 ? 0.01f : 0.004f);
        scanned = 0;
        lastVoiced = -1;
        live.reset();
        rec.start();
        recording = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        styleRecBtn();
    }

    private void cancelRecording() {
        rec.stop();
        recording = false;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        styleRecBtn();
        if (status != null) status.setText("Tap the button and whistle a tune");
    }

    private void finishRecording() {
        rec.stop();
        recording = false;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        styleRecBtn();
        int n = rec.count;
        float[] tr = new float[n];
        System.arraycopy(rec.track, 0, tr, 0, n);
        Transcriber.Result res = Transcriber.transcribe(tr, n, WhistleIn.HOP_SEC);
        if (res.notes.size() < 2) {
            status.setText("Didn't catch a whistle. Try again, a bit louder or closer.");
            return;
        }
        trace = tr;
        traceN = n;
        t0 = res.t0;
        offset = res.offset;
        notes = res.notes;
        bpm = Transcriber.estimateBpm(notes);
        name = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date());
        takeId = -1;
        selNote = -1;
        keySel = 0;
        showResult();
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (live != null && screen == SCREEN_HOME) live.invalidate();
            if (recording && screen == SCREEN_HOME) {
                int n = rec.count;
                for (; scanned < n; scanned++) if (rec.track[scanned] > 0) lastVoiced = scanned;
                float secs = n * WhistleIn.HOP_SEC;
                String t = String.format(Locale.US, "%d:%02d", (int) secs / 60, (int) secs % 60);
                if (lastVoiced < 0) status.setText("Listening " + t + "  ·  whistle when ready");
                else status.setText("Listening " + t + "  ·  tap ■ when finished");
                if (rec.error) {
                    cancelRecording();
                    toast("Could not open the microphone");
                } else if (!rec.running) {
                    finishRecording();
                } else if (autoStop && lastVoiced >= 0 && (n - lastVoiced) * WhistleIn.HOP_SEC > 2.5f) {
                    finishRecording();
                }
            }
            ui.postDelayed(this, 40);
        }
    };

    // ---------------------------------------------------------------- demo
    private void loadDemo() {
        int[] midi = {78, 78, 79, 81, 81, 79, 78, 76, 74, 74, 76, 78, 78, 76, 76};
        double[] beats = {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1.5, 0.5, 2};
        Random r = new Random(5);
        double spb = 0.6;
        notes = new ArrayList<>();
        double pos = 0;
        for (int i = 0; i < midi.length; i++) {
            double jitter = (r.nextDouble() - 0.5) * 0.06;
            double st = Math.max(0, pos * spb + jitter);
            double du = beats[i] * spb * 0.9;
            if (i == 13) { du = beats[i] * spb * 0.8; }
            notes.add(new Note(st, du, midi[i]));
            pos += beats[i];
        }
        trace = null;
        traceN = 0;
        t0 = 0;
        offset = -0.3;
        bpm = Transcriber.estimateBpm(notes);
        name = "Demo tune";
        takeId = -1;
        selNote = -1;
        keySel = 0;
        showResult();
    }

    // ---------------------------------------------------------------- result
    private void showResult() {
        screen = SCREEN_RESULT;
        LinearLayout col = screenRoot();
        LinearLayout top = row();
        Button back = btn("←", BTN, TEXT, v -> { stopPlay(); showHome(); });
        top.addView(back);
        TextView title = tv(name, 17, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        title.setPadding(dp(12), 0, dp(8), 0);
        title.setOnClickListener(v -> rename(title));
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(btn("Library", BTN, TEXT, v -> showLibrary()));
        col.addView(top);

        keyBox = card();
        col.addView(keyBox, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 12));

        roll = new RollView(this);
        roll.setData(notes, trace, traceN, t0, offset);
        roll.setOnSelect(i -> { selNote = i; updateSel(); if (i >= 0) previewNote(i); });
        LinearLayout rc = card();
        rc.setPadding(0, 0, 0, 0);
        rc.addView(roll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(250)));
        col.addView(rc, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 12));
        col.addView(tv("Drag to scroll · tap a note to hear and fix it  (gold = tonic, teal = in key, red = outside the key)", 11, DIM),
                lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 4));

        LinearLayout ec = card();
        selInfo = tv("", 13, TEXT);
        ec.addView(selInfo);
        LinearLayout er = row();
        er.addView(btn("♭", BTN, TEXT, v -> editNote(-1)), weight(0));
        er.addView(btn("♯", BTN, TEXT, v -> editNote(1)), weight(6));
        er.addView(btn("8va↓", BTN, TEXT, v -> editNote(-12)), weight(6));
        er.addView(btn("8va↑", BTN, TEXT, v -> editNote(12)), weight(6));
        er.addView(btn("Delete", BTN, RED, v -> deleteNote()), weight(6));
        ec.addView(er, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 8));
        LinearLayout er2 = row();
        er2.addView(btn("Transpose tune −", BTN, TEXT, v -> transpose(-1)), weight(0));
        er2.addView(btn("Transpose tune +", BTN, TEXT, v -> transpose(1)), weight(8));
        ec.addView(er2, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 8));
        col.addView(ec, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 12));

        LinearLayout pc = card();
        LinearLayout pr = row();
        playBtn = btn("▶  Play", ACCENT, 0xFF0B1118, v -> togglePlay());
        pr.addView(playBtn, weight(0));
        pr.addView(btn("Hear the scale", BTN, TEXT, v -> playScale()), weight(8));
        pc.addView(pr);
        LinearLayout ir = row();
        final Button[] ib = new Button[Synth.INSTRUMENTS.length];
        for (int i = 0; i < ib.length; i++) {
            final int k = i;
            ib[i] = btn(Synth.INSTRUMENTS[i], i == inst ? WARM : BTN, i == inst ? 0xFF0B1118 : TEXT, v -> {
                inst = k;
                prefs.edit().putInt("inst", k).apply();
                for (int j = 0; j < ib.length; j++) {
                    ib[j].setBackground(round(j == inst ? WARM : BTN, 10));
                    ib[j].setTextColor(j == inst ? 0xFF0B1118 : TEXT);
                }
            });
            ir.addView(ib[i], weight(i == 0 ? 0 : 6));
        }
        pc.addView(ir, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 8));
        LinearLayout tr = row();
        final Button sn = btn(snap ? "Snap rhythm: ON" : "Snap rhythm: OFF", BTN, TEXT, null);
        sn.setOnClickListener(v -> {
            snap = !snap;
            prefs.edit().putBoolean("snap", snap).apply();
            sn.setText(snap ? "Snap rhythm: ON" : "Snap rhythm: OFF");
        });
        tr.addView(sn, weight(0));
        tr.addView(btn("−", BTN, TEXT, v -> changeBpm(-2)));
        bpmText = tv("", 15, TEXT);
        bpmText.setGravity(Gravity.CENTER);
        tr.addView(bpmText, new LinearLayout.LayoutParams(dp(78), ViewGroup.LayoutParams.WRAP_CONTENT));
        tr.addView(btn("+", BTN, TEXT, v -> changeBpm(2)));
        pc.addView(tr, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 8));
        col.addView(pc, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 12));

        LinearLayout mc = card();
        LinearLayout mh = row();
        TextView mt = tv("Melody", 15, ACCENT);
        mt.setTypeface(Typeface.DEFAULT_BOLD);
        mh.addView(mt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final Button tg = btn(showDegrees ? "Show note names" : "Show scale degrees", BTN, TEXT, null);
        tg.setOnClickListener(v -> {
            showDegrees = !showDegrees;
            tg.setText(showDegrees ? "Show note names" : "Show scale degrees");
            updateMelody();
        });
        mh.addView(tg);
        mc.addView(mh);
        melody = tv("", 15, TEXT);
        melody.setLineSpacing(0, 1.25f);
        melody.setTextIsSelectable(true);
        mc.addView(melody, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 8));
        col.addView(mc, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 12));

        LinearLayout fr = row();
        saveBtn = btn(takeId >= 0 ? "Update saved" : "Save to library", ACCENT, 0xFF0B1118, v -> saveTake());
        fr.addView(saveBtn, weight(0));
        fr.addView(btn("Share", BTN, TEXT, v -> share()), weight(8));
        col.addView(fr, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 12));
        Button again = btn("Whistle another", BTN, TEXT, v -> { stopPlay(); showHome(); });
        col.addView(again, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 8));

        reanalyze();
    }

    private void rename(final TextView title) {
        final EditText e = new EditText(this);
        e.setText(name);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this).setTitle("Name this whistle").setView(e)
                .setPositiveButton("OK", (d, w) -> {
                    String s = e.getText().toString().trim();
                    if (!s.isEmpty()) { name = s; title.setText(s); }
                }).setNegativeButton("Cancel", null).show();
    }

    private void reanalyze() {
        cands = KeyFinder.analyze(notes);
        if (keySel >= cands.size()) keySel = 0;
        updateKey();
        updateMelody();
        updateSel();
        bpmText.setText(bpm + " BPM");
        roll.setSelected(selNote);
    }

    private void updateKey() {
        keyBox.removeAllViews();
        if (cands.isEmpty()) {
            keyBox.addView(tv("No notes left", 15, DIM));
            roll.setKey(-1, 0);
            return;
        }
        KeyFinder.Cand c = cands.get(keySel);
        roll.setKey(c.root, c.scale);
        TextView k = tv(c.label(), 28, WARM);
        k.setTypeface(Typeface.DEFAULT_BOLD);
        keyBox.addView(k);
        int cents = (int) Math.round(offset * 100);
        String info = String.format(Locale.US, "%d%% sure · %d%% of the tune is in this scale · you whistle %d¢ %s of A440",
                Math.round(c.conf * 100), Math.round(c.inFrac * 100), Math.abs(cents), cents < 0 ? "flat" : "sharp");
        keyBox.addView(tv(info, 12, DIM));
        double[] w = KeyFinder.weights(notes);
        LinearLayout chips = row();
        for (int iv : KeyFinder.SCALES[c.scale]) {
            int pc = (c.root + iv) % 12;
            boolean used = w[pc] > 0.02;
            TextView t = tv(Music.pcName(pc), 13, used ? 0xFF0B1118 : DIM);
            t.setGravity(Gravity.CENTER);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setBackground(round(used ? (iv == 0 ? WARM : ACCENT) : BTN, 8));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(34), 1f);
            p.rightMargin = dp(4);
            chips.addView(t, p);
        }
        keyBox.addView(chips, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 10));
        keyBox.addView(tv("Other possibilities:", 12, DIM), lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 10));
        LinearLayout alts = row();
        int shown = 0;
        for (int i = 0; i < cands.size() && shown < 3; i++) {
            if (i == keySel) continue;
            final int idx = i;
            KeyFinder.Cand a = cands.get(i);
            alts.addView(btn(a.label() + " " + Math.round(a.conf * 100) + "%", BTN, TEXT, v -> {
                keySel = idx;
                updateKey();
                updateMelody();
            }), weight(shown == 0 ? 0 : 6));
            shown++;
        }
        keyBox.addView(alts, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 4));
        for (int i = 0; i < alts.getChildCount(); i++) ((Button) alts.getChildAt(i)).setTextSize(11);
    }

    private void updateSel() {
        if (selNote < 0 || selNote >= notes.size()) {
            selNote = -1;
            selInfo.setText("Tap a note on the roll to correct it.");
        } else {
            Note n = notes.get(selNote);
            selInfo.setText(String.format(Locale.US, "Note %d of %d: %s  ·  %.2fs long", selNote + 1, notes.size(),
                    Music.name(n.midi), n.dur));
        }
        if (roll != null) roll.setSelected(selNote);
    }

    private void updateMelody() {
        if (notes.isEmpty()) { melody.setText(""); return; }
        int root = cands.isEmpty() ? 0 : cands.get(keySel).root;
        Transcriber.Q q = Transcriber.quantize(notes, bpm);
        StringBuilder sb = new StringBuilder();
        int pos = 0;
        int nextBar = 8;
        for (int i = 0; i < q.n; i++) {
            if (q.on[i] > pos) sb.append("(rest ").append(beats(q.on[i] - pos)).append(")  ");
            while (q.on[i] >= nextBar) { sb.append("│  "); nextBar += 8; }
            int pc = Music.pc(q.midi[i]);
            sb.append(showDegrees ? Music.degree(pc - root) : Music.name(q.midi[i]));
            if (q.len[i] != 2) sb.append(" (").append(beats(q.len[i])).append(")");
            sb.append("  ");
            pos = q.on[i] + q.len[i];
        }
        sb.append("\n\nTimes in brackets are beats; no bracket means one beat. Bars of four beats at about ")
                .append(bpm).append(" BPM.");
        melody.setText(sb.toString());
    }

    private String beats(int eighths) {
        if (eighths % 2 == 0) return String.valueOf(eighths / 2);
        return (eighths / 2) + ".5";
    }

    private void editNote(int delta) {
        if (selNote < 0) { toast("Tap a note first"); return; }
        Note n = notes.get(selNote);
        n.midi = Math.max(36, Math.min(108, n.midi + delta));
        reanalyze();
        previewNote(selNote);
    }

    private void deleteNote() {
        if (selNote < 0) { toast("Tap a note first"); return; }
        notes.remove(selNote);
        selNote = -1;
        roll.setData(notes, trace, traceN, t0, offset);
        reanalyze();
    }

    private void transpose(int delta) {
        for (Note n : notes) n.midi += delta;
        reanalyze();
    }

    private void changeBpm(int d) {
        bpm = Math.max(40, Math.min(220, bpm + d));
        bpmText.setText(bpm + " BPM");
        updateMelody();
    }

    // ---------------------------------------------------------------- playback
    private void previewNote(int i) {
        stopPlay();
        Note n = notes.get(i);
        short[] pcm = Synth.render(new double[]{0}, new double[]{Math.min(0.7, Math.max(0.3, n.dur))},
                new double[]{n.midi + offset * 0 }, 1, inst);
        synth.play(pcm);
    }

    private void togglePlay() {
        if (synth.isPlaying()) { stopPlay(); return; }
        if (notes.isEmpty()) return;
        int cnt = notes.size();
        double[] st = new double[cnt], du = new double[cnt], mi = new double[cnt];
        playMap = null;
        if (snap) {
            double e = 30.0 / bpm;
            Transcriber.Q q = Transcriber.quantize(notes, bpm);
            for (int i = 0; i < cnt; i++) {
                st[i] = q.on[i] * e;
                du[i] = q.len[i] * e * 0.92;
                mi[i] = q.midi[i];
            }
        } else {
            for (int i = 0; i < cnt; i++) {
                st[i] = notes.get(i).start;
                du[i] = notes.get(i).dur;
                mi[i] = notes.get(i).midi;
            }
        }
        // map from playing time to raw roll time, for the playhead
        playMap = new double[cnt * 3];
        for (int i = 0; i < cnt; i++) {
            playMap[i * 3] = st[i];
            playMap[i * 3 + 1] = notes.get(i).start;
            playMap[i * 3 + 2] = notes.get(i).dur / Math.max(0.01, du[i]);
        }
        playingScale = false;
        short[] pcm = Synth.render(st, du, mi, cnt, inst);
        if (synth.play(pcm)) {
            playBtn.setText("■  Stop");
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            ui.post(playTick);
        }
    }

    private void playScale() {
        if (cands.isEmpty()) return;
        stopPlay();
        KeyFinder.Cand c = cands.get(keySel);
        int[] iv = KeyFinder.SCALES[c.scale];
        int base = 72 + c.root;
        if (base > 79) base -= 12;
        int cnt = iv.length + 1;
        double[] st = new double[cnt], du = new double[cnt], mi = new double[cnt];
        for (int i = 0; i < cnt; i++) {
            st[i] = i * 0.4;
            du[i] = 0.36;
            mi[i] = i < iv.length ? base + iv[i] : base + 12;
        }
        playingScale = true;
        playMap = null;
        synth.play(Synth.render(st, du, mi, cnt, inst));
        roll.setPlay(-1);
    }

    private final Runnable playTick = new Runnable() {
        @Override
        public void run() {
            if (roll == null || playBtn == null) return;
            if (!synth.isPlaying()) {
                stopPlay();
                return;
            }
            double pos = synth.positionSec();
            double raw = pos;
            if (playMap != null) {
                int n = playMap.length / 3;
                int k = 0;
                for (int i = 0; i < n; i++) if (playMap[i * 3] <= pos) k = i;
                raw = playMap[k * 3 + 1] + Math.min((pos - playMap[k * 3]) * playMap[k * 3 + 2], notes.get(Math.min(k, notes.size() - 1)).dur);
            }
            roll.setPlay(raw);
            ui.postDelayed(this, 30);
        }
    };

    private void stopPlay() {
        synth.stop();
        ui.removeCallbacks(playTick);
        if (roll != null) roll.setPlay(-1);
        if (playBtn != null && screen == SCREEN_RESULT) playBtn.setText("▶  Play");
        if (!recording) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    // ---------------------------------------------------------------- save / share
    private String keyLabel() { return cands.isEmpty() ? "" : cands.get(keySel).label(); }

    private void saveTake() {
        List<Store.Take> all = Store.load(prefs);
        Store.Take t = null;
        if (takeId >= 0) for (Store.Take x : all) if (x.id == takeId) t = x;
        if (t == null) {
            t = new Store.Take();
            t.id = System.currentTimeMillis();
            takeId = t.id;
            all.add(0, t);
        }
        t.name = name;
        t.bpm = bpm;
        t.offset = offset;
        t.keyLabel = keyLabel();
        t.notes = new ArrayList<>();
        for (Note n : notes) t.notes.add(new Note(n.start, n.dur, n.midi));
        Store.save(prefs, all);
        saveBtn.setText("Update saved");
        toast("Saved to library");
    }

    private void share() {
        if (notes.isEmpty()) return;
        int root = cands.isEmpty() ? 0 : cands.get(keySel).root;
        StringBuilder names = new StringBuilder();
        StringBuilder degs = new StringBuilder();
        Transcriber.Q q = Transcriber.quantize(notes, bpm);
        for (int i = 0; i < q.n; i++) {
            names.append(Music.name(q.midi[i])).append(q.len[i] != 2 ? "(" + beats(q.len[i]) + ")" : "").append(' ');
            degs.append(Music.degree(Music.pc(q.midi[i]) - root)).append(q.len[i] != 2 ? "(" + beats(q.len[i]) + ")" : "").append(' ');
        }
        String txt = "Whistler: " + name + "\nKey: " + keyLabel() + "\nTempo: about " + bpm + " BPM\n\nNotes: " + names
                + "\nScale degrees: " + degs + "\n\nABC notation (paste into an ABC viewer):\n"
                + Transcriber.toAbc(notes, bpm, name, keyLabel());
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "Whistler: " + name);
        i.putExtra(Intent.EXTRA_TEXT, txt);
        startActivity(Intent.createChooser(i, "Share transcription"));
    }

    // ---------------------------------------------------------------- library
    private void showLibrary() {
        stopPlay();
        screen = SCREEN_LIB;
        roll = null;
        LinearLayout col = screenRoot();
        LinearLayout top = row();
        top.addView(btn("←", BTN, TEXT, v -> showHome()));
        TextView title = tv("Library", 22, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(12), 0, 0, 0);
        top.addView(title);
        col.addView(top);
        final List<Store.Take> all = Store.load(prefs);
        if (all.isEmpty()) {
            col.addView(tv("Nothing saved yet. Whistle a tune and tap Save to library.", 14, DIM),
                    lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 20));
            return;
        }
        col.addView(tv("Tap to open · long-press to delete", 12, DIM), lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 8));
        for (final Store.Take t : all) {
            LinearLayout c = card();
            TextView n = tv(t.name, 16, TEXT);
            n.setTypeface(Typeface.DEFAULT_BOLD);
            c.addView(n);
            c.addView(tv(t.keyLabel + "  ·  " + t.notes.size() + " notes  ·  " + t.bpm + " BPM  ·  "
                    + DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(t.id)), 12, DIM));
            c.setOnClickListener(v -> openTake(t));
            c.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this).setTitle("Delete \"" + t.name + "\"?")
                        .setPositiveButton("Delete", (d, w) -> {
                            all.remove(t);
                            Store.save(prefs, all);
                            if (takeId == t.id) takeId = -1;
                            showLibrary();
                        }).setNegativeButton("Cancel", null).show();
                return true;
            });
            col.addView(c, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 10));
        }
    }

    private void openTake(Store.Take t) {
        notes = new ArrayList<>();
        for (Note n : t.notes) notes.add(new Note(n.start, n.dur, n.midi));
        trace = null;
        traceN = 0;
        t0 = 0;
        offset = t.offset;
        bpm = t.bpm;
        name = t.name;
        takeId = t.id;
        selNote = -1;
        keySel = 0;
        showResult();
    }
}
