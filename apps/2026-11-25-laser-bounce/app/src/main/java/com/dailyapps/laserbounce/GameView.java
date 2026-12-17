package com.dailyapps.laserbounce;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Random;

public class GameView extends View {
    private static final int MENU = 0, PLAY = 1;
    private static final int CAMPAIGN = 0, DAILY = 1, ENDLESS = 2;
    private static final int TOTAL = 100, PER_PAGE = 30, COLS = 5;
    private static final long REVEAL_MS = 750;
    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};

    private static final int BG = 0xFF0B1020;
    private static final int PANEL = 0xFF121A33;
    private static final int GRID = 0xFF222D52;
    private static final int WALL = 0xFF4A5580;
    private static final int BEAM = 0xFFFF3D6E;
    private static final int GOLD = 0xFFFFD34D;
    private static final int GREEN = 0xFF6BFFB0;
    private static final int CYAN = 0xFF58D6FF;
    private static final int MIRROR = 0xFFD6F2FF;
    private static final int MINE = 0xFFFF5A3C;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final SharedPreferences prefs;
    private final Random rnd = new Random();
    private final Sounds sounds = new Sounds();

    private int screen = MENU;
    private int page = 0;
    private int W, H;
    private float u = 1f;

    private int mode = CAMPAIGN;
    private int curNumber;
    private long curSeed;
    private int dailyKey;

    private Level level;
    private int[][] m;
    private int moves, used, hints, stars;
    private boolean solved;
    private long solvedAt;
    private Level.Trace trace;
    private long[][] ringAt;
    private long mineAt;
    private final List<int[]> undo = new ArrayList<int[]>();
    private float bl, bt, cs;
    private int hintX = -1, hintY = -1, hintType;
    private long hintUntil, msgUntil;
    private String msg = "";
    private boolean newBest;

    // long-press removal
    private int pressX = -1, pressY = -1;
    private float downX, downY;
    private boolean longFired;
    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            if (screen != PLAY || solved || level == null || pressX < 0) return;
            if (level.wall[pressY][pressX] || level.mine[pressY][pressX] || level.fixed[pressY][pressX]) return;
            if (m[pressY][pressX] != Level.EMPTY) {
                longFired = true;
                setCell(pressX, pressY, Level.EMPTY);
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                invalidate();
            } else if (!level.target[pressY][pressX]) {
                // hold an empty cell: place the opposite-rotation mirror straight away
                longFired = true;
                if (used >= level.budget) {
                    say("No mirrors left - hold a mirror to remove it", 1800);
                    sounds.play(Sounds.DENY);
                } else {
                    setCell(pressX, pressY, Level.BACK);
                }
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                invalidate();
            }
        }
    };

    private final RectF rBack = new RectF(), rClear = new RectF(), rHint = new RectF(), rUndo = new RectF();
    private final RectF rNext = new RectF(), rMenu = new RectF(), rReplay = new RectF();
    private final RectF rPrev = new RectF(), rNextPage = new RectF();
    private final RectF rDaily = new RectF(), rEndless = new RectF(), rSound = new RectF();
    private final RectF rMusic = new RectF();
    private final MusicPlayer music = new MusicPlayer();
    private boolean musicOn, inFront;

    public GameView(Context c) {
        super(c);
        prefs = c.getSharedPreferences("laserbounce", Context.MODE_PRIVATE);
        sounds.enabled = prefs.getBoolean("sound", true);
        musicOn = prefs.getBoolean("music", true);
        setKeepScreenOn(true);
    }

    public void resume() {
        inFront = true;
        if (musicOn) music.start();
    }

    public void pause() {
        inFront = false;
        music.stop();
    }

    public void release() {
        music.stop();
        sounds.release();
    }

    private int unlocked() {
        return Math.max(1, prefs.getInt("unlocked", 1));
    }

    private int starsOf(int lv) {
        return prefs.getInt("stars_" + lv, 0);
    }

    private static int dateKey(Calendar c) {
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH);
    }

    private static int todayKey() {
        return dateKey(Calendar.getInstance());
    }

    private static int yesterdayKey() {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, -1);
        return dateKey(c);
    }

    private int dailyStreak() {
        int last = prefs.getInt("daily_last", 0);
        if (last != todayKey() && last != yesterdayKey()) return 0;
        return prefs.getInt("daily_streak", 0);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        W = w;
        H = h;
        u = w / 360f;
        layoutPlay();
    }

    private void layoutPlay() {
        rBack.set(10 * u, 14 * u, 70 * u, 58 * u);
        if (level != null) {
            float avail = Math.min(W - 44 * u, H - 100 * u - 130 * u);
            cs = avail / level.n;
            bl = (W - cs * level.n) / 2f + 4 * u;
            bt = 100 * u;
            float by = bt + cs * level.n + 22 * u;
            float bw = (W - 80 * u) / 3f;
            rUndo.set(20 * u, by, 20 * u + bw, by + 52 * u);
            rClear.set(40 * u + bw, by, 40 * u + bw * 2, by + 52 * u);
            rHint.set(60 * u + bw * 2, by, 60 * u + bw * 3, by + 52 * u);
        }
        float pw = 280 * u, ph = 270 * u;
        float px = (W - pw) / 2f, py = (H - ph) / 2f;
        rNext.set(px + 20 * u, py + 140 * u, px + pw - 20 * u, py + 190 * u);
        rReplay.set(px + 20 * u, py + 202 * u, px + pw / 2f - 5 * u, py + 252 * u);
        rMenu.set(px + pw / 2f + 5 * u, py + 202 * u, px + pw - 20 * u, py + 252 * u);
        rPrev.set(20 * u, H - 76 * u, 150 * u, H - 28 * u);
        rNextPage.set(W - 150 * u, H - 76 * u, W - 20 * u, H - 28 * u);
        float mw = (W - 60 * u) / 3f;
        rDaily.set(20 * u, 108 * u, 20 * u + mw * 1.15f, 150 * u);
        rEndless.set(30 * u + mw * 1.15f, 108 * u, 30 * u + mw * 2.3f, 150 * u);
        rSound.set(40 * u + mw * 2.3f, 108 * u, W - 20 * u, 150 * u);
        rMusic.set(W - 50 * u, 14 * u, W - 8 * u, 56 * u);
    }

    public boolean onBack() {
        if (screen == PLAY) {
            toMenu();
            return true;
        }
        return false;
    }

    private void toMenu() {
        if (mode == CAMPAIGN && level != null) page = (level.number - 1) / PER_PAGE;
        screen = MENU;
        invalidate();
    }

    private void startCampaign(int n) {
        mode = CAMPAIGN;
        startLevel(Level.generate(n), n, 0);
    }

    private void startDaily() {
        mode = DAILY;
        dailyKey = todayKey();
        long seed = dailyKey * 1000003L + 17L;
        int number = 40 + (int) ((dailyKey * 37L) % 45);
        startLevel(Level.generate(number, seed), number, seed);
    }

    private void startEndless() {
        mode = ENDLESS;
        int solvedCount = prefs.getInt("endless_count", 0);
        int number = Math.min(100, 12 + solvedCount * 3);
        long seed = rnd.nextLong();
        startLevel(Level.generate(number, seed), number, seed);
    }

    private void replay() {
        if (mode == CAMPAIGN) startCampaign(curNumber);
        else startLevel(Level.generate(curNumber, curSeed), curNumber, curSeed);
    }

    private void startLevel(Level lv, int number, long seed) {
        level = lv;
        curNumber = number;
        curSeed = seed;
        m = new int[level.n][level.n];
        for (int y = 0; y < level.n; y++)
            for (int x = 0; x < level.n; x++)
                if (level.fixed[y][x]) m[y][x] = level.solution[y][x];
        ringAt = new long[level.n][level.n];
        undo.clear();
        moves = 0;
        used = 0;
        hints = 0;
        solved = false;
        newBest = false;
        stars = 0;
        hintX = -1;
        msgUntil = 0;
        mineAt = 0;
        screen = PLAY;
        layoutPlay();
        trace = level.trace(m);
        introduce();
        invalidate();
    }

    private void introduce() {
        boolean newMines = level.mineCount > 0 && !prefs.getBoolean("seen_mines", false);
        boolean newFixed = level.fixedCount > 0 && !prefs.getBoolean("seen_fixed", false);
        if (newMines && newFixed) say("New: red mines block the beam, gold mirrors are fixed", 5000);
        else if (newMines) say("New: red mines destroy the beam - steer around them", 5000);
        else if (newFixed) say("New: gold mirrors are fixed in place", 5000);
        else if (level.doubleCount > 0 && !prefs.getBoolean("seen_double", false))
            say("New: a target marked 2 needs the beam through it twice", 5000);
        else if (mode == CAMPAIGN && level.number == 1) say("Tap to place a mirror (tap again to turn it), hold a mirror to remove", 5000);
        if (level.doubleCount > 0 && !newMines && !newFixed) prefs.edit().putBoolean("seen_double", true).apply();
        if (newMines || newFixed)
            prefs.edit().putBoolean("seen_mines", prefs.getBoolean("seen_mines", false) || newMines)
                    .putBoolean("seen_fixed", prefs.getBoolean("seen_fixed", false) || newFixed).apply();
    }

    private int countUsed() {
        int c = 0;
        for (int y = 0; y < level.n; y++)
            for (int x = 0; x < level.n; x++)
                if (m[y][x] != Level.EMPTY && !level.fixed[y][x]) c++;
        return c;
    }

    private void setCell(int x, int y, int val) {
        int prev = m[y][x];
        if (prev == val) return;
        undo.add(new int[]{x, y, prev});
        m[y][x] = val;
        used = countUsed();
        moves++;
        if (hintX == x && hintY == y) hintX = -1;
        sounds.play(val == Level.EMPTY ? Sounds.REMOVE : Sounds.PLACE);
        retrace();
    }

    private void retrace() {
        Level.Trace old = trace;
        trace = level.trace(m);
        long now = System.currentTimeMillis();
        int fresh = 0;
        for (int y = 0; y < level.n; y++)
            for (int x = 0; x < level.n; x++)
                if (trace.hit[y][x] && (old == null || !old.hit[y][x])) {
                    ringAt[y][x] = now;
                    fresh++;
                }
        if (fresh > 0) sounds.chime(trace.hitCount - 1);
        if (trace.hitMine && (old == null || !old.hitMine || old.mineX != trace.mineX || old.mineY != trace.mineY)) {
            mineAt = now;
            sounds.play(Sounds.MINE);
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            say("Boom - the beam hit a mine", 1800);
        }
        if (!trace.hitMine && trace.hitCount == level.targetCount) win();
    }

    private void win() {
        solved = true;
        solvedAt = System.currentTimeMillis();
        int s;
        if (moves <= level.par + 1) s = 3;
        else if (moves <= level.par * 2 + 2) s = 2;
        else s = 1;
        if (hints > 0 && s > 2) s = 2;
        stars = s;
        SharedPreferences.Editor ed = prefs.edit();
        if (mode == CAMPAIGN) {
            if (s > starsOf(level.number)) {
                ed.putInt("stars_" + level.number, s);
                newBest = starsOf(level.number) > 0;
            }
            if (level.number + 1 > unlocked() && level.number < TOTAL) ed.putInt("unlocked", level.number + 1);
        } else if (mode == DAILY) {
            String k = "daily_" + dailyKey;
            int prev = prefs.getInt(k, 0);
            if (prev == 0) {
                int last = prefs.getInt("daily_last", 0);
                int streak = last == yesterdayKey() ? prefs.getInt("daily_streak", 0) + 1 : (last == dailyKey ? prefs.getInt("daily_streak", 1) : 1);
                ed.putInt("daily_last", dailyKey).putInt("daily_streak", streak);
                if (streak > prefs.getInt("daily_best_streak", 0)) ed.putInt("daily_best_streak", streak);
                ed.putInt("daily_total", prefs.getInt("daily_total", 0) + 1);
            }
            if (s > prev) ed.putInt(k, s);
        } else {
            ed.putInt("endless_count", prefs.getInt("endless_count", 0) + 1);
            ed.putInt("endless_stars", prefs.getInt("endless_stars", 0) + s);
        }
        ed.apply();
        sounds.play(Sounds.WIN);
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    private void say(String s, long ms) {
        msg = s;
        msgUntil = System.currentTimeMillis() + ms;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        float x = e.getX(), y = e.getY();
        if (a == MotionEvent.ACTION_DOWN) {
            downX = x;
            downY = y;
            longFired = false;
            pressX = -1;
            if (screen == PLAY && !solved && level != null) {
                int gx = (int) Math.floor((x - bl) / cs);
                int gy = (int) Math.floor((y - bt) / cs);
                if (gx >= 0 && gy >= 0 && gx < level.n && gy < level.n) {
                    pressX = gx;
                    pressY = gy;
                    postDelayed(longPress, 420);
                }
            }
            return true;
        }
        if (a == MotionEvent.ACTION_MOVE) {
            if (Math.abs(x - downX) > 24 * u || Math.abs(y - downY) > 24 * u) removeCallbacks(longPress);
            return true;
        }
        if (a == MotionEvent.ACTION_CANCEL) {
            removeCallbacks(longPress);
            return true;
        }
        if (a != MotionEvent.ACTION_UP) return true;
        removeCallbacks(longPress);
        if (longFired) {
            longFired = false;
            return true;
        }
        if (screen == MENU) touchMenu(x, y);
        else touchPlay(x, y);
        invalidate();
        return true;
    }

    private float menuGw() {
        float byW = (W - 40 * u - (COLS - 1) * 10 * u) / COLS;
        float byH = (H - 166 * u - 92 * u) / 6f - 10 * u;
        return Math.max(30 * u, Math.min(byW, byH));
    }

    private void menuCell(int i, RectF out) {
        float gw = menuGw();
        float total = COLS * gw + (COLS - 1) * 10 * u;
        int col = i % COLS, row = i / COLS;
        float left = (W - total) / 2f + col * (gw + 10 * u);
        float top = 166 * u + row * (gw + 10 * u);
        out.set(left, top, left + gw, top + gw);
    }

    private int pages() {
        return (TOTAL + PER_PAGE - 1) / PER_PAGE;
    }

    private void touchMenu(float x, float y) {
        if (rDaily.contains(x, y)) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            startDaily();
            return;
        }
        if (rEndless.contains(x, y)) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            startEndless();
            return;
        }
        if (rMusic.contains(x, y)) {
            musicOn = !musicOn;
            prefs.edit().putBoolean("music", musicOn).apply();
            if (musicOn && inFront) music.start();
            else music.stop();
            return;
        }
        if (rSound.contains(x, y)) {
            sounds.enabled = !sounds.enabled;
            prefs.edit().putBoolean("sound", sounds.enabled).apply();
            if (sounds.enabled) sounds.play(Sounds.PLACE);
            return;
        }
        for (int i = 0; i < PER_PAGE; i++) {
            int lv = page * PER_PAGE + i + 1;
            if (lv > TOTAL) break;
            menuCell(i, rect);
            if (rect.contains(x, y)) {
                if (lv <= unlocked()) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    startCampaign(lv);
                } else {
                    sounds.play(Sounds.DENY);
                }
                return;
            }
        }
        if (page > 0 && rPrev.contains(x, y)) page--;
        else if (page + 1 < pages() && rNextPage.contains(x, y)) page++;
    }

    private void touchPlay(float x, float y) {
        if (solved) {
            if (System.currentTimeMillis() - solvedAt < REVEAL_MS) return;
            if (rNext.contains(x, y)) {
                if (mode == CAMPAIGN && level.number < TOTAL) startCampaign(level.number + 1);
                else if (mode == ENDLESS) startEndless();
                else toMenu();
            } else if (rReplay.contains(x, y)) replay();
            else if (rMenu.contains(x, y)) toMenu();
            return;
        }
        if (rBack.contains(x, y)) {
            toMenu();
            return;
        }
        if (rUndo.contains(x, y)) {
            doUndo();
            return;
        }
        if (rClear.contains(x, y)) {
            boolean any = false;
            for (int yy = 0; yy < level.n; yy++)
                for (int xx = 0; xx < level.n; xx++)
                    if (!level.fixed[yy][xx] && m[yy][xx] != Level.EMPTY) {
                        undo.add(new int[]{xx, yy, m[yy][xx]});
                        m[yy][xx] = Level.EMPTY;
                        any = true;
                    }
            if (any) {
                used = 0;
                hintX = -1;
                sounds.play(Sounds.REMOVE);
                retrace();
            }
            return;
        }
        if (rHint.contains(x, y)) {
            giveHint();
            return;
        }
        int gx = (int) Math.floor((x - bl) / cs);
        int gy = (int) Math.floor((y - bt) / cs);
        if (gx < 0 || gy < 0 || gx >= level.n || gy >= level.n) return;
        if (level.wall[gy][gx] || level.mine[gy][gx]) return;
        if (level.target[gy][gx]) {
            say("Mirrors can't go on targets", 1500);
            sounds.play(Sounds.DENY);
            return;
        }
        if (level.fixed[gy][gx]) {
            say("That gold mirror is fixed in place", 1500);
            sounds.play(Sounds.DENY);
            return;
        }
        int cur = m[gy][gx];
        if (cur == Level.EMPTY && used >= level.budget) {
            say("No mirrors left - hold a mirror to remove it", 1800);
            sounds.play(Sounds.DENY);
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            return;
        }
        setCell(gx, gy, (cur + 1) % 3);
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    private void doUndo() {
        if (undo.isEmpty()) {
            say("Nothing to undo", 1000);
            return;
        }
        // steps back one cell at a time (a Clear is undone mirror by mirror)
        int[] u0 = undo.remove(undo.size() - 1);
        m[u0[1]][u0[0]] = u0[2];
        used = countUsed();
        sounds.play(Sounds.REMOVE);
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        retrace();
    }

    private void giveHint() {
        int count = 0;
        for (int y = 0; y < level.n; y++)
            for (int x = 0; x < level.n; x++)
                if (m[y][x] != level.solution[y][x]) count++;
        if (count == 0) return;
        // prefer showing a missing mirror over pointing at an extra one
        int missing = 0;
        for (int y = 0; y < level.n; y++)
            for (int x = 0; x < level.n; x++)
                if (level.solution[y][x] != Level.EMPTY && m[y][x] != level.solution[y][x]) missing++;
        boolean onlyMissing = missing > 0 && used < level.budget;
        int pool = onlyMissing ? missing : count;
        int pick = rnd.nextInt(pool);
        for (int y = 0; y < level.n; y++)
            for (int x = 0; x < level.n; x++) {
                if (m[y][x] == level.solution[y][x]) continue;
                if (onlyMissing && level.solution[y][x] == Level.EMPTY) continue;
                if (pick-- == 0) {
                    hintX = x;
                    hintY = y;
                    hintType = level.solution[y][x];
                }
            }
        hints++;
        hintUntil = System.currentTimeMillis() + 3500;
        say(hintType == Level.EMPTY ? "Hint: the circled mirror isn't needed" : "Hint: the ghost mirror shows one spot", 2500);
    }

    // ---------------------------------------------------------------- drawing

    private Canvas canvas;

    private void text(String s, float x, float y, float size, int color, Paint.Align al, boolean bold) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setTextSize(size);
        p.setTextAlign(al);
        p.setFakeBoldText(bold);
        canvas.drawText(s, x, y, p);
    }

    private void button(RectF r, String label, int fill, int tc) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(fill);
        canvas.drawRoundRect(r, 12 * u, 12 * u, p);
        text(label, r.centerX(), r.centerY() + 6 * u, 16 * u, tc, Paint.Align.CENTER, true);
    }

    private void starsRow(float cx, float y, int n, float size) {
        String full = "★", empty = "☆";
        float step = size * 1.15f;
        for (int i = 0; i < 3; i++) {
            text(i < n ? full : empty, cx + (i - 1) * step, y, size, i < n ? GOLD : 0xFF55608A, Paint.Align.CENTER, false);
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        canvas = c;
        c.drawColor(BG);
        if (screen == MENU) drawMenu();
        else drawPlay();
        postInvalidateOnAnimation();
    }

    private void drawMenu() {
        text("LASER BOUNCE", W / 2f, 50 * u, 32 * u, BEAM, Paint.Align.CENTER, true);
        text("Bend the beam through every target", W / 2f, 74 * u, 14 * u, 0xFFA7B3D9, Paint.Align.CENTER, false);
        int unl = unlocked();
        int total = 0;
        for (int i = 1; i <= TOTAL; i++) total += starsOf(i);
        String stats = "★ " + total + "/" + (TOTAL * 3) + "   Streak " + dailyStreak() + "   Endless " + prefs.getInt("endless_count", 0);
        text(stats, W / 2f, 96 * u, 13 * u, GOLD, Paint.Align.CENTER, false);

        button(rMusic, "♫", 0xFF24315C, musicOn ? 0xFFFFFFFF : 0xFF55608A);
        if (!musicOn) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * u);
            p.setColor(0xFF7C89B5);
            canvas.drawLine(rMusic.left + 10 * u, rMusic.bottom - 10 * u, rMusic.right - 10 * u, rMusic.top + 10 * u, p);
            p.setStyle(Paint.Style.FILL);
        }

        boolean doneToday = prefs.getInt("daily_" + todayKey(), 0) > 0;
        button(rDaily, doneToday ? "Daily ✓" : "Daily", doneToday ? 0xFF1F5A40 : 0xFF6A2440, 0xFFFFFFFF);
        button(rEndless, "Endless", 0xFF24406A, 0xFFFFFFFF);
        button(rSound, sounds.enabled ? "♪ On" : "♪ Off", 0xFF24315C, sounds.enabled ? 0xFFFFFFFF : 0xFF7C89B5);

        float gw = menuGw();
        for (int i = 0; i < PER_PAGE; i++) {
            int lv = page * PER_PAGE + i + 1;
            if (lv > TOTAL) break;
            menuCell(i, rect);
            boolean open = lv <= unl;
            p.setStyle(Paint.Style.FILL);
            p.setColor(open ? (starsOf(lv) > 0 ? 0xFF1E3A5C : 0xFF1B2748) : 0xFF11172B);
            canvas.drawRoundRect(rect, 10 * u, 10 * u, p);
            if (open) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2 * u);
                p.setColor(lv == unl ? BEAM : 0xFF34508A);
                canvas.drawRoundRect(rect, 10 * u, 10 * u, p);
                text(String.valueOf(lv), rect.centerX(), rect.centerY() + 2 * u, Math.min(20 * u, gw * 0.36f), 0xFFFFFFFF, Paint.Align.CENTER, true);
                starsRow(rect.centerX(), rect.bottom - 6 * u, starsOf(lv), Math.min(12 * u, gw * 0.21f));
            } else {
                text("•", rect.centerX(), rect.centerY() + 8 * u, 22 * u, 0xFF2B3558, Paint.Align.CENTER, true);
            }
        }
        if (page > 0) button(rPrev, "< Prev", 0xFF24315C, 0xFFFFFFFF);
        if (page + 1 < pages()) button(rNextPage, "Next >", 0xFF24315C, 0xFFFFFFFF);
        text("Page " + (page + 1) + "/" + pages(), W / 2f, H - 46 * u, 13 * u, 0xFF7C89B5, Paint.Align.CENTER, false);
    }

    private float gx(float g) {
        return bl + (g + 0.5f) * cs;
    }

    private float gy(float g) {
        return bt + (g + 0.5f) * cs;
    }

    private void drawMirror(int type, float cx, float cy, int color, int alpha, boolean glow) {
        float h = cs * 0.36f;
        float x1, y1, x2, y2;
        if (type == Level.SLASH) {
            x1 = cx - h; y1 = cy + h; x2 = cx + h; y2 = cy - h;
        } else {
            x1 = cx - h; y1 = cy - h; x2 = cx + h; y2 = cy + h;
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        if (glow) {
            p.setColor(color);
            p.setAlpha(alpha * 60 / 255);
            p.setStrokeWidth(cs * 0.22f);
            canvas.drawLine(x1, y1, x2, y2, p);
        }
        p.setColor(color);
        p.setAlpha(alpha);
        p.setStrokeWidth(cs * 0.1f);
        canvas.drawLine(x1, y1, x2, y2, p);
        p.setAlpha(255);
    }

    private void drawMine(float cx, float cy, long now, boolean struck) {
        float pulse = 0.5f + 0.5f * (float) Math.sin(now / 180.0);
        float r = cs * 0.2f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(MINE);
        p.setAlpha(struck ? 120 : 40 + (int) (30 * pulse));
        canvas.drawCircle(cx, cy, cs * 0.4f, p);
        p.setAlpha(255);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(cs * 0.06f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xFFB8352A);
        for (int k = 0; k < 8; k++) {
            double ang = k * Math.PI / 4;
            float ix = cx + (float) Math.cos(ang) * r, iy = cy + (float) Math.sin(ang) * r;
            float ox = cx + (float) Math.cos(ang) * r * 1.6f, oy = cy + (float) Math.sin(ang) * r * 1.6f;
            canvas.drawLine(ix, iy, ox, oy, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(struck ? 0xFFFFD0A0 : MINE);
        canvas.drawCircle(cx, cy, r, p);
        p.setColor(0x66FFFFFF);
        canvas.drawCircle(cx - r * 0.35f, cy - r * 0.35f, r * 0.3f, p);
    }

    private String title() {
        if (mode == DAILY) return "Daily " + (dailyKey % 100) + " " + MONTHS[(dailyKey / 100) % 100 - 1];
        if (mode == ENDLESS) return "Endless #" + (prefs.getInt("endless_count", 0) + (solved ? 0 : 1));
        return "Level " + level.number;
    }

    private void drawPlay() {
        long now = System.currentTimeMillis();
        // header
        button(rBack, "←", 0xFF24315C, 0xFFFFFFFF);
        text(title(), W / 2f, 40 * u, 22 * u, 0xFFFFFFFF, Paint.Align.CENTER, true);
        text("Mirrors " + (level.budget - used) + " left", W / 2f, 62 * u, 14 * u, MIRROR, Paint.Align.CENTER, false);
        text("Targets " + trace.hitCount + "/" + level.targetCount, W - 14 * u, 40 * u, 14 * u,
                trace.hitCount == level.targetCount && !trace.hitMine ? GREEN : GOLD, Paint.Align.RIGHT, true);
        text("Moves " + moves + " (par " + level.par + ")", W - 14 * u, 60 * u, 12 * u, 0xFF8E9AC4, Paint.Align.RIGHT, false);
        if (now < msgUntil) text(msg, W / 2f, 86 * u, 13 * u, GOLD, Paint.Align.CENTER, false);

        // board
        float bw = cs * level.n;
        rect.set(bl - 6 * u, bt - 6 * u, bl + bw + 6 * u, bt + bw + 6 * u);
        p.setStyle(Paint.Style.FILL);
        p.setColor(PANEL);
        canvas.drawRoundRect(rect, 12 * u, 12 * u, p);
        if (mineAt > 0 && now - mineAt < 400) {
            p.setColor(MINE);
            p.setAlpha((int) (90 * (1f - (now - mineAt) / 400f)));
            canvas.drawRoundRect(rect, 12 * u, 12 * u, p);
            p.setAlpha(255);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1f * u);
        p.setColor(GRID);
        for (int i = 0; i <= level.n; i++) {
            canvas.drawLine(bl + i * cs, bt, bl + i * cs, bt + bw, p);
            canvas.drawLine(bl, bt + i * cs, bl + bw, bt + i * cs, p);
        }
        // emitter
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFF8A3D);
        rect.set(bl - 16 * u, gy(level.emitRow) - cs * 0.22f, bl, gy(level.emitRow) + cs * 0.22f);
        canvas.drawRoundRect(rect, 4 * u, 4 * u, p);

        // walls, fixed cells, mines and targets
        float pulse = 0.5f + 0.5f * (float) Math.sin(now / 250.0);
        for (int y = 0; y < level.n; y++) {
            for (int x = 0; x < level.n; x++) {
                float cx = gx(x), cy = gy(y);
                if (level.wall[y][x]) {
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(WALL);
                    rect.set(cx - cs * 0.44f, cy - cs * 0.44f, cx + cs * 0.44f, cy + cs * 0.44f);
                    canvas.drawRoundRect(rect, 6 * u, 6 * u, p);
                    p.setColor(0xFF343E66);
                    rect.set(cx - cs * 0.3f, cy - cs * 0.3f, cx + cs * 0.3f, cy + cs * 0.3f);
                    canvas.drawRoundRect(rect, 4 * u, 4 * u, p);
                }
                if (level.fixed[y][x]) {
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(0xFF2A2614);
                    rect.set(cx - cs * 0.46f, cy - cs * 0.46f, cx + cs * 0.46f, cy + cs * 0.46f);
                    canvas.drawRoundRect(rect, 6 * u, 6 * u, p);
                }
                if (level.mine[y][x]) drawMine(cx, cy, now, trace.hitMine && trace.mineX == x && trace.mineY == y);
                if (level.target[y][x]) {
                    boolean lit = trace.hit[y][x];
                    boolean dbl = level.need != null && level.need[y][x] >= 2;
                    boolean half = dbl && !lit && trace.pass != null && trace.pass[y][x] >= 1;
                    float r = cs * (lit ? 0.28f + 0.05f * pulse : 0.26f);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(3 * u);
                    p.setColor(lit ? GREEN : (half ? GOLD : CYAN));
                    canvas.drawCircle(cx, cy, cs * 0.34f, p);
                    if (dbl) {
                        p.setStrokeWidth(2 * u);
                        canvas.drawCircle(cx, cy, cs * 0.42f, p);
                    }
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(lit ? GREEN : (half ? 0xFF8A6D1E : 0xFF1C5A78));
                    canvas.drawCircle(cx, cy, r * 0.7f, p);
                    if (dbl) text(lit ? "2/2" : (half ? "1/2" : "x2"), cx, cy + 4 * u, 10 * u,
                            lit ? 0xFF0B3A24 : 0xFFE6F6FF, Paint.Align.CENTER, true);
                    long ra = ringAt[y][x];
                    if (lit && ra > 0 && now - ra < 600) {
                        float k = (now - ra) / 600f;
                        p.setStyle(Paint.Style.STROKE);
                        p.setStrokeWidth(3 * u * (1f - k) + 1f);
                        p.setColor(GREEN);
                        p.setAlpha((int) (255 * (1f - k)));
                        canvas.drawCircle(cx, cy, cs * (0.34f + 0.5f * k), p);
                        p.setAlpha(255);
                    }
                }
            }
        }

        // beam
        int beamCol = solved ? GREEN : BEAM;
        List<float[]> pts = trace.pts;
        path.reset();
        for (int i = 0; i < pts.size(); i++) {
            float[] q = pts.get(i);
            if (i == 0) path.moveTo(gx(q[0]), gy(q[1]));
            else path.lineTo(gx(q[0]), gy(q[1]));
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(beamCol);
        p.setAlpha(50);
        p.setStrokeWidth(cs * (solved ? 0.44f : 0.34f));
        canvas.drawPath(path, p);
        p.setAlpha(120);
        p.setStrokeWidth(cs * 0.16f);
        canvas.drawPath(path, p);
        p.setColor(solved ? 0xFFE6FFF2 : 0xFFFFE3EA);
        p.setAlpha(255);
        p.setStrokeWidth(cs * 0.06f);
        canvas.drawPath(path, p);

        // pulses travelling along the beam
        float total = 0;
        for (int i = 1; i < pts.size(); i++) {
            float[] a = pts.get(i - 1), b = pts.get(i);
            total += Math.abs(b[0] - a[0]) + Math.abs(b[1] - a[1]);
        }
        if (total > 0) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            long period = solved ? 900 : 2400;
            for (int k = 0; k < 4; k++) {
                float dist = (((now % period) / (float) period) + k / 4f) % 1f * total;
                for (int i = 1; i < pts.size(); i++) {
                    float[] a = pts.get(i - 1), b = pts.get(i);
                    float len = Math.abs(b[0] - a[0]) + Math.abs(b[1] - a[1]);
                    if (dist <= len) {
                        float t = len == 0 ? 0 : dist / len;
                        canvas.drawCircle(gx(a[0] + (b[0] - a[0]) * t), gy(a[1] + (b[1] - a[1]) * t), cs * 0.07f, p);
                        break;
                    }
                    dist -= len;
                }
            }
        }

        // mirrors
        for (int y = 0; y < level.n; y++)
            for (int x = 0; x < level.n; x++)
                if (m[y][x] != Level.EMPTY) {
                    boolean fx = level.fixed[y][x];
                    drawMirror(m[y][x], gx(x), gy(y), fx ? GOLD : MIRROR, 255, true);
                    if (fx) {
                        p.setStyle(Paint.Style.FILL);
                        p.setColor(0xFF8A6A10);
                        canvas.drawCircle(gx(x), gy(y), cs * 0.07f, p);
                    }
                }
        if (hintX >= 0 && hintType != Level.EMPTY && now < hintUntil && ((now / 300) % 2 == 0))
            drawMirror(hintType, gx(hintX), gy(hintY), GOLD, 200, true);
        if (hintX >= 0 && now < hintUntil && hintType == Level.EMPTY) {
            p.setStyle(Paint.Style.STROKE);
            p.setColor(GOLD);
            p.setStrokeWidth(2 * u);
            canvas.drawCircle(gx(hintX), gy(hintY), cs * 0.4f, p);
        }

        // buttons
        button(rUndo, "Undo", undo.isEmpty() ? 0xFF1A2342 : 0xFF24315C, undo.isEmpty() ? 0xFF56628C : 0xFFFFFFFF);
        button(rClear, "Clear", 0xFF24315C, 0xFFFFFFFF);
        button(rHint, "Hint (" + hints + ")", 0xFF4A3A12, GOLD);
        if (rHint.bottom + 30 * u < H)
            text("Tap: / then \\ then empty    Hold: remove", W / 2f, rHint.bottom + 24 * u, 12 * u, 0xFF56628C, Paint.Align.CENTER, false);

        if (solved && now - solvedAt >= REVEAL_MS) drawSolved(now);
    }

    private void drawSolved(long now) {
        float k = Math.min(1f, (now - solvedAt - REVEAL_MS) / 250f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x050812);
        p.setAlpha((int) (204 * k));
        canvas.drawRect(0, 0, W, H, p);
        p.setAlpha(255);
        float pw = 280 * u, ph = 270 * u;
        float px = (W - pw) / 2f, py = (H - ph) / 2f + (1f - k) * 30 * u;
        rect.set(px, py, px + pw, py + ph);
        p.setColor(0xFF16213F);
        canvas.drawRoundRect(rect, 18 * u, 18 * u, p);
        text("SOLVED!", W / 2f, py + 48 * u, 30 * u, GREEN, Paint.Align.CENTER, true);
        starsRow(W / 2f, py + 92 * u, stars, 34 * u);
        text(moves + " moves (par " + level.par + ")" + (hints > 0 ? ", " + hints + " hint" + (hints > 1 ? "s" : "") : ""),
                W / 2f, py + 114 * u, 13 * u, 0xFFA7B3D9, Paint.Align.CENTER, false);
        String sub;
        if (mode == DAILY) sub = "Daily streak: " + dailyStreak() + " day" + (dailyStreak() == 1 ? "" : "s");
        else if (mode == ENDLESS) sub = "Endless puzzles solved: " + prefs.getInt("endless_count", 0);
        else sub = newBest ? "New best for this level!" : "";
        if (sub.length() > 0) text(sub, W / 2f, py + 132 * u, 13 * u, GOLD, Paint.Align.CENTER, false);
        String next;
        if (mode == CAMPAIGN) next = level.number < TOTAL ? "Next level" : "All done!";
        else if (mode == ENDLESS) next = "Next puzzle";
        else next = "Done";
        button(rNext, next, 0xFF1F7A4D, 0xFFFFFFFF);
        button(rReplay, "Replay", 0xFF24315C, 0xFFFFFFFF);
        button(rMenu, "Menu", 0xFF24315C, 0xFFFFFFFF);
    }
}
