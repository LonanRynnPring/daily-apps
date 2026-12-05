package com.dailyapps.kickback;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Kickback: fire a spinning gun and ride the recoil as far as you can across the desert. */
public class GameView extends View {
    private static final int MENU = 0, PLAY = 1, RESULT = 2;

    // physics, metres and seconds, y up
    private static final float G = 14f;
    private static final float START_X = 0.2f;
    private static final float START_ANG = (float) Math.PI + 0.22f;
    private static final float INTRO = 0.55f;

    // upgrades
    private static final String[] UP_NAMES = {"Bullet Power", "1st Shot Power", "Magazine", "Bounce", "Coin Value", "Crate Ammo"};
    private static final String[] UP_DESC = {"+5% recoil", "+12% first shot", "+1 round", "springier landings", "+10% coins", "+1 per crate"};
    private static final int[] UP_MAX = {20, 15, 8, 10, 15, 4};
    private static final int[] UP_BASE = {60, 40, 150, 80, 100, 180};
    private static final int[] UP_COL = {0xFFF0675A, 0xFF3FBFAE, 0xFFF0AE3A, 0xFF8C7CF2, 0xFFE59A2F, 0xFF62B357};

    // colours
    private static final int INK = 0xFF232838;
    private static final int SAND = 0xFFE2A855;
    private static final int SAND_LIGHT = 0xFFF2CB82;
    private static final int SAND_EDGE = 0xFF6E4B3B;
    private static final int COIN = 0xFFF5B935;
    private static final int RED = 0xFFF05A5A;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path gpath = new Path();
    private final RectF rect = new RectF();
    private final Random rnd = new Random();
    private final SharedPreferences prefs;
    private final Sounds sounds = new Sounds();

    private int W, H;
    private float u = 1f;
    private float basePpm = 30f;
    private LinearGradient sky;

    private int screen = MENU;
    private long lastNanos;
    private float time;

    // world
    private Terrain terrain;
    private int gun;
    private float gx, gy, vx, vy, ang, av;
    private int ammo;
    private boolean first;
    private float contactT = -9, lastShotT = -9, restTime, flashT, introT;
    private boolean intro;
    private float maxX;
    private int collected, runShots;
    private boolean holding;
    private float bestAtStart;

    private final List<float[]> coins = new ArrayList<float[]>();   // x, y, phase
    private final List<float[]> crates = new ArrayList<float[]>();  // x, y, bob
    private final List<float[]> tracers = new ArrayList<float[]>(); // x, y, dx, dy, age
    private final List<float[]> parts = new ArrayList<float[]>();   // x, y, vx, vy, age, life, type, rot
    private final List<Object[]> pops = new ArrayList<Object[]>();  // String, float[]{x, y, age, colour}
    private float nextCoinX, nextCrateX;

    // camera
    private float camX, camB, ppm, shake;

    // result
    private int runDist, runCoins;
    private boolean newBest;
    private float resultT;

    // menu
    private int viewGun;
    private float shownCoins;
    private final RectF rFire = new RectF(), rLeft = new RectF(), rRight = new RectF(), rGunCard = new RectF();
    private final RectF rSound = new RectF(), rBack = new RectF(), rCollect = new RectF();
    private final RectF[] rUp = new RectF[6];
    private final float[] upShake = new float[6];
    private String toast = "";
    private float toastT;

    public GameView(Context c) {
        super(c);
        prefs = c.getSharedPreferences("kickback", Context.MODE_PRIVATE);
        sounds.enabled = prefs.getBoolean("sound", true);
        gun = Math.min(prefs.getInt("gun", 0), Guns.COUNT - 1);
        if (!unlocked(gun)) gun = 0;
        viewGun = gun;
        shownCoins = coins();
        for (int i = 0; i < 6; i++) rUp[i] = new RectF();
        setKeepScreenOn(true);
        newWorld();
    }

    public void release() {
        sounds.release();
    }

    // ------------------------------------------------------------------ saved data

    private int coins() { return prefs.getInt("coins", 0); }
    private int best() { return prefs.getInt("best", 0); }
    private int totalDist() { return prefs.getInt("total", 0); }
    private int level(int i) { return prefs.getInt("up_" + i, 0); }

    private boolean unlocked(int g) {
        return totalDist() >= Guns.UNLOCK[g];
    }

    private int cost(int i) {
        double c = UP_BASE[i] * Math.pow(1.38, level(i));
        return (int) (Math.round(c / 5.0) * 5);
    }

    private int magSize() {
        return Guns.MAG[gun] + level(2) * (gun == 2 ? 3 : 1);
    }

    private int crateAmmo() {
        int n = 2 + level(5);
        return gun == 2 ? n * 3 : n;
    }

    private float coinMul() { return 1f + 0.1f * level(4); }

    private static String fmt(int n) {
        return String.format(Locale.US, "%,d", n);
    }

    // ------------------------------------------------------------------ setup

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        W = w;
        H = h;
        u = w / 360f;
        basePpm = w / 11f;
        sky = new LinearGradient(0, 0, 0, h, new int[]{0xFF7FC4AE, 0xFFB9D49C, 0xFFF0DA9E}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        if (ppm == 0) ppm = basePpm;
        layout();
        snapCamera();
    }

    private void layout() {
        rSound.set(14 * u, 18 * u, 56 * u, 56 * u);
        rBack.set(12 * u, 20 * u, 54 * u, 62 * u);
        rGunCard.set(14 * u, 122 * u, W - 14 * u, 270 * u);
        rLeft.set(18 * u, 150 * u, 62 * u, 220 * u);
        rRight.set(W - 62 * u, 150 * u, W - 18 * u, 220 * u);
        float top = 304 * u;
        float ch = Math.max(56 * u, Math.min(100 * u, (H - top - 150 * u) / 3f - 10 * u));
        float cw = (W - 38 * u) / 2f;
        for (int i = 0; i < 6; i++) {
            int col = i % 2, row = i / 2;
            float l = 14 * u + col * (cw + 10 * u);
            float t = top + row * (ch + 10 * u);
            rUp[i].set(l, t, l + cw, t + ch);
        }
        float by = Math.max(rUp[5].bottom + 16 * u, H - 124 * u);
        rFire.set(W / 2f - 125 * u, by, W / 2f + 125 * u, by + 56 * u);
        float pw = 280 * u, ph = 300 * u;
        float py = (H - ph) / 2f;
        rCollect.set(W / 2f - 100 * u, py + ph - 76 * u, W / 2f + 100 * u, py + ph - 24 * u);
    }

    private void newWorld() {
        terrain = new Terrain(rnd.nextLong());
        gx = START_X;
        gy = Terrain.LEDGE_H + Guns.RADIUS[gun] + 0.02f;
        vx = vy = av = 0;
        ang = START_ANG;
        coins.clear();
        crates.clear();
        tracers.clear();
        parts.clear();
        pops.clear();
        nextCoinX = 10f;
        nextCrateX = 26f;
        maxX = gx;
        snapCamera();
    }

    private void snapCamera() {
        if (W == 0 || terrain == null) return;
        ppm = basePpm;
        camX = gx + 2.5f;
        camB = groundTarget();
    }

    private float groundTarget() {
        return Math.min(terrain.h(camX), terrain.h(gx)) - H * 0.24f / ppm;
    }

    // ------------------------------------------------------------------ run flow

    private void startRun() {
        gun = viewGun;
        prefs.edit().putInt("gun", gun).apply();
        newWorld();
        ammo = magSize();
        first = true;
        collected = 0;
        runShots = 0;
        restTime = 0;
        contactT = time;
        lastShotT = time;
        bestAtStart = best();
        intro = true;
        introT = 0;
        screen = PLAY;
        holding = false;
        ppm = W / 2.4f;
        camX = gx;
        camB = gy - H * 0.55f / ppm;
    }

