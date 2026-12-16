package com.dailyapps.cipherbench;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** A small English model built from the sample text below. Pure Java. */
public final class Lang {
    private static final String SAMPLE =
        "the morning was cold and clear when we left the house and walked down to the river. "
      + "there is nothing quite like the sound of water moving over stones while the rest of the town is still asleep. "
      + "my brother carried the map and i carried the food, which seemed a fair arrangement until the second hill. "
      + "if you want to find the hidden box you must first count the steps from the old stone bridge to the church gate. "
      + "the message was written in a strange code, but anyone with patience could work out what it meant. "
      + "look under the third bench near the north entrance of the park, where the path turns towards the lake. "
      + "she said that the best way to learn something is to teach it to another person who asks difficult questions. "
      + "we have been waiting for the train for almost an hour and nobody can tell us when it will arrive. "
      + "every letter in the alphabet has its own habits, and some of them appear far more often than others. "
      + "the general ordered his soldiers to attack at dawn and to hold the eastern side of the valley until help came. "
      + "please bring the key to the library before noon, because the doors are locked after that and no one will answer. "
      + "it was the kind of day that makes people think about holidays, gardens and the things they meant to do last year. "
      + "a good detective notices what is missing as well as what is there, and never trusts the first explanation. "
      + "children were playing in the square while their parents talked about the weather and the price of bread. "
      + "the treasure is buried beneath the tallest tree in the western field, ten paces from the broken wall. "
      + "although the work was hard, they finished it together and then sat down to share a simple meal. "
      + "you should know that this information is secret and must not be shown to anybody outside our group. "
      + "in the beginning there were only a few houses here, but over the years the village grew into a busy city. "
      + "he opened the window, looked at the sky, and decided that it would probably rain before the evening. "
      + "congratulations, you have solved the puzzle and can now continue to the next clue in the trail. "
      + "go to the coordinates given above and search behind the sign for a small container with a logbook inside. "
      + "people have always enjoyed hiding messages from each other and finding clever ways to read them again. "
      + "the answer is not as difficult as it looks, so take your time and think carefully about each word. "
      + "our friends will meet us at the station and drive us to the cottage in the mountains for the weekend. "
      + "because the computer was very old, it took several minutes to start and made a dreadful noise. "
      + "what would you do if you discovered that everything you had believed about the story was wrong? ";

    private static final String COMMON =
        "a i am an as at be by do go he if in is it me my no of on or so to up us we "
      + "the and for are but not you all any can her was one our out day get has him his how man new now old see two way who boy did its let put say she too use dad mom "
      + "that with have this will your from they know want been good much some time very when come here just like long make many more only over such take than them well were what "
      + "about after again back before being below best between both bring call came case city clue code come could cache does done door down each east even every find first five found four from gate give goes gold great green "
      + "hand have head hello help here hidden high hill home house into keep key kind know lake land large last late left less letter life light line little live look made mail map mark meet message might mile most move must "
      + "name near need never next night nine north note number off often once open order other over own page park part path people place plan play point puzzle read real red rest right river road rock room run said same "
      + "school search second secret see seek seven should show side sign sit six small sound south start still stone stop street such sun sure table tell ten than thank their then there these thing think third those though three "
      + "through time today together told tomorrow too took top town tree true try turn under until upon use very wait walk wall want watch water way week went west what when where which while white who why wide will window wish "
      + "with within without wood word work world would write wrong year yes yet young attack dawn enemy meet noon midnight bridge church station library garden tower castle cave forest field beach island "
      + "treasure buried beneath behind above cipher solve answer question found congratulations geocache logbook container paces steps count degrees minutes box bench tree post fence corner entrance quick brown fox jumps lazy dog";

    private static final double[] TRI27 = new double[27 * 27 * 27];
    private static final double[] TRI26 = new double[26 * 26 * 26];
    static final Set<String> WORDS = new HashSet<String>();
    static final double[] FREQ = {
        .0817,.0149,.0278,.0425,.1270,.0223,.0202,.0609,.0697,.0015,.0077,.0403,.0241,
        .0675,.0751,.0193,.0010,.0599,.0633,.0906,.0276,.0098,.0236,.0015,.0197,.0007};

    static {
        StringBuilder words = new StringBuilder();
        for (String w : COMMON.split(" ")) { WORDS.add(w); words.append(w).append(' '); }
        for (String w : SAMPLE.split("[^a-z]+")) if (w.length() > 1) WORDS.add(w);
        String text = " " + clean(SAMPLE + " " + words) + " ";
        build(text, TRI27, 27);
        build(text.replace(" ", ""), TRI26, 26);
    }

