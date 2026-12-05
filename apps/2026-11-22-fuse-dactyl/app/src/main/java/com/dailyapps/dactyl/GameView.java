package com.dailyapps.dactyl;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Dactyl: a 4x3 grid of bombs. Bombs light up at random, tap each one before
 * its fuse burns out. Three modes: Classic, Gold Rush and Time Attack.
 */
public class GameView extends View {
    private static final int COLS = 4, ROWS = 3, N = COLS * ROWS;
    private static final int PLAY = 0, BOOM = 1, SCORES = 2, MENU = 3, READY = 4, PAUSED = 5;
    private static final int CLASSIC = 0, GOLD = 1, TIMED = 2;
    private static final int NORMAL = 0, GOLDEN = 1, DUD = 2;
    private static final float BOOM_TIME = 1.5f;
    private static final float TIME_LIMIT = 60f;
    private static final float MISS_PENALTY = 3f;
    private static final int MAX_SCORES = 10;
    private static final int MAX_FLOAT = 16;

    private static final String[] MODE_NAMES = {"Classic", "Gold Rush", "Time Attack"};
    private static final String[] MODE_DESC = {
            "The original. Miss one fuse and it's over.",
            "Gold = 3 points. Blue dud? Hit the DUD button, never the bomb!",
            "60 seconds. A missed fuse costs 3 seconds."};
    private static final String[] SCORE_KEYS = {"scores", "scores_gold", "scores_time"};

    private static final class Entry {
        long time;
        int score;
        String name;

        Entry(long t, int s, String n) {
            time = t;
            score = s;
            name = n;
        }
    }

    private final SharedPreferences prefs;
    private final Random rnd = new Random();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path seg = new Path();
    private final Path fusePath = new Path();
    private final PathMeasure pm = new PathMeasure();
    private final RectF rf = new RectF();
    private final float[] pos = new float[2];
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    // Layout
    private int W, H;
    private float r, cw, ch;
    private float gridLeft, gridRight, gridTop, gridBottom;
    private float titleSize;
    private final float[] cx = new float[N];
    private final float[] cy = new float[N];
    private final RectF btnBack = new RectF();
    private final RectF btnSound = new RectF();
    private final RectF btnRestart = new RectF();
    private final RectF lcd = new RectF();
    private final RectF[] modeBtn = {new RectF(), new RectF(), new RectF()};
    private final RectF nameBtn = new RectF();
    private final RectF btnResume = new RectF();
    private final RectF btnQuit = new RectF();
    private final RectF btnDud = new RectF();
    private float dudFlash;
    private Shader bgShader, bgGoldShader, bodyDark, bodyLit, bodyGold, bodyDud, silver;
    private float fuseLen;

    // Game state
    private int state = MENU;
    private int mode = CLASSIC;
    private int score;
    private int defused;
    private boolean sound;
    private String name;
    private final boolean[] lit = new boolean[N];
    private final int[] type = new int[N];
    private final float[] fuse = new float[N];
    private final float[] fuseTotal = new float[N];
    private final float[] popT = new float[N];
    private final int[] popColor = new int[N];
    private float spawnTimer;
    private float boomT, scoresT, readyT;
    private int lastCount;
    private int boomIdx;
    private float timeLeft, elapsed;
    private final float[] bx = new float[N];
    private final float[] by = new float[N];
    private final float[] vx = new float[N];
    private final float[] vy = new float[N];
    private final float[] rot = new float[N];
    private final float[] vr = new float[N];
    private List<Entry> scores = new ArrayList<Entry>();
    private Entry newEntry;
    private boolean newBest;

    // Per-game stats
    private float rtSum, rtBest;
    private int rtN;

    // Floating texts
    private final float[] ftX = new float[MAX_FLOAT];
    private final float[] ftY = new float[MAX_FLOAT];
    private final float[] ftT = new float[MAX_FLOAT];
    private final String[] ftS = new String[MAX_FLOAT];
    private final int[] ftC = new int[MAX_FLOAT];
    private int ftNext;

    private float time;
    private long last;
    private boolean paused;

    public GameView(Context context) {
        super(context);
        prefs = context.getSharedPreferences("dactyl", Context.MODE_PRIVATE);
        sound = prefs.getBoolean("sound", true);
        name = prefs.getString("name", "Me");
        mode = Math.max(0, Math.min(2, prefs.getInt("mode", CLASSIC)));
        Sounds.init();
        scores = loadScores(mode);
        resetBoard();
        state = MENU;
    }

    // ---------------------------------------------------------------- lifecycle

    void onHostPause() {
        paused = true;
        if (state == PLAY || state == READY) state = PAUSED;
    }

    void onHostResume() {
        paused = false;
        last = 0;
        invalidate();
    }

    /** @return true if the back press was handled. */
    boolean onBack() {
        switch (state) {
            case PLAY:
            case READY:
                state = PAUSED;
                return true;
            case PAUSED:
                resume();
                return true;
            case BOOM:
            case SCORES:
                toMenu();
                return true;
            default:
                return false;
        }
    }

    // ------------------------------------------------------------------- layout

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        W = w;
        H = h;
        float m = W * 0.06f;
        gridLeft = m;
        gridRight = W - m;
        gridTop = H * 0.13f;
        gridBottom = H * 0.74f;
        cw = (gridRight - gridLeft) / COLS;
        ch = (gridBottom - gridTop) / ROWS;
        r = Math.min(cw, ch) * 0.40f;
        for (int i = 0; i < N; i++) {
            int col = i % COLS;
            int row = i / COLS;
            cx[i] = gridLeft + cw * (col + 0.5f);
            cy[i] = gridTop + ch * (row + 0.58f);
            if (state != BOOM) {
                bx[i] = cx[i];
                by[i] = cy[i];
            }
        }

        float hs = W * 0.10f;
        float by0 = H * 0.065f;
        btnBack.set(W * 0.14f - hs, by0 - hs, W * 0.14f + hs, by0 + hs);
        btnSound.set(W * 0.50f - hs, by0 - hs, W * 0.50f + hs, by0 + hs);
        btnRestart.set(W * 0.86f - hs, by0 - hs, W * 0.86f + hs, by0 + hs);

        lcd.set(W - m - W * 0.36f, H * 0.775f, W - m, H * 0.84f);

