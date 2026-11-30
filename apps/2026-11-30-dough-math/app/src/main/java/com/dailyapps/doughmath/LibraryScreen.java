package com.dailyapps.doughmath;

import android.app.AlertDialog;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;

/** Saved recipes plus built-in starting points. */
final class LibraryScreen {
    private final MainActivity a;

    LibraryScreen(MainActivity a) { this.a = a; }

    View build() {
        LinearLayout col = Ui.vertical(a);
        col.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 24));

        ArrayList<Recipe> mine = a.store.recipes();
        col.addView(a.sectionLabel("My recipes"));
        if (mine.isEmpty()) {
            TextView t = Ui.hint(a, "Nothing saved yet. Tweak a formula on the Recipe tab and tap “Save to library”.");
            t.setPadding(Ui.dp(a, 18), 0, Ui.dp(a, 18), Ui.dp(a, 4));
            col.addView(t);
        }
        for (int i = 0; i < mine.size(); i++) {
            final int idx = i;
            final Recipe r = mine.get(i);
            View card = recipeCard(r, true);
            card.setOnClickListener(v -> confirmLoad(r));
            card.setOnLongClickListener(v -> {
                options(mine, idx);
                return true;
            });
            col.addView(card);
        }
        if (!mine.isEmpty()) {
            TextView t = Ui.hint(a, "Tap to open · long-press to duplicate, share or delete");
            t.setPadding(Ui.dp(a, 18), Ui.dp(a, 2), Ui.dp(a, 18), 0);
            col.addView(t);
        }

        col.addView(a.sectionLabel("Starting points"));
        for (Recipe p : Presets.all()) {
            final Recipe r = p;
            View card = recipeCard(r, false);
            card.setOnClickListener(v -> confirmLoad(r));
            col.addView(card);
        }
        return a.scroll(col);
    }

    private View recipeCard(Recipe r, boolean mine) {
        LinearLayout c = Ui.card(a);
        LinearLayout top = Ui.row(a);
        top.addView(Ui.text(a, r.name, 16, Ui.INK, true), Ui.weight(1f));
        TextView tag = Ui.text(a, mine ? "saved" : "preset", 11, mine ? 0xFFFFFFFF : Ui.ACCENT_DARK, true);
        tag.setBackground(Ui.round(mine ? Ui.ACCENT : Ui.ACCENT_SOFT, Ui.dp(a, 8)));
        tag.setPadding(Ui.dp(a, 8), Ui.dp(a, 2), Ui.dp(a, 8), Ui.dp(a, 2));
        top.addView(tag);
        c.addView(top);
        c.addView(Ui.hint(a, r.summary()));
        CompositionBar bar = new CompositionBar(a);
        bar.setLines(r.compute().lines);
        c.addView(bar, Ui.marginTop(a, 4));
        return c;
    }

    private void confirmLoad(Recipe r) {
        new AlertDialog.Builder(a).setTitle("Open “" + r.name + "”?")
                .setMessage("This replaces the recipe you are editing. Save it to the library first if you want to keep changes.")
                .setPositiveButton("Open", (d, w) -> a.loadRecipe(r.copy()))
                .setNegativeButton("Cancel", null).show();
    }

    private void options(ArrayList<Recipe> mine, int idx) {
        final Recipe r = mine.get(idx);
        String[] opts = {"Open", "Duplicate", "Share", "Delete"};
        new AlertDialog.Builder(a).setTitle(r.name).setItems(opts, (d, w) -> {
            if (w == 0) {
                a.loadRecipe(r.copy());
            } else if (w == 1) {
                Recipe c = r.copy();
                c.name = r.name + " (copy)";
                mine.add(idx + 1, c);
                a.store.saveRecipes(mine);
                a.refresh();
            } else if (w == 2) {
                a.share(r.name, r.shareText());
            } else {
                new AlertDialog.Builder(a).setTitle("Delete “" + r.name + "”?")
                        .setPositiveButton("Delete", (dd, ww) -> {
                            mine.remove(idx);
                            a.store.saveRecipes(mine);
                            Toast.makeText(a, "Deleted", Toast.LENGTH_SHORT).show();
                            a.refresh();
                        })
                        .setNegativeButton("Cancel", null).show();
            }
        }).show();
    }
}
