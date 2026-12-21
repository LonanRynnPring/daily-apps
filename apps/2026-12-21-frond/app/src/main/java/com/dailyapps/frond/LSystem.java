package com.dailyapps.frond;

import android.graphics.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Random;

public class LSystem {
    public static final int MAX_CHARS = 250000;
    public static final int MAX_SEGS = 120000;

    public static HashMap<Character, ArrayList<String>> parseRules(String text) {
        HashMap<Character, ArrayList<String>> map = new HashMap<>();
        if (text == null) return map;
        String[] lines = text.split("[\\n;]");
        for (String line : lines) {
            String s = line.replace("->", "=").trim();
            int eq = s.indexOf('=');
            if (eq < 1) continue;
            String left = s.substring(0, eq).trim();
            if (left.length() != 1) continue;
            char key = left.charAt(0);
            String rhs = s.substring(eq + 1).replaceAll("\\s+", "");
            ArrayList<String> list = map.get(key);
            if (list == null) {
                list = new ArrayList<>();
                map.put(key, list);
            }
            list.add(rhs);
        }
        return map;
    }

    /** Expands the axiom; done[0] receives the number of iterations actually completed. */
    public static String expand(String axiom, HashMap<Character, ArrayList<String>> rules, int iter, Random rnd, int[] done) {
        String cur = axiom.replaceAll("\\s+", "");
        int d = 0;
        for (int i = 0; i < iter; i++) {
            StringBuilder sb = new StringBuilder();
            boolean over = false;
            for (int k = 0; k < cur.length(); k++) {
                char c = cur.charAt(k);
                ArrayList<String> r = rules.get(c);
                if (r == null) sb.append(c);
                else if (r.size() == 1) sb.append(r.get(0));
                else sb.append(r.get(rnd.nextInt(r.size())));
                if (sb.length() > MAX_CHARS) { over = true; break; }
            }
            if (over) break;
            cur = sb.toString();
            d = i + 1;
        }
        if (done != null) done[0] = d;
        return cur;
    }

    public static int sizeAt(String axiom, String rulesText, int iter) {
        int[] dn = new int[1];
        String s = expand(axiom, parseRules(rulesText), iter, new Random(5), dn);
        if (dn[0] < iter) return Integer.MAX_VALUE;
        return s.length();
    }

