package com.dailyapps.ideainbox;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int TAB_INBOX = 0;
    private static final int TAB_SEND = 1;
    private static final int TAB_SENT = 2;
    private static final int TAB_MORE = 3;
    private static final String[] TABS = {"Inbox", "Send", "Sent", "More"};
    private static final int MAX_SHARE_CHARS = 100000;

    private Ui ui;
    private Store store;
    private LinearLayout page;
    private LinearLayout tabBar;
    private ScrollView scroll;
    private int tab = TAB_INBOX;
    private final Set<Long> skipped = new HashSet<>();
    private boolean askWhenResumed;
    private boolean leftSinceShare;
    private AlertDialog askDialog;
    private String undoJson;
    private String undoLabel;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = new Ui(this);
        store = new Store(this);
        if (state != null) {
            tab = state.getInt("tab", TAB_INBOX);
        }

        LinearLayout root = ui.column();
        root.setBackgroundColor(Ui.BG);
        root.setFocusableInTouchMode(true);
        scroll = new ScrollView(this);
        page = ui.column();
        page.setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(24));
        scroll.addView(page);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        tabBar = ui.row();
        tabBar.setBackgroundColor(Ui.CARD);
        tabBar.setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6));
        root.addView(tabBar, ui.full(0));
        setContentView(root);
        getWindow().setStatusBarColor(Ui.ACCENT);

        // A batch shared before the app was closed still needs an answer.
        askWhenResumed = !pending().isEmpty();
        leftSinceShare = askWhenResumed;
        if (state == null) {
            receive(getIntent());
        }
        show(tab);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (receive(intent)) {
            show(TAB_INBOX);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (askWhenResumed) {
            leftSinceShare = true;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (askWhenResumed && leftSinceShare) {
            askIfSent();
        }
    }

    @Override
    public void onBackPressed() {
        if (tab != TAB_INBOX) {
            show(TAB_INBOX);
        } else {
            super.onBackPressed();
        }
    }

    /** Text shared from another app lands in the capture box for review. */
    private boolean receive(Intent intent) {
        if (intent == null || !Intent.ACTION_SEND.equals(intent.getAction())
                || (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) {
            return false;
        }
        CharSequence shared = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (shared == null || shared.toString().trim().length() == 0) {
            return false;
        }
        String add = shared.toString().trim();
        if (add.length() > 4000) {
            add = add.substring(0, 4000);
        }
        String key = draft("title").length() == 0 && add.length() <= 100 && add.indexOf('\n') < 0
                ? "title" : "details";
        String old = draft(key);
        setDraft(key, old.length() == 0 ? add : old + "\n" + add);
        toast("Added to the capture box. Check it, then save.");
        return true;
    }

    private String draft(String key) {
        return store.prefs.getString("draft_" + key, "");
    }

    private void setDraft(String key, String value) {
        store.prefs.edit().putString("draft_" + key, value).apply();
    }

    private void show(int which) {
        boolean same = which == tab && page.getChildCount() > 0;
        final int y = same ? scroll.getScrollY() : 0;
        if (!same) {
            undoJson = null;
            hideKeyboard();
        }
        tab = which;
        page.removeAllViews();
        if (tab == TAB_INBOX) {
            buildInbox();
        } else if (tab == TAB_SEND) {
            buildSend();
        } else if (tab == TAB_SENT) {
            buildSent();
        } else {
            buildMore();
        }
        buildTabs();
        scroll.post(new Runnable() {
            @Override
            public void run() {
                scroll.scrollTo(0, y);
            }
        });
    }

    private void refresh() {
        show(tab);
    }

    private void buildTabs() {
        tabBar.removeAllViews();
        int waiting = store.unsent().size();
        for (int i = 0; i < TABS.length; i++) {
            final int which = i;
            String label = i == TAB_SEND && waiting > 0 ? TABS[i] + " (" + waiting + ")" : TABS[i];
            Button b = ui.button(label, i == tab);
            b.setPadding(ui.dp(2), 0, ui.dp(2), 0);
            b.setTextSize(14);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    show(which);
                }
            });
            tabBar.addView(b, ui.weight(i == 0 ? 0 : 6));
        }
    }

    private void heading(String title, String subtitle) {
        page.addView(ui.bold(title, 24, Ui.INK), ui.full(0));
        page.addView(ui.text(subtitle, 14, Ui.MUTED), ui.full(2));
    }

    private Button action(LinearLayout row, String label, boolean primary, final Runnable run) {
        Button b = ui.button(label, primary);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                run.run();
            }
        });
        row.addView(b, ui.weight(row.getChildCount() == 0 ? 0 : 8));
        return b;
    }

    // ---------------------------------------------------------------- Inbox

    private void buildInbox() {
        List<Idea> queue = store.unsent();
        int week = 0;
        for (Idea idea : store.ideas) {
            if (System.currentTimeMillis() - idea.created < 7 * DateUtils.DAY_IN_MILLIS) {
                week++;
            }
        }
        heading("Idea Inbox", queue.size() + " waiting to send · " + week + " caught this week · works offline");

        LinearLayout capture = ui.card();
        final EditText title = ui.field("What's the idea?", 1);
        title.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        title.setText(draft("title"));
        final EditText details = ui.field("Details (optional)", 2);
        details.setInputType(title.getInputType());
        details.setText(draft("details"));
        final TextView warning = ui.text("", 13, Ui.WARN);
        warning.setBackground(ui.round(Ui.WARN_BG, 8));
        warning.setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6));

        final List<String> earlier = earlierIdeas();
        final Runnable check = new Runnable() {
            @Override
            public void run() {
                String match = Similar.closest(title.getText() + " " + details.getText(), earlier);
                warning.setVisibility(match == null ? View.GONE : View.VISIBLE);
                if (match != null) {
                    String shown = match.length() > 140 ? match.substring(0, 140) + "…" : match;
                    warning.setText("Sounds familiar: " + shown);
                }
            }
        };
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                setDraft("title", title.getText().toString());
                setDraft("details", details.getText().toString());
                check.run();
            }
        };
        title.addTextChangedListener(watcher);
        details.addTextChangedListener(watcher);
        capture.addView(title, ui.full(0));
        capture.addView(details, ui.full(8));
        capture.addView(warning, ui.full(8));
        check.run();

        final int[] kind = {store.prefs.getInt("draft_kind", Idea.APP)};
        final LinearLayout kinds = ui.row();
        fillKinds(kinds, kind);
        capture.addView(kinds, ui.full(8));

        Button save = ui.button("Save to inbox", true);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String t = title.getText().toString().trim();
                String d = details.getText().toString().trim();
                if (t.length() == 0) {
                    t = d;
                    d = "";
                }
                if (t.length() == 0) {
                    toast("Type an idea first");
                    return;
                }
                store.add(t, d, kind[0]);
                setDraft("title", "");
                setDraft("details", "");
                undoJson = null;
                hideKeyboard();
                toast("Saved");
                refresh();
            }
        });
        capture.addView(save, ui.full(8));
        page.addView(capture, ui.full(12));

        addUndo();
        if (queue.isEmpty()) {
            TextView empty = ui.text("Your queue is empty. Ideas you save wait here until you send them.",
                    15, Ui.MUTED);
            page.addView(empty, ui.full(20));
            return;
        }
        page.addView(ui.bold("Queue (top goes first)", 16, Ui.INK), ui.full(18));
        for (int i = 0; i < queue.size(); i++) {
            page.addView(queueCard(queue.get(i), i, queue.size()), ui.full(8));
        }
    }

    private void fillKinds(final LinearLayout row, final int[] kind) {
        row.removeAllViews();
        for (int i = 0; i < Idea.KINDS.length; i++) {
            final int which = i;
            Button b = ui.button(Idea.KINDS[i], kind[0] == i);
            b.setTextSize(13);
            b.setPadding(ui.dp(4), 0, ui.dp(4), 0);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    kind[0] = which;
                    store.prefs.edit().putInt("draft_kind", which).apply();
                    fillKinds(row, kind);
                }
            });
            row.addView(b, ui.weight(i == 0 ? 0 : 6));
        }
    }

    private View ideaText(final Idea idea) {
        LinearLayout box = ui.column();
        box.addView(ui.bold(idea.title, 16, Ui.INK), ui.full(0));
        if (idea.details.length() > 0) {
            TextView d = ui.text(idea.details, 14, Ui.INK);
            d.setMaxLines(3);
            box.addView(d, ui.full(2));
        }
        CharSequence when = DateUtils.getRelativeTimeSpanString(idea.created,
                System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS);
        box.addView(ui.text(Idea.KINDS[idea.kind] + " · " + when + " · tap to edit", 12, Ui.MUTED),
                ui.full(4));
        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                edit(idea);
            }
        });
        return box;
    }

    private View queueCard(final Idea idea, int position, int size) {
        LinearLayout card = ui.card();
        card.addView(ideaText(idea), ui.full(0));
        LinearLayout row = ui.row();
        action(row, "Top", false, new Runnable() {
            @Override
            public void run() {
                store.toFront(idea);
                refresh();
            }
        }).setEnabled(position > 0);
        action(row, "▲", false, new Runnable() {
            @Override
            public void run() {
                store.move(idea, -1);
                refresh();
            }
        }).setEnabled(position > 0);
        action(row, "▼", false, new Runnable() {
            @Override
            public void run() {
                store.move(idea, 1);
                refresh();
            }
        }).setEnabled(position < size - 1);
        action(row, "Delete", false, new Runnable() {
            @Override
            public void run() {
                delete(idea);
            }
        });
        for (int i = 0; i < row.getChildCount(); i++) {
            View child = row.getChildAt(i);
            child.setAlpha(child.isEnabled() ? 1f : 0.35f);
        }
        card.addView(row, ui.full(8));
        return card;
    }

    private void delete(Idea idea) {
        undoJson = store.toJson();
        undoLabel = "Deleted “" + shorten(idea.title) + "”";
        store.ideas.remove(idea);
        store.save();
        refresh();
    }

    private void addUndo() {
        if (undoJson == null) {
            return;
        }
        LinearLayout bar = ui.card();
        bar.addView(ui.text(undoLabel, 14, Ui.INK), ui.full(0));
        LinearLayout row = ui.row();
        action(row, "Undo", false, new Runnable() {
            @Override
            public void run() {
                store.replaceAll(undoJson);
                undoJson = null;
                refresh();
            }
        });
        bar.addView(row, ui.full(6));
        page.addView(bar, ui.full(12));
    }

    private void edit(final Idea idea) {
        LinearLayout form = ui.column();
        form.setPadding(ui.dp(18), ui.dp(8), ui.dp(18), ui.dp(4));
        final EditText title = ui.field("Idea", 1);
        title.setText(idea.title);
        final EditText details = ui.field("Details (optional)", 3);
        details.setText(idea.details);
        form.addView(title, ui.full(0));
        form.addView(details, ui.full(8));
        final int[] kind = {idea.kind};
        final LinearLayout kinds = ui.row();
        final int draftKind = store.prefs.getInt("draft_kind", Idea.APP);
        fillKinds(kinds, kind);
        form.addView(kinds, ui.full(8));
        ScrollView holder = new ScrollView(this);
        holder.addView(form);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Edit idea")
                .setView(holder)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        String t = title.getText().toString().trim();
                        if (t.length() == 0) {
                            toast("Not saved: the idea needs some text");
                            return;
                        }
                        idea.title = t;
                        idea.details = details.getText().toString().trim();
                        idea.kind = kind[0];
                        store.save();
                        refresh();
                    }
                })
                .setNegativeButton("Cancel", null)
                .create();
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                // The kind buttons are shared with the capture box, so put its choice back.
                store.prefs.edit().putInt("draft_kind", draftKind).apply();
            }
        });
        dialog.show();
    }

    // ---------------------------------------------------------------- Send

    private int format() {
        int f = store.prefs.getInt("format", Format.REQUESTS);
        return Math.max(0, Math.min(Format.NAMES.length - 1, f));
    }

    private List<Idea> selected() {
        List<Idea> out = new ArrayList<>();
        for (Idea idea : store.unsent()) {
            if (!skipped.contains(idea.id)) {
                out.add(idea);
            }
        }
        return out;
    }

    private void buildSend() {
        heading("Send", "Share every waiting idea in one go, for example to the Claude app.");
        if (store.unsent().isEmpty()) {
            page.addView(ui.text("Nothing is waiting. Save an idea in the Inbox first.", 15, Ui.MUTED),
                    ui.full(20));
            return;
        }

        LinearLayout formats = ui.row();
        for (int i = 0; i < Format.NAMES.length; i++) {
            final int which = i;
            action(formats, Format.NAMES[i], format() == i, new Runnable() {
                @Override
                public void run() {
                    store.prefs.edit().putInt("format", which).apply();
                    refresh();
                }
            }).setTextSize(13);
        }
        page.addView(formats, ui.full(12));
        String[] notes = {
                "Unticked request lines, ready to paste under “Specific ideas”.",
                "Dated log lines in the IDEAS.md style.",
                "Request lines with a short note asking Claude to add them."};
        page.addView(ui.text(notes[format()], 13, Ui.MUTED), ui.full(6));

        LinearLayout choose = ui.card();
        final TextView preview = ui.text("", 14, Ui.INK);
        final Button share = ui.button("", true);
        final Button copy = ui.button("Copy instead", false);
        final Runnable update = new Runnable() {
            @Override
            public void run() {
                List<Idea> list = selected();
                preview.setText(list.isEmpty() ? "Tick at least one idea."
                        : Format.batch(list, format()));
                share.setText("Share " + list.size() + (list.size() == 1 ? " idea" : " ideas"));
                share.setEnabled(!list.isEmpty());
                share.setAlpha(list.isEmpty() ? 0.4f : 1f);
                copy.setEnabled(!list.isEmpty());
                copy.setAlpha(list.isEmpty() ? 0.4f : 1f);
            }
        };
        for (final Idea idea : store.unsent()) {
            CheckBox box = new CheckBox(this);
            box.setText(idea.title);
            box.setTextSize(15);
            box.setTextColor(Ui.INK);
            box.setMinHeight(ui.dp(44));
            box.setChecked(!skipped.contains(idea.id));
            box.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton b, boolean checked) {
                    if (checked) {
                        skipped.remove(idea.id);
                    } else {
                        skipped.add(idea.id);
                    }
                    update.run();
                }
            });
            choose.addView(box, ui.full(0));
        }
        page.addView(choose, ui.full(10));

        share.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                share();
            }
        });
        copy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<Idea> list = selected();
                copy(Format.batch(list, format()));
                setPending(list);
                askIfSent();
            }
        });
        page.addView(share, ui.full(12));
        page.addView(copy, ui.full(8));

        page.addView(ui.bold("Preview", 16, Ui.INK), ui.full(18));
        LinearLayout card = ui.card();
        preview.setTextIsSelectable(true);
        card.addView(preview, ui.full(0));
        page.addView(card, ui.full(8));
        update.run();
    }

    private void share() {
        List<Idea> list = selected();
        String text = Format.batch(list, format());
        if (text.length() > MAX_SHARE_CHARS) {
            toast("That is too much for one share. Untick a few ideas.");
            return;
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, text);
        setPending(list);
        askWhenResumed = true;
        leftSinceShare = false;
        try {
            startActivity(Intent.createChooser(send, "Send ideas with"));
        } catch (ActivityNotFoundException e) {
            askWhenResumed = false;
            setPending(new ArrayList<Idea>());
            toast("No app can receive text. Use Copy instead.");
        }
    }

    private void setPending(List<Idea> list) {
        StringBuilder ids = new StringBuilder();
        for (Idea idea : list) {
            ids.append(idea.id).append(',');
        }
        store.prefs.edit().putString("pending", ids.toString()).apply();
    }

    private List<Idea> pending() {
        List<Idea> out = new ArrayList<>();
        for (String part : store.prefs.getString("pending", "").split(",")) {
            if (part.length() == 0) {
                continue;
            }
            try {
                Idea idea = store.find(Long.parseLong(part));
                if (idea != null && idea.unsent()) {
                    out.add(idea);
                }
            } catch (NumberFormatException e) {
                // Ignore a damaged entry.
            }
        }
        return out;
    }

    /** Android does not say whether a share went through, so ask before marking anything. */
    private void askIfSent() {
        final List<Idea> list = pending();
        if (list.isEmpty() || (askDialog != null && askDialog.isShowing())) {
            return;
        }
        askDialog = new AlertDialog.Builder(this)
                .setTitle("Did they get there?")
                .setMessage("Mark " + list.size() + (list.size() == 1 ? " idea" : " ideas")
                        + " as sent? Choose “Keep unsent” if you cancelled or had no signal.")
                .setCancelable(false)
                .setPositiveButton("Mark sent", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        long now = System.currentTimeMillis();
                        for (Idea idea : list) {
                            idea.sentAt = now;
                        }
                        store.save();
                        finishAsking();
                    }
                })
                .setNegativeButton("Keep unsent", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        finishAsking();
                    }
                })
                .show();
    }

    private void finishAsking() {
        askWhenResumed = false;
        setPending(new ArrayList<Idea>());
        refresh();
    }

    // ---------------------------------------------------------------- Sent

    private void buildSent() {
        heading("Sent", "Past batches, newest first.");
        addUndo();
        List<Long> batches = new ArrayList<>();
        for (Idea idea : store.ideas) {
            if (!idea.unsent() && !batches.contains(idea.sentAt)) {
                int at = 0;
                while (at < batches.size() && batches.get(at) > idea.sentAt) {
                    at++;
                }
                batches.add(at, idea.sentAt);
            }
        }
        if (batches.isEmpty()) {
            page.addView(ui.text("Nothing sent yet.", 15, Ui.MUTED), ui.full(20));
            return;
        }
        for (long when : batches) {
            final List<Idea> list = new ArrayList<>();
            for (Idea idea : store.ideas) {
                if (idea.sentAt == when) {
                    list.add(idea);
                }
            }
            LinearLayout card = ui.card();
            String date = DateUtils.formatDateTime(this, when, DateUtils.FORMAT_SHOW_DATE
                    | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_SHOW_YEAR);
            card.addView(ui.bold("Sent " + date, 14, Ui.ACCENT), ui.full(0));
            for (Idea idea : list) {
                card.addView(ideaText(idea), ui.full(10));
            }
            LinearLayout row = ui.row();
            action(row, "Unsend", false, new Runnable() {
                @Override
                public void run() {
                    for (Idea idea : list) {
                        idea.sentAt = 0;
                    }
                    store.save();
                    toast("Back in the queue");
                    refresh();
                }
            });
            action(row, "Copy", false, new Runnable() {
                @Override
                public void run() {
                    copy(Format.batch(list, format()));
                }
            });
            action(row, "Delete", false, new Runnable() {
                @Override
                public void run() {
                    undoJson = store.toJson();
                    undoLabel = "Deleted a sent batch of " + list.size();
                    store.ideas.removeAll(list);
                    store.save();
                    refresh();
                    scroll.smoothScrollTo(0, 0);
                }
            });
            card.addView(row, ui.full(10));
            page.addView(card, ui.full(10));
        }
    }

    // ---------------------------------------------------------------- More

    /** Lines that the duplicate check compares against: saved ideas plus the pasted list. */
    private List<String> earlierIdeas() {
        List<String> out = new ArrayList<>();
        for (Idea idea : store.ideas) {
            out.add(idea.fullText());
        }
        for (String line : store.prefs.getString("reference", "").split("\n")) {
            String t = line.trim();
            if (t.startsWith("- ")) {
                out.add(t.substring(2));
            }
        }
        return out;
    }

    private void buildMore() {
        heading("More", "Duplicate check and backups. Nothing here uses the network.");

        LinearLayout ref = ui.card();
        ref.addView(ui.bold("Already built?", 16, Ui.INK), ui.full(0));
        ref.addView(ui.text("Paste your IDEAS.md here. While you type a new idea, the Inbox warns "
                + "you if something like it is already on the list.", 14, Ui.MUTED), ui.full(4));
        final EditText list = ui.field("- 2026-11-17 tap-counter: …", 4);
        list.setTextSize(12);
        list.setMaxLines(8);
        list.setText(store.prefs.getString("reference", ""));
        ref.addView(list, ui.full(8));
        LinearLayout refRow = ui.row();
        action(refRow, "Save list", true, new Runnable() {
            @Override
            public void run() {
                store.prefs.edit().putString("reference", list.getText().toString()).apply();
                int n = 0;
                for (String line : list.getText().toString().split("\n")) {
                    if (line.trim().startsWith("- ")) {
                        n++;
                    }
                }
                hideKeyboard();
                toast(n + " lines will be checked");
            }
        });
        action(refRow, "Clear", false, new Runnable() {
            @Override
            public void run() {
                list.setText("");
                store.prefs.edit().remove("reference").apply();
            }
        });
        ref.addView(refRow, ui.full(8));
        page.addView(ref, ui.full(12));

        LinearLayout backup = ui.card();
        backup.addView(ui.bold("Backup", 16, Ui.INK), ui.full(0));
        backup.addView(ui.text("Copy everything as text and keep it somewhere safe. To restore, paste "
                + "it below. Restoring adds missing ideas and never overwrites existing ones.",
                14, Ui.MUTED), ui.full(4));
        LinearLayout out = ui.row();
        action(out, "Copy backup", false, new Runnable() {
            @Override
            public void run() {
                copy(store.toJson());
            }
        });
        backup.addView(out, ui.full(8));
        final EditText paste = ui.field("Paste a backup here", 2);
        paste.setTextSize(12);
        paste.setMaxLines(4);
        backup.addView(paste, ui.full(8));
        LinearLayout in = ui.row();
        action(in, "Restore", false, new Runnable() {
            @Override
            public void run() {
                String before = store.toJson();
                try {
                    int added = store.merge(paste.getText().toString().trim());
                    store.save();
                    hideKeyboard();
                    toast(added + " ideas restored");
                    refresh();
                } catch (JSONException e) {
                    store.replaceAll(before);
                    toast("That does not look like a backup");
                }
            }
        });
        backup.addView(in, ui.full(8));
        page.addView(backup, ui.full(10));

        page.addView(ui.text("Tip: in another app, use Share and pick Idea Inbox to catch text "
                + "straight into the capture box.", 13, Ui.MUTED), ui.full(14));
    }

    // ---------------------------------------------------------------- Helpers

    private void copy(String text) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (text.length() > MAX_SHARE_CHARS) {
            toast("Too large to copy in one go");
            return;
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("Idea Inbox", text));
        toast("Copied");
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) {
            InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            keyboard.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            focus.clearFocus();
        }
    }

    private static String shorten(String s) {
        return s.length() > 40 ? s.substring(0, 40) + "…" : s;
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
