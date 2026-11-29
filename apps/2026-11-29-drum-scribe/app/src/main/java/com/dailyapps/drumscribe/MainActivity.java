package com.dailyapps.drumscribe;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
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
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements GridView.Listener {
    private static final int BG = 0xFF15171C;
    private static final int PANEL = 0xFF232731;
    private static final int CARD = 0xFF1C1F26;
    private static final int ACCENT = 0xFFFF5A5F;
    private static final int TEAL = 0xFF4FD1C5;
    private static final int MUTED = 0xFF8A93A0;
    private static final int REQ_MIC = 11;
    private static final int MAX_SECONDS = 90;

    private SharedPreferences prefs;
    private final Kit kit = new Kit();
    private Sequencer seq;
    private AudioEngine engine;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private float dp;
    private FrameLayout container;
    private int screen = 0; // 0 home, 1 recording, 2 result, 3 teach

    // home settings
    private boolean setTempo = false;
    private int setBpm = 100;
    private boolean audibleClick = false;

    // recording
    private Recorder rec;
    private boolean recFixed;
    private int recBpm;
    private int recCountInEnd;
    private int lastVibBeat = -1;
    private Views.LevelView levelView;
    private TextView recBig, recTime, recWarn;
    private final TextView[] beatDots = new TextView[4];
    private Project clickProj;

    // current take
    private String takeId;
    private Analyzer.Result curAr;
    private List<Analyzer.Onset> curOnsets;
    private float curOnsetSens = -1;
    private Transcriber.Params curParams;
    private Transcriber.Result curRes;
    private Project curProj;
    private boolean edited = false;
    private int analysisSeq = 0;
    private int editing = 0;
    private boolean playing = false;
    private boolean follow = true;
    private int playMode = 0; // 0 beat, 1 original, 2 both
    private boolean showTiming = false;

    // result widgets
    private GridView grid;
    private TextView titleText, infoText, chainText;
    private Button playBtn;
    private final Button[] modeBtns = new Button[3];
    private final Button[] patBtns = new Button[Project.PATTERNS];
    private LinearLayout panel;

    // teach
    private Recorder testRec;
    private volatile boolean testing = false;
    private TextView heardText;
    private final long[] rowFlash = new long[Project.TRACKS];
    private final LinearLayout[] teachRows = new LinearLayout[Project.TRACKS];

    private Runnable pendingMic;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        prefs = getSharedPreferences("drumscribe", MODE_PRIVATE);
        kit.load(prefs);
        setTempo = prefs.getBoolean("setTempo", false);
        setBpm = prefs.getInt("setBpm", 100);
        audibleClick = prefs.getBoolean("click", false);
        seq = new Sequencer(AudioEngine.SR, new Project());
        seq.rebuildAll();
        engine = new AudioEngine(seq);
        container = new FrameLayout(this);
        container.setBackgroundColor(BG);
        setContentView(container);
        // warm up the default templates off the UI thread
        new Thread(Kit::defaults).start();
        showHome();
    }

    // ================================================================ helpers

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (12 * dp);
        l.setPadding(pad, pad, pad, pad);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams lp(int wDp, int hDp, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                wDp < 0 ? wDp : (int) (wDp * dp), hDp < 0 ? hDp : (int) (hDp * dp), weight);
        p.leftMargin = (int) (3 * dp);
        p.rightMargin = (int) (3 * dp);
        return p;
    }

    private LinearLayout.LayoutParams fullWidth(int hDp, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, hDp < 0 ? hDp : (int) (hDp * dp));
        p.topMargin = (int) (topDp * dp);
        return p;
    }

    private Button button(String label, int color) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setPadding((int) (6 * dp), 0, (int) (6 * dp), 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setStateListAnimator(null);
        style(b, color, 0);
        return b;
    }

    private void style(View b, int fillColor, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fillColor);
        g.setCornerRadius(10 * dp);
        if (strokeColor != 0) g.setStroke((int) (2 * dp), strokeColor);
        b.setBackground(g);
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (12 * dp);
        l.setPadding(pad, pad, pad, pad);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(14 * dp);
        l.setBackground(g);
        return l;
    }

    private void setScreen(View v, int which) {
        container.removeAllViews();
        container.addView(v, new FrameLayout.LayoutParams(-1, -1));
        screen = which;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private void vibrate(int ms) {
        Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (v == null || !v.hasVibrator()) return;
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        else v.vibrate(ms);
    }

    private void withMic(Runnable r) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            r.run();
        } else {
            pendingMic = r;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED && pendingMic != null) {
                Runnable r = pendingMic;
                pendingMic = null;
                r.run();
            } else {
                Toast.makeText(this, "Drum Scribe needs the microphone to hear you play", Toast.LENGTH_LONG).show();
            }
        }
    }

    // ================================================================ home

    private void showHome() {
        stopPlayback();
        stopTest();
        LinearLayout root = column();
        root.addView(text("Drum Scribe", 26, Color.WHITE, true));
        TextView sub = text("Play your real drums. It writes the beat down.", 14, MUTED, false);
        sub.setPadding(0, 0, 0, (int) (10 * dp));
        root.addView(sub);

        // tempo card
        LinearLayout tc = card();
        tc.addView(text("Tempo", 13, MUTED, true));
        LinearLayout modes = row();
        modes.setPadding(0, (int) (6 * dp), 0, 0);
        final Button auto = button("Detect it for me", setTempo ? PANEL : TEAL);
        final Button fixed = button("I'll set it", setTempo ? TEAL : PANEL);
        auto.setTextColor(setTempo ? Color.WHITE : Color.BLACK);
        fixed.setTextColor(setTempo ? Color.BLACK : Color.WHITE);
        modes.addView(auto, lp(0, 44, 1));
        modes.addView(fixed, lp(0, 44, 1));
        tc.addView(modes);
        final LinearLayout fixedBox = new LinearLayout(this);
        fixedBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bpmRow = row();
        bpmRow.setPadding(0, (int) (8 * dp), 0, 0);
        Button minus = button("−", PANEL);
        minus.setTextSize(20);
        final TextView bpmT = text(setBpm + " BPM", 18, Color.WHITE, true);
        bpmT.setGravity(Gravity.CENTER);
        Button plus = button("+", PANEL);
        plus.setTextSize(20);
        minus.setOnClickListener(v -> { setBpm = Math.max(40, setBpm - 1); bpmT.setText(setBpm + " BPM"); saveHome(); });
        minus.setOnLongClickListener(v -> { setBpm = Math.max(40, setBpm - 10); bpmT.setText(setBpm + " BPM"); saveHome(); return true; });
        plus.setOnClickListener(v -> { setBpm = Math.min(240, setBpm + 1); bpmT.setText(setBpm + " BPM"); saveHome(); });
        plus.setOnLongClickListener(v -> { setBpm = Math.min(240, setBpm + 10); bpmT.setText(setBpm + " BPM"); saveHome(); return true; });
        bpmRow.addView(minus, lp(52, 44, 0));
        bpmRow.addView(bpmT, lp(0, 44, 1));
        bpmRow.addView(plus, lp(52, 44, 0));
        fixedBox.addView(bpmRow);
        final CheckBox click = new CheckBox(this);
        click.setText("Play a click while I record (use headphones)");
        click.setTextColor(0xFFB8C0CC);
        click.setChecked(audibleClick);
        click.setOnCheckedChangeListener((c, on) -> { audibleClick = on; saveHome(); });
        fixedBox.addView(click);
        TextView fh = text("You get a one-bar count-in (flashes and buzzes). Start on beat one after it. Your timing is then scored against a perfectly steady tempo.", 12, MUTED, false);
        fixedBox.addView(fh);
        TextView ah = text("Just press record and play. Drum Scribe finds the tempo and follows you if you speed up or slow down.", 12, MUTED, false);
        ah.setPadding(0, (int) (8 * dp), 0, 0);
        fixedBox.setVisibility(setTempo ? View.VISIBLE : View.GONE);
        ah.setVisibility(setTempo ? View.GONE : View.VISIBLE);
        tc.addView(fixedBox);
        tc.addView(ah);
        auto.setOnClickListener(v -> {
            setTempo = false;
            saveHome();
            style(auto, TEAL, 0); auto.setTextColor(Color.BLACK);
            style(fixed, PANEL, 0); fixed.setTextColor(Color.WHITE);
            fixedBox.setVisibility(View.GONE);
            ah.setVisibility(View.VISIBLE);
        });
        fixed.setOnClickListener(v -> {
            setTempo = true;
            saveHome();
            style(fixed, TEAL, 0); fixed.setTextColor(Color.BLACK);
            style(auto, PANEL, 0); auto.setTextColor(Color.WHITE);
            fixedBox.setVisibility(View.VISIBLE);
            ah.setVisibility(View.GONE);
        });
        root.addView(tc);

        Button recB = button("●  Record", ACCENT);
        recB.setTextSize(22);
        recB.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable rg = new GradientDrawable();
        rg.setColor(ACCENT);
        rg.setCornerRadius(40 * dp);
        recB.setBackground(rg);
        recB.setOnClickListener(v -> withMic(this::startRecording));
        root.addView(recB, fullWidth(76, 14));

        Button teach = button("Teach my kit  ·  " + kit.taughtCount() + " of " + kit.enabledCount() + " drums taught", PANEL);
        teach.setOnClickListener(v -> showTeach());
        root.addView(teach, fullWidth(48, 10));
        TextView tip = text("Tips: put the phone 1–2 m from the kit with the mic facing the drums. Teaching it the sound of each of your drums makes it much more accurate. "
                + "Practice pads, table-top drumming and beatboxing work too if you teach it those sounds.", 12, MUTED, false);
        tip.setPadding(0, (int) (8 * dp), 0, (int) (10 * dp));
        root.addView(tip);

        List<String> ids = takeIds();
        root.addView(text("Your takes (" + ids.size() + ")", 15, Color.WHITE, true));
        if (ids.isEmpty()) {
            TextView none = text("Nothing yet. Record yourself playing a groove for a few bars.", 13, MUTED, false);
            none.setPadding(0, (int) (6 * dp), 0, 0);
            root.addView(none);
        }
        DateFormat df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
        for (final String id : ids) {
            String[] meta = takeMeta(id);
            LinearLayout r = card();
            r.addView(text(meta[0], 15, Color.WHITE, true));
            long when = 0;
            try { when = Long.parseLong(meta[1]); } catch (Exception ignored) { }
            r.addView(text(df.format(new Date(when)) + (meta[3].isEmpty() ? "" : "  ·  " + meta[3]), 12, MUTED, false));
            r.setOnClickListener(v -> openTake(id));
            r.setOnLongClickListener(v -> { takeMenu(id); return true; });
            root.addView(r, fullWidth(-2, 8));
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setScreen(sv, 0);
    }

    private void saveHome() {
        prefs.edit().putBoolean("setTempo", setTempo).putInt("setBpm", setBpm).putBoolean("click", audibleClick).apply();
    }

    // ================================================================ takes storage

    private List<String> takeIds() {
        List<String> out = new ArrayList<>();
        for (String s : prefs.getString("takes", "").split("\n")) if (!s.trim().isEmpty()) out.add(s);
        return out;
    }

    private void saveTakeIds(List<String> ids) {
        StringBuilder sb = new StringBuilder();
        for (String s : ids) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(s);
        }
        prefs.edit().putString("takes", sb.toString()).apply();
    }

    /** name, created, params, summary */
    private String[] takeMeta(String id) {
        String s = prefs.getString("take_" + id, null);
        String[] out = {"Take", "0", "", ""};
        if (s == null) return out;
        String[] f = s.split("\n", -1);
        for (int i = 0; i < Math.min(4, f.length); i++) out[i] = f[i];
        return out;
    }

    private void saveTakeMeta(String id, String name, String created, String params, String summary) {
        prefs.edit().putString("take_" + id, name.replace("\n", " ") + "\n" + created + "\n" + params + "\n" + summary).apply();
    }

    private File pcmFile(String id) {
        return new File(getFilesDir(), "take_" + id + ".pcm");
    }

    private void writePcm(String id, short[] pcm) throws Exception {
        byte[] b = new byte[pcm.length * 2];
        for (int i = 0; i < pcm.length; i++) {
            b[2 * i] = (byte) (pcm[i] & 0xff);
            b[2 * i + 1] = (byte) ((pcm[i] >> 8) & 0xff);
        }
        FileOutputStream os = new FileOutputStream(pcmFile(id));
        try { os.write(b); } finally { os.close(); }
    }

    private short[] readPcm(String id) throws Exception {
        File f = pcmFile(id);
        int len = (int) f.length();
        byte[] b = new byte[len];
        FileInputStream is = new FileInputStream(f);
        try {
            int off = 0;
            while (off < len) {
                int n = is.read(b, off, len - off);
                if (n < 0) break;
                off += n;
            }
        } finally { is.close(); }
        short[] s = new short[len / 2];
        for (int i = 0; i < s.length; i++) s[i] = (short) ((b[2 * i] & 0xff) | (b[2 * i + 1] << 8));
        return s;
    }

    private void takeMenu(final String id) {
        String[] meta = takeMeta(id);
        new AlertDialog.Builder(this)
                .setTitle(meta[0])
                .setItems(new String[]{"Open", "Rename", "Delete"}, (d, w) -> {
                    if (w == 0) openTake(id);
                    else if (w == 1) renameTake(id, this::showHome);
                    else {
                        new AlertDialog.Builder(this).setTitle("Delete “" + meta[0] + "”?")
                                .setPositiveButton("Delete", (d2, w2) -> {
                                    deleteTake(id);
                                    showHome();
                                })
                                .setNegativeButton("Cancel", null).show();
                    }
                }).show();
    }

    private void deleteTake(String id) {
        List<String> ids = takeIds();
        ids.remove(id);
        saveTakeIds(ids);
        prefs.edit().remove("take_" + id).remove("take_" + id + "_code").apply();
        //noinspection ResultOfMethodCallIgnored
        pcmFile(id).delete();
    }

    private void renameTake(final String id, final Runnable after) {
        final String[] meta = takeMeta(id);
        final EditText et = new EditText(this);
        et.setSingleLine(true);
        et.setText(meta[0]);
        et.setSelectAllOnFocus(true);
        LinearLayout w = new LinearLayout(this);
        int pad = (int) (20 * dp);
        w.setPadding(pad, (int) (8 * dp), pad, 0);
        w.addView(et, new LinearLayout.LayoutParams(-1, -2));
        new AlertDialog.Builder(this)
                .setTitle("Rename take")
                .setView(w)
                .setPositiveButton("Save", (d, which) -> {
                    String n = et.getText().toString().trim();
                    if (n.isEmpty()) n = meta[0];
                    saveTakeMeta(id, n, meta[1], meta[2], meta[3]);
                    if (after != null) after.run();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ================================================================ recording

    private void startRecording() {
        stopPlayback();
        rec = new Recorder(MAX_SECONDS);
        if (!rec.start()) {
            Toast.makeText(this, rec.error != null ? rec.error : "Could not record", Toast.LENGTH_LONG).show();
            rec = null;
            return;
        }
        recFixed = setTempo;
        recBpm = setBpm;
        double spb = Analyzer.SR * 60.0 / recBpm;
        recCountInEnd = recFixed ? (int) Math.round(4 * spb) : 0;
        lastVibBeat = -1;
        if (recFixed && audibleClick) {
            clickProj = new Project();
            clickProj.bpm = recBpm;
            clickProj.steps[0][3][0] = 3;
            clickProj.steps[0][3][4] = 2;
            clickProj.steps[0][3][8] = 2;
            clickProj.steps[0][3][12] = 2;
            clickProj.vol[3] = 1f;
            seq.backing = null;
            seq.notesOn = true;
            seq.proj = clickProj;
            seq.startPattern = 0;
            seq.start();
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout root = column();
        recBig = text(recFixed ? "4" : "Listening…", recFixed ? 64 : 34, Color.WHITE, true);
        recBig.setGravity(Gravity.CENTER);
        root.addView(recBig, fullWidth(-2, 30));
        recTime = text("0:00", 18, MUTED, false);
        recTime.setGravity(Gravity.CENTER);
        root.addView(recTime, fullWidth(-2, 4));
        LinearLayout dots = row();
        dots.setGravity(Gravity.CENTER);
        for (int i = 0; i < 4; i++) {
            TextView d = text(String.valueOf(i + 1), 18, Color.WHITE, true);
            d.setGravity(Gravity.CENTER);
            style(d, PANEL, 0);
            beatDots[i] = d;
            dots.addView(d, lp(52, 52, 0));
        }
        dots.setVisibility(recFixed ? View.VISIBLE : View.GONE);
        root.addView(dots, fullWidth(-2, 18));
        levelView = new Views.LevelView(this);
        levelView.rec = rec;
        if (recFixed) {
            levelView.beatSamples = spb;
            levelView.countInEnd = recCountInEnd;
        }
        root.addView(levelView, fullWidth(170, 20));
        recWarn = text("", 13, 0xFFFFB347, false);
        recWarn.setGravity(Gravity.CENTER);
        root.addView(recWarn, fullWidth(-2, 8));
        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(-1, 0, 1));
        Button stop = button("■  Stop and write it down", ACCENT);
        stop.setTextSize(18);
        stop.setOnClickListener(v -> finishRecording(true));
        root.addView(stop, fullWidth(64, 0));
        Button cancel = button("Cancel", PANEL);
        cancel.setOnClickListener(v -> finishRecording(false));
        root.addView(cancel, fullWidth(48, 8));
        setScreen(root, 1);
        ui.post(recTicker);
    }

    private final Runnable recTicker = new Runnable() {
        @Override
        public void run() {
            if (screen != 1 || rec == null) return;
            int n = rec.count();
            int secs = n / Analyzer.SR;
            recTime.setText(String.format(Locale.US, "%d:%02d  /  %d:%02d", secs / 60, secs % 60, MAX_SECONDS / 60, MAX_SECONDS % 60));
            if (recFixed) {
                double spb = Analyzer.SR * 60.0 / recBpm;
                int beat = (int) Math.floor(n / spb);
                if (beat < 4) {
                    recBig.setText(String.valueOf(4 - beat));
                    if (beat != lastVibBeat) {
                        lastVibBeat = beat;
                        vibrate(beat == 0 ? 70 : 40);
                    }
                } else {
                    recBig.setText("Play!");
                    recBig.setTextSize(44);
                }
                int b4 = ((beat % 4) + 4) % 4;
                for (int i = 0; i < 4; i++) {
                    int on = beat < 4 ? 0xFFFFE066 : (i == 0 ? ACCENT : TEAL);
                    style(beatDots[i], i == b4 ? on : PANEL, 0);
                    beatDots[i].setTextColor(i == b4 ? Color.BLACK : Color.WHITE);
                }
            } else {
                recBig.setText(n < Analyzer.SR ? "Listening…" : "Keep playing…");
            }
            if (rec.clipped > Analyzer.SR / 50) recWarn.setText("Very loud: the mic is clipping. Move the phone further from the kit.");
            else if (n > Analyzer.SR * 3 && maxEnv() < 0.03f) recWarn.setText("Very quiet. Is the mic covered?");
            else recWarn.setText("");
            if (!rec.isRunning()) {
                finishRecording(true);
                return;
            }
            ui.postDelayed(this, 40);
        }
    };

    private float maxEnv() {
        float m = 0;
        for (int i = 0; i < rec.envCount; i++) m = Math.max(m, rec.env[i]);
        return m;
    }

    private void finishRecording(boolean keep) {
        if (rec == null) return;
        ui.removeCallbacks(recTicker);
        rec.stop();
        if (clickProj != null) {
            seq.stop();
            clickProj = null;
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        short[] pcm = rec.data();
        String err = rec.error;
        rec = null;
        if (!keep) {
            showHome();
            return;
        }
        int minLen = recFixed ? recCountInEnd + Analyzer.SR * 2 : Analyzer.SR * 2;
        if (pcm.length < minLen) {
            toast(err != null ? err : "That was too short. Play at least a couple of bars.");
            showHome();
            return;
        }
        String id = String.valueOf(System.currentTimeMillis());
        try {
            writePcm(id, pcm);
        } catch (Exception e) {
            toast("Could not save the recording: " + e.getMessage());
            showHome();
            return;
        }
        Transcriber.Params p = new Transcriber.Params();
        p.fixedTempo = recFixed;
        p.fixedBpm = recBpm;
        p.countInEnd = recCountInEnd;
        List<String> ids = takeIds();
        ids.add(0, id);
        saveTakeIds(ids);
        saveTakeMeta(id, "Take " + ids.size(), id, p.encode(), "");
        openTake(id, pcm);
    }

    // ================================================================ result

    private void openTake(String id) {
        openTake(id, null);
    }

    private void openTake(final String id, final short[] pcmIn) {
        stopPlayback();
        takeId = id;
        String[] meta = takeMeta(id);
        curParams = Transcriber.Params.decode(meta[2]);
        curAr = null;
        curOnsets = null;
        curRes = null;
        curOnsetSens = -1;
        edited = false;
        editing = 0;
        curProj = null;
        String code = prefs.getString("take_" + id + "_code", null);
        final Project saved = code != null ? Project.decode(code) : null;
        buildResultUi();
        infoText.setText("Listening back and writing it down…");
        final int my = ++analysisSeq;
        new Thread(() -> {
            try {
                short[] pcm = pcmIn != null ? pcmIn : readPcm(id);
                Analyzer.Result ar = Analyzer.analyze(pcm, pcm.length, true);
                Transcriber.Params prm = curParams;
                List<Analyzer.Onset> on = Analyzer.detect(ar, prm.onsetSens, 0.015f);
                Transcriber.Result res = Transcriber.run(ar, on, kit, prm);
                ui.post(() -> {
                    if (my != analysisSeq || screen != 2) return;
                    curAr = ar;
                    curOnsets = on;
                    curOnsetSens = prm.onsetSens;
                    applyResult(res, saved);
                });
            } catch (Throwable t) {
                ui.post(() -> {
                    if (my != analysisSeq || infoText == null) return;
                    infoText.setText("Could not read this take: " + t.getMessage());
                });
            }
        }).start();
    }

    private void applyResult(Transcriber.Result res, Project savedEdits) {
        curRes = res;
        if (savedEdits != null) {
            curProj = savedEdits;
            edited = true;
        } else {
            curProj = res.project;
            edited = false;
        }
        seq.proj = curProj;
        seq.rebuildAll();
        grid.bind(curProj, seq);
        editing = curProj.chain.length > 0 ? curProj.chain[0] : 0;
        grid.setPattern(editing);
        String summary = res.bars > 0 ? Math.round(res.bpm) + " BPM · " + res.bars + " bars" : "no hits";
        String[] meta = takeMeta(takeId);
        saveTakeMeta(takeId, meta[0], meta[1], curParams.encode(), summary);
        refreshResult();
        buildPanel();
    }

    private void buildResultUi() {
        LinearLayout root = column();
        root.setPadding((int) (10 * dp), (int) (10 * dp), (int) (10 * dp), (int) (10 * dp));
        LinearLayout head = row();
        Button back = button("←", PANEL);
        back.setTextSize(18);
        back.setOnClickListener(v -> showHome());
        head.addView(back, lp(48, 44, 0));
        titleText = text(takeMeta(takeId)[0], 19, Color.WHITE, true);
        titleText.setSingleLine(true);
        titleText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleText.setPadding((int) (6 * dp), 0, 0, 0);
        titleText.setOnClickListener(v -> renameTake(takeId, () -> titleText.setText(takeMeta(takeId)[0])));
        head.addView(titleText, new LinearLayout.LayoutParams(0, -2, 1));
        Button more = button("⋯", PANEL);
        more.setTextSize(18);
        more.setOnClickListener(v -> resultMenu());
        head.addView(more, lp(48, 44, 0));
        root.addView(head);

        infoText = text("", 13, 0xFFB8C0CC, false);
        infoText.setPadding((int) (4 * dp), (int) (6 * dp), 0, (int) (4 * dp));
        root.addView(infoText);

        LinearLayout tr = row();
        playBtn = button("▶  Play", ACCENT);
        playBtn.setTextSize(16);
        playBtn.setOnClickListener(v -> togglePlay());
        tr.addView(playBtn, lp(0, 48, 1.1f));
        String[] mn = {"Beat", "Original", "Both"};
        for (int i = 0; i < 3; i++) {
            final int fi = i;
            Button b = button(mn[i], PANEL);
            b.setTextSize(13);
            b.setOnClickListener(v -> setPlayMode(fi));
            modeBtns[i] = b;
            tr.addView(b, lp(0, 48, 0.8f));
        }
        root.addView(tr);

        LinearLayout pr = row();
        pr.setPadding(0, (int) (6 * dp), 0, (int) (2 * dp));
        for (int p = 0; p < Project.PATTERNS; p++) {
            final int fp = p;
            Button b = button(Project.letter(p), PANEL);
            b.setTextSize(15);
            b.setOnClickListener(v -> {
                editing = fp;
                if (playing) follow = false;
                grid.setPattern(fp);
                refreshPatterns();
            });
            patBtns[p] = b;
            pr.addView(b, new LinearLayout.LayoutParams(0, (int) (40 * dp), 1));
        }
        root.addView(pr);
        chainText = text("", 13, MUTED, false);
        chainText.setTypeface(Typeface.MONOSPACE);
        chainText.setSingleLine(true);
        chainText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        chainText.setPadding((int) (4 * dp), (int) (2 * dp), 0, (int) (4 * dp));
        root.addView(chainText);

        grid = new GridView(this);
        grid.setListener(this);
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout tabs = row();
        tabs.setPadding(0, (int) (6 * dp), 0, 0);
        final Button adj = button("Adjust", showTiming ? PANEL : 0xFF3A3F4A);
        final Button tim = button("Timing", showTiming ? 0xFF3A3F4A : PANEL);
        adj.setOnClickListener(v -> { showTiming = false; style(adj, 0xFF3A3F4A, 0); style(tim, PANEL, 0); buildPanel(); });
        tim.setOnClickListener(v -> { showTiming = true; style(tim, 0xFF3A3F4A, 0); style(adj, PANEL, 0); buildPanel(); });
        tabs.addView(adj, lp(0, 38, 1));
        tabs.addView(tim, lp(0, 38, 1));
        root.addView(tabs);
        ScrollView ps = new ScrollView(this);
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding((int) (4 * dp), (int) (4 * dp), (int) (4 * dp), (int) (4 * dp));
        ps.addView(panel);
        root.addView(ps, fullWidth(200, 4));

        Button send = button("Copy to Beat Grid", TEAL);
        send.setTextColor(Color.BLACK);
        send.setTextSize(16);
        send.setTypeface(Typeface.DEFAULT_BOLD);
        send.setOnClickListener(v -> sendToBeatGrid());
        root.addView(send, fullWidth(50, 6));
        setScreen(root, 2);
        setPlayMode(playMode);
    }

    private void refreshResult() {
        if (curRes == null || curProj == null) return;
        Transcriber.Result r = curRes;
        if (r.message != null) {
            infoText.setText(r.message);
        } else {
            String sw = curProj.swing > 0 ? " · swing " + Math.round(curProj.swing * 100) + "%" : "";
            infoText.setText(curProj.bpm + " BPM · " + r.bars + " bars → " + r.patterns + " pattern" + (r.patterns == 1 ? "" : "s")
                    + sw + " · " + r.hits.size() + " hits" + (edited ? " · edited" : ""));
        }
        refreshPatterns();
    }

    private void refreshPatterns() {
        if (curProj == null) return;
        int playingPat = playing ? seq.uiPattern : -1;
        for (int p = 0; p < Project.PATTERNS; p++) {
            boolean empty = curProj.isEmpty(p);
            style(patBtns[p], p == editing ? ACCENT : PANEL, p == playingPat ? Color.WHITE : 0);
            patBtns[p].setText(Project.letter(p) + (empty ? "" : "•"));
            patBtns[p].setTextColor(empty && p != editing ? 0xFF555B66 : Color.WHITE);
        }
        StringBuilder sb = new StringBuilder("Song: ");
        int cur = playing ? seq.uiChainPos : -1;
        for (int i = 0; i < curProj.chain.length; i++) {
            String l = Project.letter(curProj.chain[i]);
            sb.append(i == cur ? "[" + l + "]" : " " + l + " ");
        }
        chainText.setText(sb.toString());
    }

    private void buildPanel() {
        if (panel == null) return;
        panel.removeAllViews();
        if (curRes == null) return;
        if (showTiming) buildTimingPanel();
        else buildAdjustPanel();
    }

    private void buildTimingPanel() {
        Transcriber.Result r = curRes;
        Views.TimingView tv = new Views.TimingView(this);
        tv.setHits(r.hits);
        panel.addView(tv, fullWidth(130, 0));
        String basis = curParams.fixedTempo ? "against a steady " + curParams.fixedBpm + " BPM" : (curParams.follow ? "against your own (drifting) tempo" : "against a steady tempo");
        String lead = Math.abs(r.offset) < 3 ? "right on the beat on average" : (r.offset > 0 ? Math.round(r.offset) + " ms behind the beat on average" : Math.round(-r.offset) + " ms ahead of the beat on average");
        TextView sum = text("Average distance from the grid: " + Math.round(r.tightness) + " ms, " + lead + ". Measured " + basis + ".", 13, Color.WHITE, false);
        sum.setPadding(0, (int) (6 * dp), 0, (int) (4 * dp));
        panel.addView(sum);
        for (int p = 0; p < Project.TRACKS; p++) {
            if (r.count[p] == 0) continue;
            float m = r.meanDev[p];
            String dir = Math.abs(m) < 3 ? "on time" : (m > 0 ? Math.round(m) + " ms late" : Math.round(-m) + " ms early");
            TextView t = text(String.format(Locale.US, "%-9s %3d hits   %s   (spread ±%d ms)", Project.NAMES[p], r.count[p], dir, Math.round(r.sdDev[p])), 12, Project.COLORS[p], false);
            t.setTypeface(Typeface.MONOSPACE);
            panel.addView(t);
        }
        if (r.detectedSwing >= 0.04f) {
            TextView s = text("Feel: you swing your off-beat 16ths by about " + Math.round(r.detectedSwing * 100) + "%.", 12, MUTED, false);
            s.setPadding(0, (int) (4 * dp), 0, 0);
            panel.addView(s);
        }
    }

    private void buildAdjustPanel() {
        final Transcriber.Params p = curParams;
        panel.addView(text("Hit sensitivity (more = catch quieter hits)", 12, MUTED, false));
        SeekBar s1 = new SeekBar(this);
        s1.setMax(100);
        s1.setProgress(Math.round(p.onsetSens * 100));
        panel.addView(s1, fullWidth(34, 0));
        s1.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onStopTrackingTouch(SeekBar s) {
                p.onsetSens = s.getProgress() / 100f;
                retranscribe();
            }
        });
        panel.addView(text("Hear quiet drums under loud ones (e.g. hi-hat with kick)", 12, MUTED, false));
        SeekBar s2 = new SeekBar(this);
        s2.setMax(100);
        s2.setProgress(Math.round(p.pieceSens * 100));
        panel.addView(s2, fullWidth(34, 0));
        s2.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onStopTrackingTouch(SeekBar s) {
                p.pieceSens = s.getProgress() / 100f;
                retranscribe();
            }
        });

        int shownBpm = p.bpmOverride > 0 ? p.bpmOverride : (curProj != null ? curProj.bpm : 100);
        panel.addView(text(p.bpmOverride > 0 ? "Tempo (set by you)" : (p.fixedTempo ? "Tempo (from your count-in)" : "Tempo (detected)"), 12, MUTED, false));
        LinearLayout tr = row();
        String[] lbl = {"÷2", "−", String.valueOf(shownBpm), "+", "×2"};
        for (int i = 0; i < lbl.length; i++) {
            final int fi = i;
            Button b = button(lbl[i], i == 2 ? 0xFF3A3F4A : PANEL);
            final int base = shownBpm;
            b.setOnClickListener(v -> {
                int nb = base;
                if (fi == 0) nb = Math.round(base / 2f);
                else if (fi == 1) nb = base - 1;
                else if (fi == 3) nb = base + 1;
                else if (fi == 4) nb = base * 2;
                else return;
                p.bpmOverride = Math.max(40, Math.min(240, nb));
                retranscribe();
            });
            tr.addView(b, lp(0, 40, 1));
        }
        Button autoB = button("Auto", PANEL);
        autoB.setOnClickListener(v -> { p.bpmOverride = 0; retranscribe(); });
        tr.addView(autoB, lp(0, 40, 1));
        panel.addView(tr);

        panel.addView(text("Where beat one is (move the bar lines)", 12, MUTED, false));
        LinearLayout sh = row();
        Button l1 = button("◀ one 16th", PANEL);
        l1.setOnClickListener(v -> { p.shift16 -= 1; retranscribe(); });
        Button l4 = button("◀ one beat", PANEL);
        l4.setOnClickListener(v -> { p.shift16 -= 4; retranscribe(); });
        Button r4 = button("one beat ▶", PANEL);
        r4.setOnClickListener(v -> { p.shift16 += 4; retranscribe(); });
        Button r1 = button("one 16th ▶", PANEL);
        r1.setOnClickListener(v -> { p.shift16 += 1; retranscribe(); });
        sh.addView(l1, lp(0, 40, 1));
        sh.addView(l4, lp(0, 40, 1));
        sh.addView(r4, lp(0, 40, 1));
        sh.addView(r1, lp(0, 40, 1));
        panel.addView(sh);

        final CheckBox merge = new CheckBox(this);
        merge.setText("Fold repeated bars into one pattern (cleans up mistakes)");
        merge.setTextColor(0xFFB8C0CC);
        merge.setChecked(p.merge);
        merge.setOnCheckedChangeListener((c, on) -> { p.merge = on; retranscribe(); });
        panel.addView(merge);
        final CheckBox sw = new CheckBox(this);
        sw.setText("Keep my swing (detected " + Math.round(curRes.detectedSwing * 100) + "%)");
        sw.setTextColor(0xFFB8C0CC);
        sw.setChecked(p.applySwing);
        sw.setOnCheckedChangeListener((c, on) -> { p.applySwing = on; retranscribe(); });
        panel.addView(sw);
        if (!p.fixedTempo) {
            final CheckBox fl = new CheckBox(this);
            fl.setText("Follow my tempo if I speed up or slow down");
            fl.setTextColor(0xFFB8C0CC);
            fl.setChecked(p.follow);
            fl.setOnCheckedChangeListener((c, on) -> { p.follow = on; retranscribe(); });
            panel.addView(fl);
        }
        Button teach = button("Wrong drums? Teach it your kit…", PANEL);
        teach.setOnClickListener(v -> showTeach());
        panel.addView(teach, fullWidth(42, 6));
    }

    private abstract static class SimpleSeek implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onProgressChanged(SeekBar s, int p, boolean u) {}

        @Override
        public void onStartTrackingTouch(SeekBar s) {}
    }

    private void retranscribe() {
        if (curAr == null) return;
        if (edited) toast("Re-transcribing (your hand edits are replaced)");
        stopPlayback();
        prefs.edit().remove("take_" + takeId + "_code").apply();
        final Analyzer.Result ar = curAr;
        final List<Analyzer.Onset> oldOn = curOnsets;
        final float oldSens = curOnsetSens;
        final Transcriber.Params prm = Transcriber.Params.decode(curParams.encode());
        final int my = ++analysisSeq;
        infoText.setText("Rewriting…");
        new Thread(() -> {
            List<Analyzer.Onset> on = oldOn;
            if (on == null || Math.abs(oldSens - prm.onsetSens) > 1e-4) on = Analyzer.detect(ar, prm.onsetSens, 0.015f);
            final List<Analyzer.Onset> fon = on;
            final Transcriber.Result res = Transcriber.run(ar, on, kit, prm);
            ui.post(() -> {
                if (my != analysisSeq || screen != 2) return;
                curOnsets = fon;
                curOnsetSens = prm.onsetSens;
                applyResult(res, null);
            });
        }).start();
    }

    private void saveEdits() {
        if (takeId == null || curProj == null) return;
        prefs.edit().putString("take_" + takeId + "_code", curProj.encode()).apply();
    }

    @Override
    public void onGridChanged() {
        if (!edited) {
            edited = true;
            refreshResult();
        }
        saveEdits();
        refreshPatterns();
    }

    @Override
    public void onTrackTap(int track) {
        seq.trigger(track);
        seq.uiHit[track] = System.nanoTime();
        grid.invalidate();
    }

    @Override
    public void onTrackLongPress(final int t) {
        if (curProj == null) return;
        String[] opts = {curProj.mute[t] ? "Unmute" : "Mute", curProj.solo[t] ? "Unsolo" : "Solo",
                "Clear this row in pattern " + Project.letter(editing), "Teach it my " + Project.NAMES[t].toLowerCase(Locale.US) + "…"};
        new AlertDialog.Builder(this)
                .setTitle(Project.NAMES[t])
                .setItems(opts, (d, w) -> {
                    if (w == 0) curProj.mute[t] = !curProj.mute[t];
                    else if (w == 1) curProj.solo[t] = !curProj.solo[t];
                    else if (w == 2) {
                        for (int s = 0; s < Project.STEPS; s++) curProj.steps[editing][t][s] = 0;
                    } else {
                        showTeach();
                        return;
                    }
                    grid.invalidate();
                    onGridChanged();
                }).show();
    }

    // ---------------------------------------------------------------- playback

    private void setPlayMode(int m) {
        playMode = m;
        for (int i = 0; i < 3; i++) {
            style(modeBtns[i], i == m ? 0xFF3A3F4A : PANEL, i == m ? TEAL : 0);
        }
        applyPlayMode();
    }

    private void applyPlayMode() {
        seq.notesOn = playMode != 1;
        if (curAr != null && playMode > 0) {
            seq.backing = curAr.audio;
            seq.backingGain = playMode == 2 ? 0.7f : 0.95f;
        } else {
            seq.backingGain = 0f;
        }
    }

    private void togglePlay() {
        if (curProj == null || curRes == null) return;
        if (playing) {
            stopPlayback();
            return;
        }
        if (seq.proj != curProj) {
            seq.proj = curProj;
            seq.rebuildAll();
        }
        applyPlayMode();
        seq.backingStart = Math.max(0, curRes.firstBarSample);
        seq.startPattern = curProj.chain.length > 0 ? curProj.chain[0] : 0;
        follow = true;
        seq.start();
        playing = true;
        playBtn.setText("■  Stop");
        style(playBtn, 0xFF3A3F4A, 0);
        ui.removeCallbacks(playTicker);
        ui.postDelayed(playTicker, 60);
        grid.postDelayed(() -> grid.invalidate(), 80);
    }

    private void stopPlayback() {
        if (!playing) return;
        seq.stop();
        playing = false;
        if (playBtn != null) {
            playBtn.setText("▶  Play");
            style(playBtn, ACCENT, 0);
        }
        if (screen == 2) refreshPatterns();
    }

    private final Runnable playTicker = new Runnable() {
        int lp = -1, lc = -1;

        @Override
        public void run() {
            if (!playing || screen != 2) return;
            int pat = seq.uiPattern, ch = seq.uiChainPos;
            if (follow && pat != editing) {
                editing = pat;
                grid.setPattern(pat);
            }
            if (pat != lp || ch != lc) {
                lp = pat;
                lc = ch;
                refreshPatterns();
            }
            ui.postDelayed(this, 60);
        }
    };

    // ---------------------------------------------------------------- export

    private Project exportProject() {
        Project p = curProj.copy();
        // Beat Grid's 8th voice is a cowbell, so cymbal hits become accented open hats there
        for (int pat = 0; pat < Project.PATTERNS; pat++) {
            for (int s = 0; s < Project.STEPS; s++) {
                if (p.steps[pat][7][s] > 0) {
                    p.steps[pat][4][s] = 3;
                    p.steps[pat][3][s] = 0;
                }
                p.steps[pat][7][s] = 0;
            }
        }
        p.songMode = true;
        return p;
    }

    private void copyCode() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Beat Grid", exportProject().encode()));
    }

    private void sendToBeatGrid() {
        if (curProj == null) return;
        copyCode();
        Intent launch = getPackageManager().getLaunchIntentForPackage("com.dailyapps.beatgrid");
        if (launch != null) {
            new AlertDialog.Builder(this)
                    .setTitle("Beat copied")
                    .setMessage("In Beat Grid, open ☰ Menu → Import beat code. The code is already filled in, so just tap Import.")
                    .setPositiveButton("Open Beat Grid", (d, w) -> startActivity(launch))
                    .setNegativeButton("Later", null)
                    .show();
        } else {
            new AlertDialog.Builder(this)
                    .setTitle("Beat code copied")
                    .setMessage("Beat Grid isn't installed on this phone. Install it from the daily-apps releases, then use ☰ Menu → Import beat code. You can also share the code.")
                    .setPositiveButton("Share code", (d, w) -> shareCode())
                    .setNegativeButton("OK", null)
                    .show();
        }
    }

    private void shareCode() {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, "A beat I played (" + curProj.bpm + " BPM), transcribed by Drum Scribe. Import it in Beat Grid:\n" + exportProject().encode());
        startActivity(Intent.createChooser(i, "Share beat code"));
    }

    private void resultMenu() {
        String[] items = {"Rename", "Copy beat code", "Share beat code", "Undo hand edits (re-transcribe)", "Delete take"};
        new AlertDialog.Builder(this)
                .setItems(items, (d, w) -> {
                    if (w == 0) renameTake(takeId, () -> titleText.setText(takeMeta(takeId)[0]));
                    else if (w == 1) {
                        if (curProj != null) { copyCode(); toast("Beat code copied"); }
                    } else if (w == 2) {
                        if (curProj != null) shareCode();
                    } else if (w == 3) {
                        edited = false;
                        retranscribe();
                    } else {
                        new AlertDialog.Builder(this).setTitle("Delete this take?")
                                .setPositiveButton("Delete", (d2, w2) -> { deleteTake(takeId); showHome(); })
                                .setNegativeButton("Cancel", null).show();
                    }
                }).show();
    }

    // ================================================================ teach

    private void showTeach() {
        stopPlayback();
        LinearLayout root = column();
        LinearLayout head = row();
        Button back = button("←", PANEL);
        back.setTextSize(18);
        back.setOnClickListener(v -> {
            stopTest();
            if (takeId != null && curAr != null) {
                // come back to the take and re-transcribe with the new kit
                buildResultUi();
                retranscribe();
            } else {
                showHome();
            }
        });
        head.addView(back, lp(48, 44, 0));
        TextView t = text("Teach my kit", 22, Color.WHITE, true);
        t.setPadding((int) (8 * dp), 0, 0, 0);
        head.addView(t);
        root.addView(head);
        TextView ex = text("For each drum you have, tap Teach and hit just that drum 4–8 times, about once a second. "
                + "Untick drums you don't have: fewer choices means fewer mix-ups. Untaught drums use a generic sound.", 13, MUTED, false);
        ex.setPadding(0, (int) (8 * dp), 0, (int) (8 * dp));
        root.addView(ex);

        final Button test = button(testing ? "■ Stop test" : "🎧 Test: hit anything and see what it hears", testing ? 0xFF3A3F4A : TEAL);
        test.setTextColor(testing ? Color.WHITE : Color.BLACK);
        test.setOnClickListener(v -> {
            if (testing) {
                stopTest();
                test.setText("🎧 Test: hit anything and see what it hears");
                style(test, TEAL, 0);
                test.setTextColor(Color.BLACK);
            } else {
                withMic(() -> {
                    if (startTest()) {
                        test.setText("■ Stop test");
                        style(test, 0xFF3A3F4A, 0);
                        test.setTextColor(Color.WHITE);
                    }
                });
            }
        });
        root.addView(test, fullWidth(48, 0));
        heardText = text(" ", 16, Color.WHITE, true);
        heardText.setGravity(Gravity.CENTER);
        heardText.setPadding(0, (int) (6 * dp), 0, (int) (6 * dp));
        root.addView(heardText);

        for (int p = 0; p < Project.TRACKS; p++) root.addView(teachRow(p), fullWidth(-2, 6));

        Button reset = button("Forget everything it learned", PANEL);
        reset.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Forget all taught drums?")
                .setPositiveButton("Forget", (d, w) -> {
                    for (int i = 0; i < Project.TRACKS; i++) kit.forget(i);
                    kit.save(prefs);
                    showTeach();
                })
                .setNegativeButton("Cancel", null).show());
        root.addView(reset, fullWidth(44, 14));
        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setScreen(sv, 3);
    }

    private View teachRow(final int p) {
        LinearLayout r = row();
        int pad = (int) (8 * dp);
        r.setPadding(pad, pad, pad, pad);
        style(r, CARD, 0);
        teachRows[p] = r;
        View stripe = new View(this);
        stripe.setBackgroundColor(Project.COLORS[p]);
        r.addView(stripe, new LinearLayout.LayoutParams((int) (4 * dp), (int) (40 * dp)));
        final CheckBox have = new CheckBox(this);
        have.setChecked(kit.enabled[p]);
        have.setOnCheckedChangeListener((c, on) -> {
            kit.enabled[p] = on;
            if (kit.enabledCount() == 0) {
                kit.enabled[p] = true;
                c.setChecked(true);
                toast("Keep at least one drum");
            }
            kit.save(prefs);
        });
        r.addView(have);
        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.addView(text(Project.NAMES[p], 15, Color.WHITE, true));
        String st = kit.taughtT[p] != null ? "Taught from " + kit.taughtHits[p] + " hits" : "Generic sound";
        txt.addView(text(st, 11, kit.taughtT[p] != null ? TEAL : MUTED, false));
        r.addView(txt, new LinearLayout.LayoutParams(0, -2, 1));
        Views.TemplateView tv = new Views.TemplateView(this);
        tv.set(kit.template(p), Project.COLORS[p]);
        r.addView(tv, lp(64, 30, 0));
        Button teach = button(kit.taughtT[p] != null ? "Redo" : "Teach", PANEL);
        teach.setOnClickListener(v -> withMic(() -> teachPiece(p)));
        teach.setOnLongClickListener(v -> {
            kit.forget(p);
            kit.save(prefs);
            toast(Project.NAMES[p] + " back to the generic sound");
            showTeach();
            return true;
        });
        r.addView(teach, lp(64, 40, 0));
        return r;
    }

    private void teachPiece(final int p) {
        stopTest();
        final Recorder r = new Recorder(8);
        if (!r.start()) {
            toast(r.error != null ? r.error : "Could not record");
            return;
        }
        final int secs = 6;
        final TextView msg = text("", 18, Color.WHITE, true);
        msg.setGravity(Gravity.CENTER);
        final Views.LevelView lv = new Views.LevelView(this);
        lv.rec = r;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * dp);
        box.setPadding(pad, pad, pad, 0);
        box.addView(msg);
        box.addView(lv, fullWidth(90, 12));
        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Teaching: " + Project.NAMES[p])
                .setView(box)
                .setCancelable(false)
                .setNegativeButton("Cancel", null)
                .create();
        final boolean[] cancelled = {false};
        dlg.setOnDismissListener(d -> {
            if (r.isRunning()) {
                cancelled[0] = true;
                r.stop();
            }
        });
        dlg.show();
        final long start = System.currentTimeMillis();
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (cancelled[0]) return;
                long el = System.currentTimeMillis() - start;
                int left = (int) Math.ceil((secs * 1000 - el) / 1000.0);
                msg.setText("Hit the " + Project.NAMES[p].toLowerCase(Locale.US) + " now, about once a second…  " + Math.max(0, left));
                if (el < secs * 1000) {
                    ui.postDelayed(this, 100);
                    return;
                }
                r.stop();
                msg.setText("Learning…");
                final short[] pcm = r.data();
                new Thread(() -> {
                    Analyzer.Result ar = Analyzer.analyze(pcm, pcm.length, true);
                    List<Analyzer.Onset> on = Analyzer.detect(ar, 0.45f, 0.03f);
                    // ignore anything in the first 150 ms (button tap)
                    List<Analyzer.Onset> use = new ArrayList<>();
                    for (Analyzer.Onset o : on) if (o.sample > Analyzer.SR * 15 / 100) use.add(o);
                    final boolean ok = kit.teach(p, use);
                    final int n = use.size();
                    ui.post(() -> {
                        dlg.dismiss();
                        if (ok) {
                            kit.save(prefs);
                            toast("Learned your " + Project.NAMES[p].toLowerCase(Locale.US) + " from " + kit.taughtHits[p] + " hits");
                        } else {
                            Toast.makeText(MainActivity.this, n == 0 ? "Didn't hear any hits. Move closer or hit harder." : "Only heard " + n + " hit. Try again with 4–8 hits.", Toast.LENGTH_LONG).show();
                        }
                        if (screen == 3) showTeach();
                    });
                }).start();
            }
        });
    }

    private boolean startTest() {
        testRec = new Recorder(600);
        if (!testRec.start()) {
            toast(testRec.error != null ? testRec.error : "Could not record");
            testRec = null;
            return false;
        }
        testing = true;
        final Recorder tr = testRec;
        new Thread(() -> {
            int lastAbs = 0;
            float thr = 0.36f - 0.30f * 0.5f;
            float[] g = new float[Project.TRACKS];
            while (testing && tr.isRunning()) {
                try { Thread.sleep(150); } catch (InterruptedException e) { break; }
                int count = tr.count();
                int from = Math.max(Math.max(0, lastAbs - 4096), count - Analyzer.SR * 3);
                short[] seg = tr.tail(from);
                if (seg.length < Analyzer.SR / 2) continue;
                Analyzer.Result ar = Analyzer.analyze(seg, seg.length, false);
                List<Analyzer.Onset> on = Analyzer.detect(ar, 0.5f, 0.012f);
                for (Analyzer.Onset o : on) {
                    int abs = from + o.sample;
                    if (abs <= lastAbs + 1500) continue;
                    if (o.sample > seg.length - (Analyzer.FN + Analyzer.N)) continue; // decay not captured yet
                    lastAbs = abs;
                    final boolean[] hit = kit.classify(o, thr, g);
                    ui.post(() -> showHeard(hit));
                }
            }
        }).start();
        return true;
    }

    private void showHeard(boolean[] hit) {
        if (screen != 3 || heardText == null) return;
        StringBuilder sb = new StringBuilder();
        long now = System.currentTimeMillis();
        for (int p = 0; p < Project.TRACKS; p++) {
            if (!hit[p]) continue;
            if (sb.length() > 0) sb.append(" + ");
            sb.append(Project.NAMES[p]);
            rowFlash[p] = now;
            final int fp = p;
            if (teachRows[p] != null) {
                style(teachRows[p], blendDark(Project.COLORS[p]), 0);
                ui.postDelayed(() -> {
                    if (teachRows[fp] != null && System.currentTimeMillis() - rowFlash[fp] >= 380) style(teachRows[fp], CARD, 0);
                }, 400);
            }
        }
        heardText.setText("Heard: " + sb);
    }

    private static int blendDark(int c) {
        int r = ((c >> 16) & 0xff) * 2 / 5 + 0x1C * 3 / 5;
        int g = ((c >> 8) & 0xff) * 2 / 5 + 0x1F * 3 / 5;
        int b = (c & 0xff) * 2 / 5 + 0x26 * 3 / 5;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private void stopTest() {
        testing = false;
        if (testRec != null) {
            testRec.stop();
            testRec = null;
        }
    }

    // ================================================================ lifecycle

    @Override
    public void onBackPressed() {
        if (screen == 1) finishRecording(false);
        else if (screen == 2) showHome();
        else if (screen == 3) {
            stopTest();
            showHome();
        } else super.onBackPressed();
    }

    @Override
    protected void onResume() {
        super.onResume();
        engine.open();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (screen == 1 && rec != null) finishRecording(true);
        stopPlayback();
        stopTest();
        engine.close();
    }
}
