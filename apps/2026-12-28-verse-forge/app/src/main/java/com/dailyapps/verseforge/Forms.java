package com.dailyapps.verseforge;

/** Poetic forms with line targets and rhyme schemes. */
public class Forms {
    static class Form {
        final String name;
        final String info;
        final int[] syl;       // per line target; empty = any
        final String scheme;   // rhyme letters per line; "" = none
        final int[][] refrains; // groups of 1-indexed lines that must repeat
        final int lines;       // expected line count, 0 = open

        Form(String name, String info, int[] syl, String scheme, int lines, int[][] refrains) {
            this.name = name;
            this.info = info;
            this.syl = syl;
            this.scheme = scheme;
            this.lines = lines;
            this.refrains = refrains;
        }

        int target(int line) {
            if (syl.length == 0) return 0;
            if (line < syl.length) return syl[line];
            return syl.length == 1 ? syl[0] : 0;
        }
    }

    static final int[] NONE = {};
    static final int[][] NOREF = {};

    static final Form[] ALL = {
        new Form("Free verse", "No rules. Rhymes are detected and lettered for you.", NONE, "", 0, NOREF),
        new Form("Haiku", "3 lines of 5, 7 and 5 syllables. A moment in nature, a turn at the end.",
                new int[]{5, 7, 5}, "", 3, NOREF),
        new Form("Tanka", "5, 7, 5, 7, 7 syllables. A haiku with a personal answer.",
                new int[]{5, 7, 5, 7, 7}, "", 5, NOREF),
        new Form("Cinquain", "5 lines of 2, 4, 6, 8 and 2 syllables.",
                new int[]{2, 4, 6, 8, 2}, "", 5, NOREF),
        new Form("Limerick", "5 lines, rhyme AABBA. Lines 1, 2, 5 are long (about 9), lines 3, 4 short (about 6).",
                new int[]{9, 9, 6, 6, 9}, "AABBA", 5, NOREF),
        new Form("Couplet", "Two lines that rhyme, AA.", NONE, "AA", 2, NOREF),
        new Form("Quatrain (ABAB)", "Four lines, alternating rhyme.", NONE, "ABAB", 4, NOREF),
        new Form("Ballad stanza", "Four lines of 8, 6, 8, 6 syllables, lines 2 and 4 rhyme.",
                new int[]{8, 6, 8, 6}, "ABCB", 4, NOREF),
        new Form("Shakespearean sonnet", "14 lines of 10 syllables: ABAB CDCD EFEF GG.",
                new int[]{10}, "ABABCDCDEFEFGG", 14, NOREF),
        new Form("Petrarchan sonnet", "14 lines of 10 syllables: ABBAABBA then CDECDE.",
                new int[]{10}, "ABBAABBACDECDE", 14, NOREF),
        new Form("Villanelle", "19 lines of 10 syllables. Two refrains: line 1 returns as lines 6, 12, 18; line 3 as lines 9, 15, 19. Two rhymes only.",
                new int[]{10}, "ABAABAABAABAABAABAA", 19,
                new int[][]{{1, 6, 12, 18}, {3, 9, 15, 19}})
    };

    static String[] names() {
        String[] n = new String[ALL.length];
        for (int i = 0; i < n.length; i++) n[i] = ALL[i].name;
        return n;
    }
}
