package com.dailyapps.paintmixer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    static final int BG = 0xFF1E1B18;
    static final int CARD = 0xFF2A2622;
    static final int CARD2 = 0xFF3A342E;
    static final int ACCENT = 0xFFE8A33D;
    static final int TEXT = 0xFFF2EBE3;
    static final int SUB = 0xFFB3A99D;
    static final int REQ_PHOTO = 41;

    private Store store;
    private List<Pigment> palette;
    private List<Pigment> mix;
    private List<Store.Saved> saved;
    private int target;
    private boolean compare;
    private int maxPaints, maxParts;

    private FrameLayout content;
    private final View[] pages = new View[4];
    private final Button[] tabs = new Button[4];
    private int currentTab = 0;

    // Mix page
    private MixView mixView;
    private TextView mixInfo, mixHint;
    private LinearLayout mixList;
    private StripView tintStrip, shadeStrip;
    private int[] tintParts = new int[0], shadeParts = new int[0];
    private Button compareBtn;

    // Match page
    private View targetSwatch;
    private TextView targetInfo;
    private EditText hexEdit;
    private SeekBar hueBar, satBar, valBar;
    private boolean syncing;
    private PhotoPickView photoView;
    private StripView harmonyStrip;
    private LinearLayout results;
    private ProgressBar progress;
    private TextView searchStatus;
    private Button findBtn;
    private final Button[] paintsBtns = new Button[3];
    private final Button[] partsBtns = new Button[3];
    private static final int[] PARTS_OPTIONS = {4, 7, 10};
    private AtomicBoolean cancel = new AtomicBoolean(false);

    // Palette & saved pages
    private LinearLayout paletteList, savedList;
    private TextView paletteCount;

    private float dens;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dens = getResources().getDisplayMetrics().density;
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        store = new Store(this);
        palette = store.loadPalette();
        mix = store.loadMix();
        saved = store.loadSaved();
        target = store.loadTarget();
        if (target == 0) target = 0xFF6F8F6A;
        compare = store.getInt("compare", 0) == 1;
        maxPaints = store.getInt("maxPaints", 3);
        maxParts = store.getInt("maxParts", 7);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(16), dp(6));
        View blob = new View(this);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFE3302B, 0xFFFDB813, 0xFF2A3A9E});
        g.setShape(GradientDrawable.OVAL);
        blob.setBackground(g);
        header.addView(blob, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView title = label("  Paint Mixer", 22, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title);
        root.addView(header);

        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setPadding(dp(10), dp(4), dp(10), dp(6));
        String[] names = {"Mix", "Match", "Palette", "Saved"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            Button t = new Button(this);
            t.setText(names[i]);
            t.setAllCaps(false);
            t.setTextSize(15);
            t.setOnClickListener(v -> showTab(idx));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
            lp.setMargins(dp(3), 0, dp(3), 0);
            tabRow.addView(t, lp);
            tabs[i] = t;
        }
        root.addView(tabRow);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        pages[0] = buildMixPage();
        pages[1] = buildMatchPage();
        pages[2] = buildPalettePage();
        pages[3] = buildSavedPage();
        for (View p : pages) content.addView(p);
        setContentView(root);

        refreshMix();
        refreshTarget(true);
        refreshPalette();
        refreshSaved();
        showTab(store.getInt("tab", 0));
    }

    @Override
    protected void onPause() {
        super.onPause();
        store.saveMix(mix);
        store.saveTarget(target);
        store.putInt("tab", currentTab);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cancel.set(true);
    }

    // ---------- helpers ----------

    int dp(float v) {
        return (int) (v * dens + 0.5f);
    }

    TextView label(String s, float size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    Button button(String text, boolean primary, View.OnClickListener l) {
        Button bt = new Button(this);
        bt.setText(text);
        bt.setAllCaps(false);
        bt.setTextSize(14);
        bt.setTextColor(primary ? 0xFF1E1B18 : TEXT);
        bt.setBackground(rounded(primary ? ACCENT : CARD2, 12));
        bt.setPadding(dp(12), 0, dp(12), 0);
        bt.setMinHeight(dp(44));
        bt.setMinimumHeight(dp(44));
        bt.setOnClickListener(l);
        return bt;
    }

    LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(CARD, 16));
        c.setPadding(dp(14), dp(12), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        c.setLayoutParams(lp);
        return c;
    }

    TextView sectionTitle(String s) {
        TextView t = label(s, 15, ACCENT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, 0, 0, dp(8));
        return t;
    }

    LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    LinearLayout.LayoutParams weightLp(float w, int marginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), w);
        lp.setMargins(dp(marginDp), dp(4), dp(marginDp), dp(4));
        return lp;
    }

    View swatch(int color, int sizeDp, boolean circle) {
        View v = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        if (circle) g.setShape(GradientDrawable.OVAL);
        else g.setCornerRadius(dp(8));
        g.setStroke(dp(1), 0x40FFFFFF);
        v.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp));
        lp.setMargins(0, 0, dp(12), 0);
        v.setLayoutParams(lp);
        return v;
    }

    ScrollView page(LinearLayout inner) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(14), dp(4), dp(14), dp(24));
        sv.addView(inner);
        return sv;
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    void showTab(int i) {
        if (i < 0 || i > 3) i = 0;
        currentTab = i;
        for (int k = 0; k < 4; k++) {
            pages[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
            tabs[k].setBackground(rounded(k == i ? ACCENT : CARD, 12));
            tabs[k].setTextColor(k == i ? 0xFF1E1B18 : SUB);
        }
        if (i == 0) refreshMix();
        if (i == 3) refreshSaved();
    }

    void share(String subject, String text) {
        Intent it = new Intent(Intent.ACTION_SEND);
        it.setType("text/plain");
        it.putExtra(Intent.EXTRA_SUBJECT, subject);
        it.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(it, "Share"));
    }

    static int mixColor(List<Pigment> m) {
        int[] c = new int[m.size()];
        double[] w = new double[m.size()];
        for (int i = 0; i < m.size(); i++) {
            c[i] = m.get(i).color;
            w[i] = m.get(i).parts * Math.max(0.05, m.get(i).strength);
        }
        return ColorMath.mix(c, w);
    }

    static String recipeText(List<Pigment> m) {
        int total = 0;
        for (Pigment p : m) total += p.parts;
        StringBuilder sb = new StringBuilder();
        for (Pigment p : m) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(p.parts).append(p.parts == 1 ? " part " : " parts ").append(p.name);
            if (total > 0) sb.append(" (").append(Math.round(100.0 * p.parts / total)).append("%)");
        }
        return sb.toString();
    }

    static String recipeShort(List<Pigment> m) {
        StringBuilder sb = new StringBuilder();
        for (Pigment p : m) {
            if (sb.length() > 0) sb.append(" + ");
            sb.append(p.parts).append(" ").append(p.name);
        }
        return sb.toString();
    }

    private static int gcd(int a, int b) {
        while (b != 0) {
            int t = a % b;
            a = b;
            b = t;
        }
        return a;
    }

    Pigment findByWord(String word, int fallback, String fallbackName, double st) {
        for (Pigment p : palette) if (p.owned && p.name.toLowerCase().contains(word)) return p;
        for (Pigment p : palette) if (p.name.toLowerCase().contains(word)) return p;
        return new Pigment(fallbackName, fallback, st, true, false);
    }

    // ---------- Mix page ----------

    View buildMixPage() {
        LinearLayout in = new LinearLayout(this);
        ScrollView sv = page(in);

        mixView = new MixView(this);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.setMargins(0, dp(4), 0, dp(8));
        in.addView(mixView, mlp);

        mixInfo = label("", 14, TEXT);
        in.addView(mixInfo);
        mixHint = label("", 13, SUB);
        mixHint.setPadding(0, dp(4), 0, dp(10));
        in.addView(mixHint);

        LinearLayout ingCard = card();
        ingCard.addView(sectionTitle("Ingredients"));
        mixList = new LinearLayout(this);
        mixList.setOrientation(LinearLayout.VERTICAL);
        ingCard.addView(mixList);
        LinearLayout r1 = row();
        r1.addView(button("+ Add paint", true, v -> pickPigment("Add a paint", p -> {
            addToMix(p, 1);
        })), weightLp(1.4f, 3));
        r1.addView(button("Simplify", false, v -> simplify()), weightLp(1f, 3));
        r1.addView(button("Clear", false, v -> {
            if (mix.isEmpty()) return;
            new AlertDialog.Builder(this).setTitle("Clear the mix?")
                    .setPositiveButton("Clear", (d, w) -> {
                        mix.clear();
                        refreshMix();
                    }).setNegativeButton("Cancel", null).show();
        }), weightLp(1f, 3));
        ingCard.addView(r1);
        LinearLayout r2 = row();
        compareBtn = button("", false, v -> {
            compare = !compare;
            store.putInt("compare", compare ? 1 : 0);
            refreshMix();
        });
        r2.addView(compareBtn, weightLp(1.4f, 3));
        r2.addView(button("Save", false, v -> saveCurrentMix()), weightLp(1f, 3));
        r2.addView(button("Share", false, v -> {
            if (mix.isEmpty()) {
                toast("Nothing to share yet");
                return;
            }
            share("Paint mix", "Paint mix " + ColorMath.hex(mixColor(mix)) + "\n" + recipeText(mix));
        }), weightLp(1f, 3));
        ingCard.addView(r2);
        in.addView(ingCard);

        LinearLayout tc = card();
        tc.addView(sectionTitle("Tints & shades"));
        TextView tip = label("Tap a swatch to add that much white or black to your mix.", 12, SUB);
        tip.setPadding(0, 0, 0, dp(8));
        tc.addView(tip);
        tc.addView(label("With white", 12, SUB));
        tintStrip = new StripView(this, 52);
        tc.addView(tintStrip);
        TextView sh = label("With black", 12, SUB);
        sh.setPadding(0, dp(10), 0, 0);
        tc.addView(sh);
        shadeStrip = new StripView(this, 52);
        tc.addView(shadeStrip);
        tintStrip.setOnPick((i, c) -> {
            if (i < tintParts.length) addToMix(findByWord("white", 0xFFF5F5F2, "Titanium White", 1.0), tintParts[i]);
        });
        shadeStrip.setOnPick((i, c) -> {
            if (i < shadeParts.length) addToMix(findByWord("black", 0xFF231F20, "Ivory Black", 1.1), shadeParts[i]);
        });
        in.addView(tc);

        TextView note = label("Mixing is simulated with a Kubelka-Munk pigment model, so blue + yellow really "
                + "makes green. Real paints vary by brand: tune each paint's colour and tinting strength "
                + "on the Palette tab to match your tubes.", 12, SUB);
        in.addView(note);
        return sv;
    }

    interface PigmentCallback {
        void onPick(Pigment p);
    }

    void pickPigment(String title, PigmentCallback cb) {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(8), dp(16), dp(8));
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        final AlertDialog dlg = new AlertDialog.Builder(this).setTitle(title).setView(sv)
                .setNegativeButton("Cancel", null).create();
        int count = 0;
        for (final Pigment p : palette) {
            if (!p.owned) continue;
            count++;
            LinearLayout r = row();
            r.setPadding(0, dp(8), 0, dp(8));
            r.addView(swatch(p.color, 34, true));
            TextView t = label(p.name, 16, Color.BLACK);
            r.addView(t);
            r.setOnClickListener(v -> {
                dlg.dismiss();
                cb.onPick(p);
            });
            list.addView(r);
        }
        if (count == 0) {
            list.addView(label("No paints are ticked on the Palette tab.", 15, Color.DKGRAY));
        }
        dlg.show();
    }

    void addToMix(Pigment p, int parts) {
        for (Pigment m : mix) {
            if (m.name.equals(p.name)) {
                m.parts += parts;
                refreshMix();
                return;
            }
        }
        mix.add(p.copyAsIngredient(parts));
        refreshMix();
    }

    void simplify() {
        if (mix.isEmpty()) return;
        int g = 0;
        for (Pigment p : mix) g = gcd(g, p.parts);
        if (g > 1) {
            for (Pigment p : mix) p.parts /= g;
            refreshMix();
            toast("Divided all parts by " + g);
        } else {
            toast("Already as simple as it gets");
        }
    }

    void refreshMix() {
        if (mixView == null) return;
        int mc = mixColor(mix);
        mixView.set(mix, mc, compare ? target : 0);
        compareBtn.setText(compare ? "Hide target" : "Compare to target");
        if (mix.isEmpty()) {
            mixInfo.setText("Empty palette knife");
            mixHint.setText("Add two or more paints and adjust their parts to see the result.");
        } else {
            mixInfo.setText(ColorMath.hex(mc) + "  ·  " + ColorMath.describe(mc));
            if (compare) {
                double de = ColorMath.de(mc, target);
                mixHint.setText("ΔE " + String.format("%.1f", de) + " to target: " + ColorMath.deLabel(de)
                        + (de >= 1 ? "\n" + adjustHint(mc, target) : ""));
            } else {
                int total = 0;
                for (Pigment p : mix) total += p.parts;
                mixHint.setText(total + (total == 1 ? " part" : " parts") + " in total. Tip: turn on Compare "
                        + "to get hints towards a target colour.");
            }
        }
        // ingredient rows
        mixList.removeAllViews();
        int total = 0;
        for (Pigment p : mix) total += p.parts;
        for (int i = 0; i < mix.size(); i++) {
            final Pigment p = mix.get(i);
            LinearLayout r = row();
            r.setPadding(0, dp(4), 0, dp(4));
            r.addView(swatch(p.color, 30, true));
            LinearLayout nm = new LinearLayout(this);
            nm.setOrientation(LinearLayout.VERTICAL);
            TextView n = label(p.name, 15, TEXT);
            n.setSingleLine(true);
            nm.addView(n);
            nm.addView(label(Math.round(100.0 * p.parts / Math.max(1, total)) + "% by volume", 12, SUB));
            r.addView(nm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button minus = smallBtn("−", v -> {
                if (p.parts > 1) p.parts--;
                else mix.remove(p);
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                refreshMix();
            });
            r.addView(minus);
            TextView cnt = label(String.valueOf(p.parts), 17, TEXT);
            cnt.setGravity(Gravity.CENTER);
            cnt.setTypeface(Typeface.DEFAULT_BOLD);
            r.addView(cnt, new LinearLayout.LayoutParams(dp(36), ViewGroup.LayoutParams.WRAP_CONTENT));
            Button plus = smallBtn("+", v -> {
                p.parts++;
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                refreshMix();
            });
            r.addView(plus);
            Button del = smallBtn("✕", v -> {
                mix.remove(p);
                refreshMix();
            });
            r.addView(del);
            mixList.addView(r);
        }
        if (mix.isEmpty()) {
            TextView e = label("No paints yet.", 13, SUB);
            e.setPadding(0, 0, 0, dp(6));
            mixList.addView(e);
        }
        // tints and shades
        if (mix.isEmpty()) {
            tintStrip.set(new int[0], null);
            shadeStrip.set(new int[0], null);
            tintParts = new int[0];
            shadeParts = new int[0];
        } else {
            double[] fr = {0.1, 0.25, 0.4, 0.55, 0.7, 0.85};
            Pigment white = findByWord("white", 0xFFF5F5F2, "Titanium White", 1.0);
            Pigment black = findByWord("black", 0xFF231F20, "Ivory Black", 1.1);
            tintParts = new int[fr.length];
            shadeParts = new int[fr.length];
            int[] tc = new int[fr.length], sc = new int[fr.length];
            String[] tl = new String[fr.length], sl = new String[fr.length];
            for (int i = 0; i < fr.length; i++) {
                int add = (int) Math.max(1, Math.round(total * fr[i] / (1 - fr[i])));
                tintParts[i] = add;
                shadeParts[i] = Math.max(1, (int) Math.round(add / 4.0)); // black is strong: use less
                tc[i] = withExtra(white, add);
                sc[i] = withExtra(black, shadeParts[i]);
                tl[i] = "+" + add;
                sl[i] = "+" + shadeParts[i];
            }
            tintStrip.set(tc, tl);
            shadeStrip.set(sc, sl);
        }
    }

    int withExtra(Pigment extra, int parts) {
        List<Pigment> copy = new ArrayList<>();
        boolean found = false;
        for (Pigment p : mix) {
            Pigment c = p.copyAsIngredient(p.parts);
            if (p.name.equals(extra.name)) {
                c.parts += parts;
                found = true;
            }
            copy.add(c);
        }
        if (!found) copy.add(extra.copyAsIngredient(parts));
        return mixColor(copy);
    }

    Button smallBtn(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(16);
        b.setTextColor(TEXT);
        b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0);
        b.setBackground(rounded(CARD2, 10));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(42), dp(42));
        lp.setMargins(dp(3), 0, dp(3), 0);
        b.setLayoutParams(lp);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        return b;
    }

    static String hueName(double h) {
        if (h < 20 || h >= 345) return "magenta-red";
        if (h < 50) return "red";
        if (h < 80) return "orange";
        if (h < 110) return "yellow";
        if (h < 170) return "green";
        if (h < 230) return "cyan";
        if (h < 290) return "blue";
        return "purple";
    }

    static String adjustHint(int mc, int tc) {
        double[] m = ColorMath.lab(mc), t = ColorMath.lab(tc);
        double cm = Math.sqrt(m[1] * m[1] + m[2] * m[2]);
        double ct = Math.sqrt(t[1] * t[1] + t[2] * t[2]);
        List<String> tips = new ArrayList<>();
        double dl = m[0] - t[0];
        if (dl < -3) tips.add("too dark: add white or a lighter paint");
        else if (dl > 3) tips.add("too light: add a darker paint");
        if (cm > 8 && ct > 8) {
            double hm = Math.toDegrees(Math.atan2(m[2], m[1]));
            double ht = Math.toDegrees(Math.atan2(t[2], t[1]));
            if (hm < 0) hm += 360;
            if (ht < 0) ht += 360;
            double dh = ht - hm;
            if (dh > 180) dh -= 360;
            if (dh < -180) dh += 360;
            if (Math.abs(dh) > 6) {
                tips.add("hue leans " + hueName(hm) + ": nudge it towards " + hueName(ht));
            }
        }
        double dc = cm - ct;
        if (dc > 4) tips.add("too vivid: add a touch of the complement or grey");
        else if (dc < -4) tips.add("too dull: add a purer paint, use less white/black");
        if (tips.isEmpty()) return "Almost there: tiny tweaks only.";
        StringBuilder sb = new StringBuilder("Hint: ");
        for (int i = 0; i < tips.size(); i++) {
            if (i > 0) sb.append("; ");
            sb.append(tips.get(i));
        }
        return sb.toString();
    }

    void saveCurrentMix() {
        if (mix.isEmpty()) {
            toast("Nothing to save yet");
            return;
        }
        final EditText e = new EditText(this);
        e.setHint("Name, e.g. Sky at dusk");
        e.setSingleLine(true);
        e.setText("Mix " + (saved.size() + 1));
        e.selectAll();
        new AlertDialog.Builder(this).setTitle("Save recipe").setView(e)
                .setPositiveButton("Save", (d, w) -> {
                    String name = Pigment.clean(e.getText().toString());
                    if (name.isEmpty()) name = "Mix " + (saved.size() + 1);
                    List<Pigment> copy = new ArrayList<>();
                    for (Pigment p : mix) copy.add(p.copyAsIngredient(p.parts));
                    saved.add(0, new Store.Saved(name, System.currentTimeMillis(), copy, compare ? target : 0));
                    store.saveSaved(saved);
                    refreshSaved();
                    toast("Saved");
                }).setNegativeButton("Cancel", null).show();
    }

    // ---------- Match page ----------

    View buildMatchPage() {
        LinearLayout in = new LinearLayout(this);
        ScrollView sv = page(in);

        LinearLayout tcard = card();
        tcard.addView(sectionTitle("Target colour"));
        LinearLayout tr = row();
        targetSwatch = new View(this);
        tr.addView(targetSwatch, new LinearLayout.LayoutParams(dp(84), dp(84)));
        LinearLayout tinfo = new LinearLayout(this);
        tinfo.setOrientation(LinearLayout.VERTICAL);
        tinfo.setPadding(dp(14), 0, 0, 0);
        hexEdit = new EditText(this);
        hexEdit.setTextColor(TEXT);
        hexEdit.setTextSize(18);
        hexEdit.setSingleLine(true);
        hexEdit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hexEdit.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            public void onTextChanged(CharSequence s, int a, int b, int c) {}

            public void afterTextChanged(Editable s) {
                if (syncing) return;
                int col = ColorMath.parseHex(s.toString());
                if (col != -1 && s.toString().replace("#", "").trim().length() == 6) {
                    target = col;
                    refreshTarget(false);
                }
            }
        });
        tinfo.addView(hexEdit);
        targetInfo = label("", 12, SUB);
        tinfo.addView(targetInfo);
        tr.addView(tinfo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tcard.addView(tr);

        hueBar = slider(tcard, "Hue", 360);
        satBar = slider(tcard, "Saturation", 100);
        valBar = slider(tcard, "Brightness", 100);

        LinearLayout pr = row();
        pr.addView(button("Pick from photo", true, v -> {
            Intent it = new Intent(Intent.ACTION_GET_CONTENT);
            it.setType("image/*");
            it.addCategory(Intent.CATEGORY_OPENABLE);
            try {
                startActivityForResult(Intent.createChooser(it, "Choose a photo"), REQ_PHOTO);
            } catch (Exception ex) {
                toast("No photo picker available");
            }
        }), weightLp(1.2f, 3));
        pr.addView(button("Use my mix", false, v -> {
            if (mix.isEmpty()) {
                toast("The mix is empty");
                return;
            }
            target = mixColor(mix);
            refreshTarget(true);
        }), weightLp(1f, 3));
        tcard.addView(pr);
        in.addView(tcard);

        photoView = new PhotoPickView(this);
        photoView.setVisibility(View.GONE);
        photoView.setOnSample((c, done) -> {
            target = c;
            refreshTarget(true);
        });
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.setMargins(0, 0, 0, dp(12));
        in.addView(photoView, plp);

        LinearLayout hc = card();
        hc.addView(sectionTitle("Colour harmonies"));
        TextView ht = label("Tap one to make it the target and find its recipe.", 12, SUB);
        ht.setPadding(0, 0, 0, dp(8));
        hc.addView(ht);
        harmonyStrip = new StripView(this, 56);
        harmonyStrip.setOnPick((i, c) -> {
            target = c;
            refreshTarget(true);
        });
        hc.addView(harmonyStrip);
        in.addView(hc);

        LinearLayout sc = card();
        sc.addView(sectionTitle("Find a recipe from your paints"));
        LinearLayout o1 = row();
        o1.addView(label("Paints", 13, SUB), new LinearLayout.LayoutParams(dp(74), ViewGroup.LayoutParams.WRAP_CONTENT));
        for (int i = 0; i < 3; i++) {
            final int n = i + 1;
            paintsBtns[i] = button(n == 1 ? "1" : "up to " + n, false, v -> {
                maxPaints = n;
                store.putInt("maxPaints", n);
                refreshOptions();
            });
            o1.addView(paintsBtns[i], weightLp(1f, 3));
        }
        sc.addView(o1);
        LinearLayout o2 = row();
        o2.addView(label("Max parts", 13, SUB), new LinearLayout.LayoutParams(dp(74), ViewGroup.LayoutParams.WRAP_CONTENT));
        for (int i = 0; i < 3; i++) {
            final int n = PARTS_OPTIONS[i];
            partsBtns[i] = button(String.valueOf(n), false, v -> {
                maxParts = n;
                store.putInt("maxParts", n);
                refreshOptions();
            });
            o2.addView(partsBtns[i], weightLp(1f, 3));
        }
        sc.addView(o2);
        findBtn = button("Find recipes", true, v -> startSearch());
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        flp.setMargins(dp(3), dp(8), dp(3), dp(4));
        sc.addView(findBtn, flp);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        progress.setVisibility(View.GONE);
        sc.addView(progress);
        searchStatus = label("Searches every combination of your ticked paints and ratios, scored by CIEDE2000 colour difference.", 12, SUB);
        sc.addView(searchStatus);
        in.addView(sc);

        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        in.addView(results);
        refreshOptions();
        return sv;
    }

    SeekBar slider(LinearLayout parent, String name, int max) {
        LinearLayout r = row();
        r.addView(label(name, 12, SUB), new LinearLayout.LayoutParams(dp(84), ViewGroup.LayoutParams.WRAP_CONTENT));
        SeekBar s = new SeekBar(this);
        s.setMax(max);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (!fromUser || syncing) return;
                float[] hsv = {hueBar.getProgress(), satBar.getProgress() / 100f, valBar.getProgress() / 100f};
                target = Color.HSVToColor(hsv);
                refreshTarget(true, false);
            }

            public void onStartTrackingTouch(SeekBar sb) {}

            public void onStopTrackingTouch(SeekBar sb) {}
        });
        r.addView(s, new LinearLayout.LayoutParams(0, dp(40), 1f));
        parent.addView(r);
        return s;
    }

    void refreshOptions() {
        for (int i = 0; i < 3; i++) {
            boolean on = maxPaints == i + 1;
            paintsBtns[i].setBackground(rounded(on ? ACCENT : CARD2, 12));
            paintsBtns[i].setTextColor(on ? 0xFF1E1B18 : TEXT);
            boolean on2 = maxParts == PARTS_OPTIONS[i];
            partsBtns[i].setBackground(rounded(on2 ? ACCENT : CARD2, 12));
            partsBtns[i].setTextColor(on2 ? 0xFF1E1B18 : TEXT);
        }
    }

    void refreshTarget(boolean updateHex) {
        refreshTarget(updateHex, true);
    }

    void refreshTarget(boolean updateHex, boolean updateSliders) {
        syncing = true;
        GradientDrawable g = rounded(target, 14);
        g.setStroke(dp(1), 0x40FFFFFF);
        targetSwatch.setBackground(g);
        if (updateHex) hexEdit.setText(ColorMath.hex(target));
        if (updateSliders) {
            float[] hsv = new float[3];
            Color.colorToHSV(target, hsv);
            hueBar.setProgress(Math.round(hsv[0]));
            satBar.setProgress(Math.round(hsv[1] * 100));
            valBar.setProgress(Math.round(hsv[2] * 100));
        }
        targetInfo.setText(ColorMath.describe(target));
        int[] h = {
                ColorMath.rotateHue(target, 180),
                ColorMath.rotateHue(target, 150),
                ColorMath.rotateHue(target, 210),
                ColorMath.rotateHue(target, 120),
                ColorMath.rotateHue(target, 240),
                ColorMath.rotateHue(target, -30),
                ColorMath.rotateHue(target, 30),
        };
        harmonyStrip.set(h, new String[]{"comp", "split", "split", "triad", "triad", "−30°", "+30°"});
        syncing = false;
        store.saveTarget(target);
        if (compare && mixView != null) refreshMix();
    }

    void startSearch() {
        final List<Pigment> owned = new ArrayList<>();
        for (Pigment p : palette) if (p.owned) owned.add(p);
        if (owned.isEmpty()) {
            toast("Tick some paints on the Palette tab first");
            return;
        }
        cancel.set(true);
        final AtomicBoolean myCancel = new AtomicBoolean(false);
        cancel = myCancel;
        final int tgt = target, mp = maxPaints, mx = maxParts;
        findBtn.setEnabled(false);
        findBtn.setText("Searching…");
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(0);
        searchStatus.setText("Mixing " + owned.size() + " paints in every combination…");
        final long t0 = System.currentTimeMillis();
        new Thread(() -> {
            final List<Solver.Recipe> res = Solver.solve(owned, tgt, mp, mx,
                    f -> runOnUiThread(() -> progress.setProgress((int) (f * 1000))), myCancel);
            runOnUiThread(() -> {
                if (myCancel.get() || isFinishing()) return;
                findBtn.setEnabled(true);
                findBtn.setText("Find recipes");
                progress.setVisibility(View.GONE);
                long ms = System.currentTimeMillis() - t0;
                searchStatus.setText("Best " + res.size() + " recipes from " + owned.size() + " paints ("
                        + String.format("%.1f", ms / 1000.0) + " s). Simpler recipes win ties.");
                showResults(res, tgt);
                getWindow().getDecorView().performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            });
        }).start();
    }

    void showResults(List<Solver.Recipe> res, int tgt) {
        results.removeAllViews();
        int rank = 0;
        for (final Solver.Recipe r : res) {
            rank++;
            LinearLayout c = card();
            StripView sw = new StripView(this, 60);
            sw.set(new int[]{tgt, r.color}, new String[]{"target", "mix"});
            c.addView(sw);
            TextView q = label("#" + rank + "  ΔE " + String.format("%.1f", r.de) + "  ·  " + ColorMath.deLabel(r.de), 14, ACCENT);
            q.setTypeface(Typeface.DEFAULT_BOLD);
            q.setPadding(0, dp(8), 0, dp(2));
            c.addView(q);
            int total = 0;
            for (int p : r.parts) total += p;
            for (int i = 0; i < r.paints.length; i++) {
                LinearLayout line = row();
                line.setPadding(0, dp(3), 0, dp(3));
                line.addView(swatch(r.paints[i].color, 20, true));
                line.addView(label(r.parts[i] + (r.parts[i] == 1 ? " part  " : " parts  ") + r.paints[i].name
                        + "  (" + Math.round(100.0 * r.parts[i] / total) + "%)", 14, TEXT));
                c.addView(line);
            }
            LinearLayout br = row();
            br.addView(button("Use in mixer", true, v -> {
                mix.clear();
                for (int i = 0; i < r.paints.length; i++) mix.add(r.paints[i].copyAsIngredient(r.parts[i]));
                target = tgt;
                compare = true;
                store.putInt("compare", 1);
                refreshTarget(true);
                showTab(0);
            }), weightLp(1.3f, 3));
            br.addView(button("Save", false, v -> {
                List<Pigment> copy = new ArrayList<>();
                for (int i = 0; i < r.paints.length; i++) copy.add(r.paints[i].copyAsIngredient(r.parts[i]));
                saved.add(0, new Store.Saved("Match " + ColorMath.hex(tgt), System.currentTimeMillis(), copy, tgt));
                store.saveSaved(saved);
                toast("Saved to your recipes");
            }), weightLp(1f, 3));
            c.addView(br);
            results.addView(c);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PHOTO || res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        toast("Loading photo…");
        new Thread(() -> {
            final Bitmap bm = loadBitmap(uri);
            runOnUiThread(() -> {
                if (bm == null) {
                    toast("Could not open that photo");
                    return;
                }
                photoView.setBitmap(bm);
                photoView.setVisibility(View.VISIBLE);
                toast("Touch and drag on the photo to sample a colour");
            });
        }).start();
    }

    Bitmap loadBitmap(Uri uri) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            InputStream is = getContentResolver().openInputStream(uri);
            if (is == null) return null;
            BitmapFactory.decodeStream(is, null, o);
            is.close();
            int sample = 1;
            while (Math.max(o.outWidth, o.outHeight) / sample > 1400) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            o2.inPreferredConfig = Bitmap.Config.ARGB_8888;
            is = getContentResolver().openInputStream(uri);
            if (is == null) return null;
            Bitmap bm = BitmapFactory.decodeStream(is, null, o2);
            is.close();
            if (bm == null) return null;
            int rot = 0;
            try {
                InputStream es = getContentResolver().openInputStream(uri);
                if (es != null) {
                    ExifInterface ex = new ExifInterface(es);
                    int ori = ex.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                    if (ori == ExifInterface.ORIENTATION_ROTATE_90) rot = 90;
                    else if (ori == ExifInterface.ORIENTATION_ROTATE_180) rot = 180;
                    else if (ori == ExifInterface.ORIENTATION_ROTATE_270) rot = 270;
                    es.close();
                }
            } catch (Exception ignored) {
            }
            if (rot != 0) {
                Matrix m = new Matrix();
                m.postRotate(rot);
                bm = Bitmap.createBitmap(bm, 0, 0, bm.getWidth(), bm.getHeight(), m, true);
            }
            return bm;
        } catch (Exception e) {
            return null;
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    // ---------- Palette page ----------

    View buildPalettePage() {
        LinearLayout in = new LinearLayout(this);
        ScrollView sv = page(in);
        LinearLayout top = card();
        top.addView(sectionTitle("Your paints"));
        TextView ex = label("Tick the tubes you own; recipes only use ticked paints. Tap a paint to edit its "
                + "colour and tinting strength (how strongly it colours a mix: phthalos are strong, zinc "
                + "white is weak).", 12, SUB);
        ex.setPadding(0, 0, 0, dp(8));
        top.addView(ex);
        paletteCount = label("", 13, TEXT);
        top.addView(paletteCount);
        LinearLayout r = row();
        r.addView(button("+ New paint", true, v -> editPigment(null)), weightLp(1.2f, 3));
        r.addView(button("Presets", false, v -> choosePreset()), weightLp(1f, 3));
        r.addView(button("All / none", false, v -> {
            boolean any = false;
            for (Pigment p : palette) if (!p.owned) any = true;
            for (Pigment p : palette) p.owned = any;
            store.savePalette(palette);
            refreshPalette();
        }), weightLp(1f, 3));
        top.addView(r);
        in.addView(top);
        paletteList = new LinearLayout(this);
        paletteList.setOrientation(LinearLayout.VERTICAL);
        paletteList.setBackground(rounded(CARD, 16));
        paletteList.setPadding(dp(10), dp(6), dp(10), dp(6));
        in.addView(paletteList);
        return sv;
    }

    void refreshPalette() {
        paletteList.removeAllViews();
        int owned = 0;
        for (final Pigment p : palette) {
            if (p.owned) owned++;
            LinearLayout r = row();
            r.setPadding(0, dp(4), 0, dp(4));
            CheckBox cb = new CheckBox(this);
            cb.setChecked(p.owned);
            cb.setOnCheckedChangeListener((b, on) -> {
                p.owned = on;
                store.savePalette(palette);
                updatePaletteCount();
            });
            r.addView(cb);
            r.addView(swatch(p.color, 34, true));
            LinearLayout t = new LinearLayout(this);
            t.setOrientation(LinearLayout.VERTICAL);
            t.addView(label(p.name + (p.custom ? "  ★" : ""), 15, TEXT));
            t.addView(label(ColorMath.hex(p.color) + "  ·  strength ×" + String.format("%.2f", p.strength), 12, SUB));
            r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            r.setOnClickListener(v -> editPigment(p));
            paletteList.addView(r);
        }
        updatePaletteCount();
    }

    void updatePaletteCount() {
        int owned = 0;
        for (Pigment p : palette) if (p.owned) owned++;
        paletteCount.setText(owned + " of " + palette.size() + " paints ticked");
    }

    void choosePreset() {
        new AlertDialog.Builder(this).setTitle("Load a palette preset")
                .setItems(Pigment.PRESET_NAMES, (d, which) -> {
                    // re-add any deleted master paints
                    List<Pigment> master = Store.masterPalette();
                    for (Pigment m : master) {
                        boolean has = false;
                        for (Pigment p : palette) if (p.name.equals(m.name)) has = true;
                        if (!has) palette.add(m);
                    }
                    String[] names = Pigment.PRESETS[which];
                    for (Pigment p : palette) {
                        if (p.custom) continue;
                        if (names == null) {
                            p.owned = true;
                        } else {
                            boolean in = false;
                            for (String n : names) if (n.equals(p.name)) in = true;
                            p.owned = in;
                        }
                    }
                    store.savePalette(palette);
                    refreshPalette();
                    toast(Pigment.PRESET_NAMES[which] + " loaded (your own paints are unchanged)");
                }).setNegativeButton("Cancel", null).show();
    }

    void editPigment(final Pigment existing) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(8));
        final int[] col = {existing == null ? 0xFF7A5C3A : existing.color};
        final double[] st = {existing == null ? 1.0 : existing.strength};
        final View prev = new View(this);
        prev.setBackground(rounded(col[0], 12));
        box.addView(prev, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
        final EditText name = new EditText(this);
        name.setHint("Paint name");
        name.setSingleLine(true);
        if (existing != null) name.setText(existing.name);
        box.addView(name);
        final EditText hex = new EditText(this);
        hex.setHint("#RRGGBB");
        hex.setSingleLine(true);
        hex.setText(ColorMath.hex(col[0]));
        box.addView(hex);
        final boolean[] sync = {false};
        final SeekBar[] bars = new SeekBar[3];
        String[] labels = {"Hue", "Saturation", "Brightness"};
        int[] maxes = {360, 100, 100};
        float[] hsv0 = new float[3];
        Color.colorToHSV(col[0], hsv0);
        for (int i = 0; i < 3; i++) {
            box.addView(label(labels[i], 12, Color.DKGRAY));
            bars[i] = new SeekBar(this);
            bars[i].setMax(maxes[i]);
            bars[i].setProgress(i == 0 ? Math.round(hsv0[0]) : Math.round(hsv0[i] * 100));
            box.addView(bars[i]);
        }
        final TextView stl = label("", 12, Color.DKGRAY);
        box.addView(stl);
        final SeekBar sbar = new SeekBar(this);
        sbar.setMax(290);
        sbar.setProgress((int) Math.round(st[0] * 100) - 10);
        box.addView(sbar);
        stl.setText("Tinting strength ×" + String.format("%.2f", st[0]));
        SeekBar.OnSeekBarChangeListener hl = new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (!user || sync[0]) return;
                float[] hsv = {bars[0].getProgress(), bars[1].getProgress() / 100f, bars[2].getProgress() / 100f};
                col[0] = Color.HSVToColor(hsv);
                sync[0] = true;
                hex.setText(ColorMath.hex(col[0]));
                sync[0] = false;
                prev.setBackground(rounded(col[0], 12));
            }

            public void onStartTrackingTouch(SeekBar s) {}

            public void onStopTrackingTouch(SeekBar s) {}
        };
        for (SeekBar b : bars) b.setOnSeekBarChangeListener(hl);
        sbar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                st[0] = (p + 10) / 100.0;
                stl.setText("Tinting strength ×" + String.format("%.2f", st[0]));
            }

            public void onStartTrackingTouch(SeekBar s) {}

            public void onStopTrackingTouch(SeekBar s) {}
        });
        hex.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            public void onTextChanged(CharSequence s, int a, int b, int c) {}

            public void afterTextChanged(Editable s) {
                if (sync[0]) return;
                int c = ColorMath.parseHex(s.toString());
                if (c == -1) return;
                col[0] = c;
                prev.setBackground(rounded(c, 12));
                float[] hsv = new float[3];
                Color.colorToHSV(c, hsv);
                sync[0] = true;
                bars[0].setProgress(Math.round(hsv[0]));
                bars[1].setProgress(Math.round(hsv[1] * 100));
                bars[2].setProgress(Math.round(hsv[2] * 100));
                sync[0] = false;
            }
        });
        if (mix.size() > 0) {
            Button fromMix = new Button(this);
            fromMix.setText("Use current mix colour");
            fromMix.setAllCaps(false);
            fromMix.setOnClickListener(v -> hex.setText(ColorMath.hex(mixColor(mix))));
            box.addView(fromMix);
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        AlertDialog.Builder bld = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "New paint" : "Edit paint")
                .setView(sv)
                .setPositiveButton("Save", (d, w) -> {
                    String n = Pigment.clean(name.getText().toString());
                    if (n.isEmpty()) n = "My paint " + ColorMath.hex(col[0]);
                    if (existing == null) {
                        for (Pigment p : palette) {
                            if (p.name.equalsIgnoreCase(n)) {
                                n = n + " 2";
                                break;
                            }
                        }
                        palette.add(new Pigment(n, col[0], st[0], true, true));
                    } else {
                        existing.name = n;
                        existing.color = col[0];
                        existing.strength = st[0];
                    }
                    store.savePalette(palette);
                    refreshPalette();
                })
                .setNegativeButton("Cancel", null);
        if (existing != null) {
            bld.setNeutralButton("Delete", (d, w) -> {
                palette.remove(existing);
                store.savePalette(palette);
                refreshPalette();
                toast("Deleted (Presets can bring standard paints back)");
            });
        }
        bld.show();
    }

    // ---------- Saved page ----------

    View buildSavedPage() {
        LinearLayout in = new LinearLayout(this);
        ScrollView sv = page(in);
        LinearLayout top = card();
        top.addView(sectionTitle("Saved recipes"));
        TextView t = label("Tap a recipe to load it into the mixer. Long-press to rename, share or delete.", 12, SUB);
        t.setPadding(0, 0, 0, dp(8));
        top.addView(t);
        LinearLayout r = row();
        r.addView(button("Share all", false, v -> {
            if (saved.isEmpty()) {
                toast("No recipes saved yet");
                return;
            }
            StringBuilder sb = new StringBuilder("My paint recipes\n");
            for (Store.Saved s : saved) {
                sb.append("\n").append(s.name).append(" ").append(ColorMath.hex(mixColor(s.mix))).append("\n")
                        .append(recipeText(s.mix)).append("\n");
            }
            share("Paint recipes", sb.toString());
        }), weightLp(1f, 3));
        top.addView(r);
        in.addView(top);
        savedList = new LinearLayout(this);
        savedList.setOrientation(LinearLayout.VERTICAL);
        in.addView(savedList);
        return sv;
    }

    void refreshSaved() {
        if (savedList == null) return;
        savedList.removeAllViews();
        if (saved.isEmpty()) {
            TextView e = label("Nothing saved yet. Save a mix from the Mix tab, or a match from the Match tab.", 14, SUB);
            e.setPadding(dp(4), dp(8), dp(4), dp(8));
            savedList.addView(e);
            return;
        }
        DateFormat df = DateFormat.getDateInstance(DateFormat.MEDIUM);
        for (final Store.Saved s : saved) {
            LinearLayout c = card();
            int mc = mixColor(s.mix);
            StripView sw = new StripView(this, 46);
            if (s.target != 0) sw.set(new int[]{mc, s.target}, new String[]{"mix", "target"});
            else sw.set(new int[]{mc}, new String[]{ColorMath.hex(mc)});
            sw.setOnPick((i, col) -> loadSaved(s));
            c.addView(sw);
            TextView n = label(s.name, 16, TEXT);
            n.setTypeface(Typeface.DEFAULT_BOLD);
            n.setPadding(0, dp(8), 0, 0);
            c.addView(n);
            c.addView(label(recipeShort(s.mix), 13, SUB));
            String meta = df.format(new Date(s.date));
            if (s.target != 0) {
                double de = ColorMath.de(mc, s.target);
                meta += "  ·  ΔE " + String.format("%.1f", de) + " to target";
            }
            c.addView(label(meta, 11, SUB));
            c.setOnClickListener(v -> loadSaved(s));
            c.setOnLongClickListener(v -> {
                savedOptions(s);
                return true;
            });
            savedList.addView(c);
        }
    }

    void loadSaved(Store.Saved s) {
        mix.clear();
        for (Pigment p : s.mix) mix.add(p.copyAsIngredient(p.parts));
        if (s.target != 0) {
            target = s.target;
            compare = true;
            store.putInt("compare", 1);
            refreshTarget(true);
        }
        showTab(0);
        toast("Loaded " + s.name);
    }

    void savedOptions(final Store.Saved s) {
        String[] opts = {"Load into mixer", "Rename", "Share", "Delete"};
        new AlertDialog.Builder(this).setTitle(s.name).setItems(opts, (d, w) -> {
            if (w == 0) loadSaved(s);
            else if (w == 1) {
                final EditText e = new EditText(this);
                e.setSingleLine(true);
                e.setText(s.name);
                new AlertDialog.Builder(this).setTitle("Rename").setView(e)
                        .setPositiveButton("OK", (d2, w2) -> {
                            String n = Pigment.clean(e.getText().toString());
                            if (!n.isEmpty()) s.name = n;
                            store.saveSaved(saved);
                            refreshSaved();
                        }).setNegativeButton("Cancel", null).show();
            } else if (w == 2) {
                share(s.name, s.name + " " + ColorMath.hex(mixColor(s.mix)) + "\n" + recipeText(s.mix));
            } else {
                new AlertDialog.Builder(this).setTitle("Delete " + s.name + "?")
                        .setPositiveButton("Delete", (d2, w2) -> {
                            saved.remove(s);
                            store.saveSaved(saved);
                            refreshSaved();
                        }).setNegativeButton("Cancel", null).show();
            }
        }).show();
    }
}