        float panelH = gridBottom - gridTop;
        for (int k = 0; k < 3; k++) {
            float top = gridTop + panelH * (0.17f + k * 0.225f);
            modeBtn[k].set(m * 1.2f, top, W - m * 1.2f, top + panelH * 0.2f);
        }
        nameBtn.set(m * 1.2f, gridTop + panelH * 0.86f, W - m * 1.2f, gridTop + panelH * 0.95f);
        btnResume.set(W * 0.2f, gridTop + panelH * 0.38f, W * 0.8f, gridTop + panelH * 0.52f);
        btnQuit.set(W * 0.2f, gridTop + panelH * 0.58f, W * 0.8f, gridTop + panelH * 0.72f);
        float dudPad = lcd.height() * 0.28f;
        btnDud.set(m, lcd.top - dudPad, lcd.left - W * 0.05f, lcd.bottom + dudPad);

        bgShader = new LinearGradient(0, 0, 0, H,
                new int[]{0xFF6FC3F0, 0xFF9AD8F7, 0xFFDDF3FF},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        bgGoldShader = new LinearGradient(0, 0, 0, H,
                new int[]{0xFF3FA65A, 0xFF7CCB86, 0xFFD6F2D2},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        bodyDark = body(0xFF8E949D, 0xFF2A2D33, 0xFF050506);
        bodyLit = body(0xFFFFA89A, 0xFFE02418, 0xFF7A0804);
        bodyGold = body(0xFFFFF6C0, 0xFFF0B020, 0xFF7A5200);
        bodyDud = body(0xFFB8E4FF, 0xFF2A7FC0, 0xFF0A2850);

        fusePath.reset();
        fusePath.moveTo(0, -r * 0.95f);
        fusePath.quadTo(r * 0.05f, -r * 1.35f, r * 0.55f, -r * 1.5f);
        pm.setPath(fusePath, false);
        fuseLen = pm.getLength();

        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        t.setTextSize(100f);
        t.setLetterSpacing(0.18f);
        float wd = t.measureText("DACTYL");
        titleSize = 100f * (W * 0.78f) / Math.max(1f, wd);
        float base = H * 0.93f;
        silver = new LinearGradient(0, base - titleSize * 0.75f, 0, base,
                new int[]{0xFFFFFFFF, 0xFFC4CED6, 0xFF8FA0AE, 0xFFE6ECF0},
                new float[]{0f, 0.45f, 0.55f, 1f}, Shader.TileMode.CLAMP);
    }

    private Shader body(int a, int b, int c) {
        return new RadialGradient(-r * 0.35f, -r * 0.4f, r * 1.6f,
                new int[]{a, b, c}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
    }

    // ------------------------------------------------------------------ game

    private void resetBoard() {
        score = 0;
        defused = 0;
        spawnTimer = 0.8f;
        boomT = 0;
        scoresT = 0;
        elapsed = 0;
        timeLeft = TIME_LIMIT;
        newEntry = null;
        newBest = false;
        rtSum = 0;
        rtN = 0;
        rtBest = 0;
        for (int i = 0; i < N; i++) {
            lit[i] = false;
            type[i] = NORMAL;
            fuse[i] = 0;
            popT[i] = 0;
            bx[i] = cx[i];
            by[i] = cy[i];
            rot[i] = 0;
        }
        for (int k = 0; k < MAX_FLOAT; k++) ftT[k] = 0;
    }

    private void startGame(int m) {
        mode = m;
        prefs.edit().putInt("mode", mode).apply();
        scores = loadScores(mode);
        resetBoard();
        state = READY;
        readyT = 3f;
        lastCount = 4;
    }

    private void resume() {
        state = READY;
        readyT = 2f;
        lastCount = 3;
    }

    private void toMenu() {
        resetBoard();
        state = MENU;
    }

    private float level() {
        if (mode == TIMED) return 12f + elapsed * 0.9f;
        return defused;
    }

    private float fuseTime() {
        return Math.max(0.75f, 2.2f - 0.02f * level());
    }

    private float spawnInterval() {
        return Math.max(0.32f, 1.0f - 0.01f * level());
    }

    private void spawn() {
        int[] free = new int[N];
        int n = 0;
        for (int i = 0; i < N; i++) {
            if (!lit[i] && popT[i] <= 0f) free[n++] = i;
        }
        if (n == 0) return;
        int i = free[rnd.nextInt(n)];
        lit[i] = true;
        type[i] = NORMAL;
        float ft = fuseTime();
        if (mode == GOLD) {
            float roll = rnd.nextFloat();
            if (roll < 0.14f) {
                type[i] = GOLDEN;
                ft *= 0.7f;
            } else if (defused >= 5 && roll < 0.30f) {
                type[i] = DUD;
            }
        }
        fuseTotal[i] = ft;
        fuse[i] = ft;
    }

    private void floatText(float x, float y, String s, int color) {
        int k = ftNext;
        ftNext = (ftNext + 1) % MAX_FLOAT;
        ftX[k] = x;
        ftY[k] = y;
        ftT[k] = 0.001f;
        ftS[k] = s;
        ftC[k] = color;
    }

    private void defuse(int i) {
        lit[i] = false;
        float rt = fuseTotal[i] - fuse[i];
        rtSum += rt;
        rtN++;
        if (rtBest == 0 || rt < rtBest) rtBest = rt;
        defused++;
        if (type[i] == GOLDEN) {
            score += 3;
            popColor[i] = 0xFFFFD54F;
            floatText(cx[i], cy[i] - r, "+3", 0xFFFFE082);
            if (sound) Sounds.play(Sounds.gold);
        } else {
            score++;
            popColor[i] = 0xFFFFFFFF;
            floatText(cx[i], cy[i] - r, String.format(Locale.US, "%.2fs", rt), 0xFFFFFFFF);
            if (sound) Sounds.play(Sounds.defuse);
        }
        popT[i] = 0.001f;
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    private boolean showDudButton() {
        return mode == GOLD && (state == PLAY || state == READY || state == PAUSED);
    }

    private boolean anyDudLit() {
        for (int i = 0; i < N; i++) if (lit[i] && type[i] == DUD) return true;
        return false;
    }

    /** DUD button: clears the lit dud closest to fizzling, for a point. */
    private void pressDud() {
        int best = -1;
        for (int i = 0; i < N; i++) {
            if (lit[i] && type[i] == DUD && (best < 0 || fuse[i] < fuse[best])) best = i;
        }
        if (best < 0) {
            dudFlash = -1f;
            floatText(btnDud.centerX(), btnDud.top, "No dud!", 0xFFFF8A65);
            if (sound) Sounds.play(Sounds.miss);
            return;
        }
        int i = best;
        lit[i] = false;
        float rt = fuseTotal[i] - fuse[i];
        rtSum += rt;
        rtN++;
        if (rtBest == 0 || rt < rtBest) rtBest = rt;
        defused++;
        score++;
        popColor[i] = 0xFF90CAF9;
        popT[i] = 0.001f;
        floatText(cx[i], cy[i] - r, "+1", 0xFFBBDEFB);
        dudFlash = 1f;
        if (spawnTimer > 0.15f) spawnTimer = 0.15f;
        if (sound) Sounds.play(Sounds.defuse);
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    private void drawDudButton(Canvas c) {
        boolean live = state == PLAY && anyDudLit();
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 12f);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        float rad = btnDud.height() * 0.3f;
        if (live) {
            p.setColor(Color.argb((int) (70 + 80 * pulse), 60, 150, 255));
            rf.set(btnDud.left - 8, btnDud.top - 8, btnDud.right + 8, btnDud.bottom + 8);
            c.drawRoundRect(rf, rad + 8, rad + 8, p);
        }
        int fill = live ? 0xFF2A7FC0 : 0xFF5A7C96;
        if (dudFlash > 0f) fill = blend(fill, 0xFFFFFFFF, dudFlash * 0.7f);
        else if (dudFlash < 0f) fill = blend(fill, 0xFFE53935, -dudFlash * 0.8f);
        p.setColor(fill);
        c.drawRoundRect(btnDud, rad, rad, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4);
        p.setColor(live ? 0xFFE3F2FD : 0x99FFFFFF);
        c.drawRoundRect(btnDud, rad, rad, p);
        p.setStyle(Paint.Style.FILL);

        tp.setShader(null);
        tp.setStyle(Paint.Style.FILL);
        tp.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tp.setTextAlign(Paint.Align.CENTER);
        String s = "DUD  ✕";
        float size = btnDud.height() * 0.45f;
        tp.setTextSize(size);
        float tw = tp.measureText(s);
        if (tw > btnDud.width() * 0.85f) tp.setTextSize(size * btnDud.width() * 0.85f / tw);
        tp.setColor(live ? 0xFFFFFFFF : 0xCCFFFFFF);
        c.drawText(s, btnDud.centerX(), btnDud.centerY() + tp.getTextSize() * 0.35f, tp);
        tp.setTextAlign(Paint.Align.LEFT);
    }

    private static int blend(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, g, bl);
    }

    private void fizzle(int i) {
        lit[i] = false;
        popColor[i] = 0xFF90CAF9;
        popT[i] = 0.001f;
        floatText(cx[i], cy[i] - r, "fizz", 0xFFBBDEFB);
        if (sound) Sounds.play(Sounds.fizz);
    }

    private void missTimed(int i) {
        lit[i] = false;
        popColor[i] = 0xFFFF5030;
        popT[i] = 0.001f;
        timeLeft -= MISS_PENALTY;
        floatText(cx[i], cy[i] - r, "−3s", 0xFFFF8A65);
        if (sound) Sounds.play(Sounds.miss);
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    /** Ends the game. idx >= 0 explodes that bomb; idx < 0 means time ran out. */
    private void finishGame(int idx) {
        state = BOOM;
        boomT = 0;
        boomIdx = idx;
        float k = W / 1080f;
        for (int i = 0; i < N; i++) {
            bx[i] = cx[i];
            by[i] = cy[i];
            popT[i] = 0;
            if (idx < 0) {
                vx[i] = 0;
                vy[i] = 0;
                vr[i] = 0;
                continue;
            }
            float dx = cx[i] - cx[idx];
            float dy = cy[i] - cy[idx];
            float dist = (float) Math.sqrt(dx * dx + dy * dy);
            float speed = (600 + rnd.nextFloat() * 700) * k;
            if (dist < 1f) {
                double a = rnd.nextDouble() * Math.PI * 2;
                dx = (float) Math.cos(a);
                dy = (float) Math.sin(a);
                dist = 1f;
            }
            vx[i] = dx / dist * speed + (rnd.nextFloat() - 0.5f) * 300 * k;
            vy[i] = dy / dist * speed - 500 * k;
            vr[i] = (rnd.nextFloat() - 0.5f) * 900f;
        }
        recordScore();
        recordStats();
        if (idx >= 0) {
            if (sound) Sounds.play(Sounds.boom);
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        } else {
            if (sound) Sounds.play(Sounds.bell);
        }
    }

    private void update(float dt) {
        if (dudFlash > 0f) dudFlash = Math.max(0f, dudFlash - dt / 0.3f);
        else if (dudFlash < 0f) dudFlash = Math.min(0f, dudFlash + dt / 0.3f);
        for (int k = 0; k < MAX_FLOAT; k++) {
            if (ftT[k] > 0f) {
                ftT[k] += dt / 0.9f;
                if (ftT[k] >= 1f) ftT[k] = 0f;
            }
        }
        if (state == READY) {
            readyT -= dt;
            int count = (int) Math.ceil(readyT);
            if (count != lastCount && count > 0) {
                lastCount = count;
                if (sound) Sounds.play(Sounds.tick);
            }
            if (readyT <= 0f) {
                state = PLAY;
                if (sound) Sounds.play(Sounds.go);
            }
        } else if (state == PLAY) {
            elapsed += dt;
            if (mode == TIMED) {
                timeLeft -= dt;
                if (timeLeft <= 0f) {
                    timeLeft = 0f;
                    finishGame(-1);
                    return;
                }
            }
            int litCount = 0;
            for (int i = 0; i < N; i++) {
                if (lit[i]) {
                    fuse[i] -= dt;
                    if (fuse[i] <= 0f) {
                        if (type[i] == DUD) {
                            fizzle(i);
                        } else if (mode == TIMED) {
                            missTimed(i);
                            if (timeLeft <= 0f) {
                                timeLeft = 0f;
                                finishGame(-1);
                                return;
                            }
                        } else {
                            finishGame(i);
                            return;
                        }
                    } else {
                        litCount++;
                    }
                }
                if (popT[i] > 0f) {
                    popT[i] += dt / 0.4f;
                    if (popT[i] >= 1f) popT[i] = 0f;
                }
            }
            spawnTimer -= dt;
            int maxLit = Math.min(4, 1 + (int) level() / 12);
            if (litCount == 0 && spawnTimer > 0.25f) spawnTimer = 0.25f;
            if (spawnTimer <= 0f) {
                if (litCount < maxLit) {
                    spawn();
                    spawnTimer = spawnInterval();
                } else {
                    spawnTimer = 0.1f;
                }
            }
        } else if (state == BOOM) {
            boomT += dt;
            float k = W / 1080f;
            if (boomIdx >= 0) {
                for (int i = 0; i < N; i++) {
                    bx[i] += vx[i] * dt;
                    by[i] += vy[i] * dt;
                    vy[i] += 1800f * k * dt;
                    rot[i] += vr[i] * dt;
                }
            }
            if (boomT >= BOOM_TIME) {
                state = SCORES;
                scoresT = 0;
                if (newBest && sound) Sounds.play(Sounds.record);
            }
        } else if (state == SCORES) {
            scoresT += dt;
        }
    }

    // ------------------------------------------------------------- high scores

    private List<Entry> loadScores(int m) {
        List<Entry> list = new ArrayList<Entry>();
        String s = prefs.getString(SCORE_KEYS[m], "");
        if (s != null && s.length() > 0) {
            String[] parts = s.split("\\|");
            for (String part : parts) {
                String[] kv = part.split(",");
                if (kv.length >= 2) {
                    try {
                        String n = kv.length >= 3 && kv[2].length() > 0 ? kv[2] : "Me";
                        list.add(new Entry(Long.parseLong(kv[0]), Integer.parseInt(kv[1]), n));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        sortScores(list);
        return list;
    }

    private void sortScores(List<Entry> list) {
        Collections.sort(list, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                if (a.score != b.score) return a.score > b.score ? -1 : 1;
                if (a.time != b.time) return a.time > b.time ? -1 : 1;
                return 0;
            }
        });
    }

    private int bestScore(int m) {
        List<Entry> l = m == mode ? scores : loadScores(m);
        return l.isEmpty() ? 0 : l.get(0).score;
    }

    private void recordScore() {
        newEntry = null;
        newBest = false;
        if (score <= 0) return;
        int prevBest = scores.isEmpty() ? 0 : scores.get(0).score;
        Entry e = new Entry(System.currentTimeMillis(), score, name);
        scores.add(e);
        sortScores(scores);
        while (scores.size() > MAX_SCORES) scores.remove(scores.size() - 1);
        if (scores.contains(e)) newEntry = e;
        newBest = score > prevBest;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < scores.size(); i++) {
            Entry x = scores.get(i);
            if (i > 0) sb.append('|');
            sb.append(x.time).append(',').append(x.score).append(',').append(x.name);
        }
        prefs.edit().putString(SCORE_KEYS[mode], sb.toString()).apply();
    }

    private void recordStats() {
        SharedPreferences.Editor ed = prefs.edit();
        ed.putInt("games", prefs.getInt("games", 0) + 1);
        ed.putInt("defused", prefs.getInt("defused", 0) + defused);
        int bestMs = prefs.getInt("bestRt", 0);
        int ms = Math.round(rtBest * 1000);
        if (rtN > 0 && (bestMs == 0 || ms < bestMs)) ed.putInt("bestRt", ms);
        ed.apply();
    }

    private void editName() {
        final EditText et = new EditText(getContext());
        et.setText(name);
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        et.setSelectAllOnFocus(true);
        new AlertDialog.Builder(getContext())
                .setTitle("Player name")
                .setView(et)
                .setPositiveButton("OK", (d, w) -> {
                    String s = et.getText().toString().replace('|', ' ').replace(',', ' ').trim();
                    if (s.isEmpty()) s = "Me";
                    if (s.length() > 12) s = s.substring(0, 12);
                    name = s;
                    prefs.edit().putString("name", name).apply();
                    invalidate();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_POINTER_DOWN) {
            return true;
        }
        int pi = e.getActionIndex();
        float x = e.getX(pi);
        float y = e.getY(pi);

        if (btnBack.contains(x, y)) {
            if (!onBack() && getContext() instanceof Activity) ((Activity) getContext()).finish();
            return true;
        }
        if (btnSound.contains(x, y)) {
            sound = !sound;
            prefs.edit().putBoolean("sound", sound).apply();
            invalidate();
            return true;
        }
        if (btnRestart.contains(x, y)) {
            if (state != MENU) startGame(mode);
            invalidate();
            return true;
        }
        switch (state) {
            case MENU:
                for (int k = 0; k < 3; k++) {
                    if (modeBtn[k].contains(x, y)) {
                        startGame(k);
                        return true;
                    }
                }
                if (nameBtn.contains(x, y)) editName();
                break;
            case PAUSED:
                if (btnResume.contains(x, y)) resume();
                else if (btnQuit.contains(x, y)) toMenu();
                break;
            case PLAY:
                if (mode == GOLD && btnDud.contains(x, y)) {
                    pressDud();
                } else if (x >= gridLeft && x < gridRight && y >= gridTop && y < gridBottom) {
                    int col = (int) ((x - gridLeft) / cw);
                    int row = (int) ((y - gridTop) / ch);
                    if (col >= 0 && col < COLS && row >= 0 && row < ROWS) {
                        int i = row * COLS + col;
                        if (lit[i]) {
                            if (type[i] == DUD) finishGame(i);
                            else defuse(i);
                        }
                    }
                }
                break;
            case SCORES:
                if (scoresT > 0.5f) startGame(mode);
                break;
            default:
                break;
        }
        return true;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = 0f;
        if (last != 0) dt = Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        time += dt;
        if (W > 0 && !paused) update(dt);

        c.save();
        if (state == BOOM && boomIdx >= 0) {
            float shake = Math.max(0f, 1f - boomT / 0.5f);
            c.translate((rnd.nextFloat() - 0.5f) * W * 0.04f * shake,
                    (rnd.nextFloat() - 0.5f) * W * 0.04f * shake);
        }

        p.setShader(mode == GOLD && state != MENU ? bgGoldShader : bgShader);
        p.setStyle(Paint.Style.FILL);
        c.drawRect(-W * 0.1f, -H * 0.1f, W * 1.1f, H * 1.1f, p);
        p.setShader(null);

        drawButtons(c);
        if (state != SCORES) drawBombs(c);
        if (mode == TIMED && (state == PLAY || state == READY || state == PAUSED || state == BOOM)) drawTimer(c);
        drawFloats(c);
        drawLcd(c);
        drawTitle(c);
        if (state == SCORES) drawScores(c);
        else if (state == MENU) drawMenu(c);
        else if (state == PAUSED) drawPaused(c);
        else if (state == READY) drawCountdown(c);
        else if (state == BOOM && boomIdx < 0) drawBanner(c, "TIME UP!", Math.min(1f, boomT / 0.25f));
        c.restore();

        if (state == BOOM && boomIdx >= 0 && boomT < 0.4f) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb((int) (200 * (1f - boomT / 0.4f)), 255, 255, 255));
            c.drawRect(0, 0, W, H, p);
        }

        if (!paused) postInvalidateOnAnimation();
    }

    private void drawBombs(Canvas c) {
        boolean live = state == PLAY || state == READY || state == PAUSED || state == MENU;
        for (int i = 0; i < N; i++) {
            if (live) {
                float pulse = 0.5f + 0.5f * (float) Math.sin(time * 14f + i);
                float frac = lit[i] ? Math.max(0f, fuse[i] / fuseTotal[i]) : 1f;
                float scale = lit[i] ? 1f + 0.04f * pulse : 1f;
                int alpha = state == MENU ? 150 : 255;
                drawBomb(c, cx[i], cy[i], 0f, scale, lit[i], type[i], frac, pulse, alpha);
            } else {
                float a = Math.max(0f, 1f - boomT / BOOM_TIME);
                float scale = boomIdx >= 0 ? 1f + boomT * 0.4f : 1f;
                drawBomb(c, bx[i], by[i], rot[i], scale, lit[i], type[i], 0.2f, 1f, (int) (255 * a));
            }
        }

        if (state == PLAY || state == READY || state == PAUSED) {
            for (int i = 0; i < N; i++) {
                if (popT[i] > 0f) {
                    float t = popT[i];
                    int pc = popColor[i];
                    p.setShader(null);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(r * 0.14f * (1f - t) + 1f);
                    p.setColor(Color.argb((int) (230 * (1f - t)), Color.red(pc), Color.green(pc), Color.blue(pc)));
                    c.drawCircle(cx[i], cy[i], r * (1f + 0.9f * t), p);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(Color.argb((int) (120 * (1f - t)), Color.red(pc), Color.green(pc), Color.blue(pc)));
                    c.drawCircle(cx[i], cy[i], r * (0.6f + 0.6f * t), p);
                }
            }
        } else if (state == BOOM && boomIdx >= 0) {
            float a = Math.max(0f, 1f - boomT / 0.7f);
            if (a > 0f) {
                float big = r * (0.6f + boomT * 9f);
                p.setShader(null);
                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.argb((int) (200 * a), 255, 120, 20));
                c.drawCircle(cx[boomIdx], cy[boomIdx], big, p);
                p.setColor(Color.argb((int) (230 * a), 255, 215, 80));
                c.drawCircle(cx[boomIdx], cy[boomIdx], big * 0.68f, p);
                p.setColor(Color.argb((int) (255 * a), 255, 255, 240));
                c.drawCircle(cx[boomIdx], cy[boomIdx], big * 0.36f, p);
            }
        }
    }

    private void drawBomb(Canvas c, float x, float y, float rotation, float scale,
                          boolean isLit, int kind, float frac, float pulse, int alpha) {
        if (alpha <= 0) return;
        c.save();
        c.translate(x, y);
        c.rotate(rotation);
        c.scale(scale, scale);

        p.setStyle(Paint.Style.FILL);

        int glowR = 255, glowG = 60, glowB = 40;
        Shader bodyShader = bodyLit;
        if (kind == GOLDEN) {
            glowR = 255;
            glowG = 200;
            glowB = 40;
            bodyShader = bodyGold;
        } else if (kind == DUD) {
            glowR = 60;
            glowG = 150;
            glowB = 255;
            bodyShader = bodyDud;
        }

        if (isLit) {
            p.setShader(null);
            p.setColor(Color.argb((int) ((50 + 50 * pulse) * alpha / 255f), glowR, glowG, glowB));
            c.drawCircle(0, 0, r * 1.3f, p);
        }

        // Body
        p.setShader(isLit ? bodyShader : bodyDark);
        p.setAlpha(alpha);
        c.drawCircle(0, 0, r, p);
        p.setShader(null);

        // Urgent flash when a real bomb's fuse is nearly gone
        if (isLit && kind != DUD && frac < 0.3f && state == PLAY) {
            float f = 0.5f + 0.5f * (float) Math.sin(time * 45f);
            p.setColor(Color.argb((int) (110 * f * alpha / 255f), 255, 255, 255));
            c.drawCircle(0, 0, r, p);
        }

        // Dud marking: a white band with a cross
        if (isLit && kind == DUD) {
            tp.setShader(null);
            tp.setStyle(Paint.Style.STROKE);
            tp.setStrokeCap(Paint.Cap.ROUND);
            tp.setStrokeWidth(r * 0.14f);
            tp.setColor(Color.argb((int) (220 * alpha / 255f), 255, 255, 255));
            float d = r * 0.32f;
            c.drawLine(-d, -d, d, d, tp);
            c.drawLine(-d, d, d, -d, tp);
            tp.setStrokeCap(Paint.Cap.BUTT);
        }

        // Cap
        p.setColor(0xFF59606A);
        p.setAlpha(alpha);
        rf.set(-r * 0.3f, -r * 1.12f, r * 0.3f, -r * 0.82f);
        c.drawRoundRect(rf, r * 0.08f, r * 0.08f, p);

        // Fuse
        float show = isLit ? frac : 1f;
        seg.rewind();
        pm.setPath(fusePath, false);
        pm.getSegment(0f, fuseLen * show, seg, true);
        tp.setShader(null);
        tp.setStyle(Paint.Style.STROKE);
        tp.setStrokeWidth(r * 0.09f);
        tp.setStrokeCap(Paint.Cap.ROUND);
        tp.setColor(0xFFB08850);
        tp.setAlpha(alpha);
        c.drawPath(seg, tp);
        tp.setStrokeCap(Paint.Cap.BUTT);

        pm.getPosTan(fuseLen * show, pos, null);
        if (isLit) {
            float urgency = kind != DUD && frac < 0.3f ? 1.4f : 1f;
            float rr = r * (0.2f + 0.08f * (float) Math.sin(time * 40f)) * urgency;
            int sparkOuter = kind == DUD ? Color.argb(alpha, 120, 190, 255) : Color.argb(alpha, 255, 170, 30);
            int sparkInner = kind == DUD ? Color.argb(alpha, 230, 245, 255) : Color.argb(alpha, 255, 245, 160);
            p.setStyle(Paint.Style.FILL);
            p.setColor(sparkOuter);
            c.drawCircle(pos[0], pos[1], rr, p);
            p.setColor(sparkInner);
            c.drawCircle(pos[0], pos[1], rr * 0.55f, p);
            tp.setStyle(Paint.Style.STROKE);
            tp.setStrokeWidth(r * 0.05f);
            tp.setColor(kind == DUD ? Color.argb(alpha, 160, 210, 255) : Color.argb(alpha, 255, 220, 80));
            for (int k = 0; k < 6; k++) {
                double a = time * 6 + k * Math.PI / 3;
                float l1 = rr * 1.1f;
                float l2 = rr * (1.7f + 0.4f * (float) Math.sin(time * 33 + k));
                c.drawLine(pos[0] + (float) Math.cos(a) * l1, pos[1] + (float) Math.sin(a) * l1,
                        pos[0] + (float) Math.cos(a) * l2, pos[1] + (float) Math.sin(a) * l2, tp);
            }
        } else {
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(alpha, 224, 176, 64));
            c.drawCircle(pos[0], pos[1], r * 0.07f, p);
        }

        // Highlight
        c.save();
        c.rotate(-40f, -r * 0.4f, -r * 0.45f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb((int) (isLit ? 110 : 90) * alpha / 255, 255, 255, 255));
        rf.set(-r * 0.68f, -r * 0.58f, -r * 0.12f, -r * 0.32f);
        c.drawOval(rf, p);
        c.restore();

        c.restore();
    }

    private void drawFloats(Canvas c) {
        tp.setShader(null);
        tp.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(r * 0.42f);
        for (int k = 0; k < MAX_FLOAT; k++) {
            if (ftT[k] <= 0f || ftS[k] == null) continue;
            float t = ftT[k];
            int a = (int) (255 * (1f - t));
            float y = ftY[k] - r * 0.9f * t;
            tp.setStyle(Paint.Style.STROKE);
            tp.setStrokeWidth(r * 0.08f);
            tp.setColor(Color.argb((int) (a * 0.6f), 20, 40, 70));
            c.drawText(ftS[k], ftX[k], y, tp);
            tp.setStyle(Paint.Style.FILL);
            int col = ftC[k];
            tp.setColor(Color.argb(a, Color.red(col), Color.green(col), Color.blue(col)));
            c.drawText(ftS[k], ftX[k], y, tp);
        }
    }

    private void drawTimer(Canvas c) {
        float y0 = btnBack.bottom + (gridTop - btnBack.bottom) * 0.15f;
        float hgt = Math.max(8f, (gridTop - btnBack.bottom) * 0.6f);
        rf.set(gridLeft, y0, gridRight, y0 + hgt);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x6620507A);
        c.drawRoundRect(rf, hgt / 2, hgt / 2, p);
        float frac = Math.max(0f, Math.min(1f, timeLeft / TIME_LIMIT));
        int col = timeLeft > 10f ? 0xFF43A047 : (((int) (time * 4)) % 2 == 0 ? 0xFFE53935 : 0xFFFF8A65);
        p.setColor(col);
        rf.set(gridLeft, y0, gridLeft + (gridRight - gridLeft) * frac, y0 + hgt);
        if (frac > 0) c.drawRoundRect(rf, hgt / 2, hgt / 2, p);
        tp.setShader(null);
        tp.setStyle(Paint.Style.FILL);
        tp.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(hgt * 0.8f);
        tp.setColor(0xFFFFFFFF);
        c.drawText(String.format(Locale.US, "%.1f s", timeLeft), W / 2f, y0 + hgt * 0.78f, tp);
    }

