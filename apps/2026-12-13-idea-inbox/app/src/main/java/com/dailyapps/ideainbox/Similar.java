package com.dailyapps.ideainbox;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** A small offline word-overlap check that spots ideas you have had before. */
final class Similar {
    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            "the", "and", "for", "with", "that", "this", "your", "you", "from", "app", "apps",
            "into", "when", "what", "how", "are", "can", "has", "have", "its", "one", "all",
            "them", "then", "than", "but", "not", "new", "web", "phone", "each", "which", "will",
            "use", "uses", "using", "like", "some", "their", "about", "out", "who", "where"));

    private Similar() {
    }

    static Set<String> words(String text) {
        Set<String> out = new HashSet<>();
        for (String w : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (w.length() < 3 || STOP.contains(w)) {
                continue;
            }
            if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss")) {
                w = w.substring(0, w.length() - 1);
            }
            out.add(w);
        }
        return out;
    }

    /** Share of the typed words that also appear in the other text, 0 to 1. */
    static float score(Set<String> typed, String other) {
        if (typed.size() < 2) {
            return 0;
        }
        Set<String> theirs = words(other);
        int hits = 0;
        for (String w : typed) {
            if (theirs.contains(w)) {
                hits++;
            }
        }
        return hits < 2 ? 0 : hits / (float) typed.size();
    }

    /** Returns the closest candidate that is close enough to mention, or null. */
    static String closest(String typed, List<String> candidates) {
        Set<String> mine = words(typed);
        String best = null;
        float bestScore = 0.49f;
        for (String c : candidates) {
            float s = score(mine, c);
            if (s > bestScore) {
                bestScore = s;
                best = c;
            }
        }
        return best;
    }
}