    private static int lerp(int a, int b, float t) {
        if (t < 0) t = 0;
        if (t > 1) t = 1;
        int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, g, bl);
    }

    public static Geo build(Design d) {
        Random rnd = new Random(d.seed);
        HashMap<Character, ArrayList<String>> rules = parseRules(d.rules);
        int[] done = new int[1];
        String s = expand(d.axiom, rules, d.iter, rnd, done);
        Geo g = new Geo();
        g.iters = done[0];
        g.wanted = d.iter;
        g.chars = s.length();

        float x = 0, y = 0;
        double h = Math.toRadians(d.start);
        float sf = 1f, wf = 1f, dist = 0f;
        int depth = 0;
        float[] st = new float[8 * 64];
        int sp = 0;
        int len = s.length();
        for (int i = 0; i < len; i++) {
            char c = s.charAt(i);
            switch (c) {
                case 'F':
                case 'G':
                case 'f': {
                    float l = sf * (1f + d.lenJit * (2f * rnd.nextFloat() - 1f));
                    float nx = x + (float) Math.cos(h) * l;
                    float ny = y - (float) Math.sin(h) * l;
                    if (c != 'f') {
                        if (g.n < MAX_SEGS) g.add(x, y, nx, ny, d.thick * 0.001f * wf, depth, dist);
                        else g.capped = true;
                    }
                    dist += l;
                    x = nx; y = ny;
                    break;
                }
                case '+':
                    h += Math.toRadians(d.angle + (rnd.nextFloat() * 2f - 1f) * d.angJit);
                    break;
                case '-':
                    h -= Math.toRadians(d.angle + (rnd.nextFloat() * 2f - 1f) * d.angJit);
                    break;
                case '|':
                    h += Math.PI;
                    break;
                case '[':
                    if (sp + 8 > st.length) {
                        if (st.length > 8 * 5000) break;
                        st = Arrays.copyOf(st, st.length * 2);
                    }
                    st[sp++] = x; st[sp++] = y; st[sp++] = (float) h; st[sp++] = sf;
                    st[sp++] = wf; st[sp++] = depth; st[sp++] = dist; st[sp++] = g.n;
                    depth++;
                    sf *= d.shrink;
                    wf *= d.taper;
                    break;
                case ']':
                    if (sp >= 8) {
                        if (d.tips && g.n > (int) st[sp - 1] && g.n < MAX_SEGS) {
                            g.add(x, y, x, y, -d.thick * 0.0022f, depth, dist);
                        }
                        sp -= 8;
                        x = st[sp]; y = st[sp + 1]; h = st[sp + 2]; sf = st[sp + 3];
                        wf = st[sp + 4]; depth = (int) st[sp + 5]; dist = st[sp + 6];
                    }
                    break;
                case '*':
                    if (g.n < MAX_SEGS) g.add(x, y, x, y, -d.thick * 0.0022f, depth, dist);
                    break;
                default:
                    break;
            }
        }

        if (g.n == 0) {
            g.bw = 0.5f; g.bh = 0.5f;
            return g;
        }

        // bounds, centre and normalise
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        float maxDist = 0f;
        int maxDepth = 0;
        for (int i = 0; i < g.n; i++) {
            minX = Math.min(minX, Math.min(g.x1[i], g.x2[i]));
            maxX = Math.max(maxX, Math.max(g.x1[i], g.x2[i]));
            minY = Math.min(minY, Math.min(g.y1[i], g.y2[i]));
            maxY = Math.max(maxY, Math.max(g.y1[i], g.y2[i]));
            if (g.dist[i] > maxDist) maxDist = g.dist[i];
            if (g.depth[i] > maxDepth) maxDepth = g.depth[i];
        }
        float ext = Math.max(maxX - minX, maxY - minY);
        if (ext < 1e-6f) ext = 1f;
        float cx = (minX + maxX) / 2f, cy = (minY + maxY) / 2f;
        float inv = 1f / ext;
        for (int i = 0; i < g.n; i++) {
            g.x1[i] = (g.x1[i] - cx) * inv;
            g.x2[i] = (g.x2[i] - cx) * inv;
            g.y1[i] = (g.y1[i] - cy) * inv;
            g.y2[i] = (g.y2[i] - cy) * inv;
        }
        g.bw = Math.max(0.02f, (maxX - minX) * inv);
        g.bh = Math.max(0.02f, (maxY - minY) * inv);

        // colours
        float[] hsv = new float[3];
        for (int i = 0; i < g.n; i++) {
            if (g.w[i] < 0) { g.col[i] = d.bloom; continue; }
            float tp = maxDist > 0 ? g.dist[i] / maxDist : 0f;
            switch (d.mode) {
                case 0: {
                    float t = maxDepth > 0 ? (float) g.depth[i] / maxDepth : tp;
                    g.col[i] = lerp(d.trunk, d.tip, t);
                    break;
                }
                case 1:
                    g.col[i] = lerp(d.trunk, d.tip, tp);
                    break;
                case 2:
                    hsv[0] = 300f * tp; hsv[1] = 0.7f; hsv[2] = 1f;
                    g.col[i] = Color.HSVToColor(hsv);
                    break;
                default:
                    g.col[i] = d.trunk;
                    break;
            }
        }

        // order by distance travelled so the figure grows outwards
        long[] keys = new long[g.n];
        for (int i = 0; i < g.n; i++) {
            keys[i] = (((long) Float.floatToIntBits(g.dist[i])) << 32) | (long) i;
        }
        Arrays.sort(keys);
        float[] nx1 = new float[g.n], ny1 = new float[g.n], nx2 = new float[g.n], ny2 = new float[g.n];
        float[] nw = new float[g.n], nd = new float[g.n];
        int[] nc = new int[g.n], ndp = new int[g.n];
        for (int k = 0; k < g.n; k++) {
            int i = (int) (keys[k] & 0xFFFFFFFFL);
            nx1[k] = g.x1[i]; ny1[k] = g.y1[i]; nx2[k] = g.x2[i]; ny2[k] = g.y2[i];
            nw[k] = g.w[i]; nd[k] = g.dist[i]; nc[k] = g.col[i]; ndp[k] = g.depth[i];
        }
        g.x1 = nx1; g.y1 = ny1; g.x2 = nx2; g.y2 = ny2; g.w = nw; g.dist = nd; g.col = nc; g.depth = ndp;
        return g;
    }
}