    private void endRun() {
        runDist = Math.max(0, Math.round(maxX - START_X));
        runCoins = Math.round((runDist * 0.55f + collected * 2) * coinMul());
        newBest = runDist > best();
        SharedPreferences.Editor ed = prefs.edit();
        ed.putInt("coins", coins() + runCoins);
        ed.putInt("total", totalDist() + runDist);
        ed.putInt("runs", prefs.getInt("runs", 0) + 1);
        ed.putInt("shots", prefs.getInt("shots", 0) + runShots);
        if (newBest) ed.putInt("best", runDist);
        int before = 0;
        for (int g = 0; g < Guns.COUNT; g++) if (unlocked(g)) before++;
        ed.apply();
        int after = 0;
        for (int g = 0; g < Guns.COUNT; g++) if (unlocked(g)) after++;
        if (after > before) {
            viewGun = after - 1;
            toast("New gun unlocked: " + Guns.NAMES[after - 1] + "!");
        }
        screen = RESULT;
        resultT = 0;
        holding = false;
        sounds.play(newBest ? Sounds.BEST : Sounds.TICK);
    }

    private void collect() {
        sounds.play(Sounds.COIN);
        screen = MENU;
        newWorld();
    }

    private void toast(String s) {
        toast = s;
        toastT = 3.2f;
    }

