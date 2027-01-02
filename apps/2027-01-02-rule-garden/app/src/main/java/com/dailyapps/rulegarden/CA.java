package com.dailyapps.rulegarden;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.HashMap;
import java.util.Random;

final class CA {
    static final String[] PAL_NAMES = {"Night", "Ember", "Forest", "Ocean", "Paper", "Candy"};
    static final int[][] PALS = {
        {0xFF0E1116, 0xFF4FC3F7, 0xFFF06292},
        {0xFF120A08, 0xFFFFB300, 0xFFE53935},
        {0xFF0B140E, 0xFF9CCC65, 0xFF26A69A},
        {0xFF06121F, 0xFF29B6F6, 0xFF7E57C2},
        {0xFFF6F1E7, 0xFF3E2F25, 0xFFB5482E},
        {0xFF1A1030, 0xFFFF80AB, 0xFF80D8FF}
    };
    static final int CUSTOM_N = 512;

    static int lerp(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    static byte[][] lines(boolean tot, int rule, int code, int width, int seed, long rs,
                          boolean[] custom, boolean wrap, int rows) {
        byte[][] g = new byte[rows][width];
        byte[] cur = g[0];
        if (seed == 0) {
            cur[width / 2] = 1;
        } else if (seed == 1) {
            Random r = new Random(rs);
            for (int i = 0; i < width; i++) cur[i] = (byte) (tot ? r.nextInt(3) : (r.nextBoolean() ? 1 : 0));
        } else if (seed == 2) {
            Random r = new Random(rs);
            for (int i = 0; i < width; i++) if (r.nextInt(100) < 12) cur[i] = (byte) (tot ? 1 + r.nextInt(2) : 1);
        } else {
            int off = (CUSTOM_N - width) / 2;
            boolean any = false;
            for (int i = 0; i < width; i++) {
                if (custom[off + i]) { cur[i] = 1; any = true; }
            }
            if (!any) cur[width / 2] = 0;
        }
        for (int r = 1; r < rows; r++) {
            byte[] prev = g[r - 1];
            byte[] nx = g[r];
            for (int i = 0; i < width; i++) {
                int l = i > 0 ? prev[i - 1] : (wrap ? prev[width - 1] : 0);
                int c = prev[i];
                int rt = i < width - 1 ? prev[i + 1] : (wrap ? prev[0] : 0);
                if (!tot) {
                    nx[i] = (byte) ((rule >> (l * 4 + c * 2 + rt)) & 1);
                } else {
                    int s = l + c + rt;
                    int v = code;
                    for (int k = 0; k < s; k++) v /= 3;
                    nx[i] = (byte) (v % 3);
                }
            }
        }
        return g;
    }

    static Bitmap render(byte[][] g, float cs, int pal, boolean grad, boolean tot) {
        int rows = g.length, cols = g[0].length;
        int bw = Math.max(1, (int) Math.ceil(cols * cs));
        int bh = Math.max(1, (int) Math.ceil(rows * cs));
        Bitmap b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        int[] P = PALS[pal];
        c.drawColor(P[0]);
        Paint p = new Paint();
        for (int r = 0; r < rows; r++) {
            int rowCol = grad ? lerp(P[1], P[2], r / (float) rows) : P[1];
            int y0 = (int) (r * cs);
            int y1 = (int) Math.ceil((r + 1) * cs);
            for (int i = 0; i < cols; i++) {
                int v = g[r][i];
                if (v == 0) continue;
                int col = tot ? (v == 2 ? P[2] : P[1]) : rowCol;
                p.setColor(col);
                c.drawRect((int) (i * cs), y0, (int) Math.ceil((i + 1) * cs), y1, p);
            }
        }
        return b;
    }

    static String ruleNote(boolean tot, int rule) {
        if (tot) return "3-colour totalistic code " + rule;
        switch (rule) {
            case 0: return "everything dies";
            case 18: return "sparse Sierpinski-like triangles";
            case 22: return "nested triangles, chaotic";
            case 30: return "chaotic; Wolfram used it as a random number source";
            case 45: return "chaotic and irregular";
            case 54: return "complex, with moving gliders";
            case 60: return "Sierpinski triangle, skewed";
            case 90: return "Sierpinski triangle";
            case 102: return "Sierpinski triangle, mirrored";
            case 110: return "complex; proven Turing-complete";
            case 126: return "Sierpinski-like, chaotic";
            case 150: return "XOR of all three; fractal";
            case 170: return "shifts the pattern left";
            case 184: return "traffic-flow model";
            case 204: return "identity: nothing changes";
            case 240: return "shifts the pattern right";
            case 255: return "everything fills";
            default: return "Wolfram elementary rule";
        }
    }

    static HashMap<String, String> kv(String s) {
        HashMap<String, String> m = new HashMap<>();
        String[] t = s.trim().split("\\s+");
        for (int i = 1; i < t.length; i++) {
            int k = t[i].indexOf('=');
            if (k > 0) m.put(t[i].substring(0, k), t[i].substring(k + 1));
        }
        return m;
    }

    static int gi(HashMap<String, String> m, String k, int d) {
        try {
            return Integer.parseInt(m.get(k));
        } catch (Exception e) {
            return d;
        }
    }

    static long gl(HashMap<String, String> m, String k, long d) {
        try {
            return Long.parseLong(m.get(k));
        } catch (Exception e) {
            return d;
        }
    }
}
