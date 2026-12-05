package com.dailyapps.beatgrid;

/**
 * Sample-accurate step sequencer and voice mixer. Used both by the live audio
 * thread and by the offline WAV renderer.
 */
public class Sequencer {
    public static final float[] VEL_GAIN = {0f, 0.38f, 0.72f, 1.0f};
    private static final int MAXV = 32;
    private static final int CHOKE = 96;

    public final int sr;
    public volatile Project proj;
    public final float[][] samples = new float[Project.TRACKS][];

    private final float[][] vSample = new float[MAXV][];
    private final int[] vPos = new int[MAXV];
    private final float[] vGain = new float[MAXV];
    private final int[] vTrack = new int[MAXV];
    private final int[] vRelease = new int[MAXV];
    private final boolean[] vActive = new boolean[MAXV];

    private boolean playing = false;
    private volatile boolean startRequest = false;
    private volatile boolean stopRequest = false;
    private int step = 0;
    private int patIndex = 0;
    private int chainPos = 0;
    private double toNext = 0;

    /** Pattern to switch to at the end of the bar (pattern mode), -1 = none. */
    public volatile int queued = -1;
    public volatile int startPattern = 0;

    // UI-readable state
    public volatile int uiStep = -1;
    public volatile int uiPattern = 0;
    public volatile int uiChainPos = 0;
    public volatile boolean uiPlaying = false;
    public final long[] uiHit = new long[Project.TRACKS];
    public int barsCompleted = 0;

    private final int[] pending = new int[64];
    private int pendingCount = 0;

    // live-recording timing (UI thread reads these)
    public volatile long uiStepNanos = 0;
    public volatile double uiStepNs = 0;
    private long renderStartNanos = 0;

    // mono bass synth voice
    private double bPhase = 0, bFreq = 110, bTarget = 110;
    private double bEnv = 0, bFiltEnv = 0, bLevel = 0;
    private boolean bGate = false;
    private int bGateLeft = -1;
    private float bAccent = 0;
    private double svLow = 0, svBand = 0;
    private volatile int previewBass = -1;

    public Sequencer(int sr, Project p) {
        this.sr = sr;
        this.proj = p;
    }

    public void rebuildAll() {
        Project p = proj;
        for (int t = 0; t < Project.TRACKS; t++) rebuild(t, p);
    }

    public void rebuild(int t, Project p) {
        samples[t] = DrumSynth.make(t, p.kit, p.tune[t], p.decay[t], sr);
    }

    public void start() {
        startRequest = true;
        stopRequest = false;
    }

    public void stop() {
        stopRequest = true;
        startRequest = false;
    }

    /** Preview a bass note (scale degree) from the UI thread. */
    public void triggerBass(int degree) {
        previewBass = degree;
    }

    /** Step of the playing pattern nearest to the given time (for live recording). */
    public int quantizedStep(long tNanos) {
        Project p = proj;
        int st = uiStep;
        int pat = uiPattern;
        if (st < 0 || pat < 0 || pat >= Project.PATTERNS) return -1;
        int len = p.length[pat];
        double stepNs = uiStepNs;
        if (stepNs <= 0) return st;
        double d = (tNanos - uiStepNanos) / stepNs;
        int off = (int) Math.floor(d + 0.5);
        return ((st + off) % len + len) % len;
    }

    /** Preview a sound from the UI thread. */
    public void trigger(int track) {
        synchronized (pending) {
            if (pendingCount < pending.length) pending[pendingCount++] = track;
        }
    }

