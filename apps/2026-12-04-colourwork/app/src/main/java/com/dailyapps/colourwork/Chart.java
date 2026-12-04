package com.dailyapps.colourwork;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * One colourwork chart = one pattern repeat. Cells are stored top row first
 * (y = 0 is the top of the chart); knitting row numbers count from the bottom.
 */
final class Chart {
    static final int MAX_COLOURS = 8;
    static final int MAX_SIZE = 80;
    static final String LETTERS = "ABCDEFGH";

    String id = "";
    String name = "Untitled";
    int w, h;
    int[] cells;
    int[] palette;
    float gaugeSts = 28f;   // stitches per 10 cm
    float gaugeRows = 32f;  // rows per 10 cm
    int knitRow = 0;        // 0-based knitting row (0 = bottom row)
    boolean flat = false;   // false = in the round, true = flat (RS/WS)
    long modified;

    Chart(int w, int h) {
        this.w = w;
        this.h = h;
        cells = new int[w * h];
        palette = new int[]{0xFFF2EBDD, 0xFF2B3A67};
    }

    int get(int x, int y) {
        if (x < 0 || y < 0 || x >= w || y >= h) return 0;
        return cells[y * w + x];
    }

    void set(int x, int y, int c) {
        if (x < 0 || y < 0 || x >= w || y >= h) return;
        cells[y * w + x] = c;
    }

    /** Knitting row number (1-based from the bottom) for storage row y. */
    int rowNumber(int y) {
        return h - y;
    }

    int yForKnitRow(int r) {
        return h - 1 - r;
    }

    Chart copy() {
        Chart c = new Chart(w, h);
        c.id = id;
        c.name = name;
        c.cells = cells.clone();
        c.palette = palette.clone();
        c.gaugeSts = gaugeSts;
        c.gaugeRows = gaugeRows;
        c.knitRow = knitRow;
        c.flat = flat;
        c.modified = modified;
        return c;
    }

    /** Resize keeping the bottom-left corner anchored (row 1, stitch 1). */
    void resize(int nw, int nh) {
        nw = Math.max(2, Math.min(MAX_SIZE, nw));
        nh = Math.max(1, Math.min(MAX_SIZE, nh));
        int[] n = new int[nw * nh];
        for (int y = 0; y < nh; y++) {
            int oy = y - (nh - h);
            for (int x = 0; x < nw; x++) {
                int ox = x - (nw - w);
                // anchor right edge too, since stitch 1 is on the right
                if (ox >= 0 && oy >= 0 && ox < w && oy < h) n[y * nw + x] = cells[oy * w + ox];
            }
        }
        w = nw;
        h = nh;
        cells = n;
        if (knitRow >= h) knitRow = h - 1;
    }

