package com.dailyapps.trusslab;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity implements TrussView.Listener {
    private static final String[] SUPPORTS = {"No support", "Pin (holds x and y)",
            "Roller (holds up only)", "Wall roller (holds sideways only)"};
    private static final String[] DIRECTIONS = {"Down ↓", "Up ↑", "Right →", "Left ←",
            "Down-right ↘", "Down-left ↙"};
    private static final double[][] VECTORS = {{0, -1}, {0, 1}, {1, 0}, {-1, 0},
            {0.7071, -0.7071}, {-0.7071, -0.7071}};

    private Store store;
    private Model model;
    private TrussView view;
    private LinearLayout editor;
    private TextView title, status, bendButton, driveButton, breakButton;
    private final TextView[] tools = new TextView[5];
    private final ArrayList<String> undo = new ArrayList<>();
    private boolean onEditor = true;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        model = store.current();
        buildEditor();
        setContentView(editor);
        view.setModel(model, true);
        selectTool(TrussView.MOVE);
        refreshStatus();
    }

    @Override
    protected void onPause() {
        super.onPause();
        store.setCurrent(model);
        if (view.mode() != TrussView.EDIT) {
            view.stop();
            refreshStatus();
        }
    }

    @Override
    public void onBackPressed() {
        if (!onEditor) showEditor();
        else if (view.mode() != TrussView.EDIT) {
            view.stop();
            refreshStatus();
        } else super.onBackPressed();
    }

    // ---------------------------------------------------------------- editor

    private void buildEditor() {
        editor = Ui.column(this);
        editor.setBackgroundColor(Ui.BG);
        int pad = Ui.dp(this, 6);
        editor.setPadding(pad, pad, pad, pad);

        title = Ui.text(this, "", 19, Ui.TEXT);
        title.setPadding(Ui.dp(this, 6), Ui.dp(this, 4), 0, Ui.dp(this, 2));
        title.setSingleLine(true);
        Ui.add(editor, title, 0);

        Ui.add(editor, Ui.row(this,
                Ui.button(this, "Templates", new View.OnClickListener() {
                    @Override public void onClick(View v) { pickTemplate(); }
                }),
                Ui.button(this, "Saved", new View.OnClickListener() {
                    @Override public void onClick(View v) { showLibrary(); }
                }),
                Ui.button(this, "Report", new View.OnClickListener() {
                    @Override public void onClick(View v) { showReport(); }
                }),
                Ui.button(this, "More", new View.OnClickListener() {
                    @Override public void onClick(View v) { moreMenu(); }
                })), 0);

        status = Ui.text(this, "", 13, Ui.TEXT);
        status.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        status.setLines(3);
        Ui.add(editor, status, 0);

        view = new TrussView(this);
        view.setListener(this);
        view.setLabels(store.labels());
        editor.addView(view, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        String[] names = {"Select", "Beam", "Load", "Support", "Erase"};
        for (int i = 0; i < names.length; i++) {
            final int tool = i;
            tools[i] = Ui.button(this, names[i], new View.OnClickListener() {
                @Override public void onClick(View v) {
                    selectTool(tool);
                    refreshStatus();
                    hint(tool);
                }
            });
            tools[i].setTextSize(13);
        }
        Ui.add(editor, Ui.row(this, tools[0], tools[1], tools[2], tools[3], tools[4]), 2);

        TextView undoButton = Ui.button(this, "Undo", new View.OnClickListener() {
            @Override public void onClick(View v) { undo(); }
        });
        TextView fit = Ui.button(this, "Fit", new View.OnClickListener() {
            @Override public void onClick(View v) { view.fit(); }
        });
        bendButton = Ui.button(this, "Bend", new View.OnClickListener() {
            @Override public void onClick(View v) {
                view.setBend(!view.bending());
                Ui.highlight(bendButton, view.bending());
                if (view.bending()) toast("Deflection is greatly exaggerated");
            }
        });
        driveButton = Ui.button(this, "Drive", new View.OnClickListener() {
            @Override public void onClick(View v) { toggleDrive(); }
        });
        breakButton = Ui.button(this, "Break", new View.OnClickListener() {
            @Override public void onClick(View v) { toggleBreak(); }
        });
        Ui.add(editor, Ui.row(this, undoButton, fit, bendButton, driveButton, breakButton), 0);
    }

    private void selectTool(int tool) {
        view.setTool(tool);
        for (int i = 0; i < tools.length; i++) Ui.highlight(tools[i], i == tool);
    }

    private void hint(int tool) {
        String[] hints = {
                "Drag joints to move them. Tap a member or joint to edit it.",
                "Drag to draw a member, or tap point after point to chain them.",
                "Tap a joint to set its load.",
                "Tap a joint to cycle: pin, roller, wall roller, none.",
                "Tap a member or joint to delete it."
        };
        toast(hints[tool]);
    }

    private void refreshStatus() {
        title.setText(model.name);
        Ui.highlight(driveButton, view.mode() == TrussView.DRIVE);
        Ui.highlight(breakButton, view.mode() == TrussView.BREAK);
        Solver.Result r = view.result();
        if (model.members.isEmpty()) {
            status.setTextColor(Ui.DIM);
            status.setText("Draw members with Beam, add supports and loads, and the forces appear live.");
        } else if (r == null || !r.ok) {
            status.setTextColor(0xffff8a80);
            status.setText("Unstable: the ringed joints can move freely. Add a diagonal to make triangles, or add supports.");
        } else {
            Solver.Capacity cap = Solver.capacity(model, null);
            String head = r.maxUtil > 1
                    ? String.format(Locale.UK, "Overloaded: member %d is at %.0f%% of its safe limit.", r.worst + 1, r.maxUtil * 100)
                    : String.format(Locale.UK, "Holding. Hardest worked: member %d at %.0f%%.", r.worst + 1, r.maxUtil * 100);
            String tail = cap.member >= 0 && cap.factor < 100000
                    ? String.format(Locale.UK, " Safe up to ×%.2f these loads.", cap.factor) : "";
            status.setTextColor(r.maxUtil > 1 ? 0xffffe082 : 0xffa5d6a7);
            status.setText(head + tail);
        }
    }

    private void toggleDrive() {
        if (view.mode() == TrussView.DRIVE) {
            view.stop();
            refreshStatus();
            return;
        }
        view.stop();
        final EditText input = numberField(model.cart);
        new AlertDialog.Builder(this)
                .setTitle("Vehicle weight (kN)")
                .setMessage("1 kN is about 100 kg. It rolls across the joints level with the left support.")
                .setView(wrap(input))
                .setPositiveButton("Drive", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        model.cart = Math.max(0, Math.min(10000, parse(input, model.cart)));
                        if (view.startDrive()) {
                            Solver.Envelope env = Solver.envelope(model, Solver.deck(model), model.cart);
                            if (env.ok && env.worst >= 0) {
                                message(String.format(Locale.UK, "Worst of the crossing: member %d reaches %.0f%% with the vehicle %.0f%% of the way over.",
                                        env.worst + 1, env.maxUtil * 100, env.at * 100));
                            }
                        }
                        Ui.highlight(driveButton, view.mode() == TrussView.DRIVE);
                        Ui.highlight(breakButton, false);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toggleBreak() {
        if (view.mode() == TrussView.BREAK) {
            view.stop();
            refreshStatus();
            return;
        }
        view.stop();
        refreshStatus();
        if (view.startBreak()) Ui.highlight(breakButton, true);
    }

    // ---------------------------------------------------------------- listener

    @Override
    public void beforeEdit() {
        undo.add(Store.toJson(model));
        if (undo.size() > 60) undo.remove(0);
    }

    @Override
    public void changed() {
        view.solve();
        store.setCurrent(model);
        refreshStatus();
    }

    @Override
    public void message(String text) {
        status.setTextColor(Ui.ACCENT);
        status.setText(text);
    }

    private void undo() {
        if (undo.isEmpty()) {
            toast("Nothing to undo");
            return;
        }
        Model m = Store.fromJson(undo.remove(undo.size() - 1));
        if (m == null) return;
        model = m;
        view.setModel(model, false);
        store.setCurrent(model);
        refreshStatus();
    }

    private void replace(Model m) {
        beforeEdit();
        model = m;
        view.setModel(model, true);
        store.setCurrent(model);
        showEditor();
    }

    @Override
    public void editJoint(final int j) {
        final Model.Joint jt = model.joints.get(j);
        LinearLayout box = Ui.column(this);
        final EditText x = numberField(jt.x);
        final EditText y = numberField(jt.y);
        final Spinner support = spinner(SUPPORTS, jt.support);
        Ui.add(box, Ui.text(this, "Across (m)", 13, Ui.DIM), 4);
        Ui.add(box, x, 0);
        Ui.add(box, Ui.text(this, "Up (m)", 13, Ui.DIM), 4);
        Ui.add(box, y, 0);
        Ui.add(box, support, 8);
        new AlertDialog.Builder(this)
                .setTitle("Joint " + (j + 1))
                .setView(wrap(box))
                .setPositiveButton("Apply", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        double nx = Math.max(-500, Math.min(500, parse(x, jt.x)));
                        double ny = Math.max(-500, Math.min(500, parse(y, jt.y)));
                        for (Model.Joint other : model.joints) {
                            if (other != jt && Math.abs(other.x - nx) < 1e-4 && Math.abs(other.y - ny) < 1e-4) {
                                toast("Another joint is already there");
                                return;
                            }
                        }
                        beforeEdit();
                        jt.x = nx;
                        jt.y = ny;
                        jt.support = support.getSelectedItemPosition();
                        changed();
                    }
                })
                .setNeutralButton("Load…", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { editLoad(j); }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    public void editLoad(int j) {
        final Model.Joint jt = model.joints.get(j);
        double mag = Math.hypot(jt.fx, jt.fy);
        int dir = 0;
        if (mag > 0) {
            double best = -2;
            for (int i = 0; i < VECTORS.length; i++) {
                double dot = (jt.fx * VECTORS[i][0] + jt.fy * VECTORS[i][1]) / mag;
                if (dot > best) {
                    best = dot;
                    dir = i;
                }
            }
        }
        LinearLayout box = Ui.column(this);
        final EditText amount = numberField(mag > 0 ? Math.round(mag * 1000) / 1000.0 : 5);
        final Spinner direction = spinner(DIRECTIONS, dir);
        Ui.add(box, Ui.text(this, "Force in kN (1 kN ≈ 100 kg)", 13, Ui.DIM), 4);
        Ui.add(box, amount, 0);
        Ui.add(box, direction, 8);
        new AlertDialog.Builder(this)
                .setTitle("Load on joint " + (j + 1))
                .setView(wrap(box))
                .setPositiveButton("Set", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        double v = Math.max(0, Math.min(100000, Math.abs(parse(amount, 0))));
                        double[] u = VECTORS[direction.getSelectedItemPosition()];
                        beforeEdit();
                        jt.fx = v * u[0];
                        jt.fy = v * u[1];
                        changed();
                    }
                })
                .setNeutralButton("Remove", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        beforeEdit();
                        jt.fx = 0;
                        jt.fy = 0;
                        changed();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    public void editMember(int i) {
        final Model.Member m = model.members.get(i);
        Solver.Result r = view.result();
        StringBuilder info = new StringBuilder();
        info.append(String.format(Locale.UK, "Length %.3f m\n", model.length(m)));
        if (r != null && r.ok) {
            info.append(String.format(Locale.UK, "Force %.2f kN %s\n", Math.abs(r.force[i]) / 1000, kind(r.force[i])));
            info.append(String.format(Locale.UK, "Using %.0f%% of safe limit\n", r.util[i] * 100));
        }
        info.append(String.format(Locale.UK, "Safe pull %.1f kN, safe push %.1f kN (%s)",
                Solver.tensionCapacity(model, i) / 1000, Solver.compressionCapacity(model, i) / 1000,
                Solver.bucklingGoverns(model, i) ? "limited by buckling" : "limited by crushing"));
        LinearLayout box = Ui.column(this);
        Ui.add(box, Ui.text(this, info.toString(), 14, Ui.TEXT), 4);
        final Spinner section = spinner(sectionNames(), m.section);
        Ui.add(box, section, 12);
        new AlertDialog.Builder(this)
                .setTitle("Member " + (i + 1))
                .setView(wrap(box))
                .setPositiveButton("Apply", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        beforeEdit();
                        m.section = section.getSelectedItemPosition();
                        changed();
                    }
                })
                .setNeutralButton("Use for all", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        setAllSections(section.getSelectedItemPosition());
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void setAllSections(int s) {
        beforeEdit();
        model.section = s;
        for (Model.Member m : model.members) m.section = s;
        changed();
    }

    private static String kind(double force) {
        return Math.abs(force) < 1 ? "(idle)" : force > 0 ? "tension" : "compression";
    }

    private static String[] sectionNames() {
        String[] out = new String[Model.SECTIONS.length];
        for (int i = 0; i < out.length; i++) out[i] = Model.SECTIONS[i].name;
        return out;
    }

    // ---------------------------------------------------------------- menus

    private void pickTemplate() {
        String[] items = new String[Presets.NAMES.length];
        for (int i = 0; i < items.length; i++) items[i] = Presets.NAMES[i] + "\n" + Presets.BLURBS[i];
        new AlertDialog.Builder(this)
                .setTitle("Start from a template")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        replace(Presets.make(which));
                        if (model.joints.isEmpty()) selectTool(TrussView.BEAM);
                        refreshStatus();
                    }
                })
                .show();
    }

    private void moreMenu() {
        final String[] items = {
                "Member material: " + Model.SECTIONS[model.section].name,
                "Safety factor: " + model.safety,
                "Grid snap: " + model.grid + " m",
                "Self weight: " + (model.selfWeight ? "included" : "ignored"),
                "Force labels: " + (store.labels() ? "shown" : "hidden"),
                "Rename design",
                "Share design code",
                "Import design code",
                "Save picture",
                "How it works"
        };
        new AlertDialog.Builder(this)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        view.stop();
                        refreshStatus();
                        switch (which) {
                            case 0: pickMaterial(); break;
                            case 1: pickSafety(); break;
                            case 2: pickGrid(); break;
                            case 3:
                                beforeEdit();
                                model.selfWeight = !model.selfWeight;
                                changed();
                                break;
                            case 4:
                                store.setLabels(!store.labels());
                                view.setLabels(store.labels());
                                break;
                            case 5: rename(); break;
                            case 6: share(Store.toCode(model)); break;
                            case 7: importCode(); break;
                            case 8: savePicture(); break;
                            default: showGuide(); break;
                        }
                    }
                })
                .show();
    }

    private void pickMaterial() {
        new AlertDialog.Builder(this)
                .setTitle("Material for all members")
                .setSingleChoiceItems(sectionNames(), model.section, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        d.dismiss();
                        setAllSections(which);
                    }
                })
                .show();
    }

    private void pickSafety() {
        final double[] values = {1.0, 1.5, 2.0, 3.0, 4.0};
        String[] names = {"1.0 (raw strength)", "1.5", "2.0", "3.0", "4.0"};
        new AlertDialog.Builder(this)
                .setTitle("Safety factor")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        beforeEdit();
                        model.safety = values[which];
                        changed();
                    }
                })
                .show();
    }

    private void pickGrid() {
        final double[] values = {0.05, 0.1, 0.2, 0.25, 0.5, 1.0};
        String[] names = {"5 cm", "10 cm", "20 cm", "25 cm", "50 cm", "1 m"};
        new AlertDialog.Builder(this)
                .setTitle("Snap joints to")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        model.grid = values[which];
                        changed();
                    }
                })
                .show();
    }

    private void rename() {
        final EditText input = new EditText(this);
        input.setText(model.name);
        input.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("Design name")
                .setView(wrap(input))
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String s = input.getText().toString().trim();
                        if (s.length() > 0) model.name = s;
                        changed();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void importCode() {
        final EditText input = new EditText(this);
        input.setHint("TRUSS1:…");
        input.setMaxLines(5);
        ClipboardManager clip = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clip != null && clip.hasPrimaryClip()) {
            ClipData data = clip.getPrimaryClip();
            if (data != null && data.getItemCount() > 0) {
                CharSequence s = data.getItemAt(0).getText();
                if (s != null && s.toString().contains("TRUSS1:")) input.setText(s);
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("Paste a design code")
                .setView(wrap(input))
                .setPositiveButton("Import", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Model m = Store.fromCode(input.getText().toString());
                        if (m == null) toast("That isn't a valid design code");
                        else replace(m);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void share(String text) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(i, "Share"));
    }

    private void savePicture() {
        if (Build.VERSION.SDK_INT < 29) {
            toast("Saving pictures needs Android 10 or newer");
            return;
        }
        if (view.getWidth() == 0 || view.getHeight() == 0) return;
        Bitmap bmp = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bmp));
        try {
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, "truss-" + System.currentTimeMillis() + ".png");
            v.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/TrussLab");
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new IllegalStateException("no uri");
            OutputStream out = getContentResolver().openOutputStream(uri);
            if (out == null) throw new IllegalStateException("no stream");
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            toast("Saved to Pictures/TrussLab");
        } catch (Exception e) {
            toast("Couldn't save the picture");
        }
    }

    // ---------------------------------------------------------------- screens

    private void showEditor() {
        if (!onEditor) setContentView(editor);
        onEditor = true;
        view.invalidate();
        refreshStatus();
    }

    private LinearLayout page(String heading) {
        view.stop();
        onEditor = false;
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        LinearLayout box = Ui.column(this);
        int pad = Ui.dp(this, 14);
        box.setPadding(pad, pad, pad, pad);
        scroll.addView(box);
        TextView back = Ui.button(this, "← Back to drawing", new View.OnClickListener() {
            @Override public void onClick(View v) { showEditor(); }
        });
        back.setGravity(Gravity.CENTER);
        Ui.add(box, back, 0);
        Ui.add(box, Ui.text(this, heading, 22, Ui.TEXT), 12);
        setContentView(scroll);
        return box;
    }

    private void showReport() {
        LinearLayout box = page(model.name);
        final Solver.Result r = view.result();
        if (r == null || !r.ok) {
            Ui.card(box, model.members.isEmpty() ? "Nothing to report yet: draw some members."
                    : "The structure is unstable, so forces can't be worked out. Fix the ringed joints first.");
            return;
        }
        final StringBuilder out = new StringBuilder("Truss Lab: " + model.name + "\n\n");
        Solver.Capacity cap = Solver.capacity(model, null);
        String summary = String.format(Locale.UK,
                "%d joints, %d members\nMass %.1f kg\nApplied loads %.1f kN\nHardest worked: member %d at %.0f%% (safety factor %.1f)\nBiggest deflection %.1f mm",
                model.joints.size(), model.members.size(), model.mass(), model.totalLoad(),
                r.worst + 1, r.maxUtil * 100, model.safety, r.maxDisp * 1000);
        if (cap.member >= 0 && cap.factor < 100000) {
            summary += String.format(Locale.UK, "\nSafe up to ×%.2f the applied loads (%.1f kN); member %d goes first",
                    cap.factor, cap.factor * model.totalLoad(), cap.member + 1);
            if (model.mass() > 0) {
                summary += String.format(Locale.UK, "\nCarries %.0f× its own weight",
                        cap.factor * model.totalLoad() * 1000 / Solver.G / model.mass());
            }
        }
        Ui.card(box, summary);
        out.append(summary).append('\n');

        ArrayList<Integer> deck = Solver.deck(model);
        if (deck.size() >= 2) {
            Solver.Envelope env = Solver.envelope(model, deck, model.cart);
            if (env.ok && env.worst >= 0) {
                String s = String.format(Locale.UK,
                        "With a %.1f kN vehicle crossing (on top of the loads), member %d peaks at %.0f%% when it is %.0f%% of the way over.",
                        model.cart, env.worst + 1, env.maxUtil * 100, env.at * 100);
                Ui.heading(box, "Moving load");
                Ui.card(box, s);
                out.append('\n').append(s).append('\n');
            }
        }

        int[] red = Solver.redundancy(model);
        int[] count = new int[3];
        for (int v : red) count[v]++;
        Ui.heading(box, "If one member failed");
        String robust = String.format(Locale.UK,
                "%d would bring it down\n%d would leave others overloaded\n%d it could do without",
                count[Solver.COLLAPSES], count[Solver.OVERLOADS], count[Solver.SPARE]);
        Ui.card(box, robust);
        out.append("\nIf one member failed:\n").append(robust).append('\n');

        Ui.heading(box, "Members (tap to find)");
        out.append("\nMembers:\n");
        String[] fate = {"spare", "others overload", "collapse"};
        for (int i = 0; i < model.members.size(); i++) {
            Model.Member m = model.members.get(i);
            String line = String.format(Locale.UK, "%d.  %.2f m   %.2f kN %s   %.0f%%",
                    i + 1, model.length(m), Math.abs(r.force[i]) / 1000, kind(r.force[i]), r.util[i] * 100);
            out.append(line).append('\n');
            TextView t = Ui.card(box, line + "\n" + Model.SECTIONS[m.section].name + " · if lost: " + fate[red[i]]);
            t.setTextColor(r.util[i] > 1 ? 0xffffeb3b : Math.abs(r.force[i]) < 1 ? Ui.DIM
                    : r.force[i] > 0 ? 0xff81d4fa : 0xffffab91);
            final int index = i;
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    view.selected = index;
                    showEditor();
                }
            });
        }

        Ui.heading(box, "Support reactions");
        StringBuilder react = new StringBuilder();
        for (int j = 0; j < model.joints.size(); j++) {
            Model.Joint jt = model.joints.get(j);
            if (jt.support == Model.FREE) continue;
            react.append(String.format(Locale.UK, "At (%.2f, %.2f):  %.2f kN %s,  %.2f kN %s\n",
                    jt.x, jt.y, Math.abs(r.ry[j]) / 1000, r.ry[j] >= 0 ? "up" : "down",
                    Math.abs(r.rx[j]) / 1000, r.rx[j] >= 0 ? "right" : "left"));
        }
        Ui.card(box, react.toString().trim());
        out.append("\nReactions:\n").append(react);

        Ui.heading(box, "Cut list (centre to centre)");
        LinkedHashMap<String, Integer> cuts = new LinkedHashMap<>();
        for (Model.Member m : model.members) {
            String key = String.format(Locale.UK, "%.3f m  %s", model.length(m), Model.SECTIONS[m.section].name);
            Integer n = cuts.get(key);
            cuts.put(key, n == null ? 1 : n + 1);
        }
        StringBuilder list = new StringBuilder();
        for (Map.Entry<String, Integer> e : cuts.entrySet()) {
            list.append(e.getValue()).append(" × ").append(e.getKey()).append('\n');
        }
        Ui.card(box, list.toString().trim());
        out.append("\nCut list:\n").append(list);

        Ui.add(box, Ui.button(this, "Share report", new View.OnClickListener() {
            @Override public void onClick(View v) { share(out.toString()); }
        }), 16);
        Ui.card(box, "Estimates for learning and model making. Joints are treated as frictionless pins and the "
                + "connections, wind, snow and bending are not checked. Get anything people stand under designed properly.");
    }

    private void showLibrary() {
        LinearLayout box = page("Saved designs");
        final ArrayList<Model> list = store.library();
        Ui.add(box, Ui.button(this, "Save current: " + model.name, new View.OnClickListener() {
            @Override public void onClick(View v) {
                Model copy = Store.fromJson(Store.toJson(model));
                if (copy == null) return;
                int at = -1;
                for (int i = 0; i < list.size(); i++) {
                    if (list.get(i).name.equals(copy.name)) at = i;
                }
                if (at >= 0) list.set(at, copy);
                else list.add(0, copy);
                store.setLibrary(list);
                toast(at >= 0 ? "Updated" : "Saved");
                showLibrary();
            }
        }), 10);
        if (list.isEmpty()) {
            Ui.card(box, "Nothing saved yet. Designs with the same name replace each other, so rename "
                    + "(under More) to keep variations side by side and compare them.");
        }
        for (final Model m : list) {
            Solver.Result r = Solver.solve(m);
            Solver.Capacity cap = Solver.capacity(m, null);
            String info = m.name + String.format(Locale.UK, "\n%d members · %.1f kg", m.members.size(), m.mass());
            if (!r.ok) info += " · unstable";
            else if (cap.member >= 0 && cap.factor < 100000) {
                info += String.format(Locale.UK, " · safe load %.1f kN", cap.factor * m.totalLoad());
            }
            Ui.card(box, info);
            Ui.add(box, Ui.row(this,
                    Ui.button(this, "Open", new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            Model copy = Store.fromJson(Store.toJson(m));
                            if (copy != null) replace(copy);
                        }
                    }),
                    Ui.button(this, "Delete", new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("Delete " + m.name + "?")
                                    .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                                        @Override public void onClick(DialogInterface d, int w) {
                                            list.remove(m);
                                            store.setLibrary(list);
                                            showLibrary();
                                        }
                                    })
                                    .setNegativeButton("Keep", null)
                                    .show();
                        }
                    })), 2);
        }
    }

    private void showGuide() {
        LinearLayout box = page("How it works");
        Ui.heading(box, "Drawing");
        Ui.card(box, "Beam draws members. Support fixes joints to the ground or a wall. Load pushes on a joint. "
                + "Pinch to zoom and drag with two fingers to pan.");
        Ui.heading(box, "Reading the colours");
        Ui.card(box, "Blue members are being pulled (tension). Orange ones are being squashed (compression). "
                + "Stronger colour means closer to the limit; yellow is over it. Numbers are in kN, and 1 kN is roughly 100 kg.");
        Ui.heading(box, "Why triangles");
        Ui.card(box, "Every joint here is a free hinge. A square of four members folds flat, but a triangle can't "
                + "change shape without stretching a side. Add one diagonal to the square and it holds.");
        Ui.heading(box, "Buckling");
        Ui.card(box, "A long thin member in compression bows sideways long before the material crushes. Doubling its "
                + "length cuts the buckling load to a quarter, so keep compression members short or chunky.");
        Ui.heading(box, "Things to try");
        Ui.card(box, "• Compare the Pratt and Howe bridges: which diagonals change colour?\n"
                + "• Drive across a bridge with Bend on.\n"
                + "• Break a roof, then double up the member that failed with a bigger size.\n"
                + "• Add a second diagonal to a panel and check 'If one member failed' in the report.\n"
                + "• Try to carry the same load with less mass.");
    }

    // ---------------------------------------------------------------- helpers

    private View wrap(View v) {
        ScrollView s = new ScrollView(this);
        int pad = Ui.dp(this, 20);
        s.setPadding(pad, Ui.dp(this, 6), pad, 0);
        s.addView(v);
        return s;
    }

    private EditText numberField(double value) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        String s = String.format(Locale.US, "%.3f", value);
        s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        e.setText(s);
        e.setSelectAllOnFocus(true);
        return e;
    }

    private static double parse(EditText e, double fallback) {
        try {
            double v = Double.parseDouble(e.getText().toString().trim().replace(',', '.'));
            return Double.isNaN(v) || Double.isInfinite(v) ? fallback : v;
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private Spinner spinner(String[] items, int selected) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        s.setSelection(selected);
        return s;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
