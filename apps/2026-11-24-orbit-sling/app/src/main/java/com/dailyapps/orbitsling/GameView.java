package com.dailyapps.orbitsling;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Random;

public class GameView extends View {
    private static final int MENU = 0;
    private static final int PLAY = 1;
    private static final int LOADING = 2;
    private static final int STATS = 3;
    private static final int AIM = 0;
    private static final int FLY = 1;
    private static final int WON = 2;
    private static final int FAIL = 3;
    private static final int SEARCH = 4;
    private static final int MAXL = 60;
    private static final int PAGE = 30;
    private static final int COLS = 5;
    private static final int ROWS = 6;
    private static final int BG = 0xFF0B0E1F;
    private static final int[] PLANET_COLORS = {
            0xFF4FC3F7, 0xFFFFB74D, 0xFF9575CD, 0xFF81C784, 0xFFF06292
    };
    private static final String[] SECTOR_NAMES = {"Inner System", "Outer Reaches"};
    private static final int[] DAILY_DIFF = {0, 42, 12, 16, 20, 26, 30, 36}; // by Calendar.DAY_OF_WEEK

    private final SharedPreferences prefs;
    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final HashMap<Integer, Level> cache = new HashMap<Integer, Level>();
    private final Synth synth = new Synth();
    private final float[] hsv = new float[3];
    private final Path path = new Path();

    private final float[] starX = new float[90];
    private final float[] starY = new float[90];
    private final float[] starP = new float[90];

    private int mode = MENU;
    private int state = AIM;
    private int key = 1;      // > 0 level number, < 0 daily (-yyyymmdd)
    private int level = 1;    // difficulty number shown / used for hints
    private Level lv;
    private final Level.Probe probe = new Level.Probe();
    private final Level.Probe preview = new Level.Probe();
    private int shots;
    private float failTimer;
    private String failText = "";
    private float originX, originY;
    private float clock, launchClock;
    private float flashX, flashY, flashT;
    private int loadingFor;
    private final float[] trailX = new float[1200];
    private final float[] trailY = new float[1200];
    private final float[] trailT = new float[1200];
    private final float[] trailV = new float[1200];
    private int trailN;
    private int trailStart;
    private static final float TRAIL_LIFE = 3.5f;
    private float flightTotal;
    private float flightNow;
    private float lastAvg, lastBest;
    private boolean newBest;
    private int prevBestShots;
    private int searchKind;
    private final RectF btnOrbit = new RectF();
    private final RectF btnLong = new RectF();
    private float acc;
    private int lastStars;
    private float brakeFuel;
    private boolean braking;
    private int brakeTicks;
    private static final float BRAKE_SECONDS = 0.6f;   // fuel per charge
    private static final float BRAKE_PER_STEP = 0.985f; // about 1.5 per second

    // camera and effects
    private float camZ = 1f;
    private float shakeAmp;
    private final Random fx = new Random();
    private static final int MAXPT = 360;
    private final float[] ptX = new float[MAXPT];
    private final float[] ptY = new float[MAXPT];
    private final float[] ptVX = new float[MAXPT];
    private final float[] ptVY = new float[MAXPT];
    private final float[] ptLife = new float[MAXPT];
    private final float[] ptMax = new float[MAXPT];
    private final int[] ptCol = new int[MAXPT];

    // ghost of the best run, and the path of the current run
    private final float[] runX = new float[900];
    private final float[] runY = new float[900];
    private int runN;
    private float[] ghostX = new float[0];
    private float[] ghostY = new float[0];

    private boolean dragging;
    private float tx0, ty0, tx1, ty1;
    private int downBtn;
    private int downCell = -1;
    private int page = 0;

    private float s;
    private float worldH = 2.6f;
    private long lastNanos;
    private float time;

    private final RectF btnBack = new RectF();
    private final RectF btnRetry = new RectF();
    private final RectF btnNext = new RectF();
    private final RectF btnAgain = new RectF();
    private final RectF btnLevels = new RectF();
    private final RectF btnReset = new RectF();
    private final RectF btnDaily = new RectF();
    private final RectF btnStats = new RectF();
    private final RectF btnPgL = new RectF();
    private final RectF btnPgR = new RectF();
    private final RectF btnSound = new RectF();
    private final RectF btnMusic = new RectF();
    private volatile boolean stopSearch;
    private volatile int searchId;
    private long searchEnd;
    private String shotNote = "";
    private final RectF[] cells = new RectF[PAGE];

    // records screen scrolling
    private float statsScroll, statsMax, statsLastY;

    public GameView(Context context) {
        super(context);
        prefs = context.getSharedPreferences("orbitsling", Context.MODE_PRIVATE);
        density = context.getResources().getDisplayMetrics().density;
        Random r = new Random(42);
        for (int i = 0; i < starX.length; i++) {
            starX[i] = r.nextFloat();
            starY[i] = r.nextFloat();
            starP[i] = r.nextFloat() * 6.28f;
        }
        for (int i = 0; i < PAGE; i++) cells[i] = new RectF();
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        synth.muted = !prefs.getBoolean("sound", true);
        synth.musicOn = prefs.getBoolean("music", true);
        int furthest = 1;
        for (int i = 1; i <= MAXL; i++) if (starsFor(i) > 0) furthest = i;
        page = furthest >= PAGE ? 1 : 0;
    }

    void resume() {
        synth.start();
        lastNanos = 0;
    }

    void pause() {
        braking = false;
        synth.humVol = 0f;
        synth.stop();
    }

    private float dp(float v) {
        return v * density;
    }

    // ------------------------------------------------------------- persistence

    private int starsFor(int n) {
        return prefs.getInt("s3_" + n, 0);
    }

    private int totalStars() {
        int t = 0;
        for (int i = 1; i <= MAXL; i++) t += starsFor(i);
        return t;
    }

    private boolean unlocked(int n) {
        if (starsFor(n) > 0) return true;
        int rank = 0;
        for (int i = 1; i < n; i++) {
            if (starsFor(i) == 0) rank++;
        }
        return rank < 3;
    }

    private String k() {
        return key > 0 ? String.valueOf(key) : "d" + (-key);
    }

    private void addInt(String name, int d) {
        prefs.edit().putInt(name, prefs.getInt(name, 0) + d).apply();
    }

    private void addFloat(String name, float d) {
        prefs.edit().putFloat(name, prefs.getFloat(name, 0f) + d).apply();
    }

    private void maxFloat(String name, float v) {
        if (v > prefs.getFloat(name, 0f)) prefs.edit().putFloat(name, v).apply();
    }