    private void strokeTwice(Canvas c, Path pa, float s, boolean fill) {
        p.setShader(null);
        p.setStyle(fill ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(s * 0.38f);
        p.setColor(0xFFFFFFFF);
        c.drawPath(pa, p);
        p.setStrokeWidth(s * 0.2f);
        p.setColor(0xFF6F9BBA);
        c.drawPath(pa, p);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStrokeJoin(Paint.Join.MITER);
    }

    private void drawButtons(Canvas c) {
        float s = W * 0.06f;

        // Back arrow (or pause bars while playing)
        float x = btnBack.centerX();
        float y = btnBack.centerY();
        path.rewind();
        if (state == PLAY || state == READY) {
            path.moveTo(x - s * 0.35f, y - s * 0.7f);
            path.lineTo(x - s * 0.35f, y + s * 0.7f);
            path.moveTo(x + s * 0.35f, y - s * 0.7f);
            path.lineTo(x + s * 0.35f, y + s * 0.7f);
        } else {
            path.moveTo(x + s * 0.9f, y);
            path.lineTo(x - s * 0.9f, y);
            path.moveTo(x - s * 0.2f, y - s * 0.7f);
            path.lineTo(x - s * 0.9f, y);
            path.lineTo(x - s * 0.2f, y + s * 0.7f);
        }
        strokeTwice(c, path, s, false);

        // Speaker
        x = btnSound.centerX();
        y = btnSound.centerY();
        path.rewind();
        path.moveTo(x - s * 0.9f, y - s * 0.35f);
        path.lineTo(x - s * 0.45f, y - s * 0.35f);
        path.lineTo(x + s * 0.05f, y - s * 0.8f);
        path.lineTo(x + s * 0.05f, y + s * 0.8f);
        path.lineTo(x - s * 0.45f, y + s * 0.35f);
        path.lineTo(x - s * 0.9f, y + s * 0.35f);
        path.close();
        strokeTwice(c, path, s, true);
        if (sound) {
            path.rewind();
            rf.set(x - s * 0.45f, y - s * 0.6f, x + s * 0.65f, y + s * 0.6f);
            path.addArc(rf, -50f, 100f);
            strokeTwice(c, path, s, false);
            path.rewind();
            rf.set(x - s * 0.75f, y - s * 1.0f, x + s * 1.05f, y + s * 1.0f);
            path.addArc(rf, -50f, 100f);
            strokeTwice(c, path, s, false);
        } else {
            path.rewind();
            path.moveTo(x + s * 0.4f, y - s * 0.6f);
            path.lineTo(x + s * 1.1f, y + s * 0.6f);
            path.moveTo(x + s * 1.1f, y - s * 0.6f);
            path.lineTo(x + s * 0.4f, y + s * 0.6f);
            strokeTwice(c, path, s, false);
        }

        if (state == MENU) return;

        // Restart
        x = btnRestart.centerX();
        y = btnRestart.centerY();
        float rad = s * 0.8f;
        path.rewind();
        rf.set(x - rad, y - rad, x + rad, y + rad);
        path.addArc(rf, -60f, 290f);
        strokeTwice(c, path, s, false);
        double th = Math.toRadians(230.0);
        float px = x + rad * (float) Math.cos(th);
        float py = y + rad * (float) Math.sin(th);
        float tx = -(float) Math.sin(th);
        float ty = (float) Math.cos(th);
        float nx = (float) Math.cos(th);
        float ny = (float) Math.sin(th);
        path.rewind();
        path.moveTo(px + tx * s * 0.55f, py + ty * s * 0.55f);
        path.lineTo(px + nx * s * 0.45f, py + ny * s * 0.45f);
        path.lineTo(px - nx * s * 0.45f, py - ny * s * 0.45f);
        path.close();
        strokeTwice(c, path, s * 0.7f, true);
    }

    private void drawLcd(Canvas c) {
        float m = W * 0.06f;

        // Label (or the DUD button while playing Gold Rush)
        String label = mode == GOLD ? "POINTS SCORED" : "BOMBS DEFUSED";
        if (showDudButton()) {
            drawDudButton(c);
            label = null;
        }
        tp.setShader(null);
        tp.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC));
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setTextSize(100f);
        tp.setLetterSpacing(0.02f);
        float avail = lcd.left - m - W * 0.03f;
        float size = 100f * avail / Math.max(1f, tp.measureText("BOMBS DEFUSED"));
        size = Math.min(size, lcd.height() * 0.8f);
        tp.setTextSize(size);
        float ly = lcd.centerY() + size * 0.35f;
        tp.setStyle(Paint.Style.STROKE);
        tp.setStrokeWidth(size * 0.16f);
        tp.setStrokeJoin(Paint.Join.ROUND);
        if (label != null) {
            tp.setColor(0xFF4A0A08);
            c.drawText(label, m, ly, tp);
            tp.setStyle(Paint.Style.FILL);
            tp.setColor(0xFFD8281E);
            c.drawText(label, m, ly, tp);
        }
        tp.setStyle(Paint.Style.FILL);
        tp.setLetterSpacing(0f);
        tp.setStrokeJoin(Paint.Join.MITER);

