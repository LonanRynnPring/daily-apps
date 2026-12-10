package com.dailyapps.cutlist;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int HOME = 0, PROJECT = 1, SHOP = 2, RACK = 3, GUIDE = 4;
    private static final int PARTS = 0, STOCK = 1, LAYOUT = 2;

    private Store store;
    private int screen = HOME, tab = PARTS, current = -1;
    private Plan plan;            // cached layout for the open project, null when stale
    private int solveToken;       // discards results from superseded optimiser runs
    private boolean solving;
    private ScrollView scroll;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        getWindow().setStatusBarColor(Ui.WOOD_DARK);
        if (state != null) {
            screen = state.getInt("screen", HOME);
            tab = state.getInt("tab", PARTS);
            current = state.getInt("current", -1);
            if (current >= store.projects.size()) { current = -1; screen = HOME; }
            if (screen == SHOP) { screen = PROJECT; tab = LAYOUT; }
        }
        show();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("screen", screen);
        out.putInt("tab", tab);
        out.putInt("current", current);
    }

    @Override protected void onPause() {
        super.onPause();
        store.save();
    }

    @Override public void onBackPressed() {
        if (screen == SHOP) go(PROJECT);
        else if (screen != HOME) go(HOME);
        else super.onBackPressed();
    }

    private void go(int s) {
        screen = s;
        scroll = null;
        show();
    }

    private Model.Project project() {
        return store.projects.get(current);
    }

    /** Call after anything that alters the layout. */
    private void changed() {
        plan = null;
        solving = false;
        solveToken++;
        if (current >= 0 && current < store.projects.size()) project().done = false;
        store.save();
        show();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    // ---------------------------------------------------------------- frame

    private void show() {
        if (screen == SHOP) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        int y = scroll == null ? 0 : scroll.getScrollY();
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        if (screen == PROJECT) buildProject(root);
        else if (screen == SHOP) buildShop(root);
        else if (screen == RACK) buildRack(root);
        else if (screen == GUIDE) buildGuide(root);
        else buildHome(root);
        setContentView(root);
        final ScrollView sc = scroll;
        final int to = y;
        if (sc != null && to > 0) sc.post(new Runnable() {
            @Override public void run() { sc.scrollTo(0, to); }
        });
    }

    private void bar(LinearLayout root, String title, boolean back, String action, View.OnClickListener l) {
        LinearLayout b = new LinearLayout(this);
        b.setBackgroundColor(Ui.WOOD_DARK);
        b.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(this, 8);
        b.setPadding(p, p, p, p);
        if (back) b.addView(Ui.button(this, "‹", false, new View.OnClickListener() {
            @Override public void onClick(View v) { onBackPressed(); }
        }), new LinearLayout.LayoutParams(Ui.dp(this, 52), -2));
        TextView t = Ui.text(this, title, 20, 0xFFFFFFFF);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(p, 0, p, 0);
        t.setSingleLine(true);
        b.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (action != null) b.addView(Ui.button(this, action, false, l));
        root.addView(b);
    }

    private LinearLayout body(LinearLayout root) {
        scroll = new ScrollView(this);
        LinearLayout c = Ui.column(this);
        int p = Ui.dp(this, 12);
        c.setPadding(p, p / 2, p, p * 3);
        scroll.addView(c);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        return c;
    }

    // ---------------------------------------------------------------- home

    private void buildHome(LinearLayout root) {
        current = -1;
        plan = null;
        solving = false;
        solveToken++;
        bar(root, "Cut List", false, "Guide", new View.OnClickListener() {
            @Override public void onClick(View v) { go(GUIDE); }
        });
        LinearLayout c = body(root);
        Ui.add(c, Ui.text(this, "Plan your cuts, buy less board, waste less wood.", 15, Ui.MUTED));
        for (int i = 0; i < store.projects.size(); i++) {
            final int index = i;
            Model.Project p = store.projects.get(i);
            LinearLayout card = Ui.card(this);
            card.addView(Ui.heading(this, p.name));
            card.addView(Ui.text(this, p.pieceCount() + " pieces · " + (p.lengths ? "lengths" : "sheets")
                    + " · " + (p.imperial ? "inches" : "mm") + (p.done ? " · ✔ cut" : ""), 14, Ui.MUTED));
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    current = index;
                    tab = PARTS;
                    go(PROJECT);
                }
            });
            card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    projectMenu(index);
                    return true;
                }
            });
            Ui.add(c, card);
        }
        Ui.add(c, Ui.button(this, "+ New project", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this).setTitle("Start from")
                        .setItems(Model.TEMPLATES, new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                store.projects.add(0, Model.template(which));
                                store.save();
                                current = 0;
                                tab = PARTS;
                                go(PROJECT);
                                if (which < 4) settingsDialog();
                            }
                        }).show();
            }
        }));
        Ui.add(c, Ui.button(this, "Offcut rack (" + store.rack.size() + ")", false, new View.OnClickListener() {
            @Override public void onClick(View v) { go(RACK); }
        }));
        Ui.add(c, Ui.text(this, "Long-press a project to duplicate or delete it.", 12, Ui.MUTED));
    }

    private void projectMenu(final int index) {
        new AlertDialog.Builder(this).setTitle(store.projects.get(index).name)
                .setItems(new String[]{"Duplicate", "Delete"}, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            try {
                                Model.Project copy = Model.Project.from(store.projects.get(index).json());
                                copy.name += " copy";
                                copy.done = false;
                                copy.step = 0;
                                store.projects.add(index + 1, copy);
                                store.save();
                                show();
                            } catch (org.json.JSONException e) {
                                toast("Could not duplicate");
                            }
                        } else {
                            confirm("Delete this project?", new Runnable() {
                                @Override public void run() {
                                    store.projects.remove(index);
                                    store.save();
                                    show();
                                }
                            });
                        }
                    }
                }).show();
    }

    private void confirm(String message, final Runnable yes) {
        new AlertDialog.Builder(this).setMessage(message)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { yes.run(); }
                })
                .setNegativeButton("Cancel", null).show();
    }

    // ---------------------------------------------------------------- project

    private void buildProject(LinearLayout root) {
        bar(root, project().name, true, "Setup", new View.OnClickListener() {
            @Override public void onClick(View v) { settingsDialog(); }
        });
        String[] names = {"Parts", "Stock", "Layout"};
        View[] tabs = new View[3];
        for (int i = 0; i < 3; i++) {
            final int t = i;
            tabs[i] = Ui.button(this, names[i], tab == i, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    tab = t;
                    scroll = null;
                    show();
                }
            });
        }
        LinearLayout strip = Ui.row(this, tabs);
        int p = Ui.dp(this, 8);
        strip.setPadding(p, p, p, 0);
        root.addView(strip);
        LinearLayout c = body(root);
        if (tab == PARTS) buildParts(c);
        else if (tab == STOCK) buildStock(c);
        else buildLayout(c);
    }

    private void buildParts(LinearLayout c) {
        final Model.Project pr = project();
        if (pr.parts.isEmpty())
            Ui.add(c, Ui.text(this, "No parts yet. Add every piece you need to cut, at its finished size.", 15, Ui.MUTED));
        Plan names = new Plan(pr, store.rack);
        for (int i = 0; i < pr.parts.size(); i++) {
            final int index = i;
            Model.Part part = pr.parts.get(i);
            LinearLayout line = new LinearLayout(this);
            line.setBackground(Ui.round(this, Ui.CARD, 10));
            line.setGravity(Gravity.CENTER_VERTICAL);
            int p = Ui.dp(this, 10);
            line.setPadding(p, p, p, p);
            TextView badge = Ui.text(this, Model.letter(i), 17, Ui.INK);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.round(this, Diagram.colour(i), 8));
            line.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 42)));
            LinearLayout mid = Ui.column(this);
            mid.setPadding(p, 0, p, 0);
            mid.addView(Ui.text(this, (part.name.isEmpty() ? "Part" : part.name) + "  × " + part.qty, 16, Ui.INK));
            String extra = part.material;
            if (!pr.lengths && part.grain) extra += " · grain ↔";
            if (!pr.lengths && part.band != 0) extra += " · banded " + Integer.bitCount(part.band) + " edge(s)";
            mid.addView(Ui.text(this, names.size(part.l, part.w) + "\n" + extra, 13, Ui.MUTED));
            line.addView(mid, new LinearLayout.LayoutParams(0, -2, 1));
            line.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { partDialog(index); }
            });
            Ui.add(c, line);
        }
        Ui.add(c, Ui.button(this, "+ Add part", true, new View.OnClickListener() {
            @Override public void onClick(View v) { partDialog(-1); }
        }));
        Ui.add(c, Ui.button(this, "Paste a list", false, new View.OnClickListener() {
            @Override public void onClick(View v) { importDialog(); }
        }));
        if (!pr.parts.isEmpty()) Ui.add(c, Ui.button(this, "Work out the layout ›", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                tab = LAYOUT;
                scroll = null;
                show();
            }
        }));
    }

    private String defaultMaterial() {
        Model.Project pr = project();
        if (!pr.parts.isEmpty()) return pr.parts.get(pr.parts.size() - 1).material;
        if (!pr.stock.isEmpty()) return pr.stock.get(0).material;
        return pr.lengths ? "Timber" : "Ply";
    }

    private LinearLayout form() {
        LinearLayout f = Ui.column(this);
        int p = Ui.dp(this, 20);
        f.setPadding(p, p / 2, p, 0);
        return f;
    }

    /** A dialog that stays open until the save action accepts the input. */
    private interface Saver {
        boolean save();
    }

    private void formDialog(String title, LinearLayout f, final Saver saver, final Runnable delete) {
        ScrollView s = new ScrollView(this);
        s.addView(f);
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(title).setView(s)
                .setPositiveButton("Save", null).setNegativeButton("Cancel", null);
        if (delete != null) b.setNeutralButton("Delete", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) { delete.run(); }
        });
        final AlertDialog dialog = b.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (saver.save()) dialog.dismiss();
            }
        });
    }

    private EditText sizeField(LinearLayout f, String label, double mm, boolean imperial) {
        EditText e = Ui.field(f, label + (imperial ? " (in, e.g. 23 3/4)" : " (mm)"),
                mm > 0 ? Units.num(mm, imperial) : "", !imperial);
        return e;
    }

    private static int parseCount(EditText e, int fallback) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private void partDialog(final int index) {
        final Model.Project pr = project();
        final Model.Part old = index < 0 ? new Model.Part() : pr.parts.get(index);
        LinearLayout f = form();
        final EditText name = Ui.field(f, "Name", old.name, false);
        final EditText l = sizeField(f, pr.lengths ? "Length" : "Length (along the grain)", old.l, pr.imperial);
        final EditText w = pr.lengths ? null : sizeField(f, "Width", old.w, pr.imperial);
        final EditText q = Ui.field(f, "Quantity", String.valueOf(old.qty), false);
        q.setInputType(InputType.TYPE_CLASS_NUMBER);
        final EditText m = Ui.field(f, "Material (must match a stock entry)", index < 0 ? defaultMaterial() : old.material, false);
        final CheckBox grain = pr.lengths ? null : Ui.check(f, "Keep grain direction (don't turn)", old.grain);
        final CheckBox[] band = new CheckBox[4];
        if (!pr.lengths) {
            f.addView(Ui.text(this, "Edge banding", 13, Ui.MUTED));
            String[] labels = {"Long edge 1", "Long edge 2", "Short end 1", "Short end 2"};
            for (int i = 0; i < 4; i++) band[i] = Ui.check(f, labels[i], (old.band & (1 << i)) != 0);
        }
        formDialog(index < 0 ? "Add part" : "Part " + Model.letter(index), f, new Saver() {
            @Override public boolean save() {
                double len = Units.parse(l.getText().toString(), pr.imperial);
                double wid = w == null ? 1 : Units.parse(w.getText().toString(), pr.imperial);
                int qty = parseCount(q, 0);
                if (len <= 0 || wid <= 0 || qty < 1 || qty > 200) {
                    toast("Enter sizes above zero and a quantity from 1 to 200");
                    return false;
                }
                old.name = name.getText().toString().trim();
                old.material = m.getText().toString().trim();
                old.l = len;
                old.w = wid;
                old.qty = qty;
                if (grain != null) {
                    old.grain = grain.isChecked();
                    old.band = 0;
                    for (int i = 0; i < 4; i++) if (band[i].isChecked()) old.band |= 1 << i;
                }
                if (index < 0) pr.parts.add(old);
                changed();
                return true;
            }
        }, index < 0 ? null : new Runnable() {
            @Override public void run() {
                pr.parts.remove(index);
                changed();
            }
        });
    }

    private void importDialog() {
        final Model.Project pr = project();
        LinearLayout f = form();
        final String format = pr.lengths ? "name, length, quantity" : "name, length, width, quantity";
        f.addView(Ui.text(this, "One part per line, separated by commas, semicolons or tabs:\n" + format
                + (pr.imperial ? "\n(inches)" : "\n(mm)"), 14, Ui.MUTED));
        final EditText box = new EditText(this);
        box.setMinLines(5);
        box.setGravity(Gravity.TOP);
        box.setHint(pr.lengths ? "Rail, 900, 4" : "Side, 720, 560, 2");
        f.addView(box);
        formDialog("Paste a list", f, new Saver() {
            @Override public boolean save() {
                String material = defaultMaterial();
                int added = 0, bad = 0;
                int need = pr.lengths ? 3 : 4;
                for (String line : box.getText().toString().split("\n")) {
                    if (line.trim().isEmpty()) continue;
                    String[] bits = line.split("[,;\t]");
                    if (bits.length < need) { bad++; continue; }
                    Model.Part p = new Model.Part();
                    p.name = bits[0].trim();
                    p.material = material;
                    p.l = Units.parse(bits[1], pr.imperial);
                    p.w = pr.lengths ? 1 : Units.parse(bits[2], pr.imperial);
                    try {
                        p.qty = Integer.parseInt(bits[need - 1].trim());
                    } catch (NumberFormatException e) {
                        p.qty = 0;
                    }
                    if (p.l <= 0 || p.w <= 0 || p.qty < 1 || p.qty > 200) { bad++; continue; }
                    pr.parts.add(p);
                    added++;
                }
                if (added == 0) {
                    toast("No lines matched: " + format);
                    return false;
                }
                toast("Added " + added + " part(s)" + (bad > 0 ? ", skipped " + bad : ""));
                changed();
                return true;
            }
        }, null);
    }

    private void buildStock(LinearLayout c) {
        final Model.Project pr = project();
        Ui.add(c, Ui.text(this, "What you can buy (or already have in full size). The optimiser picks the cheapest mix.", 14, Ui.MUTED));
        Plan names = new Plan(pr, store.rack);
        for (int i = 0; i < pr.stock.size(); i++) {
            final int index = i;
            Model.Stock s = pr.stock.get(i);
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, names.size(s.l, s.w) + "  " + s.material, 16, Ui.INK));
            card.addView(Ui.text(this, (s.qty == 0 ? "as many as needed" : s.qty + " available")
                    + (s.price > 0 ? String.format(Locale.US, " · %.2f each", s.price) : ""), 13, Ui.MUTED));
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { stockDialog(pr.stock, index, false); }
            });
            Ui.add(c, card);
        }
        Ui.add(c, Ui.button(this, "+ Add stock size", true, new View.OnClickListener() {
            @Override public void onClick(View v) { stockDialog(pr.stock, -1, false); }
        }));
        int owned = 0;
        for (Model.Stock s : store.rack) if (s.lengths == pr.lengths) owned++;
        final CheckBox use = Ui.check(c, "Use matching pieces from my offcut rack first (" + owned + " saved)", pr.useRack);
        use.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pr.useRack = use.isChecked();
                changed();
            }
        });
    }

    /** Edits either a project's stock list or the shared offcut rack. */
    private void stockDialog(final List<Model.Stock> list, final int index, final boolean isRack) {
        final Model.Project pr = isRack ? null : project();
        final Model.Stock old = index < 0 ? new Model.Stock() : list.get(index);
        final boolean imperial = isRack ? rackImperial() : pr.imperial;
        LinearLayout f = form();
        final CheckBox asLength = isRack && index < 0 ? Ui.check(f, "It's a length (timber, pipe, trim)", false) : null;
        final boolean lengths = isRack ? old.lengths : pr.lengths;
        final EditText l = sizeField(f, "Length", old.l, imperial);
        final EditText w = !isRack && lengths || isRack && index >= 0 && lengths ? null
                : sizeField(f, isRack && index < 0 ? "Width (ignored for a length)" : "Width", old.w, imperial);
        final EditText m = Ui.field(f, "Material", index < 0 ? (isRack ? rackMaterial() : defaultMaterial()) : old.material, false);
        final EditText q = isRack ? null : Ui.field(f, "Quantity available (0 = no limit)", String.valueOf(old.qty), false);
        if (q != null) q.setInputType(InputType.TYPE_CLASS_NUMBER);
        final EditText price = isRack ? null : Ui.field(f, "Price each (optional)",
                old.price > 0 ? String.format(Locale.US, "%.2f", old.price) : "", true);
        formDialog(isRack ? "Offcut" : "Stock size", f, new Saver() {
            @Override public boolean save() {
                boolean isLength = asLength != null ? asLength.isChecked() : lengths;
                double len = Units.parse(l.getText().toString(), imperial);
                double wid = isLength || w == null ? 1 : Units.parse(w.getText().toString(), imperial);
                if (len <= 0 || wid <= 0) {
                    toast("Enter sizes above zero");
                    return false;
                }
                old.l = len;
                old.w = wid;
                old.lengths = isLength;
                old.material = m.getText().toString().trim();
                if (isRack) {
                    old.qty = 1;
                } else {
                    old.qty = Math.max(0, Math.min(999, parseCount(q, 0)));
                    double v = Units.parse(price.getText().toString(), false);
                    old.price = Math.max(0, v);
                }
                if (index < 0) list.add(old);
                changed();
                return true;
            }
        }, index < 0 ? null : new Runnable() {
            @Override public void run() {
                list.remove(index);
                changed();
            }
        });
    }

    // ---------------------------------------------------------------- layout

    private void startSolving() {
        if (solving) return;
        solving = true;
        final int token = ++solveToken;
        final Plan next;
        try {
            // Work on copies so the user can keep editing while it runs.
            next = new Plan(Model.Project.from(project().json()), store.rack);
        } catch (org.json.JSONException e) {
            solving = false;
            toast("Could not read the project");
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                next.solve();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (token != solveToken || isFinishing()) return;
                        solving = false;
                        plan = next;
                        if (screen == PROJECT && tab == LAYOUT) show();
                    }
                });
            }
        }).start();
    }

    private void buildLayout(LinearLayout c) {
        final Model.Project pr = project();
        if (pr.parts.isEmpty()) {
            Ui.add(c, Ui.text(this, "Add some parts first.", 15, Ui.MUTED));
            return;
        }
        if (plan == null) {
            Ui.add(c, Ui.text(this, "Trying thousands of layouts…", 18, Ui.WOOD));
            startSolving();
            return;
        }
        Packer.Result r = plan.result;
        LinearLayout sum = Ui.card(this);
        List<String> buy = plan.shopping();
        int fromRack = 0;
        for (Packer.Sheet s : r.sheets) if (s.bin.rack) fromRack++;
        sum.addView(Ui.heading(this, buy.isEmpty() ? "Nothing to buy" : "Shopping list"));
        for (String line : buy) sum.addView(Ui.text(this, line, 16, Ui.INK));
        if (fromRack > 0) sum.addView(Ui.text(this, "+ " + fromRack + " piece(s) from your offcut rack", 15, Ui.GOOD));
        String stats = String.format(Locale.US, "%.0f%% of material used · %d cuts", r.yield() * 100, r.cutCount);
        if (r.cost > 0) stats += String.format(Locale.US, " · cost %.2f", r.cost);
        double band = plan.bandingMm();
        if (band > 0) stats += pr.imperial ? String.format(Locale.US, "\nEdge banding: %.1f ft", band / Units.IN / 12)
                : String.format(Locale.US, "\nEdge banding: %.2f m", band / 1000);
        sum.addView(Ui.text(this, stats, 14, Ui.MUTED));
        Ui.add(c, sum);

        if (!r.unplaced.isEmpty()) {
            LinearLayout warn = Ui.card(this);
            warn.addView(Ui.text(this, r.unplaced.size() + " piece(s) don't fit. Check that stock of the same material is big enough (allow for trim) and plentiful enough:", 15, Ui.WARN));
            StringBuilder b = new StringBuilder();
            int shown = 0;
            for (Packer.Item it : r.unplaced) {
                if (shown++ == 8) { b.append("…"); break; }
                Model.Part p = plan.project.parts.get(it.part);
                b.append(plan.partLabel(it.part)).append("  ").append(plan.size(p.l, p.w)).append("  ").append(p.material).append('\n');
            }
            warn.addView(Ui.text(this, b.toString().trim(), 14, Ui.INK));
            Ui.add(c, warn);
        }
        if (plan.project.pieceCount() > Plan.MAX_PIECES)
            Ui.add(c, Ui.text(this, "Only the first " + Plan.MAX_PIECES + " pieces are planned.", 14, Ui.WARN));
        if (r.sheets.isEmpty()) return;

        if (pr.done) Ui.add(c, Ui.text(this, "✔ You marked this project as cut and its offcuts are in the rack. The plan below is for cutting it again.", 14, Ui.GOOD));

        Ui.add(c, Ui.button(this, "Start cutting: step by step ›", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                int sig = plan.signature();
                if (pr.stepSignature != sig) {
                    pr.stepSignature = sig;
                    pr.step = 0;
                }
                go(SHOP);
            }
        }));

        for (int i = 0; i < r.sheets.size(); i++) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, plan.sheetTitle(i), 14, Ui.INK));
            Ui.add(card, new Diagram(this, plan, i));
            Ui.add(c, card);
        }
        Ui.add(c, Ui.text(this, "Letters are parts (tap one). Green dashed = offcut worth keeping, red edges = banding, ↔ = grain locked.", 12, Ui.MUTED));

        Ui.add(c, Ui.row(this,
                Ui.button(this, "Try another", false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        pr.seed++;
                        changed();
                    }
                }),
                Ui.button(this, "Share text", false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Intent send = new Intent(Intent.ACTION_SEND);
                        send.setType("text/plain");
                        send.putExtra(Intent.EXTRA_TEXT, plan.text());
                        startActivity(Intent.createChooser(send, "Share cut list"));
                    }
                })));
        if (Build.VERSION.SDK_INT >= 29)
            Ui.add(c, Ui.button(this, "Save diagrams to Pictures", false, new View.OnClickListener() {
                @Override public void onClick(View v) { savePicture(); }
            }));
        if (!pr.done) Ui.add(c, Ui.button(this, "✔ I've cut it: update offcut rack", false, new View.OnClickListener() {
            @Override public void onClick(View v) { markCut(); }
        }));
    }

    private void markCut() {
        final Plan used = plan;
        final List<Model.Stock> keep = used.offcuts();
        StringBuilder b = new StringBuilder();
        int taken = 0;
        for (Packer.Sheet s : used.result.sheets) if (s.bin.rack) taken++;
        if (taken > 0) b.append("Remove ").append(taken).append(" used piece(s) from the rack.\n\n");
        b.append("Add ").append(keep.size()).append(" offcut(s):\n");
        for (Model.Stock s : keep) b.append(used.size(s.l, s.w)).append("  ").append(s.material).append('\n');
        confirm(b.toString().trim(), new Runnable() {
            @Override public void run() {
                // Rack indices refer to the snapshot, which still matches the rack here.
                boolean[] gone = new boolean[store.rack.size()];
                for (Packer.Sheet s : used.result.sheets)
                    if (s.bin.rack && s.bin.rackIndex < gone.length) gone[s.bin.rackIndex] = true;
                for (int i = gone.length - 1; i >= 0; i--) if (gone[i]) store.rack.remove(i);
                store.rack.addAll(keep);
                project().done = true;
                project().step = 0;
                plan = null;
                solving = false;
                solveToken++;
                store.save();
                tab = PARTS;
                scroll = null;
                show();
                toast("Offcut rack updated");
            }
        });
    }

    private void savePicture() {
        int width = 1400, gap = 24, head = 70;
        int n = plan.result.sheets.size();
        int[] heights = new int[n];
        int total = 110;
        for (int i = 0; i < n; i++) {
            Packer.Bin b = plan.result.sheets.get(i).bin;
            heights[i] = plan.project.lengths ? 130 : (int) Math.max(150, Math.min(1400, (width - 2 * gap) * b.w / b.l));
            total += heights[i] + head;
        }
        float scale = total > 6000 ? 6000f / total : 1f;
        Uri uri = null;
        try {
            Bitmap bmp = Bitmap.createBitmap((int) (width * scale), (int) (total * scale), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            c.drawColor(0xFFFFFFFF);
            c.scale(scale, scale);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(Ui.INK);
            p.setTextSize(48);
            c.drawText(plan.project.name, gap, 70, p);
            float y = 110;
            RectF area = new RectF();
            for (int i = 0; i < n; i++) {
                p.setColor(Ui.INK);
                p.setTextSize(30);
                p.setTextAlign(Paint.Align.LEFT);
                c.drawText(plan.sheetTitle(i), gap, y + 42, p);
                y += head;
                Diagram.fit(area, new RectF(gap, y, width - gap, y + heights[i]), plan, plan.result.sheets.get(i).bin);
                Diagram.draw(c, area, plan, i, null, 2.2f);
                y += heights[i];
            }
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, "cutlist-" + System.currentTimeMillis() + ".png");
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            v.put("relative_path", "Pictures/CutList");
            uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new java.io.IOException("no destination");
            OutputStream out = getContentResolver().openOutputStream(uri);
            if (out == null) throw new java.io.IOException("no stream");
            try {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
            } finally {
                out.close();
            }
            bmp.recycle();
            toast("Saved to Pictures/CutList");
        } catch (Exception e) {
            if (uri != null) getContentResolver().delete(uri, null, null);
            toast("Could not save the picture");
        }
    }

    // ---------------------------------------------------------------- shop mode

    private void buildShop(LinearLayout root) {
        if (plan == null) {
            screen = PROJECT;
            buildProject(root);
            return;
        }
        final Model.Project pr = project();
        final List<Plan.Step> steps = plan.steps();
        final int at = Math.max(0, Math.min(pr.step, steps.size() - 1));
        Plan.Step s = steps.get(at);
        bar(root, "Step " + (at + 1) + " of " + steps.size(), true, "Restart", new View.OnClickListener() {
            @Override public void onClick(View v) {
                pr.step = 0;
                show();
            }
        });
        LinearLayout c = body(root);
        LinearLayout card = Ui.card(this);
        TextView title = Ui.text(this, s.title, 30, Ui.WOOD_DARK);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title);
        card.addView(Ui.text(this, s.detail, 17, Ui.INK));
        Ui.add(c, card);
        Diagram d = new Diagram(this, plan, s.sheet);
        d.highlight(s.cut);
        LinearLayout pic = Ui.card(this);
        pic.addView(Ui.text(this, plan.sheetTitle(s.sheet), 13, Ui.MUTED));
        Ui.add(pic, d);
        Ui.add(c, pic);
        if (s.cut != null) Ui.add(c, Ui.text(this, "Blue outline = the piece in your hands. Red line = this cut.", 12, Ui.MUTED));

        LinearLayout nav = Ui.row(this,
                Ui.button(this, "‹ Back", false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        pr.step = Math.max(0, at - 1);
                        show();
                    }
                }),
                Ui.button(this, at == steps.size() - 1 ? "Finish ✔" : "Done, next ›", true, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                        if (at == steps.size() - 1) {
                            pr.step = 0;
                            go(PROJECT);
                            if (!pr.done) markCut();
                        } else {
                            pr.step = at + 1;
                            show();
                        }
                    }
                }));
        int p = Ui.dp(this, 10);
        nav.setPadding(p, p, p, p);
        root.addView(nav);
    }

    // ---------------------------------------------------------------- rack and guide

    private boolean rackImperial() {
        return !store.projects.isEmpty() && store.projects.get(0).imperial;
    }

    private String rackMaterial() {
        if (!store.rack.isEmpty()) return store.rack.get(store.rack.size() - 1).material;
        return rackImperial() ? "3/4\" ply" : "18 mm ply";
    }

    private void buildRack(LinearLayout root) {
        bar(root, "Offcut rack", true, null, null);
        LinearLayout c = body(root);
        Ui.add(c, Ui.text(this, "Leftovers you already own. New layouts use them before asking you to buy anything. Material names must match.", 14, Ui.MUTED));
        boolean imp = rackImperial();
        for (int i = 0; i < store.rack.size(); i++) {
            final int index = i;
            Model.Stock s = store.rack.get(i);
            LinearLayout card = Ui.card(this);
            String size = s.lengths ? Units.len(s.l, imp) : Units.num(s.l, imp) + " × " + Units.len(s.w, imp);
            card.addView(Ui.text(this, size + "  " + s.material, 16, Ui.INK));
            card.addView(Ui.text(this, s.lengths ? "length" : "sheet offcut · first figure runs with the grain", 12, Ui.MUTED));
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { stockDialog(store.rack, index, true); }
            });
            Ui.add(c, card);
        }
        Ui.add(c, Ui.button(this, "+ Add an offcut", true, new View.OnClickListener() {
            @Override public void onClick(View v) { stockDialog(store.rack, -1, true); }
        }));
        Ui.add(c, Ui.text(this, "Sizes here use the units of your top project.", 12, Ui.MUTED));
    }

    private void buildGuide(LinearLayout root) {
        bar(root, "Guide", true, null, null);
        LinearLayout c = body(root);
        String[][] pages = {
                {"How it works", "List the parts you need and the stock you can buy. The Layout tab tries thousands of arrangements and keeps the one that costs least and leaves the biggest usable offcuts. Every layout can be made with straight edge-to-edge cuts, so it works with a hand saw, circular saw, track saw or table saw."},
                {"Sheets or lengths", "Sheet projects are for ply, MDF, acrylic and so on. Length projects are for timber, pipe, tube, skirting and trim: only length matters."},
                {"Kerf", "The width of material the blade turns to dust. Typical values: table saw 3.2 mm (1/8\"), thin-kerf blade 2.4 mm (3/32\"), track saw 2.2 mm, hand saw about 1 mm. Set it in Setup."},
                {"Edge trim", "Factory edges are often dented or out of square. A trim of 3 to 10 mm removes them before measuring. Leave it at 0 to use the full sheet."},
                {"Grain", "A part with grain locked always has its length running along the sheet's length. Unlocked parts may be turned to fit better."},
                {"Offcut rack", "When you finish a project, tap 'I've cut it'. Leftovers above your minimum size are saved and used first next time. Write the size on each one with a pencil."},
                {"In the workshop", "Step-by-step mode keeps the screen on and remembers your place. Check the actual stock size before the first cut, and always keep hands clear of the blade."}};
        for (String[] page : pages) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.heading(this, page[0]));
            card.addView(Ui.text(this, page[1], 15, Ui.INK));
            Ui.add(c, card);
        }
    }

    private void settingsDialog() {
        final Model.Project pr = project();
        LinearLayout f = form();
        final EditText name = Ui.field(f, "Project name", pr.name, false);
        final EditText kerf = sizeField(f, "Blade kerf", pr.kerf, pr.imperial);
        final EditText trim = sizeField(f, "Edge trim", pr.trim, pr.imperial);
        if (pr.trim <= 0) trim.setText("0");
        if (pr.kerf <= 0) kerf.setText("0");
        final EditText keepL = sizeField(f, "Keep offcuts at least this long", pr.keepL, pr.imperial);
        final EditText keepW = pr.lengths ? null : sizeField(f, "…and this wide", pr.keepW, pr.imperial);
        if (pr.keepL <= 0) keepL.setText("0");
        if (keepW != null && pr.keepW <= 0) keepW.setText("0");
        formDialog("Setup", f, new Saver() {
            @Override public boolean save() {
                double k = Units.parse(kerf.getText().toString(), pr.imperial);
                double t = Units.parse(trim.getText().toString(), pr.imperial);
                double a = Units.parse(keepL.getText().toString(), pr.imperial);
                double b = keepW == null ? 0 : Units.parse(keepW.getText().toString(), pr.imperial);
                if (k < 0 || k > 30 || t < 0 || t > 100 || a < 0 || b < 0) {
                    toast("Check the values: kerf up to 30 mm, trim up to 100 mm");
                    return false;
                }
                String n = name.getText().toString().trim();
                if (!n.isEmpty()) pr.name = n;
                pr.kerf = k;
                pr.trim = t;
                pr.keepL = a;
                pr.keepW = b;
                changed();
                return true;
            }
        }, null);
    }
}