    public void render(float[] out, int n) {
        for (int i = 0; i < n; i++) out[i] = 0f;
        renderStartNanos = System.nanoTime();
        if (stopRequest) {
            stopRequest = false;
            playing = false;
            uiPlaying = false;
            uiStep = -1;
            bGate = false;
        }
        int pb = previewBass;
        if (pb >= 0) {
            previewBass = -1;
            Project pp = proj;
            bassNote(pp, pb, false, false, (int) (sr * 0.3));
        }
        if (startRequest) {
            startRequest = false;
            playing = true;
            uiPlaying = true;
            step = 0;
            toNext = 0;
            Project p = proj;
            if (p.songMode) {
                chainPos = 0;
                patIndex = p.chain[0];
            } else {
                patIndex = startPattern;
                queued = -1;
            }
        }
        synchronized (pending) {
            for (int k = 0; k < pendingCount; k++) {
                int t = pending[k];
                play(t, 0.8f * proj.vol[t] + 0.1f);
            }
            pendingCount = 0;
        }
        int i = 0;
        while (i < n) {
            if (playing) {
                if (toNext <= 0) {
                    doStep(i);
                }
                int chunk = (int) Math.ceil(toNext);
                if (chunk < 1) chunk = 1;
                if (chunk > n - i) chunk = n - i;
                mix(out, i, chunk);
                renderBass(out, i, chunk);
                i += chunk;
                toNext -= chunk;
            } else {
                mix(out, i, n - i);
                renderBass(out, i, n - i);
                i = n;
            }
        }
    }

    private void doStep(int offset) {
        Project p = proj;
        if (patIndex < 0 || patIndex >= Project.PATTERNS) patIndex = 0;
        int len = p.length[patIndex];
        if (step >= len) step = 0;
        uiStep = step;
        uiPattern = patIndex;
        uiChainPos = chainPos;
        byte[][] pat = p.steps[patIndex];
        long now = System.nanoTime();
        boolean anySolo = false;
        for (int t = 0; t < Project.TRACKS; t++) if (p.solo[t]) anySolo = true;
        for (int t = 0; t < Project.TRACKS; t++) {
            int v = pat[t][step];
            if (v <= 0) continue;
            boolean audible = anySolo ? p.solo[t] : !p.mute[t];
            if (!audible) continue;
            play(t, VEL_GAIN[v & 3] * p.vol[t]);
            uiHit[t] = now;
        }
        double sps = sr * 60.0 / Math.max(30, p.bpm) / 4.0;
        double sw = Math.max(0, Math.min(0.5, p.swing));
        double lenSamples = (step % 2 == 0) ? sps * (1 + sw) : sps * (1 - sw);
        if (len % 2 == 1 && step == len - 1) lenSamples = sps; // odd lengths: keep last step straight
        uiStepNanos = renderStartNanos + (long) (offset * 1e9 / sr);
        uiStepNs = sps * 1e9 / sr;

        // bass line
        int bv = p.bass[patIndex][step];
        boolean bassOn = (bv & Project.B_ON) != 0 && !p.bassMute && !anySolo;
        if (bassOn) {
            int nb = p.bass[patIndex][(step + 1) % len];
            boolean tieNext = (nb & Project.B_ON) != 0 && (nb & Project.B_SLIDE) != 0 && step + 1 < len;
            boolean slideIn = (bv & Project.B_SLIDE) != 0;
            bassNote(p, bv & Project.B_DEG, (bv & Project.B_ACC) != 0, slideIn, tieNext ? -1 : (int) (lenSamples * 0.72));
        } else {
            bGate = false;
        }
        toNext += lenSamples;
        step++;
        if (step >= len) {
            step = 0;
            barsCompleted++;
            if (p.songMode) {
                chainPos++;
                if (chainPos >= p.chain.length) chainPos = 0;
                patIndex = p.chain[chainPos];
            } else {
                int q = queued;
                if (q >= 0) {
                    patIndex = q;
                    queued = -1;
                }
            }
        }
    }

    private void bassNote(Project p, int degree, boolean accent, boolean slideIn, int gateSamples) {
        double f = 440.0 * Math.pow(2.0, (p.bassMidi(degree) - 69) / 12.0);
        if (slideIn && bGate) {
            bTarget = f;
        } else {
            bTarget = f;
            bFreq = f;
            bEnv = 1;
            bFiltEnv = 1;
            bAccent = accent ? 1f : 0f;
        }
        if (accent) bAccent = 1f;
        bGate = true;
        bGateLeft = gateSamples;
    }

    private static double polyBlep(double t, double dt) {
        if (t < dt) {
            t /= dt;
            return t + t - t * t - 1.0;
        } else if (t > 1.0 - dt) {
            t = (t - 1.0) / dt;
            return t * t + t + t + 1.0;
        }
        return 0.0;
    }

