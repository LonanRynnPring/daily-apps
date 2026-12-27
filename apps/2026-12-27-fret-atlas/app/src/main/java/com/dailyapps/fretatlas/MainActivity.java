package com.dailyapps.fretatlas;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    interface IntCb {
        void run(int v);
    }

    static class Saved {
        int inst, root;
        String name;
        int[] fr;
    }

    private static final String[] TABS = {"Scales", "Chords", "Name it", "Set"};

    private SharedPreferences prefs;
    private Synth synth;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private float d;
    private int screenW;
    private LinearLayout content, tabRow;
    private TextView instBtn;

    private int tab, inst, root, scaleIdx, chordType, fretsCount = 12, voicingSel;
    private boolean flats, lefty, degrees;
    private int[] sel;
    private final List<Saved> saved = new ArrayList<>();
    private int bpm = 80, beats = 2;
    private boolean playing;
    private int setIdx;
    private final List<ChordView> setViews = new ArrayList<>();

    private TextView nameTv, noteTv, detailTv;
    private FretboardView nameFb;
    private List<ChordView> cvs = new ArrayList<>();
    private List<int[]> voicings = new ArrayList<>();

    private int dp(float v) {
        return (int) (v * d + 0.5f);
    }

    private int[] tuning() {
        return Theory.TUNINGS[inst];
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        screenW = getResources().getDisplayMetrics().widthPixels;
        prefs = getSharedPreferences("fretatlas", MODE_PRIVATE);
        synth = new Synth();
        tab = prefs.getInt("tab", 0);
        inst = Math.min(prefs.getInt("inst", 0), Theory.TUNINGS.length - 1);
        root = prefs.getInt("root", 0);
        scaleIdx = Math.min(prefs.getInt("scale", 0), Theory.SCALES.length - 1);
        chordType = Math.min(prefs.getInt("ctype", 0), Theory.CHORDS.length - 1);
        fretsCount = prefs.getInt("frets", 12);
        flats = prefs.getBoolean("flats", false);
        lefty = prefs.getBoolean("lefty", false);
        degrees = prefs.getBoolean("degrees", false);
        bpm = prefs.getInt("bpm", 80);
        beats = prefs.getInt("beats", 2);
        loadSet();

        LinearLayout rootView = new LinearLayout(this);
        rootView.setOrientation(LinearLayout.VERTICAL);
        rootView.setBackgroundColor(Theory.BG);
        rootView.setPadding(dp(10), dp(28), dp(10), 0);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = tv("Fret Atlas", 22, Theory.TEXT, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        head.addView(chip("# / b", false, v -> {
            flats = !flats;
            prefs.edit().putBoolean("flats", flats).apply();
            render();
        }));
        View gap = new View(this);
        head.addView(gap, new LinearLayout.LayoutParams(dp(6), 1));
        head.addView(chip(lefty ? "Left" : "Right", false, v -> {
            lefty = !lefty;
            prefs.edit().putBoolean("lefty", lefty).apply();
            render();
        }));
        rootView.addView(head);

        instBtn = chip("", false, v -> pick("Instrument", instLabels(), inst, i -> {
            inst = i;
            sel = null;
            voicingSel = 0;
            prefs.edit().putInt("inst", inst).apply();
            render();
        }));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-1, -2);
        ilp.topMargin = dp(6);
        rootView.addView(instBtn, ilp);

        tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = dp(6);
        rootView.addView(tabRow, tlp);

        ScrollView sv = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(8), 0, dp(30));
        sv.addView(content);
        rootView.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(rootView);
        render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacksAndMessages(null);
        playing = false;
        synth.stopAll();
    }

    // ---------- small UI helpers ----------

    private TextView tv(String t, float sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private TextView chip(String t, boolean on, View.OnClickListener l) {
        TextView v = tv(t, 14, on ? 0xFF1A1206 : Theory.TEXT, true);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(10), dp(8), dp(10), dp(8));
        v.setMinHeight(dp(44));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(10));
        g.setColor(on ? Theory.ACC : Theory.PANEL);
        g.setStroke(dp(1), on ? Theory.ACC : Theory.LINE);
        v.setBackground(g);
        v.setOnClickListener(l);
        return v;
    }

    private LinearLayout row(View... vs) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (View v : vs) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            r.addView(v, lp);
        }
        return r;
    }

    private void addRow(View... vs) {
        content.addView(row(vs), new LinearLayout.LayoutParams(-1, -2));
    }

    private void pick(String title, String[] items, int cur, final IntCb cb) {
        new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(items, cur,
                new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        cb.run(which);
                    }
                }).show();
    }

    private String[] instLabels() {
        String[] out = new String[Theory.INST_NAMES.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = Theory.INST_NAMES[i] + "  (" + Theory.tuningLabel(i, flats) + ")";
        }
        return out;
    }

    private void rootChips() {
        for (int half = 0; half < 2; half++) {
            View[] vs = new View[6];
            for (int i = 0; i < 6; i++) {
                final int pc = half * 6 + i;
                vs[i] = chip(Theory.note(pc, flats), pc == root, v -> {
                    root = pc;
                    voicingSel = 0;
                    prefs.edit().putInt("root", root).apply();
                    render();
                });
            }
            addRow(vs);
        }
    }

    private FretboardView fretboard(boolean[] mask, int rootPc, int[] selArr) {
        FretboardView f = new FretboardView(this);
        f.config(tuning(), fretsCount, mask, rootPc, flats, degrees, lefty, selArr);
        f.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(26 + 38 * tuning().length)));
        return f;
    }

    private void note(int s, int f) {
        synth.play(new int[]{tuning()[s] + f}, 0);
    }

    private void strum(int instIdx, int[] fr, boolean arp) {
        synth.play(Theory.midiOf(Theory.TUNINGS[instIdx], fr), arp ? 260 : 38);
    }

    private TextView label(String t) {
        TextView v = tv(t, 13, Theory.DIM, true);
        v.setPadding(dp(4), dp(10), dp(4), dp(4));
        return v;
    }

    // ---------- rendering ----------

    private void render() {
        handler.removeCallbacksAndMessages(null);
        playing = false;
        instBtn.setText(Theory.INST_NAMES[inst] + "  (" + Theory.tuningLabel(inst, flats) + ")  v");
        tabRow.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            TextView c = chip(TABS[i], i == tab, v -> {
                tab = t;
                prefs.edit().putInt("tab", tab).apply();
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(dp(2), 0, dp(2), 0);
            tabRow.addView(c, lp);
        }
        content.removeAllViews();
        cvs = new ArrayList<>();
        if (tab == 0) tabScales();
        else if (tab == 1) tabChords();
        else if (tab == 2) tabName();
        else tabSet();
    }

    // ---------- Scales ----------

    private void tabScales() {
        rootChips();
        final int[] sc = Theory.SCALES[scaleIdx];
        addRow(chip(Theory.SCALE_NAMES[scaleIdx] + "  v", false, v ->
                        pick("Scale", Theory.SCALE_NAMES, scaleIdx, i -> {
                            scaleIdx = i;
                            prefs.edit().putInt("scale", i).apply();
                            render();
                        })),
                chip(degrees ? "Degrees" : "Note names", false, v -> {
                    degrees = !degrees;
                    prefs.edit().putBoolean("degrees", degrees).apply();
                    render();
                }),
                chip(fretsCount + " frets", false, v -> {
                    fretsCount = fretsCount == 12 ? 15 : (fretsCount == 15 ? 17 : 12);
                    prefs.edit().putInt("frets", fretsCount).apply();
                    render();
                }));
        boolean[] mask = new boolean[12];
        StringBuilder names = new StringBuilder();
        for (int iv : sc) {
            mask[(root + iv) % 12] = true;
            names.append(Theory.note(root + iv, flats)).append("  ");
        }
        FretboardView fb = fretboard(mask, root, null);
        fb.setTap((s, f) -> note(s, f));
        content.addView(fb);
        TextView nt = tv(Theory.note(root, flats) + " " + Theory.SCALE_NAMES[scaleIdx] + ":  " + names, 16, Theory.TEXT, true);
        nt.setPadding(dp(4), dp(8), dp(4), dp(4));
        content.addView(nt);
        content.addView(tv("Tap any note on the neck to hear it. Orange = root.", 12, Theory.DIM, false));
        addRow(chip("Play scale (up and down)", true, v -> playScale(sc)));

        if (sc.length == 7) {
            content.addView(label("CHORDS BUILT ON EACH NOTE (tap to open in Chords)"));
            View[] vs = new View[7];
            for (int i = 0; i < 7; i++) {
                int a = (root + sc[i]) % 12, b = (root + sc[(i + 2) % 7]) % 12, c = (root + sc[(i + 4) % 7]) % 12;
                final List<int[]> ms = Theory.matches(new int[]{60 + a, 72 + b, 72 + c});
                String nm = ms.isEmpty() ? "?" : Theory.chordName(ms.get(0)[0], ms.get(0)[1], flats);
                final int[] pick = ms.isEmpty() ? null : ms.get(0);
                vs[i] = chip(nm, false, v -> {
                    if (pick == null) return;
                    root = pick[0];
                    chordType = pick[1];
                    voicingSel = 0;
                    tab = 1;
                    prefs.edit().putInt("root", root).putInt("ctype", chordType).putInt("tab", 1).apply();
                    render();
                });
            }
            addRow(vs[0], vs[1], vs[2], vs[3]);
            addRow(vs[4], vs[5], vs[6]);
        }
    }

    private void playScale(int[] sc) {
        handler.removeCallbacksAndMessages(null);
        int m = tuning()[0];
        while (m % 12 != root) m++;
        List<Integer> seq = new ArrayList<>();
        for (int iv : sc) seq.add(m + iv);
        seq.add(m + 12);
        for (int i = seq.size() - 2; i >= 0; i--) seq.add(seq.get(i));
        for (int i = 0; i < seq.size(); i++) {
            final int midi = seq.get(i);
            handler.postDelayed(() -> synth.play(new int[]{midi}, 0), i * 280L);
        }
    }

    // ---------- Chords ----------

    private void tabChords() {
        rootChips();
        final int[] iv = Theory.CHORDS[chordType];
        String[] types = new String[Theory.CHORDS.length];
        for (int i = 0; i < types.length; i++) {
            types[i] = (Theory.CHORD_SYM[i].isEmpty() ? "maj" : Theory.CHORD_SYM[i]) + "  -  " + Theory.CHORD_LONG[i];
        }
        addRow(chip("Type: " + Theory.CHORD_LONG[chordType] + "  v", false, v ->
                pick("Chord type", types, chordType, i -> {
                    chordType = i;
                    voicingSel = 0;
                    prefs.edit().putInt("ctype", i).apply();
                    render();
                })));
        TextView big = tv(Theory.chordName(root, chordType, flats), 30, Theory.ACC, true);
        big.setPadding(dp(4), dp(6), dp(4), 0);
        content.addView(big);
        StringBuilder nn = new StringBuilder();
        boolean[] mask = new boolean[12];
        for (int x : iv) {
            mask[(root + x) % 12] = true;
            nn.append(Theory.note(root + x, flats)).append("  ");
        }
        TextView sub = tv("Notes: " + nn + "  (" + Theory.CHORD_LONG[chordType] + ")", 14, Theory.TEXT, false);
        sub.setPadding(dp(4), 0, dp(4), dp(6));
        content.addView(sub);
        FretboardView fb = fretboard(mask, root, null);
        fb.setTap((s, f) -> note(s, f));
        content.addView(fb);

        content.addView(label("FINGERINGS FOR THIS TUNING (tap to hear)"));
        voicings = Voicer.find(tuning(), root, iv, 9);
        if (voicings.isEmpty()) {
            content.addView(tv("No comfortable fingering found in this tuning. Try another chord type.", 14, Theory.DIM, false));
            return;
        }
        if (voicingSel >= voicings.size()) voicingSel = 0;
        int cardW = (screenW - dp(20) - dp(6) * 3) / 3;
        for (int rIdx = 0; rIdx < voicings.size(); rIdx += 3) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            for (int k = rIdx; k < Math.min(rIdx + 3, voicings.size()); k++) {
                final int idx = k;
                ChordView cv = new ChordView(this);
                cv.set(tuning(), voicings.get(k), root, flats, Theory.fretString(voicings.get(k)));
                cv.setSelectedState(k == voicingSel);
                cv.setOnClickListener(v -> {
                    voicingSel = idx;
                    for (int j = 0; j < cvs.size(); j++) cvs.get(j).setSelectedState(j == idx);
                    refreshDetail();
                    strum(inst, voicings.get(idx), false);
                });
                cvs.add(cv);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cardW, (int) (cardW * 1.45f));
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                r.addView(cv, lp);
            }
            content.addView(r);
        }
        detailTv = tv("", 14, Theory.TEXT, false);
        detailTv.setPadding(dp(4), dp(8), dp(4), dp(4));
        content.addView(detailTv);
        refreshDetail();
        addRow(chip("Strum", true, v -> strum(inst, voicings.get(voicingSel), false)),
                chip("Arpeggio", false, v -> strum(inst, voicings.get(voicingSel), true)),
                chip("+ Add to Set", false, v -> addToSet(voicings.get(voicingSel), root,
                        Theory.chordName(root, chordType, flats))));
    }

    private void refreshDetail() {
        if (detailTv == null || voicings.isEmpty()) return;
        int[] fr = voicings.get(voicingSel);
        detailTv.setText("Frets (low to high string): " + Theory.fretString(fr) + "\n"
                + Theory.describe(Theory.midiOf(tuning(), fr), flats));
    }

    // ---------- Name it ----------

    private void tabName() {
        if (sel == null || sel.length != tuning().length) {
            sel = new int[tuning().length];
            for (int i = 0; i < sel.length; i++) sel[i] = -1;
        }
        content.addView(tv("Tap frets to build a fingering and the app names the chord. Tap a dot again to remove it; tap the open area to ring an open string.", 13, Theory.DIM, false));
        nameFb = fretboard(new boolean[12], -1, sel);
        nameFb.setTap((s, f) -> {
            if (sel[s] == f) {
                sel[s] = -1;
            } else {
                sel[s] = f;
                note(s, f);
            }
            nameFb.invalidate();
            refreshName();
        });
        content.addView(nameFb);
        nameTv = tv("", 24, Theory.ACC, true);
        nameTv.setPadding(dp(4), dp(10), dp(4), 0);
        content.addView(nameTv);
        noteTv = tv("", 14, Theory.TEXT, false);
        noteTv.setPadding(dp(4), dp(2), dp(4), dp(8));
        content.addView(noteTv);
        refreshName();
        addRow(chip("Strum", true, v -> strum(inst, sel, false)),
                chip("Arpeggio", false, v -> strum(inst, sel, true)),
                chip("Clear", false, v -> {
                    for (int i = 0; i < sel.length; i++) sel[i] = -1;
                    nameFb.invalidate();
                    refreshName();
                }));
        addRow(chip("+ Add to Set", false, v -> {
                    int[] midi = Theory.midiOf(tuning(), sel);
                    if (midi.length < 2) {
                        Toast.makeText(this, "Choose at least two notes", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    List<int[]> ms = Theory.matches(midi);
                    String nm = ms.isEmpty() ? "Custom" : Theory.chordName(ms.get(0)[0], ms.get(0)[1], flats);
                    addToSet(sel.clone(), ms.isEmpty() ? -1 : ms.get(0)[0], nm);
                }),
                chip("Open in Chords", false, v -> {
                    List<int[]> ms = Theory.matches(Theory.midiOf(tuning(), sel));
                    if (ms.isEmpty()) {
                        Toast.makeText(this, "No standard chord to open", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    root = ms.get(0)[0];
                    chordType = ms.get(0)[1];
                    voicingSel = 0;
                    tab = 1;
                    prefs.edit().putInt("root", root).putInt("ctype", chordType).putInt("tab", 1).apply();
                    render();
                }));
    }

    private void refreshName() {
        int[] midi = Theory.midiOf(tuning(), sel);
        if (midi.length == 0) {
            nameTv.setText("Tap the neck");
            noteTv.setText("");
            return;
        }
        nameTv.setText(Theory.describe(midi, flats));
        StringBuilder sb = new StringBuilder("Notes (low to high): ");
        for (int m : midi) sb.append(Theory.note(m, flats)).append(' ');
        sb.append("\nFrets: ").append(Theory.fretString(sel));
        noteTv.setText(sb.toString());
    }

    // ---------- Set ----------

    private void addToSet(int[] fr, int rootPc, String name) {
        Saved s = new Saved();
        s.inst = inst;
        s.root = rootPc;
        s.name = name.replace("|", "").replace(";", "").replace(",", "");
        s.fr = fr.clone();
        saved.add(s);
        saveSet();
        Toast.makeText(this, "Added " + name + " to Set (" + saved.size() + ")", Toast.LENGTH_SHORT).show();
    }

    private void saveSet() {
        StringBuilder sb = new StringBuilder();
        for (Saved s : saved) {
            if (sb.length() > 0) sb.append(';');
            sb.append(s.inst).append('|').append(s.root).append('|').append(s.name).append('|');
            for (int i = 0; i < s.fr.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(s.fr[i]);
            }
        }
        prefs.edit().putString("set", sb.toString()).apply();
    }

    private void loadSet() {
        saved.clear();
        String raw = prefs.getString("set", "");
        if (raw == null || raw.isEmpty()) return;
        for (String ent : raw.split(";")) {
            try {
                String[] p = ent.split("\\|");
                Saved s = new Saved();
                s.inst = Integer.parseInt(p[0]);
                s.root = Integer.parseInt(p[1]);
                s.name = p[2];
                String[] fs = p[3].split(",");
                s.fr = new int[fs.length];
                for (int i = 0; i < fs.length; i++) s.fr[i] = Integer.parseInt(fs[i]);
                if (s.inst < 0 || s.inst >= Theory.TUNINGS.length || s.fr.length != Theory.TUNINGS[s.inst].length) continue;
                saved.add(s);
            } catch (Exception e) {
                // skip a damaged entry
            }
        }
    }

    private void tabSet() {
        setViews.clear();
        if (saved.isEmpty()) {
            TextView t = tv("Your Set is empty.\n\nFind a fingering in Chords, or build one in Name it, then press \"+ Add to Set\". The Set loops your chords at a tempo so you can practise changes, and you can share the list as text.", 15, Theory.DIM, false);
            t.setPadding(dp(6), dp(16), dp(6), dp(6));
            content.addView(t);
            return;
        }
        final TextView bpmChip = chip("", false, null);
        final TextView beatChip = chip("", false, null);
        bpmChip.setText("Tempo " + bpm);
        beatChip.setText(beats + (beats == 1 ? " beat" : " beats") + " each");
        bpmChip.setOnClickListener(v -> {
            bpm = bpm >= 160 ? 40 : bpm + 10;
            prefs.edit().putInt("bpm", bpm).apply();
            bpmChip.setText("Tempo " + bpm);
        });
        beatChip.setOnClickListener(v -> {
            beats = beats == 1 ? 2 : (beats == 2 ? 4 : 1);
            prefs.edit().putInt("beats", beats).apply();
            beatChip.setText(beats + (beats == 1 ? " beat" : " beats") + " each");
        });
        final TextView playChip = chip("Play loop", true, null);
        playChip.setOnClickListener(v -> {
            if (playing) {
                playing = false;
                handler.removeCallbacksAndMessages(null);
                for (ChordView cv : setViews) cv.setSelectedState(false);
                playChip.setText("Play loop");
            } else {
                playing = true;
                setIdx = 0;
                playChip.setText("Stop");
                stepSet();
            }
        });
        addRow(playChip, bpmChip, beatChip);
        content.addView(tv("Tempo cycles in steps of 10. Tap a chord to hear it.", 12, Theory.DIM, false));

        int cardW = (screenW - dp(20) - dp(6) * 3) / 3;
        for (int rIdx = 0; rIdx < saved.size(); rIdx += 3) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            for (int k = rIdx; k < Math.min(rIdx + 3, saved.size()); k++) {
                final int idx = k;
                final Saved s = saved.get(k);
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                ChordView cv = new ChordView(this);
                cv.set(Theory.TUNINGS[s.inst], s.fr, s.root, flats, s.name);
                cv.setOnClickListener(v -> strum(s.inst, s.fr, false));
                setViews.add(cv);
                card.addView(cv, new LinearLayout.LayoutParams(cardW, (int) (cardW * 1.45f)));
                TextView rm = tv("remove", 12, Theory.DIM, true);
                rm.setGravity(Gravity.CENTER);
                rm.setPadding(0, dp(8), 0, dp(8));
                rm.setOnClickListener(v -> {
                    saved.remove(idx);
                    saveSet();
                    render();
                });
                card.addView(rm, new LinearLayout.LayoutParams(cardW, -2));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                r.addView(card, lp);
            }
            content.addView(r);
        }
        addRow(chip("Share as text", false, v -> {
                    StringBuilder sb = new StringBuilder("Fret Atlas set (");
                    sb.append(Theory.INST_NAMES[saved.get(0).inst]).append("): ");
                    for (int i = 0; i < saved.size(); i++) {
                        if (i > 0) sb.append(" | ");
                        sb.append(saved.get(i).name).append(' ').append(Theory.fretString(saved.get(i).fr));
                    }
                    Intent it = new Intent(Intent.ACTION_SEND);
                    it.setType("text/plain");
                    it.putExtra(Intent.EXTRA_TEXT, sb.toString());
                    startActivity(Intent.createChooser(it, "Share set"));
                }),
                chip("Clear all", false, v -> new AlertDialog.Builder(this)
                        .setTitle("Clear the whole Set?")
                        .setPositiveButton("Clear", (dlg, w) -> {
                            saved.clear();
                            saveSet();
                            render();
                        })
                        .setNegativeButton("Cancel", null).show()));
    }

    private void stepSet() {
        if (!playing || saved.isEmpty()) return;
        if (setIdx >= saved.size()) setIdx = 0;
        for (int i = 0; i < setViews.size(); i++) setViews.get(i).setSelectedState(i == setIdx);
        Saved s = saved.get(setIdx);
        strum(s.inst, s.fr, false);
        setIdx++;
        long delay = (long) (60000.0 * beats / bpm);
        handler.postDelayed(this::stepSet, delay);
    }
}