    private void fire() {
        if (ammo <= 0) {
            sounds.play(Sounds.CLICK);
            return;
        }
        if (time - lastShotT < Guns.DELAY[gun] && !first) return;
        ammo--;
        runShots++;
        float bx = (float) Math.cos(ang), by = (float) Math.sin(ang);
        float mul = 1f + 0.05f * level(0);
        if (first) mul *= 1.5f + 0.12f * level(1);
        float dv = Guns.RECOIL[gun] * mul;
        vx -= bx * dv;
        vy -= by * dv;
        av -= Guns.KICK[gun] * (first ? 1.15f : 1f);
        if (av < -26) av = -26;
        if (av > 26) av = 26;
        float sp = (float) Math.hypot(vx, vy);
        if (sp > 48) {
            vx *= 48 / sp;
            vy *= 48 / sp;
        }
        // muzzle position: along the barrel, then towards the top of the slide (away from the grip)
        float gxDir = -by, gyDir = bx;
        float mx = gx + bx * Guns.MUZZLE[gun] + gxDir * Guns.MUZZLE_Y[gun];
        float my = gy + by * Guns.MUZZLE[gun] + gyDir * Guns.MUZZLE_Y[gun];
        int pel = Guns.PELLETS[gun];
        for (int i = 0; i < pel; i++) {
            float spread = pel > 1 ? (i - (pel - 1) / 2f) * 0.07f + (rnd.nextFloat() - 0.5f) * 0.04f : 0f;
            float a = ang + spread;
            tracers.add(new float[]{mx, my, (float) Math.cos(a), (float) Math.sin(a), 0f});
        }
        // ejected shell
        parts.add(new float[]{gx, gy, -gxDir * 2.5f + vx * 0.5f + (rnd.nextFloat() - 0.5f), -gyDir * 2.5f + vy * 0.5f + 1.5f, 0, 1.6f, 0, rnd.nextFloat() * 6f});
        // muzzle smoke
        for (int i = 0; i < 3; i++)
            parts.add(new float[]{mx, my, bx * (1 + rnd.nextFloat() * 2) + vx * 0.3f, by * (1 + rnd.nextFloat() * 2) + vy * 0.3f, 0, 0.6f, 3, 0});
        flashT = 0.07f;
        shake = Math.min(0.5f, shake + dv * 0.012f);
        lastShotT = time;
        first = false;
        restTime = 0;
        sounds.shot(gun);
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    // ------------------------------------------------------------------ simulation

    private void update(float dt) {
        time += dt;
        if (toastT > 0) toastT -= dt;
        for (int i = 0; i < 6; i++) if (upShake[i] > 0) upShake[i] -= dt;
        shownCoins += (coins() - shownCoins) * Math.min(1f, dt * 5f);
        if (Math.abs(coins() - shownCoins) < 0.5f) shownCoins = coins();
        if (screen == RESULT) resultT += dt;
        if (screen != PLAY) {
            updateEffects(dt);
            idleCamera(dt);
            return;
        }
        if (intro) {
            introT += dt;
            camX = gx;
            camB = gy - H * 0.55f / ppm;
            if (introT >= INTRO) {
                intro = false;
                fire();
            }
            updateEffects(dt);
            return;
        }
        if (holding && Guns.AUTO[gun] && ammo > 0 && time - lastShotT >= Guns.DELAY[gun]) fire();
        if (flashT > 0) flashT -= dt;
        int steps = Math.max(1, (int) Math.ceil(dt / 0.006f));
        float h = dt / steps;
        for (int i = 0; i < steps; i++) step(h);
        if (gx > maxX) maxX = gx;
        spawn();
        pickups();
        updateEffects(dt);
        boolean grounded = time - contactT < 0.12f;
        float sp = (float) Math.hypot(vx, vy);
        if (grounded && sp < 0.7f) restTime += dt;
        else restTime = 0;
        if (restTime > 0.8f && (ammo == 0 || time - lastShotT > 6f)) endRun();
        camera(dt);
    }

    private void step(float h) {
        float r = Guns.RADIUS[gun];
        vy -= G * h;
        float drag = (float) Math.exp(-0.05f * h);
        vx *= drag;
        vy *= drag;
        av *= (float) Math.exp(-0.45f * h);
        gx += vx * h;
        gy += vy * h;
        ang += av * h;
        if (gx < Terrain.LEFT_WALL + r) {
            gx = Terrain.LEFT_WALL + r;
            if (vx < 0) vx = -vx * 0.4f;
        }
        // cliff face below the ledge
        if (gy < Terrain.LEDGE_H - r * 0.4f && gx < Terrain.LEDGE_END + r && gx > Terrain.LEDGE_END - 1.5f) {
            gx = Terrain.LEDGE_END + r;
            if (vx < 0) vx = -vx * 0.3f;
        }
        float gh = terrain.h(gx);
        if (gy - r < gh) {
            float s = terrain.slope(gx);
            float len = (float) Math.sqrt(1 + s * s);
            float nx = -s / len, ny = 1 / len;
            gy = gh + r;
            float vn = vx * nx + vy * ny;
            float tx = ny, ty = -nx;
            float vt = vx * tx + vy * ty;
            if (vn < 0) {
                float impact = -vn;
                float rest = impact > 1.2f ? 0.28f + 0.035f * level(3) : 0f;
                vn = -vn * rest;
                if (impact > 3.5f && time - contactT > 0.15f) landingFx(impact);
                // tumbling: a hard landing knocks the spin around
                av += vt * 0.35f * (rnd.nextFloat() + 0.3f);
            }
            float fric = 3.2f - 0.18f * level(3);
            vt *= (float) Math.exp(-fric * h);
            vx = vt * tx + vn * nx;
            vy = vt * ty + vn * ny;
            // settle onto a side, barrel along the slope
            float slopeAng = (float) Math.atan(s);
            float d1 = wrap(slopeAng - ang), d2 = wrap(slopeAng + (float) Math.PI - ang);
            float d = Math.abs(d1) < Math.abs(d2) ? d1 : d2;
            av += (d * 30f - av * 5f) * h;
            contactT = time;
        }
    }

    private static float wrap(float a) {
        while (a > Math.PI) a -= 2 * Math.PI;
        while (a < -Math.PI) a += 2 * Math.PI;
        return a;
    }

    private void landingFx(float impact) {
        sounds.play(Sounds.THUD);
        shake = Math.min(0.6f, shake + impact * 0.03f);
        int n = Math.min(14, (int) (impact * 1.5f));
        for (int i = 0; i < n; i++) {
            float a = (float) (Math.PI * (0.15 + 0.7 * rnd.nextFloat()));
            float s = 1 + rnd.nextFloat() * impact * 0.35f;
            parts.add(new float[]{gx + (rnd.nextFloat() - 0.5f) * 0.5f, gy - Guns.RADIUS[gun] * 0.8f, (float) Math.cos(a) * s, (float) Math.sin(a) * s, 0, 0.5f + rnd.nextFloat() * 0.4f, 1, 0});
        }
        if (impact > 7f) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    private void spawn() {
        float ahead = camX + 45f;
        while (nextCoinX < ahead) {
            int n = 5 + rnd.nextInt(4);
            float lift = Math.min(7f, nextCoinX / 50f);
            float base = terrain.h(nextCoinX) + 2.2f + rnd.nextFloat() * 6f + lift;
            boolean arc = rnd.nextBoolean();
            for (int i = 0; i < n; i++) {
                float x = nextCoinX + i * 0.9f;
                float y = arc ? base + (float) Math.sin(Math.PI * i / (n - 1)) * 1.4f : base + i * 0.35f;
                y = Math.max(y, terrain.h(x) + 1.2f);
                coins.add(new float[]{x, y, rnd.nextFloat() * 6f});
            }
            nextCoinX += n * 0.9f + 8f + rnd.nextFloat() * 14f;
        }
        while (nextCrateX < ahead) {
            float y = terrain.h(nextCrateX) + 3f + rnd.nextFloat() * 6f + Math.min(5f, nextCrateX / 70f);
            crates.add(new float[]{nextCrateX, y, rnd.nextFloat() * 6f});
            nextCrateX += 38f + rnd.nextFloat() * 34f;
        }
        float behind = camX - 35f;
        for (Iterator<float[]> it = coins.iterator(); it.hasNext(); ) if (it.next()[0] < behind) it.remove();
        for (Iterator<float[]> it = crates.iterator(); it.hasNext(); ) if (it.next()[0] < behind) it.remove();
    }

    private void pickups() {
        float r = Guns.RADIUS[gun] + 0.35f;
        for (Iterator<float[]> it = coins.iterator(); it.hasNext(); ) {
            float[] c = it.next();
            float dx = c[0] - gx, dy = c[1] - gy;
            if (dx * dx + dy * dy < r * r) {
                it.remove();
                collected++;
                sounds.play(Sounds.COIN);
                for (int i = 0; i < 5; i++)
                    parts.add(new float[]{c[0], c[1], (rnd.nextFloat() - 0.5f) * 4, (rnd.nextFloat() - 0.2f) * 4, 0, 0.4f, 2, 0});
            }
        }
        float r2 = Guns.RADIUS[gun] + 0.5f;
        for (Iterator<float[]> it = crates.iterator(); it.hasNext(); ) {
            float[] c = it.next();
            float dx = c[0] - gx, dy = c[1] - gy;
            if (dx * dx + dy * dy < r2 * r2) {
                it.remove();
                int add = crateAmmo();
                ammo += add;
                sounds.play(Sounds.RELOAD);
                pops.add(new Object[]{"+" + add + " AMMO", new float[]{c[0], c[1] + 0.6f, 0f, 0xFFFFE27A}});
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            }
        }
    }

    private void updateEffects(float dt) {
        if (shake > 0) shake = Math.max(0, shake - dt * 1.8f);
        for (Iterator<float[]> it = tracers.iterator(); it.hasNext(); ) {
            float[] t = it.next();
            t[4] += dt;
            if (t[4] > 0.5f) it.remove();
        }
        for (Iterator<float[]> it = parts.iterator(); it.hasNext(); ) {
            float[] q = it.next();
            q[4] += dt;
            if (q[4] > q[5]) {
                it.remove();
                continue;
            }
            int type = (int) q[6];
            float grav = type == 3 ? -1.5f : (type == 2 ? 6f : G);
            q[3] -= grav * dt;
            if (type == 3) {
                q[2] *= 1 - dt * 3;
                q[3] *= 1 - dt * 3;
            }
            q[0] += q[2] * dt;
            q[1] += q[3] * dt;
            q[7] += dt * 12;
            if (type == 0 && terrain != null) {
                float h = terrain.h(q[0]);
                if (q[1] < h + 0.03f) {
                    q[1] = h + 0.03f;
                    q[3] = Math.abs(q[3]) * 0.35f;
                    q[2] *= 0.5f;
                }
            }
        }
        for (Iterator<Object[]> it = pops.iterator(); it.hasNext(); ) {
            float[] f = (float[]) it.next()[1];
            f[2] += dt;
            f[1] += dt * 0.9f;
            if (f[2] > 1.3f) it.remove();
        }
    }

    private void camera(float dt) {
        float target = basePpm;
        float gg = terrain.h(gx);
        float alt = gy - gg;
        float needH = (alt + 5f) / 0.6f;
        if (needH * basePpm > H) target = H / needH;
        float rate = target < ppm ? 3f : 1.5f;
        ppm += (target - ppm) * Math.min(1f, dt * rate);
        float tx = gx + Math.max(-1f, Math.min(4f, vx * 0.18f)) + 1.2f;
        camX += (tx - camX) * Math.min(1f, dt * 5f);
        float tb = Math.min(terrain.h(camX), gg) - H * 0.24f / ppm;
        // keep the gun on screen vertically even when the ground target lags
        float gunTop = gy + 1.5f;
        float viewH = H / ppm;
        if (gunTop > tb + viewH) tb = gunTop - viewH;
        camB += (tb - camB) * Math.min(1f, dt * 4f);
    }

    private void idleCamera(float dt) {
        if (screen == MENU) {
            float target = basePpm;
            ppm += (target - ppm) * Math.min(1f, dt * 3f);
            float tx = gx + 2.5f;
            camX += (tx - camX) * Math.min(1f, dt * 3f);
            float tb = groundTarget();
            camB += (tb - camB) * Math.min(1f, dt * 3f);
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        int idx = e.getActionIndex();
        float x = e.getX(idx), y = e.getY(idx);
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
            if (screen == PLAY) {
                if (a == MotionEvent.ACTION_DOWN && rBack.contains(x, y)) {
                    endRun();
                    return true;
                }
                holding = true;
                if (!intro) fire();
            }
            return true;
        }
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            holding = false;
            if (a == MotionEvent.ACTION_UP) {
                if (screen == MENU) touchMenu(x, y);
                else if (screen == RESULT && resultT > 0.6f && rCollect.contains(x, y)) collect();
            }
            return true;
        }
        if (a == MotionEvent.ACTION_POINTER_UP) {
            if (e.getPointerCount() <= 1) holding = false;
        }
        return true;
    }

    private void touchMenu(float x, float y) {
        if (rFire.contains(x, y)) {
            if (!unlocked(viewGun)) {
                toast("Fly " + fmt(Guns.UNLOCK[viewGun] - totalDist()) + "m more in total to unlock this gun");
                sounds.play(Sounds.CLICK);
                return;
            }
            startRun();
            return;
        }
        if (rSound.contains(x, y)) {
            sounds.enabled = !sounds.enabled;
            prefs.edit().putBoolean("sound", sounds.enabled).apply();
            if (sounds.enabled) sounds.play(Sounds.COIN);
            return;
        }
        if (rLeft.contains(x, y)) {
            viewGun = (viewGun + Guns.COUNT - 1) % Guns.COUNT;
            selectViewed();
            return;
        }
        if (rRight.contains(x, y)) {
            viewGun = (viewGun + 1) % Guns.COUNT;
            selectViewed();
            return;
        }
        for (int i = 0; i < 6; i++) {
            if (rUp[i].contains(x, y)) {
                buy(i);
                return;
            }
        }
    }

    private void selectViewed() {
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if (unlocked(viewGun)) {
            gun = viewGun;
            prefs.edit().putInt("gun", gun).apply();
            gy = Terrain.LEDGE_H + Guns.RADIUS[gun] + 0.02f;
        }
    }

    private void buy(int i) {
        if (level(i) >= UP_MAX[i]) {
            toast(UP_NAMES[i] + " is maxed out");
            return;
        }
        int c = cost(i);
        if (coins() < c) {
            upShake[i] = 0.3f;
            sounds.play(Sounds.CLICK);
            toast("Need " + fmt(c - coins()) + " more coins");
            return;
        }
        prefs.edit().putInt("coins", coins() - c).putInt("up_" + i, level(i) + 1).apply();
        sounds.play(Sounds.BUY);
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    public boolean onBack() {
        if (screen == PLAY) {
            endRun();
            return true;
        }
        if (screen == RESULT) {
            if (resultT > 0.6f) collect();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ drawing helpers

    private float sx(float wx) {
        return W / 2f + (wx - camX) * ppm;
    }

    private float sy(float wy) {
        return H - (wy - camB) * ppm;
    }

    private float wxAt(float screenX) {
        return camX + (screenX - W / 2f) / ppm;
    }

    private void text(Canvas c, String s, float x, float y, float size, int color, Paint.Align al) {
        p.setStyle(Paint.Style.FILL);
        p.setTextSize(size);
        p.setTextAlign(al);
        p.setFakeBoldText(true);
        p.setColor(color);
        c.drawText(s, x, y, p);
    }

    private void shadowText(Canvas c, String s, float x, float y, float size, int color, Paint.Align al) {
        text(c, s, x + 2 * u, y + 2.5f * u, size, 0x99232838, al);
        text(c, s, x, y, size, color, al);
    }

    private void pill(Canvas c, RectF r, int fill, int border) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(fill);
        float rad = r.height() / 2f;
        c.drawRoundRect(r, rad, rad, p);
        if (border != 0) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * u);
            p.setColor(border);
            c.drawRoundRect(r, rad, rad, p);
        }
    }

    private void coinIcon(Canvas c, float x, float y, float r) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFC9861C);
        c.drawCircle(x, y, r, p);
        p.setColor(COIN);
        c.drawCircle(x, y, r * 0.82f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(r * 0.14f);
        p.setColor(0xFFD9951F);
        c.drawCircle(x, y, r * 0.5f, p);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0.016f : Math.min(0.05f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        update(dt);

        drawWorld(c);
        if (screen == PLAY) drawHud(c);
        else if (screen == MENU) drawMenu(c);
        else drawResult(c);
        if (toastT > 0) drawToast(c);
        postInvalidateOnAnimation();
    }

    private void drawWorld(Canvas c) {
        p.setShader(sky);
        p.setStyle(Paint.Style.FILL);
        c.drawRect(0, 0, W, H, p);
        p.setShader(null);
        // sun haze
        p.setColor(0x33FFF6C8);
        c.drawCircle(W * 0.78f, H * 0.16f, 70 * u, p);
        p.setColor(0x22FFF6C8);
        c.drawCircle(W * 0.78f, H * 0.16f, 120 * u, p);
        drawWind(c);
        float groundCenter = sy(terrain.h(camX));
        drawMountains(c, groundCenter);
        drawMesas(c, groundCenter, 0.22f, 0.55f, 0xFFEBD9AA, 0xFFD9C08E, 101);
        drawMesas(c, groundCenter, 0.45f, 0.8f, 0xFFF3D7A3, 0xFFCDA372, 202);

        c.save();
        if (shake > 0) c.translate((rnd.nextFloat() - 0.5f) * shake * 18 * u, (rnd.nextFloat() - 0.5f) * shake * 18 * u);
        drawGround(c);
        drawMarkers(c);
        drawPickups(c);
        drawTracers(c);
        drawParticles(c, false);
        drawGun(c);
        drawParticles(c, true);
        drawPops(c);
        c.restore();
    }

    private void drawWind(Canvas c) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 7; i++) {
            float sp = 30 + Terrain.hash(i, 5) * 50;
            float yy = H * (0.08f + 0.5f * Terrain.hash(i, 6));
            float len = (60 + Terrain.hash(i, 7) * 120) * u;
            float span = W + len * 2;
            float xx = W + len - ((time * sp * u + camX * ppm * 0.1f + Terrain.hash(i, 8) * span) % span);
            p.setStrokeWidth((2 + Terrain.hash(i, 9) * 2) * u);
            p.setColor(0x30FFFFFF);
            c.drawLine(xx, yy, xx + len, yy - len * 0.12f, p);
        }
    }

    private static float tri(float t) {
        float f = t - (float) Math.floor(t);
        return 1f - Math.abs(f * 2f - 1f);
    }

    private void drawMountains(Canvas c, float groundCenter) {
        float horizon = H * 0.58f + (groundCenter - H * 0.76f) * 0.25f;
        path.reset();
        path.moveTo(0, H);
        float step = 10 * u;
        for (float x = 0; x <= W + step; x += step) {
            float t = (x - W / 2f) / basePpm / 6f + camX * 0.012f;
            float hh = tri(t * 0.55f) * 0.65f + tri(t * 1.3f + 0.37f) * 0.25f + tri(t * 0.21f + 0.8f) * 0.35f;
            path.lineTo(x, horizon - hh * H * 0.17f);
        }
        path.lineTo(W, H);
        path.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFB3B88F);
        c.drawPath(path, p);
    }

    private void drawMesas(Canvas c, float groundCenter, float par, float scale, int fill, int edge, int salt) {
        float lpp = ppm * scale;
        float layerCam = camX * par;
        float base = groundCenter + 0.6f * lpp + (1f - scale) * 30 * u;
        float spacing = 9f;
        int k0 = (int) Math.floor((layerCam - W / 2f / lpp) / spacing) - 2;
        int k1 = (int) Math.ceil((layerCam + W / 2f / lpp) / spacing) + 1;
        for (int k = k0; k <= k1; k++) {
            if (Terrain.hash(k, salt) < 0.3f) continue;
            float w = 4f + Terrain.hash(k, salt + 1) * 6f;
            float hgt = 2.2f + Terrain.hash(k, salt + 2) * 3.4f;
            float mx = k * spacing + Terrain.hash(k, salt + 3) * 3f;
            float l = W / 2f + (mx - layerCam) * lpp;
            float ww = w * lpp, hh = hgt * lpp;
            float b = base;
            path.reset();
            path.moveTo(l, b);
            path.lineTo(l + ww * 0.08f, b - hh * 0.5f);
            path.lineTo(l + ww * 0.03f, b - hh * 0.62f);
            path.lineTo(l + ww * 0.1f, b - hh * 0.85f);
            path.lineTo(l + ww * 0.06f, b - hh);
            path.lineTo(l + ww * 0.92f, b - hh);
            path.lineTo(l + ww * 0.97f, b - hh * 0.8f);
            path.lineTo(l + ww * 0.9f, b - hh * 0.6f);
            path.lineTo(l + ww * 0.95f, b - hh * 0.45f);
            path.lineTo(l + ww, b);
            path.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(fill);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * u);
            p.setColor(edge);
            c.drawPath(path, p);
            // lip and a few blocks
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x40FFFFFF);
            c.drawRect(l + ww * 0.07f, b - hh, l + ww * 0.92f, b - hh + hh * 0.1f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.6f * u);
            p.setColor(edge);
            for (int j = 0; j < 4; j++) {
                float fx = l + ww * (0.15f + 0.7f * Terrain.hash(k * 7 + j, salt + 4));
                float fy = b - hh * (0.2f + 0.65f * Terrain.hash(k * 7 + j, salt + 5));
                float bw = lpp * (0.25f + 0.3f * Terrain.hash(k * 7 + j, salt + 6));
                rect.set(fx, fy, fx + bw, fy + bw * 0.6f);
                c.drawRoundRect(rect, bw * 0.25f, bw * 0.25f, p);
            }
        }
    }

    private void drawGround(Canvas c) {
        float step = 5 * u;
        gpath.reset();
        gpath.moveTo(-10, H + ppm + 20);
        float lastX = wxAt(-10);
        boolean crossed = lastX >= Terrain.LEDGE_END;
        for (float x = -10; x <= W + step + 10; x += step) {
            float wx = wxAt(x);
            if (!crossed && wx >= Terrain.LEDGE_END) {
                float ex = sx(Terrain.LEDGE_END);
                gpath.lineTo(ex, sy(Terrain.LEDGE_H));
                gpath.lineTo(ex, sy(terrain.h(Terrain.LEDGE_END + 0.001f)));
                crossed = true;
            }
            gpath.lineTo(x, sy(terrain.h(wx)));
        }
        gpath.lineTo(W + 20, H + ppm + 20);
        gpath.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(SAND);
        c.drawPath(gpath, p);
        // lighter band just under the surface
        c.save();
        c.clipPath(gpath);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(0.9f * ppm);
        p.setColor(SAND_LIGHT);
        c.drawPath(gpath, p);
        // speckles
        p.setStyle(Paint.Style.FILL);
        float w0 = wxAt(0) - 1, w1 = wxAt(W) + 1;
        for (int i = (int) Math.floor(w0 / 0.45f); i <= (int) Math.ceil(w1 / 0.45f); i++) {
            float wx = i * 0.45f;
            float hsh = Terrain.hash(i, 31);
            float depth = 0.7f + Terrain.hash(i, 32) * 2.6f;
            float yy = sy(terrain.h(wx) - depth);
            p.setColor(0x55A8642A);
            c.drawCircle(sx(wx), yy, (0.05f + hsh * 0.06f) * ppm, p);
        }
        c.restore();
        // outline
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, 0.08f * ppm));
        p.setColor(SAND_EDGE);
        c.drawPath(gpath, p);
        // pebbles along the edge
        p.setStyle(Paint.Style.FILL);
        for (int i = (int) Math.floor(w0 / 0.6f); i <= (int) Math.ceil(w1 / 0.6f); i++) {
            float hsh = Terrain.hash(i, 41);
            if (hsh < 0.55f) continue;
            float wx = i * 0.6f + Terrain.hash(i, 42) * 0.3f;
            float yy = sy(terrain.h(wx) - 0.12f - Terrain.hash(i, 43) * 0.12f);
            float rr = (0.06f + Terrain.hash(i, 44) * 0.08f) * ppm;
            p.setColor(0xFF7E5B47);
            rect.set(sx(wx) - rr, yy - rr * 0.7f, sx(wx) + rr, yy + rr * 0.7f);
            c.drawRoundRect(rect, rr * 0.5f, rr * 0.5f, p);
        }
        // ledge stone blocks
        if (sx(Terrain.LEDGE_END) > 0) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * u);
            p.setColor(0xFFB57A45);
            for (int j = 0; j < 5; j++) {
                float bx = -3.6f + j * 0.95f + Terrain.hash(j, 51) * 0.3f;
                float by = 0.6f + Terrain.hash(j, 52) * 1.8f;
                float bw = 0.4f + Terrain.hash(j, 53) * 0.35f;
                rect.set(sx(bx), sy(by + bw * 0.55f), sx(bx + bw), sy(by));
                c.drawRoundRect(rect, 0.12f * ppm, 0.12f * ppm, p);
            }
        }
    }

    private void drawMarkers(Canvas c) {
        float w0 = wxAt(0) - 2, w1 = wxAt(W) + 2;
        int step = 25;
        for (int m = Math.max(step, (int) Math.floor((w0 - START_X) / step) * step); m <= w1 - START_X; m += step) {
            float wx = START_X + m;
            float base = terrain.h(wx);
            float top = base + 1.3f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, 0.07f * ppm));
            p.setColor(0xFF8A6447);
            c.drawLine(sx(wx), sy(base), sx(wx), sy(top), p);
            rect.set(sx(wx) - 0.42f * ppm, sy(top + 0.25f), sx(wx) + 0.42f * ppm, sy(top - 0.15f));
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFF7EBD0);
            c.drawRoundRect(rect, 0.08f * ppm, 0.08f * ppm, p);
            text(c, m + "m", sx(wx), sy(top - 0.04f), 0.26f * ppm, 0xFF6E4B3B, Paint.Align.CENTER);
        }
        // best distance flag
        int b = screen == PLAY ? (int) bestAtStart : best();
        if (b > 0) {
            float wx = START_X + b;
            if (wx > w0 && wx < w1) {
                float base = terrain.h(wx);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(2f, 0.06f * ppm));
                p.setColor(0xFF4A3A33);
                c.drawLine(sx(wx), sy(base), sx(wx), sy(base + 2f), p);
                path.reset();
                path.moveTo(sx(wx), sy(base + 2f));
                path.lineTo(sx(wx + 0.7f), sy(base + 1.75f));
                path.lineTo(sx(wx), sy(base + 1.5f));
                path.close();
                p.setStyle(Paint.Style.FILL);
                p.setColor(RED);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.5f * u);
                p.setColor(0x66FFFFFF);
                for (float yy = sy(base + 2.2f); yy > -10; yy -= 0.5f * ppm)
                    c.drawLine(sx(wx), yy, sx(wx), yy - 0.25f * ppm, p);
                text(c, "BEST", sx(wx) + 0.1f * ppm, sy(base + 2.25f), 0.28f * ppm, 0xFF4A3A33, Paint.Align.LEFT);
            }
        }
    }

    private void drawPickups(Canvas c) {
        for (float[] k : coins) {
            float x = sx(k[0]), y = sy(k[1] + 0.08f * (float) Math.sin(time * 3 + k[2]));
            if (x < -30 || x > W + 30) continue;
            float r = 0.26f * ppm;
            float squash = Math.abs((float) Math.cos(time * 3.2f + k[2]));
            c.save();
            c.scale(Math.max(0.15f, squash), 1f, x, y);
            coinIcon(c, x, y, r);
            c.restore();
        }
        for (float[] k : crates) {
            float x = sx(k[0]), y = sy(k[1] + 0.15f * (float) Math.sin(time * 2 + k[2]));
            if (x < -60 || x > W + 60) continue;
            float s = 0.42f * ppm;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x44FFF3B0);
            c.drawCircle(x, y, s * 1.7f, p);
            rect.set(x - s, y - s * 0.75f, x + s, y + s * 0.75f);
            p.setColor(0xFF6C7A3A);
            c.drawRoundRect(rect, s * 0.15f, s * 0.15f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.5f, s * 0.1f));
            p.setColor(0xFF3C4520);
            c.drawRoundRect(rect, s * 0.15f, s * 0.15f, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFF2C14E);
            for (int i = -1; i <= 1; i++) {
                float bx = x + i * s * 0.42f;
                rect.set(bx - s * 0.11f, y - s * 0.38f, bx + s * 0.11f, y + s * 0.42f);
                c.drawRoundRect(rect, s * 0.1f, s * 0.1f, p);
            }
        }
    }

    private void drawTracers(Canvas c) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (float[] t : tracers) {
            float k = 1f - t[4] / 0.5f;
            float start = t[4] * 60f;
            float dash = 0.35f, gap = 0.25f;
            p.setStrokeWidth(Math.max(1.5f, 0.05f * ppm));
            p.setColor(0xFFFFFFFF);
            p.setAlpha((int) (230 * k));
            for (float d = start; d < start + 30f; d += dash + gap) {
                float x1 = t[0] + t[2] * d, y1 = t[1] + t[3] * d;
                float x2 = t[0] + t[2] * (d + dash), y2 = t[1] + t[3] * (d + dash);
                float s1 = sx(x1), s2 = sx(x2);
                if ((s1 < -20 && s2 < -20) || (s1 > W + 20 && s2 > W + 20)) continue;
                c.drawLine(s1, sy(y1), s2, sy(y2), p);
            }
            // fading trail near the muzzle
            p.setStrokeWidth(Math.max(2f, 0.09f * ppm));
            p.setColor(0xFFFFF4C2);
            p.setAlpha((int) (160 * k * k));
            c.drawLine(sx(t[0]), sy(t[1]), sx(t[0] + t[2] * start), sy(t[1] + t[3] * start), p);
            p.setAlpha(255);
        }
    }

    private void drawParticles(Canvas c, boolean front) {
        for (float[] q : parts) {
            int type = (int) q[6];
            boolean isFront = type == 2 || type == 3;
            if (isFront != front) continue;
            float k = 1f - q[4] / q[5];
            float x = sx(q[0]), y = sy(q[1]);
            p.setStyle(Paint.Style.FILL);
            if (type == 0) {
                c.save();
                c.rotate(q[7] * 57.3f, x, y);
                rect.set(x - 0.07f * ppm, y - 0.035f * ppm, x + 0.07f * ppm, y + 0.035f * ppm);
                p.setColor(0xFFE0A93A);
                p.setAlpha((int) (255 * Math.min(1f, k * 3)));
                c.drawRoundRect(rect, 0.02f * ppm, 0.02f * ppm, p);
                c.restore();
            } else if (type == 1) {
                p.setColor(0xFFD8A869);
                p.setAlpha((int) (220 * k));
                c.drawCircle(x, y, (0.12f + 0.15f * (1 - k)) * ppm, p);
            } else if (type == 2) {
                p.setColor(0xFFFFE38A);
                p.setAlpha((int) (255 * k));
                c.drawCircle(x, y, 0.07f * ppm, p);
            } else {
                p.setColor(0xFFFFFFFF);
                p.setAlpha((int) (110 * k));
                c.drawCircle(x, y, (0.1f + 0.35f * (1 - k)) * ppm, p);
            }
            p.setAlpha(255);
        }
    }

    private void drawGun(Canvas c) {
        float x = sx(gx), y = sy(gy);
        // motion streak
        float sp = (float) Math.hypot(vx, vy);
        if (screen == PLAY && sp > 6f) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(0.35f * ppm);
            p.setColor(0x40E8FFD8);
            float l = Math.min(3f, sp * 0.12f);
            c.drawLine(x, y, sx(gx - vx / sp * l), sy(gy - vy / sp * l), p);
        }
        c.save();
        c.translate(x, y);
        c.rotate((float) Math.toDegrees(-ang));
        c.scale(ppm, -ppm);
        Guns.draw(c, p, path, gun, false, flashT > 0 ? flashT / 0.07f : 0f);
        if (flashT > 0) {
            float mx = Guns.MUZZLE[gun], my = Guns.MUZZLE_Y[gun];
            float s = 0.32f * (0.7f + 0.6f * rnd.nextFloat()) * (gun == 3 || gun == 4 ? 1.5f : 1f);
            path.reset();
            path.moveTo(mx, my);
            for (int i = 0; i < 10; i++) {
                double a = -Math.PI / 2 + i * Math.PI / 9;
                float r = (i % 2 == 0) ? s : s * 0.45f;
                path.lineTo(mx + (float) Math.cos(a) * r * 1.3f, my + (float) Math.sin(a) * r * 0.7f);
            }
            path.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(gun == 5 ? 0xFF7DF6FF : 0xFFFFC23A);
            c.drawPath(path, p);
            p.setColor(0xFFFFFBE0);
            c.drawCircle(mx + 0.08f, my, s * 0.3f, p);
        }
        c.restore();
    }

    private void drawPops(Canvas c) {
        for (Object[] o : pops) {
            float[] f = (float[]) o[1];
            float k = Math.min(1f, (1.3f - f[2]) / 0.4f);
            int col = (int) f[3];
            int alpha = (int) (255 * k);
            text(c, (String) o[0], sx(f[0]) + 2 * u, sy(f[1]) + 2 * u, 18 * u, (alpha * 6 / 10) << 24 | 0x232838, Paint.Align.CENTER);
            text(c, (String) o[0], sx(f[0]), sy(f[1]), 18 * u, (alpha << 24) | (col & 0xFFFFFF), Paint.Align.CENTER);
        }
    }

    // ------------------------------------------------------------------ HUD and screens

    private int nextUnlock(int total) {
        for (int g = 0; g < Guns.COUNT; g++) if (total < Guns.UNLOCK[g]) return g;
        return -1;
    }

    private void drawHud(Canvas c) {
        // back
        pill(c, rBack, 0xFFF4F1EA, 0);
        text(c, "‹", rBack.centerX(), rBack.centerY() + 10 * u, 30 * u, 0xFF3C8CE0, Paint.Align.CENTER);

        int curDist = Math.max(0, Math.round(maxX - START_X));
        int total = totalDist() + curDist;
        int nu = nextUnlock(total);
        float frac = 1f;
        if (nu > 0) frac = (total - Guns.UNLOCK[nu - 1]) / (float) (Guns.UNLOCK[nu] - Guns.UNLOCK[nu - 1]);
        float bl = 84 * u, br = W - 64 * u, bt = 32 * u, bb = 50 * u;
        rect.set(bl - 20 * u, bt, br + 10 * u, bb);
        pill(c, rect, INK, 0);
        rect.set(bl, bt + 4 * u, bl + (br - bl) * Math.max(0, Math.min(1, frac)), bb - 4 * u);
        if (rect.width() > 4 * u) pill(c, rect, RED, 0);
        // ammo badge
        p.setStyle(Paint.Style.FILL);
        p.setColor(INK);
        c.drawCircle(bl - 12 * u, (bt + bb) / 2, 24 * u, p);
        p.setColor(ammo > 0 ? RED : 0xFF666A78);
        c.drawCircle(bl - 12 * u, (bt + bb) / 2, 19 * u, p);
        text(c, String.valueOf(ammo), bl - 12 * u, (bt + bb) / 2 + 7 * u, 19 * u, 0xFFFFFFFF, Paint.Align.CENTER);
        // next gun badge
        float gcx = W - 40 * u, gcy = (bt + bb) / 2;
        p.setColor(INK);
        c.drawCircle(gcx, gcy, 26 * u, p);
        if (nu > 0) {
            c.save();
            c.translate(gcx, gcy);
            c.scale(-34 * u, 34 * u);
            Guns.draw(c, p, path, nu, true, 0);
            c.restore();
        } else {
            text(c, "★", gcx, gcy + 8 * u, 24 * u, COIN, Paint.Align.CENTER);
        }

        shadowText(c, curDist + "m", W / 2f, 104 * u, 36 * u, 0xFFFFFFFF, Paint.Align.CENTER);
        if (collected > 0) {
            coinIcon(c, W / 2f - 22 * u, 124 * u, 8 * u);
            text(c, String.valueOf(collected), W / 2f - 10 * u, 130 * u, 16 * u, 0xFFFFFFFF, Paint.Align.LEFT);
        }
        boolean grounded = time - contactT < 0.12f;
        if (!intro && grounded && restTime > 0.35f && ammo > 0) {
            float a = 0.6f + 0.4f * (float) Math.sin(time * 6);
            int alpha = (int) (255 * a);
            shadowText(c, "TAP TO FIRE!", W / 2f, H * 0.36f, 26 * u, (alpha << 24) | 0xFFFFFF, Paint.Align.CENTER);
        } else if (ammo == 0 && !grounded) {
            shadowText(c, "OUT OF AMMO", W / 2f, 156 * u, 15 * u, 0xFFFFE0E0, Paint.Align.CENTER);
        }
    }

    private void drawMenu(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x66E9E2C8);
        c.drawRect(0, 0, W, H, p);

        // sound and coins
        pill(c, rSound, 0xFFF4F1EA, 0);
        text(c, sounds.enabled ? "♪" : "×", rSound.centerX(), rSound.centerY() + 8 * u, 22 * u, sounds.enabled ? 0xFF3C8CE0 : 0xFF999999, Paint.Align.CENTER);
        String cs = fmt(Math.round(shownCoins));
        p.setTextSize(18 * u);
        float tw = p.measureText(cs);
        rect.set(W - 14 * u - tw - 48 * u, 18 * u, W - 14 * u, 56 * u);
        pill(c, rect, INK, 0);
        coinIcon(c, rect.left + 20 * u, rect.centerY(), 11 * u);
        text(c, cs, rect.left + 38 * u, rect.centerY() + 6.5f * u, 18 * u, 0xFFFFFFFF, Paint.Align.LEFT);

        // trophy + best
        drawTrophy(c, W / 2f - 52 * u, 92 * u, 16 * u);
        shadowText(c, fmt(best()) + "m", W / 2f - 28 * u, 104 * u, 32 * u, INK, Paint.Align.LEFT);

        // gun selector
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xCCF7F1E1);
        c.drawRoundRect(rGunCard, 18 * u, 18 * u, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3 * u);
        p.setColor(INK);
        c.drawRoundRect(rGunCard, 18 * u, 18 * u, p);
        text(c, "‹", rLeft.centerX(), rLeft.centerY() + 14 * u, 44 * u, INK, Paint.Align.CENTER);
        text(c, "›", rRight.centerX(), rRight.centerY() + 14 * u, 44 * u, INK, Paint.Align.CENTER);
        boolean ok = unlocked(viewGun);
        c.save();
        c.translate(W / 2f, 186 * u);
        float gs = 120 * u;
        c.rotate(-8);
        c.scale(-gs, gs);
        Guns.draw(c, p, path, viewGun, !ok, 0);
        c.restore();
        text(c, Guns.NAMES[viewGun], W / 2f, 246 * u, 18 * u, INK, Paint.Align.CENTER);
        String info;
        if (ok) {
            int mag = Guns.MAG[viewGun] + level(2) * (viewGun == 2 ? 3 : 1);
            info = mag + " rounds · power " + String.format(Locale.US, "%.1f", Guns.RECOIL[viewGun]) + (Guns.AUTO[viewGun] ? " · hold to spray" : "") + (Guns.PELLETS[viewGun] > 1 ? " · spread shot" : "");
        } else {
            info = "Locked · fly " + fmt(Guns.UNLOCK[viewGun]) + "m in total (" + fmt(totalDist()) + "m so far)";
        }
        text(c, info, W / 2f, 263 * u, 12 * u, ok ? 0xFF6B6255 : 0xFFB0463C, Paint.Align.CENTER);
        // dots
        for (int i = 0; i < Guns.COUNT; i++) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(i == viewGun ? INK : (unlocked(i) ? 0xFF9C9384 : 0xFFD3CBB8));
            c.drawCircle(W / 2f + (i - (Guns.COUNT - 1) / 2f) * 12 * u, 135 * u, 3.5f * u, p);
        }

        text(c, "POWERUPS", 18 * u, 294 * u, 15 * u, INK, Paint.Align.LEFT);
        for (int i = 0; i < 6; i++) drawUpgrade(c, i);

        // fire button
        float pulse = 1f + 0.03f * (float) Math.sin(time * 5);
        c.save();
        c.scale(pulse, pulse, rFire.centerX(), rFire.centerY());
        pill(c, rFire, INK, 0xFFF4F1EA);
        text(c, ok ? "TAP TO FIRE!" : "LOCKED", rFire.centerX(), rFire.centerY() + 8.5f * u, 24 * u, 0xFFFFFFFF, Paint.Align.CENTER);
        c.restore();
        String stats = "Runs " + fmt(prefs.getInt("runs", 0)) + "  ·  Total " + fmt(totalDist()) + "m  ·  Shots " + fmt(prefs.getInt("shots", 0));
        text(c, stats, W / 2f, Math.min(H - 20 * u, rFire.bottom + 30 * u), 12 * u, 0xFF5F574B, Paint.Align.CENTER);
    }

    private void drawTrophy(Canvas c, float cx, float cy, float s) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x55FFE9A0);
        c.drawCircle(cx, cy, s * 1.9f, p);
        path.reset();
        path.moveTo(cx - s, cy - s);
        path.lineTo(cx + s, cy - s);
        path.quadTo(cx + s, cy + s * 0.5f, cx, cy + s * 0.55f);
        path.quadTo(cx - s, cy + s * 0.5f, cx - s, cy - s);
        path.close();
        p.setColor(0xFFE9A23B);
        c.drawPath(path, p);
        rect.set(cx - s * 0.2f, cy + s * 0.5f, cx + s * 0.2f, cy + s * 0.95f);
        c.drawRect(rect, p);
        rect.set(cx - s * 0.6f, cy + s * 0.9f, cx + s * 0.6f, cy + s * 1.2f);
        c.drawRoundRect(rect, s * 0.1f, s * 0.1f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.22f);
        rect.set(cx - s * 1.5f, cy - s * 0.9f, cx - s * 0.5f, cy + s * 0.1f);
        c.drawArc(rect, 90, 180, false, p);
        rect.set(cx + s * 0.5f, cy - s * 0.9f, cx + s * 1.5f, cy + s * 0.1f);
        c.drawArc(rect, -90, 180, false, p);
    }

    private void drawUpgrade(Canvas c, int i) {
        RectF r = rUp[i];
        c.save();
        if (upShake[i] > 0) c.translate((float) Math.sin(upShake[i] * 60) * 5 * u, 0);
        int lv = level(i);
        boolean max = lv >= UP_MAX[i];
        int cst = cost(i);
        boolean afford = !max && coins() >= cst;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xEEF7F1E1);
        c.drawRoundRect(r, 14 * u, 14 * u, p);
        // coloured bottom band
        float band = Math.min(26 * u, r.height() * 0.32f);
        c.save();
        c.clipRect(r.left, r.bottom - band, r.right, r.bottom);
        p.setColor(afford || max ? UP_COL[i] : 0xFFB9B1A2);
        c.drawRoundRect(r, 14 * u, 14 * u, p);
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * u);
        p.setColor(INK);
        c.drawRoundRect(r, 14 * u, 14 * u, p);
        // icon badge
        float ir = Math.min((r.height() - band) * 0.38f, 22 * u);
        float icx = r.left + ir + 10 * u, icy = r.top + (r.height() - band) / 2f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFEDE5D2);
        c.drawCircle(icx, icy, ir, p);
        p.setColor(INK);
        c.drawCircle(icx, icy, ir * 0.82f, p);
        drawUpIcon(c, i, icx, icy, ir * 0.55f);
        // texts
        float tx = icx + ir + 8 * u;
        float ty = icy - 1 * u;
        text(c, UP_NAMES[i], tx, ty, 12.5f * u, INK, Paint.Align.LEFT);
        text(c, "Lv " + lv + "/" + UP_MAX[i] + "  " + UP_DESC[i], tx, ty + 14 * u, 9.5f * u, 0xFF7A7062, Paint.Align.LEFT);
        // cost
        float by = r.bottom - band / 2f;
        if (max) {
            text(c, "MAX", r.centerX(), by + 5 * u, 14 * u, 0xFFFFFFFF, Paint.Align.CENTER);
        } else {
            String s = fmt(cst);
            p.setTextSize(14 * u);
            float w = p.measureText(s) + 20 * u;
            coinIcon(c, r.centerX() - w / 2f + 7 * u, by, 7 * u);
            text(c, s, r.centerX() - w / 2f + 18 * u, by + 5 * u, 14 * u, 0xFFFFFFFF, Paint.Align.LEFT);
        }
        c.restore();
    }

    private void drawUpIcon(Canvas c, int i, float x, float y, float s) {
        int col = UP_COL[i];
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        switch (i) {
            case 0: // bullet
                rect.set(x - s * 0.35f, y - s * 0.3f, x + s * 0.35f, y + s);
                c.drawRect(rect, p);
                rect.set(x - s * 0.35f, y - s, x + s * 0.35f, y + s * 0.1f);
                c.drawOval(rect, p);
                break;
            case 1: // "1"
                text(c, "1", x, y + s * 0.62f, s * 1.9f, col, Paint.Align.CENTER);
                break;
            case 2: // magazine
                rect.set(x - s * 0.45f, y - s, x + s * 0.45f, y + s);
                c.drawRoundRect(rect, s * 0.15f, s * 0.15f, p);
                p.setColor(INK);
                for (int k = 0; k < 3; k++) c.drawRect(x - s * 0.25f, y - s * 0.6f + k * s * 0.55f, x + s * 0.25f, y - s * 0.42f + k * s * 0.55f, p);
                break;
            case 3: // spring
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s * 0.25f);
                path.reset();
                path.moveTo(x - s * 0.6f, y + s);
                for (int k = 0; k < 5; k++) path.lineTo(x + (k % 2 == 0 ? s * 0.6f : -s * 0.6f), y + s - (k + 1) * s * 0.4f);
                c.drawPath(path, p);
                break;
            case 4: // coin
                coinIcon(c, x, y, s);
                break;
            default: // crate
                rect.set(x - s, y - s * 0.7f, x + s, y + s * 0.7f);
                c.drawRoundRect(rect, s * 0.15f, s * 0.15f, p);
                p.setColor(INK);
                c.drawRect(x - s * 0.08f, y - s * 0.7f, x + s * 0.08f, y + s * 0.7f, p);
                break;
        }
    }

    private void drawResult(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x55232838);
        c.drawRect(0, 0, W, H, p);
        float k = Math.min(1f, resultT / 0.3f);
        float pw = 280 * u, ph = 300 * u;
        float px = (W - pw) / 2f, py = (H - ph) / 2f + (1f - k) * 40 * u;
        rect.set(px, py, px + pw, py + ph);
        p.setColor(0xF0505868);
        c.drawRoundRect(rect, 16 * u, 16 * u, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3 * u);
        p.setColor(0xFF3A4150);
        c.drawRoundRect(rect, 16 * u, 16 * u, p);
        text(c, "YOU REACHED", W / 2f, py + 42 * u, 20 * u, 0xFFFFFFFF, Paint.Align.CENTER);
        float tally = Math.min(1f, Math.max(0f, (resultT - 0.3f) / 0.8f));
        // distance pill
        RectF r1 = new RectF(px + 24 * u, py + 62 * u, px + pw - 24 * u, py + 102 * u);
        pill(c, r1, INK, 0);
        drawFlag(c, r1.left + 24 * u, r1.centerY());
        text(c, fmt(Math.round(runDist * tally)) + "m", r1.left + 48 * u, r1.centerY() + 8 * u, 22 * u, 0xFFFFFFFF, Paint.Align.LEFT);
        if (newBest && tally >= 1f) {
            float a = 0.75f + 0.25f * (float) Math.sin(time * 8);
            text(c, "NEW BEST!", r1.right - 14 * u, r1.centerY() + 6 * u, 14 * u, ((int) (255 * a) << 24) | 0xFFD54F, Paint.Align.RIGHT);
        }
        // arrow
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFE27A);
        path.reset();
        float ay = py + 120 * u;
        path.moveTo(W / 2f - 14 * u, ay);
        path.lineTo(W / 2f + 14 * u, ay);
        path.lineTo(W / 2f, ay + 14 * u);
        path.close();
        c.drawPath(path, p);
        // coins pill
        RectF r2 = new RectF(px + 24 * u, py + 146 * u, px + pw - 24 * u, py + 186 * u);
        pill(c, r2, INK, 0);
        coinIcon(c, r2.left + 24 * u, r2.centerY(), 11 * u);
        text(c, fmt(Math.round(runCoins * tally)), r2.left + 48 * u, r2.centerY() + 8 * u, 22 * u, 0xFFFFFFFF, Paint.Align.LEFT);
        if (collected > 0)
            text(c, "incl. " + collected + " picked up", r2.right - 14 * u, r2.centerY() + 5 * u, 11 * u, 0xFFB8BED0, Paint.Align.RIGHT);
        text(c, runShots + " shots fired", W / 2f, py + 208 * u, 12 * u, 0xFFCDD2E0, Paint.Align.CENTER);
        rCollect.offsetTo(rCollect.left, py + ph - 76 * u);
        pill(c, rCollect, INK, 0xFFF4F1EA);
        text(c, "COLLECT", rCollect.centerX(), rCollect.centerY() + 7.5f * u, 21 * u, 0xFFFFFFFF, Paint.Align.CENTER);
    }

    private void drawFlag(Canvas c, float x, float y) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * u);
        p.setColor(0xFFFFFFFF);
        c.drawLine(x - 6 * u, y + 11 * u, x - 6 * u, y - 11 * u, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(RED);
        path.reset();
        path.moveTo(x - 6 * u, y - 11 * u);
        path.lineTo(x + 10 * u, y - 5 * u);
        path.lineTo(x - 6 * u, y + 1 * u);
        path.close();
        c.drawPath(path, p);
    }

    private void drawToast(Canvas c) {
        float a = Math.min(1f, toastT / 0.3f);
        p.setTextSize(14 * u);
        float tw = p.measureText(toast) + 32 * u;
        tw = Math.min(tw, W - 20 * u);
        float y = screen == PLAY ? H * 0.22f : 64 * u;
        if (screen == MENU) y = rFire.top - 40 * u;
        rect.set(W / 2f - tw / 2f, y, W / 2f + tw / 2f, y + 34 * u);
        p.setStyle(Paint.Style.FILL);
        p.setColor(INK);
        p.setAlpha((int) (235 * a));
        c.drawRoundRect(rect, 17 * u, 17 * u, p);
        p.setAlpha(255);
        text(c, toast, W / 2f, y + 22 * u, 13 * u, ((int) (255 * a) << 24) | 0xFFFFFF, Paint.Align.CENTER);
    }
}