    private void renderBass(float[] out, int off, int n) {
        if (!bGate && bLevel < 1e-5) {
            bLevel = 0;
            return;
        }
        Project p = proj;
        double ampCoef = Math.exp(-1.0 / ((0.25 + p.bassDecay * 2.5) * sr));
        double filtCoef = Math.exp(-1.0 / ((0.04 + p.bassDecay * 0.5) * sr));
        double glideCoef = 1.0 - Math.exp(-1.0 / (0.035 * sr));
        double baseFc = 60.0 * Math.pow(2.0, p.bassCutoff * 7.2);
        double envAmt = p.bassEnv * (3.0 + 3.0 * bAccent);
        double q = 2.0 * (1.0 - p.bassReso * 0.93);
        float vol = p.bassVol * (0.6f + 0.4f * bAccent);
        boolean square = p.bassWave == 1;
        double maxFc = sr * 0.2;
        int end = off + n;
        for (int i = off; i < end; i++) {
            if (bGateLeft > 0) {
                bGateLeft--;
                if (bGateLeft == 0) bGate = false;
            }
            double target;
            if (bGate) {
                bEnv *= ampCoef;
                target = bEnv;
            } else {
                target = 0;
            }
            bLevel += (target - bLevel) * (bGate ? 0.02 : 0.006);
            bFiltEnv *= filtCoef;
            bFreq += (bTarget - bFreq) * glideCoef;

            double dt = bFreq / sr;
            bPhase += dt;
            if (bPhase >= 1.0) bPhase -= 1.0;
            double osc;
            if (square) {
                osc = (bPhase < 0.5 ? 1.0 : -1.0) + polyBlep(bPhase, dt);
                double p2 = bPhase + 0.5;
                if (p2 >= 1.0) p2 -= 1.0;
                osc -= polyBlep(p2, dt);
            } else {
                osc = 2.0 * bPhase - 1.0 - polyBlep(bPhase, dt);
            }

            double fc = baseFc * (1.0 + envAmt * bFiltEnv);
            if (fc > maxFc) fc = maxFc;
            if (fc < 30) fc = 30;
            double fk = 2.0 * Math.sin(Math.PI * fc / (2.0 * sr));
            for (int k = 0; k < 2; k++) {
                svLow += fk * svBand;
                double high = osc - svLow - q * svBand;
                svBand += fk * high;
            }
            if (Double.isNaN(svLow) || Math.abs(svLow) > 50) { svLow = 0; svBand = 0; }
            double v = Math.tanh(svLow * 1.3) * bLevel * vol * 0.8;
            out[i] += (float) v;
        }
    }

    private void play(int t, float gain) {
        float[] s = samples[t];
        if (s == null || gain <= 0.001f) return;
        if (t == 3) {
            // closed hat chokes open hat
            for (int k = 0; k < MAXV; k++)
                if (vActive[k] && vTrack[k] == 4 && vRelease[k] == 0) vRelease[k] = CHOKE;
        }
        if (t == 4) {
            for (int k = 0; k < MAXV; k++)
                if (vActive[k] && vTrack[k] == 4 && vRelease[k] == 0) vRelease[k] = CHOKE;
        }
        int slot = -1;
        for (int k = 0; k < MAXV; k++) if (!vActive[k]) { slot = k; break; }
        if (slot < 0) {
            int best = 0;
            for (int k = 1; k < MAXV; k++) if (vPos[k] > vPos[best]) best = k;
            slot = best;
        }
        vActive[slot] = true;
        vSample[slot] = s;
        vPos[slot] = 0;
        vGain[slot] = gain;
        vTrack[slot] = t;
        vRelease[slot] = 0;
    }

    private void mix(float[] out, int off, int n) {
        for (int k = 0; k < MAXV; k++) {
            if (!vActive[k]) continue;
            float[] s = vSample[k];
            int pos = vPos[k];
            float g = vGain[k];
            int rel = vRelease[k];
            int end = off + n;
            for (int i = off; i < end; i++) {
                if (pos >= s.length) { vActive[k] = false; break; }
                float v = s[pos++] * g;
                if (rel > 0) {
                    v *= rel / (float) CHOKE;
                    rel--;
                    if (rel == 0) { vActive[k] = false; break; }
                }
                out[i] += v;
            }
            vPos[k] = pos;
            vRelease[k] = rel;
        }
    }
}
