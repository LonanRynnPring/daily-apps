package com.dailyapps.loomdraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** A weaving draft for a rising-shed loom: threading, tie-up, treadling and colours. */
public class Draft {
    public static final int MAX_SHAFTS = 16;
    public static final int MAX_THREADS = 96;
    public static final int COLORS = 8;

    public String name = "Untitled";
    public int shafts = 4;
    public int treadles = 4;
    /** Shaft (0-based) for each warp end; -1 means not threaded. */
    public int[] threading = new int[16];
    /** Treadle (0-based) for each weft pick; -1 means no treadle. */
    public int[] treadling = new int[16];
    /** For each treadle, a bit mask of the shafts it raises. */
    public int[] tieup = new int[MAX_SHAFTS];
    public int[] warpColor = new int[16];
    public int[] weftColor = new int[16];
    public int[] palette = {
            0xFF1F3A5F, 0xFFF2E8D5, 0xFFB23A48, 0xFFE0A100,
            0xFF2E7D5B, 0xFF222222, 0xFF6C5B9E, 0xFF5AA9C9};

    public int ends() { return threading.length; }

    public int picks() { return treadling.length; }

    /** True if the warp thread is on top at this crossing. */
    public boolean warpUp(int end, int pick) {
        int s = threading[end];
        int t = treadling[pick];
        return s >= 0 && t >= 0 && (tieup[t] >> s & 1) != 0;
    }

    public Draft copy() {
        Draft d = new Draft();
        d.name = name;
        d.shafts = shafts;
        d.treadles = treadles;
        d.threading = threading.clone();
        d.treadling = treadling.clone();
        d.tieup = tieup.clone();
        d.warpColor = warpColor.clone();
        d.weftColor = weftColor.clone();
        d.palette = palette.clone();
        return d;
    }

    private static int[] resized(int[] a, int n) {
        int[] r = new int[n];
        for (int i = 0; i < n; i++) r[i] = a[i % a.length];
        return r;
    }

    public void setEnds(int n) {
        n = clamp(n, 2, MAX_THREADS);
        threading = resized(threading, n);
        warpColor = resized(warpColor, n);
    }

    public void setPicks(int n) {
        n = clamp(n, 2, MAX_THREADS);
        treadling = resized(treadling, n);
        weftColor = resized(weftColor, n);
    }

    public void setShafts(int n) {
        shafts = clamp(n, 2, MAX_SHAFTS);
        for (int i = 0; i < threading.length; i++) if (threading[i] >= shafts) threading[i] %= shafts;
        for (int i = 0; i < tieup.length; i++) tieup[i] &= (1 << shafts) - 1;
    }

    public void setTreadles(int n) {
        treadles = clamp(n, 2, MAX_SHAFTS);
        for (int i = 0; i < treadling.length; i++) if (treadling[i] >= treadles) treadling[i] %= treadles;
    }

    public static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ---------------------------------------------------------------- generators

    /** Position i of a zig-zag running 0..n-1..1, repeating. */
    private static int point(int i, int n) {
        int period = Math.max(1, 2 * n - 2);
        int k = i % period;
        return k < n ? k : period - k;
    }

    public static final String[] THREADINGS = {"Straight", "Point", "Broken", "Rosepath", "Blocks", "Random walk"};

    public void makeThreading(int kind, Random rnd) {
        int n = shafts;
        int walk = 0;
        for (int i = 0; i < threading.length; i++) {
            int s;
            switch (kind) {
                case 1: s = point(i, n); break;
                case 2: {
                    // straight run with every other group reversed
                    int g = i / n;
                    s = g % 2 == 0 ? i % n : n - 1 - (i % n);
                    break;
                }
                case 3: {
                    int len = 2 * n - 1;
                    int k = i % len;
                    s = k < n ? k : (k == len - 1 ? 0 : len - 1 - k);
                    break;
                }
                case 4: s = ((i / 4) % Math.max(1, n / 2)) * 2 + i % 2; break;
                case 5:
                    s = walk;
                    walk += rnd.nextBoolean() ? 1 : -1;
                    walk = (walk + n) % n;
                    break;
                default: s = i % n;
            }
            threading[i] = s % n;
        }
    }

    public static final String[] TREADLINGS = {"Straight", "Point", "As drawn in", "Reverse halfway", "Random walk"};

