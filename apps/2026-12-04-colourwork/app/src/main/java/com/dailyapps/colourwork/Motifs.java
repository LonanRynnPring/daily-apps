package com.dailyapps.colourwork;

import java.util.Random;

/** Yarn shades, palettes and the procedural Fair Isle motif generator. */
final class Motifs {
    private Motifs() {}

    static final String[] SHADE_NAMES = {
            "Natural", "Cream", "Oatmeal", "Fawn", "Moorit", "Shaela", "Charcoal", "Black",
            "Madder", "Poppy", "Rose", "Pumpkin", "Mustard", "Lemon", "Moss", "Bottle",
            "Sage", "Teal", "Sky", "Cornflower", "Indigo", "Navy", "Heather", "Plum"};
    static final int[] SHADES = {
            0xFFF2EBDD, 0xFFFFF6E0, 0xFFD9CBB0, 0xFFB89B72, 0xFF6E4A33, 0xFF5B5552, 0xFF3A3A3C, 0xFF1E1C1B,
            0xFFA8322D, 0xFFD9472B, 0xFFD98A97, 0xFFDB7A2C, 0xFFD4A62A, 0xFFE9D86A, 0xFF6E7B3A, 0xFF2F5A3C,
            0xFF9BAE8C, 0xFF2C7378, 0xFF8DB7D6, 0xFF5B7DC2, 0xFF2B3A67, 0xFF1F2742, 0xFF8E6E96, 0xFF5E2F4E};

    static final String[] PALETTE_NAMES = {"Shetland", "Nordic", "Autumn", "Sea", "Hedgerow", "Monochrome"};
    static final int[][] PALETTES = {
            {0xFFF2EBDD, 0xFF6E4A33, 0xFFA8322D, 0xFFD4A62A, 0xFF2B3A67, 0xFF5B5552},
            {0xFFFFF6E0, 0xFFA8322D, 0xFF1F2742, 0xFF5B7DC2, 0xFF1E1C1B, 0xFFD9CBB0},
            {0xFFD9CBB0, 0xFF6E4A33, 0xFFDB7A2C, 0xFF6E7B3A, 0xFFD4A62A, 0xFF5E2F4E},
            {0xFFF2EBDD, 0xFF1F2742, 0xFF2C7378, 0xFF8DB7D6, 0xFF5B7DC2, 0xFF9BAE8C},
            {0xFFFFF6E0, 0xFF2F5A3C, 0xFFD98A97, 0xFF5E2F4E, 0xFF8E6E96, 0xFFE9D86A},
            {0xFFF2EBDD, 0xFF1E1C1B, 0xFF5B5552, 0xFF3A3A3C, 0xFFB89B72, 0xFFD9CBB0}};

    static final String[] STYLES = {"Random band", "Star", "Snowflake", "Diamonds", "Zigzag", "Checks", "Peerie"};

    static String shadeName(int argb) {
        for (int i = 0; i < SHADES.length; i++) if ((SHADES[i] & 0xFFFFFF) == (argb & 0xFFFFFF)) return SHADE_NAMES[i];
        return Ui.hex(argb);
    }

