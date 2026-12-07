package com.dailyapps.standoff;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.View;

import java.util.Locale;
import java.util.Random;

final class GameView extends View {
    interface Listener { void onExit(); }

    static final int WAIT = 0, COUNT = 1, HOLD = 2, RESULT = 3;
    private static final int[] BEST_OF = {1, 3, 5};
    private static final int[] COL = {0xFF29B6F6, 0xFFF06292}; // 0 = bottom (blue), 1 = top (pink)
    private static final String[] NAME = {"BLUE", "PINK"};

    private final Store store;
    private final Listener listener;
    private final int mode; // 0 duel, 1 solo
    private final int speed;
    private final boolean mind, vibOn, sndOn;
    private final int need;
    private final float dp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF btnNext = new RectF(), btnMenu = new RectF();
    private final Random rnd = new Random();
    private final Buzzer buzzer = new Buzzer();
    private final Vibrator vibrator;

    private int state = WAIT;
    private boolean[] held = new boolean[2];
    private boolean needRelease = true;
    private long countStart, holdStart, resultAt;
    private float curLevel, resultLevel, holdTime;
    private Intensity inten;
    private int[] score = new int[2];
    private int winner = -1;
    private boolean matchOver, newBest;
    private long bestMs;
    private boolean running = true;

    GameView(Context c, Store s, int mode, Listener l) {
        super(c);
        store = s;
        listener = l;
        this.mode = mode;
        speed = s.getInt("speed", 1);
        mind = s.getBool("mind", true);
        vibOn = s.getBool("vib", true);
        sndOn = s.getBool("snd", true);
        need = BEST_OF[Math.max(0, Math.min(2, s.getInt("bestof", 1)))] / 2 + 1;
        dp = c.getResources().getDisplayMetrics().density;
        vibrator = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
        bestMs = s.getLong("soloBest", 0);
        setKeepScreenOn(true);
    }

    void shutdown() {
        running = false;
        stopFeedback();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        shutdown();
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        boolean up = a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL;
        int skip = a == MotionEvent.ACTION_POINTER_UP ? e.getActionIndex() : -1;
        boolean[] h = new boolean[2];
        if (!up) {
            for (int i = 0; i < e.getPointerCount(); i++) {
                if (i == skip) continue;
                int p = (mode == 1 || e.getY(i) >= getHeight() / 2f) ? 0 : 1;
                h[p] = true;
            }
        }
        held = h;
        if ((a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN)
                && state == RESULT && now() - resultAt > 800) {
            int idx = e.getActionIndex();
            float x = e.getX(idx), y = e.getY(idx);
            if (btnNext.contains(x, y)) {
                newRound();
            } else if (btnMenu.contains(x, y)) {
                listener.onExit();
            }
        }
        tick(now());
        invalidate();
        return true;
    }

    private long now() { return System.nanoTime() / 1000000L; }

    // ---------------------------------------------------------------- logic

    private boolean ready(int p) { return held[p] && !needRelease; }

    private void newRound() {
        if (matchOver) {
            score[0] = 0;
            score[1] = 0;
            matchOver = false;
        }
        winner = -1;
        newBest = false;
        state = WAIT;
        needRelease = true;
        curLevel = 0;
    }

    private void tick(long now) {
        if (needRelease && !held[0] && !held[1]) needRelease = false;
        boolean all = ready(0) && (mode == 1 || ready(1));
        switch (state) {
            case WAIT:
                if (all) {
                    state = COUNT;
                    countStart = now;
                    buzz(30);
                }
                break;
            case COUNT:
                if (!all) {
                    state = WAIT;
                } else if (now - countStart >= 3000) {
                    startHold(now);
                } else {
                    int sec = (int) ((now - countStart) / 1000);
                    if (sec != lastCountSec) {
                        lastCountSec = sec;
                        buzz(25);
                    }
                }
                break;
            case HOLD:
                float t = (now - holdStart) / 1000f;
                curLevel = inten.at(t);
                buzzer.level = curLevel;
                boolean l0 = !held[0];
                boolean l1 = mode == 0 && !held[1];
                if (l0 || l1) endRound(now, l0, l1, t);
                break;
            default:
                break;
        }
    }

    private int lastCountSec = -1;

