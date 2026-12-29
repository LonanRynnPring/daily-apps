package com.dailyapps.spectropaint;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

public class MainActivity extends Activity implements PaintView.Listener {
    static final int[] DURS = {4, 8, 12, 16};
    static final int REQ_IMG = 11, REQ_MIC = 12;
    static final int BG = 0xFF0E0B16, BAR = 0xFF1A1526, CHIP = 0xFF2A2340, ACC = 0xFFFFB02E, SEL = 0xFF7C4DFF;
    static final String[] TOOLS = {"Brush", "Eraser", "Line", "Box", "Chord"};

    interface PcmCb {
        void run(short[] pcm);
    }

    PaintView pv;
    final Player player = new Player();
    TextView playBtn, undoBtn, redoBtn, status, titleSub;
    TextView[] toolChips = new TextView[TOOLS.length];
    TextView scaleChip, rootChip, lenChip, toneChip, chordChip, loopChip;
    LinearLayout libPanel, libList;
    int durIdx = 1, timbre = 0;
    boolean loop = false;
    String currentName = "";
    short[] cachePcm;
    String cacheSig = "";
    boolean rendering = false, recording = false;
    float density;

    final Runnable tick = new Runnable() {
        @Override
        public void run() {
            double p = player.position();
            if (p < 0) {
                stopPlay();
            } else {
                pv.setPlayPos(p);
                pv.postOnAnimation(this);
            }
        }
    };