    public void makeTreadling(int kind, Random rnd) {
        int n = treadles;
        int walk = 0;
        int half = treadling.length / 2;
        for (int i = 0; i < treadling.length; i++) {
            int t;
            switch (kind) {
                case 1: t = point(i, n); break;
                case 2: t = Math.max(0, threading[i % threading.length]) % n; break;
                case 3: t = (i < half ? i : treadling.length - 1 - i) % n; break;
                case 4:
                    t = walk;
                    walk += rnd.nextBoolean() ? 1 : -1;
                    walk = (walk + n) % n;
                    break;
                default: t = i % n;
            }
            treadling[i] = t;
        }
    }

    public static final String[] TIEUPS = {"Plain (odd/even)", "Balanced twill", "Warp-faced twill",
            "Weft-faced twill", "Satin / broken", "Basket", "Random"};

    public void makeTieup(int kind, Random rnd) {
        treadles = shafts;
        int n = shafts;
        int step = 1;
        if (kind == 4) {
            step = 2;
            while (step < n - 1 && gcd(step, n) != 1) step++;
            if (gcd(step, n) != 1) step = 1;
        }
        for (int i = 0; i < MAX_SHAFTS; i++) tieup[i] = 0;
        for (int t = 0; t < n; t++) {
            int mask = 0;
            for (int s = 0; s < n; s++) {
                int k = ((s - t * step) % n + n) % n;
                boolean up;
                switch (kind) {
                    case 0: up = (s + t) % 2 == 0; break;
                    case 1: up = k < n / 2; break;
                    case 2: up = k < n - 1; break;
                    case 3: up = k == 0; break;
                    case 4:
                        if (n == 4) up = s == new int[]{0, 1, 3, 2}[t];
                        else up = k == 0;
                        break;
                    case 5: up = ((s / 2) + (t / 2)) % 2 == 0; break;
                    default: up = rnd.nextBoolean();
                }
                if (up) mask |= 1 << s;
            }
            if (kind == 6 && mask == 0) mask = 1 << rnd.nextInt(n);
            if (kind == 6 && mask == (1 << n) - 1) mask &= ~(1 << rnd.nextInt(n));
            tieup[t] = mask;
        }
        for (int i = 0; i < treadling.length; i++) if (treadling[i] >= treadles) treadling[i] %= treadles;
    }

    private static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    /** Colour the warp or weft in alternating stripes: a threads of colour ca, b of colour cb. */
    public static void stripes(int[] colors, int a, int ca, int b, int cb) {
        for (int i = 0; i < colors.length; i++) colors[i] = i % (a + b) < a ? ca : cb;
    }

    // ---------------------------------------------------------------- presets

    public static final String[] PRESETS = {"Plain weave gingham", "2/2 twill", "Herringbone",
            "Houndstooth", "Bird's eye", "Rosepath", "Basket check", "8-shaft satin",
            "Log cabin", "Diamond twill (8 shafts)"};

