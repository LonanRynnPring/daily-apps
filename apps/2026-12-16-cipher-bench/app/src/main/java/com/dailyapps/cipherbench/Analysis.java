package com.dailyapps.cipherbench;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Statistics a codebreaker looks at first. Pure Java. */
public final class Analysis {
    static int[] counts(String t) {
        int[] c = new int[26];
        for (char ch : Ciphers.letters(t).toCharArray()) c[ch - 'A']++;
        return c;
    }

    /** Index of coincidence: about 0.067 for English, 0.038 for random letters. */
    static double coincidence(String t) {
        int[] c = counts(t);
        long n = 0, sum = 0;
        for (int v : c) { n += v; sum += (long) v * (v - 1); }
        return n < 2 ? 0 : sum / (double) (n * (n - 1));
    }

    static String guess(String t) {
        String compact = t.replaceAll("\\s", "");
        int n = Ciphers.letters(t).length();
        if (compact.length() == 0) return "Paste some text to analyse.";
        if (compact.matches("[.\\-_/|]+")) return "Dots and dashes: Morse code.";
        if (compact.matches("[01]+")) return "Only 0 and 1: binary, or a two-symbol code such as Bacon.";
        if (compact.matches("[0-9\\-,./|]+")) return "Numbers: try A1Z26, Polybius square or phone keypad.";
        if (n < compact.length() / 2) return "Mostly symbols and digits: try ROT47, Hex or Base64.";
        if (compact.toUpperCase(Locale.US).matches("[AB]+")) return "Only A and B: Bacon's cipher.";
        if (n < 25) return "Too short for reliable statistics. Use the Crack tab and judge by eye.";
        int[] c = counts(t);
        double ic = coincidence(t);
        if (ic > .058) {
            return Lang.chiSquared(c, n) / n < .5
                    ? "Letter frequencies match English: plain text or a transposition (rail fence, columnar)."
                    : "Uneven but shifted frequencies: a single-alphabet cipher (Caesar, Atbash, affine, substitution).";
        }
        if (ic > .045) return "Flattened frequencies: likely a repeating-key cipher with a short key (Vigenere, Beaufort).";
        return "Very flat frequencies: a long-key cipher, random letters or an encoding.";
    }

    /** Most frequent letter groups of the given size. */
    static String top(String t, int size) {
        String s = Ciphers.letters(t);
        Map<String, Integer> m = new HashMap<String, Integer>();
        for (int i = 0; i + size <= s.length(); i++) {
            String g = s.substring(i, i + size);
            Integer v = m.get(g);
            m.put(g, v == null ? 1 : v + 1);
        }
        List<Map.Entry<String, Integer>> list = new ArrayList<Map.Entry<String, Integer>>(m.entrySet());
        Collections.sort(list, new Comparator<Map.Entry<String, Integer>>() {
            public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                int d = b.getValue() - a.getValue();
                return d != 0 ? d : a.getKey().compareTo(b.getKey());
            }
        });
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < Math.min(8, list.size()) && list.get(i).getValue() > 1; i++)
            out.append(list.get(i).getKey()).append(" x").append(list.get(i).getValue()).append("   ");
        return out.length() == 0 ? "none repeat" : out.toString().trim();
    }

    /** Kasiski examination: repeated trigrams and which key lengths divide their spacing. */
    static String kasiski(String t) {
        String s = Ciphers.letters(t);
        Map<String, Integer> last = new LinkedHashMap<String, Integer>();
        int[] votes = new int[13];
        StringBuilder found = new StringBuilder();
        int shown = 0;
        for (int i = 0; i + 3 <= s.length(); i++) {
            String g = s.substring(i, i + 3);
            Integer p = last.get(g);
            if (p != null) {
                int d = i - p;
                for (int k = 2; k <= 12; k++) if (d % k == 0) votes[k]++;
                if (shown++ < 6) found.append(g).append(" repeats ").append(d).append(" letters apart\n");
            }
            last.put(g, i);
        }
        if (shown == 0) return "No repeated groups of three.";
        int total = shown;
        found.append("\nKey lengths that fit the spacings:\n");
        for (int k = 2; k <= 12; k++)
            if (votes[k] > 0) found.append(k).append(": ").append(100 * votes[k] / total).append("%   ");
        return found.toString().trim();
    }
}