    /** Lower-case letters and single spaces only. */
    static String clean(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toLowerCase(Locale.US).toCharArray()) {
            if (c >= 'a' && c <= 'z') b.append(c);
            else if (Character.isWhitespace(c) && b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(' ');
        }
        return b.toString().trim();
    }

    private static int idx(char c) { return c == ' ' ? 26 : c - 'a'; }

    private static void build(String t, double[] out, int n) {
        double[] uni = new double[n], bi = new double[n * n], tri = new double[n * n * n];
        for (int i = 0; i < t.length(); i++) {
            int c = idx(t.charAt(i));
            uni[c]++;
            if (i >= 1) bi[idx(t.charAt(i - 1)) * n + c]++;
            if (i >= 2) tri[(idx(t.charAt(i - 2)) * n + idx(t.charAt(i - 1))) * n + c]++;
        }
        for (int a = 0; a < n; a++) for (int b = 0; b < n; b++) {
            double ab = 0, bt = 0;
            for (int c = 0; c < n; c++) { ab += tri[(a * n + b) * n + c]; bt += bi[b * n + c]; }
            for (int c = 0; c < n; c++) {
                double p1 = (uni[c] + .5) / (t.length() + .5 * n);
                double p2 = bt > 0 ? bi[b * n + c] / bt : 0;
                double p3 = ab > 0 ? tri[(a * n + b) * n + c] / ab : 0;
                out[(a * n + b) * n + c] = Math.log(.55 * p3 + .3 * p2 + .14 * p1 + .0005);
            }
        }
    }

    /** Average log probability per character. Closer to zero is more English. */
    static double score(String text) {
        String t = clean(text);
        if (t.length() == 0) return -9;
        boolean spaced = hasWordSpacing(t);
        int n = spaced ? 27 : 26;
        double[] m = spaced ? TRI27 : TRI26;
        String s = spaced ? "  " + t + " " : t.replace(" ", "");
        if (s.length() < 3) return -5;
        double sum = 0;
        for (int i = 2; i < s.length(); i++)
            sum += m[(idx(s.charAt(i - 2)) * n + idx(s.charAt(i - 1))) * n + idx(s.charAt(i))];
        return sum / (s.length() - 2);
    }

    /** True when the spaces look like real word gaps rather than five-letter groups. */
    static boolean hasWordSpacing(String cleaned) {
        String[] w = cleaned.split(" ");
        if (w.length < 2) return false;
        int same = 0;
        for (String x : w) if (x.length() == w[0].length()) same++;
        return !(w.length > 3 && same >= w.length - 1) && cleaned.length() / w.length < 10;
    }

    /** Splits letters into words; returns the spaced text. coverage[0] receives the share explained. */
    static String segment(String text, double[] coverage) {
        String s = clean(text).replace(" ", "");
        if (s.length() > 1500) s = s.substring(0, 1500);
        int n = s.length();
        int[] best = new int[n + 1], from = new int[n + 1];
        boolean[] word = new boolean[n + 1];
        for (int i = 1; i <= n; i++) {
            best[i] = best[i - 1]; from[i] = i - 1; word[i] = false;
            for (int j = Math.max(0, i - 15); j < i; j++) {
                if (!WORDS.contains(s.substring(j, i))) continue;
                int len = i - j;
                int v = best[j] + len * len;
                if (v > best[i]) { best[i] = v; from[i] = j; word[i] = true; }
            }
        }
        StringBuilder out = new StringBuilder();
        int covered = 0, i = n;
        boolean lastWord = true;
        while (i > 0) {
            int j = from[i];
            if (word[i] && i - j > 1) covered += i - j;
            if (out.length() > 0 && (word[i] || lastWord)) out.insert(0, ' ');
            out.insert(0, s.substring(j, i));
            lastWord = word[i];
            i = j;
        }
        if (coverage != null) coverage[0] = n == 0 ? 0 : covered / (double) n;
        return out.toString();
    }

    /** Combined ranking value: letter patterns plus recognised words. */
    static double fitness(String text) {
        double[] c = new double[1];
        segment(text, c);
        return score(text) + 1.8 * c[0];
    }

    /** 0..100, how much the text reads like English. */
    static int confidence(String text) {
        double v = (fitness(text) + 3.6) / 2.8;
        return (int) Math.round(100 * Math.max(0, Math.min(1, v)));
    }

    static double chiSquared(int[] counts, int total) {
        double chi = 0;
        for (int i = 0; i < 26; i++) {
            double e = FREQ[i] * total;
            chi += (counts[i] - e) * (counts[i] - e) / e;
        }
        return chi;
    }
}
