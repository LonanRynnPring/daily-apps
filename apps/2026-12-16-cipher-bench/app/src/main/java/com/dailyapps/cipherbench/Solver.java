package com.dailyapps.cipherbench;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** Tries every method and ranks the readings. Pure Java. */
public final class Solver {
    public static final class Result {
        final String method, key, text;
        final double rank;
        final String alphabet; // cipher alphabet for substitution results, else null

        Result(String method, String key, String text, double penalty, String alphabet) {
            this.method = method;
            this.key = key;
            this.text = text;
            this.alphabet = alphabet;
            this.rank = Lang.fitness(text) - penalty;
        }

        int confidence() { return Lang.confidence(text); }
    }

    static List<Result> solve(String input) {
        List<Result> out = new ArrayList<Result>();
        String t = input.trim();
        if (t.length() > 3000) t = t.substring(0, 3000);
        if (t.length() == 0) return out;
        encodings(t, out);
        String letters = Ciphers.letters(t);
        int n = letters.length();
        // Mostly digits or symbols: letter ciphers would be meaningless.
        if (n >= 3 && n * 2 >= t.replaceAll("\\s", "").length()) {
            out.add(new Result("Plain text", "as typed", t, 0, null));
            for (int k = 1; k < 26; k++)
                out.add(new Result("Caesar", "shift " + k, Ciphers.shift(t, -k), .05, null));
            out.add(new Result("Atbash", "", Ciphers.atbash(t), .05, null));
            affine(t, out);
            if (n >= 8) rail(t, out);
            if (n >= 12) {
                periodic(t, letters, out, false);
                periodic(t, letters, out, true);
                columnar(t, out);
            }
            if (n >= 30) out.add(substitution(t, new Random(1), 2500));
        }
        out.add(new Result("ROT47", "", Ciphers.rot47(t), .4, null));
        Collections.sort(out, new Comparator<Result>() {
            public int compare(Result a, Result b) { return Double.compare(b.rank, a.rank); }
        });
        return new ArrayList<Result>(out.subList(0, Math.min(12, out.size())));
    }

    private static void encodings(String t, List<Result> out) {
        String compact = t.replaceAll("\\s", "");
        if (t.matches("[.\\-_/| \\n\\u2022\\u00b7\\u2013\\u2014]+"))
            add(out, "Morse", Ciphers.fromMorse(t));
        if (compact.matches("[01]+") && compact.length() >= 8 && compact.length() % 8 == 0)
            add(out, "Binary", Ciphers.fromRadix(t, 2));
        String up = compact.toUpperCase(java.util.Locale.US);
        if (up.matches("[AB]+") && up.length() >= 10) add(out, "Bacon", Ciphers.fromBacon(t));
        if (compact.matches("(0x)?[0-9a-fA-F,]+") && compact.length() >= 6)
            add(out, "Hex", Ciphers.fromRadix(t, 16));
        if (t.matches("[0-9\\s\\-,./|]+")) {
            add(out, "A1Z26", Ciphers.fromA1Z26(t));
            if (compact.matches("[1-5,\\-]+")) add(out, "Polybius square", Ciphers.fromPolybius(t));
            if (t.matches("(\\s*(0|2+|3+|4+|5+|6+|7+|8+|9+)(?![0-9]))+\\s*")) add(out, "Phone keypad", Ciphers.fromKeypad(t));
        }
        if (compact.matches("[A-Za-z0-9+/]+={0,2}") && compact.length() % 4 == 0 && compact.length() >= 8) {
            String d = Ciphers.fromBase64(compact);
            if (d.matches("[\\x20-\\x7e\\s]+")) add(out, "Base64", d);
        }
    }

    private static void add(List<Result> out, String method, String text) {
        if (text.trim().length() > 0) out.add(new Result(method, "decoded", text, -.6, null));
    }

    private static void affine(String t, List<Result> out) {
        Result best = null;
        for (int a = 3; a < 26; a += 2) {
            if (a == 13) continue;
            for (int b = 0; b < 26; b++) {
                if (a == 25 && b == 25) continue; // Atbash
                String p = Ciphers.affine(t, a, b, true);
                if (best != null && Lang.score(p) < Lang.score(best.text) - .5) continue;
                Result r = new Result("Affine", a + "," + b, p, .2, null);
                if (best == null || r.rank > best.rank) best = r;
            }
        }
        out.add(best);
    }

    private static void rail(String t, List<Result> out) {
        for (int r = 2; r <= Math.min(10, t.length() - 1); r++)
            out.add(new Result("Rail fence", r + " rails", Ciphers.railFence(t, r, true), .15, null));
    }

    private static void columnar(String t, List<Result> out) {
        String s = t.replaceAll("[^A-Za-z]", "");
        int[] counts = new int[26];
        for (char c : Ciphers.letters(s).toCharArray()) counts[c - 'A']++;
        // Transposition keeps English letter frequencies; skip when they are clearly not English.
        if (s.length() > 40 && Lang.chiSquared(counts, s.length()) / s.length() > .8) return;
        String head = s.substring(0, Math.min(s.length(), 210));
        for (int w = 2; w <= Math.min(7, s.length() / 2); w++) {
            int[] o = new int[w];
            for (int i = 0; i < w; i++) o[i] = i;
            int[] best = o.clone();
            double bestScore = -99;
            do {
                // Scoring a truncated copy would break the column lengths, so decode all of it.
                String p = Ciphers.columnar(s, o, true);
                double v = Lang.score(p.substring(0, head.length()));
                if (v > bestScore) { bestScore = v; best = o.clone(); }
            } while (next(o));
            StringBuilder key = new StringBuilder("order ");
            for (int i : best) key.append(i + 1);
            out.add(new Result("Columnar", key.toString(), Ciphers.columnar(s, best, true), .2 + w * .02, null));
        }
    }

