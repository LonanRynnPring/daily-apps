package com.dailyapps.beatgrid;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MainActivity extends Activity implements GridView.Listener, BassView.Listener, PadView.Listener {
    private static final int BG = 0xFF15171C;
    private static final int PANEL = 0xFF232731;
    private static final int ACCENT = 0xFFFF5A5F;
    private static final int REQ_WRITE = 7;

    private SharedPreferences prefs;
    private Project project;
    private Sequencer seq;
    private AudioEngine engine;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();

    private GridView grid;
    private BassView bassView;
    private PadView padView;
    private View bassPanel, padPanel;
    private final Button[] viewBtns = new Button[3];
    private final Button[] bassToolBtns = new Button[3];
    private Button recBtn;
    private TextView padHint;
    private int viewMode = 0;
    private boolean recOn = false;
    private int[] clipBass = null;
    private Button playBtn, songBtn, lenBtn;
    private TextView bpmText, swingLabel, chainText, kitText;
    private SeekBar swingBar;
    private final Button[] patBtns = new Button[Project.PATTERNS];

    private int editing = 0;
    private boolean playing = false;
    private boolean follow = true;
    private float dp;

    private byte[][] clip = null;
    private int clipLen = 16;
    private final ArrayDeque<String> undo = new ArrayDeque<>();
    private String lastState = null;
    private long lastUndoPush = 0;
    private final List<Long> taps = new ArrayList<>();

    private boolean pendingShare = false;
    private int pendingWhat = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        prefs = getSharedPreferences("beatgrid", MODE_PRIVATE);
        project = Project.decode(prefs.getString("current", null));
        if (project == null) {
            project = new Project();
            Presets.apply(project, 0);
        }
        editing = Math.max(0, Math.min(Project.PATTERNS - 1, prefs.getInt("editing", 0)));
        seq = new Sequencer(AudioEngine.SR, project);
        seq.rebuildAll();
        seq.startPattern = editing;
        engine = new AudioEngine(seq);
        lastState = project.encode();
        buildUi();
        viewMode = Math.max(0, Math.min(2, prefs.getInt("view", 0)));
        setBassTool(0);
        refreshAll();
    }

    // ------------------------------------------------------------------ UI

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        int pad = (int) (10 * dp);
        root.setPadding(pad, pad, pad, pad);

        // header
        LinearLayout head = row();
        TextView title = new TextView(this);
        title.setText("Beat Grid");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        kitText = new TextView(this);
        kitText.setTextColor(0xFF9AA3B0);
        kitText.setTextSize(13);
        kitText.setPadding(0, 0, (int) (10 * dp), 0);
        kitText.setOnClickListener(v -> chooseKit());
        head.addView(kitText);
        Button menu = button("☰  Menu", PANEL);
        menu.setOnClickListener(v -> showMenu());
        head.addView(menu, new LinearLayout.LayoutParams(-2, (int) (44 * dp)));
        root.addView(head);

        // transport
        LinearLayout tr = row();
        tr.setPadding(0, (int) (8 * dp), 0, 0);
        playBtn = button("▶  Play", ACCENT);
        playBtn.setTextSize(18);
        playBtn.setOnClickListener(v -> togglePlay());
        tr.addView(playBtn, new LinearLayout.LayoutParams(0, (int) (56 * dp), 1.3f));
        Button minus = button("−", PANEL);
        minus.setTextSize(20);
        minus.setOnClickListener(v -> setBpm(project.bpm - 1));
        minus.setOnLongClickListener(v -> { setBpm(project.bpm - 10); return true; });
        tr.addView(minus, lp(48, 56, 0));
        bpmText = new TextView(this);
        bpmText.setGravity(Gravity.CENTER);
        bpmText.setTextColor(Color.WHITE);
        bpmText.setTextSize(16);
        bpmText.setTypeface(Typeface.DEFAULT_BOLD);
        bpmText.setOnClickListener(v -> askBpm());
        tr.addView(bpmText, new LinearLayout.LayoutParams(0, (int) (56 * dp), 0.8f));
        Button plus = button("+", PANEL);
        plus.setTextSize(20);
        plus.setOnClickListener(v -> setBpm(project.bpm + 1));
        plus.setOnLongClickListener(v -> { setBpm(project.bpm + 10); return true; });
        tr.addView(plus, lp(48, 56, 0));
        Button tap = button("Tap", PANEL);
        tap.setOnClickListener(v -> tapTempo());
        tr.addView(tap, lp(58, 56, 0));
        root.addView(tr);

        // patterns
        LinearLayout pr = row();
        pr.setPadding(0, (int) (8 * dp), 0, (int) (4 * dp));
        for (int p = 0; p < Project.PATTERNS; p++) {
            final int fp = p;
            Button bt = button(Project.letter(p), PANEL);
            bt.setTextSize(16);
            bt.setOnClickListener(v -> selectPattern(fp, true));
            bt.setOnLongClickListener(v -> { patternMenu(fp); return true; });
            patBtns[p] = bt;
            pr.addView(bt, new LinearLayout.LayoutParams(0, (int) (44 * dp), 1));
        }
        root.addView(pr);

        // view switcher: drums / bass / pads
        LinearLayout vr = row();
        vr.setPadding(0, 0, 0, (int) (4 * dp));
        String[] vnames = {"Drums", "Bass", "Pads"};
        for (int i = 0; i < 3; i++) {
            final int fi = i;
            Button bt = button(vnames[i], PANEL);
            bt.setTextSize(14);
            bt.setOnClickListener(v -> setViewMode(fi));
            viewBtns[i] = bt;
            vr.addView(bt, new LinearLayout.LayoutParams(0, (int) (38 * dp), 1));
        }
        root.addView(vr);

        android.widget.FrameLayout area = new android.widget.FrameLayout(this);
        grid = new GridView(this);
        grid.bind(project, seq);
        grid.setListener(this);
        area.addView(grid, new android.widget.FrameLayout.LayoutParams(-1, -1));

        LinearLayout bp = new LinearLayout(this);
        bp.setOrientation(LinearLayout.VERTICAL);
        LinearLayout btools = row();
        btools.setPadding(0, 0, 0, (int) (4 * dp));
        String[] tnames = {"Note", "Accent", "Slide"};
        for (int i = 0; i < 3; i++) {
            final int fi = i;
            Button bt = button(tnames[i], PANEL);
            bt.setTextSize(12);
            bt.setOnClickListener(v -> setBassTool(fi));
            bassToolBtns[i] = bt;
            btools.addView(bt, new LinearLayout.LayoutParams(0, (int) (36 * dp), 1));
        }
        Button bgen = button("Generate", PANEL);
        bgen.setTextSize(12);
        bgen.setOnClickListener(v -> chooseBassGenerate());
        btools.addView(bgen, new LinearLayout.LayoutParams(0, (int) (36 * dp), 1.2f));
        Button bsnd = button("Sound", Project.BASS_COLOR);
        bsnd.setTextSize(12);
        bsnd.setTextColor(Color.BLACK);
        bsnd.setOnClickListener(v -> bassDialog());
        btools.addView(bsnd, new LinearLayout.LayoutParams(0, (int) (36 * dp), 1f));
        bp.addView(btools);
        bassView = new BassView(this);
        bassView.bind(project, seq);
        bassView.setListener(this);
        bp.addView(bassView, new LinearLayout.LayoutParams(-1, 0, 1));
        bassPanel = bp;
        area.addView(bp, new android.widget.FrameLayout.LayoutParams(-1, -1));

        LinearLayout pp = new LinearLayout(this);
        pp.setOrientation(LinearLayout.VERTICAL);
        LinearLayout prow = row();
        recBtn = button("●  Rec", PANEL);
        recBtn.setTextSize(14);
        recBtn.setOnClickListener(v -> toggleRec());
        prow.addView(recBtn, lp(96, 40, 0));
        padHint = new TextView(this);
        padHint.setTextColor(0xFF9AA3B0);
        padHint.setTextSize(12);
        padHint.setPadding((int) (8 * dp), 0, 0, 0);
        prow.addView(padHint, new LinearLayout.LayoutParams(0, -2, 1));
        pp.addView(prow);
        padView = new PadView(this);
        padView.bind(project, seq);
        padView.setListener(this);
        pp.addView(padView, new LinearLayout.LayoutParams(-1, 0, 1));
        padPanel = pp;
        area.addView(pp, new android.widget.FrameLayout.LayoutParams(-1, -1));

        root.addView(area, new LinearLayout.LayoutParams(-1, 0, 1));

        // steps + swing
        LinearLayout sr = row();
        sr.setPadding(0, (int) (6 * dp), 0, 0);
        Button lm = button("◀", PANEL);
        lm.setOnClickListener(v -> setLength(project.length[editing] - 1));
        sr.addView(lm, lp(40, 40, 0));
        lenBtn = button("16 steps", PANEL);
        lenBtn.setTextSize(12);
        lenBtn.setOnClickListener(v -> setLength(project.length[editing] == 16 ? 12 : 16));
        sr.addView(lenBtn, lp(78, 40, 0));
        Button lpb = button("▶", PANEL);
        lpb.setOnClickListener(v -> setLength(project.length[editing] + 1));
        sr.addView(lpb, lp(40, 40, 0));
        swingLabel = new TextView(this);
        swingLabel.setTextColor(0xFFB8C0CC);
        swingLabel.setTextSize(12);
        swingLabel.setPadding((int) (10 * dp), 0, 0, 0);
        sr.addView(swingLabel, lp(78, -2, 0));
        swingBar = new SeekBar(this);
        swingBar.setMax(50);
        swingBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (!fromUser) return;
                project.swing = p / 100f;
                swingLabel.setText("Swing " + p + "%");
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {}

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                committed(true);
            }
        });
        sr.addView(swingBar, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(sr);

        // tools
        LinearLayout tools = row();
        tools.setPadding(0, (int) (6 * dp), 0, 0);
        String[] names = {"Copy", "Paste", "Clear", "Mutate", "Undo"};
        for (int i = 0; i < names.length; i++) {
            final int fi = i;
            Button bt = button(names[i], PANEL);
            bt.setTextSize(13);
            bt.setOnClickListener(v -> tool(fi));
            tools.addView(bt, new LinearLayout.LayoutParams(0, (int) (42 * dp), 1));
        }
        root.addView(tools);

        // song
        LinearLayout so = row();
        so.setPadding(0, (int) (6 * dp), 0, 0);
        songBtn = button("Song", PANEL);
        songBtn.setOnClickListener(v -> toggleSong());
        so.addView(songBtn, lp(80, 44, 0));
        chainText = new TextView(this);
        chainText.setTextColor(Color.WHITE);
        chainText.setTextSize(15);
        chainText.setTypeface(Typeface.MONOSPACE);
        chainText.setGravity(Gravity.CENTER_VERTICAL);
        chainText.setSingleLine(true);
        chainText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        chainText.setPadding((int) (10 * dp), 0, (int) (10 * dp), 0);
        GradientDrawable cg = new GradientDrawable();
        cg.setColor(0xFF1C1F26);
        cg.setCornerRadius(8 * dp);
        chainText.setBackground(cg);
        chainText.setOnClickListener(v -> editChain());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, (int) (44 * dp), 1);
        clp.leftMargin = (int) (6 * dp);
        so.addView(chainText, clp);
        root.addView(so);

        setContentView(root);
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
        styleButton(b, color, 0);
        return b;
    }

    private void styleButton(Button b, int fillColor, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fillColor);
        g.setCornerRadius(10 * dp);
        if (strokeColor != 0) g.setStroke((int) (2 * dp), strokeColor);
        b.setBackground(g);
        ViewGroup.LayoutParams p = b.getLayoutParams();
        if (p instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams l = (LinearLayout.LayoutParams) p;
            l.leftMargin = Math.max(l.leftMargin, (int) (2 * dp));
            l.rightMargin = Math.max(l.rightMargin, (int) (2 * dp));
        }
    }

    private void refreshAll() {
        bpmText.setText(project.bpm + "\nBPM");
        int sw = Math.round(project.swing * 100);
        swingBar.setProgress(sw);
        swingLabel.setText("Swing " + sw + "%");
        lenBtn.setText(project.length[editing] + " steps");
        kitText.setText(Project.KITS[project.kit] + " kit");
        styleButton(songBtn, project.songMode ? 0xFF4FD1C5 : PANEL, 0);
        songBtn.setTextColor(project.songMode ? Color.BLACK : Color.WHITE);
        grid.setPattern(editing);
        bassView.setPattern(editing);
        refreshPatterns();
        refreshChain();
        refreshViewMode();
        grid.invalidate();
        bassView.invalidate();
    }

    private void setViewMode(int m) {
        viewMode = m;
        if (m != 2 && recOn) toggleRec();
        prefs.edit().putInt("view", m).apply();
        refreshViewMode();
    }

    private void refreshViewMode() {
        grid.setVisibility(viewMode == 0 ? View.VISIBLE : View.GONE);
        bassPanel.setVisibility(viewMode == 1 ? View.VISIBLE : View.GONE);
        padPanel.setVisibility(viewMode == 2 ? View.VISIBLE : View.GONE);
        for (int i = 0; i < 3; i++) {
            int col = i == 1 ? Project.BASS_COLOR : (i == 2 ? 0xFF9F7AEA : ACCENT);
            styleButton(viewBtns[i], viewMode == i ? col : PANEL, 0);
            viewBtns[i].setTextColor(viewMode == i && i == 1 ? Color.BLACK : Color.WHITE);
        }
        padHint.setText(recOn ? "Recording into pattern " + Project.letter(playing ? seq.uiPattern : editing)
                + ": hits snap to the nearest 16th" : "Play the drums. Turn on Rec to record into the pattern.");
    }

    private int bassTool = 0;

    private void setBassTool(int t) {
        bassTool = t;
        bassView.setTool(t);
        for (int i = 0; i < 3; i++) {
            styleButton(bassToolBtns[i], bassTool == i ? 0xFF3E5A61 : PANEL, bassTool == i ? Project.BASS_COLOR : 0);
        }
    }

    private void toggleRec() {
        recOn = !recOn;
        padView.setRecording(recOn);
        styleButton(recBtn, recOn ? ACCENT : PANEL, 0);
        recBtn.setText(recOn ? "●  Rec on" : "●  Rec");
        if (recOn && !playing) togglePlay();
        refreshViewMode();
    }

    @Override
    public void onPad(int track) {
        seq.trigger(track);
        if (!recOn || !playing) return;
        int s = seq.quantizedStep(System.nanoTime() - engine.latencyNs);
        int pat = seq.uiPattern;
        if (s < 0 || pat < 0 || pat >= Project.PATTERNS) return;
        if (project.steps[pat][track][s] == 0) {
            project.steps[pat][track][s] = 2;
            committed(false);
            refreshPatterns();
            grid.invalidate();
        }
    }

    @Override
    public void onBassChanged() {
        committed(false);
        refreshPatterns();
    }

    private void chooseBassGenerate() {
        new AlertDialog.Builder(this)
                .setTitle("Bass line for " + Project.letter(editing) + " in " + Project.NOTE_NAMES[project.bassRoot]
                        + " " + Project.SCALE_NAMES[project.bassScale].toLowerCase())
                .setItems(Presets.BASS_STYLES, (d, w) -> {
                    committed(true);
                    Presets.generateBass(project, editing, w, rnd);
                    committed(true);
                    bassView.invalidate();
                    refreshPatterns();
                    if (!playing) togglePlay();
                    Toast.makeText(this, "New bass line. Not quite? Tap Mutate or Undo.", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void bassDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * dp);
        box.setPadding(pad, (int) (8 * dp), pad, 0);

        LinearLayout r1 = row();
        final CheckBox mute = new CheckBox(this);
        mute.setText("Mute bass");
        mute.setChecked(project.bassMute);
        mute.setOnCheckedChangeListener((c, on) -> { project.bassMute = on; bassView.invalidate(); committed(false); });
        r1.addView(mute, new LinearLayout.LayoutParams(0, -2, 1));
        Button hear = button("▶ Hear", Project.BASS_COLOR);
        hear.setTextColor(Color.BLACK);
        hear.setOnClickListener(v -> seq.triggerBass(0));
        r1.addView(hear, lp(90, 40, 0));
        box.addView(r1);

        LinearLayout r2 = row();
        r2.setPadding(0, (int) (8 * dp), 0, 0);
        final Button key = button("Key: " + Project.NOTE_NAMES[project.bassRoot], 0xFF3A3F4A);
        key.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("Key")
                .setSingleChoiceItems(Project.NOTE_NAMES, project.bassRoot, (d, w) -> {
                    project.bassRoot = w;
                    key.setText("Key: " + Project.NOTE_NAMES[w]);
                    seq.triggerBass(0);
                    bassView.invalidate();
                    committed(false);
                    d.dismiss();
                }).show());
        r2.addView(key, new LinearLayout.LayoutParams(0, (int) (42 * dp), 1));
        final Button scale = button(Project.SCALE_NAMES[project.bassScale], 0xFF3A3F4A);
        scale.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("Scale")
                .setSingleChoiceItems(Project.SCALE_NAMES, project.bassScale, (d, w) -> {
                    project.bassScale = w;
                    scale.setText(Project.SCALE_NAMES[w]);
                    bassView.invalidate();
                    committed(false);
                    d.dismiss();
                }).show());
        r2.addView(scale, new LinearLayout.LayoutParams(0, (int) (42 * dp), 1.4f));
        box.addView(r2);

        LinearLayout r3 = row();
        r3.setPadding(0, (int) (6 * dp), 0, 0);
        final Button wave = button("Wave: " + Project.WAVES[project.bassWave], 0xFF3A3F4A);
        wave.setOnClickListener(v -> {
            project.bassWave = (project.bassWave + 1) % Project.WAVES.length;
            wave.setText("Wave: " + Project.WAVES[project.bassWave]);
            seq.triggerBass(0);
            committed(false);
        });
        r3.addView(wave, new LinearLayout.LayoutParams(0, (int) (42 * dp), 1));
        final Button octDown = button("Oct −", 0xFF3A3F4A);
        final Button octUp = button("Oct +", 0xFF3A3F4A);
        octDown.setOnClickListener(v -> {
            project.bassOct = Math.max(0, project.bassOct - 1);
            seq.triggerBass(0);
            bassView.invalidate();
            committed(false);
        });
        octUp.setOnClickListener(v -> {
            project.bassOct = Math.min(2, project.bassOct + 1);
            seq.triggerBass(0);
            bassView.invalidate();
            committed(false);
        });
        r3.addView(octDown, new LinearLayout.LayoutParams(0, (int) (42 * dp), 0.7f));
        r3.addView(octUp, new LinearLayout.LayoutParams(0, (int) (42 * dp), 0.7f));
        box.addView(r3);

        String[] names = {"Cutoff", "Resonance", "Filter envelope", "Decay", "Volume"};
        float[] vals = {project.bassCutoff, project.bassReso, project.bassEnv, project.bassDecay, project.bassVol};
        for (int i = 0; i < names.length; i++) {
            final int fi = i;
            final String nm = names[i];
            final TextView l = label(box, nm + " " + Math.round(vals[i] * 100) + "%");
            SeekBar sb = slider(box, 100, Math.round(vals[i] * 100));
            sb.setOnSeekBarChangeListener(new SimpleSeek() {
                @Override
                public void onProgressChanged(SeekBar s, int p, boolean u) {
                    if (!u) return;
                    float f = p / 100f;
                    switch (fi) {
                        case 0: project.bassCutoff = f; break;
                        case 1: project.bassReso = f; break;
                        case 2: project.bassEnv = f; break;
                        case 3: project.bassDecay = f; break;
                        default: project.bassVol = f; break;
                    }
                    l.setText(nm + " " + p + "%");
                }

                @Override
                public void onStopTrackingTouch(SeekBar s) {
                    if (!playing) seq.triggerBass(0);
                    committed(false);
                }
            });
        }
        TextView tip = new TextView(this);
        tip.setText("Tip: twist Cutoff and Resonance while the beat plays. Accented notes open the filter more; "
                + "slides glide into the note from the one before.");
        tip.setTextSize(12);
        tip.setPadding(0, (int) (10 * dp), 0, (int) (6 * dp));
        box.addView(tip);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        committed(true);
        new AlertDialog.Builder(this)
                .setTitle("Bass sound")
                .setView(sv)
                .setPositiveButton("Done", null)
                .setOnDismissListener(d -> { committed(true); bassView.invalidate(); })
                .show();
    }

    private void refreshPatterns() {
        int playingPat = playing ? seq.uiPattern : -1;
        int q = seq.queued;
        for (int p = 0; p < Project.PATTERNS; p++) {
            Button bt = patBtns[p];
            boolean empty = project.isEmpty(p);
            int fillC = p == editing ? ACCENT : PANEL;
            int stroke = 0;
            if (p == playingPat) stroke = Color.WHITE;
            else if (playing && p == q) stroke = 0xFFFFE066;
            styleButton(bt, fillC, stroke);
            bt.setTextColor(p == editing ? Color.WHITE : (empty ? 0xFF6B7380 : Color.WHITE));
            bt.setText(Project.letter(p) + (empty ? "" : "•"));
        }
    }

    private void refreshChain() {
        StringBuilder sb = new StringBuilder();
        int cur = (playing && project.songMode) ? seq.uiChainPos : -1;
        for (int i = 0; i < project.chain.length; i++) {
            if (i > 0) sb.append(' ');
            String l = Project.letter(project.chain[i]);
            sb.append(i == cur ? "[" + l + "]" : l);
        }
        chainText.setText(project.songMode ? sb.toString() : "Chain: " + sb + "   (tap to edit)");
        chainText.setTextColor(project.songMode ? Color.WHITE : 0xFF8A93A0);
    }

    private final Runnable ticker = new Runnable() {
        int lastPat = -1, lastChain = -1;

        @Override
        public void run() {
            if (!playing) return;
            int pat = seq.uiPattern;
            int ch = seq.uiChainPos;
            if (project.songMode && follow && pat != editing) {
                editing = pat;
                grid.setPattern(editing);
                bassView.setPattern(editing);
                lenBtn.setText(project.length[editing] + " steps");
            }
            if (pat != lastPat || ch != lastChain) {
                lastPat = pat;
                lastChain = ch;
                refreshPatterns();
                refreshChain();
            }
            ui.postDelayed(this, 60);
        }
    };

    // ------------------------------------------------------------ actions

    private void togglePlay() {
        if (playing) {
            seq.stop();
            playing = false;
            playBtn.setText("▶  Play");
            styleButton(playBtn, ACCENT, 0);
            refreshPatterns();
            refreshChain();
        } else {
            seq.startPattern = editing;
            seq.queued = -1;
            follow = true;
            seq.start();
            playing = true;
            playBtn.setText("■  Stop");
            styleButton(playBtn, 0xFF3A3F4A, 0);
            ui.removeCallbacks(ticker);
            ui.postDelayed(ticker, 60);
        }
        grid.invalidate();
        grid.postDelayed(() -> grid.invalidate(), 80);
    }

    private void selectPattern(int p, boolean user) {
        editing = p;
        if (playing) {
            if (project.songMode) {
                if (user) follow = false;
            } else if (seq.uiPattern != p) {
                seq.queued = p;
            } else {
                seq.queued = -1;
            }
        } else {
            seq.startPattern = p;
        }
        grid.setPattern(p);
        bassView.setPattern(p);
        lenBtn.setText(project.length[editing] + " steps");
        refreshPatterns();
        if (recOn) refreshViewMode();
        prefs.edit().putInt("editing", editing).apply();
    }

    private void setBpm(int b) {
        project.bpm = Math.max(40, Math.min(240, b));
        bpmText.setText(project.bpm + "\nBPM");
        committed(false);
    }

    private void askBpm() {
        final EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_NUMBER);
        et.setText(String.valueOf(project.bpm));
        et.setSelectAllOnFocus(true);
        new AlertDialog.Builder(this)
                .setTitle("Tempo (40–240 BPM)")
                .setView(wrap(et))
                .setPositiveButton("Set", (d, w) -> {
                    try {
                        setBpm(Integer.parseInt(et.getText().toString().trim()));
                    } catch (NumberFormatException ignored) {
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void tapTempo() {
        long now = System.currentTimeMillis();
        if (!taps.isEmpty() && now - taps.get(taps.size() - 1) > 2000) taps.clear();
        taps.add(now);
        while (taps.size() > 6) taps.remove(0);
        if (taps.size() >= 2) {
            double avg = (taps.get(taps.size() - 1) - taps.get(0)) / (double) (taps.size() - 1);
            if (avg > 0) setBpm((int) Math.round(60000.0 / avg));
        } else {
            Toast.makeText(this, "Keep tapping on the beat", Toast.LENGTH_SHORT).show();
        }
    }

    private void setLength(int len) {
        project.length[editing] = Math.max(1, Math.min(Project.STEPS, len));
        lenBtn.setText(project.length[editing] + " steps");
        grid.invalidate();
        bassView.invalidate();
        committed(false);
    }

    private void toggleSong() {
        project.songMode = !project.songMode;
        if (playing) {
            // restart cleanly in the new mode
            seq.stop();
            seq.startPattern = editing;
            follow = true;
            seq.start();
        }
        refreshAll();
        committed(true);
        Toast.makeText(this, project.songMode ? "Song mode: plays the chain in order" : "Pattern mode: loops the selected pattern",
                Toast.LENGTH_SHORT).show();
    }

    private void tool(int i) {
        switch (i) {
            case 0:
                clip = new byte[Project.TRACKS][Project.STEPS];
                for (int t = 0; t < Project.TRACKS; t++)
                    System.arraycopy(project.steps[editing][t], 0, clip[t], 0, Project.STEPS);
                clipLen = project.length[editing];
                clipBass = project.bass[editing].clone();
                Toast.makeText(this, "Copied pattern " + Project.letter(editing) + " (drums and bass)", Toast.LENGTH_SHORT).show();
                break;
            case 1:
                if (clip == null) {
                    Toast.makeText(this, "Copy a pattern first", Toast.LENGTH_SHORT).show();
                    return;
                }
                for (int t = 0; t < Project.TRACKS; t++)
                    System.arraycopy(clip[t], 0, project.steps[editing][t], 0, Project.STEPS);
                project.length[editing] = clipLen;
                if (clipBass != null) System.arraycopy(clipBass, 0, project.bass[editing], 0, Project.STEPS);
                committed(true);
                refreshAll();
                break;
            case 2:
                if (viewMode == 1) project.clearBass(editing);
                else project.clearPattern(editing);
                committed(true);
                refreshAll();
                Toast.makeText(this, "Cleared " + (viewMode == 1 ? "bass in " : "drums in ") + Project.letter(editing)
                        + " (Undo to restore)", Toast.LENGTH_SHORT).show();
                break;
            case 3:
                if (viewMode == 1) Presets.mutateBass(project, editing, rnd);
                else Presets.mutate(project, editing, rnd);
                committed(true);
                refreshAll();
                break;
            case 4:
                doUndo();
                break;
        }
    }

    private void patternMenu(final int p) {
        String[] opts = {"Copy " + Project.letter(p) + " to…", "Clear " + Project.letter(p), "Generate into " + Project.letter(p) + "…",
                "Add " + Project.letter(p) + " to song chain"};
        new AlertDialog.Builder(this)
                .setTitle("Pattern " + Project.letter(p))
                .setItems(opts, (d, w) -> {
                    if (w == 0) {
                        String[] targets = new String[Project.PATTERNS];
                        for (int i = 0; i < Project.PATTERNS; i++)
                            targets[i] = Project.letter(i) + (project.isEmpty(i) ? "  (empty)" : "");
                        new AlertDialog.Builder(this).setTitle("Copy " + Project.letter(p) + " to")
                                .setItems(targets, (d2, to) -> {
                                    project.copyPattern(p, to);
                                    committed(true);
                                    refreshAll();
                                }).show();
                    } else if (w == 1) {
                        project.clearPattern(p);
                        project.clearBass(p);
                        committed(true);
                        refreshAll();
                    } else if (w == 2) {
                        selectPattern(p, true);
                        chooseGenerate();
                    } else {
                        appendChain(p);
                        committed(true);
                        refreshChain();
                    }
                }).show();
    }

    private void appendChain(int p) {
        if (project.chain.length >= 64) return;
        int[] n = new int[project.chain.length + 1];
        System.arraycopy(project.chain, 0, n, 0, project.chain.length);
        n[n.length - 1] = p;
        project.chain = n;
    }

    private void editChain() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * dp);
        box.setPadding(pad, pad, pad, 0);
        final TextView show = new TextView(this);
        show.setTextSize(20);
        show.setTypeface(Typeface.MONOSPACE);
        show.setPadding(0, 0, 0, (int) (12 * dp));
        show.setText(project.chainText());
        box.addView(show);
        TextView hint = new TextView(this);
        hint.setText("Tap patterns to add them to the end of the song. Each letter plays for one bar.");
        hint.setTextSize(13);
        hint.setPadding(0, 0, 0, (int) (8 * dp));
        box.addView(hint);
        LinearLayout r1 = row(), r2 = row();
        for (int p = 0; p < Project.PATTERNS; p++) {
            final int fp = p;
            Button bt = button(Project.letter(p), project.isEmpty(p) ? 0xFF555B66 : ACCENT);
            bt.setOnClickListener(v -> {
                appendChain(fp);
                show.setText(project.chainText());
            });
            (p < 4 ? r1 : r2).addView(bt, new LinearLayout.LayoutParams(0, (int) (48 * dp), 1));
        }
        box.addView(r1);
        box.addView(r2);
        LinearLayout r3 = row();
        r3.setPadding(0, (int) (8 * dp), 0, 0);
        Button back = button("⌫ Remove last", 0xFF3A3F4A);
        back.setOnClickListener(v -> {
            if (project.chain.length > 1) {
                int[] n = new int[project.chain.length - 1];
                System.arraycopy(project.chain, 0, n, 0, n.length);
                project.chain = n;
            }
            show.setText(project.chainText());
        });
        r3.addView(back, new LinearLayout.LayoutParams(0, (int) (44 * dp), 1));
        Button clr = button("Reset", 0xFF3A3F4A);
        clr.setOnClickListener(v -> {
            project.chain = new int[]{editing};
            show.setText(project.chainText());
        });
        r3.addView(clr, new LinearLayout.LayoutParams(0, (int) (44 * dp), 1));
        box.addView(r3);
        new AlertDialog.Builder(this)
                .setTitle("Song chain")
                .setView(box)
                .setPositiveButton("Done", null)
                .setOnDismissListener(d -> {
                    committed(true);
                    refreshChain();
                })
                .show();
    }

    // ------------------------------------------------------------ grid listener

    @Override
    public void onGridChanged() {
        committed(false);
        refreshPatterns();
    }

    @Override
    public void onTrackTap(int track) {
        seq.trigger(track);
        seq.uiHit[track] = System.nanoTime();
        grid.invalidate();
    }

    @Override
    public void onTrackLongPress(int track) {
        trackDialog(track);
    }

    private void trackDialog(final int t) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * dp);
        box.setPadding(pad, (int) (8 * dp), pad, 0);

        LinearLayout ms = row();
        final CheckBox mute = new CheckBox(this);
        mute.setText("Mute");
        mute.setChecked(project.mute[t]);
        mute.setOnCheckedChangeListener((c, on) -> { project.mute[t] = on; grid.invalidate(); committed(false); });
        ms.addView(mute, new LinearLayout.LayoutParams(0, -2, 1));
        final CheckBox solo = new CheckBox(this);
        solo.setText("Solo");
        solo.setChecked(project.solo[t]);
        solo.setOnCheckedChangeListener((c, on) -> { project.solo[t] = on; grid.invalidate(); committed(false); });
        ms.addView(solo, new LinearLayout.LayoutParams(0, -2, 1));
        Button prev = button("▶ Hear", Project.COLORS[t]);
        prev.setTextColor(Color.BLACK);
        prev.setOnClickListener(v -> seq.trigger(t));
        ms.addView(prev, lp(90, 40, 0));
        box.addView(ms);

        final TextView volL = label(box, "Volume " + Math.round(project.vol[t] * 100) + "%");
        SeekBar vol = slider(box, 100, Math.round(project.vol[t] * 100));
        vol.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (!u) return;
                project.vol[t] = p / 100f;
                volL.setText("Volume " + p + "%");
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                seq.trigger(t);
                committed(false);
            }
        });

        final TextView tuneL = label(box, tuneText(project.tune[t]));
        SeekBar tune = slider(box, 24, project.tune[t] + 12);
        tune.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (!u) return;
                project.tune[t] = p - 12;
                tuneL.setText(tuneText(p - 12));
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                seq.rebuild(t, project);
                seq.trigger(t);
                committed(false);
            }
        });

        final TextView decL = label(box, "Decay " + Math.round(project.decay[t] * 100) + "%");
        SeekBar dec = slider(box, 170, Math.round(project.decay[t] * 100) - 30);
        dec.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (!u) return;
                project.decay[t] = (p + 30) / 100f;
                decL.setText("Decay " + (p + 30) + "%");
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                seq.rebuild(t, project);
                seq.trigger(t);
                committed(false);
            }
        });

        // Euclidean generator
        final int len = project.length[editing];
        final int[] eu = {Math.max(1, Math.min(len, countHits(t))), 0};
        final TextView euL = label(box, "");
        final Runnable euText = () -> euL.setText("Euclidean rhythm: " + eu[0] + " hits in " + len + " steps, rotate " + eu[1]);
        euText.run();
        SeekBar hits = slider(box, len, eu[0]);
        hits.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (!u) return;
                eu[0] = p;
                euText.run();
                applyEuclid(t, eu[0], eu[1]);
            }
        });
        SeekBar rot = slider(box, Math.max(1, len - 1), 0);
        rot.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (!u) return;
                eu[1] = p;
                euText.run();
                applyEuclid(t, eu[0], eu[1]);
            }
        });

        LinearLayout ops = row();
        ops.setPadding(0, (int) (10 * dp), 0, (int) (6 * dp));
        Button sl = button("◀ Shift", 0xFF3A3F4A);
        sl.setOnClickListener(v -> shiftRow(t, -1));
        ops.addView(sl, new LinearLayout.LayoutParams(0, (int) (42 * dp), 1));
        Button sr = button("Shift ▶", 0xFF3A3F4A);
        sr.setOnClickListener(v -> shiftRow(t, 1));
        ops.addView(sr, new LinearLayout.LayoutParams(0, (int) (42 * dp), 1));
        Button cl = button("Clear row", 0xFF3A3F4A);
        cl.setOnClickListener(v -> {
            for (int s = 0; s < Project.STEPS; s++) project.steps[editing][t][s] = 0;
            grid.invalidate();
            committed(true);
            refreshPatterns();
        });
        ops.addView(cl, new LinearLayout.LayoutParams(0, (int) (42 * dp), 1));
        box.addView(ops);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        committed(true); // snapshot so the whole dialog can be undone
        new AlertDialog.Builder(this)
                .setTitle(Project.NAMES[t] + "  ·  pattern " + Project.letter(editing))
                .setView(sv)
                .setPositiveButton("Done", null)
                .setOnDismissListener(d -> { committed(true); refreshAll(); })
                .show();
    }

    private int countHits(int t) {
        int n = 0;
        for (int s = 0; s < project.length[editing]; s++) if (project.steps[editing][t][s] > 0) n++;
        return n == 0 ? 4 : n;
    }

    private void applyEuclid(int t, int hits, int rot) {
        int len = project.length[editing];
        boolean[] e = Presets.euclid(hits, len, rot);
        byte[] row = project.steps[editing][t];
        for (int s = 0; s < Project.STEPS; s++) {
            if (s >= len) { row[s] = 0; continue; }
            if (e[s]) row[s] = (byte) (row[s] > 0 ? row[s] : (s % 4 == 0 ? 3 : 2));
            else row[s] = 0;
        }
        grid.invalidate();
        committed(false);
        refreshPatterns();
    }

    private void shiftRow(int t, int dir) {
        int len = project.length[editing];
        byte[] row = project.steps[editing][t];
        byte[] n = new byte[Project.STEPS];
        for (int s = 0; s < len; s++) n[((s + dir) % len + len) % len] = row[s];
        System.arraycopy(n, 0, row, 0, len);
        grid.invalidate();
        committed(false);
    }

    private String tuneText(int semis) {
        return "Tune " + (semis > 0 ? "+" : "") + semis + " semitones";
    }

    private TextView label(LinearLayout box, String s) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(13);
        tv.setPadding(0, (int) (10 * dp), 0, 0);
        box.addView(tv);
        return tv;
    }

    private SeekBar slider(LinearLayout box, int max, int value) {
        SeekBar sb = new SeekBar(this);
        sb.setMax(max);
        sb.setProgress(value);
        box.addView(sb, new LinearLayout.LayoutParams(-1, (int) (36 * dp)));
        return sb;
    }

    private abstract static class SimpleSeek implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(SeekBar s) {}

        @Override
        public void onStopTrackingTouch(SeekBar s) {}
    }

    // ------------------------------------------------------------ state / undo

    /** Records a change: pushes an undo snapshot (coalesced) and saves. */
    private void committed(boolean force) {
        long now = System.currentTimeMillis();
        String state = project.encode();
        if (state.equals(lastState)) return;
        if (lastState != null && (force || now - lastUndoPush > 1500)) {
            undo.push(lastState);
            while (undo.size() > 30) undo.removeLast();
            lastUndoPush = now;
        }
        lastState = state;
        prefs.edit().putString("current", state).putInt("editing", editing).apply();
    }

    private void doUndo() {
        String current = project.encode();
        while (!undo.isEmpty()) {
            String s = undo.pop();
            if (s.equals(current)) continue;
            Project p = Project.decode(s);
            if (p == null) continue;
            loadProject(p, false);
            lastState = s;
            lastUndoPush = 0;
            prefs.edit().putString("current", s).apply();
            Toast.makeText(this, "Undone", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, "Nothing to undo", Toast.LENGTH_SHORT).show();
    }

    private void loadProject(Project p, boolean pushUndo) {
        if (pushUndo) {
            undo.push(project.encode());
            while (undo.size() > 30) undo.removeLast();
        }
        boolean soundChanged = p.kit != project.kit;
        for (int t = 0; t < Project.TRACKS; t++)
            if (p.tune[t] != project.tune[t] || p.decay[t] != project.decay[t]) soundChanged = true;
        project = p;
        seq.proj = p;
        if (soundChanged) seq.rebuildAll();
        grid.bind(p, seq);
        bassView.bind(p, seq);
        padView.bind(p, seq);
        if (!p.songMode && seq.queued >= 0) seq.queued = -1;
        refreshAll();
    }

    // ------------------------------------------------------------ menu

    private void showMenu() {
        String[] items = {
                "Starter beats…",
                "Generate a beat into " + Project.letter(editing) + "…",
                "Generate a bass line into " + Project.letter(editing) + "…",
                "Bass sound…",
                "Beat library…",
                "Drum kit: " + Project.KITS[project.kit] + "…",
                "Export as WAV…",
                "Share beat code",
                "Copy beat code",
                "Import beat code…",
                "New empty beat",
                "How to use"
        };
        new AlertDialog.Builder(this)
                .setTitle("Beat Grid")
                .setItems(items, (d, w) -> {
                    switch (w) {
                        case 0: choosePreset(); break;
                        case 1: chooseGenerate(); break;
                        case 2: chooseBassGenerate(); break;
                        case 3: bassDialog(); break;
                        case 4: library(); break;
                        case 5: chooseKit(); break;
                        case 6: chooseExport(); break;
                        case 7: shareCode(); break;
                        case 8: copyText(project.encode()); break;
                        case 9: importCode(); break;
                        case 10: newBeat(); break;
                        default: help(); break;
                    }
                }).show();
    }

    private void choosePreset() {
        String[] items = new String[Presets.NAMES.length];
        for (int i = 0; i < items.length; i++) items[i] = Presets.NAMES[i] + "  ·  " + Presets.BPM[i] + " BPM";
        new AlertDialog.Builder(this)
                .setTitle("Starter beat with bass (fills A and B)")
                .setItems(items, (d, w) -> {
                    Project p = project.copy();
                    Presets.apply(p, w);
                    p.songMode = project.songMode;
                    loadProject(p, true);
                    selectPattern(0, false);
                    committed(true);
                    Toast.makeText(this, Presets.NAMES[w] + " loaded into A (groove) and B (fill)", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void chooseGenerate() {
        new AlertDialog.Builder(this)
                .setTitle("Generate in the style of…")
                .setItems(Presets.NAMES, (d, w) -> {
                    committed(true);
                    Presets.generate(project, editing, w, rnd);
                    committed(true);
                    refreshAll();
                    Toast.makeText(this, "New " + Presets.NAMES[w] + " groove in " + Project.letter(editing)
                            + ". Not quite? Tap Mutate or Undo.", Toast.LENGTH_LONG).show();
                }).show();
    }

    private void chooseKit() {
        new AlertDialog.Builder(this)
                .setTitle("Drum kit")
                .setSingleChoiceItems(Project.KITS, project.kit, (d, w) -> {
                    project.kit = w;
                    seq.rebuildAll();
                    seq.trigger(0);
                    seq.trigger(3);
                    kitText.setText(Project.KITS[w] + " kit");
                    committed(true);
                    d.dismiss();
                }).show();
    }

    private void newBeat() {
        new AlertDialog.Builder(this)
                .setTitle("Start a new empty beat?")
                .setMessage("The current beat can be restored with Undo, or save it to the library first.")
                .setPositiveButton("New beat", (d, w) -> {
                    loadProject(new Project(), true);
                    selectPattern(0, false);
                    committed(true);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ------------------------------------------------------------ library

    private List<String> libNames() {
        List<String> out = new ArrayList<>();
        String s = prefs.getString("lib_names", "");
        for (String n : s.split("\n")) if (!n.trim().isEmpty()) out.add(n);
        return out;
    }

    private void saveLibNames(List<String> names) {
        StringBuilder sb = new StringBuilder();
        for (String n : names) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(n);
        }
        prefs.edit().putString("lib_names", sb.toString()).apply();
    }

    private void library() {
        final List<String> names = libNames();
        String[] items = new String[names.size() + 1];
        items[0] = "＋ Save current beat…";
        for (int i = 0; i < names.size(); i++) items[i + 1] = names.get(i);
        new AlertDialog.Builder(this)
                .setTitle("Beat library (" + names.size() + ")")
                .setItems(items, (d, w) -> {
                    if (w == 0) saveToLibrary();
                    else libraryItem(names.get(w - 1));
                }).show();
    }

    private void saveToLibrary() {
        final EditText et = new EditText(this);
        et.setHint("Beat name");
        et.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("Save beat")
                .setView(wrap(et))
                .setPositiveButton("Save", (d, w) -> {
                    String n = et.getText().toString().trim().replace("\n", " ");
                    if (n.isEmpty()) n = "Beat " + (libNames().size() + 1);
                    List<String> names = libNames();
                    if (!names.contains(n)) names.add(0, n);
                    saveLibNames(names);
                    prefs.edit().putString("lib_" + n, project.encode()).apply();
                    Toast.makeText(this, "Saved “" + n + "”", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void libraryItem(final String name) {
        new AlertDialog.Builder(this)
                .setTitle(name)
                .setItems(new String[]{"Load", "Overwrite with current beat", "Delete"}, (d, w) -> {
                    if (w == 0) {
                        Project p = Project.decode(prefs.getString("lib_" + name, null));
                        if (p == null) {
                            Toast.makeText(this, "Could not read that beat", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        loadProject(p, true);
                        selectPattern(0, false);
                        committed(true);
                        Toast.makeText(this, "Loaded “" + name + "”", Toast.LENGTH_SHORT).show();
                    } else if (w == 1) {
                        prefs.edit().putString("lib_" + name, project.encode()).apply();
                        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
                    } else {
                        List<String> names = libNames();
                        names.remove(name);
                        saveLibNames(names);
                        prefs.edit().remove("lib_" + name).apply();
                    }
                }).show();
    }

    // ------------------------------------------------------------ share / import

    private void shareCode() {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, "My beat (" + project.bpm + " BPM). Import this code in the Beat Grid app:\n" + project.encode());
        startActivity(Intent.createChooser(i, "Share beat code"));
    }

    private void copyText(String s) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Beat Grid", s));
            Toast.makeText(this, "Beat code copied", Toast.LENGTH_SHORT).show();
        }
    }

    private void importCode() {
        final EditText et = new EditText(this);
        et.setHint("Paste a BG1;… code");
        et.setMinLines(3);
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
            CharSequence cs = cm.getPrimaryClip().getItemAt(0).getText();
            if (cs != null && cs.toString().contains("BG1;")) et.setText(cs);
        }
        new AlertDialog.Builder(this)
                .setTitle("Import beat code")
                .setView(wrap(et))
                .setPositiveButton("Import", (d, w) -> {
                    Project p = Project.decode(et.getText().toString());
                    if (p == null) {
                        Toast.makeText(this, "That doesn't look like a Beat Grid code", Toast.LENGTH_LONG).show();
                        return;
                    }
                    loadProject(p, true);
                    selectPattern(0, false);
                    committed(true);
                    Toast.makeText(this, "Beat imported (Undo to go back)", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private View wrap(View v) {
        LinearLayout l = new LinearLayout(this);
        int pad = (int) (20 * dp);
        l.setPadding(pad, (int) (8 * dp), pad, 0);
        l.addView(v, new LinearLayout.LayoutParams(-1, -2));
        return l;
    }

    // ------------------------------------------------------------ WAV export

    private void chooseExport() {
        final String[] what = {
                "Pattern " + Project.letter(editing) + " × 4 bars",
                "Song chain once (" + project.chain.length + " bars)",
                "Song chain twice (" + project.chain.length * 2 + " bars)"
        };
        new AlertDialog.Builder(this)
                .setTitle("Export as WAV")
                .setItems(what, (d, w) -> new AlertDialog.Builder(this)
                        .setTitle(what[w])
                        .setItems(new String[]{"Save to Music/BeatGrid", "Share…"}, (d2, how) -> exportWav(w, how == 1))
                        .show())
                .show();
    }

    private void exportWav(final int what, final boolean share) {
        if (Build.VERSION.SDK_INT < 29
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingShare = share;
            pendingWhat = what;
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_WRITE);
            return;
        }
        Toast.makeText(this, "Rendering…", Toast.LENGTH_SHORT).show();
        final Project p = project.copy();
        final int start = editing;
        new Thread(() -> {
            Uri uri = null;
            String err = null;
            try {
                boolean song = what > 0;
                int bars = what == 0 ? 4 : (what == 1 ? p.chain.length : p.chain.length * 2);
                uri = saveWav(p, song, start, bars);
            } catch (Throwable t) {
                err = t.getMessage();
            }
            final Uri fu = uri;
            final String fe = err;
            ui.post(() -> {
                if (fu == null) {
                    Toast.makeText(this, "Could not export" + (fe != null ? ": " + fe : ""), Toast.LENGTH_LONG).show();
                    return;
                }
                if (share) {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("audio/x-wav");
                    i.putExtra(Intent.EXTRA_STREAM, fu);
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(i, "Share beat"));
                } else {
                    Toast.makeText(this, "Saved to Music/BeatGrid", Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }

    private Uri saveWav(Project p, boolean song, int start, int bars) throws Exception {
        String name = "beat_" + p.bpm + "bpm_" + System.currentTimeMillis() + ".wav";
        ContentResolver cr = getContentResolver();
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        cv.put(MediaStore.MediaColumns.MIME_TYPE, "audio/x-wav");
        if (Build.VERSION.SDK_INT >= 29) {
            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, "Music/BeatGrid");
            cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
        }
        Uri uri = cr.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cv);
        if (uri == null) throw new Exception("no media store entry");
        OutputStream os = cr.openOutputStream(uri);
        if (os == null) throw new Exception("cannot open output");
        try {
            AudioEngine.renderWav(p, song, start, bars, os);
        } finally {
            os.close();
        }
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues done = new ContentValues();
            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
            cr.update(uri, done, null, null);
        }
        return uri;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_WRITE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                exportWav(pendingWhat, pendingShare);
            } else {
                Toast.makeText(this, "Storage permission is needed to save audio on this Android version", Toast.LENGTH_LONG).show();
            }
        }
    }

    // ------------------------------------------------------------ help

    private void help() {
        String msg = "• Tap a cell to add or remove a hit. Drag to paint a row.\n"
                + "• Long-press a cell to change its strength: accent (white bar) → soft → normal.\n"
                + "• Tap a drum name to hear it. Long-press it for mute, solo, volume, tune, decay, "
                + "shifting and the Euclidean rhythm maker (spread N hits evenly, then rotate).\n"
                + "• Patterns A–H are separate bars. While playing, tapping another pattern queues it for the next bar.\n"
                + "• Long-press a pattern to copy it, clear it, generate into it or add it to the song.\n"
                + "• Song mode plays the chain (e.g. A A A B) in order. Tap the chain to edit it.\n"
                + "• ◀ ▶ change the pattern length (odd lengths make polyrhythms against other patterns). "
                + "Swing delays every second 16th note.\n"
                + "• Tap tempo: tap the Tap button on the beat. Long-press − or + to jump 10 BPM.\n"
                + "• Menu: starter beats, beat generator, library, three synthesised kits, WAV export and shareable beat codes.\n"
                + "• Bass: switch to the Bass view and tap the piano roll to place notes (one per step, always in key). "
                + "Tap a note again to remove it, drag to draw. Long-press a note (or use the Accent tool) to accent it; "
                + "the Slide tool makes a note glide in from the one before. The A/S strip under the roll cycles both. "
                + "Generate writes a bass line that follows your kick; Sound sets key, scale, wave, filter and octave.\n"
                + "• Pads: finger-drum the kit. Turn on Rec and every hit is written into the playing pattern, "
                + "snapped to the nearest 16th note.\n"
                + "• Copy/Paste take the whole pattern (drums and bass). Clear and Mutate work on whichever view you're in.\n"
                + "• Everything is saved automatically. Undo covers the last 30 changes.";
        new AlertDialog.Builder(this).setTitle("How to use").setMessage(msg).setPositiveButton("OK", null).show();
    }

    // ------------------------------------------------------------ lifecycle

    @Override
    protected void onResume() {
        super.onResume();
        engine.open();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (recOn) toggleRec();
        if (playing) togglePlay();
        engine.close();
        committed(false);
        prefs.edit().putString("current", project.encode()).putInt("editing", editing).apply();
    }
}