    public static Draft preset(int which) {
        Draft d = new Draft();
        Random r = new Random(7);
        d.name = PRESETS[which];
        switch (which) {
            case 0:
                d.shafts = 2;
                d.sized(32, 32);
                d.makeThreading(0, r);
                d.makeTieup(0, r);
                d.makeTreadling(0, r);
                stripes(d.warpColor, 8, 2, 8, 1);
                stripes(d.weftColor, 8, 2, 8, 1);
                break;
            case 1:
                d.sized(24, 24);
                d.makeThreading(0, r);
                d.makeTieup(1, r);
                d.makeTreadling(0, r);
                stripes(d.warpColor, 1, 0, 0, 0);
                stripes(d.weftColor, 1, 1, 0, 1);
                break;
            case 2:
                d.sized(32, 32);
                d.makeThreading(2, r);
                for (int i = 0; i < d.ends(); i++) {
                    d.threading[i] = (i / 8) % 2 == 0 ? i % 4 : 3 - i % 4;
                }
                d.makeTieup(1, r);
                d.makeTreadling(0, r);
                stripes(d.warpColor, 1, 5, 0, 5);
                stripes(d.weftColor, 1, 1, 0, 1);
                break;
            case 3:
                d.sized(32, 32);
                d.makeThreading(0, r);
                d.makeTieup(1, r);
                d.makeTreadling(0, r);
                stripes(d.warpColor, 4, 5, 4, 1);
                stripes(d.weftColor, 4, 5, 4, 1);
                break;
            case 4:
                d.sized(24, 24);
                d.makeThreading(1, r);
                d.makeTieup(1, r);
                d.makeTreadling(1, r);
                stripes(d.warpColor, 1, 0, 0, 0);
                stripes(d.weftColor, 1, 1, 0, 1);
                break;
            case 5:
                d.sized(28, 28);
                d.makeThreading(3, r);
                d.makeTieup(1, r);
                d.makeTreadling(2, r);
                stripes(d.warpColor, 1, 2, 0, 2);
                stripes(d.weftColor, 1, 1, 0, 1);
                break;
            case 6:
                d.sized(32, 32);
                d.makeThreading(4, r);
                d.makeTieup(5, r);
                d.makeTreadling(0, r);
                for (int i = 0; i < d.picks(); i++) d.treadling[i] = (i / 4 % 2) * 2 + i % 2;
                stripes(d.warpColor, 8, 4, 8, 3);
                stripes(d.weftColor, 8, 4, 8, 3);
                break;
            case 7:
                d.shafts = 8;
                d.sized(32, 32);
                d.makeThreading(0, r);
                d.makeTieup(4, r);
                d.makeTreadling(0, r);
                stripes(d.warpColor, 1, 6, 0, 6);
                stripes(d.weftColor, 1, 1, 0, 1);
                break;
            case 8:
                d.shafts = 2;
                d.sized(32, 32);
                d.makeThreading(0, r);
                d.makeTieup(0, r);
                d.makeTreadling(0, r);
                for (int i = 0; i < 32; i++) {
                    // alternate dark/light, swapping the order every 8 threads
                    int c = ((i + i / 8) % 2 == 0) ? 0 : 3;
                    d.warpColor[i] = c;
                    d.weftColor[i] = c;
                }
                break;
            default:
                d.shafts = 8;
                d.sized(42, 42);
                d.makeThreading(1, r);
                d.makeTieup(1, r);
                d.makeTreadling(1, r);
                stripes(d.warpColor, 1, 4, 0, 4);
                stripes(d.weftColor, 1, 1, 0, 1);
                break;
        }
        return d;
    }

    private void sized(int ends, int picks) {
        threading = new int[ends];
        warpColor = new int[ends];
        treadling = new int[picks];
        weftColor = new int[picks];
    }

    // ---------------------------------------------------------------- analysis

    /**
     * Longest float over the repeated cloth. warp: along warp threads, else along weft.
     * front: the face side. Returns -1 if some thread never interlaces.
     */
    public int longestFloat(boolean warp, boolean front) {
        int threads = warp ? ends() : picks();
        int len = warp ? picks() : ends();
        int best = 0;
        boolean loose = false;
        for (int a = 0; a < threads; a++) {
            int run = 0;
            int max = 0;
            for (int i = 0; i < len * 2; i++) {
                boolean up = warp ? warpUp(a, i % len) : warpUp(i % len, a);
                boolean showing = warp ? (up == front) : (up != front);
                run = showing ? run + 1 : 0;
                max = Math.max(max, run);
            }
            if (max >= len * 2) loose = true;
            else best = Math.max(best, max);
        }
        return loose ? -1 : best;
    }

    /** Percentage of crossings where the warp is on top. */
    public int warpPercent() {
        int n = 0;
        for (int e = 0; e < ends(); e++)
            for (int p = 0; p < picks(); p++) if (warpUp(e, p)) n++;
        return Math.round(100f * n / (ends() * picks()));
    }

    // ---------------------------------------------------------------- WIF

