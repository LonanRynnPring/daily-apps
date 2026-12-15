package com.dailyapps.boxpress;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int BG = 0xFFF5EFE4, CARD = 0xFFFFFFFF, INK = 0xFF2B2117,
            SOFT = 0xFF7B6A55, ACCENT = 0xFFB4532A, CHIP = 0xFFEDE3D1;
    private static final int SAVE_PDF = 7;

    private Store store;
    private BoxSpec spec;
    private List<Piece> pieces;
    private int tab;
    private boolean showFlat;

    private FoldView foldView;
    private FlatView flatView;
    private SeekBar foldBar;
    private View foldRow;
    private LinearLayout body, tabs, modeRow;
    private ScrollView scroll;
    private View preview;
    private TextView summary;
    private ValueAnimator animator;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        spec = store.current();
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);
        getWindow().setStatusBarColor(0xFF5A2E1A);
        getWindow().setNavigationBarColor(0xFF5A2E1A);

        LinearLayout root = column();
        root.setBackgroundColor(BG);
        TextView title = text("Box Press", 21, 0xFFFFFFFF);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(16), dp(12), dp(16), dp(12));
        title.setBackgroundColor(0xFF7A3E22);
        root.addView(title, wide());

        LinearLayout previewBox = column();
        modeRow = row();
        modeRow.setPadding(dp(8), dp(6), dp(8), 0);
        previewBox.addView(modeRow, wide());
        FrameLayout stage = new FrameLayout(this);
        foldView = new FoldView(this);
        flatView = new FlatView(this);
        stage.addView(foldView);
        stage.addView(flatView);
        previewBox.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));
        foldRow = buildFoldRow();
        previewBox.addView(foldRow, wide());
        preview = previewBox;
        root.addView(preview, new LinearLayout.LayoutParams(-1, 0, 1.05f));

        summary = text("", 13, SOFT);
        summary.setPadding(dp(16), dp(2), dp(16), dp(4));
        root.addView(summary, wide());

        scroll = new ScrollView(this);
        body = column();
        body.setPadding(dp(10), 0, dp(10), dp(16));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        tabs = row();
        tabs.setBackgroundColor(CARD);
        root.addView(tabs, wide());
        setContentView(root);

        refreshShape();
        showTab(0);
    }

    @Override
    protected void onPause() {
        super.onPause();
        store.setCurrent(spec);
    }

    @Override
    protected void onDestroy() {
        if (animator != null) animator.cancel();
        super.onDestroy();
    }

    // ---------- Preview ----------

    private View buildFoldRow() {
        LinearLayout r = row();
        r.setPadding(dp(12), 0, dp(8), 0);
        TextView play = chip("▶ Fold", false);
        play.setOnClickListener(v -> playFold());
        r.addView(play);
        foldBar = new SeekBar(this);
        foldBar.setMax(1000);
        foldBar.setProgress(1000);
        foldBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (user) {
                    if (animator != null) animator.cancel();
                    foldView.setFold(p / 1000f);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        r.addView(foldBar, new LinearLayout.LayoutParams(0, dp(40), 1));
        return r;
    }

    private void playFold() {
        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(3500);
        animator.addUpdateListener(a -> {
            float f = (Float) a.getAnimatedValue();
            foldView.setFold(f);
            foldBar.setProgress(Math.round(f * 1000));
        });
        animator.start();
    }

    private void refreshMode() {
        modeRow.removeAllViews();
        TextView a = chip("Folded 3D", !showFlat);
        TextView b = chip("Template", showFlat);
        a.setOnClickListener(v -> {
            showFlat = false;
            refreshMode();
        });
        b.setOnClickListener(v -> {
            showFlat = true;
            refreshMode();
        });
        modeRow.addView(a);
        modeRow.addView(b);
        TextView hint = text(showFlat ? "Pinch · drag · double tap" : "Drag to turn", 12, SOFT);
        hint.setGravity(Gravity.END);
        modeRow.addView(hint, new LinearLayout.LayoutParams(0, -2, 1));
        foldView.setVisibility(showFlat ? View.GONE : View.VISIBLE);
        flatView.setVisibility(showFlat ? View.VISIBLE : View.GONE);
        foldRow.setVisibility(showFlat ? View.INVISIBLE : View.VISIBLE);
    }

    private void refreshShape() {
        pieces = Builder.build(spec);
        foldView.show(spec, pieces);
        flatView.show(spec, pieces);
        refreshMode();
        int pages = Sheets.plan(pieces, store.paper()).size();
        String fit = Sheets.onePageEach(pieces, store.paper())
                ? "fits " + (pages == 1 ? "one " : pages + " ") + Sheets.PAPER_NAMES[store.paper()]
                + (pages == 1 ? " sheet" : " sheets")
                : "needs " + pages + " " + Sheets.PAPER_NAMES[store.paper()] + " pages, taped";
        summary.setText(BoxSpec.TYPE_NAMES[spec.type] + " · " + pieces.size()
                + (pieces.size() == 1 ? " piece · " : " pieces · ") + fit);
        store.setCurrent(spec);
    }

    // ---------- Tabs ----------

    private void showTab(int which) {
        tab = which;
        tabs.removeAllViews();
        String[] names = {"Design", "Make", "Library"};
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            TextView t = text(names[i], 15, i == tab ? ACCENT : SOFT);
            t.setGravity(Gravity.CENTER);
            t.setTypeface(i == tab ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            t.setPadding(0, dp(14), 0, dp(14));
            t.setOnClickListener(v -> {
                showTab(n);
                scroll.scrollTo(0, 0);
            });
            tabs.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        preview.setVisibility(tab == 2 ? View.GONE : View.VISIBLE);
        summary.setVisibility(tab == 2 ? View.GONE : View.VISIBLE);
        rebuildBody();
    }

    private void rebuildBody() {
        int y = scroll.getScrollY();
        body.removeAllViews();
        if (tab == 0) designTab();
        else if (tab == 1) makeTab();
        else libraryTab();
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private void changed() {
        refreshShape();
        rebuildBody();
    }

    private void designTab() {
        LinearLayout shape = card("Shape");
        shape.addView(chips(BoxSpec.TYPE_NAMES, spec.type, i -> {
            spec.type = i;
            changed();
        }));
        if (spec.type == BoxSpec.TRAY || spec.type == BoxSpec.HEX) {
            toggle(shape, "Separate lid", spec.lid, () -> {
                spec.lid = !spec.lid;
                changed();
            });
        }
        if (spec.type == BoxSpec.TRAY || spec.type == BoxSpec.MATCHBOX) {
            toggle(shape, "Roll-over walls (little or no glue)", spec.doubleWall, () -> {
                spec.doubleWall = !spec.doubleWall;
                changed();
            });
        }

        LinearLayout size = card("What goes inside");
        size.addView(chips(new String[]{"mm", "inches"}, store.inches() ? 1 : 0, i -> {
            store.setInches(i == 1);
            changed();
        }));
        if (spec.type == BoxSpec.HEX) {
            stepper(size, "Width across", spec.length, v -> spec.length = BoxSpec.clamp(v));
        } else {
            stepper(size, "Length", spec.length, v -> spec.length = BoxSpec.clamp(v));
            stepper(size, "Width / depth", spec.width, v -> spec.width = BoxSpec.clamp(v));
        }
        stepper(size, "Height", spec.height, v -> spec.height = BoxSpec.clamp(v));
        size.addView(note("Wiggle room on every side:"));
        final float[] gaps = {0.5f, 1.5f, 4f, 8f};
        int g = 1;
        for (int i = 0; i < gaps.length; i++) if (Math.abs(spec.clearance - gaps[i]) < 0.1f) g = i;
        size.addView(chips(new String[]{"Snug", "Normal", "Loose", "Padded"}, g, i -> {
            spec.clearance = gaps[i];
            changed();
        }));

        LinearLayout look = card("Look");
        look.addView(chips(Art.COLOUR_NAMES, spec.colour, i -> {
            spec.colour = i;
            changed();
        }));
        look.addView(chips(Art.PATTERN_NAMES, spec.pattern, i -> {
            spec.pattern = i;
            changed();
        }));
        EditText label = field(spec.label, "Label (leave empty for none)");
        label.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                spec.label = s.toString().trim();
                refreshShape();
            }
        });
        look.addView(label, wide());
        button(look, "Surprise me", () -> {
            spec.colour = (int) (Math.random() * Art.BASE.length);
            spec.pattern = 1 + (int) (Math.random() * (Art.PATTERN_NAMES.length - 1));
            changed();
        });
    }

    private void makeTab() {
        LinearLayout paper = card("Paper");
        paper.addView(chips(Sheets.PAPER_NAMES, store.paper(), i -> {
            store.setPaper(i);
            changed();
        }));
        toggle(paper, "Print colour and pattern", store.printColour(), () -> {
            store.setPrintColour(!store.printColour());
            rebuildBody();
        });
        button(paper, "Print at true size", this::print);
        button(paper, "Save as PDF", this::savePdf);
        button(paper, "Biggest size that fits one sheet", this::fitToSheet);
        paper.addView(note("Choose 100% or \"actual size\" when printing, then check the 50 mm "
                + "bar at the foot of the page with a ruler."));

        LinearLayout steps = card("How to build it");
        String[] list = instructions();
        for (int i = 0; i < list.length; i++) {
            TextView t = text((i + 1) + ".  " + list[i], 15, INK);
            t.setPadding(0, dp(5), 0, dp(5));
            steps.addView(t);
        }
        steps.addView(note("Card of 200–300 gsm works best. Run a dry ballpoint along each "
                + "dashed line against a ruler before folding."));
    }

    private String[] instructions() {
        String cut = "Cut along the solid lines and score the dashed ones. Folds go away from "
                + "the printed side.";
        switch (spec.type) {
            case BoxSpec.TUCK:
                return new String[]{cut,
                        "Fold the four walls into a tube and glue the narrow side flap inside.",
                        "At the bottom, fold in both small dust flaps, then close the end and "
                                + "slide its tongue inside.",
                        "Fill the box and close the top the same way."};
            case BoxSpec.TRAY:
                return new String[]{cut,
                        "Stand up the two end walls and turn their corner tabs inwards.",
                        spec.doubleWall
                                ? "Raise each side wall, roll it over the tabs and press the inner "
                                + "flap down to the floor."
                                : "Raise the side walls and glue the tabs to the inside of them.",
                        spec.lid ? "Repeat for the lid, which is slightly larger, and fit it on."
                                : "Press every crease firmly."};
            case BoxSpec.MATCHBOX:
                return new String[]{cut,
                        "Sleeve: fold into a rectangular tube and glue the narrow flap inside.",
                        "Drawer: stand up the end walls, turn in the corner tabs.",
                        spec.doubleWall ? "Roll the long walls over the tabs to lock them."
                                : "Glue the tabs to the inside of the long walls.",
                        "Slide the drawer into the sleeve."};
            case BoxSpec.HEX:
                return new String[]{cut,
                        "Fold all six walls up.",
                        "Working round, glue each tab inside the neighbouring wall.",
                        spec.lid ? "Make the lid the same way and fit it on."
                                : "Let the glue set with the contents out."};
            default:
                return new String[]{cut,
                        "Fold the four triangles up towards one point.",
                        "Glue the tabs inside the two plain triangles, leaving one side open.",
                        "Fill it, then close the last side with a dab of glue or a sticker."};
        }
    }

    private void libraryTab() {
        LinearLayout top = card("Saved designs");
        button(top, "Save the current design", this::askName);
        List<BoxSpec> saved = store.library();
        if (saved.isEmpty()) {
            top.addView(note("Nothing saved yet. Keep the sizes that work so you can print them "
                    + "again."));
            return;
        }
        for (int i = saved.size() - 1; i >= 0; i--) {
            final int index = i;
            final BoxSpec s = saved.get(i);
            LinearLayout r = row();
            r.setPadding(dp(8), dp(8), dp(8), dp(8));
            r.setBackground(round(CARD, 12));
            FoldView thumb = new FoldView(this);
            thumb.setThumbnail();
            thumb.show(s, Builder.build(s));
            r.addView(thumb, new LinearLayout.LayoutParams(dp(84), dp(84)));
            LinearLayout info = column();
            info.setPadding(dp(10), 0, 0, 0);
            TextView name = text(s.name, 16, INK);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            info.addView(name);
            String dims = s.type == BoxSpec.HEX
                    ? format(s.length) + " across × " + format(s.height)
                    : format(s.length) + " × " + format(s.width) + " × " + format(s.height);
            info.addView(text(BoxSpec.TYPE_NAMES[s.type] + " · " + dims, 13, SOFT));
            info.addView(text("Tap to open · hold to delete", 12, SOFT));
            r.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
            r.setOnClickListener(v -> {
                spec = s.copy();
                refreshShape();
                showTab(0);
                scroll.scrollTo(0, 0);
            });
            r.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setTitle("Delete " + s.name + "?")
                        .setPositiveButton("Delete", (d, w) -> {
                            List<BoxSpec> now = store.library();
                            if (index < now.size()) now.remove(index);
                            store.setLibrary(now);
                            rebuildBody();
                        })
                        .setNegativeButton("Keep", null)
                        .show();
                return true;
            });
            LinearLayout.LayoutParams lp = wide();
            lp.topMargin = dp(8);
            body.addView(r, lp);
        }
    }

    private void askName() {
        final EditText input = field("", "Name, e.g. Gran's earrings");
        new AlertDialog.Builder(this)
                .setTitle("Save design")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    BoxSpec s = spec.copy();
                    s.name = input.getText().toString().trim();
                    List<BoxSpec> list = store.library();
                    if (s.name.length() == 0) {
                        s.name = BoxSpec.TYPE_NAMES[s.type] + " " + (list.size() + 1);
                    }
                    list.add(s);
                    store.setLibrary(list);
                    rebuildBody();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Scales the contents up or down until every piece just fits one page. */
    private void fitToSheet() {
        float lo = 0.02f, hi = 30f;
        BoxSpec best = null;
        for (int i = 0; i < 40; i++) {
            float mid = (lo + hi) / 2;
            BoxSpec t = spec.copy();
            t.length = BoxSpec.clamp((float) Math.floor(spec.length * mid * 2) / 2f);
            t.width = BoxSpec.clamp((float) Math.floor(spec.width * mid * 2) / 2f);
            t.height = BoxSpec.clamp((float) Math.floor(spec.height * mid * 2) / 2f);
            if (Sheets.onePageEach(Builder.build(t), store.paper())) {
                best = t;
                lo = mid;
            } else {
                hi = mid;
            }
        }
        if (best == null) {
            Toast.makeText(this, "This shape cannot fit one sheet", Toast.LENGTH_LONG).show();
            return;
        }
        spec = best;
        changed();
        String dims = spec.type == BoxSpec.HEX
                ? format(spec.length) + " across × " + format(spec.height)
                : format(spec.length) + " × " + format(spec.width) + " × " + format(spec.height);
        Toast.makeText(this, "Now holds " + dims, Toast.LENGTH_LONG).show();
    }

    // ---------- Output ----------

    private String fileName() {
        return "box-" + BoxSpec.TYPE_NAMES[spec.type].toLowerCase(Locale.ROOT).replace(' ', '-')
                + ".pdf";
    }

    private void print() {
        PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
        if (pm == null) {
            Toast.makeText(this, "Printing is not available; save a PDF instead",
                    Toast.LENGTH_LONG).show();
            return;
        }
        final BoxSpec s = spec.copy();
        final List<Piece> list = Builder.build(s);
        final int paper = store.paper();
        final boolean colour = store.printColour();
        final int pages = Sheets.plan(list, paper).size();
        PrintDocumentAdapter adapter = new PrintDocumentAdapter() {
            @Override
            public void onLayout(PrintAttributes old, PrintAttributes now,
                                 CancellationSignal cancel, LayoutResultCallback cb, Bundle extras) {
                if (cancel.isCanceled()) {
                    cb.onLayoutCancelled();
                    return;
                }
                PrintDocumentInfo info = new PrintDocumentInfo.Builder(fileName())
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(pages)
                        .build();
                cb.onLayoutFinished(info, !now.equals(old));
            }

            @Override
            public void onWrite(PageRange[] ranges, ParcelFileDescriptor dest,
                                CancellationSignal cancel, WriteResultCallback cb) {
                try (OutputStream out = new FileOutputStream(dest.getFileDescriptor())) {
                    Sheets.writePdf(out, s, list, paper, colour);
                    cb.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
                } catch (IOException e) {
                    cb.onWriteFailed(e.getMessage());
                }
            }
        };
        PrintAttributes.MediaSize media = paper == 1 ? PrintAttributes.MediaSize.NA_LETTER
                : paper == 2 ? PrintAttributes.MediaSize.ISO_A3 : PrintAttributes.MediaSize.ISO_A4;
        pm.print("Box Press", adapter,
                new PrintAttributes.Builder().setMediaSize(media).build());
    }

    private void savePdf() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/pdf");
        i.putExtra(Intent.EXTRA_TITLE, fileName());
        try {
            startActivityForResult(i, SAVE_PDF);
        } catch (RuntimeException e) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != SAVE_PDF || result != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new IOException("no stream");
            Sheets.writePdf(out, spec, Builder.build(spec), store.paper(), store.printColour());
            Toast.makeText(this, "PDF saved", Toast.LENGTH_SHORT).show();
        } catch (IOException | RuntimeException e) {
            Toast.makeText(this, "Could not save the PDF", Toast.LENGTH_LONG).show();
        }
    }

    // ---------- Widgets ----------

    private interface Pick {
        void pick(int i);
    }

    private interface Set {
        void set(float mm);
    }

    private String format(float mm) {
        if (store.inches()) return String.format(Locale.US, "%.2f in", mm / 25.4f);
        return (mm == Math.round(mm) ? String.valueOf(Math.round(mm))
                : String.format(Locale.US, "%.1f", mm)) + " mm";
    }

    private void stepper(LinearLayout parent, String name, float value, Set setter) {
        LinearLayout r = row();
        r.addView(text(name, 15, INK), new LinearLayout.LayoutParams(0, -2, 1));
        float step = store.inches() ? 25.4f / 8 : 1;
        TextView minus = chip("  −  ", false);
        TextView shown = chip(format(value), false);
        shown.setMinWidth(dp(92));
        shown.setGravity(Gravity.CENTER);
        TextView plus = chip("  +  ", false);
        minus.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            setter.set(value - step);
            changed();
        });
        plus.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            setter.set(value + step);
            changed();
        });
        shown.setOnClickListener(v -> {
            EditText input = field("", store.inches() ? "inches" : "millimetres");
            input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            new AlertDialog.Builder(this)
                    .setTitle(name)
                    .setView(input)
                    .setPositiveButton("OK", (d, w) -> {
                        try {
                            float typed = Float.parseFloat(
                                    input.getText().toString().trim().replace(',', '.'));
                            setter.set(store.inches() ? typed * 25.4f : typed);
                            changed();
                        } catch (NumberFormatException ignored) {
                            // Keep the old value.
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        r.addView(minus);
        r.addView(shown);
        r.addView(plus);
        parent.addView(r, wide());
    }

    private View chips(String[] names, int selected, Pick pick) {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout r = row();
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            TextView c = chip(names[i], i == selected);
            c.setOnClickListener(v -> pick.pick(n));
            r.addView(c);
            if (i == selected && i > 2) {
                c.post(() -> hs.scrollTo(Math.max(0, c.getLeft() - dp(100)), 0));
            }
        }
        hs.addView(r);
        return hs;
    }

    private void toggle(LinearLayout parent, String name, boolean on, Runnable action) {
        TextView t = chip((on ? "✓  " : "○  ") + name, on);
        t.setOnClickListener(v -> action.run());
        parent.addView(t, spaced(-2));
    }

    private void button(LinearLayout parent, String name, Runnable action) {
        TextView t = text(name, 15, 0xFFFFFFFF);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(13), dp(12), dp(13));
        t.setBackground(round(ACCENT, 12));
        t.setOnClickListener(v -> action.run());
        parent.addView(t, spaced(-1));
    }

    private LinearLayout card(String heading) {
        LinearLayout c = column();
        c.setPadding(dp(12), dp(10), dp(12), dp(12));
        c.setBackground(round(CARD, 14));
        TextView h = text(heading, 16, ACCENT);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setPadding(0, 0, 0, dp(4));
        c.addView(h);
        LinearLayout.LayoutParams lp = wide();
        lp.topMargin = dp(8);
        body.addView(c, lp);
        return c;
    }

    private TextView chip(String s, boolean on) {
        TextView t = text(s, 14, on ? 0xFFFFFFFF : INK);
        t.setPadding(dp(13), dp(9), dp(13), dp(9));
        t.setBackground(round(on ? ACCENT : CHIP, 20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        t.setLayoutParams(lp);
        return t;
    }

    private EditText field(String value, String hint) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(28)});
        e.setTextColor(INK);
        e.setHintTextColor(SOFT);
        return e;
    }

    private TextView note(String s) {
        TextView t = text(s, 13, SOFT);
        t.setPadding(0, dp(6), 0, dp(2));
        return t;
    }

    private TextView text(String s, int sp, int colour) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(colour);
        return t;
    }

    private GradientDrawable round(int colour, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(colour);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams wide() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, -2);
    }

    private LinearLayout.LayoutParams spaced(int width) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, -2);
        lp.topMargin = dp(8);
        return lp;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
