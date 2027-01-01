package com.dailyapps.euclidrings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.Random;

public class MainActivity extends Activity implements Host {
    static final int BG = 0xFF0F1419;
    static final int PANEL = 0xFF1B2430;
    static final String[] PRESET_NAMES = {"Son clave + bass", "3 against 2", "4 against 3", "5 : 4 : 3",
            "Bossa nova", "Bell pattern 12/8", "Clapping phase", "Euclid 13 / 8 / 5"};
    static final int[] PENT = {72, 67, 64, 60, 55, 48};

    Project proj;
    int sel = 0;
    AudioTrack track;
    int frames = 1;
    boolean playing = false;
    final Handler h = new Handler(Looper.getMainLooper());
    RingView ringView;
    RowsView rowsView;
    TextView tvTitle, tvSteps, tvPulses, tvNote, tvSound, tvPattern, tvCycle;
    Button playBtn, muteBtn;
    SeekBar cycleBar;
    final Random rnd = new Random();
    final Runnable rebuildRun = new Runnable() {
        public void run() {
            if (!playing) return;
            float f = phase();
            rebuild(f < 0 ? 0 : f);
        }
    };

    // ---- Host
    public Project project() { return proj; }
    public int selected() { return sel; }

    public float phase() {
        if (!playing || track == null) return -1f;
        try {
            int pos = track.getPlaybackHeadPosition();
            return Math.floorMod(pos, frames) / (float) frames;
        } catch (Exception e) {
            return -1f;
        }
    }

    public void tapStep(int ring, int step) {
        sel = ring;
        Ring r = proj.rings.get(ring);
        r.pat[step] = !r.pat[step];
        changed(true);
    }

    public void selectRing(int ring) {
        sel = ring;
        changed(false);
    }

    // ---- presets
    static Project preset(int i) {
        Project p = new Project();
        p.name = PRESET_NAMES[i];
        switch (i) {
            case 0:
                p.cycle = 3.6f;
                p.rings.add(Ring.fromString("x..x..x...x.x...", 72, 1));
                p.rings.add(Ring.fromString("x...x...x...x...", 43, 3));
                p.rings.add(Ring.fromString("x.x.x.x.x.x.x.x.", 67, 0));
                break;
            case 1:
                p.cycle = 3f;
                p.rings.add(Ring.fromString("xxx", 67, 0));
                p.rings.add(Ring.fromString("xx", 48, 3));
                break;
            case 2:
                p.cycle = 3f;
                p.rings.add(Ring.fromString("xxxx", 64, 0));
                p.rings.add(Ring.fromString("xxx", 52, 2));
                break;
            case 3:
                p.cycle = 4f;
                p.rings.add(Ring.fromString("xxxxx", 72, 0));
                p.rings.add(Ring.fromString("xxxx", 64, 1));
                p.rings.add(Ring.fromString("xxx", 55, 3));
                break;
            case 4:
                p.cycle = 4.2f;
                p.rings.add(Ring.fromString("x..x..x...x..x..", 72, 1));
                p.rings.add(Ring.fromString("x.....x.x.....x.", 43, 3));
                p.rings.add(Ring.fromString("x.x.x.x.x.x.x.x.", 64, 0));
                break;
            case 5:
                p.cycle = 3.2f;
                p.rings.add(Ring.fromString("x.x.xx.x.x.x", 72, 2));
                p.rings.add(Ring.fromString("x..x..x..x..", 48, 3));
                p.rings.add(Ring.fromString("x.xx.xx.x.xx", 60, 1));
                break;
            case 6:
                p.cycle = 4.8f;
                p.rings.add(Ring.fromString("xxx.xx.x.xx.", 72, 1));
                p.rings.add(Ring.fromString("xx.xx.x.xx.x", 67, 1));
                break;
            default:
                p.cycle = 5f;
                p.rings.add(Ring.euclid(13, 5, 72, 2));
                p.rings.add(Ring.euclid(8, 3, 60, 0));
                p.rings.add(Ring.euclid(5, 2, 48, 3));
                break;
        }
        return p;
    }