        // LCD box
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF3A4A52);
        rf.set(lcd.left - 6, lcd.top - 6, lcd.right + 6, lcd.bottom + 6);
        c.drawRoundRect(rf, 14, 14, p);
        p.setColor(0xFF16221C);
        c.drawRoundRect(lcd, 10, 10, p);

        float dsize = Math.min(lcd.height() * 0.8f, lcd.width() * 0.8f / 3f);
        tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        tp.setTextAlign(Paint.Align.RIGHT);
        tp.setTextSize(dsize);
        float dy = lcd.centerY() + dsize * 0.34f;
        float dx = lcd.right - lcd.width() * 0.06f;
        tp.setColor(0xFF2B4630);
        c.drawText("88888", dx, dy, tp);
        tp.setColor(0xFFC8F000);
        c.drawText(String.valueOf(score), dx, dy, tp);

        // Best score for the current mode, small under the LCD
        if (state != MENU) {
            tp.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            tp.setTextAlign(Paint.Align.RIGHT);
            tp.setTextSize(lcd.height() * 0.32f);
            tp.setColor(0xFF3A5A78);
            int best = scores.isEmpty() ? 0 : scores.get(0).score;
            c.drawText(MODE_NAMES[mode].toUpperCase(Locale.US) + "  ·  BEST " + Math.max(best, 0),
                    lcd.right, lcd.top - lcd.height() * 0.22f, tp);
        }
    }

    private void drawTitle(Canvas c) {
        float base = H * 0.93f;
        tp.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(titleSize);
        tp.setLetterSpacing(0.18f);
        float x = W / 2f + titleSize * 0.09f;
        tp.setShader(null);
        tp.setStyle(Paint.Style.STROKE);
        tp.setStrokeWidth(titleSize * 0.06f);
        tp.setStrokeJoin(Paint.Join.ROUND);
        tp.setColor(0xFF56708A);
        c.drawText("DACTYL", x + 2, base + 2, tp);
        tp.setStyle(Paint.Style.FILL);
        tp.setShader(silver);
        c.drawText("DACTYL", x, base, tp);
        tp.setShader(null);
        tp.setLetterSpacing(0f);
        tp.setStrokeJoin(Paint.Join.MITER);
    }

    private void drawPanel(Canvas c, float a) {
        float m = W * 0.06f;
        float panelH = gridBottom - gridTop;
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb((int) (150 * a), 10, 50, 100));
        rf.set(m * 0.6f, gridTop - panelH * 0.02f, W - m * 0.6f, gridBottom + panelH * 0.02f);
        c.drawRoundRect(rf, 24, 24, p);
    }

    private void drawButtonBox(Canvas c, RectF b, int fill) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(fill);
        c.drawRoundRect(b, 20, 20, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        p.setColor(0x88FFFFFF);
        c.drawRoundRect(b, 20, 20, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawMenu(Canvas c) {
        drawPanel(c, 1f);
        float m = W * 0.06f;
        float panelH = gridBottom - gridTop;
        tp.setShader(null);
        tp.setStyle(Paint.Style.FILL);
        tp.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(panelH * 0.065f);
        tp.setColor(0xFFFFFFFF);
        c.drawText("Choose a mode", W / 2f, gridTop + panelH * 0.11f, tp);

        int[] fills = {0x55C62828, 0x55F9A825, 0x552E7D32};
        for (int k = 0; k < 3; k++) {
            RectF b = modeBtn[k];
            drawButtonBox(c, b, fills[k]);
            float pad = b.height() * 0.16f;
            tp.setTextAlign(Paint.Align.LEFT);
            tp.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            tp.setTextSize(b.height() * 0.3f);
            tp.setColor(0xFFFFFFFF);
            c.drawText(MODE_NAMES[k], b.left + pad, b.top + b.height() * 0.42f, tp);
            tp.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            float ds = b.height() * 0.17f;
            tp.setTextSize(ds);
            float maxW = b.width() - pad * 2;
            while (tp.measureText(MODE_DESC[k]) > maxW && ds > 8) {
                ds -= 1;
                tp.setTextSize(ds);
            }
            tp.setColor(0xDDFFFFFF);
            c.drawText(MODE_DESC[k], b.left + pad, b.top + b.height() * 0.78f, tp);
            tp.setTextAlign(Paint.Align.RIGHT);
            tp.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            tp.setTextSize(b.height() * 0.2f);
            tp.setColor(0xFFFFE082);
            c.drawText("BEST " + bestScore(k), b.right - pad, b.top + b.height() * 0.4f, tp);
        }

        drawButtonBox(c, nameBtn, 0x33FFFFFF);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tp.setTextSize(nameBtn.height() * 0.42f);
        tp.setColor(0xFFFFFFFF);
        c.drawText("Player: " + name + "   ✎", nameBtn.centerX(), nameBtn.centerY() + nameBtn.height() * 0.15f, tp);

        int games = prefs.getInt("games", 0);
        int total = prefs.getInt("defused", 0);
        int bestRt = prefs.getInt("bestRt", 0);
        String st = games + " games  ·  " + total + " bombs defused"
                + (bestRt > 0 ? String.format(Locale.US, "  ·  fastest %.2f s", bestRt / 1000f) : "");
        tp.setTextSize(panelH * 0.032f);
        tp.setColor(0xCCFFFFFF);
        c.drawText(st, W / 2f, gridTop + panelH * 0.83f, tp);
        tp.setTextAlign(Paint.Align.LEFT);
    }

    private void drawPaused(Canvas c) {
        drawPanel(c, 1f);
        float panelH = gridBottom - gridTop;
        tp.setShader(null);
        tp.setStyle(Paint.Style.FILL);
        tp.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(panelH * 0.09f);
        tp.setColor(0xFFFFFFFF);
        c.drawText("Paused", W / 2f, gridTop + panelH * 0.25f, tp);
        drawButtonBox(c, btnResume, 0x6643A047);
        drawButtonBox(c, btnQuit, 0x44FFFFFF);
        tp.setTextSize(btnResume.height() * 0.38f);
        c.drawText("Resume", btnResume.centerX(), btnResume.centerY() + btnResume.height() * 0.13f, tp);
        c.drawText("Quit to menu", btnQuit.centerX(), btnQuit.centerY() + btnQuit.height() * 0.13f, tp);
        tp.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tp.setTextSize(panelH * 0.035f);
        tp.setColor(0xCCFFFFFF);
        c.drawText(MODE_NAMES[mode] + "  ·  score " + score, W / 2f, gridTop + panelH * 0.85f, tp);
        tp.setTextAlign(Paint.Align.LEFT);
    }

    private void drawCountdown(Canvas c) {
        int n = Math.max(1, (int) Math.ceil(readyT));
        float frac = readyT - (float) Math.floor(readyT);
        if (frac == 0f) frac = 1f;
        float scale = 0.7f + 0.5f * frac;
        int a = (int) (255 * Math.min(1f, frac * 1.6f));
        drawBanner(c, String.valueOf(n), a / 255f * 1f, scale);
        if (state == READY && readyT > 2f && mode != CLASSIC) {
            float panelH = gridBottom - gridTop;
            tp.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setTextSize(panelH * 0.04f);
            tp.setColor(0xFF1A3A5A);
            c.drawText(MODE_DESC[mode], W / 2f, gridTop + panelH * 0.04f, tp);
        }
    }

    private void drawBanner(Canvas c, String s, float a) {
        drawBanner(c, s, a, 1f);
    }

    private void drawBanner(Canvas c, String s, float a, float scale) {
        float panelH = gridBottom - gridTop;
        float size = panelH * 0.22f * scale;
        tp.setShader(null);
        tp.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(size);
        float w = tp.measureText(s);
        if (w > W * 0.9f) {
            size *= W * 0.9f / w;
            tp.setTextSize(size);
        }
        float y = (gridTop + gridBottom) / 2f + size * 0.35f;
        int alpha = (int) (255 * Math.max(0f, Math.min(1f, a)));
        tp.setStyle(Paint.Style.STROKE);
        tp.setStrokeWidth(size * 0.1f);
        tp.setStrokeJoin(Paint.Join.ROUND);
        tp.setColor(Color.argb(alpha, 74, 10, 8));
        c.drawText(s, W / 2f, y, tp);
        tp.setStyle(Paint.Style.FILL);
        tp.setColor(Color.argb(alpha, 255, 214, 64));
        c.drawText(s, W / 2f, y, tp);
        tp.setStrokeJoin(Paint.Join.MITER);
        tp.setTextAlign(Paint.Align.LEFT);
    }

    private void drawScores(Canvas c) {
        float a = Math.min(1f, scoresT / 0.3f);
        float m = W * 0.06f;
        float panelH = gridBottom - gridTop;

        drawPanel(c, a);

        tp.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setStyle(Paint.Style.FILL);
        tp.setShader(null);
        int white = Color.argb((int) (255 * a), 255, 255, 255);

        float hs = panelH * 0.07f;
        tp.setTextSize(hs);
        tp.setColor(white);
        c.drawText(newBest ? "New record!" : "High Scores", m * 1.4f, gridTop + panelH * 0.09f, tp);
        tp.setTextAlign(Paint.Align.RIGHT);
        tp.setTextSize(hs * 0.8f);
        tp.setColor(Color.argb((int) (255 * a), 255, 224, 130));
        c.drawText(String.valueOf(score), W - m * 1.4f, gridTop + panelH * 0.09f, tp);
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setColor(white);
        tp.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tp.setTextSize(hs * 0.5f);
        String sub = MODE_NAMES[mode] + " Mode";
        if (rtN > 0) sub += String.format(Locale.US, "  ·  avg %.2f s  ·  fastest %.2f s", rtSum / rtN, rtBest);
        c.drawText(sub, m * 1.4f, gridTop + panelH * 0.145f, tp);

        float rowH = panelH * 0.066f;
        float y0 = gridTop + panelH * 0.2f;
        float rs = Math.min(rowH * 0.6f, W * 0.04f);
        tp.setTextSize(rs);
        for (int i = 0; i < scores.size() && i < MAX_SCORES; i++) {
            Entry e = scores.get(i);
            float ry = y0 + rowH * (i + 1);
            if (e == newEntry) {
                p.setColor(Color.argb((int) (90 * a), 255, 224, 102));
                rf.set(m * 0.9f, ry - rowH * 0.78f, W - m * 0.9f, ry + rowH * 0.22f);
                c.drawRoundRect(rf, 10, 10, p);
            }
            tp.setTextAlign(Paint.Align.LEFT);
            c.drawText((i + 1) + ".  " + dateFmt.format(new Date(e.time)) + "  " + e.name, m * 1.4f, ry, tp);
            tp.setTextAlign(Paint.Align.RIGHT);
            c.drawText((mode == GOLD ? "Points:" : "Bombs:") + e.score, W - m * 1.4f, ry, tp);
        }

        if (scores.isEmpty()) {
            tp.setTextAlign(Paint.Align.CENTER);
            c.drawText("No scores yet", W / 2f, y0 + rowH * 2, tp);
        }

        float pulse = 0.65f + 0.35f * (float) Math.sin(time * 4f);
        tp.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(panelH * 0.045f);
        tp.setColor(Color.argb((int) (255 * a * pulse), 255, 255, 255));
        c.drawText("Tap to play again  ·  ← for menu", W / 2f, gridBottom - panelH * 0.03f, tp);
    }
}
