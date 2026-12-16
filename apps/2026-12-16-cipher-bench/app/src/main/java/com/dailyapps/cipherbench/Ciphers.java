package com.dailyapps.cipherbench;

import java.util.Locale;

/** Classical ciphers and encodings. Pure Java. */
public final class Ciphers {
    static final String[] NAMES = {
        "Caesar", "Atbash", "Vigenere", "Beaufort", "Affine", "Keyword alphabet",
        "Rail fence", "Columnar", "ROT47", "Morse", "A1Z26", "Bacon",
        "Polybius square", "Phone keypad", "Binary", "Hex", "Base64"};
    static final String[] KEY_HINTS = {
        "Shift, 0-25", "No key needed", "Keyword", "Keyword", "a,b  (a: 1 3 5 7 9 11 15 17 19 21 23 25)", "Keyword",
        "Number of rails", "Keyword", "No key needed", "No key needed", "No key needed", "No key needed",
        "No key needed (I and J share)", "No key needed", "No key needed", "No key needed", "No key needed"};

    static final String[] MORSE = {
        ".-","-...","-.-.","-..",".","..-.","--.","....","..",".---","-.-",".-..","--",
        "-.","---",".--.","--.-",".-.","...","-","..-","...-",".--","-..-","-.--","--..",
        "-----",".----","..---","...--","....-",".....","-....","--...","---..","----.",
        ".-.-.-","--..--","..--..","-....-","-..-."};
    static final String MORSE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.,?-/";
    private static final String B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    private static final String[] KEYPAD = {"ABC","DEF","GHI","JKL","MNO","PQRS","TUV","WXYZ"};

    static String apply(int cipher, String text, String key, boolean dec) {
        try {
            switch (cipher) {
                case 0: { int k = number(key, 3); return shift(text, dec ? -k : k); }
                case 1: return atbash(text);
                case 2: return vigenere(text, key, dec);
                case 3: return beaufort(text, key);
                case 4: {
                    String[] p = key.trim().split("[^0-9]+");
                    int a = p.length > 0 && p[0].length() > 0 ? Integer.parseInt(p[0]) : 5;
                    int b = p.length > 1 ? Integer.parseInt(p[1]) : 8;
                    if (inverse(a) < 0) return "The first number must be odd and not 13.";
                    return affine(text, a, b, dec);
                }
                case 5: return substitute(text, keywordAlphabet(key), dec);
                case 6: return railFence(text, number(key, 3), dec);
                case 7: return columnar(text, order(key.length() < 2 ? "KEY" : key), dec);
                case 8: return rot47(text);
                case 9: return dec ? fromMorse(text) : toMorse(text);
                case 10: return dec ? fromA1Z26(text) : toA1Z26(text);
                case 11: return dec ? fromBacon(text) : toBacon(text);
                case 12: return dec ? fromPolybius(text) : toPolybius(text);
                case 13: return dec ? fromKeypad(text) : toKeypad(text);
                case 14: return dec ? fromRadix(text, 2) : toRadix(text, 2);
                case 15: return dec ? fromRadix(text, 16) : toRadix(text, 16);
                default: return dec ? fromBase64(text) : toBase64(text);
            }
        } catch (RuntimeException e) {
            return "That input or key does not fit this cipher.";
        }
    }

    private static int number(String s, int fallback) {
        String d = s.replaceAll("[^0-9]", "");
        return d.length() == 0 || d.length() > 4 ? fallback : Integer.parseInt(d);
    }

    static char rotate(char c, int k) {
        k = ((k % 26) + 26) % 26;
        if (c >= 'a' && c <= 'z') return (char) ('a' + (c - 'a' + k) % 26);
        if (c >= 'A' && c <= 'Z') return (char) ('A' + (c - 'A' + k) % 26);
        return c;
    }

