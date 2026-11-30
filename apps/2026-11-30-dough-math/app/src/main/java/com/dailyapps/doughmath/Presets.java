package com.dailyapps.doughmath;

import java.util.ArrayList;

/** Built-in starting formulas. */
final class Presets {
    private Presets() {}

    private static Recipe base(String name, int pieces, double weight, double hyd, double salt) {
        Recipe r = new Recipe();
        r.name = name;
        r.pieces = pieces;
        r.pieceWeight = weight;
        r.hydration = hyd;
        r.salt = salt;
        return r;
    }

    private static void sour(Recipe r, double pct) { r.leaven = Recipe.SOURDOUGH; r.starterPct = pct; r.starterHyd = 100; }

    private static void yeast(Recipe r, double pct) { r.leaven = Recipe.INSTANT; r.yeastPct = pct; }

    private static void bake(Recipe r, double min, double temp, double cool) { r.bakeMin = min; r.bakeTemp = temp; r.coolMin = cool; }

    static ArrayList<Recipe> all() {
        ArrayList<Recipe> list = new ArrayList<>();

        Recipe r = base("Country sourdough", 1, 900, 75, 2);
        r.flours.add(new Recipe.Flour("Bread flour", 90));
        r.flours.add(new Recipe.Flour("Whole wheat", 10));
        sour(r, 20);
        r.ddt = 25; r.folds = 4; r.autolyse = true; r.retard = true; r.retardHours = 12;
        bake(r, 45, 240, 90);
        r.notes = "Bake 20 min lid on in a Dutch oven, then 25 min lid off.";
        list.add(r);

        r = base("Neapolitan pizza", 6, 250, 62, 2.8);
        r.flours.add(new Recipe.Flour("Tipo 00", 100));
        yeast(r, 0.2);
        r.ddt = 23; r.folds = 0; r.autolyse = false; r.retard = true; r.retardHours = 24; r.warmupMin = 180; r.mixer = 1;
        bake(r, 2, 450, 0);
        r.notes = "Ball after bulk, then cold retard. Bring to room temperature before stretching.";
        list.add(r);

        r = base("New York pizza", 3, 280, 63, 2);
        r.flours.add(new Recipe.Flour("Bread flour", 100));
        yeast(r, 0.5);
        r.extras.add(new Recipe.Extra("Olive oil", 2.5, 0));
        r.extras.add(new Recipe.Extra("Sugar", 1.5, 0));
        r.ddt = 24; r.folds = 0; r.autolyse = false; r.retard = true; r.retardHours = 48; r.warmupMin = 120; r.mixer = 1;
        bake(r, 8, 290, 0);
        list.add(r);

        r = base("Focaccia", 1, 1100, 80, 2.5);
        r.flours.add(new Recipe.Flour("Bread flour", 100));
        yeast(r, 0.8);
        r.extras.add(new Recipe.Extra("Olive oil", 4, 0));
        r.ddt = 25; r.folds = 3; r.autolyse = false; r.retard = false;
        bake(r, 25, 230, 20);
        r.notes = "Proof in an oiled tray, dimple hard, top with oil and flaky salt.";
        list.add(r);

        r = base("Baguettes", 3, 350, 70, 2);
        r.flours.add(new Recipe.Flour("All-purpose flour", 100));
        yeast(r, 0.6);
        r.ddt = 24; r.folds = 3; r.autolyse = true; r.retard = false;
        bake(r, 25, 250, 30);
        r.notes = "Score at a shallow angle and steam the oven for the first 10 minutes.";
        list.add(r);

        r = base("Ciabatta", 2, 450, 82, 2.2);
        r.flours.add(new Recipe.Flour("Bread flour", 100));
        yeast(r, 0.4);
        r.extras.add(new Recipe.Extra("Olive oil", 2, 0));
        r.ddt = 25; r.folds = 4; r.autolyse = true; r.retard = false;
        bake(r, 25, 240, 30);
        list.add(r);

        r = base("Bagels", 8, 110, 58, 2);
        r.flours.add(new Recipe.Flour("Bread flour", 100));
        yeast(r, 1.0);
        r.extras.add(new Recipe.Extra("Barley malt / honey", 4, 17));
        r.ddt = 25; r.folds = 0; r.autolyse = false; r.retard = true; r.retardHours = 12; r.mixer = 1;
        bake(r, 18, 220, 20);
        r.notes = "Boil 1 minute each side in water with malt or baking soda before baking.";
        list.add(r);

        r = base("Brioche", 1, 800, 60, 2);
        r.flours.add(new Recipe.Flour("Bread flour", 100));
        yeast(r, 1.2);
        r.extras.add(new Recipe.Extra("Whole egg", 40, 75));
        r.extras.add(new Recipe.Extra("Milk", 15, 87));
        r.extras.add(new Recipe.Extra("Butter", 50, 16));
        r.extras.add(new Recipe.Extra("Sugar", 12, 0));
        r.ddt = 24; r.folds = 0; r.autolyse = false; r.retard = true; r.retardHours = 12; r.mixer = 1;
        bake(r, 30, 180, 60);
        r.notes = "Add the soft butter gradually once the dough is well developed.";
        list.add(r);

        r = base("Wholewheat sandwich loaf", 1, 950, 72, 2);
        r.flours.add(new Recipe.Flour("Whole wheat", 60));
        r.flours.add(new Recipe.Flour("Bread flour", 40));
        yeast(r, 1.0);
        r.extras.add(new Recipe.Extra("Honey", 6, 17));
        r.extras.add(new Recipe.Extra("Butter", 5, 16));
        r.ddt = 26; r.folds = 2; r.autolyse = true; r.retard = false;
        bake(r, 40, 200, 90);
        list.add(r);

        r = base("Rye sourdough (40%)", 1, 1000, 78, 2);
        r.flours.add(new Recipe.Flour("Bread flour", 60));
        r.flours.add(new Recipe.Flour("Dark rye", 40));
        sour(r, 25);
        r.extras.add(new Recipe.Extra("Caraway seeds", 1.5, 0));
        r.ddt = 27; r.folds = 2; r.autolyse = false; r.retard = false;
        bake(r, 50, 230, 240);
        r.notes = "Rye loves a warm, short fermentation. Rest a full day before slicing for best crumb.";
        list.add(r);

        r = base("Pita / flatbread", 8, 90, 65, 2);
        r.flours.add(new Recipe.Flour("All-purpose flour", 100));
        yeast(r, 0.8);
        r.extras.add(new Recipe.Extra("Olive oil", 3, 0));
        r.ddt = 25; r.folds = 0; r.autolyse = false; r.retard = false;
        bake(r, 4, 260, 5);
        list.add(r);

        return list;
    }
}
