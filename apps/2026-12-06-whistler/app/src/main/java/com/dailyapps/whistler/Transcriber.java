package com.dailyapps.whistler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Turns a raw pitch track into notes, estimates tuning offset, tempo and a quantised rhythm. */
public final class Transcriber {
    private Transcriber() { }

    public static final class Result {
        public final List<Note> notes = new ArrayList<>();
        /** How many semitones the whistler sits above A440 tuning (-0.5..0.5). */
        public double offset;
        /** Time in seconds of the first note within the raw track. */
        public double t0;
    }

    /** Quantised rhythm on an eighth-note grid. */
    public static final class Q {
        public int[] on = new int[0];
        public int[] len = new int[0];
        public int[] midi = new int[0];
        public int n;
        public int total;
    }

    private static double median(double[] m, int lo, int hi) {
        int n = hi - lo;
        if (n <= 0) return m[lo];
        double[] t = Arrays.copyOfRange(m, lo, hi);
        Arrays.sort(t);
        return n % 2 == 1 ? t[n / 2] : 0.5 * (t[n / 2 - 1] + t[n / 2]);
    }

    public static Result transcribe(float[] f, int n, float hop) {
        Result res = new Result();
        if (n < 5) return res;
        double[] m = new double[n];
        boolean[] v = new boolean[n];
        for (int i = 0; i < n; i++) {
            v[i] = f[i] > 0;
            m[i] = v[i] ? Music.midiOf(f[i]) : 0;
        }
        for (int i = 1; i < n - 1; i++) {
            if (!v[i] && v[i - 1] && v[i + 1] && Math.abs(m[i - 1] - m[i + 1]) < 0.8) {
                v[i] = true;
                m[i] = 0.5 * (m[i - 1] + m[i + 1]);
            }
        }
        int i = 0;
        while (i < n) {
            if (!v[i]) { i++; continue; }
            int j = i;
            while (j < n && v[j]) j++;
            if (j - i < 3) for (int k = i; k < j; k++) v[k] = false;
            i = j;
        }
        List<double[]> segs = new ArrayList<>();
        i = 0;
        while (i < n) {
            if (!v[i]) { i++; continue; }
            int j = i;
            while (j < n && v[j]) j++;
            splitRun(m, i, j, segs);
            i = j;
        }
        if (segs.isEmpty()) return res;
        double sx = 0, sy = 0, sw = 0;
        for (double[] s : segs) {
            double w = s[1] - s[0];
            double dev = s[2] - Math.rint(s[2]);
            sx += w * Math.cos(2 * Math.PI * dev);
            sy += w * Math.sin(2 * Math.PI * dev);
            sw += w;
        }
        double off = 0;
        if (sw > 0 && Math.sqrt(sx * sx + sy * sy) / sw > 0.2) off = Math.atan2(sy, sx) / (2 * Math.PI);
        res.offset = off;
        res.t0 = segs.get(0)[0] * hop;
        double lastEnd = -1;
        for (double[] s : segs) {
            int midi = (int) Math.round(s[2] - off);
            double start = s[0] * hop - res.t0;
            double dur = (s[1] - s[0]) * hop;
            if (!res.notes.isEmpty()) {
                Note p = res.notes.get(res.notes.size() - 1);
                if (p.midi == midi && start - lastEnd < 1.5 * hop) {
                    p.dur = start + dur - p.start;
                    lastEnd = start + dur;
                    continue;
                }
            }
            res.notes.add(new Note(start, dur, midi));
            lastEnd = start + dur;
        }
        return res;
    }

    private static void splitRun(double[] m, int a, int b, List<double[]> segs) {
        int s = a;
        int dev = 0;
        for (int i = a + 1; i < b; i++) {
            double ref = median(m, Math.max(s, i - 10), i);
            if (Math.abs(m[i] - ref) > 0.65) {
                dev++;
                if (dev >= 3) {
                    if (Math.abs(m[i] - m[i - 1]) < 0.6 && Math.abs(m[i - 1] - m[i - 2]) < 0.6 && i - 2 > s) {
                        addSeg(m, s, i - 2, segs);
                        s = i - 2;
                    }
                    dev = 0;
                }
            } else {
                dev = 0;
            }
        }
        addSeg(m, s, b, segs);
    }

