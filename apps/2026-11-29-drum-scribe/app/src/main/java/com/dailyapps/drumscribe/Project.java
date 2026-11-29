package com.dailyapps.drumscribe;

import java.util.ArrayList;
import java.util.List;

/** A whole beat: 8 patterns of 8 tracks x 16 steps, plus mixer, tempo and song chain. */
public class Project {
    public static final int TRACKS = 8;
    public static final int STEPS = 16;
    public static final int PATTERNS = 8;

    public static final String[] NAMES = {"Kick", "Snare", "Rim", "Hi-hat", "Open hat", "Floor tom", "Rack tom", "Cymbal"};
    public static final int[] COLORS = {
            0xFFFF5A5F, 0xFFFFB347, 0xFFFFE066, 0xFF7BE495,
            0xFF4FD1C5, 0xFF63B3ED, 0xFF9F7AEA, 0xFFF687B3
    };
    public static final String[] KITS = {"Classic", "Punchy", "Lo-Fi"};

    public byte[][][] steps = new byte[PATTERNS][TRACKS][STEPS];
    public int[] length = new int[PATTERNS];
    public int bpm = 110;
    public float swing = 0f;          // 0 .. 0.5
    public int kit = 0;
    public boolean songMode = false;
    public int[] chain = {0};
    public float[] vol = new float[TRACKS];
    public int[] tune = new int[TRACKS];      // semitones -12..12
    public float[] decay = new float[TRACKS]; // 0.3 .. 2.0
    public boolean[] mute = new boolean[TRACKS];
    public boolean[] solo = new boolean[TRACKS];

    public Project() {
        for (int p = 0; p < PATTERNS; p++) length[p] = STEPS;
        for (int t = 0; t < TRACKS; t++) {
            vol[t] = 0.8f;
            decay[t] = 1f;
        }
    }

    public boolean isEmpty(int p) {
        for (int t = 0; t < TRACKS; t++)
            for (int s = 0; s < STEPS; s++)
                if (steps[p][t][s] != 0) return false;
        return true;
    }

    public boolean audible(int t) {
        boolean anySolo = false;
        for (int i = 0; i < TRACKS; i++) if (solo[i]) anySolo = true;
        if (anySolo) return solo[t];
        return !mute[t];
    }

    public static String letter(int p) {
        return String.valueOf((char) ('A' + p));
    }

    public String chainText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < chain.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(letter(chain[i]));
        }
        return sb.toString();
    }

    public Project copy() {
        Project c = decode(encode());
        return c != null ? c : new Project();
    }

    public void copyPattern(int from, int to) {
        for (int t = 0; t < TRACKS; t++) System.arraycopy(steps[from][t], 0, steps[to][t], 0, STEPS);
        length[to] = length[from];
    }

    public void clearPattern(int p) {
        for (int t = 0; t < TRACKS; t++)
            for (int s = 0; s < STEPS; s++) steps[p][t][s] = 0;
    }

    // ---------- text encoding ----------

    public String encode() {
        StringBuilder sb = new StringBuilder("BG1;");
        sb.append(bpm).append(';');
        sb.append(Math.round(swing * 100)).append(';');
        sb.append(kit).append(';');
        sb.append(songMode ? 1 : 0).append(';');
        for (int i = 0; i < chain.length; i++) sb.append(letter(chain[i]));
        sb.append(';');
        for (int t = 0; t < TRACKS; t++) sb.append(t > 0 ? "," : "").append(Math.round(vol[t] * 100));
        sb.append(';');
        for (int t = 0; t < TRACKS; t++) sb.append(t > 0 ? "," : "").append(tune[t]);
        sb.append(';');
        for (int t = 0; t < TRACKS; t++) sb.append(t > 0 ? "," : "").append(Math.round(decay[t] * 100));
        sb.append(';');
        int mb = 0, sbits = 0;
        for (int t = 0; t < TRACKS; t++) {
            if (mute[t]) mb |= 1 << t;
            if (solo[t]) sbits |= 1 << t;
        }
        sb.append(mb).append(';').append(sbits);
        for (int p = 0; p < PATTERNS; p++) {
            sb.append(';').append(length[p]).append(':');
            for (int t = 0; t < TRACKS; t++) {
                long v = 0;
                for (int s = 0; s < STEPS; s++) v |= ((long) (steps[p][t][s] & 3)) << (2 * s);
                String h = Long.toHexString(v);
                for (int k = h.length(); k < 8; k++) sb.append('0');
                sb.append(h);
            }
        }
        return sb.toString();
    }

    public static Project decode(String text) {
        if (text == null) return null;
        try {
            String s = text.trim();
            int start = s.indexOf("BG1;");
            if (start < 0) return null;
            s = s.substring(start);
            // stop at first whitespace after the code
            int ws = -1;
            for (int i = 0; i < s.length(); i++) {
                if (Character.isWhitespace(s.charAt(i))) { ws = i; break; }
            }
            if (ws > 0) s = s.substring(0, ws);
            String[] f = s.split(";");
            if (f.length < 12) return null;
            Project p = new Project();
            p.bpm = clamp(Integer.parseInt(f[1]), 40, 240);
            p.swing = clamp(Integer.parseInt(f[2]), 0, 50) / 100f;
            p.kit = clamp(Integer.parseInt(f[3]), 0, KITS.length - 1);
            p.songMode = "1".equals(f[4]);
            List<Integer> ch = new ArrayList<>();
            for (int i = 0; i < f[5].length(); i++) {
                int c = f[5].charAt(i) - 'A';
                if (c >= 0 && c < PATTERNS) ch.add(c);
            }
            if (ch.isEmpty()) ch.add(0);
            p.chain = new int[ch.size()];
            for (int i = 0; i < ch.size(); i++) p.chain[i] = ch.get(i);
            String[] v = f[6].split(",");
            String[] tu = f[7].split(",");
            String[] de = f[8].split(",");
            for (int t = 0; t < TRACKS && t < v.length; t++) p.vol[t] = clamp(Integer.parseInt(v[t]), 0, 100) / 100f;
            for (int t = 0; t < TRACKS && t < tu.length; t++) p.tune[t] = clamp(Integer.parseInt(tu[t]), -12, 12);
            for (int t = 0; t < TRACKS && t < de.length; t++) p.decay[t] = clamp(Integer.parseInt(de[t]), 30, 200) / 100f;
            int mb = Integer.parseInt(f[9]);
            int sb = Integer.parseInt(f[10]);
            for (int t = 0; t < TRACKS; t++) {
                p.mute[t] = (mb & (1 << t)) != 0;
                p.solo[t] = (sb & (1 << t)) != 0;
            }
            for (int pi = 0; pi < PATTERNS && 11 + pi < f.length; pi++) {
                String e = f[11 + pi];
                int colon = e.indexOf(':');
                if (colon < 0) continue;
                p.length[pi] = clamp(Integer.parseInt(e.substring(0, colon)), 1, STEPS);
                String hex = e.substring(colon + 1);
                for (int t = 0; t < TRACKS; t++) {
                    if (hex.length() < (t + 1) * 8) break;
                    long val = Long.parseLong(hex.substring(t * 8, t * 8 + 8), 16);
                    for (int st = 0; st < STEPS; st++) p.steps[pi][t][st] = (byte) ((val >> (2 * st)) & 3);
                }
            }
            return p;
        } catch (Exception e) {
            return null;
        }
    }

    static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
