package com.dailyapps.paintmixer;

/** A tube of paint (or an ingredient in a mix when parts is used). */
final class Pigment {
    String name;
    int color;
    double strength;
    boolean owned;
    boolean custom;
    int parts;

    Pigment(String name, int color, double strength, boolean owned, boolean custom) {
        this.name = name;
        this.color = color;
        this.strength = strength;
        this.owned = owned;
        this.custom = custom;
        this.parts = 1;
    }

    Pigment copyAsIngredient(int parts) {
        Pigment p = new Pigment(name, color, strength, true, custom);
        p.parts = parts;
        return p;
    }

    static String clean(String s) {
        if (s == null) return "";
        return s.replace("|", "/").replace("~", "-").replace(";", ",").replace("\n", " ").trim();
    }

    // Default studio set: name, sRGB masstone-ish colour, tinting strength
    static final Object[][] MASTER = {
            {"Titanium White", 0xFFF5F5F2, 1.0},
            {"Zinc White", 0xFFEEF0EC, 0.45},
            {"Ivory Black", 0xFF231F20, 1.1},
            {"Payne's Grey", 0xFF3B4552, 1.0},
            {"Lemon Yellow", 0xFFF3E600, 0.8},
            {"Cadmium Yellow", 0xFFFDB813, 1.0},
            {"Yellow Ochre", 0xFFC8932E, 0.8},
            {"Raw Sienna", 0xFFB5772E, 0.8},
            {"Burnt Sienna", 0xFF8A3A1C, 1.0},
            {"Raw Umber", 0xFF5A4632, 1.0},
            {"Burnt Umber", 0xFF5B3220, 1.0},
            {"Cadmium Orange", 0xFFF37021, 1.0},
            {"Cadmium Red Light", 0xFFE3302B, 1.0},
            {"Cadmium Red", 0xFFC8102E, 1.0},
            {"Alizarin Crimson", 0xFF9B1B30, 1.1},
            {"Quinacridone Magenta", 0xFFA0225C, 1.2},
            {"Dioxazine Purple", 0xFF3D1B5A, 1.6},
            {"Ultramarine Blue", 0xFF2A3A9E, 1.0},
            {"Cobalt Blue", 0xFF1F4FA8, 0.8},
            {"Cerulean Blue", 0xFF2A7AB8, 0.8},
            {"Phthalo Blue", 0xFF0F2A6B, 2.0},
            {"Phthalo Green", 0xFF00563F, 2.0},
            {"Viridian", 0xFF2E7D62, 0.9},
            {"Sap Green", 0xFF4E6B2A, 0.9},
            {"Primary Cyan", 0xFF00A3E0, 1.2},
            {"Primary Magenta", 0xFFD6006E, 1.2},
            {"Primary Yellow", 0xFFFFE600, 0.9},
    };

    static final String[] PRESET_NAMES = {
            "Full studio set",
            "Split primary (6 + white & black)",
            "CMY primaries + white & black",
            "Zorn palette (4 colours)",
            "Earth palette",
    };

    static final String[][] PRESETS = {
            null, // all master paints
            {"Titanium White", "Ivory Black", "Lemon Yellow", "Cadmium Yellow", "Cadmium Red Light",
                    "Alizarin Crimson", "Ultramarine Blue", "Phthalo Blue"},
            {"Titanium White", "Ivory Black", "Primary Cyan", "Primary Magenta", "Primary Yellow"},
            {"Titanium White", "Ivory Black", "Yellow Ochre", "Cadmium Red Light"},
            {"Titanium White", "Ivory Black", "Yellow Ochre", "Raw Sienna", "Burnt Sienna", "Raw Umber",
                    "Burnt Umber", "Payne's Grey", "Ultramarine Blue"},
    };
}