    // ---- lifecycle
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String cur = getSharedPreferences("state", 0).getString("cur", null);
        proj = cur == null ? null : Project.parse(cur);
        if (proj == null) proj = preset(0);
        getWindow().setStatusBarColor(BG);
        buildUi();
        refreshUi();
    }

    @Override
    protected void onPause() {
        super.onPause();
        getSharedPreferences("state", 0).edit().putString("cur", proj.serialize()).apply();
        stopPlay();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releaseTrack();
    }

    // ---- audio
    void rebuild(float frac) {
        releaseTrack();
        int sr = 22050;
        short[] data = Synth.render(proj, sr);
        frames = data.length;
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(frames * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            track.write(data, 0, frames);
            track.setLoopPoints(0, frames, -1);
            if (frac > 0) track.setPlaybackHeadPosition(Math.min(frames - 1, (int) (frac * frames)));
            track.play();
        } catch (Exception e) {
            releaseTrack();
            playing = false;
            Toast.makeText(this, "Audio unavailable", Toast.LENGTH_SHORT).show();
        }
        ringView.invalidate();
        rowsView.invalidate();
    }

    void releaseTrack() {
        if (track != null) {
            try { track.stop(); } catch (Exception ignored) { }
            try { track.release(); } catch (Exception ignored) { }
            track = null;
        }
    }

    void startPlay() {
        playing = true;
        rebuild(0f);
        playBtn.setText("■  Stop");
    }

    void stopPlay() {
        playing = false;
        h.removeCallbacks(rebuildRun);
        releaseTrack();
        if (playBtn != null) playBtn.setText("▶  Play");
        if (ringView != null) {
            ringView.invalidate();
            rowsView.invalidate();
        }
    }

    void changed(boolean audio) {
        refreshUi();
        if (audio && playing) {
            h.removeCallbacks(rebuildRun);
            h.postDelayed(rebuildRun, 150);
        }
    }

    // ---- UI
    int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    Button btn(String text, View.OnClickListener l) {
        Button bt = new Button(this);
        bt.setText(text);
        bt.setAllCaps(false);
        bt.setTextColor(Color.WHITE);
        bt.setTextSize(14);
        bt.setMinHeight(dp(44));
        bt.setMinimumHeight(dp(44));
        bt.setMinWidth(0);
        bt.setMinimumWidth(0);
        bt.setPadding(dp(8), 0, dp(8), 0);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF2B3A4E);
        g.setCornerRadius(dp(10));
        bt.setBackground(g);
        bt.setOnClickListener(l);
        return bt;
    }

    TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        r.setLayoutParams(lp);
        return r;
    }

    void addWeighted(LinearLayout row, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(3);
        lp.rightMargin = dp(3);
        row.addView(v, lp);
    }

    TextView stepper(LinearLayout parent, String label, final Runnable dec, final Runnable inc) {
        LinearLayout r = row();
        TextView l = text(label, 15, 0xFF8FA3B8);
        r.addView(l, new LinearLayout.LayoutParams(dp(78), ViewGroup.LayoutParams.WRAP_CONTENT));
        Button m = btn("−", new View.OnClickListener() { public void onClick(View v) { dec.run(); } });
        r.addView(m, new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView val = text("", 18, Color.WHITE);
        val.setGravity(Gravity.CENTER);
        val.setTypeface(Typeface.DEFAULT_BOLD);
        r.addView(val, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button pl = btn("+", new View.OnClickListener() { public void onClick(View v) { inc.run(); } });
        r.addView(pl, new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(r);
        return val;
    }

    Ring cur() {
        if (sel >= proj.rings.size()) sel = proj.rings.size() - 1;
        return proj.rings.get(sel);
    }

    void buildUi() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(10), dp(12), dp(24));
        sv.addView(root);

        LinearLayout top = row();
        TextView title = text("Euclid Rings", 22, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        playBtn = btn("▶  Play", new View.OnClickListener() {
            public void onClick(View v) {
                if (playing) stopPlay(); else startPlay();
            }
        });
        top.addView(playBtn, new LinearLayout.LayoutParams(dp(120), ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(top);

        tvTitle = text("", 13, 0xFF8FA3B8);
        root.addView(tvTitle);

        ringView = new RingView(this, this);
        root.addView(ringView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rowsView = new RowsView(this, this);
        root.addView(rowsView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(10), dp(8), dp(10), dp(10));
        GradientDrawable pg = new GradientDrawable();
        pg.setColor(PANEL);
        pg.setCornerRadius(dp(14));
        panel.setBackground(pg);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(12);
        root.addView(panel, plp);

        tvPattern = text("", 15, Color.WHITE);
        tvPattern.setTypeface(Typeface.MONOSPACE);
        panel.addView(tvPattern);

        tvSteps = stepper(panel, "Steps", new Runnable() { public void run() { cur().setSteps(cur().steps - 1); changed(true); } },
                new Runnable() { public void run() { cur().setSteps(cur().steps + 1); changed(true); } });
        tvPulses = stepper(panel, "Pulses", new Runnable() { public void run() { cur().fill(cur().count() - 1); changed(true); } },
                new Runnable() { public void run() { cur().fill(cur().count() + 1); changed(true); } });
        LinearLayout rr = row();
        rr.addView(text("Rotate", 15, 0xFF8FA3B8), new LinearLayout.LayoutParams(dp(78), ViewGroup.LayoutParams.WRAP_CONTENT));
        addWeighted(rr, btn("◀  left", new View.OnClickListener() { public void onClick(View v) { cur().rotate(-1); changed(true); } }));
        addWeighted(rr, btn("right  ▶", new View.OnClickListener() { public void onClick(View v) { cur().rotate(1); changed(true); } }));
        panel.addView(rr);
        tvNote = stepper(panel, "Pitch", new Runnable() { public void run() { cur().note = Math.max(24, cur().note - 1); changed(true); } },
                new Runnable() { public void run() { cur().note = Math.min(96, cur().note + 1); changed(true); } });
        tvSound = stepper(panel, "Sound", new Runnable() { public void run() { cur().wave = (cur().wave + 3) % 4; changed(true); } },
                new Runnable() { public void run() { cur().wave = (cur().wave + 1) % 4; changed(true); } });

        LinearLayout a1 = row();
        muteBtn = btn("Mute", new View.OnClickListener() { public void onClick(View v) { cur().mute = !cur().mute; changed(true); } });
        addWeighted(a1, muteBtn);
        addWeighted(a1, btn("Euclid", new View.OnClickListener() { public void onClick(View v) { cur().fill(cur().count()); changed(true); } }));
        addWeighted(a1, btn("Random", new View.OnClickListener() {
            public void onClick(View v) {
                Ring r = cur();
                for (int i = 0; i < 32; i++) r.pat[i] = i < r.steps && rnd.nextFloat() < 0.38f;
                if (r.count() == 0) r.pat[0] = true;
                changed(true);
            }
        }));
        addWeighted(a1, btn("Clear", new View.OnClickListener() {
            public void onClick(View v) {
                for (int i = 0; i < 32; i++) cur().pat[i] = false;
                changed(true);
            }
        }));
        panel.addView(a1);

        LinearLayout a2 = row();
        addWeighted(a2, btn("+ Ring", new View.OnClickListener() {
            public void onClick(View v) {
                int n = proj.rings.size();
                if (n >= 6) return;
                proj.rings.add(Ring.euclid(7 + n, 3, PENT[n % PENT.length], n % 4));
                sel = n;
                changed(true);
            }
        }));
        addWeighted(a2, btn("− Ring", new View.OnClickListener() {
            public void onClick(View v) {
                if (proj.rings.size() <= 1) return;
                proj.rings.remove(sel);
                sel = Math.max(0, Math.min(sel, proj.rings.size() - 1));
                changed(true);
            }
        }));
        panel.addView(a2);

        tvCycle = text("", 15, 0xFF8FA3B8);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(12);
        panel.addView(tvCycle, clp);
        cycleBar = new SeekBar(this);
        cycleBar.setMax(110);
        cycleBar.setProgress(Math.round((proj.cycle - 1f) * 10));
        cycleBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (!user) return;
                proj.cycle = 1f + p / 10f;
                changed(true);
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        panel.addView(cycleBar);

        LinearLayout m1 = row();
        addWeighted(m1, btn("Presets", new View.OnClickListener() { public void onClick(View v) { showPresets(); } }));
        addWeighted(m1, btn("Save", new View.OnClickListener() { public void onClick(View v) { showSave(); } }));
        addWeighted(m1, btn("Load", new View.OnClickListener() { public void onClick(View v) { showLoad(); } }));
        root.addView(m1);
        LinearLayout m2 = row();
        addWeighted(m2, btn("Share", new View.OnClickListener() { public void onClick(View v) { share(); } }));
        addWeighted(m2, btn("Import", new View.OnClickListener() { public void onClick(View v) { showImport(); } }));
        root.addView(m2);

        TextView hint = text("Tap a dot to toggle a hit. Tap a ring to select it. Pulses are spread evenly (Euclidean rhythm); Rotate shifts the pattern.", 12, 0xFF6B7C8F);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(10);
        root.addView(hint, hlp);

        setContentView(sv);
    }

    void refreshUi() {
        Ring r = cur();
        int col = RingView.COL[sel % RingView.COL.length];
        tvTitle.setText(proj.name + "  ·  ring " + (sel + 1) + " of " + proj.rings.size());
        tvPattern.setText(r.patString().replace('x', '●').replace('.', '·'));
        tvPattern.setTextColor(col);
        tvSteps.setText(String.valueOf(r.steps));
        tvPulses.setText(String.valueOf(r.count()));
        tvNote.setText(Synth.noteName(r.note));
        tvSound.setText(Synth.WAVES[r.wave]);
        muteBtn.setText(r.mute ? "Unmute" : "Mute");
        tvCycle.setText(String.format(java.util.Locale.US, "Cycle length  %.1f s", proj.cycle));
        cycleBar.setProgress(Math.round((proj.cycle - 1f) * 10));
        ringView.requestLayout();
        rowsView.requestLayout();
        ringView.invalidate();
        rowsView.invalidate();
    }

    // ---- dialogs
    void loadProject(Project p) {
        proj = p;
        sel = 0;
        refreshUi();
        if (playing) rebuild(0f);
    }

    void showPresets() {
        new AlertDialog.Builder(this).setTitle("Presets").setItems(PRESET_NAMES, new android.content.DialogInterface.OnClickListener() {
            public void onClick(android.content.DialogInterface d, int which) { loadProject(preset(which)); }
        }).show();
    }

    void showSave() {
        final EditText et = new EditText(this);
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setText(proj.name);
        et.selectAll();
        new AlertDialog.Builder(this).setTitle("Save pattern as").setView(et)
                .setPositiveButton("Save", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        String n = et.getText().toString().trim();
                        if (n.length() == 0) n = "Untitled";
                        proj.name = n;
                        getSharedPreferences("saved", 0).edit().putString(n, proj.serialize()).apply();
                        refreshUi();
                        Toast.makeText(MainActivity.this, "Saved", Toast.LENGTH_SHORT).show();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    void showLoad() {
        final SharedPreferences sp = getSharedPreferences("saved", 0);
        Map<String, ?> all = sp.getAll();
        final ArrayList<String> names = new ArrayList<>(all.keySet());
        Collections.sort(names);
        if (names.isEmpty()) {
            Toast.makeText(this, "No saved patterns yet", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle("Saved patterns")
                .setItems(names.toArray(new String[0]), new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        final String n = names.get(which);
                        new AlertDialog.Builder(MainActivity.this).setTitle(n)
                                .setPositiveButton("Load", new android.content.DialogInterface.OnClickListener() {
                                    public void onClick(android.content.DialogInterface d2, int w2) {
                                        Project p = Project.parse(sp.getString(n, ""));
                                        if (p != null) {
                                            p.name = n;
                                            loadProject(p);
                                        }
                                    }
                                })
                                .setNeutralButton("Delete", new android.content.DialogInterface.OnClickListener() {
                                    public void onClick(android.content.DialogInterface d2, int w2) {
                                        sp.edit().remove(n).apply();
                                    }
                                })
                                .setNegativeButton("Cancel", null).show();
                    }
                }).show();
    }

    String describe() {
        StringBuilder sb = new StringBuilder();
        sb.append("Euclid Rings: ").append(proj.name).append(" (cycle ")
                .append(String.format(java.util.Locale.US, "%.1f", proj.cycle)).append(" s)\n");
        for (int i = 0; i < proj.rings.size(); i++) {
            Ring r = proj.rings.get(i);
            sb.append(r.patString()).append("  ").append(r.count()).append("/").append(r.steps).append("  ")
                    .append(Synth.noteName(r.note)).append(" ").append(Synth.WAVES[r.wave]).append(r.mute ? " (muted)" : "").append('\n');
        }
        sb.append(proj.serialize());
        return sb.toString();
    }

    void share() {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, describe());
        startActivity(Intent.createChooser(i, "Share pattern"));
    }

    void showImport() {
        final EditText et = new EditText(this);
        et.setHint("Paste a shared pattern (the line starting ER1:)");
        et.setMinLines(3);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        new AlertDialog.Builder(this).setTitle("Import pattern").setView(et)
                .setPositiveButton("Import", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        Project p = Project.parse(et.getText().toString());
                        if (p == null) {
                            Toast.makeText(MainActivity.this, "Could not read that pattern", Toast.LENGTH_SHORT).show();
                        } else {
                            p.name = "Imported";
                            loadProject(p);
                        }
                    }
                }).setNegativeButton("Cancel", null).show();
    }
}