    public String toWif() {
        StringBuilder b = new StringBuilder();
        b.append("[WIF]\nVersion=1.1\nDate=April 20, 1997\nDevelopers=wif@mhsoft.com\n");
        b.append("Source Program=Loom Draft\n");
        b.append("[CONTENTS]\nCOLOR PALETTE=true\nTEXT=true\nWEAVING=true\nWARP=true\nWEFT=true\n");
        b.append("COLOR TABLE=true\nTHREADING=true\nTIEUP=true\nTREADLING=true\n");
        b.append("WARP COLORS=true\nWEFT COLORS=true\n");
        b.append("[TEXT]\nTitle=").append(name.replace('\n', ' ')).append('\n');
        b.append("[WEAVING]\nShafts=").append(shafts).append("\nTreadles=").append(treadles)
                .append("\nRising Shed=true\n");
        b.append("[WARP]\nThreads=").append(ends()).append('\n');
        b.append("[WEFT]\nThreads=").append(picks()).append('\n');
        b.append("[COLOR PALETTE]\nEntries=").append(COLORS).append("\nRange=0,255\n[COLOR TABLE]\n");
        for (int i = 0; i < COLORS; i++) {
            int c = palette[i];
            b.append(i + 1).append('=').append(c >> 16 & 255).append(',')
                    .append(c >> 8 & 255).append(',').append(c & 255).append('\n');
        }
        b.append("[THREADING]\n");
        for (int i = 0; i < ends(); i++)
            if (threading[i] >= 0) b.append(i + 1).append('=').append(threading[i] + 1).append('\n');
        b.append("[TIEUP]\n");
        for (int t = 0; t < treadles; t++) {
            b.append(t + 1).append('=');
            String sep = "";
            for (int s = 0; s < shafts; s++) {
                if ((tieup[t] >> s & 1) != 0) {
                    b.append(sep).append(s + 1);
                    sep = ",";
                }
            }
            b.append('\n');
        }
        b.append("[TREADLING]\n");
        for (int i = 0; i < picks(); i++)
            if (treadling[i] >= 0) b.append(i + 1).append('=').append(treadling[i] + 1).append('\n');
        b.append("[WARP COLORS]\n");
        for (int i = 0; i < ends(); i++) b.append(i + 1).append('=').append(warpColor[i] + 1).append('\n');
        b.append("[WEFT COLORS]\n");
        for (int i = 0; i < picks(); i++) b.append(i + 1).append('=').append(weftColor[i] + 1).append('\n');
        return b.toString();
    }

    private static class Section {
        final List<String[]> rows = new ArrayList<>();

        String get(String key) {
            for (String[] r : rows) if (r[0].equalsIgnoreCase(key)) return r[1];
            return null;
        }

        int num(String key, int def) {
            String v = get(key);
            if (v == null) return def;
            try {
                return Integer.parseInt(v.trim());
            } catch (NumberFormatException e) {
                return def;
            }
        }
    }

    private static Section section(String text, String name) {
        Section s = new Section();
        boolean in = false;
        for (String line : text.split("\\r?\\n|\\r")) {
            line = line.trim();
            if (line.startsWith("[")) {
                in = line.toUpperCase(Locale.ROOT).equals("[" + name + "]");
            } else if (in && !line.startsWith(";")) {
                int eq = line.indexOf('=');
                if (eq > 0) s.rows.add(new String[]{line.substring(0, eq).trim(), line.substring(eq + 1).trim()});
            }
        }
        return s;
    }

    private static int[] ints(String v) {
        String[] parts = v.split(",");
        int[] out = new int[parts.length];
        int n = 0;
        for (String p : parts) {
            try {
                out[n] = Integer.parseInt(p.trim());
                n++;
            } catch (NumberFormatException ignored) {
                // skip blanks
            }
        }
        int[] r = new int[n];
        System.arraycopy(out, 0, r, 0, n);
        return r;
    }

