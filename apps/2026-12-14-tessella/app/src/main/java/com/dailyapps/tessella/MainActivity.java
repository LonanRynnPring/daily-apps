package com.dailyapps.tessella;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MainActivity extends Activity {
    private static final int GALLERY = 0, EDITOR = 1, WALL = 2;
    private static final int BG = 0xff14141c, CARD = 0xff23232f, TEXT = 0xfff2f2f7, DIM = 0xffa0a0b4,
            ACCENT = 0xfff2b134;
    private static final String CODE_PREFIX = "TESS1:";

    private final List<Design> designs = new ArrayList<>();
    private final List<String> undo = new ArrayList<>();
    private final Random random = new Random();
    private SharedPreferences prefs;
    private int screen = GALLERY;
    private int current = 0;
    private int mode = ShapeView.BEND;
    private int ink = 0;
    private ShapeView shapeView;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("tessella", MODE_PRIVATE);
        load();
        int saved = GALLERY;
        if (state != null) {
            saved = state.getInt("screen", GALLERY);
            current = state.getInt("current", 0);
            mode = state.getInt("mode", ShapeView.BEND);
        }
        if (current < 0 || current >= designs.size()) {
            current = 0;
            saved = GALLERY;
        }
        if (saved == EDITOR) showEditor();
        else if (saved == WALL) showWall();
        else showGallery();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("screen", screen);
        out.putInt("current", current);
        out.putInt("mode", mode);
    }

    @Override
    protected void onPause() {
        super.onPause();
        save();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (screen == WALL) showEditor();
        else if (screen == EDITOR) showGallery();
        else super.onBackPressed();
    }

    private void load() {
        designs.clear();
        String json = prefs.getString("designs", null);
        if (json == null) {
            designs.addAll(Design.starters());
            return;
        }
        try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) designs.add(Design.fromJson(a.getJSONObject(i)));
        } catch (JSONException e) {
            toast("Some saved designs could not be read");
        }
    }

    private void save() {
        JSONArray a = new JSONArray();
        try {
            for (Design d : designs) a.put(d.toJson());
        } catch (JSONException e) {
            return;
        }
        prefs.edit().putString("designs", a.toString()).apply();
    }

    // ---- widgets ----

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private TextView label(String s, float size, int colour) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(colour);
        return t;
    }

    private Button button(String s, boolean on, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(on ? BG : TEXT);
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? ACCENT : CARD);
        g.setCornerRadius(dp(10));
        b.setBackground(g);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(4), 0, dp(4), 0);
        b.setOnClickListener(click);
        return b;
    }

    private LinearLayout row(View... views) {
        LinearLayout r = new LinearLayout(this);
        for (View v : views) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(46), 1);
            p.setMargins(dp(3), dp(3), dp(3), dp(3));
            r.addView(v, p);
        }
        return r;
    }

    private LinearLayout column() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundColor(BG);
        c.setPadding(dp(8), dp(8), dp(8), dp(8));
        c.setFitsSystemWindows(true);
        return c;
    }

    // ---- gallery ----

    private void showGallery() {
        screen = GALLERY;
        shapeView = null;
        LinearLayout root = column();
        TextView title = label("Tessella", 28, TEXT);
        title.setPadding(dp(6), dp(4), 0, 0);
        root.addView(title);
        TextView sub = label("Bend one edge, fill the whole wall. Tap a design to work on it, "
                + "hold for more.", 14, DIM);
        sub.setPadding(dp(6), 0, dp(6), dp(6));
        root.addView(sub);
        root.addView(row(button("+ New tile", true, v -> chooseType()),
                button("Import code", false, v -> importCode()),
                button("Guide", false, v -> guide())));

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < designs.size(); i++) {
            final int index = i;
            Design d = designs.get(i);
            LinearLayout card = new LinearLayout(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable g = new GradientDrawable();
            g.setColor(CARD);
            g.setCornerRadius(dp(12));
            card.setBackground(g);
            card.setPadding(dp(8), dp(8), dp(8), dp(8));
            card.addView(new Thumb(this, d), new LinearLayout.LayoutParams(dp(110), dp(110)));
            LinearLayout words = new LinearLayout(this);
            words.setOrientation(LinearLayout.VERTICAL);
            words.setPadding(dp(14), 0, 0, 0);
            words.addView(label(d.name, 18, TEXT));
            words.addView(label(Design.TYPE_NAMES[d.type], 13, DIM));
            words.addView(label(Renderer.PALETTE_NAMES[d.palette], 13, DIM));
            card.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            card.setOnClickListener(v -> {
                current = index;
                undo.clear();
                mode = ShapeView.BEND;
                showEditor();
            });
            card.setOnLongClickListener(v -> {
                cardMenu(index);
                return true;
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(dp(3), dp(5), dp(3), dp(5));
            list.addView(card, p);
        }
        if (designs.isEmpty()) list.addView(label("No designs yet. Tap + New tile.", 16, DIM));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
    }

    /** Small preview of a pattern. */
    private static class Thumb extends View {
        private final Design design;

        Thumb(Context c, Design d) {
            super(c);
            design = d;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.save();
            canvas.clipRect(0, 0, getWidth(), getHeight());
            float s = getWidth() / 3f;
            Renderer.draw(canvas, design, s, s, s, getWidth(), getHeight(), new Renderer.Options());
            canvas.restore();
        }
    }

    private void chooseType() {
        String[] items = new String[Design.TYPE_NAMES.length];
        for (int i = 0; i < items.length; i++) items[i] = Design.TYPE_NAMES[i] + "\n" + Design.TYPE_HELP[i];
        new AlertDialog.Builder(this)
                .setTitle("How should the tiles fit?")
                .setItems(items, (dialog, which) -> {
                    Design d = new Design(which);
                    d.name = "My tile " + (designs.size() + 1);
                    d.palette = random.nextInt(Renderer.PALETTES.length);
                    addAndOpen(d);
                })
                .show();
    }

    private void addAndOpen(Design d) {
        designs.add(0, d);
        current = 0;
        undo.clear();
        mode = ShapeView.BEND;
        save();
        showEditor();
    }

    private void cardMenu(final int index) {
        final Design d = designs.get(index);
        String[] items = {"Rename", "Duplicate", "Share code", "Delete"};
        new AlertDialog.Builder(this)
                .setTitle(d.name)
                .setItems(items, (dialog, which) -> {
                    if (which == 0) {
                        rename(d, this::showGallery);
                    } else if (which == 1) {
                        Design copy = d.copy();
                        copy.name = d.name + " copy";
                        designs.add(index + 1, copy);
                        save();
                        showGallery();
                    } else if (which == 2) {
                        shareCode(d);
                    } else {
                        new AlertDialog.Builder(this)
                                .setMessage("Delete \"" + d.name + "\"?")
                                .setPositiveButton("Delete", (a, b) -> {
                                    designs.remove(d);
                                    save();
                                    showGallery();
                                })
                                .setNegativeButton("Keep", null)
                                .show();
                    }
                })
                .show();
    }

    private void rename(final Design d, final Runnable after) {
        final EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setText(d.name);
        field.setSelectAllOnFocus(true);
        new AlertDialog.Builder(this)
                .setTitle("Name this pattern")
                .setView(field)
                .setPositiveButton("Save", (DialogInterface dialog, int w) -> {
                    String s = field.getText().toString().trim();
                    if (!s.isEmpty()) d.name = s;
                    save();
                    after.run();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void shareCode(Design d) {
        try {
            String code = CODE_PREFIX + Base64.encodeToString(
                    d.toJson().toString().getBytes("UTF-8"), Base64.NO_WRAP);
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Tessella code", code));
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, code);
            startActivity(Intent.createChooser(send, "Share tile code (also copied)"));
        } catch (Exception e) {
            toast("Could not share the code");
        }
    }

    private void importCode() {
        final EditText field = new EditText(this);
        field.setHint("Paste a code starting " + CODE_PREFIX);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.setMaxLines(5);
        new AlertDialog.Builder(this)
                .setTitle("Import a tile")
                .setView(field)
                .setPositiveButton("Import", (dialog, w) -> {
                    try {
                        String s = field.getText().toString();
                        int at = s.indexOf(CODE_PREFIX);
                        if (at < 0) throw new IllegalArgumentException();
                        String body = s.substring(at + CODE_PREFIX.length()).trim().split("\\s+")[0];
                        String json = new String(Base64.decode(body, Base64.DEFAULT), "UTF-8");
                        addAndOpen(Design.fromJson(new JSONObject(json)));
                    } catch (Exception e) {
                        toast("That is not a valid tile code");
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void guide() {
        StringBuilder s = new StringBuilder();
        s.append("A tessellation is one shape repeated with no gaps and no overlaps. The trick (used by "
                + "M.C. Escher) is that whatever you cut from one edge gets added to its partner.\n\n"
                + "In the editor, partner edges share a colour: solid is the one you shape, dashed "
                + "copies it.\n\n"
                + "Bend: drag a dot, or press on a solid edge to add one.\n"
                + "Redraw: draw a whole edge with your finger, corner to corner.\n"
                + "Delete: tap dots to remove them.\n"
                + "Doodle and Eye: decorate the tile. Seeing a creature? Give it a face.\n\n"
                + "On the wall, Morph changes plain shapes into yours from left to right and "
                + "Breathe animates the change.\n\nTiling types\n");
        for (int i = 0; i < Design.TYPE_NAMES.length; i++) {
            s.append("\n").append(Design.TYPE_NAMES[i]).append(": ").append(Design.TYPE_HELP[i]);
        }
        new AlertDialog.Builder(this).setTitle("Guide").setMessage(s).setPositiveButton("Got it", null).show();
    }

    // ---- editor ----

    private void showEditor() {
        screen = EDITOR;
        final Design d = designs.get(current);
        LinearLayout root = column();
        root.addView(row(button("‹ Back", false, v -> showGallery()),
                button(d.name, false, v -> rename(d, this::showEditor)),
                button("See wall ›", true, v -> showWall())));
        TextView help = label(hint(), 13, DIM);
        help.setGravity(Gravity.CENTER);
        help.setMinLines(2);
        root.addView(help);

        shapeView = new ShapeView(this, d, new ShapeView.Listener() {
            @Override
            public void beforeChange() {
                pushUndo();
            }

            @Override
            public void changed() {
                save();
            }

            @Override
            public void message(String text) {
                toast(text);
            }
        });
        shapeView.setMode(mode);
        shapeView.inkColour = ink;
        root.addView(shapeView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        root.addView(row(modeButton("Bend", ShapeView.BEND), modeButton("Redraw", ShapeView.REDRAW),
                modeButton("Delete", ShapeView.DELETE), modeButton("Doodle", ShapeView.DOODLE),
                modeButton("Eye", ShapeView.DOT)));
        String[] inks = {"Ink: black", "Ink: white", "Ink: red"};
        root.addView(row(
                button("Undo", false, v -> undo()),
                button("Surprise", false, v -> {
                    pushUndo();
                    designs.get(current).randomise(random);
                    save();
                    showEditor();
                }),
                button(inks[ink], false, v -> {
                    ink = (ink + 1) % 3;
                    showEditor();
                })));
        root.addView(row(
                button(d.smooth ? "Curvy" : "Angular", false, v -> {
                    pushUndo();
                    designs.get(current).smooth = !designs.get(current).smooth;
                    save();
                    showEditor();
                }),
                button("Colours", false, v -> choosePalette(this::showEditor)),
                button("Clear art", false, v -> {
                    if (designs.get(current).strokes.isEmpty()) return;
                    pushUndo();
                    designs.get(current).strokes.clear();
                    save();
                    showEditor();
                })));
        setContentView(root);
    }

    private String hint() {
        switch (mode) {
            case ShapeView.REDRAW:
                return "Draw along a solid edge, from one corner to the next";
            case ShapeView.DELETE:
                return "Tap a dot to remove it";
            case ShapeView.DOODLE:
                return "Draw on the tile: every copy gets the same marks";
            case ShapeView.DOT:
                return "Tap to place an eye";
            default:
                return "Drag a dot, or press a solid edge to add one.\nDashed edges follow.";
        }
    }

    private Button modeButton(String name, final int m) {
        return button(name, mode == m, v -> {
            mode = m;
            showEditor();
        });
    }

    private void pushUndo() {
        try {
            undo.add(designs.get(current).toJson().toString());
            if (undo.size() > 60) undo.remove(0);
        } catch (JSONException ignored) {
            // Undo is a convenience; skip this step if it cannot be recorded.
        }
    }

    private void undo() {
        if (undo.isEmpty()) {
            toast("Nothing to undo");
            return;
        }
        try {
            Design d = Design.fromJson(new JSONObject(undo.remove(undo.size() - 1)));
            d.name = designs.get(current).name;
            designs.set(current, d);
            save();
            showEditor();
        } catch (JSONException e) {
            toast("Could not undo");
        }
    }

    private void choosePalette(final Runnable after) {
        new AlertDialog.Builder(this)
                .setTitle("Colours")
                .setSingleChoiceItems(Renderer.PALETTE_NAMES, designs.get(current).palette, (dialog, which) -> {
                    designs.get(current).palette = which;
                    save();
                    dialog.dismiss();
                    after.run();
                })
                .show();
    }

    // ---- wall ----

    private void showWall() {
        screen = WALL;
        shapeView = null;
        final Design d = designs.get(current);
        LinearLayout root = column();
        final WallView wall = new WallView(this, d);
        wall.options.outline = prefs.getBoolean("outline", true);
        wall.options.metamorphosis = prefs.getBoolean("morph", false);

        root.addView(row(button("‹ Edit", false, v -> showEditor()),
                button("Colours", false, v -> choosePalette(this::showWall)),
                button("Save picture", true, v -> export(wall))));
        root.addView(wall, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        final Button lines = button("Lines", wall.options.outline, null);
        final Button morph = button("Morph", wall.options.metamorphosis, null);
        final Button breathe = button("Breathe", false, null);
        lines.setOnClickListener(v -> {
            wall.options.outline = !wall.options.outline;
            prefs.edit().putBoolean("outline", wall.options.outline).apply();
            tint(lines, wall.options.outline);
            wall.invalidate();
        });
        morph.setOnClickListener(v -> {
            wall.options.metamorphosis = !wall.options.metamorphosis;
            prefs.edit().putBoolean("morph", wall.options.metamorphosis).apply();
            tint(morph, wall.options.metamorphosis);
            wall.invalidate();
        });
        breathe.setOnClickListener(v -> {
            wall.setBreathing(!wall.isBreathing());
            tint(breathe, wall.isBreathing());
        });
        root.addView(row(lines, morph, breathe));
        setContentView(root);
    }

    private void tint(Button b, boolean on) {
        b.setTextColor(on ? BG : TEXT);
        ((GradientDrawable) b.getBackground()).setColor(on ? ACCENT : CARD);
    }

    private void export(final WallView wall) {
        if (Build.VERSION.SDK_INT < 29) {
            toast("Saving pictures needs Android 10 or newer");
            return;
        }
        String[] shapes = {"Square (2048 x 2048)", "Phone wallpaper (1440 x 3120)", "Banner (3000 x 1000)"};
        final int[][] sizes = {{2048, 2048}, {1440, 3120}, {3000, 1000}};
        new AlertDialog.Builder(this)
                .setTitle("Picture size")
                .setItems(shapes, (dialog, which) -> saveImage(wall, sizes[which][0], sizes[which][1]))
                .show();
    }

    private void saveImage(WallView wall, int w, int h) {
        Design d = designs.get(current);
        ContentResolver resolver = getContentResolver();
        Uri uri = null;
        try {
            Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(Renderer.PALETTES[d.palette][3]);
            Renderer.Options o = new Renderer.Options();
            o.outline = wall.options.outline;
            o.metamorphosis = wall.options.metamorphosis;
            Renderer.draw(canvas, d, w / 2f + wall.panXFraction() * w, h / 2f + wall.panYFraction() * w,
                    wall.tileFraction() * w, w, h, o);
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, "tessella-" + System.currentTimeMillis() + ".png");
            values.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Tessella");
            uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IllegalStateException();
            try (OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null || !bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw new IllegalStateException();
                }
            }
            bitmap.recycle();
            final Uri saved = uri;
            new AlertDialog.Builder(this)
                    .setMessage("Saved to Pictures/Tessella")
                    .setPositiveButton("Share", (dialog, which) -> {
                        Intent send = new Intent(Intent.ACTION_SEND);
                        send.setType("image/png");
                        send.putExtra(Intent.EXTRA_STREAM, saved);
                        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(send, "Share pattern"));
                    })
                    .setNegativeButton("Done", null)
                    .show();
        } catch (Exception | OutOfMemoryError e) {
            if (uri != null) resolver.delete(uri, null, null);
            toast("Could not save the picture");
        }
    }
}
