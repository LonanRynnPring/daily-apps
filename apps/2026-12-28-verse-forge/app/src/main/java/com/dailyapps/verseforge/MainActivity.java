package com.dailyapps.verseforge;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public class MainActivity extends Activity {
    static final int PAPER = Color.parseColor("#FAF6EC");
    static final int INK = Color.parseColor("#2B2A33");
    static final int ACCENT = Color.parseColor("#6B3FA0");
    static final int GREEN = Color.parseColor("#2E7D32");
    static final int AMBER = Color.parseColor("#B26A00");
    static final int RED = Color.parseColor("#C62828");
    static final int GREY = Color.parseColor("#8A8794");
    static final int CARD = Color.parseColor("#FFFFFF");

    static final String[] SUBJECTS = {
        "a lighthouse keeper", "the last bus home", "a kitchen at 3 a.m.", "your grandmother's hands",
        "a river in flood", "an empty playground", "the smell of rain", "a borrowed coat", "a city at dawn",
        "a library after closing", "a broken clock", "the first snow", "a train that never arrives",
        "a garden gone wild", "a message you never sent", "the moon over a car park", "a tide pool",
        "an orchard in winter", "a stranger's laugh", "a lost glove", "static between radio stations",
        "the sea at midnight", "a house being sold", "a hill you used to climb"
    };
    static final String[] WORDS = {
        "ember", "salt", "thread", "lantern", "hollow", "tide", "amber", "rust", "orchard", "thunder",
        "paper", "ivory", "ladder", "feather", "harbour", "velvet", "echo", "marrow", "meadow", "copper"
    };
    static final String[] TWISTS = {
        "Use no adjectives in the first line.", "Make the last line a question.",
        "Address someone directly.", "Include a colour but never name it plainly.",
        "Let one line be a single word.", "Begin in the middle of an action.",
        "Use exactly one metaphor.", "Write it in the present tense.",
        "End on an image, not an idea.", "Include a sound and a smell.",
        "Repeat one line twice.", "Write it as a letter."
    };

    SharedPreferences sp;
    FrameLayout content;
    ScrollView writeView, rhymeView, libView;
    LinearLayout libList;
    TextView[] tabButtons = new TextView[3];
    EditText title, body, rhymeInput;
    Spinner formSpin;
    TextView formInfo, analysis, stats, rhymeOut;
    long currentId = 0;
    int formIndex = 0;
    boolean loading = false;
    Random rnd = new Random();
    List<String> bank;

    int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("verseforge", MODE_PRIVATE);
        bank = WordBank.all();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(PAPER);

        TextView header = new TextView(this);
        header.setText("Verse Forge");
        header.setTextColor(Color.WHITE);
        header.setTextSize(20);
        header.setTypeface(Typeface.SERIF, Typeface.BOLD);
        header.setBackgroundColor(ACCENT);
        header.setPadding(dp(16), dp(14), dp(16), dp(14));
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Color.parseColor("#EFE8D8"));
        String[] names = {"Write", "Rhymes", "Library"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(names[i]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(15);
            t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            t.setPadding(0, dp(16), 0, dp(16));
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    showTab(idx);
                }
            });
            tabButtons[i] = t;
            bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);

        buildWrite();
        buildRhymes();
        buildLibrary();
        content.addView(writeView);
        content.addView(rhymeView);
        content.addView(libView);
        restoreDraft();
        showTab(0);
    }

    // ---------- UI helpers ----------

    TextView button(String text, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.WHITE);
        t.setTextSize(14);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(10));
        t.setBackground(g);
        return t;
    }

    LinearLayout.LayoutParams lp(int w, int h, int l, int t, int r, int bt) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(l), dp(t), dp(r), dp(bt));
        return p;
    }

    LinearLayout page() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(14), dp(12), dp(14), dp(24));
        return l;
    }

    void showTab(int i) {
        writeView.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        rhymeView.setVisibility(i == 1 ? View.VISIBLE : View.GONE);
        libView.setVisibility(i == 2 ? View.VISIBLE : View.GONE);
        for (int k = 0; k < 3; k++) {
            tabButtons[k].setTextColor(k == i ? ACCENT : GREY);
        }
        if (i == 2) refreshLibrary();
        if (i != 0 && body != null) {
            android.view.inputmethod.InputMethodManager im =
                (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (im != null && getCurrentFocus() != null) im.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        }
    }

    // ---------- Write tab ----------

    void buildWrite() {
        writeView = new ScrollView(this);
        writeView.setFillViewport(true);
        LinearLayout p = page();
        writeView.addView(p);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        formSpin = new Spinner(this);
        formSpin.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, Forms.names()));
        row.addView(formSpin, new LinearLayout.LayoutParams(0, dp(48), 1f));
        TextView prompt = button("Prompt", ACCENT);
        prompt.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showPrompt();
            }
        });
        row.addView(prompt, lp(-2, -2, 8, 0, 0, 0));
        p.addView(row, new LinearLayout.LayoutParams(-1, -2));

        formInfo = new TextView(this);
        formInfo.setTextColor(GREY);
        formInfo.setTextSize(13);
        p.addView(formInfo, lp(-1, -2, 2, 2, 2, 8));

        title = new EditText(this);
        title.setHint("Title");
        title.setSingleLine(true);
        title.setTextColor(INK);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        title.setTextSize(20);
        title.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        p.addView(title, new LinearLayout.LayoutParams(-1, -2));

        body = new EditText(this);
        body.setHint("Write here, one line of verse per line.\nA blank line starts a new stanza.");
        body.setMinLines(8);
        body.setGravity(Gravity.TOP | Gravity.START);
        body.setTextColor(INK);
        body.setTypeface(Typeface.SERIF);
        body.setTextSize(18);
        body.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        body.setLineSpacing(0, 1.15f);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setStroke(dp(1), Color.parseColor("#DDD5C2"));
        bg.setCornerRadius(dp(10));
        body.setBackground(bg);
        body.setPadding(dp(12), dp(12), dp(12), dp(12));
        p.addView(body, lp(-1, -2, 0, 8, 0, 8));

        analysis = new TextView(this);
        analysis.setTypeface(Typeface.MONOSPACE);
        analysis.setTextSize(13);
        analysis.setTextColor(INK);
        analysis.setLineSpacing(0, 1.2f);
        p.addView(analysis, new LinearLayout.LayoutParams(-1, -2));

        stats = new TextView(this);
        stats.setTextSize(13);
        stats.setTextColor(GREY);
        p.addView(stats, lp(-1, -2, 0, 8, 0, 8));

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        TextView save = button("Save", GREEN);
        TextView share = button("Share", ACCENT);
        TextView fresh = button("New", GREY);
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                savePoem();
            }
        });
        share.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                sharePoem(title.getText().toString(), formIndex, body.getText().toString());
            }
        });
        fresh.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                newPoem();
            }
        });
        btns.addView(save, lp(0, -2, 0, 0, 6, 0));
        ((LinearLayout.LayoutParams) save.getLayoutParams()).weight = 1;
        btns.addView(share, lp(0, -2, 0, 0, 6, 0));
        ((LinearLayout.LayoutParams) share.getLayoutParams()).weight = 1;
        btns.addView(fresh, lp(0, -2, 0, 0, 0, 0));
        ((LinearLayout.LayoutParams) fresh.getLayoutParams()).weight = 1;
        p.addView(btns, new LinearLayout.LayoutParams(-1, -2));

        formSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                formIndex = pos;
                analyze();
                saveDraft();
            }

            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        TextWatcher w = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable e) {
                if (loading) return;
                analyze();
                saveDraft();
            }
        };
        body.addTextChangedListener(w);
        title.addTextChangedListener(w);
    }

    void saveDraft() {
        sp.edit().putString("draftTitle", title.getText().toString())
            .putString("draftBody", body.getText().toString())
            .putInt("draftForm", formIndex)
            .putLong("draftId", currentId).apply();
    }

    void restoreDraft() {
        loading = true;
        title.setText(sp.getString("draftTitle", ""));
        body.setText(sp.getString("draftBody", ""));
        formIndex = Math.max(0, Math.min(Forms.ALL.length - 1, sp.getInt("draftForm", 0)));
        currentId = sp.getLong("draftId", 0);
        formSpin.setSelection(formIndex);
        loading = false;
        analyze();
    }

    void loadPoem(String t, int form, String text, long id) {
        loading = true;
        title.setText(t);
        body.setText(text);
        formIndex = Math.max(0, Math.min(Forms.ALL.length - 1, form));
        formSpin.setSelection(formIndex);
        currentId = id;
        loading = false;
        analyze();
        saveDraft();
    }

    void newPoem() {
        if (body.getText().toString().trim().length() > 0 && currentId == 0) {
            new AlertDialog.Builder(this)
                .setTitle("Start a new poem?")
                .setMessage("This draft is not saved to the library yet.")
                .setPositiveButton("Discard draft", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        loadPoem("", formIndex, "", 0);
                    }
                })
                .setNegativeButton("Keep editing", null)
                .show();
        } else {
            loadPoem("", formIndex, "", 0);
        }
    }

    void analyze() {
        Forms.Form f = Forms.ALL[formIndex];
        formInfo.setText(f.info);
        String text = body.getText().toString();
        String[] raw = text.split("\n", -1);
        List<String> lines = new ArrayList<String>();
        for (String s : raw) {
            if (s.trim().length() > 0) lines.add(s.trim());
        }
        SpannableStringBuilder sb = new SpannableStringBuilder();
        int n = lines.size();
        if (n == 0) {
            append(sb, f.lines > 0 ? "Waiting for line 1 of " + f.lines + "." : "Start writing to see syllables and rhymes.", GREY, false);
            analysis.setText(sb);
            stats.setText("");
            return;
        }
        String[] keys = new String[n];
        for (int i = 0; i < n; i++) keys[i] = Verse.rhymeKey(Verse.lastWord(lines.get(i)));

        // rhyme letters
        String[] letters = new String[n];
        int[] mark = new int[n]; // 0 neutral, 1 ok, 2 bad
        if (f.scheme.length() > 0) {
            Map<Character, String> first = new HashMap<Character, String>();
            Map<Character, Integer> count = new HashMap<Character, Integer>();
            for (int i = 0; i < f.scheme.length(); i++) {
                char c = f.scheme.charAt(i);
                Integer cc = count.get(c);
                count.put(c, cc == null ? 1 : cc + 1);
            }
            for (int i = 0; i < n; i++) {
                if (i >= f.scheme.length()) {
                    letters[i] = "?";
                    mark[i] = 0;
                    continue;
                }
                char c = f.scheme.charAt(i);
                letters[i] = String.valueOf(c);
                if (count.get(c) == 1) {
                    mark[i] = 0;
                } else if (!first.containsKey(c)) {
                    first.put(c, keys[i]);
                    mark[i] = 0;
                } else {
                    mark[i] = first.get(c).equals(keys[i]) ? 1 : 2;
                }
            }
        } else {
            List<String> seen = new ArrayList<String>();
            for (int i = 0; i < n; i++) {
                int others = 0;
                for (int j = 0; j < n; j++) if (j != i && keys[j].equals(keys[i]) && keys[i].length() > 0) others++;
                if (others == 0) {
                    letters[i] = "-";
                    mark[i] = 0;
                } else {
                    int idx = seen.indexOf(keys[i]);
                    if (idx < 0) {
                        seen.add(keys[i]);
                        idx = seen.size() - 1;
                    }
                    letters[i] = String.valueOf((char) ('A' + (idx % 26)));
                    mark[i] = 1;
                }
            }
        }

        int totalSyl = 0;
        int totalWords = 0;
        Map<String, Integer> freq = new HashMap<String, Integer>();
        for (int i = 0; i < n; i++) {
            String line = lines.get(i);
            int syl = Verse.lineSyllables(line);
            totalSyl += syl;
            for (String wd : Verse.words(line)) {
                totalWords++;
                String cw = Verse.clean(wd);
                if (cw.length() > 3) {
                    Integer c0 = freq.get(cw);
                    freq.put(cw, c0 == null ? 1 : c0 + 1);
                }
            }
            int target = (f.lines > 0 && i >= f.lines) ? 0 : f.target(i);
            String lead = String.format(Locale.US, "%2d  ", i + 1);
            append(sb, lead, GREY, false);
            String sylText;
            int sylColor;
            if (target > 0) {
                sylText = String.format(Locale.US, "%2d/%-2d ", syl, target);
                int d = Math.abs(syl - target);
                sylColor = d == 0 ? GREEN : (d == 1 ? AMBER : RED);
                append(sb, sylText, sylColor, true);
                append(sb, d == 0 ? "\u2713 " : (syl > target ? "\u25B2 " : "\u25BC "), sylColor, true);
            } else {
                append(sb, String.format(Locale.US, "%2d    ", syl), INK, false);
                append(sb, "  ", INK, false);
            }
            int rc = mark[i] == 1 ? GREEN : (mark[i] == 2 ? RED : GREY);
            String rm = mark[i] == 1 ? "\u2713" : (mark[i] == 2 ? "\u2717" : " ");
            append(sb, " " + letters[i] + rm + " ", rc, true);
            String lw = Verse.lastWord(line);
            append(sb, lw, mark[i] == 2 ? RED : INK, false);
            if (f.lines > 0 && i >= f.lines) append(sb, "  (extra line)", RED, false);
            sb.append("\n");
        }
        if (f.lines > 0 && n < f.lines) {
            append(sb, (f.lines - n) + " more line" + (f.lines - n == 1 ? "" : "s") + " to go.", GREY, false);
            sb.append("\n");
        }
        // refrains
        for (int g = 0; g < f.refrains.length; g++) {
            int[] grp = f.refrains[g];
            String ref = null;
            boolean allSame = true;
            int present = 0;
            StringBuilder nums = new StringBuilder();
            for (int k = 0; k < grp.length; k++) {
                nums.append(k == 0 ? "" : ", ").append(grp[k]);
                if (grp[k] - 1 < n) {
                    present++;
                    String norm = normLine(lines.get(grp[k] - 1));
                    if (ref == null) ref = norm;
                    else if (!ref.equals(norm)) allSame = false;
                }
            }
            if (present > 1) {
                append(sb, "Refrain " + (g + 1) + " (lines " + nums + "): " + (allSame ? "\u2713 repeats exactly" : "\u2717 lines differ"),
                    allSame ? GREEN : RED, true);
                sb.append("\n");
            }
        }
        analysis.setText(sb);

        StringBuilder st = new StringBuilder();
        st.append(n).append(n == 1 ? " line" : " lines").append(" \u00B7 ").append(totalWords).append(" words \u00B7 ")
            .append(totalSyl).append(" syllables");
        List<String> rep = new ArrayList<String>();
        for (Map.Entry<String, Integer> e : freq.entrySet()) if (e.getValue() >= 3) rep.add(e.getKey() + " \u00D7" + e.getValue());
        if (!rep.isEmpty()) {
            java.util.Collections.sort(rep);
            st.append("\nRepeated: ");
            for (int i = 0; i < rep.size() && i < 6; i++) st.append(i == 0 ? "" : ", ").append(rep.get(i));
        }
        stats.setText(st.toString());
    }

    String normLine(String s) {
        StringBuilder b = new StringBuilder();
        for (String w : Verse.words(s)) b.append(Verse.clean(w)).append(' ');
        return b.toString().trim();
    }

    void append(SpannableStringBuilder sb, String s, int color, boolean bold) {
        int st = sb.length();
        sb.append(s);
        sb.setSpan(new ForegroundColorSpan(color), st, sb.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (bold) sb.setSpan(new StyleSpan(Typeface.BOLD), st, sb.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    void showPrompt() {
        String subject = SUBJECTS[rnd.nextInt(SUBJECTS.length)];
        String word = WORDS[rnd.nextInt(WORDS.length)];
        String twist = TWISTS[rnd.nextInt(TWISTS.length)];
        String msg = "Write about " + subject + ".\n\nWork in the word \"" + word + "\".\n\n" + twist;
        new AlertDialog.Builder(this)
            .setTitle("Prompt")
            .setMessage(msg)
            .setPositiveButton("Another", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) {
                    showPrompt();
                }
            })
            .setNegativeButton("Close", null)
            .show();
    }

    // ---------- Library ----------

    JSONArray readPoems() {
        try {
            return new JSONArray(sp.getString("poems", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    void writePoems(JSONArray a) {
        sp.edit().putString("poems", a.toString()).apply();
    }

    void savePoem() {
        String text = body.getText().toString();
        if (text.trim().length() == 0) {
            Toast.makeText(this, "Nothing to save yet", Toast.LENGTH_SHORT).show();
            return;
        }
        String t = title.getText().toString().trim();
        if (t.length() == 0) {
            String first = text.trim().split("\n")[0].trim();
            t = first.length() > 32 ? first.substring(0, 32) + "\u2026" : first;
        }
        try {
            JSONArray a = readPoems();
            JSONArray out = new JSONArray();
            if (currentId == 0) currentId = System.currentTimeMillis();
            JSONObject o = new JSONObject();
            o.put("id", currentId);
            o.put("title", t);
            o.put("form", formIndex);
            o.put("text", text);
            o.put("time", System.currentTimeMillis());
            out.put(o);
            for (int i = 0; i < a.length(); i++) {
                JSONObject x = a.getJSONObject(i);
                if (x.getLong("id") != currentId) out.put(x);
            }
            writePoems(out);
            saveDraft();
            Toast.makeText(this, "Saved to library", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not save", Toast.LENGTH_SHORT).show();
        }
    }

    void buildLibrary() {
        libView = new ScrollView(this);
        libList = page();
        libView.addView(libList);
    }

    void refreshLibrary() {
        libList.removeAllViews();
        JSONArray a = readPoems();
        if (a.length() == 0) {
            TextView e = new TextView(this);
            e.setText("No saved poems yet.\nWrite something and tap Save.");
            e.setTextColor(GREY);
            e.setTextSize(15);
            e.setGravity(Gravity.CENTER);
            e.setPadding(0, dp(48), 0, 0);
            libList.addView(e, new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        for (int i = 0; i < a.length(); i++) {
            try {
                final JSONObject o = a.getJSONObject(i);
                final long id = o.getLong("id");
                final String t = o.getString("title");
                final int form = o.getInt("form");
                final String text = o.getString("text");
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                GradientDrawable g = new GradientDrawable();
                g.setColor(CARD);
                g.setCornerRadius(dp(12));
                g.setStroke(dp(1), Color.parseColor("#DDD5C2"));
                card.setBackground(g);
                card.setPadding(dp(14), dp(12), dp(14), dp(12));

                TextView tt = new TextView(this);
                tt.setText(t);
                tt.setTypeface(Typeface.SERIF, Typeface.BOLD);
                tt.setTextSize(18);
                tt.setTextColor(INK);
                card.addView(tt);

                int lineCount = 0;
                for (String s : text.split("\n")) if (s.trim().length() > 0) lineCount++;
                TextView meta = new TextView(this);
                String date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(o.getLong("time")));
                meta.setText(Forms.ALL[Math.max(0, Math.min(form, Forms.ALL.length - 1))].name + " \u00B7 " + lineCount + " lines \u00B7 " + date);
                meta.setTextSize(12);
                meta.setTextColor(ACCENT);
                card.addView(meta);

                String[] ls = text.trim().split("\n");
                StringBuilder pv = new StringBuilder();
                for (int k = 0; k < ls.length && k < 3; k++) pv.append(k == 0 ? "" : "\n").append(ls[k]);
                TextView prev = new TextView(this);
                prev.setText(pv.toString());
                prev.setTypeface(Typeface.SERIF, Typeface.ITALIC);
                prev.setTextColor(INK);
                prev.setTextSize(14);
                prev.setPadding(0, dp(6), 0, dp(8));
                card.addView(prev);

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                TextView open = button("Open", ACCENT);
                TextView share = button("Share", GREY);
                TextView del = button("Delete", RED);
                open.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        loadPoem(t, form, text, id);
                        showTab(0);
                    }
                });
                share.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        sharePoem(t, form, text);
                    }
                });
                del.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        confirmDelete(id, t);
                    }
                });
                LinearLayout.LayoutParams p1 = lp(0, -2, 0, 0, 6, 0);
                p1.weight = 1;
                LinearLayout.LayoutParams p2 = lp(0, -2, 0, 0, 6, 0);
                p2.weight = 1;
                LinearLayout.LayoutParams p3 = lp(0, -2, 0, 0, 0, 0);
                p3.weight = 1;
                row.addView(open, p1);
                row.addView(share, p2);
                row.addView(del, p3);
                card.addView(row);
                libList.addView(card, lp(-1, -2, 0, 0, 0, 12));
            } catch (Exception e) {
                // skip a broken entry
            }
        }
    }

    void confirmDelete(final long id, String t) {
        new AlertDialog.Builder(this)
            .setTitle("Delete \"" + t + "\"?")
            .setMessage("This cannot be undone.")
            .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) {
                    try {
                        JSONArray a = readPoems();
                        JSONArray out = new JSONArray();
                        for (int i = 0; i < a.length(); i++) {
                            JSONObject x = a.getJSONObject(i);
                            if (x.getLong("id") != id) out.put(x);
                        }
                        writePoems(out);
                        if (currentId == id) {
                            currentId = 0;
                            saveDraft();
                        }
                    } catch (Exception e) {
                        // ignore
                    }
                    refreshLibrary();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    void sharePoem(String t, int form, String text) {
        if (text.trim().length() == 0) {
            Toast.makeText(this, "Nothing to share yet", Toast.LENGTH_SHORT).show();
            return;
        }
        String out = (t.trim().length() > 0 ? t.trim() + "\n\n" : "") + text.trim();
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, out);
        startActivity(Intent.createChooser(i, "Share poem"));
    }

    // ---------- Rhymes tab ----------

    void buildRhymes() {
        rhymeView = new ScrollView(this);
        LinearLayout p = page();
        rhymeView.addView(p);

        TextView hint = new TextView(this);
        hint.setText("Type a word to find rhymes from the built-in list. Tap a word to copy it.");
        hint.setTextColor(GREY);
        hint.setTextSize(13);
        p.addView(hint, lp(-1, -2, 2, 0, 2, 6));

        rhymeInput = new EditText(this);
        rhymeInput.setHint("a word, e.g. night");
        rhymeInput.setSingleLine(true);
        rhymeInput.setTextSize(20);
        rhymeInput.setTextColor(INK);
        rhymeInput.setTypeface(Typeface.SERIF);
        rhymeInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        p.addView(rhymeInput, new LinearLayout.LayoutParams(-1, -2));

        rhymeOut = new TextView(this);
        rhymeOut.setTextSize(17);
        rhymeOut.setTextColor(INK);
        rhymeOut.setTypeface(Typeface.SERIF);
        rhymeOut.setLineSpacing(0, 1.25f);
        rhymeOut.setMovementMethod(LinkMovementMethod.getInstance());
        rhymeOut.setPadding(dp(2), dp(10), dp(2), 0);
        p.addView(rhymeOut, new LinearLayout.LayoutParams(-1, -2));

        rhymeInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable e) {
                findRhymes(e.toString());
            }
        });
        findRhymes("");
    }

    void findRhymes(String input) {
        String w = Verse.clean(input);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (w.length() == 0) {
            append(sb, "Try \"night\", \"dream\", \"fire\" or \"stone\".", GREY, false);
            rhymeOut.setText(sb);
            return;
        }
        String key = Verse.rhymeKey(w);
        int syl = Verse.syllables(w);
        append(sb, w, INK, true);
        append(sb, "  \u00B7  " + syl + (syl == 1 ? " syllable" : " syllables") + "  \u00B7  sound \"-" + key + "\"\n\n", GREY, false);

        List<String> s1 = new ArrayList<String>(), s2 = new ArrayList<String>(), s3 = new ArrayList<String>(), near = new ArrayList<String>();
        String vp = Verse.vowelPart(key);
        for (String cand : bank) {
            if (cand.equals(w)) continue;
            String ck = Verse.rhymeKey(cand);
            if (ck.equals(key)) {
                int cs = Verse.syllables(cand);
                if (cs <= 1) s1.add(cand);
                else if (cs == 2) s2.add(cand);
                else s3.add(cand);
            } else if (vp.length() > 0 && Verse.vowelPart(ck).equals(vp) && near.size() < 40 && !ck.equals(key)) {
                near.add(cand);
            }
        }
        group(sb, "One syllable", s1);
        group(sb, "Two syllables", s2);
        group(sb, "Three or more", s3);
        if (s1.isEmpty() && s2.isEmpty() && s3.isEmpty()) {
            append(sb, "No perfect rhymes in the list.\n\n", GREY, false);
        }
        group(sb, "Near rhymes (same vowel sound)", near);
        rhymeOut.setText(sb);
    }

    void group(SpannableStringBuilder sb, String head, List<String> ws) {
        if (ws.isEmpty()) return;
        append(sb, head + "\n", ACCENT, true);
        for (int i = 0; i < ws.size(); i++) {
            final String word = ws.get(i);
            int st = sb.length();
            sb.append(word);
            sb.setSpan(new ClickableSpan() {
                @Override
                public void onClick(View v) {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("word", word));
                    Toast.makeText(MainActivity.this, "Copied \"" + word + "\"", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void updateDrawState(TextPaint ds) {
                    ds.setColor(INK);
                    ds.setUnderlineText(false);
                }
            }, st, sb.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (i < ws.size() - 1) sb.append("  \u00B7  ");
        }
        sb.append("\n\n");
    }
}