    static int today() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH);
    }

    private static Calendar cal(int ymd) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(ymd / 10000, (ymd / 100) % 100 - 1, ymd % 100, 12, 0, 0);
        return c;
    }

    private static int yesterday(int ymd) {
        Calendar c = cal(ymd);
        c.add(Calendar.DAY_OF_MONTH, -1);
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH);
    }

    private static int dailyDifficulty(int ymd) {
        return DAILY_DIFF[cal(ymd).get(Calendar.DAY_OF_WEEK)];
    }

    private static String dailyLabel(int ymd) {
        Calendar c = cal(ymd);
        String[] days = {"", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        String[] mons = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
        return days[c.get(Calendar.DAY_OF_WEEK)] + " " + c.get(Calendar.DAY_OF_MONTH) + " " + mons[c.get(Calendar.MONTH)];
    }

    private int dailyStreak() {
        int last = prefs.getInt("dlast", 0);
        int t = today();
        if (last == t || last == yesterday(t)) return prefs.getInt("dstreak", 0);
        return 0;
    }

    // ------------------------------------------------------------------ levels

    private Level cached(int n) {
        synchronized (cache) {
            return cache.get(n);
        }
    }

    private void generate(final int n) {
        if (n > MAXL || n == 0 || cached(n) != null) return;
        final float hNow = worldH;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                final Level l = n > 0 ? Level.make(n, hNow) : Level.makeDaily(-n, dailyDifficulty(-n), hNow);
                synchronized (cache) {
                    if (Math.abs(hNow - worldH) < 0.001f) cache.put(n, l);
                }
                post(new Runnable() {
                    @Override
                    public void run() {
                        if (mode == LOADING && loadingFor == n) startLevel(n);
                    }
                });
            }
        });
        t.setPriority(Thread.MIN_PRIORITY + 1);
        t.start();
    }

    private void startLevel(int n) {
        Level l = cached(n);
        if (l == null) {
            loadingFor = n;
            mode = LOADING;
            generate(n);
            return;
        }
        if (n > 0) generate(n + 1);
        key = n;
        level = n > 0 ? n : dailyDifficulty(-n);
        lv = l;
        searchId++;
        shotNote = "";
        originX = lv.sx;
        originY = lv.sy;
        clock = 0f;
        launchClock = 0f;
        mode = PLAY;
        state = AIM;
        shots = 0;
        flightTotal = 0f;
        trailN = 0;
        trailStart = 0;
        runN = 0;
        refuel();
        dragging = false;
        camZ = 1f;
        probe.reset(originX, originY, 0f, 0f, 0f);
        loadGhost();
    }

    private void loadGhost() {
        String g = prefs.getString("ghost2_" + k(), "");
        int cnt = 0;
        for (int i = 0; i < g.length(); i++) if (g.charAt(i) == ';') cnt++;
        ghostX = new float[cnt];
        ghostY = new float[cnt];
        int i = 0;
        for (String part : g.split(";")) {
            if (i >= cnt || part.length() == 0) continue;
            if (part.equals("|")) {
                ghostX[i] = Float.NaN;
                ghostY[i] = Float.NaN;
                i++;
                continue;
            }
            int comma = part.indexOf(',');
            if (comma < 0) continue;
            try {
                ghostX[i] = Float.parseFloat(part.substring(0, comma));
                ghostY[i] = Float.parseFloat(part.substring(comma + 1));
                i++;
            } catch (NumberFormatException e) {
                // skip
            }
        }
        if (i < cnt) {
            float[] nx = new float[i];
            float[] ny = new float[i];
            System.arraycopy(ghostX, 0, nx, 0, i);
            System.arraycopy(ghostY, 0, ny, 0, i);
            ghostX = nx;
            ghostY = ny;
        }
    }

    private void saveGhost() {
        StringBuilder sb = new StringBuilder(runN * 12);
        for (int i = 0; i < runN; i++) {
            if (Float.isNaN(runX[i])) sb.append("|;");
            else sb.append(String.format(Locale.US, "%.3f,%.3f;", runX[i], runY[i]));
        }
        prefs.edit().putString("ghost2_" + k(), sb.toString()).apply();
    }

    private void recordRun(float x, float y) {
        if (runN < runX.length) {
            runX[runN] = x;
            runY[runN] = y;
            runN++;
        }
    }

    boolean onBack() {
        searchId++;
        if (mode == PLAY || mode == LOADING || mode == STATS) {
            mode = MENU;
            synth.humVol = 0f;
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------- effects

    private void buzz(int kind) {
        try {
            performHapticFeedback(kind);
        } catch (Throwable t) {
            // ignore
        }
    }

    private void burst(float x, float y, int count, float speed, int color, float life) {
        for (int n = 0; n < count; n++) {
            int slot = -1;
            for (int i = 0; i < MAXPT; i++) if (ptLife[i] <= 0f) {
                slot = i;
                break;
            }
            if (slot < 0) return;
            double a = fx.nextDouble() * Math.PI * 2;
            float sp = speed * (0.3f + fx.nextFloat() * 0.9f);
            ptX[slot] = x;
            ptY[slot] = y;
            ptVX[slot] = (float) Math.cos(a) * sp;
            ptVY[slot] = (float) Math.sin(a) * sp;
            ptMax[slot] = life * (0.5f + fx.nextFloat() * 0.6f);
            ptLife[slot] = ptMax[slot];
            ptCol[slot] = color;
        }
    }

    private void jet(float x, float y, float dirX, float dirY, int count, int color) {
        for (int n = 0; n < count; n++) {
            int slot = -1;
            for (int i = 0; i < MAXPT; i++) if (ptLife[i] <= 0f) {
                slot = i;
                break;
            }
            if (slot < 0) return;
            float spread = (fx.nextFloat() - 0.5f) * 0.6f;
            float sp = 0.4f + fx.nextFloat() * 0.6f;
            ptX[slot] = x;
            ptY[slot] = y;
            ptVX[slot] = (-dirX + -dirY * spread) * sp;
            ptVY[slot] = (-dirY + dirX * spread) * sp;
            ptMax[slot] = 0.4f + fx.nextFloat() * 0.3f;
            ptLife[slot] = ptMax[slot];
            ptCol[slot] = color;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        float aspect = Math.max(1.5f, Math.min(2.4f, (float) h / Math.max(1, w)));
        float newH = Level.W * aspect;
        if (Math.abs(newH - worldH) > 0.001f) {
            synchronized (cache) {
                cache.clear();
            }
            worldH = newH;
            if (mode != MENU && mode != STATS) mode = MENU;
        }
        s = Math.min(w / Level.W, h / worldH);
        btnBack.set(dp(8), dp(8), dp(60), dp(60));
        btnRetry.set(w - dp(60), dp(8), w - dp(8), dp(60));
        btnSound.set(w - dp(60), dp(8), w - dp(8), dp(60));
        btnMusic.set(dp(8), dp(8), dp(60), dp(60));
        float bw = w * 0.62f;
        float bh = dp(54);
        float cx = w / 2f;
        float top = h * 0.52f;
        btnNext.set(cx - bw / 2, top, cx + bw / 2, top + bh);
        btnAgain.set(cx - bw / 2, top + bh + dp(12), cx + bw / 2, top + 2 * bh + dp(12));
        btnLevels.set(cx - bw / 2, top + 2 * bh + dp(24), cx + bw / 2, top + 3 * bh + dp(24));
        btnReset.set(cx - w * 0.28f, h - dp(84), cx + w * 0.28f, h - dp(30));
        btnOrbit.set(w * 0.04f, h - dp(84), w * 0.49f, h - dp(30));
        btnLong.set(w * 0.51f, h - dp(84), w * 0.96f, h - dp(30));

        float rowTop = h * 0.125f;
        btnDaily.set(w * 0.05f, rowTop, w * 0.62f, rowTop + dp(54));
        btnStats.set(w * 0.65f, rowTop, w * 0.95f, rowTop + dp(54));
        btnPgL.set(w * 0.04f, h - dp(64), w * 0.24f, h - dp(12));
        btnPgR.set(w * 0.76f, h - dp(64), w * 0.96f, h - dp(12));

        float margin = w * 0.07f;
        float gridTop = rowTop + dp(68);
        float gridBottom = h - dp(74);
        float cell = Math.min((w - 2 * margin) / COLS, (gridBottom - gridTop) / ROWS);
        float gridW = cell * COLS;
        float left = (w - gridW) / 2f;
        float gap = cell * 0.12f;
        for (int i = 0; i < PAGE; i++) {
            int c = i % COLS;
            int r = i / COLS;
            cells[i].set(left + c * cell + gap / 2, gridTop + r * cell + gap / 2,
                    left + (c + 1) * cell - gap / 2, gridTop + (r + 1) * cell - gap / 2);
        }
    }

    private float wx(float x) {
        return getWidth() / 2f + (x - Level.W / 2f) * s * camZ;
    }

    private float wy(float y) {
        return getHeight() / 2f + (y - worldH / 2f) * s * camZ;
    }

    // ------------------------------------------------------------------ logic

    private void addTrail() {
        int cap = trailX.length;
        int idx = (trailStart + trailN) % cap;
        if (trailN == cap) {
            trailStart = (trailStart + 1) % cap;
        } else {
            trailN++;
        }
        trailX[idx] = probe.x;
        trailY[idx] = probe.y;
        trailT[idx] = time;
        trailV[idx] = probe.speed();
    }

    private void pruneTrail() {
        int cap = trailX.length;
        while (trailN > 0 && time - trailT[trailStart] > TRAIL_LIFE) {
            trailStart = (trailStart + 1) % cap;
            trailN--;
        }
    }

    private void launch(float vx, float vy) {
        launchClock = clock;
        braking = false;
        probe.reset(originX, originY, vx, vy, clock);
        addTrail();
        recordRun(Float.NaN, Float.NaN);
        recordRun(originX, originY);
        state = FLY;
        acc = 0f;
        flightNow = 0f;
        shots++;
        addInt("att_" + k(), 1);
        addInt("g_shots", 1);
        float sp = probe.speed();
        burst(originX, originY, 10, 0.25f + sp * 0.1f, 0xFFFFE082, 0.5f);
        buzz(HapticFeedbackConstants.KEYBOARD_TAP);
        synth.play(Synth.TRI, 260f, 520f + sp * 200f, 0.16f, 0.35f);
        synth.play(Synth.NOISE, 3000f, 800f, 0.14f, 0.25f);
    }

    private void endFlight() {
        addFloat("g_time", flightNow);
        maxFloat("lf_" + k(), flightNow);
        maxFloat("g_long", flightNow);
    }

    private void win() {
        state = WON;
        endFlight();
        int st = shots <= lv.par + 1 ? 3 : (shots <= lv.par + 3 ? 2 : 1);
        lastStars = st;
        lastAvg = flightTotal / Math.max(1, shots);
        float prevBest = prefs.getFloat("avg3_" + k(), 0f);
        newBest = lastAvg > prevBest;
        lastBest = newBest ? lastAvg : prevBest;
        SharedPreferences.Editor e = prefs.edit();
        if (newBest) e.putFloat("avg3_" + k(), lastAvg);
        if (key > 0 && st > starsFor(key)) e.putInt("s3_" + key, st);
        prevBestShots = prefs.getInt("bs_" + k(), 0);
        if (prevBestShots == 0 || shots < prevBestShots) e.putInt("bs_" + k(), shots);
        e.putInt("win_" + k(), prefs.getInt("win_" + k(), 0) + 1);
        e.putInt("g_wins", prefs.getInt("g_wins", 0) + 1);
        if (key < 0) {
            int d = -key;
            if (st > prefs.getInt("dstars_" + d, 0)) e.putInt("dstars_" + d, st);
            int last = prefs.getInt("dlast", 0);
            if (last != d && d == today()) {
                int streak = last == yesterday(d) ? prefs.getInt("dstreak", 0) + 1 : 1;
                e.putInt("dstreak", streak);
                e.putInt("dlast", d);
                e.putInt("ddone", prefs.getInt("ddone", 0) + 1);
                if (streak > prefs.getInt("dbeststreak", 0)) e.putInt("dbeststreak", streak);
            }
        }
        e.apply();
        if (prevBestShots == 0 || shots <= prevBestShots) saveGhost();
        float tx = lv.hoopX(probe.t, 0.5f), ty = lv.hoopY(probe.t, 0.5f);
        burst(tx, ty, 70, 0.9f, 0xFF69F0AE, 1.2f);
        burst(tx, ty, 40, 0.5f, 0xFFFFD54F, 1.4f);
        shakeAmp = dp(4);
        buzz(HapticFeedbackConstants.LONG_PRESS);
        float[] notes = {523.25f, 659.25f, 783.99f, 1046.5f};
        for (int i = 0; i < notes.length; i++)
            synth.play(Synth.SINE, notes[i], notes[i], 0.35f, 0.3f, i * 0.09f);
        synth.play(Synth.TRI, 1046.5f, 1568f, 0.5f, 0.15f, 0.36f);
    }

    private void fail(int why) {
        endFlight();
        restartIfFirstShot();
        braking = false;
        state = FAIL;
        failTimer = why == Level.CRASHED ? 1.0f : 0.7f;
        buzz(HapticFeedbackConstants.LONG_PRESS);
        if (why == Level.STUCK) {
            failText = "Stopped on the lawn – go through the hoop";
            addInt("g_lost", 1);
            burst(probe.x, probe.y, 12, 0.15f, 0xFF81C784, 0.5f);
            synth.play(Synth.SINE, 300f, 120f, 0.3f, 0.3f);
        } else if (why == Level.CRASHED) {
            failText = "Destroyed!";
            addInt("g_crash", 1);
            burst(probe.x, probe.y, 50, 0.7f, 0xFFFF7043, 0.9f);
            burst(probe.x, probe.y, 25, 0.35f, 0xFFFFE082, 0.6f);
            shakeAmp = dp(12);
            synth.play(Synth.NOISE, 2500f, 150f, 0.7f, 0.6f);
            synth.play(Synth.SINE, 160f, 40f, 0.5f, 0.4f);
        } else {
            failText = "Lost in space";
            addInt("g_lost", 1);
            synth.play(Synth.TRI, 620f, 140f, 0.45f, 0.25f);
        }
    }

    private void land() {
        endFlight();
        clock = probe.t;
        originX = probe.x;
        originY = probe.y;
        flashX = originX;
        flashY = originY;
        flashT = 0.5f;
        state = AIM;
        int pl = probe.landed;
        int col = pl >= 0 && lv.pg[pl] < 0 ? 0xFFFF5252 : PLANET_COLORS[Math.max(0, pl) % PLANET_COLORS.length];
        burst(originX, originY, 22, 0.3f, col, 0.6f);
        shakeAmp = dp(3);
        buzz(HapticFeedbackConstants.KEYBOARD_TAP);
        synth.play(Synth.SINE, 200f, 60f, 0.22f, 0.45f);
        synth.play(Synth.NOISE, 900f, 200f, 0.15f, 0.3f);
    }

    private void refuel() {
        brakeFuel = lv.boosts * BRAKE_SECONDS;
        braking = false;
    }

    private void startBrake() {
        if (brakeFuel <= 0f || state != FLY) return;
        braking = true;
        brakeTicks = 0;
        addInt("g_boosts", 1);
        buzz(HapticFeedbackConstants.VIRTUAL_KEY);
        synth.play(Synth.NOISE, 2400f, 500f, 0.25f, 0.25f);
        synth.play(Synth.TRI, 420f, 150f, 0.25f, 0.2f);
    }

    /** Bleeds off speed for one physics step, so gravity bends the path harder. */
    private void applyBrake() {
        if (!braking || brakeFuel <= 0f) return;
        probe.vx *= BRAKE_PER_STEP;
        probe.vy *= BRAKE_PER_STEP;
        brakeFuel = Math.max(0f, brakeFuel - Level.DT);
        float sp = probe.speed();
        if (brakeTicks++ % 4 == 0 && sp > 0.01f) {
            // retro thrusters fire forwards
            jet(probe.x, probe.y, -probe.vx / sp, -probe.vy / sp, 2, 0xFF80D8FF);
        }
    }

    /** A failed or reset first shot restarts the hole, brake fuel included. */
    private void restartIfFirstShot() {
        if (shots == 1) {
            shots = 0;
            flightTotal = 0f;
            refuel();
        }
    }

    private void startSearch(int kind) {
        if (state != AIM || lv == null) return;
        state = SEARCH;
        searchKind = kind;
        stopSearch = false;
        final int id = ++searchId;
        final int kindF = kind;
        final Level l = lv;
        final float x = originX;
        final float y = originY;
        final float c0 = clock;
        searchEnd = System.currentTimeMillis() + (kind == 0 ? 10000L : 5000L);
        final long deadline = searchEnd;
        synth.play(Synth.SINE, 880f, 880f, 0.05f, 0.2f);
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                Level.Stop stopper = new Level.Stop() {
                    @Override
                    public boolean stop() {
                        return stopSearch || id != searchId;
                    }
                };
                final float[] res = kindF == 0 ? l.findOrbit(x, y, c0, deadline, stopper) : l.findLongShot(x, y, c0, deadline, stopper);
                post(new Runnable() {
                    @Override
                    public void run() {
                        if (id != searchId || state != SEARCH || mode != PLAY) return;
                        if (res == null) {
                            state = AIM;
                            shotNote = kindF == 0 ? "No long shot found from here" : "No shot from here reaches the target";
                            return;
                        }
                        if (kindF == 1) shotNote = "Long shot: " + oneDec(res[2] * Level.DT) + "s to target";
                        else if (res[2] >= Level.ORBIT_CAP) {
                            shotNote = "Orbit found!";
                            addInt("g_orbits", 1);
                        } else shotNote = "Longest shot found: " + (int) (res[2] * Level.DT) + "s";
                        state = AIM;
                        launch(res[0], res[1]);
                    }
                });
            }
        });
        t.start();
    }

    private void resetShot() {
        if (state != FLY) return;
        endFlight();
        restartIfFirstShot();
        braking = false;
        state = AIM;
        clock = launchClock;
        probe.reset(originX, originY, 0f, 0f, clock);
    }

    private void update(float dt) {
        time += dt;
        pruneTrail();
        if (flashT > 0f) flashT -= dt;
        shakeAmp *= (float) Math.pow(0.02, dt);
        if (shakeAmp < 0.3f) shakeAmp = 0f;
        for (int i = 0; i < MAXPT; i++) {
            if (ptLife[i] <= 0f) continue;
            ptLife[i] -= dt;
            ptX[i] += ptVX[i] * dt;
            ptY[i] += ptVY[i] * dt;
            ptVX[i] *= 1f - 1.5f * dt;
            ptVY[i] *= 1f - 1.5f * dt;
        }
        // camera: zoom out to keep a far-flung probe on screen
        float targetZ = 1f;
        if (mode == PLAY && (state == FLY || state == FAIL) && getWidth() > 0) {
            float ex = Math.abs(probe.x - Level.W / 2f) + 0.08f;
            float ey = Math.abs(probe.y - worldH / 2f) + 0.08f;
            float zx = (getWidth() / 2f) / (ex * s);
            float zy = (getHeight() / 2f - dp(60)) / (ey * s);
            targetZ = Math.max(0.45f, Math.min(1f, Math.min(zx, zy)));
        }
        float rate = targetZ < camZ ? 6f : 1.5f;
        camZ += (targetZ - camZ) * Math.min(1f, rate * dt);

        if (mode != PLAY) {
            synth.humVol = 0f;
            return;
        }
        if (state == FLY) {
            acc += Math.min(dt, 0.05f);
            while (acc >= Level.DT && state == FLY) {
                acc -= Level.DT;
                applyBrake();
                int st = probe.step(lv);
                flightTotal += Level.DT;
                flightNow += Level.DT;
                if (probe.warped) {
                    trailN = 0;
                    trailStart = 0;
                    burst(probe.x, probe.y, 30, 0.45f, 0xFFCE93D8, 0.7f);
                    recordRun(Float.NaN, Float.NaN);
                    addInt("g_warps", 1);
                    buzz(HapticFeedbackConstants.KEYBOARD_TAP);
                    synth.play(Synth.TRI, 180f, 1400f, 0.35f, 0.3f);
                }
                if (probe.bounced) {
                    burst(probe.bounceX, probe.bounceY, 10, 0.25f, 0xFFA5D6A7, 0.45f);
                    buzz(HapticFeedbackConstants.KEYBOARD_TAP);
                    synth.play(Synth.TRI, 520f, 300f, 0.08f, 0.35f);
                    synth.play(Synth.NOISE, 2000f, 600f, 0.05f, 0.2f);
                }
                if (probe.steps % 2 == 0) addTrail();
                if (probe.steps % 5 == 0) recordRun(probe.x, probe.y);
                if (st == Level.TARGET) {
                    recordRun(probe.x, probe.y);
                    win();
                } else if (st == Level.LANDED) {
                    recordRun(probe.x, probe.y);
                    land();
                } else if (st == Level.LOST || st == Level.CRASHED || st == Level.STUCK) {
                    fail(st);
                }
            }
            float sp = probe.speed();
            synth.humFreq = 70f + sp * 110f;
            synth.humVol = 0.07f;
        } else {
            synth.humVol = 0f;
            if (state == FAIL) {
                failTimer -= dt;
                if (failTimer <= 0f) {
                    state = AIM;
                    clock = launchClock;
                    probe.reset(originX, originY, 0f, 0f, clock);
                }
            }
        }
    }

    // ------------------------------------------------------------------ input

    private int hitBtn(float x, float y) {
        if (state == WON) {
            if (btnNext.contains(x, y)) return 3;
            if (btnAgain.contains(x, y)) return 4;
            if (btnLevels.contains(x, y)) return 5;
            return 0;
        }
        if (state == FLY && btnReset.contains(x, y)) return 6;
        if (state == AIM && btnOrbit.contains(x, y)) return 7;
        if (state == AIM && btnLong.contains(x, y)) return 9;
        if (state == SEARCH && btnReset.contains(x, y)) return 8;
        if (btnBack.contains(x, y)) return 1;
        if (btnRetry.contains(x, y)) return 2;
        return 0;
    }

    private int hitCell(float x, float y) {
        for (int i = 0; i < PAGE; i++) {
            if (cells[i].contains(x, y)) return i;
        }
        return -1;
    }

    private int hitMenu(float x, float y) {
        if (btnDaily.contains(x, y)) return 101;
        if (btnStats.contains(x, y)) return 102;
        if (btnPgL.contains(x, y)) return 103;
        if (btnPgR.contains(x, y)) return 104;
        if (btnSound.contains(x, y)) return 105;
        if (btnMusic.contains(x, y)) return 106;
        int c = hitCell(x, y);
        return c >= 0 ? c : -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX();
        float y = e.getY();
        int a = e.getActionMasked();
        if (mode == MENU) {
            if (a == MotionEvent.ACTION_DOWN) {
                downCell = hitMenu(x, y);
            } else if (a == MotionEvent.ACTION_UP) {
                int c = hitMenu(x, y);
                if (c >= 0 && c == downCell) menuTap(c);
                downCell = -1;
            }
            return true;
        }
        if (mode == STATS) {
            if (a == MotionEvent.ACTION_DOWN) {
                statsLastY = y;
                downBtn = btnBack.contains(x, y) ? 1 : 0;
            } else if (a == MotionEvent.ACTION_MOVE) {
                statsScroll = Math.max(0f, Math.min(statsMax, statsScroll + (statsLastY - y)));
                statsLastY = y;
            } else if (a == MotionEvent.ACTION_UP) {
                if (downBtn == 1 && btnBack.contains(x, y)) mode = MENU;
                downBtn = 0;
            }
            return true;
        }
        if (mode == LOADING) {
            if (a == MotionEvent.ACTION_UP && btnBack.contains(x, y)) mode = MENU;
            return true;
        }
        if (a == MotionEvent.ACTION_DOWN) {
            downBtn = hitBtn(x, y);
            dragging = false;
            if (downBtn == 0 && state == AIM) {
                dragging = true;
                tx0 = x;
                ty0 = y;
                tx1 = x;
                ty1 = y;
            } else if (downBtn == 0 && state == FLY) {
                startBrake();
            }
        } else if (a == MotionEvent.ACTION_MOVE) {
            if (dragging) {
                tx1 = x;
                ty1 = y;
            }
        } else if (a == MotionEvent.ACTION_UP) {
            braking = false;
            if (downBtn != 0 && hitBtn(x, y) == downBtn) {
                handleButton(downBtn);
            } else if (dragging && state == AIM) {
                tx1 = x;
                ty1 = y;
                float[] v = pullVelocity();
                if (v != null) {
                    shotNote = "";
                    launch(v[0], v[1]);
                }
            }
            dragging = false;
            downBtn = 0;
        } else if (a == MotionEvent.ACTION_CANCEL) {
            braking = false;
            dragging = false;
            downBtn = 0;
        }
        return true;
    }

    private void menuTap(int c) {
        if (c == 101) {
            synth.play(Synth.SINE, 900f, 900f, 0.04f, 0.2f);
            startLevel(-today());
        } else if (c == 102) {
            statsScroll = 0f;
            mode = STATS;
        } else if (c == 103) {
            page = 0;
        } else if (c == 104) {
            page = 1;
        } else if (c == 105) {
            synth.muted = !synth.muted;
            prefs.edit().putBoolean("sound", !synth.muted).apply();
        } else if (c == 106) {
            synth.musicOn = !synth.musicOn;
            prefs.edit().putBoolean("music", synth.musicOn).apply();
        } else if (c >= 0 && c < PAGE) {
            int n = page * PAGE + c + 1;
            if (unlocked(n)) {
                synth.play(Synth.SINE, 900f, 900f, 0.04f, 0.2f);
                startLevel(n);
            }
        }
    }

    private void handleButton(int id) {
        if (id == 6) {
            resetShot();
        } else if (id == 7) {
            startSearch(0);
        } else if (id == 9) {
            startSearch(1);
        } else if (id == 8) {
            stopSearch = true;
        } else if (id == 1 || id == 5) {
            searchId++;
            mode = MENU;
        } else if (id == 2 || id == 4) {
            startLevel(key);
        } else if (id == 3) {
            if (key > 0 && key < MAXL && unlocked(key + 1)) {
                if (key + 1 > PAGE) page = 1;
                startLevel(key + 1);
            } else mode = MENU;
        }
    }

    /** Converts the current drag into a launch velocity, or null if the pull is too small. */
    private float[] pullVelocity() {
        float px = (tx0 - tx1) / s;
        float py = (ty0 - ty1) / s;
        float len = (float) Math.sqrt(px * px + py * py);
        if (len < 0.04f) return null;
        if (len > Level.MAXPULL) {
            px *= Level.MAXPULL / len;
            py *= Level.MAXPULL / len;
        }
        return new float[]{px * Level.SPEED, py * Level.SPEED};
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0.016f : (now - lastNanos) / 1e9f;
        lastNanos = now;
        if (dt > 0.1f) dt = 0.1f;
        update(dt);

        c.drawColor(BG);
        drawStars(c);
        if (mode == MENU) drawMenu(c);
        else if (mode == LOADING) drawLoading(c);
        else if (mode == STATS) drawStats(c);
        else drawPlay(c);
        postInvalidateOnAnimation();
    }

    private void text(Canvas c, String t, float x, float y, float size, int color, Paint.Align al) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(size);
        paint.setColor(color);
        paint.setTextAlign(al);
        c.drawText(t, x, y, paint);
    }

    private void drawStars(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        paint.setStyle(Paint.Style.FILL);
        float par = mode == PLAY ? (camZ - 1f) : 0f;
        for (int i = 0; i < starX.length; i++) {
            float tw = 0.5f + 0.5f * (float) Math.sin(time * 1.5f + starP[i]);
            paint.setColor(((int) (60 + 120 * tw) << 24) | 0xFFFFFF);
            float depth = 0.2f + (i % 3) * 0.15f;
            float sx = w / 2f + (starX[i] * w - w / 2f) * (1f + par * depth);
            float sy = h / 2f + (starY[i] * h - h / 2f) * (1f + par * depth);
            c.drawCircle(sx, sy, dp(0.8f + (i % 3) * 0.5f), paint);
        }
    }

    private void drawLoading(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        String dots = "...".substring(0, 1 + (int) (time * 3f) % 3);
        text(c, "Plotting orbits" + dots, w / 2f, h / 2f, dp(20), 0xFFFFFFFF, Paint.Align.CENTER);
        String what = loadingFor > 0 ? "Level " + loadingFor : "Daily challenge · " + dailyLabel(-loadingFor);
        text(c, what, w / 2f, h / 2f + dp(30), dp(14), 0xFFA0A8D0, Paint.Align.CENTER);
        // orbiting dot
        float a = time * 3f;
        paint.setColor(0xFF4FC3F7);
        c.drawCircle(w / 2f, h / 2f - dp(70), dp(10), paint);
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(w / 2f + (float) Math.cos(a) * dp(30), h / 2f - dp(70) + (float) Math.sin(a) * dp(30), dp(4), paint);
        paint.setColor(0x33FFFFFF);
        c.drawRoundRect(btnBack, dp(12), dp(12), paint);
        text(c, "‹", btnBack.centerX(), btnBack.centerY() + dp(10), dp(32), 0xFFFFFFFF, Paint.Align.CENTER);
    }

    private void drawMenu(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        text(c, "ORBIT SLING", w / 2f, h * 0.065f, dp(32), 0xFFFFFFFF, Paint.Align.CENTER);
        text(c, "★ " + totalStars() + " / " + (MAXL * 3) + "   ·   3 open levels at a time",
                w / 2f, h * 0.065f + dp(24), dp(12.5f), 0xFFA0A8D0, Paint.Align.CENTER);

        // sound toggle
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x22FFFFFF);
        c.drawRoundRect(btnSound, dp(12), dp(12), paint);
        text(c, synth.muted ? "✕" : "♪", btnSound.centerX(), btnSound.centerY() + dp(8), dp(22),
                synth.muted ? 0xFF8088B0 : 0xFFFFFFFF, Paint.Align.CENTER);

        // music toggle
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x22FFFFFF);
        c.drawRoundRect(btnMusic, dp(12), dp(12), paint);
        text(c, "♫", btnMusic.centerX(), btnMusic.centerY() + dp(8), dp(22),
                synth.musicOn ? 0xFFFFFFFF : 0xFF50587A, Paint.Align.CENTER);
        if (!synth.musicOn) {
            paint.setStrokeWidth(dp(2));
            paint.setColor(0xFF8088B0);
            c.drawLine(btnMusic.left + dp(14), btnMusic.bottom - dp(14), btnMusic.right - dp(14), btnMusic.top + dp(14), paint);
        }

        // daily + records
        int t = today();
        boolean done = prefs.getInt("dlast", 0) == t;
        int streak = dailyStreak();
        paint.setColor(done ? 0xFF1B5E20 : 0xFF3949AB);
        c.drawRoundRect(btnDaily, dp(14), dp(14), paint);
        text(c, "Daily challenge " + (done ? "✓" : "›"), btnDaily.left + dp(14), btnDaily.top + dp(23), dp(15), 0xFFFFFFFF, Paint.Align.LEFT);
        String sub = dailyLabel(t) + "  ·  " + (streak > 0 ? "streak " + streak + (streak == 1 ? " day" : " days") : "start a streak");
        text(c, sub, btnDaily.left + dp(14), btnDaily.top + dp(42), dp(11.5f), 0xFFD0D6FF, Paint.Align.LEFT);
        paint.setColor(0xFF283060);
        c.drawRoundRect(btnStats, dp(14), dp(14), paint);
        text(c, "Records", btnStats.centerX(), btnStats.centerY() + dp(6), dp(15), 0xFFFFFFFF, Paint.Align.CENTER);

        for (int i = 0; i < PAGE; i++) {
            int n = page * PAGE + i + 1;
            boolean open = unlocked(n);
            int st = starsFor(n);
            RectF r = cells[i];
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(open ? (st > 0 ? 0xFF1F3A5F : 0xFF22294A) : 0xFF14172B);
            c.drawRoundRect(r, dp(10), dp(10), paint);
            if (open) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.5f));
                paint.setColor(st > 0 ? 0xFF4FC3F7 : 0xFF5A66A8);
                c.drawRoundRect(r, dp(10), dp(10), paint);
            }
            float cx = r.centerX();
            if (open) {
                text(c, String.valueOf(n), cx, r.centerY() + dp(2), r.width() * 0.32f, 0xFFFFFFFF, Paint.Align.CENTER);
                String sv = st >= 3 ? "★★★" : (st == 2 ? "★★" : (st == 1 ? "★" : ""));
                text(c, sv, cx, r.bottom - r.height() * 0.14f, r.width() * 0.2f, 0xFFFFD54F, Paint.Align.CENTER);
                String tag = featureTag(n);
                if (tag.length() > 0 && st == 0)
                    text(c, tag, cx, r.bottom - r.height() * 0.12f, r.width() * 0.14f, 0xFFCE93D8, Paint.Align.CENTER);
            } else {
                text(c, "·", cx, r.centerY() + dp(6), r.width() * 0.4f, 0xFF3A4066, Paint.Align.CENTER);
            }
        }

        // page switcher
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(page > 0 ? 0x33FFFFFF : 0x11FFFFFF);
        c.drawRoundRect(btnPgL, dp(12), dp(12), paint);
        paint.setColor(page < 1 ? 0x33FFFFFF : 0x11FFFFFF);
        c.drawRoundRect(btnPgR, dp(12), dp(12), paint);
        text(c, "‹", btnPgL.centerX(), btnPgL.centerY() + dp(10), dp(30), page > 0 ? 0xFFFFFFFF : 0xFF50587A, Paint.Align.CENTER);
        text(c, "›", btnPgR.centerX(), btnPgR.centerY() + dp(10), dp(30), page < 1 ? 0xFFFFFFFF : 0xFF50587A, Paint.Align.CENTER);
        text(c, SECTOR_NAMES[page], w / 2f, btnPgL.centerY() - dp(2), dp(15), 0xFFFFFFFF, Paint.Align.CENTER);
        text(c, "Levels " + (page * PAGE + 1) + "–" + (page * PAGE + PAGE), w / 2f, btnPgL.centerY() + dp(16), dp(11.5f), 0xFFA0A8D0, Paint.Align.CENTER);
    }

    private String featureTag(int n) {
        switch (n) {
            case 9: return "wormhole";
            case 13: return "moon";
            case 18: return "spin";
            case 20: return "brake";
            case 23: return "shield";
            default: return "";
        }
    }

    private void drawStats(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        float top = dp(76);
        c.save();
        c.clipRect(0, top, w, h);
        float y = top + dp(10) - statsScroll;
        float lx = dp(20), rx = w - dp(20);

        y = section(c, "Overall", y);
        y = statLine(c, "Stars", totalStars() + " / " + (MAXL * 3), y, lx, rx);
        int cleared = 0;
        for (int i = 1; i <= MAXL; i++) if (starsFor(i) > 0) cleared++;
        y = statLine(c, "Levels cleared", cleared + " / " + MAXL, y, lx, rx);
        y = statLine(c, "Shots fired", String.valueOf(prefs.getInt("g_shots", 0)), y, lx, rx);
        y = statLine(c, "Levels completed (incl. replays)", String.valueOf(prefs.getInt("g_wins", 0)), y, lx, rx);
        y = statLine(c, "Time in flight", duration(prefs.getFloat("g_time", 0f)), y, lx, rx);
        y = statLine(c, "Longest single flight", oneDec(prefs.getFloat("g_long", 0f)) + "s", y, lx, rx);
        y = statLine(c, "Orbits found", String.valueOf(prefs.getInt("g_orbits", 0)), y, lx, rx);
        y = statLine(c, "Wormhole jumps", String.valueOf(prefs.getInt("g_warps", 0)), y, lx, rx);
        y = statLine(c, "Brakes used", String.valueOf(prefs.getInt("g_boosts", 0)), y, lx, rx);
        y = statLine(c, "Lost in space / destroyed", prefs.getInt("g_lost", 0) + " / " + prefs.getInt("g_crash", 0), y, lx, rx);

        y = section(c, "Daily challenge", y + dp(8));
        y = statLine(c, "Current streak", dailyStreak() + " days", y, lx, rx);
        y = statLine(c, "Best streak", prefs.getInt("dbeststreak", 0) + " days", y, lx, rx);
        y = statLine(c, "Dailies completed", String.valueOf(prefs.getInt("ddone", 0)), y, lx, rx);
        int t = today();
        int bsToday = prefs.getInt("bs_d" + t, 0);
        y = statLine(c, "Today (" + dailyLabel(t) + ")", bsToday > 0 ? "best " + bsToday + " shots · " + stars(prefs.getInt("dstars_" + t, 0)) : "not done yet", y, lx, rx);

        y = section(c, "Levels", y + dp(8));
        for (int n = 1; n <= MAXL; n++) {
            int att = prefs.getInt("att_" + n, 0);
            if (att == 0 && starsFor(n) == 0) continue;
            int bs = prefs.getInt("bs_" + n, 0);
            text(c, "Level " + n, lx, y + dp(16), dp(15), 0xFFFFFFFF, Paint.Align.LEFT);
            text(c, stars(starsFor(n)), lx + dp(92), y + dp(16), dp(14), 0xFFFFD54F, Paint.Align.LEFT);
            text(c, bs > 0 ? "best " + bs + (bs == 1 ? " shot" : " shots") : "not cleared", rx, y + dp(16), dp(13), bs > 0 ? 0xFF80DEEA : 0xFF8088B0, Paint.Align.RIGHT);
            String det = att + " fired · " + prefs.getInt("win_" + n, 0) + " clears · longest " + oneDec(prefs.getFloat("lf_" + n, 0f))
                    + "s · best avg " + oneDec(prefs.getFloat("avg3_" + n, 0f)) + "s";
            text(c, det, lx, y + dp(34), dp(11.5f), 0xFFA0A8D0, Paint.Align.LEFT);
            paint.setColor(0x18FFFFFF);
            c.drawRect(lx, y + dp(44), rx, y + dp(45), paint);
            y += dp(50);
        }
        float contentH = y + statsScroll - top;
        statsMax = Math.max(0f, contentH - (h - top) + dp(24));
        c.restore();

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x33FFFFFF);
        c.drawRoundRect(btnBack, dp(12), dp(12), paint);
        text(c, "‹", btnBack.centerX(), btnBack.centerY() + dp(10), dp(32), 0xFFFFFFFF, Paint.Align.CENTER);
        text(c, "RECORDS", w / 2f, dp(44), dp(22), 0xFFFFFFFF, Paint.Align.CENTER);
    }

    private float section(Canvas c, String title, float y) {
        text(c, title.toUpperCase(Locale.US), dp(20), y + dp(22), dp(13), 0xFF4FC3F7, Paint.Align.LEFT);
        return y + dp(34);
    }

    private float statLine(Canvas c, String label, String value, float y, float lx, float rx) {
        text(c, label, lx, y + dp(16), dp(13.5f), 0xFFD0D6FF, Paint.Align.LEFT);
        text(c, value, rx, y + dp(16), dp(13.5f), 0xFFFFFFFF, Paint.Align.RIGHT);
        return y + dp(28);
    }

    private static String stars(int n) {
        return (n >= 1 ? "★" : "☆") + (n >= 2 ? "★" : "☆") + (n >= 3 ? "★" : "☆");
    }

    private String duration(float sec) {
        int t = Math.round(sec);
        if (t < 60) return t + "s";
        if (t < 3600) return (t / 60) + "m " + (t % 60) + "s";
        return (t / 3600) + "h " + ((t / 60) % 60) + "m";
    }

    private void dottedCircle(Canvas c, float cx, float cy, float r, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        int dots = Math.max(12, (int) (r / dp(5)));
        for (int i = 0; i < dots; i++) {
            double a = i * 2 * Math.PI / dots;
            c.drawCircle(cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, dp(1), paint);
        }
    }

    private void drawPlay(Canvas c) {
        if (lv == null) return;
        float sc = s * camZ;
        float viewT = (state == FLY || state == FAIL || state == WON) ? probe.t : clock;
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 3f);

        c.save();
        if (shakeAmp > 0f) c.translate((fx.nextFloat() - 0.5f) * 2f * shakeAmp, (fx.nextFloat() - 0.5f) * 2f * shakeAmp);

        // play-area edge when zoomed out
        if (camZ < 0.98f) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            paint.setColor(0x334FC3F7);
            c.drawRect(wx(0f), wy(0f), wx(Level.W), wy(worldH), paint);
        }

        // ghost of best run
        if ((state == AIM || state == SEARCH) && ghostX.length > 1) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1.5f));
            paint.setColor(0x3380DEEA);
            for (int i = 1; i < ghostX.length; i++) {
                if (Float.isNaN(ghostX[i]) || Float.isNaN(ghostX[i - 1])) continue;
                if (i % 2 == 0) continue; // dashed
                c.drawLine(wx(ghostX[i - 1]), wy(ghostY[i - 1]), wx(ghostX[i]), wy(ghostY[i]), paint);
            }
        }

        // lawn planet with the back of the croquet hoop
        drawLawn(c, viewT, sc, pulse);
        drawHoop(c, viewT, sc, false, pulse);

        // wormholes
        if (lv.worm) {
            drawWorm(c, wx(lv.wax), wy(lv.way), lv.wr * sc, 0xFFCE93D8, 1f);
            drawWorm(c, wx(lv.wbx), wy(lv.wby), lv.wr * sc, 0xFFCE93D8, -1f);
        }

        // planets
        for (int i = 0; i < lv.n; i++) {
            float cx = wx(lv.px[i]);
            float cy = wy(lv.py[i]);
            float rr = lv.pr[i] * sc;
            boolean rep = lv.pg[i] < 0;
            int col = rep ? 0xFFFF5252 : PLANET_COLORS[i % PLANET_COLORS.length];
            int rgb = col & 0xFFFFFF;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x14000000 | rgb);
            c.drawCircle(cx, cy, rr * 3.4f, paint);
            paint.setColor(0x1C000000 | rgb);
            c.drawCircle(cx, cy, rr * 2.4f, paint);
            paint.setColor(0x28000000 | rgb);
            c.drawCircle(cx, cy, rr * 1.6f, paint);
            paint.setColor(col);
            c.drawCircle(cx, cy, rr, paint);
            paint.setColor(0x55FFFFFF);
            c.drawCircle(cx - rr * 0.3f, cy - rr * 0.3f, rr * 0.4f, paint);
            paint.setColor(0x44000000);
            c.drawCircle(cx + rr * 0.35f, cy + rr * 0.35f, rr * 0.55f, paint);
            if (rep) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.5f));
                paint.setColor(0x88FF5252);
                c.drawCircle(cx, cy, rr * (1.6f + 0.8f * pulse), paint);
            }
        }

        // moons
        for (int i = 0; i < lv.mN; i++) {
            int p = lv.mParent[i];
            dottedCircle(c, wx(lv.px[p]), wy(lv.py[p]), lv.mDist[i] * sc, 0x33FFFFFF);
            float mx = wx(lv.moonX(i, viewT));
            float my = wy(lv.moonY(i, viewT));
            float mr = lv.mR[i] * sc;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x22FF7043);
            c.drawCircle(mx, my, mr * 2.2f, paint);
            paint.setColor(0xFFB0BEC5);
            c.drawCircle(mx, my, mr, paint);
            paint.setColor(0xFF78909C);
            c.drawCircle(mx + mr * 0.3f, my - mr * 0.2f, mr * 0.28f, paint);
            c.drawCircle(mx - mr * 0.35f, my + mr * 0.3f, mr * 0.2f, paint);
        }

        // shields / asteroid arcs
        for (int i = 0; i < lv.bN; i++) {
            float bcx = wx(lv.beltCX(i)), bcy = wy(lv.beltCY(i));
            float br = lv.bR[i] * sc;
            float gapDeg = (float) Math.toDegrees(lv.bGap[i]);
            float start = (float) Math.toDegrees(lv.beltGapAngle(i, viewT)) + gapDeg / 2f;
            float sweep = 360f - gapDeg;
            rect.set(bcx - br, bcy - br, bcx + br, bcy + br);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(Level.BELT_HALF * 2f * sc * 1.8f);
            paint.setColor(0x33FFAB40);
            c.drawArc(rect, start, sweep, false, paint);
            paint.setStrokeWidth(Level.BELT_HALF * 2f * sc);
            paint.setColor(lv.bC[i] < 0 ? 0xFFFFAB40 : 0xFFA1887F);
            c.drawArc(rect, start, sweep, false, paint);
            paint.setStrokeCap(Paint.Cap.BUTT);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x66000000);
            for (float d = 8f; d < sweep - 4f; d += 16f) {
                double a = Math.toRadians(start + d);
                c.drawCircle(bcx + (float) Math.cos(a) * br, bcy + (float) Math.sin(a) * br, Level.BELT_HALF * sc * 0.45f, paint);
            }
        }

        // trail, coloured by speed
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(dp(2.6f));
        for (int i = 1; i < trailN; i++) {
            int idx = (trailStart + i) % trailX.length;
            int pidx = (trailStart + i - 1) % trailX.length;
            float f = 1f - (time - trailT[idx]) / TRAIL_LIFE;
            if (f <= 0f) continue;
            float ddx = trailX[idx] - trailX[pidx], ddy = trailY[idx] - trailY[pidx];
            if (ddx * ddx + ddy * ddy > 0.01f) continue;
            float v = Math.max(0f, Math.min(1f, (trailV[idx] - 0.3f) / 2.2f));
            hsv[0] = 210f - 200f * v;
            hsv[1] = 0.55f + 0.35f * v;
            hsv[2] = 1f;
            int col = Color.HSVToColor(hsv);
            paint.setColor(((int) (220 * f) << 24) | (col & 0xFFFFFF));
            c.drawLine(wx(trailX[pidx]), wy(trailY[pidx]), wx(trailX[idx]), wy(trailY[idx]), paint);
        }
        paint.setStrokeCap(Paint.Cap.BUTT);

        // aim preview
        float sxp = wx(originX);
        float syp = wy(originY);
        if (state == AIM && dragging) {
            float[] v = pullVelocity();
            if (v != null) {
                int steps = Math.max(40, 140 - Math.min(level, 25) * 4);
                preview.reset(originX, originY, v[0], v[1], clock);
                int st = 0;
                for (int i = 0; i < steps; i++) {
                    st = preview.step(lv);
                    if (i % 3 == 0) {
                        float f = 1f - (float) i / steps;
                        paint.setStyle(Paint.Style.FILL);
                        paint.setColor(((int) (40 + 190 * f) << 24) | 0xFFE082);
                        c.drawCircle(wx(preview.x), wy(preview.y), dp(2.2f), paint);
                    }
                    if (st != 0) break;
                }
                if (st == Level.CRASHED) {
                    float ex = wx(preview.x), ey = wy(preview.y);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(dp(2.5f));
                    paint.setColor(0xFFFF5252);
                    c.drawLine(ex - dp(6), ey - dp(6), ex + dp(6), ey + dp(6), paint);
                    c.drawLine(ex - dp(6), ey + dp(6), ex + dp(6), ey - dp(6), paint);
                }
                float pullFrac = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1]) / (Level.MAXPULL * Level.SPEED);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(3));
                hsv[0] = 120f - 120f * pullFrac;
                hsv[1] = 0.6f;
                hsv[2] = 1f;
                paint.setColor((0xCC << 24) | (Color.HSVToColor(hsv) & 0xFFFFFF));
                c.drawLine(sxp, syp, sxp - v[0] / Level.SPEED * sc * 0.5f, syp - v[1] / Level.SPEED * sc * 0.5f, paint);
            }
        }

        // particles
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < MAXPT; i++) {
            if (ptLife[i] <= 0f) continue;
            float f = ptLife[i] / ptMax[i];
            paint.setColor(((int) (255 * f) << 24) | (ptCol[i] & 0xFFFFFF));
            c.drawCircle(wx(ptX[i]), wy(ptY[i]), dp(1.2f + 1.6f * f), paint);
        }

        // probe
        paint.setStyle(Paint.Style.FILL);
        if (state == AIM || state == SEARCH) {
            paint.setColor(0x33FFFFFF);
            c.drawCircle(sxp, syp, dp(12) + pulse * dp(4), paint);
            paint.setColor(0xFFFFFFFF);
            c.drawCircle(sxp, syp, dp(5), paint);
        } else if (state == FLY) {
            float px = wx(probe.x), py = wy(probe.y);
            boolean slowing = braking && brakeFuel > 0f;
            paint.setColor(slowing ? 0x8880D8FF : 0x44FFE082);
            c.drawCircle(px, py, slowing ? dp(16) : dp(10), paint);
            paint.setColor(0xFFFFFFFF);
            c.drawCircle(px, py, dp(5), paint);
        }
        if (flashT > 0f) {
            float f = 1f - flashT / 0.5f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2.5f));
            paint.setColor(((int) (220 * (1f - f)) << 24) | 0xFFFFFF);
            c.drawCircle(wx(flashX), wy(flashY), dp(6) + f * dp(30), paint);
        }
        // front of the hoop goes over the probe so it looks like it passes through
        drawHoop(c, viewT, sc, true, pulse);
        c.restore();

        // off-screen pointer
        if (state == FLY) {
            float px = wx(probe.x), py = wy(probe.y);
            float m = dp(16);
            if (px < 0 || py < 0 || px > getWidth() || py > getHeight()) {
                float cx = Math.max(m, Math.min(getWidth() - m, px));
                float cy = Math.max(m + dp(60), Math.min(getHeight() - m, py));
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFFFE082);
                c.drawCircle(cx, cy, dp(6), paint);
            }
        }

        if (state == FAIL) {
            text(c, failText, getWidth() / 2f, getHeight() - dp(40), dp(16), 0xFFFF8A80, Paint.Align.CENTER);
        }
        paint.setStyle(Paint.Style.FILL);
        if (state == FLY || state == SEARCH) {
            paint.setColor(state == FLY ? 0x55FFFFFF : 0x663949AB);
            c.drawRoundRect(btnReset, dp(14), dp(14), paint);
            text(c, state == FLY ? "Reset shot" : "Fire best now", btnReset.centerX(), btnReset.centerY() + dp(6), dp(17), 0xFFFFFFFF, Paint.Align.CENTER);
        } else if (state == AIM) {
            paint.setColor(0x663949AB);
            c.drawRoundRect(btnOrbit, dp(14), dp(14), paint);
            c.drawRoundRect(btnLong, dp(14), dp(14), paint);
            text(c, "Find orbit", btnOrbit.centerX(), btnOrbit.centerY() + dp(6), dp(16), 0xFFFFFFFF, Paint.Align.CENTER);
            text(c, "Find long shot", btnLong.centerX(), btnLong.centerY() + dp(6), dp(16), 0xFFFFFFFF, Paint.Align.CENTER);
        }
        if (state == SEARCH) {
            long left = Math.max(0L, searchEnd - System.currentTimeMillis());
            text(c, (searchKind == 0 ? "Searching for an orbit... " : "Searching for a long shot... ") + (left / 1000 + 1) + "s", getWidth() / 2f, btnReset.top - dp(14), dp(15), 0xFFFFE082, Paint.Align.CENTER);
        } else if (state == FLY) {
            // the flight note and timer stay visible; the brake prompt sits above them
            String flying = oneDec(flightNow) + "s";
            if (shotNote.length() > 0) flying = shotNote + "  ·  " + flying;
            text(c, flying, getWidth() / 2f, btnReset.top - dp(14), dp(14), 0xFF80DEEA, Paint.Align.CENTER);
            if (brakeFuel > 0f) {
                text(c, "Hold anywhere to brake", getWidth() / 2f, btnReset.top - dp(36), dp(13), 0xFF80D8FF, Paint.Align.CENTER);
            }
        } else if (state == AIM && shotNote.length() > 0) {
            text(c, shotNote, getWidth() / 2f, btnReset.top - dp(14), dp(14), 0xFF80DEEA, Paint.Align.CENTER);
        }

        drawHud(c);
        if (state == WON) drawWin(c);
    }

    private void drawLawn(Canvas c, float t, float sc, float pulse) {
        float cx = wx(lv.hx), cy = wy(lv.hy), rr = lv.hr * sc;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x1466BB6A);
        c.drawCircle(cx, cy, rr * 3.2f, paint);
        paint.setColor(0x2266BB6A);
        c.drawCircle(cx, cy, rr * 1.8f, paint);
        paint.setColor(0xFF43A047);
        c.drawCircle(cx, cy, rr, paint);
        // mown stripes that turn with the planet
        c.save();
        path.reset();
        path.addCircle(cx, cy, rr, Path.Direction.CW);
        c.clipPath(path);
        c.rotate((float) Math.toDegrees(lv.hoopAngle(t)), cx, cy);
        paint.setColor(0xFF66BB6A);
        float band = rr / 3f;
        for (int i = -3; i < 3; i += 2) c.drawRect(cx - rr, cy + i * band, cx + rr, cy + (i + 1) * band, paint);
        c.restore();
        paint.setColor(0x44FFFFFF);
        c.drawCircle(cx - rr * 0.3f, cy - rr * 0.3f, rr * 0.35f, paint);
        paint.setColor(0x33000000);
        c.drawCircle(cx + rr * 0.35f, cy + rr * 0.35f, rr * 0.5f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.2f));
        paint.setColor(0x66A5D6A7);
        c.drawCircle(cx, cy, rr * (1.25f + 0.1f * pulse), paint);
    }

    /** Draws the hoop in slight perspective: back half first, front leg and arch after the probe. */
    private void drawHoop(Canvas c, float t, float sc, boolean front, float pulse) {
        double a = lv.hoopAngle(t);
        float nx = (float) Math.cos(a), ny = (float) Math.sin(a);
        float tx = -ny, ty = nx;
        float bx = lv.hx + nx * lv.hr, by = lv.hy + ny * lv.hr;
        float hh = lv.hh, w = hh * 0.42f;
        float ccx = bx + nx * (hh - w), ccy = by + ny * (hh - w);
        float stroke = Math.max(dp(2.2f), sc * 0.009f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        if (!front) {
            // glowing opening
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(((int) (0x30 + 0x30 * pulse) << 24) | 0x00E676);
            path.reset();
            path.moveTo(wx(bx - tx * w), wy(by - ty * w));
            for (int i = 0; i <= 12; i++) {
                double th = Math.PI - i * Math.PI / 12;
                path.lineTo(wx(ccx + tx * w * (float) Math.cos(th) + nx * w * (float) Math.sin(th)),
                        wy(ccy + ty * w * (float) Math.cos(th) + ny * w * (float) Math.sin(th)));
            }
            path.lineTo(wx(bx + tx * w), wy(by + ty * w));
            path.close();
            c.drawPath(path, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setColor(0xFF9EA7B0);
            // back leg and back half of the arch
            c.drawLine(wx(bx - tx * w), wy(by - ty * w), wx(ccx - tx * w), wy(ccy - ty * w), paint);
            arc(c, ccx, ccy, tx, ty, nx, ny, w, Math.PI / 2, Math.PI);
        } else {
            paint.setStrokeWidth(stroke);
            paint.setColor(0xFFFFFFFF);
            c.drawLine(wx(bx + tx * w), wy(by + ty * w), wx(ccx + tx * w), wy(ccy + ty * w), paint);
            arc(c, ccx, ccy, tx, ty, nx, ny, w, 0, Math.PI / 2);
            // little peg feet
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF2E7D32);
            c.drawCircle(wx(bx + tx * w), wy(by + ty * w), stroke * 0.9f, paint);
        }
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    private void arc(Canvas c, float ccx, float ccy, float tx, float ty, float nx, float ny, float w, double a0, double a1) {
        int seg = 8;
        float lx = 0, ly = 0;
        for (int i = 0; i <= seg; i++) {
            double th = a0 + (a1 - a0) * i / seg;
            float x = wx(ccx + tx * w * (float) Math.cos(th) + nx * w * (float) Math.sin(th));
            float y = wy(ccy + ty * w * (float) Math.cos(th) + ny * w * (float) Math.sin(th));
            if (i > 0) c.drawLine(lx, ly, x, y, paint);
            lx = x;
            ly = y;
        }
    }

    private void drawWorm(Canvas c, float cx, float cy, float r, int col, float dir) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x22000000 | (col & 0xFFFFFF));
        c.drawCircle(cx, cy, r * 1.9f, paint);
        paint.setColor(0xFF120A1E);
        c.drawCircle(cx, cy, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int k = 0; k < 3; k++) {
            float rr = r * (0.45f + k * 0.25f);
            rect.set(cx - rr, cy - rr, cx + rr, cy + rr);
            paint.setStrokeWidth(dp(2f - k * 0.4f));
            paint.setColor(((200 - k * 50) << 24) | (col & 0xFFFFFF));
            float start = (time * 120f * dir * (1.4f - k * 0.3f) + k * 120f) % 360f;
            c.drawArc(rect, start, 200f, false, paint);
        }
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawHud(Canvas c) {
        int w = getWidth();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x33FFFFFF);
        c.drawRoundRect(btnBack, dp(12), dp(12), paint);
        c.drawRoundRect(btnRetry, dp(12), dp(12), paint);
        text(c, "‹", btnBack.centerX(), btnBack.centerY() + dp(10), dp(32), 0xFFFFFFFF, Paint.Align.CENTER);
        text(c, "↻", btnRetry.centerX(), btnRetry.centerY() + dp(9), dp(26), 0xFFFFFFFF, Paint.Align.CENTER);
        String title = key > 0 ? "Level " + key : "Daily · " + dailyLabel(-key);
        text(c, title, w / 2f, dp(30), dp(18), 0xFFFFFFFF, Paint.Align.CENTER);
        text(c, "Shots " + shots + "   ·   Avg " + oneDec(flightTotal / Math.max(1, shots)) + "s   ·   3★ in " + (lv.par + 1), w / 2f, dp(50), dp(12.5f), 0xFFA0A8D0, Paint.Align.CENTER);
        float y3 = dp(68);
        if (lv.boosts > 0) {
            float left = brakeFuel / (lv.boosts * BRAKE_SECONDS);
            float half = dp(24) * lv.boosts;
            text(c, "Brake", w / 2f - half - dp(8), y3, dp(12), 0xFF80D8FF, Paint.Align.RIGHT);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x33FFFFFF);
            c.drawRect(w / 2f - half, y3 - dp(9), w / 2f + half, y3 - dp(1), paint);
            paint.setColor(0xFF80D8FF);
            c.drawRect(w / 2f - half, y3 - dp(9), w / 2f - half + 2 * half * left, y3 - dp(1), paint);
            y3 += dp(16);
        }
        boolean moving = lv.mN > 0 || lv.hW != 0f || lv.bN > 0;
        if (moving && (state == AIM || state == SEARCH)) {
            text(c, "⏸ time is frozen while you aim", w / 2f, y3, dp(11), 0xFF7FA0C0, Paint.Align.CENTER);
        }
        if (shots == 0 && state == AIM && !dragging) {
            String hint = null;
            int col = 0xFFFFE082;
            if (key == 1) hint = "Sling the probe through the hoop on the green planet";
            else if (key == 2) hint = "Land on planets to hop. The lawn is bouncy, skim it!";
            else if (key >= 5 && key < 9) {
                hint = "Red worlds push the probe away";
                col = 0xFFFF8A80;
            } else if (key == 9) hint = "Fly into a wormhole to pop out of its twin";
            else if (key == 13) hint = "Moons circle while you fly – don't hit one";
            else if (key == 18) hint = "The lawn planet spins, carrying the hoop round";
            else if (key == 20) hint = "New: hold in flight to brake and bend your path";
            else if (key == 23) hint = "Slip through the gap in the spinning shield";
            else if (key < 0 && prefs.getInt("bs_" + k(), 0) == 0) hint = "One new puzzle every day – keep your streak going";
            if (hint != null) text(c, hint, w / 2f, btnReset.top - dp(44), dp(13.5f), col, Paint.Align.CENTER);
        }
    }

    private String oneDec(float v) {
        int t = Math.round(v * 10f);
        return (t / 10) + "." + (t % 10);
    }

    private void drawWin(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xB3050714);
        c.drawRect(0, 0, w, h, paint);
        text(c, key > 0 ? "THROUGH THE HOOP!" : "DAILY COMPLETE", w / 2f, h * 0.22f, dp(28), 0xFFFFFFFF, Paint.Align.CENTER);
        text(c, stars(lastStars), w / 2f, h * 0.22f + dp(64), dp(52), 0xFFFFD54F, Paint.Align.CENTER);
        String shotsLine = shots + (shots == 1 ? " shot" : " shots");
        if (prevBestShots == 0) shotsLine += "  ·  first clear";
        else if (shots < prevBestShots) shotsLine += "  ·  new record (was " + prevBestShots + ")";
        else shotsLine += "  ·  record " + prevBestShots;
        text(c, shotsLine, w / 2f, h * 0.22f + dp(94), dp(15), shots < prevBestShots ? 0xFF69F0AE : 0xFFA0A8D0, Paint.Align.CENTER);
        text(c, "Avg shot time " + oneDec(lastAvg) + "s  ·  " + (newBest ? "New best!" : "Best " + oneDec(lastBest) + "s"),
                w / 2f, h * 0.22f + dp(120), dp(15), newBest ? 0xFF69F0AE : 0xFFA0A8D0, Paint.Align.CENTER);
        if (key < 0) {
            int st = dailyStreak();
            text(c, "Daily streak: " + st + (st == 1 ? " day" : " days"), w / 2f, h * 0.22f + dp(146), dp(15), 0xFFFFB74D, Paint.Align.CENTER);
        }
        String next = key > 0 ? (key < MAXL ? "Next level ›" : "All done – Levels") : "Back to levels";
        button(c, btnNext, next, 0xFF00C853);
        button(c, btnAgain, "Retry", 0xFF3949AB);
        button(c, btnLevels, "Levels", 0xFF3949AB);
    }

    private void button(Canvas c, RectF r, String label, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawRoundRect(r, dp(14), dp(14), paint);
        text(c, label, r.centerX(), r.centerY() + dp(6), dp(18), 0xFFFFFFFF, Paint.Align.CENTER);
    }
}