    // ---- lifecycle -----------------------------------------------------

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        density = getResources().getDisplayMetrics().density;
        buildUi();
        SharedPreferences sp = Store.sp(this);
        durIdx = sp.getInt("durIdx", 1);
        timbre = sp.getInt("timbre", 0);
        loop = sp.getBoolean("loop", false);
        pv.scale = sp.getInt("scale", 0);
        pv.root = sp.getInt("root", 0);
        pv.chord = sp.getInt("chord", 0);
        pv.size = sp.getInt("size", 2);
        pv.strength = sp.getFloat("strength", 0.8f);
        pv.tool = sp.getInt("tool", 0);
        currentName = sp.getString("name", "");
        String cur = sp.getString("cur", null);
        if (cur != null) pv.setGrid(Store.dec(cur), false);
        else pv.setGrid(Presets.make(0), false);
        pv.setDur(DURS[durIdx]);
        syncControls();
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveState();
        if (player.isPlaying()) stopPlay();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Convert.cancel = true;
        player.release();
    }

    void saveState() {
        Store.sp(this).edit()
                .putString("cur", Store.enc(pv.g))
                .putInt("durIdx", durIdx).putInt("timbre", timbre).putBoolean("loop", loop)
                .putInt("scale", pv.scale).putInt("root", pv.root).putInt("chord", pv.chord)
                .putInt("size", pv.size).putFloat("strength", pv.strength).putInt("tool", pv.tool)
                .putString("name", currentName).apply();
    }

    @Override
    public void onBackPressed() {
        if (libPanel.getVisibility() == View.VISIBLE) libPanel.setVisibility(View.GONE);
        else super.onBackPressed();
    }

    // ---- UI building ---------------------------------------------------

    int dp(int v) {
        return (int) (v * density + 0.5f);
    }

    TextView chip(String label, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(Color.WHITE);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), 0, dp(12), 0);
        t.setMinHeight(dp(40));
        t.setOnClickListener(l);
        styleChip(t, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        t.setLayoutParams(lp);
        return t;
    }

    void styleChip(TextView t, boolean selected) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(20));
        d.setColor(selected ? SEL : CHIP);
        t.setBackground(d);
    }

    HorizontalScrollView hscroll(LinearLayout inner) {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(inner);
        return hs;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        // top bar
        LinearLayout top = row();
        top.setBackgroundColor(BAR);
        top.setPadding(dp(12), dp(6), dp(6), dp(6));
        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("Spectro Paint");
        title.setTextColor(Color.WHITE);
        title.setTextSize(18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        titleSub = new TextView(this);
        titleSub.setTextColor(0xFF9E94B8);
        titleSub.setTextSize(11);
        titleSub.setSingleLine(true);
        titleBox.addView(title);
        titleBox.addView(titleSub);
        top.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        undoBtn = chip("\u21B6", new View.OnClickListener() {
            public void onClick(View v) {
                pv.undo();
                refreshTop();
            }
        });
        redoBtn = chip("\u21B7", new View.OnClickListener() {
            public void onClick(View v) {
                pv.redo();
                refreshTop();
            }
        });
        playBtn = chip("\u25B6 Play", new View.OnClickListener() {
            public void onClick(View v) {
                togglePlay();
            }
        });
        playBtn.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable pd = new GradientDrawable();
        pd.setCornerRadius(dp(20));
        pd.setColor(0xFFE0861A);
        playBtn.setBackground(pd);
        final TextView menu = chip("\u22EE", null);
        menu.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showMenu(menu);
            }
        });
        top.addView(undoBtn);
        top.addView(redoBtn);
        top.addView(playBtn);
        top.addView(menu);
        root.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // canvas area
        FrameLayout mid = new FrameLayout(this);
        pv = new PaintView(this);
        pv.listener = this;
        mid.addView(pv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setTextSize(15);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(18), dp(10), dp(18), dp(10));
        GradientDrawable sd = new GradientDrawable();
        sd.setCornerRadius(dp(14));
        sd.setColor(0xE6000000);
        status.setBackground(sd);
        status.setVisibility(View.GONE);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        mid.addView(status, slp);
        buildLibrary();
        mid.addView(libPanel, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(mid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // bottom controls
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setBackgroundColor(BAR);
        LinearLayout tools = row();
        for (int i = 0; i < TOOLS.length; i++) {
            final int idx = i;
            toolChips[i] = chip(TOOLS[i], new View.OnClickListener() {
                public void onClick(View v) {
                    pv.tool = idx;
                    syncControls();
                }
            });
            tools.addView(toolChips[i]);
        }
        bottom.addView(hscroll(tools));
        LinearLayout sets = row();
        scaleChip = chip("", new View.OnClickListener() {
            public void onClick(View v) {
                choose("Snap to scale", Grid.SCALE_NAMES, pv.scale, new Pick() {
                    public void on(int i) {
                        pv.scale = i;
                        syncControls();
                    }
                });
            }
        });
        rootChip = chip("", new View.OnClickListener() {
            public void onClick(View v) {
                choose("Scale root note", Grid.NOTE, pv.root, new Pick() {
                    public void on(int i) {
                        pv.root = i;
                        syncControls();
                    }
                });
            }
        });
        lenChip = chip("", new View.OnClickListener() {
            public void onClick(View v) {
                String[] items = new String[DURS.length];
                for (int i = 0; i < DURS.length; i++) items[i] = DURS[i] + " seconds";
                choose("Length of the canvas", items, durIdx, new Pick() {
                    public void on(int i) {
                        durIdx = i;
                        pv.setDur(DURS[i]);
                        syncControls();
                    }
                });
            }
        });
        toneChip = chip("", new View.OnClickListener() {
            public void onClick(View v) {
                choose("Tone", Synth.TIMBRES, timbre, new Pick() {
                    public void on(int i) {
                        timbre = i;
                        syncControls();
                    }
                });
            }
        });
        chordChip = chip("", new View.OnClickListener() {
            public void onClick(View v) {
                choose("Chord tool shape", PaintView.CHORD_NAMES, pv.chord, new Pick() {
                    public void on(int i) {
                        pv.chord = i;
                        pv.tool = PaintView.T_CHORD;
                        syncControls();
                    }
                });
            }
        });
        loopChip = chip("", new View.OnClickListener() {
            public void onClick(View v) {
                loop = !loop;
                syncControls();
            }
        });
        sets.addView(scaleChip);
        sets.addView(rootChip);
        sets.addView(lenChip);
        sets.addView(toneChip);
        sets.addView(chordChip);
        sets.addView(loopChip);
        bottom.addView(hscroll(sets));

        LinearLayout sliders = row();
        sliders.setPadding(dp(10), 0, dp(10), dp(4));
        sliders.addView(label("Size"));
        SeekBar sizeBar = new SeekBar(this);
        sizeBar.setMax(5);
        sizeBar.setProgress(1);
        tint(sizeBar);
        sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                pv.size = p + 1;
            }

            public void onStartTrackingTouch(SeekBar s) {
            }

            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        sliders.addView(sizeBar, new LinearLayout.LayoutParams(0, dp(36), 1f));
        sliders.addView(label("Loudness"));
        SeekBar strBar = new SeekBar(this);
        strBar.setMax(90);
        strBar.setProgress(70);
        tint(strBar);
        strBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                pv.strength = (p + 10) / 100f;
            }

            public void onStartTrackingTouch(SeekBar s) {
            }

            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        sliders.addView(strBar, new LinearLayout.LayoutParams(0, dp(36), 1f));
        bottom.addView(sliders);
        sizeBar.setTag("size");
        strBar.setTag("str");
        root.addView(bottom, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);
    }

    TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(0xFFB8AED0);
        t.setTextSize(12);
        t.setPadding(dp(4), 0, dp(4), 0);
        return t;
    }

    void tint(SeekBar s) {
        s.setProgressTintList(ColorStateList.valueOf(ACC));
        s.setThumbTintList(ColorStateList.valueOf(ACC));
    }

    void syncControls() {
        for (int i = 0; i < TOOLS.length; i++) styleChip(toolChips[i], pv.tool == i);
        scaleChip.setText("Scale: " + Grid.SCALE_NAMES[pv.scale].split(" ")[0]);
        rootChip.setText("Root: " + Grid.NOTE[pv.root]);
        lenChip.setText("Length: " + DURS[durIdx] + "s");
        toneChip.setText("Tone: " + Synth.TIMBRES[timbre]);
        chordChip.setText("Chord: " + PaintView.CHORD_NAMES[pv.chord]);
        loopChip.setText(loop ? "Loop: on" : "Loop: off");
        styleChip(loopChip, loop);
        styleChip(scaleChip, pv.scale != 0);
        refreshTop();
        pv.invalidate();
    }

    void refreshTop() {
        undoBtn.setAlpha(pv.canUndo() ? 1f : 0.4f);
        redoBtn.setAlpha(pv.canRedo() ? 1f : 0.4f);
        titleSub.setText(currentName.length() > 0 ? currentName : "Paint sound: left = low, up = high pitch");
    }

    interface Pick {
        void on(int i);
    }

    void choose(String title, String[] items, int cur, final Pick p) {
        final AlertDialog[] dlg = new AlertDialog[1];
        dlg[0] = new AlertDialog.Builder(this).setTitle(title)
                .setSingleChoiceItems(items, cur, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        d.dismiss();
                        p.on(which);
                    }
                }).setNegativeButton("Cancel", null).create();
        dlg[0].show();
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    void showStatus(String s) {
        status.setText(s);
        status.setVisibility(View.VISIBLE);
    }

    void hideStatus() {
        status.setVisibility(View.GONE);
    }

    // ---- PaintView.Listener ---------------------------------------------

    @Override
    public void onEdited() {
        refreshTop();
    }

    @Override
    public void onAudition(int row) {
        player.playTone(Synth.tone(row, timbre));
    }

    // ---- playback -------------------------------------------------------

    void withPcm(final PcmCb cb) {
        if (pv.isEmpty()) {
            toast("Paint something first");
            return;
        }
        final String sig = pv.version + "|" + DURS[durIdx] + "|" + timbre;
        if (cachePcm != null && sig.equals(cacheSig)) {
            cb.run(cachePcm);
            return;
        }
        if (rendering) return;
        rendering = true;
        showStatus("Rendering sound...");
        final byte[] copy = pv.g.clone();
        final double d = DURS[durIdx];
        final int t = timbre;
        new Thread(new Runnable() {
            public void run() {
                final short[] pcm = Synth.render(copy, d, t);
                runOnUiThread(new Runnable() {
                    public void run() {
                        rendering = false;
                        hideStatus();
                        cachePcm = pcm;
                        cacheSig = sig;
                        cb.run(pcm);
                    }
                });
            }
        }).start();
    }

    void togglePlay() {
        if (player.isPlaying()) {
            stopPlay();
            return;
        }
        withPcm(new PcmCb() {
            public void run(short[] pcm) {
                player.start(pcm, loop);
                playBtn.setText("\u25A0 Stop");
                pv.removeCallbacks(tick);
                pv.postOnAnimation(tick);
            }
        });
    }

    void stopPlay() {
        player.stop();
        pv.removeCallbacks(tick);
        pv.setPlayPos(-1);
        playBtn.setText("\u25B6 Play");
    }

    // ---- menu -----------------------------------------------------------

    void showMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        String[] items = {"New / starter picture", "Save to library", "Library", "Record from microphone",
                "Photo to sound", "Write text as sound", "Transform...", "Save WAV to Music", "Share WAV", "Guide"};
        for (int i = 0; i < items.length; i++) pm.getMenu().add(0, i, i, items[i]);
        pm.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            public boolean onMenuItemClick(android.view.MenuItem it) {
                switch (it.getItemId()) {
                    case 0:
                        newPicture();
                        break;
                    case 1:
                        saveDialog();
                        break;
                    case 2:
                        showLibrary();
                        break;
                    case 3:
                        startMic();
                        break;
                    case 4:
                        pickPhoto();
                        break;
                    case 5:
                        writeText();
                        break;
                    case 6:
                        transformDialog();
                        break;
                    case 7:
                        exportWav(false);
                        break;
                    case 8:
                        exportWav(true);
                        break;
                    default:
                        guide();
                        break;
                }
                return true;
            }
        });
        pm.show();
    }

    void replaceGrid(byte[] g, String name) {
        stopPlay();
        pv.setGrid(g, true);
        currentName = name;
        refreshTop();
    }

    void newPicture() {
        String[] items = new String[Presets.NAMES.length + 1];
        items[0] = "Blank canvas";
        for (int i = 0; i < Presets.NAMES.length; i++) items[i + 1] = "Starter: " + Presets.NAMES[i];
        choose("New picture", items, -1, new Pick() {
            public void on(int i) {
                if (i == 0) replaceGrid(new byte[Grid.ROWS * Grid.COLS], "");
                else replaceGrid(Presets.make(i - 1), "");
            }
        });
    }

    void transformDialog() {
        String[] items = {"Reverse in time", "Flip pitch upside down", "Up one octave", "Down one octave",
                "Up a semitone", "Down a semitone", "Slide later (wraps)", "Slide earlier (wraps)",
                "Thicken lines", "Add echoes", "Fade out", "Clear everything"};
        choose("Transform", items, -1, new Pick() {
            public void on(int i) {
                stopPlay();
                switch (i) {
                    case 0:
                        pv.reverse();
                        break;
                    case 1:
                        pv.flipPitch();
                        break;
                    case 2:
                        pv.shiftPitch(12);
                        break;
                    case 3:
                        pv.shiftPitch(-12);
                        break;
                    case 4:
                        pv.shiftPitch(1);
                        break;
                    case 5:
                        pv.shiftPitch(-1);
                        break;
                    case 6:
                        pv.shiftTime(4);
                        break;
                    case 7:
                        pv.shiftTime(-4);
                        break;
                    case 8:
                        pv.thicken();
                        break;
                    case 9:
                        pv.echo();
                        break;
                    case 10:
                        pv.fadeOut();
                        break;
                    default:
                        pv.clear();
                        break;
                }
                refreshTop();
            }
        });
    }

    // ---- microphone -----------------------------------------------------

    void startMic() {
        if (recording) return;
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        new AlertDialog.Builder(this).setTitle("Record from microphone")
                .setMessage("Sing, whistle, speak, clap or play an instrument for " + DURS[durIdx]
                        + " seconds (the Length setting). The sound is turned into a picture you can edit and replay. This replaces the canvas; Undo brings it back.")
                .setPositiveButton("Record", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        doRecord();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == REQ_MIC) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) startMic();
            else toast("Microphone permission is needed to record");
        }
    }

    void doRecord() {
        stopPlay();
        recording = true;
        showStatus("Recording... 0%");
        Convert.record(DURS[durIdx], new Convert.Cb() {
            public void progress(float f) {
                showStatus("Recording... " + Math.round(f * 100) + "%");
            }

            public void done(byte[] grid) {
                recording = false;
                hideStatus();
                replaceGrid(grid, "Microphone take");
                toast("Heard it. Press Play to hear it re-synthesised");
            }

            public void error(String msg) {
                recording = false;
                hideStatus();
                toast(msg);
            }
        });
    }

    // ---- photo and text ---------------------------------------------------

    void pickPhoto() {
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            startActivityForResult(i, REQ_IMG);
        } catch (Exception e) {
            toast("No photo picker available");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_IMG || res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        final Bitmap bmp = decode(uri);
        if (bmp == null) {
            toast("Could not read that picture");
            return;
        }
        choose("Which parts are loud?", new String[]{"Bright parts are loud", "Dark parts are loud"}, 0, new Pick() {
            public void on(int i) {
                replaceGrid(Convert.fromBitmap(bmp, i == 1), "Photo");
                toast("Top of the photo = high notes. Press Play");
            }
        });
    }

    Bitmap decode(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, o);
            in.close();
            int s = 1;
            while (Math.max(o.outWidth, o.outHeight) / s > 900) s *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = s;
            in = getContentResolver().openInputStream(uri);
            Bitmap b = BitmapFactory.decodeStream(in, null, o);
            in.close();
            return b;
        } catch (Exception e) {
            return null;
        }
    }

    void writeText() {
        final EditText et = new EditText(this);
        et.setHint("Hi!");
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this).setTitle("Write text in the spectrogram")
                .setMessage("Letters are drawn as tones: a short word works best.")
                .setView(et)
                .setPositiveButton("Draw", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String t = et.getText().toString().trim();
                        if (t.length() == 0) return;
                        replaceGrid(textGrid(t), "Text: " + t);
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    byte[] textGrid(String t) {
        int W = Grid.COLS * 6, H = Grid.ROWS * 6;
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.BLACK);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        p.setTextSize(200);
        float tw = p.measureText(t);
        Paint.FontMetrics fm = p.getFontMetrics();
        float th = fm.descent - fm.ascent;
        float k = Math.min(W * 0.94f / tw, H * 0.82f / th);
        p.setTextSize(200 * k);
        tw = p.measureText(t);
        fm = p.getFontMetrics();
        c.drawText(t, (W - tw) / 2f, H / 2f - (fm.ascent + fm.descent) / 2f, p);
        return Convert.fromBitmap(b, false);
    }

    // ---- library --------------------------------------------------------

    void buildLibrary() {
        libPanel = new LinearLayout(this);
        libPanel.setOrientation(LinearLayout.VERTICAL);
        libPanel.setBackgroundColor(BG);
        libPanel.setClickable(true);
        libPanel.setVisibility(View.GONE);
        LinearLayout head = row();
        head.setPadding(dp(14), dp(8), dp(8), dp(8));
        TextView t = new TextView(this);
        t.setText("Library");
        t.setTextColor(Color.WHITE);
        t.setTextSize(20);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(chip("Close", new View.OnClickListener() {
            public void onClick(View v) {
                libPanel.setVisibility(View.GONE);
            }
        }));
        libPanel.addView(head);
        ScrollView sv = new ScrollView(this);
        libList = new LinearLayout(this);
        libList.setOrientation(LinearLayout.VERTICAL);
        libList.setPadding(dp(10), 0, dp(10), dp(10));
        sv.addView(libList);
        libPanel.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    static class Thumb extends View {
        final Bitmap b = Bitmap.createBitmap(Grid.COLS, Grid.ROWS, Bitmap.Config.ARGB_8888);
        final Paint p = new Paint();
        final Rect src = new Rect(0, 0, Grid.COLS, Grid.ROWS);

        Thumb(Context c, byte[] g) {
            super(c);
            int[] px = new int[Grid.COLS * Grid.ROWS];
            for (int r = 0; r < Grid.ROWS; r++) {
                for (int cc = 0; cc < Grid.COLS; cc++) {
                    int v = g[r * Grid.COLS + cc] & 0xFF;
                    px[(Grid.ROWS - 1 - r) * Grid.COLS + cc] = v == 0 ? 0xFF0B0814 : PaintView.PALETTE[v];
                }
            }
            b.setPixels(px, 0, Grid.COLS, 0, 0, Grid.COLS, Grid.ROWS);
            p.setFilterBitmap(false);
        }

        @Override
        protected void onDraw(Canvas cv) {
            cv.drawBitmap(b, src, new RectF(0, 0, getWidth(), getHeight()), p);
        }
    }

    void showLibrary() {
        libPanel.setVisibility(View.VISIBLE);
        fillLibrary();
    }

    void fillLibrary() {
        libList.removeAllViews();
        final List<Store.Piece> all = Store.list(this);
        if (all.isEmpty()) {
            TextView e = new TextView(this);
            e.setText("Nothing saved yet. Use the menu > Save to library.");
            e.setTextColor(0xFFB8AED0);
            e.setPadding(dp(8), dp(24), dp(8), 0);
            libList.addView(e);
            return;
        }
        for (int i = all.size() - 1; i >= 0; i--) {
            final Store.Piece p = all.get(i);
            final int idx = i;
            LinearLayout item = row();
            item.setPadding(dp(8), dp(8), dp(8), dp(8));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(BAR);
            bg.setCornerRadius(dp(12));
            item.setBackground(bg);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.setMargins(0, dp(5), 0, dp(5));
            item.setLayoutParams(ilp);
            item.addView(new Thumb(this, p.g), new LinearLayout.LayoutParams(dp(96), dp(72)));
            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setPadding(dp(10), 0, dp(4), 0);
            TextView n = new TextView(this);
            n.setText(p.name);
            n.setTextColor(Color.WHITE);
            n.setTextSize(15);
            n.setTypeface(Typeface.DEFAULT_BOLD);
            TextView sub = new TextView(this);
            sub.setText(Math.round(p.dur) + " s \u00B7 " + Synth.TIMBRES[Math.max(0, Math.min(2, p.timbre))]);
            sub.setTextColor(0xFF9E94B8);
            sub.setTextSize(12);
            info.addView(n);
            info.addView(sub);
            LinearLayout btns = row();
            btns.addView(chip("Rename", new View.OnClickListener() {
                public void onClick(View v) {
                    renameDialog(all, idx);
                }
            }));
            btns.addView(chip("Delete", new View.OnClickListener() {
                public void onClick(View v) {
                    new AlertDialog.Builder(MainActivity.this).setTitle("Delete \"" + p.name + "\"?")
                            .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                                public void onClick(DialogInterface d, int w) {
                                    all.remove(idx);
                                    Store.saveAll(MainActivity.this, all);
                                    fillLibrary();
                                }
                            }).setNegativeButton("Cancel", null).show();
                }
            }));
            info.addView(hscroll(btns));
            item.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            item.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    durIdx = nearestDur(p.dur);
                    timbre = Math.max(0, Math.min(2, p.timbre));
                    pv.setDur(DURS[durIdx]);
                    replaceGrid(p.g, p.name);
                    syncControls();
                    libPanel.setVisibility(View.GONE);
                }
            });
            libList.addView(item);
        }
    }

    int nearestDur(double d) {
        int best = 0;
        for (int i = 0; i < DURS.length; i++) if (Math.abs(DURS[i] - d) < Math.abs(DURS[best] - d)) best = i;
        return best;
    }

    void renameDialog(final List<Store.Piece> all, final int idx) {
        final EditText et = new EditText(this);
        et.setText(all.get(idx).name);
        et.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("Rename").setView(et)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String s = et.getText().toString().trim();
                        if (s.length() == 0) return;
                        all.get(idx).name = s;
                        Store.saveAll(MainActivity.this, all);
                        fillLibrary();
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    void saveDialog() {
        if (pv.isEmpty()) {
            toast("Nothing to save yet");
            return;
        }
        final EditText et = new EditText(this);
        et.setSingleLine(true);
        et.setText(currentName.length() > 0 ? currentName : "Sound " + (Store.list(this).size() + 1));
        et.selectAll();
        new AlertDialog.Builder(this).setTitle("Save to library").setView(et)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String s = et.getText().toString().trim();
                        if (s.length() == 0) s = "Untitled";
                        List<Store.Piece> all = Store.list(MainActivity.this);
                        Store.Piece p = null;
                        for (Store.Piece q : all) if (q.name.equals(s)) p = q;
                        if (p == null) {
                            p = new Store.Piece();
                            all.add(p);
                        }
                        p.name = s;
                        p.dur = DURS[durIdx];
                        p.timbre = timbre;
                        p.g = pv.g.clone();
                        p.ts = System.currentTimeMillis();
                        Store.saveAll(MainActivity.this, all);
                        currentName = s;
                        refreshTop();
                        toast("Saved");
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    // ---- export ---------------------------------------------------------

    void exportWav(final boolean share) {
        if (Build.VERSION.SDK_INT < 29) {
            toast("Saving WAV files needs Android 10 or newer");
            return;
        }
        withPcm(new PcmCb() {
            public void run(final short[] pcm) {
                showStatus("Saving WAV...");
                new Thread(new Runnable() {
                    public void run() {
                        Uri u = null;
                        String err = null;
                        try {
                            String base = currentName.length() > 0 ? currentName.replaceAll("[^A-Za-z0-9]+", "_") : "spectro";
                            ContentValues cv = new ContentValues();
                            cv.put(MediaStore.MediaColumns.DISPLAY_NAME, base + "_" + System.currentTimeMillis() + ".wav");
                            cv.put(MediaStore.MediaColumns.MIME_TYPE, "audio/x-wav");
                            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, "Music/SpectroPaint");
                            cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
                            u = getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cv);
                            OutputStream os = getContentResolver().openOutputStream(u);
                            os.write(Synth.wav(pcm));
                            os.close();
                            ContentValues done = new ContentValues();
                            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                            getContentResolver().update(u, done, null, null);
                        } catch (Exception e) {
                            err = String.valueOf(e.getMessage());
                            u = null;
                        }
                        final Uri fu = u;
                        final String ferr = err;
                        runOnUiThread(new Runnable() {
                            public void run() {
                                hideStatus();
                                if (fu == null) {
                                    toast("Save failed: " + ferr);
                                    return;
                                }
                                if (share) {
                                    Intent i = new Intent(Intent.ACTION_SEND);
                                    i.setType("audio/x-wav");
                                    i.putExtra(Intent.EXTRA_STREAM, fu);
                                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                    startActivity(Intent.createChooser(i, "Share sound"));
                                } else {
                                    toast("Saved to Music/SpectroPaint");
                                }
                            }
                        });
                    }
                }).start();
            }
        });
    }

    // ---- guide ----------------------------------------------------------

    void guide() {
        String t = "Paint sound. Left to right is time, bottom to top is pitch (the piano strip shows the notes, A2 to A8). "
                + "Bright, hot colours are loud; every painted row becomes a sine wave that follows your picture.\n\n"
                + "TOOLS\n"
                + "Brush: draw freely. Size and Loudness sliders set the stroke.\n"
                + "Eraser: rub out.\n"
                + "Line: drag from one point to another for a glide.\n"
                + "Box: a filled block (a cluster of notes, or noise-like in chromatic mode).\n"
                + "Chord: drag sideways to hold a whole chord for as long as you drag; pick the chord shape on its chip.\n\n"
                + "SCALE SNAP\n"
                + "Choose a scale and root to restrict painting to in-key notes. Off-key rows darken. Chromatic allows every semitone, so you can slide through the gaps.\n\n"
                + "KEYS\n"
                + "Touch or slide along the piano strip to hear notes.\n\n"
                + "MICROPHONE\n"
                + "Record sings, whistles, voice and claps as a picture. Edit it, reverse it, fade it, and replay.\n\n"
                + "PHOTO and TEXT\n"
                + "Photo to sound turns brightness into loudness. Write text draws words you can hear (and see on a spectrogram app).\n\n"
                + "TRANSFORM\n"
                + "Reverse, flip, shift by octave, thicken, echo, fade.\n\n"
                + "Everything is saved automatically. Library keeps named pictures. WAV export goes to Music/SpectroPaint (Android 10+).";
        new AlertDialog.Builder(this).setTitle("How it works").setMessage(t).setPositiveButton("OK", null).show();
    }
}