    private static void addSeg(double[] m, int s, int e, List<double[]> segs) {
        if (e - s < 5) return;
        segs.add(new double[]{s, e, median(m, s, e)});
    }

    public static int estimateBpm(List<Note> notes) {
        if (notes.size() < 2) return 100;
        int best = 100;
        double bestCost = 1e9;
        for (int bpm = 70; bpm <= 160; bpm++) {
            double e = 30.0 / bpm;
            double c = 0;
            for (Note nt : notes) {
                double x = nt.start / e;
                double d = x - Math.rint(x);
                c += d * d;
                double y = nt.dur / e;
                double dd = y - Math.rint(y);
                c += 0.5 * dd * dd;
            }
            c = c / notes.size() + 0.00015 * (bpm - 70);
            if (c < bestCost) { bestCost = c; best = bpm; }
        }
        return best;
    }

    public static Q quantize(List<Note> notes, int bpm) {
        double e = 30.0 / bpm;
        int cnt = notes.size();
        Q q = new Q();
        q.on = new int[cnt];
        q.len = new int[cnt];
        q.midi = new int[cnt];
        int pos = 0;
        for (int i = 0; i < cnt; i++) {
            Note nt = notes.get(i);
            int on = (int) Math.round(nt.start / e);
            if (on < pos) on = pos;
            int end = (int) Math.round((nt.start + nt.dur) / e);
            int len = Math.max(1, end - on);
            q.on[i] = on;
            q.len[i] = len;
            q.midi[i] = nt.midi;
            pos = on + len;
        }
        q.n = cnt;
        q.total = pos;
        return q;
    }

    private static final String[] ABC_PC = {"C", "^C", "D", "^D", "E", "F", "^F", "G", "^G", "A", "^A", "B"};

    private static String abcPitch(int midi) {
        String base = ABC_PC[Music.pc(midi)];
        int oct = Math.floorDiv(midi, 12) - 1;
        StringBuilder sb = new StringBuilder();
        if (oct >= 5) {
            sb.append(base.toLowerCase());
            for (int k = 6; k <= oct; k++) sb.append('\'');
        } else {
            sb.append(base);
            for (int k = 4; k > oct; k--) sb.append(',');
        }
        return sb.toString();
    }

    public static String toAbc(List<Note> notes, int bpm, String title, String keyLabel) {
        Q q = quantize(notes, bpm);
        StringBuilder sb = new StringBuilder();
        sb.append("X:1\nT:").append(title.replace('\n', ' ')).append("\nM:4/4\nL:1/8\nQ:1/4=").append(bpm)
                .append("\n% detected key: ").append(keyLabel).append("\nK:C\n");
        int pos = 0;
        int bars = 0;
        for (int i = 0; i < q.n; i++) {
            if (q.on[i] > pos) pos = emit(sb, "z", q.on[i] - pos, pos, false);
            pos = emit(sb, abcPitch(q.midi[i]), q.len[i], pos, true);
            if (pos % 8 == 0) {
                bars++;
                sb.append(bars % 4 == 0 ? "|\n" : "| ");
            }
        }
        sb.append("|]\n");
        return sb.toString();
    }

    private static int emit(StringBuilder sb, String sym, int len, int pos, boolean tie) {
        int left = len;
        while (left > 0) {
            int room = 8 - (pos % 8);
            int take = Math.min(left, room);
            sb.append(sym);
            if (take != 1) sb.append(take);
            left -= take;
            pos += take;
            if (left > 0) {
                if (tie) sb.append('-');
                sb.append(' ');
                if (pos % 8 == 0) sb.append("| ");
            } else if (!(pos % 8 == 0)) {
                sb.append(' ');
            }
        }
        return pos;
    }
}