    static boolean letter(char c) { return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'); }

    static String shift(String t, int k) {
        StringBuilder b = new StringBuilder();
        for (char c : t.toCharArray()) b.append(rotate(c, k));
        return b.toString();
    }

    static String atbash(String t) { return affine(t, 25, 25, false); }

    static String letters(String s) { return s.toUpperCase(Locale.US).replaceAll("[^A-Z]", ""); }

    static String vigenere(String t, String key, boolean dec) {
        String k = letters(key);
        if (k.length() == 0) return t;
        StringBuilder b = new StringBuilder();
        int j = 0;
        for (char c : t.toCharArray()) {
            if (letter(c)) {
                int s = k.charAt(j++ % k.length()) - 'A';
                b.append(rotate(c, dec ? -s : s));
            } else b.append(c);
        }
        return b.toString();
    }

    static String beaufort(String t, String key) {
        String k = letters(key);
        if (k.length() == 0) return t;
        StringBuilder b = new StringBuilder();
        int j = 0;
        for (char c : t.toCharArray()) {
            if (letter(c)) {
                int p = Character.toUpperCase(c) - 'A';
                int s = k.charAt(j++ % k.length()) - 'A';
                char r = (char) ('A' + (s - p + 26) % 26);
                b.append(Character.isLowerCase(c) ? Character.toLowerCase(r) : r);
            } else b.append(c);
        }
        return b.toString();
    }

    static int inverse(int a) {
        for (int i = 1; i < 26; i++) if ((a * i) % 26 == 1) return i;
        return -1;
    }

    static String affine(String t, int a, int b, boolean dec) {
        int inv = inverse(a % 26);
        StringBuilder out = new StringBuilder();
        for (char c : t.toCharArray()) {
            if (!letter(c)) { out.append(c); continue; }
            int x = Character.toUpperCase(c) - 'A';
            int y = dec ? (inv * ((x - b % 26 + 26) % 26)) % 26 : (a % 26 * x + b % 26) % 26;
            out.append((char) ((Character.isLowerCase(c) ? 'a' : 'A') + y));
        }
        return out.toString();
    }

    /** Cipher alphabet: keyword first, then the unused letters. */
    static String keywordAlphabet(String key) {
        StringBuilder b = new StringBuilder();
        for (char c : (letters(key) + "ABCDEFGHIJKLMNOPQRSTUVWXYZ").toCharArray())
            if (b.indexOf(String.valueOf(c)) < 0) b.append(c);
        return b.toString();
    }

    static String substitute(String t, String alphabet, boolean dec) {
        StringBuilder out = new StringBuilder();
        for (char c : t.toCharArray()) {
            if (!letter(c)) { out.append(c); continue; }
            char u = Character.toUpperCase(c);
            char r = dec ? (char) ('A' + alphabet.indexOf(u)) : alphabet.charAt(u - 'A');
            out.append(Character.isLowerCase(c) ? Character.toLowerCase(r) : r);
        }
        return out.toString();
    }

    static String railFence(String t, int rails, boolean dec) {
        int n = t.length();
        if (rails < 2 || rails >= n) return t;
        int period = 2 * (rails - 1);
        int[] order = new int[n];
        int p = 0;
        for (int r = 0; r < rails; r++)
            for (int i = 0; i < n; i++) {
                int m = i % period;
                if ((m < rails ? m : period - m) == r) order[p++] = i;
            }
        char[] out = new char[n];
        for (int i = 0; i < n; i++) {
            if (dec) out[order[i]] = t.charAt(i);
            else out[i] = t.charAt(order[i]);
        }
        return new String(out);
    }

    /** Column read order for a keyword: order[i] is the i-th column to read. */
    static int[] order(String key) {
        String k = key.toUpperCase(Locale.US);
        int[] o = new int[k.length()];
        boolean[] used = new boolean[k.length()];
        for (int i = 0; i < o.length; i++) {
            int best = -1;
            for (int j = 0; j < k.length(); j++)
                if (!used[j] && (best < 0 || k.charAt(j) < k.charAt(best))) best = j;
            used[best] = true;
            o[i] = best;
        }
        return o;
    }

    static String columnar(String t, int[] order, boolean dec) {
        int n = t.length(), w = order.length;
        char[] out = new char[n];
        int p = 0;
        for (int col : order)
            for (int i = col; i < n; i += w) {
                if (dec) out[i] = t.charAt(p++);
                else out[p++] = t.charAt(i);
            }
        return new String(out);
    }

    static String rot47(String t) {
        StringBuilder b = new StringBuilder();
        for (char c : t.toCharArray()) b.append(c >= 33 && c <= 126 ? (char) (33 + (c - 33 + 47) % 94) : c);
        return b.toString();
    }

    static String toMorse(String t) {
        StringBuilder b = new StringBuilder();
        for (char c : t.toUpperCase(Locale.US).toCharArray()) {
            int i = MORSE_CHARS.indexOf(c);
            if (i >= 0) b.append(MORSE[i]).append(' ');
            else if (Character.isWhitespace(c)) b.append("/ ");
        }
        return b.toString().trim();
    }

    static String fromMorse(String t) {
        StringBuilder b = new StringBuilder();
        String s = t.replace('\u2022', '.').replace('\u00b7', '.').replace('\u2013', '-').replace('\u2014', '-').replace('_', '-');
        for (String tok : s.replace("/", " / ").replace("|", " / ").trim().split("\\s+")) {
            if (tok.equals("/")) { b.append(' '); continue; }
            char found = '?';
            for (int i = 0; i < MORSE.length; i++) if (MORSE[i].equals(tok)) found = MORSE_CHARS.charAt(i);
            b.append(found);
        }
        return b.toString();
    }

    static String toA1Z26(String t) {
        StringBuilder b = new StringBuilder();
        for (String word : t.trim().split("\\s+")) {
            String w = letters(word);
            if (w.length() == 0) continue;
            if (b.length() > 0) b.append(" / ");
            for (int i = 0; i < w.length(); i++) b.append(i > 0 ? "-" : "").append(w.charAt(i) - 'A' + 1);
        }
        return b.toString();
    }

    static String fromA1Z26(String t) {
        StringBuilder b = new StringBuilder();
        for (String word : t.trim().split("\\s*[/|]\\s*|\\s{2,}|\\n")) {
            if (b.length() > 0) b.append(' ');
            for (String n : word.split("[^0-9]+")) {
                if (n.length() == 0) continue;
                int v = n.length() > 3 ? 0 : Integer.parseInt(n);
                b.append(v >= 1 && v <= 26 ? (char) ('A' + v - 1) : '?');
            }
        }
        return b.toString();
    }

    static String toBacon(String t) {
        StringBuilder b = new StringBuilder();
        for (char c : letters(t).toCharArray()) {
            for (int bit = 4; bit >= 0; bit--) b.append(((c - 'A') >> bit & 1) == 1 ? 'B' : 'A');
            b.append(' ');
        }
        return b.toString().trim();
    }

    static String fromBacon(String t) {
        String s = letters(t);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i + 5 <= s.length(); i += 5) {
            int v = 0;
            for (int j = 0; j < 5; j++) v = v * 2 + (s.charAt(i + j) == 'B' ? 1 : 0);
            b.append(v < 26 ? (char) ('A' + v) : '?');
        }
        return b.toString();
    }