    private static boolean next(int[] a) {
        int i = a.length - 2;
        while (i >= 0 && a[i] > a[i + 1]) i--;
        if (i < 0) return false;
        int j = a.length - 1;
        while (a[j] < a[i]) j--;
        swap(a, i, j);
        for (int l = i + 1, r = a.length - 1; l < r; l++, r--) swap(a, l, r);
        return true;
    }

    private static void swap(int[] a, int i, int j) { int x = a[i]; a[i] = a[j]; a[j] = x; }

    /** Vigenere (or Beaufort) without knowing the key. */
    private static void periodic(String t, String letters, List<Result> out, boolean beaufort) {
        int n = letters.length();
        Result best = null;
        for (int len = 2; len <= Math.min(12, n / 3); len++) {
            char[] key = new char[len];
            for (int col = 0; col < len; col++) {
                double low = Double.MAX_VALUE;
                for (int k = 0; k < 26; k++) {
                    int[] counts = new int[26];
                    int total = 0;
                    for (int i = col; i < n; i += len) {
                        int c = letters.charAt(i) - 'A';
                        counts[beaufort ? (k - c + 26) % 26 : (c - k + 26) % 26]++;
                        total++;
                    }
                    double chi = Lang.chiSquared(counts, total);
                    if (chi < low) { low = chi; key[col] = (char) ('A' + k); }
                }
            }
            String head = t.substring(0, Math.min(t.length(), 400));
            for (int pass = 0; pass < 2; pass++)
                for (int col = 0; col < len; col++) {
                    char keep = key[col];
                    double top = -99;
                    for (char k = 'A'; k <= 'Z'; k++) {
                        key[col] = k;
                        double v = Lang.score(run(head, new String(key), beaufort));
                        if (v > top) { top = v; keep = k; }
                    }
                    key[col] = keep;
                }
            String k = new String(key);
            // Longer keys can fit anything, so they need to earn it on short texts.
            Result r = new Result(beaufort ? "Beaufort" : "Vigenere", "key " + k, run(t, k, beaufort),
                    .1 + len * Math.min(.2, 5.0 / n), null);
            if (best == null || r.rank > best.rank) best = r;
        }
        if (best != null) out.add(best);
    }

    private static String run(String t, String key, boolean beaufort) {
        return beaufort ? Ciphers.beaufort(t, key) : Ciphers.vigenere(t, key, true);
    }

    /** Hill climbing over letter swaps, restarted until the time budget is spent. */
    static Result substitution(String t, Random random, long millis) {
        String letters = Ciphers.letters(t);
        int[] counts = new int[26];
        for (char c : letters.toCharArray()) counts[c - 'A']++;
        char[] start = new char[26]; // start[cipher] = plain
        String byFrequency = "ETAOINSHRDLCUMWFGYPBVKJXQZ";
        boolean[] used = new boolean[26];
        for (int i = 0; i < 26; i++) {
            int top = -1;
            for (int c = 0; c < 26; c++) if (!used[c] && (top < 0 || counts[c] > counts[top])) top = c;
            used[top] = true;
            start[top] = byFrequency.charAt(i);
        }
        String sample = Lang.clean(t);
        if (sample.length() > 600) sample = sample.substring(0, 600);
        char[] best = start.clone();
        double bestScore = Lang.score(decode(sample, best));
        long end = System.currentTimeMillis() + millis;
        int restarts = 0, stale = 0;
        while (restarts < 60 && stale < 14 && System.currentTimeMillis() < end) {
            char[] key = best.clone();
            if (restarts % 3 == 2) key = start.clone();
            int kicks = restarts == 0 ? 0 : 3 + random.nextInt(6);
            for (int i = 0; i < kicks; i++) swap(key, random.nextInt(26), random.nextInt(26));
            double score = Lang.score(decode(sample, key));
            boolean improved = true;
            while (improved && System.currentTimeMillis() < end) {
                improved = false;
                for (int a = 0; a < 25; a++)
                    for (int b = a + 1; b < 26; b++) {
                        if (counts[a] == 0 && counts[b] == 0) continue;
                        swap(key, a, b);
                        double v = Lang.score(decode(sample, key));
                        if (v > score + 1e-9) { score = v; improved = true; }
                        else swap(key, a, b);
                    }
            }
            restarts++;
            if (score > bestScore + 1e-6) { bestScore = score; best = key.clone(); stale = 0; }
            else stale++;
        }
        char[] alphabet = new char[26]; // alphabet[plain] = cipher
        for (int c = 0; c < 26; c++) alphabet[best[c] - 'A'] = (char) ('A' + c);
        String a = new String(alphabet);
        double penalty = .15 + Math.min(1.2, 30.0 / Math.max(1, letters.length()));
        return new Result("Substitution", "solved alphabet", Ciphers.substitute(t, a, true), penalty, a);
    }

    private static String decode(String s, char[] key) {
        char[] out = s.toCharArray();
        for (int i = 0; i < out.length; i++) if (out[i] != ' ') out[i] = (char) (key[out[i] - 'a'] + 32);
        return new String(out);
    }

    private static void swap(char[] a, int i, int j) { char x = a[i]; a[i] = a[j]; a[j] = x; }
}
