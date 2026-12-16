package com.dailyapps.cipherbench;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

public class MainActivity extends Activity {
    private static final String[] TABS = {"Crack", "Make", "Analyse", "Cases"};
    private static final String SAMPLE = "Wkh vhfrqg foxh lv klgghq xqghu wkh ehqfk idflqj wkh srqg. Frxqw whq sdfhv qruwk iurp wkh jdwh.";

    private final Button[] tabs = new Button[TABS.length];
    private final MorsePlayer morse = new MorsePlayer();
    private SharedPreferences prefs;
    private LinearLayout body;
    private ScrollView scroll;
    private int tab;
    private int job; // bumps whenever a running solve becomes stale
    private boolean solving, editing;
    private List<Solver.Result> results;
    private String solved = "";

    private String input, plain, key;
    private int cipher;
    private boolean decoding;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("bench", MODE_PRIVATE);
        input = prefs.getString("input", "");
        plain = prefs.getString("plain", "Meet me at the old windmill after sunset.");
        key = prefs.getString("key", "3");
        cipher = Math.max(0, Math.min(Ciphers.NAMES.length - 1, prefs.getInt("cipher", 0)));
        decoding = prefs.getBoolean("decoding", false);
        takeShared(getIntent());

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        root.setFitsSystemWindows(true);
        TextView title = Ui.text(this, "CIPHER BENCH", 20, Ui.BRASS);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        title.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), 0, Ui.dp(this, 8));
        root.addView(title);
        for (int i = 0; i < TABS.length; i++) {
            final int index = i;
            tabs[i] = Ui.button(this, TABS[i], false, new View.OnClickListener() {
                @Override public void onClick(View v) { show(index); }
            });
        }
        root.addView(Ui.buttons(this, tabs));
        scroll = new ScrollView(this);
        body = Ui.column(this);
        int pad = Ui.dp(this, 14);
        body.setPadding(pad, pad / 2, pad, pad * 3);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        show(0);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (takeShared(intent)) show(0);
    }

    private boolean takeShared(Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return false;
        CharSequence s = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (s == null) return false;
        input = s.toString();
        results = null;
        job++;
        solving = false;
        return true;
    }

    @Override
    protected void onPause() {
        super.onPause();
        morse.stop();
        prefs.edit().putString("input", input).putString("plain", plain).putString("key", key)
                .putInt("cipher", cipher).putBoolean("decoding", decoding).apply();
    }

    @Override
    public void onBackPressed() {
        if (editing) show(0);
        else if (tab != 0) show(0);
        else super.onBackPressed();
    }

    private void show(int which) {
        tab = which;
        editing = false;
        morse.stop();
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setBackground(Ui.round(this, i == tab ? Ui.BRASS : Ui.FIELD));
            tabs[i].setTextColor(i == tab ? Ui.BG : Ui.TEXT);
        }
        body.removeAllViews();
        if (tab == 0) crack();
        else if (tab == 1) make();
        else if (tab == 2) analyse();
        else cases();
        scroll.scrollTo(0, 0);
    }

    private void add(View v) { body.addView(v, Ui.full(this)); }

    private abstract static class Watch implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
        @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
    }

    // ---------- Crack ----------

    private void crack() {
        add(Ui.text(this, "Paste a mystery message. Every method is tried and the most readable answers come first. Works offline, English only.", 14, Ui.MUTED));
        final EditText in = Ui.field(this, "Coded message", input, 4);
        in.addTextChangedListener(new Watch() {
            @Override public void afterTextChanged(Editable e) { input = e.toString(); }
        });
        add(in);
        add(Ui.buttons(this,
                Ui.button(this, "Paste", false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        ClipboardManager m = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        ClipData d = m.getPrimaryClip();
                        if (d != null && d.getItemCount() > 0) in.setText(d.getItemAt(0).coerceToText(MainActivity.this));
                    }
                }),
                Ui.button(this, "Example", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { in.setText(SAMPLE); }
                }),
                Ui.button(this, "Clear", false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        in.setText("");
                        results = null;
                        show(0);
                    }
                })));
        add(Ui.button(this, solving ? "Working..." : "Crack it", true, new View.OnClickListener() {
            @Override public void onClick(View v) { startSolve(); }
        }));
        if (solving) add(new ProgressBar(this));
        if (results == null) return;
        if (results.isEmpty()) add(Ui.text(this, "Nothing to work with yet.", 15, Ui.TEXT));
        for (int i = 0; i < results.size(); i++) add(resultCard(results.get(i), i == 0));
    }

    private void startSolve() {
        if (solving) return;
        if (input.trim().length() == 0) {
            toast("Type or paste a message first");
            return;
        }
        solving = true;
        results = null;
        final int mine = ++job;
        final String text = input;
        show(0);
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Solver.Result> found = Solver.solve(text);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (mine != job || isFinishing()) return;
                        solving = false;
                        results = found;
                        solved = text;
                        if (tab == 0 && !editing) show(0);
                    }
                });
            }
        }).start();
    }

    private static String readable(String text) {
        String t = text.trim();
        boolean unbroken = t.length() > 14 && t.indexOf(' ') < 0;
        return unbroken ? Lang.segment(t, null).toUpperCase(java.util.Locale.US) : text;
    }

    private View resultCard(final Solver.Result r, final boolean best) {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, (best ? "BEST GUESS  |  " : "") + r.method + (r.key.length() > 0 ? ", " + r.key : "")
                + "  |  " + r.confidence() + "% English-like", 13, best ? Ui.BRASS : Ui.MUTED));
        TextView t = Ui.text(this, readable(r.text), best ? 18 : 15, Ui.TEXT);
        t.setTypeface(Typeface.MONOSPACE);
        if (!best) t.setMaxLines(3);
        card.addView(t, Ui.full(this));
        Button copy = Ui.button(this, "Copy", false, new View.OnClickListener() {
            @Override public void onClick(View v) { copy(readable(r.text)); }
        });
        Button save = Ui.button(this, "Save case", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                saveCase(solved, readable(r.text), r.method + (r.key.length() > 0 ? ", " + r.key : ""));
            }
        });
        if (r.alphabet == null) {
            card.addView(Ui.buttons(this, copy, save));
        } else {
            card.addView(Ui.buttons(this, copy, save, Ui.button(this, "Edit key", true, new View.OnClickListener() {
                @Override public void onClick(View v) { editKey(solved, r.alphabet); }
            })));
        }
        return card;
    }

    private void editKey(final String text, String alphabet) {
        editing = true;
        body.removeAllViews();
        final KeyEditor editor = new KeyEditor(this, text, alphabet);
        add(editor.view());
        add(Ui.buttons(this,
                Ui.button(this, "Back", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { show(0); }
                }),
                Ui.button(this, "Save case", true, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        saveCase(text, editor.reading(), "Substitution " + editor.alphabet());
                    }
                })));
        scroll.scrollTo(0, 0);
    }

    // ---------- Make ----------

    private void make() {
        add(Ui.heading(this, "CIPHER"));
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, Ciphers.NAMES);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(cipher);
        spinner.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.BRASS));
        spinner.setMinimumHeight(Ui.dp(this, 48));
        add(spinner);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (pos != cipher) {
                    cipher = pos;
                    key = pos == 0 ? "3" : pos == 4 ? "5,8" : pos == 6 ? "3" : "LANTERN";
                    show(1);
                }
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        add(Ui.buttons(this, mode("Encode", false), mode("Decode", true)));

        final boolean needsKey = !Ciphers.KEY_HINTS[cipher].startsWith("No key");
        final EditText keyField = Ui.field(this, Ciphers.KEY_HINTS[cipher], key, 1);
        final EditText in = Ui.field(this, decoding ? "Coded text" : "Your message", plain, 3);
        final TextView out = Ui.text(this, "", 18, Ui.TEXT);
        out.setTypeface(Typeface.MONOSPACE);
        out.setTextIsSelectable(true);
        final Runnable update = new Runnable() {
            @Override public void run() { out.setText(Ciphers.apply(cipher, plain, key, decoding)); }
        };
        if (needsKey) {
            add(Ui.heading(this, "KEY: " + Ciphers.KEY_HINTS[cipher]));
            add(keyField);
        }
        if (cipher == 0) {
            WheelView wheel = new WheelView(this);
            try {
                wheel.setShift(Integer.parseInt(key.trim()));
            } catch (NumberFormatException e) {
                wheel.setShift(3);
            }
            wheel.setListener(new WheelView.Listener() {
                @Override public void onShift(int s) { keyField.setText(String.valueOf(s)); }
            });
            add(wheel);
        }
        add(Ui.heading(this, decoding ? "CODED TEXT" : "MESSAGE"));
        add(in);
        add(Ui.heading(this, "RESULT"));
        LinearLayout card = Ui.card(this);
        card.addView(out);
        add(card);
        keyField.addTextChangedListener(new Watch() {
            @Override public void afterTextChanged(Editable e) { key = e.toString(); update.run(); }
        });
        in.addTextChangedListener(new Watch() {
            @Override public void afterTextChanged(Editable e) { plain = e.toString(); update.run(); }
        });
        update.run();
        add(Ui.buttons(this,
                Ui.button(this, "Copy", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { copy(out.getText().toString()); }
                }),
                Ui.button(this, "Share", true, new View.OnClickListener() {
                    @Override public void onClick(View v) { share(out.getText().toString()); }
                }),
                Ui.button(this, "Try cracking", false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        input = out.getText().toString();
                        results = null;
                        job++;
                        solving = false;
                        show(0);
                        startSolve();
                    }
                })));
        if (cipher == 9) {
            add(Ui.buttons(this,
                    Ui.button(this, "Play Morse", false, new View.OnClickListener() {
                        @Override public void onClick(View v) { morse.play(decoding ? plain : out.getText().toString()); }
                    }),
                    Ui.button(this, "Stop", false, new View.OnClickListener() {
                        @Override public void onClick(View v) { morse.stop(); }
                    })));
        }
    }

    private Button mode(String label, final boolean decode) {
        return Ui.button(this, label, decoding == decode, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (decoding == decode) return;
                String converted = Ciphers.apply(cipher, plain, key, decoding);
                decoding = decode;
                plain = converted; // carry the result across so it can be checked
                show(1);
            }
        });
    }

    // ---------- Analyse ----------

    private void analyse() {
        add(Ui.text(this, "Statistics for the message on the Crack tab.", 14, Ui.MUTED));
        LinearLayout verdict = Ui.card(this);
        verdict.addView(Ui.text(this, Analysis.guess(input), 17, Ui.TEXT));
        add(verdict);
        if (Ciphers.letters(input).length() == 0) return;
        add(Ui.heading(this, "LETTER FREQUENCY"));
        add(new FreqView(this, Analysis.counts(input)));
        section("INDEX OF COINCIDENCE", String.format(java.util.Locale.US,
                "%.4f   (English 0.067, random 0.038)\n%d letters", Analysis.coincidence(input),
                Ciphers.letters(input).length()));
        section("COMMON PAIRS", Analysis.top(input, 2));
        section("COMMON TRIPLES", Analysis.top(input, 3));
        section("REPEATS (KASISKI TEST)", Analysis.kasiski(input));
    }

    private void section(String heading, String value) {
        add(Ui.heading(this, heading));
        TextView t = Ui.text(this, value, 15, Ui.TEXT);
        t.setTypeface(Typeface.MONOSPACE);
        add(t);
    }

    // ---------- Cases ----------

    private JSONArray loadCases() {
        try {
            return new JSONArray(prefs.getString("cases", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private void saveCase(String coded, String reading, String method) {
        try {
            JSONObject o = new JSONObject();
            o.put("coded", coded);
            o.put("plain", reading);
            o.put("method", method);
            o.put("time", System.currentTimeMillis());
            prefs.edit().putString("cases", loadCases().put(o).toString()).apply();
            toast("Saved to Cases");
        } catch (JSONException e) {
            toast("Could not save");
        }
    }

    private void cases() {
        final JSONArray all = loadCases();
        if (all.length() == 0) {
            add(Ui.text(this, "Solved messages you save appear here, newest first. Handy for keeping every clue of a trail together.", 15, Ui.MUTED));
            return;
        }
        add(Ui.button(this, "Share the whole case file", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                StringBuilder b = new StringBuilder();
                for (int i = 0; i < all.length(); i++) b.append(describe(all.optJSONObject(i))).append("\n\n");
                share(b.toString().trim());
            }
        }));
        for (int i = all.length() - 1; i >= 0; i--) {
            final JSONObject o = all.optJSONObject(i);
            if (o == null) continue;
            final int index = i;
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, o.optString("method") + "  |  "
                    + java.text.DateFormat.getDateInstance().format(new java.util.Date(o.optLong("time"))), 13, Ui.BRASS));
            TextView t = Ui.text(this, o.optString("plain"), 16, Ui.TEXT);
            t.setTypeface(Typeface.MONOSPACE);
            card.addView(t, Ui.full(this));
            card.addView(Ui.buttons(this,
                    Ui.button(this, "Reopen", false, new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            input = o.optString("coded");
                            results = null;
                            job++;
                            solving = false;
                            show(0);
                        }
                    }),
                    Ui.button(this, "Share", false, new View.OnClickListener() {
                        @Override public void onClick(View v) { share(describe(o)); }
                    }),
                    Ui.button(this, "Delete", false, new View.OnClickListener() {
                        @Override public void onClick(View v) { confirmDelete(index); }
                    })));
            add(card);
        }
    }

    private void confirmDelete(final int index) {
        new AlertDialog.Builder(this)
                .setMessage("Delete this case?")
                .setNegativeButton("Keep", null)
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        JSONArray all = loadCases();
                        all.remove(index);
                        prefs.edit().putString("cases", all.toString()).apply();
                        show(3);
                    }
                }).show();
    }

    private static String describe(JSONObject o) {
        if (o == null) return "";
        return "Coded: " + o.optString("coded") + "\nSolved (" + o.optString("method") + "): " + o.optString("plain");
    }

    private void copy(String s) {
        ClipboardManager m = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        m.setPrimaryClip(ClipData.newPlainText("cipher", s));
        toast("Copied");
    }

    private void share(String s) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, s);
        startActivity(Intent.createChooser(i, "Share"));
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
