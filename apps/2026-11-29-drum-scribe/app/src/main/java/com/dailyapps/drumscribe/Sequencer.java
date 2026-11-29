package com.dailyapps.drumscribe;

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

    /** Optional recording mixed under the beat (for A/B comparison). */
    public volatile float[] backing = null;
    public volatile int backingStart = 0;
    public volatile float backingGain = 0f;
    public volatile boolean notesOn = true;
    private int backingPos = -1;

    private final int[] pending = new int[64];
    private int pendingCount = 0;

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

    /** Preview a sound from the UI thread. */
    public void trigger(int track) {
        synchronized (pending) {
            if (pendingCount < pending.length) pending[pendingCount++] = track;
        }
    }

    public void render(float[] out, int n) {
        for (int i = 0; i < n; i++) out[i] = 0f;
        if (stopRequest) {
            stopRequest = false;
            playing = false;
            backingPos = -1;
            uiPlaying = false;
            uiStep = -1;
        }
        if (startRequest) {
            startRequest = false;
            playing = true;
            uiPlaying = true;
            step = 0;
            toNext = 0;
            backingPos = backingStart;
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
        float[] bk = backing;
        if (playing && bk != null && backingPos >= 0 && backingGain > 0f) {
            float g = backingGain;
            for (int k = 0; k < n && backingPos < bk.length; k++) out[k] += bk[backingPos++] * g;
        }
        int i = 0;
        while (i < n) {
            if (playing) {
                if (toNext <= 0) {
                    doStep();
                }
                int chunk = (int) Math.ceil(toNext);
                if (chunk < 1) chunk = 1;
                if (chunk > n - i) chunk = n - i;
                mix(out, i, chunk);
                i += chunk;
                toNext -= chunk;
            } else {
                mix(out, i, n - i);
                i = n;
            }
        }
    }

    private void doStep() {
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
            if (!audible || !notesOn) continue;
            play(t, VEL_GAIN[v & 3] * p.vol[t]);
            uiHit[t] = now;
        }
        double sps = sr * 60.0 / Math.max(30, p.bpm) / 4.0;
        double sw = Math.max(0, Math.min(0.5, p.swing));
        double lenSamples = (step % 2 == 0) ? sps * (1 + sw) : sps * (1 - sw);
        if (len % 2 == 1 && step == len - 1) lenSamples = sps; // odd lengths: keep last step straight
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