    void shift(int dx, int dy) {
        int[] n = new int[w * h];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int nx = ((x + dx) % w + w) % w;
                int ny = ((y + dy) % h + h) % h;
                n[ny * w + nx] = cells[y * w + x];
            }
        cells = n;
    }

    void flipH() {
        int[] n = new int[w * h];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) n[y * w + (w - 1 - x)] = cells[y * w + x];
        cells = n;
    }

    void flipV() {
        int[] n = new int[w * h];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) n[(h - 1 - y) * w + x] = cells[y * w + x];
        cells = n;
    }

    void swapColours(int a, int b) {
        for (int i = 0; i < cells.length; i++) {
            if (cells[i] == a) cells[i] = b;
            else if (cells[i] == b) cells[i] = a;
        }
        int t = palette[a];
        palette[a] = palette[b];
        palette[b] = t;
    }

    /** Remove palette entry idx, remapping its cells to replacement. */
    void removeColour(int idx, int replacement) {
        if (palette.length <= 2) return;
        int[] np = new int[palette.length - 1];
        for (int i = 0, j = 0; i < palette.length; i++) if (i != idx) np[j++] = palette[i];
        int rep = replacement > idx ? replacement - 1 : replacement;
        for (int i = 0; i < cells.length; i++) {
            int c = cells[i];
            if (c == idx) cells[i] = rep;
            else if (c > idx) cells[i] = c - 1;
        }
        palette = np;
    }

    int addColour(int argb) {
        if (palette.length >= MAX_COLOURS) return -1;
        int[] np = new int[palette.length + 1];
        System.arraycopy(palette, 0, np, 0, palette.length);
        np[palette.length] = argb;
        palette = np;
        return palette.length - 1;
    }

    // ---------------------------------------------------------------- analysis

    int rowColourCount(int y) {
        boolean[] seen = new boolean[MAX_COLOURS];
        int n = 0;
        for (int x = 0; x < w; x++) {
            int c = get(x, y);
            if (c >= 0 && c < MAX_COLOURS && !seen[c]) {
                seen[c] = true;
                n++;
            }
        }
        return n;
    }

    /** Longest float (carried strand, in stitches) in a row, worked in the round so the row wraps. */
    int longestFloat(int y) {
        int best = 0;
        for (int c = 0; c < palette.length; c++) {
            int[] g = floatGaps(y, c);
            for (int v : g) best = Math.max(best, v);
        }
        return best;
    }

    /** For colour c in row y returns the length of every gap between consecutive uses (cyclic). */
    int[] floatGaps(int y, int c) {
        int first = -1;
        int count = 0;
        for (int x = 0; x < w; x++) if (get(x, y) == c) {
            if (first < 0) first = x;
            count++;
        }
        if (count == 0 || count == w) return new int[0];
        int[] gaps = new int[count];
        int gi = 0;
        int prev = first;
        for (int k = 1; k <= w; k++) {
            int x = (first + k) % w;
            if (get(x, y) == c) {
                int gap = (x - prev - 1 + w) % w;
                gaps[gi++] = gap;
                prev = x;
                if (gi >= count) break;
            }
        }
        return gaps;
    }

    /** Marks cells that sit under a float longer than maxFloat. */
    boolean[] longFloatCells(int maxFloat) {
        boolean[] f = new boolean[w * h];
        for (int y = 0; y < h; y++) {
            for (int c = 0; c < palette.length; c++) {
                int first = -1, count = 0;
                for (int x = 0; x < w; x++) if (get(x, y) == c) {
                    if (first < 0) first = x;
                    count++;
                }
                if (count == 0 || count == w) continue;
                int prev = first;
                int seen = 0;
                for (int k = 1; k <= w && seen < count; k++) {
                    int x = (first + k) % w;
                    if (get(x, y) == c) {
                        int gap = (x - prev - 1 + w) % w;
                        if (gap > maxFloat) {
                            for (int j = 1; j <= gap; j++) f[y * w + (prev + j) % w] = true;
                        }
                        prev = x;
                        seen++;
                    }
                }
            }
        }
        return f;
    }

    int[] counts() {
        int[] n = new int[palette.length];
        for (int c : cells) if (c >= 0 && c < n.length) n[c]++;
        return n;
    }

    /** Total float length in stitches carried by colour c across one repeat. */
    int floatStitches(int c) {
        int total = 0;
        for (int y = 0; y < h; y++) {
            int[] g = floatGaps(y, c);
            for (int v : g) total += v;
        }
        return total;
    }

    int rowsUsing(int c) {
        int n = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) if (get(x, y) == c) {
                n++;
                break;
            }
        }
        return n;
    }

    /** True if row r (0-based knitting row) is read right-to-left. */
    boolean rightToLeft(int r) {
        return !flat || r % 2 == 0;
    }

    /** Run-length instructions for knitting row r, in the order you knit it. */
    String rowInstructions(int r) {
        int y = yForKnitRow(r);
        boolean rtl = rightToLeft(r);
        StringBuilder sb = new StringBuilder();
        int runC = -1, run = 0;
        for (int i = 0; i < w; i++) {
            int x = rtl ? (w - 1 - i) : i;
            int c = get(x, y);
            if (c == runC) run++;
            else {
                if (run > 0) appendRun(sb, run, runC);
                runC = c;
                run = 1;
            }
        }
        if (run > 0) appendRun(sb, run, runC);
        return sb.toString();
    }

    private static void appendRun(StringBuilder sb, int run, int c) {
        if (sb.length() > 0) sb.append(",  ");
        sb.append(run).append(' ').append(LETTERS.charAt(Math.max(0, Math.min(7, c))));
    }

    // ------------------------------------------------------------ persistence

    JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("v", 1);
        o.put("id", id);
        o.put("name", name);
        o.put("w", w);
        o.put("h", h);
        o.put("gs", (double) gaugeSts);
        o.put("gr", (double) gaugeRows);
        o.put("kr", knitRow);
        o.put("flat", flat);
        o.put("mod", modified);
        JSONArray p = new JSONArray();
        for (int c : palette) p.put(String.format("%06X", c & 0xFFFFFF));
        o.put("pal", p);
        StringBuilder sb = new StringBuilder(cells.length);
        for (int c : cells) sb.append((char) ('0' + c));
        o.put("cells", sb.toString());
        return o;
    }

    static Chart fromJson(JSONObject o) throws JSONException {
        int w = Math.max(2, Math.min(MAX_SIZE, o.getInt("w")));
        int h = Math.max(1, Math.min(MAX_SIZE, o.getInt("h")));
        Chart c = new Chart(w, h);
        c.id = o.optString("id", "");
        c.name = o.optString("name", "Untitled");
        c.gaugeSts = (float) o.optDouble("gs", 28);
        c.gaugeRows = (float) o.optDouble("gr", 32);
        if (c.gaugeSts < 1) c.gaugeSts = 28;
        if (c.gaugeRows < 1) c.gaugeRows = 32;
        c.knitRow = Math.max(0, Math.min(h - 1, o.optInt("kr", 0)));
        c.flat = o.optBoolean("flat", false);
        c.modified = o.optLong("mod", 0);
        JSONArray p = o.getJSONArray("pal");
        int n = Math.max(2, Math.min(MAX_COLOURS, p.length()));
        c.palette = new int[n];
        for (int i = 0; i < n; i++) {
            int col = 0xFF888888;
            if (i < p.length()) {
                try {
                    col = 0xFF000000 | Integer.parseInt(p.getString(i), 16);
                } catch (NumberFormatException e) {
                    col = 0xFF888888;
                }
            }
            c.palette[i] = col;
        }
        String s = o.optString("cells", "");
        for (int i = 0; i < c.cells.length && i < s.length(); i++) {
            int v = s.charAt(i) - '0';
            if (v < 0 || v >= n) v = 0;
            c.cells[i] = v;
        }
        return c;
    }

    String toCode() {
        try {
            JSONObject o = toJson();
            o.remove("id");
            o.remove("kr");
            o.remove("mod");
            return "COLOURWORK:" + o.toString();
        } catch (JSONException e) {
            return "";
        }
    }

    static Chart fromCode(String code) {
        if (code == null) return null;
        String s = code.trim();
        int i = s.indexOf('{');
        int j = s.lastIndexOf('}');
        if (i < 0 || j <= i) return null;
        try {
            return fromJson(new JSONObject(s.substring(i, j + 1)));
        } catch (JSONException e) {
            return null;
        }
    }
}
