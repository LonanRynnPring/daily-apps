package com.dailyapps.verseforge;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Text helpers: syllable estimate, rhyme key, word splitting. */
public class Verse {
    private static final Pattern WORD = Pattern.compile("[A-Za-z']+");
    private static final String[][] NORM = {
        {"ight", "ite"}, {"eam", "eem"}, {"eme", "eem"}, {"eap", "eep"}, {"eat", "eet"},
        {"eak", "eek"}, {"eal", "eel"}, {"ean", "een"}, {"ain", "ane"}, {"ew", "oo"},
        {"ue", "oo"}, {"igh", "y"}, {"ie", "y"}, {"ye", "y"}, {"ey", "ay"}
    };

    private static final String[] EXC = {
        "every", "2", "quiet", "2", "poetry", "3", "poem", "2", "poet", "2", "being", "2", "idea", "3",
        "fire", "1", "hour", "1", "our", "1", "ocean", "2", "business", "2", "evening", "2",
        "different", "2", "family", "3", "chocolate", "3", "interest", "3", "camera", "3", "heaven", "2",
        "seven", "2", "eleven", "3", "lovely", "2", "poetic", "3", "fiery", "3", "violet", "3", "diamond", "2"
    };

    static boolean isV(char c) {
        return "aeiouy".indexOf(c) >= 0;
    }

    static String clean(String w) {
        StringBuilder sb = new StringBuilder();
        String l = w.toLowerCase(Locale.ROOT);
        for (int i = 0; i < l.length(); i++) {
            char c = l.charAt(i);
            if (c >= 'a' && c <= 'z') sb.append(c);
        }
        return sb.toString();
    }

    static List<String> words(String line) {
        List<String> out = new ArrayList<String>();
        Matcher m = WORD.matcher(line);
        while (m.find()) {
            String t = m.group();
            if (clean(t).length() > 0) out.add(t);
        }
        return out;
    }

    static String lastWord(String line) {
        List<String> w = words(line);
        return w.isEmpty() ? "" : w.get(w.size() - 1);
    }

    static int syllables(String raw) {
        String w = clean(raw);
        int len = w.length();
        if (len == 0) return 0;
        for (int k = 0; k < EXC.length; k += 2) if (EXC[k].equals(w)) return Integer.parseInt(EXC[k + 1]);
        if (len <= 3) return 1;
        int g = 0;
        boolean prev = false;
        for (int i = 0; i < len; i++) {
            boolean v = isV(w.charAt(i));
            if (v && !prev) g++;
            prev = v;
        }
        int n = g;
        if (n > 1) {
            char last = w.charAt(len - 1);
            char b = w.charAt(len - 2);
            if (last == 'e' && !isV(b)) {
                boolean le = b == 'l' && len >= 3 && !isV(w.charAt(len - 3));
                if (!le) n--;
            } else if (w.endsWith("ed") && len > 3 && !isV(w.charAt(len - 3))
                    && w.charAt(len - 3) != 't' && w.charAt(len - 3) != 'd') {
                n--;
            } else if (w.endsWith("es") && len > 3 && !isV(w.charAt(len - 3))) {
                char c = w.charAt(len - 3);
                boolean sib = c == 's' || c == 'x' || c == 'z' || c == 'c' || c == 'g';
                if (c == 'h' && len > 4 && (w.charAt(len - 4) == 'c' || w.charAt(len - 4) == 's')) sib = true;
                if (!sib) n--;
            }
        }
        String[] extra = {"ia", "eo", "iu", "uo", "ooi"};
        for (String p : extra) {
            int idx = w.indexOf(p);
            while (idx >= 0) {
                char before = idx > 0 ? w.charAt(idx - 1) : ' ';
                boolean soft = before == 'c' || before == 't' || before == 's' || before == 'g';
                if (!(p.equals("ia") && soft)) n++;
                idx = w.indexOf(p, idx + 1);
            }
        }
        return Math.max(1, n);
    }

    static int lineSyllables(String line) {
        int n = 0;
        for (String w : words(line)) n += syllables(w);
        return n;
    }

    static String rhymeKey(String raw) {
        String w = clean(raw);
        if (w.length() == 0) return "";
        if (w.endsWith("ses") || w.endsWith("xes") || w.endsWith("zes") || w.endsWith("ches") || w.endsWith("shes")) {
            if (w.length() > 4) w = w.substring(0, w.length() - 2);
        } else if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us") && !w.endsWith("is")) {
            w = w.substring(0, w.length() - 1);
        }
        int search = w.length();
        if (w.length() > 2 && w.endsWith("e") && !isV(w.charAt(w.length() - 2))) {
            boolean other = false;
            for (int i = 0; i < w.length() - 1; i++) if (isV(w.charAt(i))) other = true;
            if (other) search = w.length() - 1;
        }
        int i = search - 1;
        while (i >= 0 && !isV(w.charAt(i))) i--;
        if (i < 0) return w;
        int j = i;
        while (j > 0 && isV(w.charAt(j - 1))) j--;
        String key = w.substring(j);
        for (String[] n : NORM) {
            if (key.endsWith(n[0])) {
                key = key.substring(0, key.length() - n[0].length()) + n[1];
                break;
            }
        }
        return key;
    }

    /** First vowel run of a rhyme key (the vowel sound). */
    static String vowelPart(String key) {
        int i = 0;
        while (i < key.length() && !isV(key.charAt(i))) i++;
        int j = i;
        while (j < key.length() && isV(key.charAt(j))) j++;
        return key.substring(i, j);
    }
}