    private void buzz(int ms) {
        if (!vibOn || vibrator == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(ms);
            }
        } catch (Throwable ignored) {
        }
    }

    private void startHold(long now) {
        state = HOLD;
        holdStart = now;
        lastCountSec = -1;
        inten = new Intensity(speed, mind, rnd.nextLong());
        curLevel = inten.at(0);
        if (sndOn) {
            buzzer.level = curLevel;
            buzzer.start();
        }
        startVibration();
    }

    private void startVibration() {
        if (!vibOn || vibrator == null) return;
        try {
            if (!vibrator.hasVibrator()) return;
            int steps = (int) ((inten.dur + 25f) * 10f);
            long[] timings = new long[steps * 2 + 2];
            int[] amps = new int[steps * 2 + 2];
            for (int i = 0; i < steps; i++) {
                float v = inten.at(i * 0.1f);
                long on = Math.round(25 + 75 * v);
                long off = Math.max(1, 100 - on);
                timings[i * 2] = on;
                amps[i * 2] = Math.round(70 + 185 * v);
                timings[i * 2 + 1] = off;
                amps[i * 2 + 1] = 0;
            }
            timings[steps * 2] = 600000;
            amps[steps * 2] = 255;
            timings[steps * 2 + 1] = 1;
            amps[steps * 2 + 1] = 0;
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amps, -1));
            } else {
                vibrator.vibrate(timings, -1);
            }
        } catch (Throwable ignored) {
        }
    }

    private void stopFeedback() {
        buzzer.stop();
        try {
            if (vibrator != null) vibrator.cancel();
        } catch (Throwable ignored) {
        }
    }

    private void endRound(long now, boolean l0, boolean l1, float t) {
        stopFeedback();
        state = RESULT;
        resultAt = now;
        holdTime = t;
        resultLevel = curLevel;
        long ms = (long) (t * 1000);
        store.putInt("rounds", store.getInt("rounds", 0) + 1);
        store.putLong("totalMs", store.getLong("totalMs", 0) + ms);
        if (mode == 0) {
            winner = (l0 && l1) ? -1 : (l0 ? 1 : 0);
            if (winner >= 0) {
                score[winner]++;
                String k = winner == 0 ? "winsBlue" : "winsPink";
                store.putInt(k, store.getInt(k, 0) + 1);
                matchOver = score[winner] >= need;
            }
            if (ms > store.getLong("longestDuel", 0)) store.putLong("longestDuel", ms);
            if (sndOn) {
                Buzzer.beeps(winner < 0 ? new int[]{440, 440} : new int[]{523, 659, 784}, 110);
            }
        } else {
            store.putInt("soloRuns", store.getInt("soloRuns", 0) + 1);
            if (ms > bestMs) {
                newBest = bestMs > 0;
                bestMs = ms;
                store.putLong("soloBest", ms);
            }
            if (sndOn) Buzzer.beeps(new int[]{392, 330, 262}, 120);
        }
        buzz(60);
    }

    // ---------------------------------------------------------------- drawing

    private static int lerp(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8)
                | (int) (ab + (bb - ab) * t);
    }

    private void label(Canvas c, String s, float cx, float cy, float sizeSp, int color, boolean flip,
                       boolean bold) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(sizeSp * dp);
        paint.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        Paint.FontMetrics fm = paint.getFontMetrics();
        c.save();
        if (flip) c.rotate(180, cx, cy);
        c.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2f, paint);
        c.restore();
    }

    private String secs(float t) { return String.format(Locale.US, "%.1f s", t); }

    @Override
    protected void onDraw(Canvas c) {
        long now = now();
        if (running) tick(now);
        int w = getWidth(), h = getHeight();
        float level;
        if (state == HOLD) level = curLevel;
        else if (state == RESULT) level = resultLevel * Math.max(0f, 1f - (now - resultAt) / 1500f);
        else level = 0f;
        c.drawColor(lerp(0xFF0E1224, 0xFF5B0A0A, level));

        c.save();
        if (state == HOLD) {
            float sh = level * level * 9 * dp;
            c.translate((rnd.nextFloat() - 0.5f) * 2 * sh, (rnd.nextFloat() - 0.5f) * 2 * sh);
        }

        int players = mode == 0 ? 2 : 1;
        float r = Math.min(w * 0.34f, h * 0.16f);
        for (int p = 0; p < players; p++) {
            float cx = w / 2f;
            float cy = mode == 1 ? h * 0.62f : (p == 0 ? h * 0.75f : h * 0.25f);
            boolean flip = p == 1;
            boolean hd = held[p] && !needRelease;
            int col = COL[p];
            if (hd && (state == COUNT || state == HOLD)) {
                for (int k = 0; k < 4; k++) {
                    float ph = ((now * (0.0004f + 0.0016f * level)) + k * 0.25f) % 1f;
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(3 * dp);
                    paint.setColor(col);
                    paint.setAlpha((int) (160 * (1f - ph)));
                    c.drawCircle(cx, cy, r * (1f + ph * 0.8f), paint);
                }
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(col);
            paint.setAlpha(state == RESULT ? 50 : (hd ? 235 : 60));
            c.drawCircle(cx, cy, r * (hd ? 1f : 0.92f), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4 * dp);
            paint.setColor(col);
            paint.setAlpha(state == RESULT ? 90 : 255);
            c.drawCircle(cx, cy, r, paint);
            if (state != RESULT) {
                label(c, hd ? "HOLD" : "TOUCH", cx, cy, 22, hd ? 0xFF0E1224 : 0xCCFFFFFF, flip, true);
            }
            if (mode == 0) {
                String sc = NAME[p] + "  " + score[p] + (need > 1 ? "  (first to " + need + ")" : "");
                float sy = flip ? 26 * dp : h - 26 * dp;
                label(c, sc, cx, sy, 14, col, flip, true);
            }
            if (state == WAIT || state == COUNT) {
                String msg;
                if (state == COUNT) msg = "Hold steady...";
                else if (needRelease && (held[0] || held[1])) msg = "Lift your fingers";
                else if (hd) msg = "Ready - waiting for the other";
                else msg = "Put a finger on your pad";
                if (mode == 1) msg = state == COUNT ? "Hold steady..." : (hd ? "Ready" : "Put a finger on the pad");
                float ty = mode == 1 ? h * 0.62f + r + 34 * dp : (flip ? h * 0.405f : h * 0.595f);
                label(c, msg, cx, ty, 15, 0xFFB8C0D8, flip, false);
            }
        }

        // centre band
        float bandY = mode == 0 ? h / 2f : h * 0.2f;
        if (state == WAIT) {
            label(c, mode == 0 ? "VS" : "SOLO ENDURANCE", w / 2f, bandY, mode == 0 ? 22 : 18, 0x99FFFFFF, false, true);
            if (mode == 1 && bestMs > 0) {
                label(c, "Best " + secs(bestMs / 1000f), w / 2f, bandY + 30 * dp, 15, 0xFFB8C0D8, false, false);
            }
        } else if (state == COUNT) {
            int n = 3 - (int) ((now - countStart) / 1000);
            label(c, String.valueOf(Math.max(1, n)), w / 2f, bandY, 56, 0xFFFFFFFF, false, true);
        } else if (state == HOLD) {
            float t = (now - holdStart) / 1000f;
            label(c, secs(t), w / 2f, bandY, 40, 0xFFFFFFFF, false, true);
            // heat bars on both edges
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(lerp(0xFFFFC107, 0xFFFF1744, level));
            float bh = h * level;
            c.drawRect(0, h - bh, 8 * dp, h, paint);
            c.drawRect(w - 8 * dp, h - bh, w, h, paint);
        }
        c.restore();

        if (state == RESULT) drawResult(c, w, h, now);
        if (running) postInvalidateOnAnimation();
    }

    private void drawResult(Canvas c, int w, int h, long now) {
        if (mode == 0) {
            for (int p = 0; p < 2; p++) {
                float cx = w / 2f;
                float cy = p == 0 ? h * 0.75f : h * 0.25f;
                boolean flip = p == 1;
                String big, small;
                int col;
                if (winner < 0) {
                    big = "DRAW";
                    col = 0xFFFFFFFF;
                    small = "You both let go together";
                } else if (winner == p) {
                    big = matchOver ? "MATCH WON" : "YOU WIN";
                    col = 0xFF69F0AE;
                    small = "Held out to " + secs(holdTime);
                } else {
                    big = matchOver ? "MATCH LOST" : "FLINCHED";
                    col = 0xFFFF8A80;
                    small = "You let go first";
                }
                label(c, big, cx, cy, 34, col, flip, true);
                label(c, small, cx, cy + (flip ? -1 : 1) * 40 * dp, 16, 0xFFE0E4F0, flip, false);
            }
        } else {
            label(c, secs(holdTime), w / 2f, h * 0.3f, 52, 0xFFFFFFFF, false, true);
            String line = newBest ? "NEW BEST!" : (holdTime * 1000 >= bestMs ? "First record" : "Best " + secs(bestMs / 1000f));
            label(c, line, w / 2f, h * 0.3f + 56 * dp, 20, newBest ? 0xFFFFD54F : 0xFFB8C0D8, false, true);
        }
        float by = mode == 0 ? h / 2f : h * 0.82f;
        float bw = w * 0.4f, bh = 52 * dp, gap = 10 * dp;
        btnNext.set(w / 2f - gap / 2 - bw, by - bh / 2, w / 2f - gap / 2, by + bh / 2);
        btnMenu.set(w / 2f + gap / 2, by - bh / 2, w / 2f + gap / 2 + bw, by + bh / 2);
        boolean live = now - resultAt > 800;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(live ? 0xFFFFFFFF : 0x66FFFFFF);
        c.drawRoundRect(btnNext, 14 * dp, 14 * dp, paint);
        paint.setColor(live ? 0xFF3A4060 : 0x663A4060);
        c.drawRoundRect(btnMenu, 14 * dp, 14 * dp, paint);
        String nl = mode == 1 ? "Again" : (matchOver ? "New match" : "Next round");
        label(c, nl, btnNext.centerX(), by, 17, 0xFF0E1224, false, true);
        label(c, "Menu", btnMenu.centerX(), by, 17, 0xFFFFFFFF, false, true);
    }
}
