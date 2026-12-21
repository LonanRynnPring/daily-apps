package com.dailyapps.frond;

import java.util.ArrayList;

public class Presets {
    public static final String[] PAL_NAMES = {"Forest", "Blossom", "Neon", "Ember", "Ice", "Ink", "Gold", "Moss"};
    // trunk, tip, bloom, background
    public static final int[][] PALS = {
            {0xFF7A5230, 0xFF7CE06A, 0xFFFFD1E8, 0xFF0F1A14},
            {0xFF6A4632, 0xFFFF8FB8, 0xFFFFEAF2, 0xFF1B1423},
            {0xFF00E5FF, 0xFFFF2BD6, 0xFFFFFFFF, 0xFF08080F},
            {0xFF8A2A0C, 0xFFFFC145, 0xFFFFF3C4, 0xFF140A08},
            {0xFF3A78B8, 0xFFE8F6FF, 0xFFFFFFFF, 0xFF0B1620},
            {0xFF1D1D1D, 0xFF4A4A7A, 0xFFC0392B, 0xFFF4EFE4},
            {0xFFB8860B, 0xFFFFE08A, 0xFFFFFFFF, 0xFF16121C},
            {0xFF4A3A22, 0xFF7C9A3A, 0xFFD9822B, 0xFFEFEAD8}};

    public static final String[] MODE_NAMES = {"By branch", "Along path", "Rainbow", "Solid"};

    public static void applyPalette(Design d, int p) {
        d.trunk = PALS[p][0];
        d.tip = PALS[p][1];
        d.bloom = PALS[p][2];
        d.bg = PALS[p][3];
    }

    public static int paletteOf(Design d) {
        for (int i = 0; i < PALS.length; i++) {
            if (PALS[i][0] == d.trunk && PALS[i][1] == d.tip && PALS[i][2] == d.bloom && PALS[i][3] == d.bg) return i;
        }
        return -1;
    }

    private static Design p(String name, String axiom, String rules, float angle, int iter, float start,
                            float angJit, float lenJit, float shrink, float thick, float taper,
                            int pal, int mode, boolean tips) {
        Design d = new Design();
        d.name = name; d.axiom = axiom; d.rules = rules; d.angle = angle; d.iter = iter;
        d.start = start; d.angJit = angJit; d.lenJit = lenJit; d.shrink = shrink;
        d.thick = thick; d.taper = taper; d.mode = mode; d.tips = tips;
        d.seed = 7;
        applyPalette(d, pal);
        return d;
    }

    public static ArrayList<Design> all() {
        ArrayList<Design> l = new ArrayList<>();
        l.add(p("Fractal plant", "X", "X=F+[[X]-X]-F[-FX]+X\nF=FF", 25f, 5, 70f, 0, 0, 1f, 2.2f, 1f, 0, 0, false));
        l.add(p("Blossom tree", "F", "F=FF+[+F-F-F]-[-F+F+F]", 22.5f, 4, 90f, 6f, 0.15f, 1f, 4f, 0.8f, 1, 0, true));
        l.add(p("Wild weed", "X", "X=F[+X]F[-X]+X\nX=F[+X][-X]FX\nX=F[-X]F[+X]-X\nF=FF", 22f, 5, 90f, 8f, 0.2f, 1f, 1.8f, 0.9f, 0, 0, false));
        l.add(p("Twig tree", "F", "F=F[+F]F[-F]F", 25.7f, 4, 90f, 3f, 0.1f, 1f, 2.6f, 0.85f, 3, 0, true));
        l.add(p("Koch snowflake", "F++F++F", "F=F-F++F-F", 60f, 4, 0f, 0, 0, 1f, 2f, 1f, 4, 1, false));
        l.add(p("Dragon curve", "FX", "X=X+YF+\nY=-FX-Y", 90f, 11, 0f, 0, 0, 1f, 2f, 1f, 2, 2, false));
        l.add(p("Sierpinski", "F-G-G", "F=F-G+F+G-F\nG=GG", 120f, 6, 0f, 0, 0, 1f, 1.6f, 1f, 6, 1, false));
        l.add(p("Arrowhead", "F", "F=G-F-G\nG=F+G+F", 60f, 7, 0f, 0, 0, 1f, 1.8f, 1f, 3, 1, false));
        l.add(p("Hilbert", "A", "A=-BF+AFA+FB-\nB=+AF-BFB-FA+", 90f, 5, 0f, 0, 0, 1f, 3f, 1f, 2, 2, false));
        l.add(p("Gosper", "F", "F=F-G--G+F++FF+G-\nG=+F-GG--G-F++F+G", 60f, 4, 0f, 0, 0, 1f, 2f, 1f, 4, 2, false));
        l.add(p("Levy C", "F", "F=+F--F+", 45f, 12, 0f, 0, 0, 1f, 1.6f, 1f, 1, 1, false));
        l.add(p("Crystal", "F+F+F+F", "F=FF+F++F+F", 90f, 3, 0f, 0, 0, 1f, 2f, 1f, 7, 1, false));
        return l;
    }
}