    static Chart generate(int style, int w, int h, int colours, int[] pal, int maxFloat, long seed) {
        Random rnd = new Random(seed);
        if (style == 6) { // peerie: small band
            h = Math.min(h, 7);
            if (h < 3) h = 3;
        }
        w = Math.max(2, Math.min(Chart.MAX_SIZE, w));
        h = Math.max(1, Math.min(Chart.MAX_SIZE, h));
        boolean[] m = new boolean[w * h];
        double cx = (w - 1) / 2.0, cy = (h - 1) / 2.0;
        switch (style) {
            case 1: { // octagram: union of a square and a diamond
                double r = Math.min(w, h) / 2.0 - 0.5;
                double inner = r * (0.25 + rnd.nextDouble() * 0.2);
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        double dx = Math.abs(x - cx), dy = Math.abs(y - cy);
                        boolean sq = dx <= r * 0.68 && dy <= r * 0.68;
                        boolean di = dx + dy <= r;
                        boolean hole = dx + dy <= inner && !(dx < 0.6 && dy < 0.6);
                        m[y * w + x] = (sq || di) && !hole;
                    }
                break;
            }
            case 2: { // snowflake: random octant mirrored 8 ways
                int half = (Math.min(w, h) + 1) / 2;
                boolean[][] oct = new boolean[half][half];
                for (int b = 0; b < half; b++)
                    for (int a = 0; a <= b; a++) {
                        double p = (a == 0 || a == b) ? 0.6 : 0.4;
                        oct[a][b] = rnd.nextDouble() < p;
                    }
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        int dx = (int) Math.round(Math.abs(x - cx) - (w % 2 == 0 ? 0.5 : 0));
                        int dy = (int) Math.round(Math.abs(y - cy) - (h % 2 == 0 ? 0.5 : 0));
                        int a = Math.min(dx, dy), b = Math.max(dx, dy);
                        if (b < half) m[y * w + x] = oct[a][b];
                    }
                break;
            }
            case 3: { // diamond lattice with centres
                double sx = Math.max(1, w / 2.0), sy = Math.max(1, h / 2.0);
                double t = 0.7 / Math.min(sx, sy);
                double ring = 0.75 + rnd.nextDouble() * 0.15;
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        double s = Math.abs(x - cx) / sx + Math.abs(y - cy) / sy;
                        m[y * w + x] = Math.abs(s - ring) <= t || s <= 0.28 || s >= 1.7;
                    }
                break;
            }
            case 4: { // zigzag bands
                int amp = Math.max(1, w / 2);
                int period = Math.max(3, h / 2);
                int thick = Math.max(1, period / 3);
                int off = rnd.nextInt(period);
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        int tri = Math.abs((x % (2 * amp)) - amp);
                        m[y * w + x] = ((y + tri + off) % period) < thick;
                    }
                break;
            }
            case 5: { // checks
                int s = 2 + rnd.nextInt(2);
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) m[y * w + x] = ((x / s) + (y / s)) % 2 == 0;
                break;
            }
            default: { // random band / peerie: random quarter, smoothed, mirrored both ways
                int qw = (w + 1) / 2, qh = (h + 1) / 2;
                boolean[] q = new boolean[qw * qh];
                double dens = 0.38 + rnd.nextDouble() * 0.15;
                for (int i = 0; i < q.length; i++) q[i] = rnd.nextDouble() < dens;
                for (int pass = 0; pass < 2; pass++) {
                    boolean[] n = new boolean[q.length];
                    for (int y = 0; y < qh; y++)
                        for (int x = 0; x < qw; x++) {
                            int on = 0, tot = 0;
                            for (int yy = y - 1; yy <= y + 1; yy++)
                                for (int xx = x - 1; xx <= x + 1; xx++) {
                                    int ax = xx < 0 ? 0 : (xx >= qw ? qw - 1 : xx);
                                    int ay = yy < 0 ? 0 : (yy >= qh ? qh - 1 : yy);
                                    tot++;
                                    if (q[ay * qw + ax]) on++;
                                }
                            n[y * qw + x] = on * 2 > tot || (on * 2 == tot && q[y * qw + x]);
                        }
                    // keep some detail: xor a few random cells back in
                    for (int i = 0; i < n.length; i++) if (rnd.nextDouble() < 0.12) n[i] = !n[i];
                    q = n;
                }
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        int qx = x < qw ? x : w - 1 - x;
                        int qy = y < qh ? y : h - 1 - y;
                        m[y * w + x] = q[qy * qw + qx];
                    }
                break;
            }
        }
        fixFloats(m, w, h, Math.max(2, maxFloat));

        Chart c = new Chart(w, h);
        colours = Math.max(2, Math.min(Math.min(6, pal.length), colours));
        c.palette = new int[colours];
        System.arraycopy(pal, 0, c.palette, 0, colours);
        // classic Fair Isle shading: the pattern colour changes in bands that
        // are symmetric about the centre row, background stays the same
        int motifCols = colours - 1;
        double halfH = Math.max(1.0, h / 2.0);
        double band = Math.max(1.0, Math.ceil(halfH / motifCols));
        int bgAlt = colours >= 4 ? colours - 1 : 0;
        if (colours >= 4) motifCols = colours - 2;
        for (int y = 0; y < h; y++) {
            int d = (int) Math.floor(Math.abs(y - cy) + 0.01);
            int bandIdx = (int) (d / band);
            int motif = 1 + (bandIdx % Math.max(1, motifCols));
            int bg = (colours >= 4 && bandIdx % 2 == 1) ? bgAlt : 0;
            for (int x = 0; x < w; x++) c.cells[y * w + x] = m[y * w + x] ? motif : bg;
        }
        c.name = STYLES[style] + " " + w + "×" + h;
        return c;
    }

    /** Break up runs longer than maxFloat in each row (cyclic, keeping left-right symmetry). */
    static void fixFloats(boolean[] m, int w, int h, int maxFloat) {
        for (int y = 0; y < h; y++) {
            for (int iter = 0; iter < 30; iter++) {
                int on = 0;
                for (int x = 0; x < w; x++) if (m[y * w + x]) on++;
                if (on == 0 || on == w) break;
                // find a run start: a cell different from its left neighbour
                int start = -1;
                for (int x = 0; x < w; x++) {
                    int l = (x - 1 + w) % w;
                    if (m[y * w + x] != m[y * w + l]) {
                        start = x;
                        break;
                    }
                }
                if (start < 0) break;
                boolean changed = false;
                int i = 0;
                while (i < w) {
                    int x0 = (start + i) % w;
                    boolean v = m[y * w + x0];
                    int len = 1;
                    while (len < w && m[y * w + (start + i + len) % w] == v) len++;
                    if (len > maxFloat) {
                        int mid = (start + i + len / 2) % w;
                        m[y * w + mid] = !v;
                        m[y * w + (w - 1 - mid)] = !v;
                        changed = true;
                        break;
                    }
                    i += len;
                }
                if (!changed) break;
            }
        }
    }

    static Chart[] presets() {
        Chart a = generate(1, 17, 17, 3, PALETTES[1], 5, 11);
        a.name = "Eight-point star";
        Chart b = generate(0, 24, 13, 5, PALETTES[0], 5, 7);
        b.name = "Shetland band";
        Chart c = generate(6, 8, 5, 2, PALETTES[2], 4, 3);
        c.name = "Peerie";
        Chart d = generate(2, 15, 15, 3, PALETTES[3], 5, 21);
        d.name = "Snowflake";
        Chart e = generate(4, 12, 8, 3, PALETTES[4], 5, 5);
        e.name = "Zigzag";
        Chart f = generate(3, 16, 16, 4, PALETTES[5], 5, 9);
        f.name = "Diamond lattice";
        return new Chart[]{a, b, c, d, e, f};
    }
}
