package com.dailyapps.drumscribe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Turns classified onsets into a quantised beat: finds the tempo and beat
 * positions (following the player's drift), the downbeat, swing, velocities,
 * and folds repeated bars into patterns plus a song chain.
 */
public final class Transcriber {
    private Transcriber() {}

    public static final int MAX_BARS = 64;

    public static class Params {
        public float onsetSens = 0.5f;   // how easily a sound counts as a hit
        public float pieceSens = 0.5f;   // how easily a quieter piece is heard under a louder one
        public boolean fixedTempo = false;
        public int fixedBpm = 100;
        public int countInEnd = 0;       // sample where the first bar was cued (fixed tempo)
        public int bpmOverride = 0;      // 0 = detect
        public int shift16 = 0;          // move bar lines by 16ths
        public boolean merge = true;
        public boolean applySwing = true;
        public boolean follow = true;    // track tempo drift (auto mode)

        public String encode() {
            return onsetSens + "," + pieceSens + "," + (fixedTempo ? 1 : 0) + "," + fixedBpm + "," + countInEnd + ","
                    + bpmOverride + "," + shift16 + "," + (merge ? 1 : 0) + "," + (applySwing ? 1 : 0) + "," + (follow ? 1 : 0);
        }

        public static Params decode(String s) {
            Params p = new Params();
            if (s == null) return p;
            try {
                String[] f = s.split(",");
                p.onsetSens = Float.parseFloat(f[0]);
                p.pieceSens = Float.parseFloat(f[1]);
                p.fixedTempo = "1".equals(f[2]);
                p.fixedBpm = Integer.parseInt(f[3]);
                p.countInEnd = Integer.parseInt(f[4]);
                p.bpmOverride = Integer.parseInt(f[5]);
                p.shift16 = Integer.parseInt(f[6]);
                p.merge = "1".equals(f[7]);
                p.applySwing = "1".equals(f[8]);
                p.follow = "1".equals(f[9]);
            } catch (Exception ignored) {
            }
            return p;
        }
    }

    public static class Hit {
        public int sample;
        public int piece;
        public float gain;
        public float devMs;
        public int bar, step;
    }

    public static class Result {
        public Project project;
        public int bars;
        public int patterns;
        public float bpm;
        public float detectedSwing;
        public int firstBarSample;
        public int onsets;
        public List<Hit> hits = new ArrayList<>();
        public float[] meanDev = new float[Project.TRACKS];
        public float[] sdDev = new float[Project.TRACKS];
        public int[] count = new int[Project.TRACKS];
        public float tightness;   // mean absolute deviation (ms)
        public float offset;      // overall mean deviation (ms), + = late
        public String message;
    }

    public static Result run(Analyzer.Result ar, List<Analyzer.Onset> onsets, Kit kit, Params prm) {
        Result res = new Result();
        res.onsets = onsets.size();
        Project proj = new Project();
        proj.songMode = true;
        res.project = proj;

        // 1. classify every onset
        float thr = 0.36f - 0.30f * prm.pieceSens;
        List<Hit> raw = new ArrayList<>();
        float[] g = new float[Project.TRACKS];
        for (Analyzer.Onset o : onsets) {
            if (prm.fixedTempo && o.sample < prm.countInEnd - Analyzer.SR * 60 / Math.max(30, prm.fixedBpm) / 2) continue;
            boolean[] hit = kit.classify(o, thr, g);
            for (int p = 0; p < Project.TRACKS; p++) {
                if (!hit[p]) continue;
                Hit h = new Hit();
                h.sample = o.sample;
                h.piece = p;
                h.gain = Math.max(g[p], 1e-6f);
                raw.add(h);
            }
        }
        if (raw.isEmpty()) {
            res.message = "No drum hits were heard. Try moving closer, or raise the sensitivity.";
            return res;
        }
        int firstS = Integer.MAX_VALUE, lastS = 0;
        for (Hit h : raw) {
            firstS = Math.min(firstS, h.sample);
            lastS = Math.max(lastS, h.sample);
        }

        // 2. beat positions (in samples)
        double periodS; // samples per beat
        double[] beats;
        if (prm.fixedTempo || prm.bpmOverride > 0) {
            int bpm = prm.bpmOverride > 0 ? prm.bpmOverride : prm.fixedBpm;
            periodS = Analyzer.SR * 60.0 / bpm;
        } else {
            periodS = estimatePeriodFrames(ar.flux) * Analyzer.HOP;
        }
        boolean tracked = !prm.fixedTempo && prm.follow;
        if (tracked) {
            beats = trackBeats(ar.flux, periodS / Analyzer.HOP);
            if (beats.length < 4) beats = rigid(onsets, periodS, firstS, lastS);
        } else {
            beats = rigid(onsets, periodS, firstS, lastS);
        }
        beats = extend(beats, firstS - 2 * periodS, lastS + 2 * periodS, periodS);

        // 3. position of every hit on the 16th grid
        int nb = beats.length;
        int[] slot = new int[raw.size()];
        float[] dev16 = new float[raw.size()];
        float[] sixMs = new float[raw.size()];
        for (int i = 0; i < raw.size(); i++) {
            Hit h = raw.get(i);
            int b = Arrays.binarySearch(beats, h.sample);
            if (b < 0) b = -b - 2;
            b = Math.max(0, Math.min(nb - 2, b));
            double frac = (h.sample - beats[b]) / (beats[b + 1] - beats[b]);
            double pos = (b + frac) * 4.0;
            int s = (int) Math.round(pos);
            slot[i] = s;
            dev16[i] = (float) (pos - s);
            double sixteenthMs = (beats[b + 1] - beats[b]) / 4.0 / Analyzer.SR * 1000.0;
            sixMs[i] = (float) sixteenthMs;
            h.devMs = (float) (dev16[i] * sixteenthMs);
        }

        // 4. swing: off-16ths played late relative to on-16ths
        double oddSum = 0, evenSum = 0;
        int oddN = 0, evenN = 0;
        for (int i = 0; i < raw.size(); i++) {
            if ((slot[i] & 1) == 1) { oddSum += dev16[i]; oddN++; }
            else { evenSum += dev16[i]; evenN++; }
        }
        float swing = 0f;
        if (oddN >= 4 && evenN >= 4) swing = (float) (oddSum / oddN - evenSum / evenN);
        swing = Math.max(0f, Math.min(0.5f, swing));
        res.detectedSwing = swing;
        float useSwing = (prm.applySwing && swing >= 0.04f) ? swing : 0f;
        proj.swing = useSwing;
        if (useSwing > 0) {
            for (int i = 0; i < raw.size(); i++) {
                if ((slot[i] & 1) == 1) {
                    Hit h = raw.get(i);
                    h.devMs = (dev16[i] - useSwing) * sixMs[i];
                }
            }
        }

        // 5. downbeat
        int down; // beat index (mod 4) of beat 1
        if (prm.fixedTempo) {
            int best = 0;
            double bd = Double.MAX_VALUE;
            for (int b = 0; b < nb; b++) {
                double d = Math.abs(beats[b] - prm.countInEnd);
                if (d < bd) { bd = d; best = b; }
            }
            down = best % 4;
        } else {
            double[] kickAt = new double[nb], snareAt = new double[nb];
            for (int i = 0; i < raw.size(); i++) {
                if ((slot[i] & 3) != 0) continue;
                int b = slot[i] / 4;
                if (b < 0 || b >= nb) continue;
                Hit h = raw.get(i);
                if (h.piece == 0) kickAt[b] += 1;
                else if (h.piece == 1 || h.piece == 2) snareAt[b] += 1;
                else if (h.piece == 7) kickAt[b] += 0.5; // crashes like beat one
            }
            double bestScore = -1e9;
            down = 0;
            for (int p = 0; p < 4; p++) {
                double sc = 0;
                for (int b = 0; b < nb; b++) {
                    int m = ((b - p) % 4 + 4) % 4;
                    if (m == 0) sc += kickAt[b] - 0.6 * snareAt[b];
                    else if (m == 2) sc += 0.5 * kickAt[b] - 0.3 * snareAt[b];
                    else sc += snareAt[b] * 0.8 - 0.2 * kickAt[b];
                }
                if (sc > bestScore) { bestScore = sc; down = p; }
            }
        }
        int origin = down * 4 + prm.shift16;
        int minRel = Integer.MAX_VALUE;
        for (int i = 0; i < raw.size(); i++) minRel = Math.min(minRel, slot[i] - origin);
        int firstBar = Math.floorDiv(minRel, 16);
        origin += firstBar * 16;
        int originBeat = Math.floorDiv(origin, 4);
        if (originBeat >= 0 && originBeat < nb) res.firstBarSample = (int) beats[originBeat];
        else res.firstBarSample = Math.max(0, firstS);

        // 6. per-piece velocity scale
        float[] median = new float[Project.TRACKS];
        for (int p = 0; p < Project.TRACKS; p++) {
            List<Float> gs = new ArrayList<>();
            for (Hit h : raw) if (h.piece == p) gs.add(h.gain);
            if (gs.isEmpty()) continue;
            java.util.Collections.sort(gs);
            median[p] = gs.get(gs.size() / 2);
        }

        // 7. bars
        int maxBar = 0;
        for (int i = 0; i < raw.size(); i++) {
            Hit h = raw.get(i);
            int rel = slot[i] - origin;
            h.bar = rel / 16;
            h.step = rel % 16;
            maxBar = Math.max(maxBar, h.bar);
        }
        int bars = Math.min(MAX_BARS, maxBar + 1);
        byte[][][] grid = new byte[bars][Project.TRACKS][Project.STEPS];
        float[][][] best = new float[bars][Project.TRACKS][Project.STEPS];
        for (Hit h : raw) {
            if (h.bar >= bars) continue;
            float rel = h.gain / Math.max(1e-6f, median[h.piece]);
            // kicks, toms and cymbals are rarely ghosted: very faint ones are usually bleed or ringing
            boolean ghostable = h.piece == 1 || h.piece == 2 || h.piece == 3;
            if (!ghostable && rel < 0.3f) continue;
            int v = rel > 1.45f ? 3 : (rel < 0.55f ? 1 : 2);
            if (h.gain > best[h.bar][h.piece][h.step]) {
                best[h.bar][h.piece][h.step] = h.gain;
                grid[h.bar][h.piece][h.step] = (byte) v;
            }
            res.hits.add(h);
        }
        // trim empty bars at the end
        while (bars > 1 && emptyBar(grid[bars - 1])) bars--;

        // 8. fold repeated bars into patterns
        List<int[]> members = new ArrayList<>();
        List<byte[][]> reps = new ArrayList<>();
        int[] barCluster = new int[bars];
        for (int b = 0; b < bars; b++) {
            int found = -1;
            if (prm.merge) {
                int tol = 3 + countHits(grid[b]) / 8;
                int bestD = Integer.MAX_VALUE;
                for (int c = 0; c < reps.size(); c++) {
                    int d = dist(grid[b], reps.get(c));
                    if (d <= tol && d < bestD) { bestD = d; found = c; }
                }
            }
            if (found < 0) {
                members.add(new int[]{b});
                reps.add(copy(grid[b]));
                found = reps.size() - 1;
            } else {
                int[] m = members.get(found);
                int[] nm = Arrays.copyOf(m, m.length + 1);
                nm[m.length] = b;
                members.set(found, nm);
                reps.set(found, consensus(grid, nm));
            }
            barCluster[b] = found;
        }
        while (reps.size() > Project.PATTERNS) {
            int ba = 0, bb = 1, bd = Integer.MAX_VALUE;
            for (int a = 0; a < reps.size(); a++)
                for (int c = a + 1; c < reps.size(); c++) {
                    int d = dist(reps.get(a), reps.get(c));
                    if (d < bd) { bd = d; ba = a; bb = c; }
                }
            int[] ma = members.get(ba), mb = members.get(bb);
            int[] nm = Arrays.copyOf(ma, ma.length + mb.length);
            System.arraycopy(mb, 0, nm, ma.length, mb.length);
            members.set(ba, nm);
            reps.set(ba, consensus(grid, nm));
            members.remove(bb);
            reps.remove(bb);
            for (int b = 0; b < bars; b++) {
                if (barCluster[b] == bb) barCluster[b] = ba;
                else if (barCluster[b] > bb) barCluster[b]--;
            }
        }
        // reorder clusters by first appearance
        int[] order = new int[reps.size()];
        Arrays.fill(order, -1);
        int next = 0;
        for (int b = 0; b < bars; b++) if (order[barCluster[b]] < 0) order[barCluster[b]] = next++;
        for (int c = 0; c < reps.size(); c++) {
            int p = order[c];
            if (p < 0) continue;
            byte[][] r = reps.get(c);
            for (int t = 0; t < Project.TRACKS; t++) System.arraycopy(r[t], 0, proj.steps[p][t], 0, Project.STEPS);
        }
        proj.chain = new int[bars];
        for (int b = 0; b < bars; b++) proj.chain[b] = order[barCluster[b]];
        res.bars = bars;
        res.patterns = next;

        // 9. tempo and timing stats
        int b0 = Math.max(0, Math.min(nb - 2, Arrays.binarySearch(beats, firstS) < 0 ? -Arrays.binarySearch(beats, firstS) - 2 : Arrays.binarySearch(beats, firstS)));
        int b1 = Math.max(b0 + 1, Math.min(nb - 1, b0 + Math.max(1, (int) Math.round((lastS - firstS) / periodS))));
        double meanBeat = (beats[b1] - beats[b0]) / (b1 - b0);
        if (!(meanBeat > 0)) meanBeat = periodS;
        res.bpm = (float) (Analyzer.SR * 60.0 / meanBeat);
        proj.bpm = Math.max(40, Math.min(240, Math.round(res.bpm)));

        double all = 0, absAll = 0;
        int nAll = 0;
        for (int p = 0; p < Project.TRACKS; p++) {
            double s = 0, s2 = 0;
            int n = 0;
            for (Hit h : res.hits) {
                if (h.piece != p) continue;
                s += h.devMs;
                s2 += h.devMs * h.devMs;
                n++;
            }
            res.count[p] = n;
            if (n > 0) {
                res.meanDev[p] = (float) (s / n);
                res.sdDev[p] = (float) Math.sqrt(Math.max(0, s2 / n - (s / n) * (s / n)));
            }
            all += s;
            nAll += n;
        }
        for (Hit h : res.hits) absAll += Math.abs(h.devMs);
        res.offset = nAll > 0 ? (float) (all / nAll) : 0f;
        res.tightness = nAll > 0 ? (float) (absAll / nAll) : 0f;
        return res;
    }

    // ------------------------------------------------------------ tempo

    /** Beat period in flux frames from the autocorrelation of the onset envelope, biased toward ~115 BPM. */
    public static double estimatePeriodFrames(float[] flux) {
        int F = flux.length;
        float[] o = envelope(flux);
        double fr = Analyzer.FRAME_RATE;
        int lmin = (int) Math.floor(60 * fr / 200), lmax = (int) Math.ceil(60 * fr / 55);
        if (F < lmax * 2 + 4) return 60 * fr / 110;
        double[] ac = new double[2 * lmax + 3];
        for (int l = lmin; l < ac.length && l < F; l++) {
            double s = 0;
            for (int i = 0; i + l < F; i++) s += o[i] * o[i + l];
            ac[l] = s / (F - l);
        }
        double[] sc = new double[lmax + 2];
        int best = lmin;
        for (int l = lmin; l <= lmax; l++) {
            double bpm = 60 * fr / l;
            double w = Math.exp(-0.5 * Math.pow(Math.log(bpm / 115.0) / Math.log(2) / 0.9, 2));
            double v = ac[l] + (2 * l < ac.length ? 0.5 * ac[2 * l] : 0);
            sc[l] = w * v;
            if (sc[l] > sc[best]) best = l;
        }
        double p = best;
        if (best > lmin && best < lmax) {
            double a = sc[best - 1], b = sc[best], c = sc[best + 1];
            double den = a - 2 * b + c;
            if (Math.abs(den) > 1e-12) p = best + 0.5 * (a - c) / den;
        }
        return p;
    }

    private static float[] envelope(float[] flux) {
        int F = flux.length;
        float[] o = new float[F];
        int W = 16;
        double[] pre = new double[F + 1];
        for (int i = 0; i < F; i++) pre[i + 1] = pre[i] + flux[i];
        for (int i = 0; i < F; i++) {
            int lo = Math.max(0, i - W), hi = Math.min(F, i + W + 1);
            double m = (pre[hi] - pre[lo]) / (hi - lo);
            o[i] = (float) Math.max(0, flux[i] - m);
        }
        return o;
    }

    /** Dynamic-programming beat tracker: beats that land on onsets while keeping a steady-ish spacing. */
    static double[] trackBeats(float[] flux, double period) {
        int F = flux.length;
        float[] o = envelope(flux);
        double mean = 0;
        for (float v : o) mean += v;
        mean /= Math.max(1, F);
        double var = 0;
        for (float v : o) var += (v - mean) * (v - mean);
        double sd = Math.sqrt(var / Math.max(1, F));
        if (sd < 1e-9) return new double[0];
        double[] C = new double[F];
        int[] back = new int[F];
        double alpha = 100;
        int lo = (int) Math.round(period / 2), hi = (int) Math.round(period * 2);
        for (int t = 0; t < F; t++) {
            double ot = o[t] / sd;
            double best = -1e18;
            int arg = -1;
            for (int tau = t - hi; tau <= t - lo; tau++) {
                if (tau < 0) continue;
                double lg = Math.log((t - tau) / period);
                double v = C[tau] - alpha * lg * lg;
                if (v > best) { best = v; arg = tau; }
            }
            if (arg >= 0 && best > 0) {
                C[t] = ot + best;
                back[t] = arg;
            } else {
                C[t] = ot;
                back[t] = -1;
            }
        }
        // best end point in the last period of activity
        int lastActive = F - 1;
        while (lastActive > 0 && o[lastActive] <= 0) lastActive--;
        int end = lastActive;
        for (int t = Math.max(0, lastActive - (int) period); t <= Math.min(F - 1, lastActive + 2); t++)
            if (C[t] > C[end]) end = t;
        List<Integer> bl = new ArrayList<>();
        for (int t = end; t >= 0; t = back[t]) {
            bl.add(t);
            if (back[t] < 0) break;
        }
        double[] out = new double[bl.size()];
        for (int i = 0; i < out.length; i++) out[i] = bl.get(out.length - 1 - i) * (double) Analyzer.HOP;
        return out;
    }

    /** Fixed-tempo grid with the phase that best fits the onsets. */
    static double[] rigid(List<Analyzer.Onset> onsets, double periodS, int firstS, int lastS) {
        double six = periodS / 4;
        double sigma = six * 0.15;
        double bestPh = 0, bestSc = -1;
        for (int k = 0; k < 96; k++) {
            double ph = periodS * k / 96.0;
            double sc = 0;
            for (Analyzer.Onset o : onsets) {
                double r = (o.sample - ph) / six;
                double d = (r - Math.round(r)) * six;
                double w = Math.round(r) % 4 == 0 ? 1.3 : 1.0;
                sc += w * o.strength * Math.exp(-0.5 * (d / sigma) * (d / sigma));
            }
            if (sc > bestSc) { bestSc = sc; bestPh = ph; }
        }
        int k0 = (int) Math.floor((firstS - bestPh) / periodS) - 1;
        int k1 = (int) Math.ceil((lastS - bestPh) / periodS) + 1;
        double[] b = new double[Math.max(2, k1 - k0 + 1)];
        for (int i = 0; i < b.length; i++) b[i] = bestPh + (k0 + i) * periodS;
        return b;
    }

    static double[] extend(double[] beats, double from, double to, double period) {
        List<Double> l = new ArrayList<>();
        for (double v : beats) l.add(v);
        if (l.size() < 2) {
            l.clear();
            l.add(from);
            l.add(from + period);
        }
        while (l.get(0) > from) {
            double step = l.get(1) - l.get(0);
            if (step < period * 0.3) step = period;
            l.add(0, l.get(0) - step);
        }
        while (l.get(l.size() - 1) < to) {
            int n = l.size();
            double step = l.get(n - 1) - l.get(n - 2);
            if (step < period * 0.3) step = period;
            l.add(l.get(n - 1) + step);
        }
        double[] out = new double[l.size()];
        for (int i = 0; i < out.length; i++) out[i] = l.get(i);
        return out;
    }

    // ------------------------------------------------------------ bar helpers

    private static boolean emptyBar(byte[][] g) {
        return countHits(g) == 0;
    }

    private static int countHits(byte[][] g) {
        int n = 0;
        for (byte[] r : g) for (byte v : r) if (v > 0) n++;
        return n;
    }

    private static int dist(byte[][] a, byte[][] b) {
        int d = 0;
        for (int t = 0; t < Project.TRACKS; t++)
            for (int s = 0; s < Project.STEPS; s++)
                if ((a[t][s] > 0) != (b[t][s] > 0)) d++;
        return d;
    }

    private static byte[][] copy(byte[][] g) {
        byte[][] c = new byte[Project.TRACKS][];
        for (int t = 0; t < Project.TRACKS; t++) c[t] = g[t].clone();
        return c;
    }

    /** A cell is on if it was played in at least half the bars; velocity is the rounded average. */
    private static byte[][] consensus(byte[][][] grid, int[] bars) {
        byte[][] c = new byte[Project.TRACKS][Project.STEPS];
        for (int t = 0; t < Project.TRACKS; t++)
            for (int s = 0; s < Project.STEPS; s++) {
                int on = 0, vs = 0;
                for (int b : bars) {
                    int v = grid[b][t][s];
                    if (v > 0) { on++; vs += v; }
                }
                if (on * 2 >= bars.length && on > 0) c[t][s] = (byte) Math.max(1, Math.min(3, Math.round(vs / (float) on)));
            }
        return c;
    }
}