    /** Parse a WIF file (including lift plans). Throws IllegalArgumentException with a reason. */
    public static Draft fromWif(String text) {
        Section weaving = section(text, "WEAVING");
        int ends = section(text, "WARP").num("Threads", 0);
        int picks = section(text, "WEFT").num("Threads", 0);
        Section thr = section(text, "THREADING");
        if (ends <= 0 || picks <= 0 || thr.rows.isEmpty()) {
            throw new IllegalArgumentException("That doesn't look like a WIF draft.");
        }
        if (ends > MAX_THREADS || picks > MAX_THREADS) {
            throw new IllegalArgumentException("Too big: up to " + MAX_THREADS + " ends and picks.");
        }
        Draft d = new Draft();
        String title = section(text, "TEXT").get("Title");
        d.name = title == null || title.length() == 0 ? "Imported" : title;
        d.shafts = weaving.num("Shafts", 4);
        if (d.shafts > MAX_SHAFTS) throw new IllegalArgumentException("Too many shafts (max 16).");
        d.shafts = Math.max(2, d.shafts);
        boolean rising = !"false".equalsIgnoreCase(weaving.get("Rising Shed"));
        int all = (1 << d.shafts) - 1;
        d.sized(Math.max(2, ends), Math.max(2, picks));
        for (int i = 0; i < d.ends(); i++) d.threading[i] = -1;
        for (String[] r : thr.rows) {
            int[] k = ints(r[0]);
            int[] v = ints(r[1]);
            if (k.length > 0 && v.length > 0 && k[0] >= 1 && k[0] <= d.ends() && v[0] >= 1 && v[0] <= d.shafts) {
                d.threading[k[0] - 1] = v[0] - 1;
            }
        }
        // Work out which shafts rise on every pick, then share treadles between equal picks.
        int[] lift = new int[d.picks()];
        Section liftplan = section(text, "LIFTPLAN");
        Section treadling = section(text, "TREADLING");
        Section tie = section(text, "TIEUP");
        boolean useLift = treadling.rows.isEmpty();
        for (String[] r : useLift ? liftplan.rows : treadling.rows) {
            int[] k = ints(r[0]);
            if (k.length == 0 || k[0] < 1 || k[0] > d.picks()) continue;
            int mask = 0;
            for (int v : ints(r[1])) {
                if (useLift) {
                    if (v >= 1 && v <= d.shafts) mask |= 1 << (v - 1);
                } else {
                    String tv = tie.get(String.valueOf(v));
                    if (tv == null) continue;
                    for (int s : ints(tv)) if (s >= 1 && s <= d.shafts) mask |= 1 << (s - 1);
                }
            }
            lift[k[0] - 1] = rising || mask == 0 ? mask : all & ~mask;
        }
        List<Integer> masks = new ArrayList<>();
        // Keep the file's treadle order where possible.
        for (String[] r : tie.rows) {
            int mask = 0;
            for (int s : ints(r[1])) if (s >= 1 && s <= d.shafts) mask |= 1 << (s - 1);
            if (!rising && mask != 0) mask = all & ~mask;
            boolean used = false;
            for (int l : lift) if (l == mask) used = true;
            if (used && mask != 0 && !masks.contains(mask)) masks.add(mask);
        }
        for (int i = 0; i < d.picks(); i++) {
            if (lift[i] == 0) {
                d.treadling[i] = -1;
                continue;
            }
            if (!masks.contains(lift[i])) masks.add(lift[i]);
            d.treadling[i] = masks.indexOf(lift[i]);
        }
        if (masks.size() > MAX_SHAFTS) throw new IllegalArgumentException("Needs more than 16 treadles.");
        d.treadles = Math.max(2, masks.size());
        for (int i = 0; i < masks.size(); i++) d.tieup[i] = masks.get(i);
        // Colours
        Section table = section(text, "COLOR TABLE");
        int[] range = ints(section(text, "COLOR PALETTE").get("Range") == null
                ? "0,255" : section(text, "COLOR PALETTE").get("Range"));
        int top = range.length > 1 && range[1] > 0 ? range[1] : 255;
        List<Integer> used = new ArrayList<>();
        int warpDef = section(text, "WARP").get("Color") == null ? 1 : first(section(text, "WARP").get("Color"), 1);
        int weftDef = section(text, "WEFT").get("Color") == null ? 2 : first(section(text, "WEFT").get("Color"), 2);
        d.readColors(section(text, "WARP COLORS"), d.warpColor, warpDef, table, top, used);
        d.readColors(section(text, "WEFT COLORS"), d.weftColor, weftDef, table, top, used);
        return d;
    }

    private static int first(String v, int def) {
        int[] a = ints(v);
        return a.length > 0 ? a[0] : def;
    }

    private void readColors(Section s, int[] target, int def, Section table, int top, List<Integer> used) {
        for (int i = 0; i < target.length; i++) {
            String v = s.get(String.valueOf(i + 1));
            int index = v == null ? def : first(v, def);
            int slot = used.indexOf(index);
            if (slot < 0) {
                if (used.size() < COLORS) {
                    used.add(index);
                    slot = used.size() - 1;
                    String rgb = table.get(String.valueOf(index));
                    if (rgb != null) {
                        int[] c = ints(rgb);
                        if (c.length >= 3) {
                            palette[slot] = 0xFF000000 | clamp(c[0] * 255 / top, 0, 255) << 16
                                    | clamp(c[1] * 255 / top, 0, 255) << 8 | clamp(c[2] * 255 / top, 0, 255);
                        }
                    }
                } else {
                    slot = 0;
                }
            }
            target[i] = slot;
        }
    }
}