    static String toPolybius(String t) {
        StringBuilder b = new StringBuilder();
        for (char c : letters(t).replace('J', 'I').toCharArray()) {
            int v = c - 'A';
            if (v > 8) v--;
            b.append(v / 5 + 1).append(v % 5 + 1).append(' ');
        }
        return b.toString().trim();
    }

    static String fromPolybius(String t) {
        String d = t.replaceAll("[^1-5]", "");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i + 1 < d.length(); i += 2) {
            int v = (d.charAt(i) - '1') * 5 + d.charAt(i + 1) - '1';
            if (v > 8) v++;
            b.append((char) ('A' + v));
        }
        return b.toString();
    }

    static String toKeypad(String t) {
        StringBuilder b = new StringBuilder();
        for (char c : t.toUpperCase(Locale.US).toCharArray()) {
            if (c == ' ') { b.append("0 "); continue; }
            for (int k = 0; k < KEYPAD.length; k++) {
                int i = KEYPAD[k].indexOf(c);
                if (i < 0) continue;
                for (int r = 0; r <= i; r++) b.append((char) ('2' + k));
                b.append(' ');
            }
        }
        return b.toString().trim();
    }

    static String fromKeypad(String t) {
        StringBuilder b = new StringBuilder();
        for (String tok : t.trim().split("[^0-9]+")) {
            if (tok.length() == 0) continue;
            char d = tok.charAt(0);
            if (d == '0') b.append(' ');
            else if (d >= '2') {
                String g = KEYPAD[d - '2'];
                b.append(g.charAt((tok.length() - 1) % g.length()));
            } else b.append('?');
        }
        return b.toString();
    }

    static String toRadix(String t, int radix) {
        StringBuilder b = new StringBuilder();
        for (char c : t.toCharArray()) {
            String s = Integer.toString(c & 255, radix);
            while (s.length() < (radix == 2 ? 8 : 2)) s = "0" + s;
            b.append(s).append(' ');
        }
        return b.toString().trim();
    }

    static String fromRadix(String t, int radix) {
        String s = t.replaceAll("0x", "").replaceAll("[^0-9a-fA-F]", "");
        int w = radix == 2 ? 8 : 2;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i + w <= s.length(); i += w) b.append((char) Integer.parseInt(s.substring(i, i + w), radix));
        return b.toString();
    }

    static String toBase64(String t) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length(); i += 3) {
            int n = 0, have = Math.min(3, t.length() - i);
            for (int j = 0; j < 3; j++) n = n << 8 | (j < have ? t.charAt(i + j) & 255 : 0);
            for (int j = 0; j < 4; j++) b.append(j <= have ? B64.charAt(n >> (18 - 6 * j) & 63) : '=');
        }
        return b.toString();
    }

    static String fromBase64(String t) {
        StringBuilder b = new StringBuilder();
        int buf = 0, bits = 0;
        for (char c : t.toCharArray()) {
            int v = B64.indexOf(c);
            if (v < 0) continue;
            buf = (buf << 6 | v) & 0xffffff;
            bits += 6;
            if (bits >= 8) { bits -= 8; b.append((char) (buf >> bits & 255)); }
        }
        return b.toString();
    }
}
