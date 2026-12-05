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
    private static final int MENU = 0, PLAY = 1, RESULT = 2, ARMORY = 3;

    // physics, metres and seconds, y up
    private static final float G = 14f;
    private static final float START_X = 0.2f;
    private static final float START_ANG = (float) Math.PI + 0.22f;
    private static final float INTRO = 0.55f;

    // upgrades (saved keys up_0..up_5; 3 and 4 are retired)
    private static final int[] UP_ORDER = {2, 0, 1, 5};
    private static final String[] UP_NAMES = {"BULLET POWER", "1ST SHOT POWER", "BULLET COUNT", "", "", "AMMO BOOST"};
    private static final String[] UP_GAIN = {"+5%", "+12%", "+1", "", "", "+10%"};
    private static final int[] UP_MAX = {20, 15, 10, 0, 0, 10};
    private static final int[] UP_BASE = {60, 40, 100, 0, 0, 120};
    private static final int[] UP_COL = {0xFFF0786A, 0xFF3FBFAE, 0xFFF0AE3A, 0, 0, 0xFF9A7CF2};

    // colours
    private static final int INK = 0xFF232838;
    private static final int COIN = 0xFFF5B935;
    private static final int RED = 0xFFF05A5A;
    private static final int TEAL = 0xFF46D2B4;

    // biome palettes: sky top, sky mid, sky bottom, mountains, far mesa, far mesa edge, near mesa, near mesa edge,
    // sand, sand band, ground outline, pebbles, speckles
    private static final int[][] BIOMES = {
            {0xFF7FC4AE, 0xFFB9D49C, 0xFFF0DA9E, 0xFFB3B88F, 0xFFEBD9AA, 0xFFD9C08E, 0xFFF3D7A3, 0xFFCDA372, 0xFFE2A855, 0xFFF2CB82, 0xFF6E4B3B, 0xFF7E5B47, 0x55A8642A},
            {0xFF9CD3C4, 0xFFF0C08E, 0xFFF5A66E, 0xFFE3A07C, 0xFFF0A070, 0xFFD98A5C, 0xFFE58046, 0xFFB85A32, 0xFFD9683A, 0xFFEE8E52, 0xFF6A2E22, 0xFF7A3524, 0x55902A14},
            {0xFF3A4272, 0xFF9070A0, 0xFFF2A07A, 0xFF7A6390, 0xFF9A7AA8, 0xFF7E5E8E, 0xFFB07A90, 0xFF845468, 0xFF9C6A8A, 0xFFC08AA0, 0xFF3E2640, 0xFF4E3050, 0x55402040}};
    private static final String[] BIOME_NAMES = {"Dune Sea", "Red Canyon", "Twilight Flats"};
    private static final float[] BIOME_AT = {0f, 700f, 1500f};
    private final int[] pal = new int[13];
    private float canyon;
    private int skyA, skyB, skyC;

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
    private int collected, runShots, cratesHit;
    private boolean holding;
    private int bestAtStart;
    private int biomeShown;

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

    // menu and armory
    private float shownCoins;
    private final RectF rFire = new RectF(), rSound = new RectF(), rCollect = new RectF(), rArmory = new RectF(), rArmBack = new RectF();
    private final RectF[] rUp = new RectF[4];
    private final float[] upShake = new float[4];
    private float armScroll, downY, downX, lastMoveY;
    private boolean dragging;
    private String toast = "";
    private float toastT;

    public GameView(Context c) {
        super(c);
        prefs = c.getSharedPreferences("kickback", Context.MODE_PRIVATE);
        sounds.enabled = prefs.getBoolean("sound", true);
        gun = Math.max(0, Math.min(prefs.getInt("gun", 0), Guns.COUNT - 1));
        if (!unlocked(gun)) gun = 0;
        shownCoins = coins();
        for (int i = 0; i < 4; i++) rUp[i] = new RectF();
        setKeepScreenOn(true);
        newWorld();
    }

    public void release() {
        sounds.release();
    }

    // ------------------------------------------------------------------ saved data

    private int coins() { return prefs.getInt("coins", 0); }
    private int best() { return prefs.getInt("best", 0); }
    private int level(int i) { return prefs.getInt("up_" + i, 0); }
    private int unlockMask() { return prefs.getInt("unlocked", 1) | 1; }
    private int seenMask() { return prefs.getInt("seen", 1) | 1; }

    private boolean unlocked(int g) {
        return (unlockMask() & (1 << g)) != 0;
    }

    private boolean anyUnseen() {
        return (unlockMask() & ~seenMask()) != 0;
    }

    private int cost(int i) {
        double c = UP_BASE[i] * Math.pow(1.38, level(i));
        return (int) (Math.round(c / 5.0) * 5);
    }

    private int startAmmo(int g) {
        return Guns.MAG[g] + level(2) * (Guns.AUTO[g] ? 3 : 1);
    }

    private int crateAmmo() {
        int n = Guns.AUTO[gun] ? 6 : 2;
        if (Guns.PERK[gun] == Guns.PERK_AMMO) n += Guns.PERK_VAL[gun] * (Guns.AUTO[gun] ? 3 : 1);
        if (rnd.nextFloat() < level(5) * 0.1f) n *= 2;
        return n;
    }

    private float powerMul() {
        float m = 1f + 0.05f * level(0);
        if (Guns.PERK[gun] == Guns.PERK_POWER) m += Guns.PERK_VAL[gun] / 100f;
        return m;
    }

    private float firstMul() {
        float m = 1.5f + 0.12f * level(1);
        if (Guns.PERK[gun] == Guns.PERK_FIRST) m += Guns.PERK_VAL[gun] / 100f;
        return m;
    }

    private float coinMul() {
        return Guns.PERK[gun] == Guns.PERK_COINS ? 1f + Guns.PERK_VAL[gun] / 100f : 1f;
    }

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
        if (ppm == 0) ppm = basePpm;
        skyA = 0;
        layout();
        snapCamera();
    }

    private void layout() {
        rSound.set(W - 50 * u, 18 * u, W - 12 * u, 56 * u);
        float cw = (W - 28 * u - 3 * 8 * u) / 4f;
        float ch = 124 * u;
        float top = Math.max(150 * u, H * 0.3f);
        for (int i = 0; i < 4; i++) {
            float l = 14 * u + i * (cw + 8 * u);
            rUp[i].set(l, top, l + cw, top + ch);
        }
        float by = rUp[0].bottom + 26 * u;
        rFire.set(W / 2f - 115 * u, by, W / 2f + 115 * u, by + 54 * u);
        rArmory.set(16 * u, H - 112 * u, 100 * u, H - 28 * u);
        rArmBack.set(16 * u, H - 70 * u, 64 * u, H - 22 * u);
        float ph = 300 * u;
        float py = (H - ph) / 2f;
        rCollect.set(W / 2f - 100 * u, py + ph - 76 * u, W / 2f + 100 * u, py + ph - 24 * u);
    }

    private void newWorld() {
        terrain = new Terrain(rnd.nextLong());
        gx = START_X;
        gy = Terrain.LEDGE_H + Guns.radius(gun) + 0.02f;
        vx = vy = av = 0;
        ang = START_ANG;
        coins.clear();
        crates.clear();
        tracers.clear();
        parts.clear();
        pops.clear();
        nextCoinX = 10f;
        nextCrateX = 18f;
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
        newWorld();
        ammo = startAmmo(gun);
        first = true;
        collected = 0;
        runShots = 0;
        cratesHit = 0;
        restTime = 0;
        contactT = time;
        lastShotT = time;
        bestAtStart = best();
        biomeShown = 0;
        intro = true;
        introT = 0;
        screen = PLAY;
        holding = false;
        ppm = W / 2.4f;
        camX = gx;
        camB = gy - H * 0.55f / ppm;
    }

    private int runDistance() {
        return Math.max(0, Math.round(maxX - START_X));
    }

    /** Unlock any gun whose distance has just been reached. */
    private void checkUnlocks(int dist, boolean announce) {
        int mask = unlockMask();
        int add = 0;
        for (int g = 0; g < Guns.COUNT; g++) if (dist >= Guns.REACH[g] && (mask & (1 << g)) == 0) add |= 1 << g;
        if (add == 0) return;
        prefs.edit().putInt("unlocked", mask | add).apply();
        if (announce) {
            int last = 0;
            for (int g = 0; g < Guns.COUNT; g++) if ((add & (1 << g)) != 0) last = g;
            toast("NEW GUN UNLOCKED: " + Guns.NAMES[last] + "!");
            sounds.play(Sounds.BEST);
            pops.add(new Object[]{"NEW GUN!", new float[]{gx, gy + 1.2f, 0f, 0xFFFFD54F}});
        }
    }

    private void endRun() {
        runDist = runDistance();
        runCoins = Math.round((runDist * 0.55f + collected * 2) * coinMul());
        newBest = runDist > best();
        checkUnlocks(runDist, false);
        SharedPreferences.Editor ed = prefs.edit();
        ed.putInt("coins", coins() + runCoins);
        ed.putInt("total", prefs.getInt("total", 0) + runDist);
        ed.putInt("runs", prefs.getInt("runs", 0) + 1);
        ed.putInt("shots", prefs.getInt("shots", 0) + runShots);
        ed.putInt("crates", prefs.getInt("crates", 0) + cratesHit);
        if (newBest) ed.putInt("best", runDist);
        ed.apply();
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
        float mul = powerMul();
        if (first) mul *= firstMul();
        float dv = Guns.RECOIL[gun] * mul;
        vx -= bx * dv;
        vy -= by * dv;
        av -= Guns.KICK[gun] * (first ? 1.15f : 1f);
        if (av < -26) av = -26;
        if (av > 26) av = 26;
        float sp = (float) Math.hypot(vx, vy);
        if (sp > 50) {
            vx *= 50 / sp;
            vy *= 50 / sp;
        }
        float gxDir = -by, gyDir = bx;
        float mx = gx + bx * Guns.muzzle(gun) + gxDir * Guns.muzzleY(gun);
        float my = gy + by * Guns.muzzle(gun) + gyDir * Guns.muzzleY(gun);
        int pel = Guns.PELLETS[gun];
        for (int i = 0; i < pel; i++) {
            float spread = pel > 1 ? (i - (pel - 1) / 2f) * 0.07f + (rnd.nextFloat() - 0.5f) * 0.04f : 0f;
            float a = ang + spread;
            tracers.add(new float[]{mx, my, (float) Math.cos(a), (float) Math.sin(a), 0f});
        }
        if (Guns.PITCH[gun] > 0)
            parts.add(new float[]{gx, gy, -gxDir * 2.5f + vx * 0.5f + (rnd.nextFloat() - 0.5f), -gyDir * 2.5f + vy * 0.5f + 1.5f, 0, 1.6f, 0, rnd.nextFloat() * 6f});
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
        for (int i = 0; i < 4; i++) if (upShake[i] > 0) upShake[i] -= dt;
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
        int d = runDistance();
        checkUnlocks(d, true);
        for (int b = BIOME_AT.length - 1; b > biomeShown; b--) {
            if (d >= BIOME_AT[b]) {
                biomeShown = b;
                toast("Entering the " + BIOME_NAMES[b]);
                break;
            }
        }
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
        float r = Guns.radius(gun);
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
                float rest = impact > 1.2f ? 0.3f : 0f;
                vn = -vn * rest;
                if (impact > 3.5f && time - contactT > 0.15f) landingFx(impact);
                av += vt * 0.35f * (rnd.nextFloat() + 0.3f);
            }
            vt *= (float) Math.exp(-3.0f * h);
            vx = vt * tx + vn * nx;
            vy = vt * ty + vn * ny;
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
            parts.add(new float[]{gx + (rnd.nextFloat() - 0.5f) * 0.5f, gy - Guns.radius(gun) * 0.8f, (float) Math.cos(a) * s, (float) Math.sin(a) * s, 0, 0.5f + rnd.nextFloat() * 0.4f, 1, 0});
        }
        if (impact > 7f) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    private void spawn() {
        float ahead = camX + 50f;
        while (nextCoinX < ahead) {
            int n = 5 + rnd.nextInt(4);
            float lift = Math.min(10f, nextCoinX / 40f);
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
            float y = terrain.h(nextCrateX) + 3f + rnd.nextFloat() * (6f + Math.min(14f, nextCrateX / 40f));
            crates.add(new float[]{nextCrateX, y, rnd.nextFloat() * 6f});
            nextCrateX += 25f * (0.75f + rnd.nextFloat() * 0.6f);
        }
        float behind = camX - 35f;
        for (Iterator<float[]> it = coins.iterator(); it.hasNext(); ) if (it.next()[0] < behind) it.remove();
        for (Iterator<float[]> it = crates.iterator(); it.hasNext(); ) if (it.next()[0] < behind) it.remove();
    }

    private void pickups() {
        float r = Guns.radius(gun) + 0.45f;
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
        float r2 = Guns.radius(gun) + 1.1f;
        for (Iterator<float[]> it = crates.iterator(); it.hasNext(); ) {
            float[] c = it.next();
            float dx = c[0] - gx, dy = c[1] - gy;
            if (dx * dx + dy * dy < r2 * r2) {
                it.remove();
                int add = crateAmmo();
                ammo += add;
                cratesHit++;
                sounds.play(Sounds.RELOAD);
                pops.add(new Object[]{"+" + add + " AMMO", new float[]{c[0], c[1] + 0.6f, 0f, 0xFFFFE27A}});
                for (int i = 0; i < 8; i++) {
                    float a = rnd.nextFloat() * 6.28f, s = 2f + rnd.nextFloat() * 4f;
                    parts.add(new float[]{c[0], c[1], (float) Math.cos(a) * s + vx * 0.3f, (float) Math.sin(a) * s + 2f, 0, 1.0f, 4, rnd.nextFloat() * 6f});
                }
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
        float gunTop = gy + 1.5f;
        float viewH = H / ppm;
        if (gunTop > tb + viewH) tb = gunTop - viewH;
        camB += (tb - camB) * Math.min(1f, dt * 4f);
    }

    private void idleCamera(float dt) {
        if (screen == MENU || screen == ARMORY) {
            ppm += (basePpm - ppm) * Math.min(1f, dt * 3f);
            camX += (gx + 2.5f - camX) * Math.min(1f, dt * 3f);
            camB += (groundTarget() - camB) * Math.min(1f, dt * 3f);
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
                holding = true;
                if (!intro) fire();
            } else if (a == MotionEvent.ACTION_DOWN) {
                downX = x;
                downY = y;
                lastMoveY = y;
                dragging = false;
            }
            return true;
        }
        if (a == MotionEvent.ACTION_MOVE) {
            if (screen == ARMORY) {
                float yy = e.getY();
                if (Math.abs(yy - downY) > 12 * u) dragging = true;
                if (dragging) armScroll -= yy - lastMoveY;
                lastMoveY = yy;
                clampScroll();
            }
            return true;
        }
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            holding = false;
            if (a == MotionEvent.ACTION_UP && !dragging) {
                if (screen == MENU) touchMenu(x, y);
                else if (screen == ARMORY) touchArmory(x, y);
                else if (screen == RESULT && resultT > 0.6f && rCollect.contains(x, y)) collect();
            }
            dragging = false;
            return true;
        }
        if (a == MotionEvent.ACTION_POINTER_UP) {
            if (e.getPointerCount() <= 1) holding = false;
        }
        return true;
    }

    private void touchMenu(float x, float y) {
        if (rFire.contains(x, y)) {
            startRun();
            return;
        }
        if (rSound.contains(x, y)) {
            sounds.enabled = !sounds.enabled;
            prefs.edit().putBoolean("sound", sounds.enabled).apply();
            if (sounds.enabled) sounds.play(Sounds.COIN);
            return;
        }
        if (rArmory.contains(x, y)) {
            screen = ARMORY;
            armScroll = 0;
            sounds.play(Sounds.TICK);
            return;
        }
        for (int i = 0; i < 4; i++) {
            if (rUp[i].contains(x, y)) {
                buy(i);
                return;
            }
        }
    }

    private void buy(int slot) {
        int i = UP_ORDER[slot];
        if (level(i) >= UP_MAX[i]) {
            toast(cap(UP_NAMES[i]) + " is maxed out");
            return;
        }
        int c = cost(i);
        if (coins() < c) {
            upShake[slot] = 0.3f;
            sounds.play(Sounds.CLICK);
            toast("Need " + fmt(c - coins()) + " more coins");
            return;
        }
        prefs.edit().putInt("coins", coins() - c).putInt("up_" + i, level(i) + 1).apply();
        sounds.play(Sounds.BUY);
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    private static String cap(String s) {
        return s.charAt(0) + s.substring(1).toLowerCase(Locale.US);
    }

    // armory grid geometry
    private float armTop() { return 92 * u; }
    private float armCardW() { return (W - 28 * u - 2 * 10 * u) / 3f; }
    private float armCardH() { return armCardW() * 1.22f; }

    private void armCard(int g, RectF out) {
        float cw = armCardW(), ch = armCardH();
        int col = g % 3, row = g / 3;
        float l = 14 * u + col * (cw + 10 * u);
        float t = armTop() + row * (ch + 10 * u) - armScroll;
        out.set(l, t, l + cw, t + ch);
    }

    private void clampScroll() {
        int rows = (Guns.COUNT + 2) / 3;
        float content = rows * (armCardH() + 10 * u);
        float view = H - armTop() - 84 * u;
        float max = Math.max(0, content - view);
        if (armScroll < 0) armScroll = 0;
        if (armScroll > max) armScroll = max;
    }

    private void touchArmory(float x, float y) {
        if (rArmBack.contains(x, y)) {
            leaveArmory();
            return;
        }
        if (y < armTop() - 6 * u || y > H - 80 * u) return;
        for (int g = 0; g < Guns.COUNT; g++) {
            armCard(g, rect);
            if (rect.contains(x, y)) {
                if (unlocked(g)) {
                    gun = g;
                    prefs.edit().putInt("gun", g).apply();
                    gy = Terrain.LEDGE_H + Guns.radius(gun) + 0.02f;
                    sounds.shot(g);
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                } else {
                    sounds.play(Sounds.CLICK);
                    toast("Reach " + fmt(Guns.REACH[g]) + "m in one run to unlock");
                }
                return;
            }
        }
    }

    private void leaveArmory() {
        prefs.edit().putInt("seen", unlockMask()).apply();
        screen = MENU;
        sounds.play(Sounds.TICK);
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
        if (screen == ARMORY) {
            leaveArmory();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ palette

    private static int lerpColor(int a, int b, float t) {
        if (t <= 0) return a;
        if (t >= 1) return b;
        int aa = (a >>> 24), ar = (a >> 16) & 0xff, ag = (a >> 8) & 0xff, ab = a & 0xff;
        int ba = (b >>> 24), br = (b >> 16) & 0xff, bg = (b >> 8) & 0xff, bb = b & 0xff;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    private void updatePalette() {
        float d = camX - START_X;
        int lo = 0;
        float t = 0;
        float blend = 150f;
        for (int b = 1; b < BIOME_AT.length; b++) {
            float start = BIOME_AT[b] - blend / 2;
            if (d >= start + blend) lo = b;
            else if (d > start) {
                lo = b - 1;
                t = (d - start) / blend;
                break;
            } else break;
        }
        int hi = Math.min(BIOME_AT.length - 1, lo + 1);
        for (int i = 0; i < pal.length; i++) pal[i] = lerpColor(BIOMES[lo][i], BIOMES[hi][i], t);
        canyon = lo >= 1 ? 1f : (hi == 1 ? t : 0f);
        // flying high darkens the top of the sky
        float viewTop = camB + H / ppm;
        float alt = viewTop - terrain.h(camX);
        float k = Math.max(0f, Math.min(0.55f, (alt - 20f) / 50f));
        int top = lerpColor(pal[0], 0xFF2E3A68, k);
        int mid = lerpColor(pal[1], 0xFF8EA4BC, k * 0.5f);
        if (top != skyA || mid != skyB || pal[2] != skyC || sky == null) {
            skyA = top;
            skyB = mid;
            skyC = pal[2];
            sky = new LinearGradient(0, 0, 0, H, new int[]{skyA, skyB, skyC}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        }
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

    private void bulletIcon(Canvas c, float x, float y, float s) {
        c.save();
        c.rotate(35, x, y);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFC98A3A);
        rect.set(x - s * 0.32f, y - s * 0.1f, x + s * 0.32f, y + s);
        c.drawRect(rect, p);
        p.setColor(0xFFD9D4CC);
        rect.set(x - s * 0.32f, y - s, x + s * 0.32f, y + s * 0.2f);
        c.drawOval(rect, p);
        c.drawRect(x - s * 0.32f, y - s * 0.4f, x + s * 0.32f, y - s * 0.05f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.12f);
        p.setColor(0xFF4A3C30);
        rect.set(x - s * 0.32f, y - s, x + s * 0.32f, y + s);
        c.drawRoundRect(rect, s * 0.32f, s * 0.32f, p);
        c.restore();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0.016f : Math.min(0.05f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        update(dt);

        if (screen == ARMORY) {
            drawArmory(c);
        } else {
            drawWorld(c);
            if (screen == PLAY) drawHud(c);
            else if (screen == MENU) drawMenu(c);
            else drawResult(c);
        }
        if (toastT > 0) drawToast(c);
        postInvalidateOnAnimation();
    }

    private void drawWorld(Canvas c) {
        updatePalette();
        p.setShader(sky);
        p.setStyle(Paint.Style.FILL);
        c.drawRect(0, 0, W, H, p);
        p.setShader(null);
        p.setColor(0x33FFF6C8);
        c.drawCircle(W * 0.78f, H * 0.16f, 70 * u, p);
        p.setColor(0x22FFF6C8);
        c.drawCircle(W * 0.78f, H * 0.16f, 120 * u, p);
        drawWind(c);
        float groundCenter = sy(terrain.h(camX));
        drawMountains(c, groundCenter);
        drawMesas(c, groundCenter, 0.22f, 0.55f, pal[4], pal[5], 101);
        drawMesas(c, groundCenter, 0.45f, 0.8f, pal[6], pal[7], 202);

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
        p.setColor(pal[3]);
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
            boolean spire = Terrain.hash(k, salt + 9) < canyon * 0.55f;
            float w = spire ? 1.1f + Terrain.hash(k, salt + 1) * 1.2f : 4f + Terrain.hash(k, salt + 1) * 6f;
            float hgt = spire ? 4.5f + Terrain.hash(k, salt + 2) * 3.5f : 2.2f + Terrain.hash(k, salt + 2) * 3.4f;
            float mx = k * spacing + Terrain.hash(k, salt + 3) * 3f;
            float l = W / 2f + (mx - layerCam) * lpp;
            float ww = w * lpp, hh = hgt * lpp;
            float b = base;
            path.reset();
            path.moveTo(l, b);
            if (spire) {
                path.lineTo(l + ww * 0.2f, b - hh * 0.55f);
                path.lineTo(l + ww * 0.12f, b - hh * 0.75f);
                path.lineTo(l + ww * 0.25f, b - hh);
                path.lineTo(l + ww * 0.8f, b - hh);
                path.lineTo(l + ww * 0.88f, b - hh * 0.7f);
                path.lineTo(l + ww * 0.8f, b - hh * 0.5f);
            } else {
                path.lineTo(l + ww * 0.08f, b - hh * 0.5f);
                path.lineTo(l + ww * 0.03f, b - hh * 0.62f);
                path.lineTo(l + ww * 0.1f, b - hh * 0.85f);
                path.lineTo(l + ww * 0.06f, b - hh);
                path.lineTo(l + ww * 0.92f, b - hh);
                path.lineTo(l + ww * 0.97f, b - hh * 0.8f);
                path.lineTo(l + ww * 0.9f, b - hh * 0.6f);
                path.lineTo(l + ww * 0.95f, b - hh * 0.45f);
            }
            path.lineTo(l + ww, b);
            path.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(fill);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * u);
            p.setColor(edge);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x40FFFFFF);
            if (spire) c.drawRect(l + ww * 0.25f, b - hh, l + ww * 0.8f, b - hh + hh * 0.06f, p);
            else c.drawRect(l + ww * 0.07f, b - hh, l + ww * 0.92f, b - hh + hh * 0.1f, p);
            // strata stripes in the canyon
            if (canyon > 0.3f) {
                p.setColor(0x22FFFFFF);
                for (int j = 1; j < 4; j++) {
                    float yy = b - hh * (0.2f + j * 0.18f);
                    c.drawRect(l + ww * 0.12f, yy, l + ww * 0.88f, yy + hh * 0.03f, p);
                }
            }
            if (!spire) {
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
        p.setColor(pal[8]);
        c.drawPath(gpath, p);
        c.save();
        c.clipPath(gpath);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(0.9f * ppm);
        p.setColor(pal[9]);
        c.drawPath(gpath, p);
        p.setStyle(Paint.Style.FILL);
        float w0 = wxAt(0) - 1, w1 = wxAt(W) + 1;
        p.setColor(pal[12]);
        for (int i = (int) Math.floor(w0 / 0.45f); i <= (int) Math.ceil(w1 / 0.45f); i++) {
            float wx = i * 0.45f;
            float hsh = Terrain.hash(i, 31);
            float depth = 0.7f + Terrain.hash(i, 32) * 2.6f;
            float yy = sy(terrain.h(wx) - depth);
            c.drawCircle(sx(wx), yy, (0.05f + hsh * 0.06f) * ppm, p);
        }
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2f, 0.08f * ppm));
        p.setColor(pal[10]);
        c.drawPath(gpath, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(pal[11]);
        for (int i = (int) Math.floor(w0 / 0.6f); i <= (int) Math.ceil(w1 / 0.6f); i++) {
            float hsh = Terrain.hash(i, 41);
            if (hsh < 0.55f) continue;
            float wx = i * 0.6f + Terrain.hash(i, 42) * 0.3f;
            float yy = sy(terrain.h(wx) - 0.12f - Terrain.hash(i, 43) * 0.12f);
            float rr = (0.06f + Terrain.hash(i, 44) * 0.08f) * ppm;
            rect.set(sx(wx) - rr, yy - rr * 0.7f, sx(wx) + rr, yy + rr * 0.7f);
            c.drawRoundRect(rect, rr * 0.5f, rr * 0.5f, p);
        }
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
        int step = 50;
        for (int m = Math.max(step, (int) Math.floor((w0 - START_X) / step) * step); m <= w1 - START_X; m += step) {
            float wx = START_X + m;
            float base = terrain.h(wx);
            float top = base + 1.3f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, 0.07f * ppm));
            p.setColor(0xFF8A6447);
            c.drawLine(sx(wx), sy(base), sx(wx), sy(top), p);
            rect.set(sx(wx) - 0.48f * ppm, sy(top + 0.25f), sx(wx) + 0.48f * ppm, sy(top - 0.15f));
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFF7EBD0);
            c.drawRoundRect(rect, 0.08f * ppm, 0.08f * ppm, p);
            text(c, m + "m", sx(wx), sy(top - 0.04f), 0.26f * ppm, 0xFF6E4B3B, Paint.Align.CENTER);
        }
        int b = screen == PLAY ? bestAtStart : best();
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
            float s = Math.max(7 * u, 0.42f * ppm);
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
        int col = Guns.PITCH[gun] < 0 ? 0xFF8CF6FF : 0xFFFFFFFF;
        for (float[] t : tracers) {
            float k = 1f - t[4] / 0.5f;
            float start = t[4] * 60f;
            float dash = 0.35f, gap = 0.25f;
            p.setStrokeWidth(Math.max(1.5f, 0.05f * ppm));
            p.setColor(col);
            p.setAlpha((int) (230 * k));
            for (float d = start; d < start + 30f; d += dash + gap) {
                float x1 = t[0] + t[2] * d, y1 = t[1] + t[3] * d;
                float x2 = t[0] + t[2] * (d + dash), y2 = t[1] + t[3] * (d + dash);
                float s1 = sx(x1), s2 = sx(x2);
                if ((s1 < -20 && s2 < -20) || (s1 > W + 20 && s2 > W + 20)) continue;
                c.drawLine(s1, sy(y1), s2, sy(y2), p);
            }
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
            boolean isFront = type == 2 || type == 3 || type == 4;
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
                p.setColor(pal[9]);
                p.setAlpha((int) (220 * k));
                c.drawCircle(x, y, (0.12f + 0.15f * (1 - k)) * ppm, p);
            } else if (type == 2) {
                p.setColor(0xFFFFE38A);
                p.setAlpha((int) (255 * k));
                c.drawCircle(x, y, 0.07f * ppm, p);
            } else if (type == 4) {
                c.save();
                c.rotate(q[7] * 57.3f, x, y);
                float s = Math.max(3 * u, 0.16f * ppm);
                rect.set(x - s, y - s * 0.3f, x + s, y + s * 0.3f);
                p.setColor(0xFF6C7A3A);
                p.setAlpha((int) (255 * Math.min(1f, k * 2)));
                c.drawRect(rect, p);
                c.restore();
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
        float sp = (float) Math.hypot(vx, vy);
        if (screen == PLAY && sp > 6f) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(0.35f * ppm);
            p.setColor(0x40E8FFD8);
            float l = Math.min(3f, sp * 0.12f);
            c.drawLine(x, y, sx(gx - vx / sp * l), sy(gy - vy / sp * l), p);
        }
        // keep a tiny gun visible when zoomed far out
        float scale = Math.max(ppm, 26 * u);
        c.save();
        c.translate(x, y);
        c.rotate((float) Math.toDegrees(-ang));
        c.scale(scale, -scale);
        Guns.draw(c, p, path, gun, false, flashT > 0 ? flashT / 0.07f : 0f, time);
        if (flashT > 0) {
            float mx = Guns.muzzle(gun), my = Guns.muzzleY(gun);
            float s = 0.32f * (0.7f + 0.6f * rnd.nextFloat()) * (Guns.SHAPE[gun] == 3 || Guns.SHAPE[gun] == 4 ? 1.5f : 1f);
            path.reset();
            path.moveTo(mx, my);
            for (int i = 0; i < 10; i++) {
                double a = -Math.PI / 2 + i * Math.PI / 9;
                float r = (i % 2 == 0) ? s : s * 0.45f;
                path.lineTo(mx + (float) Math.cos(a) * r * 1.3f, my + (float) Math.sin(a) * r * 0.7f);
            }
            path.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(Guns.PITCH[gun] < 0 ? 0xFF7DF6FF : 0xFFFFC23A);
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

    private int nextReach(int dist) {
        for (int g = 0; g < Guns.COUNT; g++) if (dist < Guns.REACH[g]) return g;
        return -1;
    }

    private void drawHud(Canvas c) {
        int dist = runDistance();
        // ammo
        bulletIcon(c, 26 * u, 38 * u, 13 * u);
        shadowText(c, "x" + ammo, 42 * u, 46 * u, 20 * u, ammo > 0 ? 0xFFFFFFFF : 0xFFFFB0A8, Paint.Align.LEFT);

        // progress to the next gun
        int nu = nextReach(dist);
        float frac = 1f;
        int prev = 0;
        if (nu > 0) {
            prev = Guns.REACH[nu - 1];
            frac = (dist - prev) / (float) (Guns.REACH[nu] - prev);
        }
        float bl = 124 * u, br = W - 132 * u, cy = 37 * u;
        rect.set(bl - 10 * u, cy - 7 * u, br, cy + 7 * u);
        pill(c, rect, INK, 0);
        rect.set(bl, cy - 4 * u, bl + (br - bl - 10 * u) * Math.max(0, Math.min(1, frac)), cy + 4 * u);
        if (rect.width() > 3 * u) pill(c, rect, RED, 0);
        // best marker on the bar
        if (nu > 0 && bestAtStart > prev && bestAtStart < Guns.REACH[nu]) {
            float bf = (bestAtStart - prev) / (float) (Guns.REACH[nu] - prev);
            float mx = bl + (br - bl - 10 * u) * bf;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(mx, cy - 11 * u, 7 * u, p);
            path.reset();
            path.moveTo(mx - 5 * u, cy - 8 * u);
            path.lineTo(mx + 5 * u, cy - 8 * u);
            path.lineTo(mx, cy - 1 * u);
            path.close();
            c.drawPath(path, p);
            p.setColor(RED);
            c.drawCircle(mx, cy - 11 * u, 3 * u, p);
        }
        // percent badge
        rect.set(bl - 34 * u, cy - 12 * u, bl + 14 * u, cy + 12 * u);
        pill(c, rect, RED, INK);
        text(c, Math.round(Math.max(0, Math.min(1, frac)) * 100) + "%", rect.centerX(), cy + 5 * u, 13 * u, 0xFFFFFFFF, Paint.Align.CENTER);
        // next gun badge
        rect.set(br - 26 * u, cy - 15 * u, br + 22 * u, cy + 15 * u);
        pill(c, rect, INK, 0);
        int showGun = nu > 0 ? nu : Guns.COUNT - 1;
        c.save();
        c.translate(rect.centerX(), cy);
        c.scale(-30 * u, 30 * u);
        Guns.lockFill = 0xFFFFFFFF;
        Guns.lockLine = 0xFFFFFFFF;
        Guns.draw(c, p, path, showGun, nu > 0, 0, time);
        c.restore();
        Guns.lockFill = 0xFF1E1A26;
        Guns.lockLine = 0xFF000000;

        // distance pill
        rect.set(W - 118 * u, cy - 13 * u, W - 12 * u, cy + 13 * u);
        pill(c, rect, INK, 0);
        drawFlag(c, rect.left + 18 * u, cy, 0.8f);
        text(c, fmt(dist) + "m", rect.left + 32 * u, cy + 6 * u, 16 * u, 0xFFFFFFFF, Paint.Align.LEFT);
        if (collected > 0) {
            coinIcon(c, W - 100 * u, cy + 30 * u, 8 * u);
            shadowText(c, String.valueOf(collected), W - 88 * u, cy + 36 * u, 15 * u, 0xFFFFFFFF, Paint.Align.LEFT);
        }

        boolean grounded = time - contactT < 0.12f;
        if (!intro && grounded && restTime > 0.35f && ammo > 0) {
            float a = 0.6f + 0.4f * (float) Math.sin(time * 6);
            int alpha = (int) (255 * a);
            shadowText(c, "TAP TO FIRE!", W / 2f, H * 0.36f, 26 * u, (alpha << 24) | 0xFFFFFF, Paint.Align.CENTER);
        } else if (ammo == 0 && !grounded) {
            shadowText(c, "OUT OF AMMO", W / 2f, 150 * u, 15 * u, 0xFFFFE0E0, Paint.Align.CENTER);
        }
    }

    private void drawMenu(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x55E9E2C8);
        c.drawRect(0, 0, W, H, p);

        // top bar: bullets, best, coins, sound
        bulletIcon(c, 26 * u, 37 * u, 13 * u);
        shadowText(c, "x" + startAmmo(gun), 42 * u, 45 * u, 20 * u, 0xFFFFFFFF, Paint.Align.LEFT);
        drawTrophy(c, W / 2f - 48 * u, 33 * u, 12 * u);
        shadowText(c, fmt(best()) + "m", W / 2f - 28 * u, 44 * u, 24 * u, INK, Paint.Align.LEFT);
        String cs = fmt(Math.round(shownCoins));
        p.setTextSize(16 * u);
        float tw = p.measureText(cs);
        rect.set(rSound.left - 8 * u - tw - 44 * u, 20 * u, rSound.left - 8 * u, 54 * u);
        pill(c, rect, INK, COIN);
        coinIcon(c, rect.left + 17 * u, rect.centerY(), 10 * u);
        text(c, cs, rect.left + 33 * u, rect.centerY() + 6 * u, 16 * u, COIN, Paint.Align.LEFT);
        pill(c, rSound, INK, 0);
        text(c, sounds.enabled ? "♪" : "×", rSound.centerX(), rSound.centerY() + 7 * u, 20 * u, sounds.enabled ? 0xFFFFFFFF : 0xFF8A8F9C, Paint.Align.CENTER);

        // equipped gun
        float ly = rUp[0].top - 52 * u;
        String eq = Guns.NAMES[gun];
        shadowText(c, eq, W / 2f, ly, 18 * u, 0xFFFFFFFF, Paint.Align.CENTER);
        text(c, Guns.RARITY[Guns.TIER[gun]] + "  ·  " + Guns.perkText(gun), W / 2f, ly + 17 * u, 11 * u, Guns.RARITY_COL[Guns.TIER[gun]], Paint.Align.CENTER);

        // powerups banner and cards
        float bannerY = rUp[0].top - 12 * u;
        rect.set(rUp[0].left + 10 * u, bannerY - 20 * u, rUp[3].right - 10 * u, bannerY + 6 * u);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xDDEBD5A8);
        c.drawRoundRect(rect, 6 * u, 6 * u, p);
        text(c, "Buy a POWERUP to upgrade your gun", W / 2f, bannerY - 3 * u, 12.5f * u, 0xFF4A3A2A, Paint.Align.CENTER);
        for (int i = 0; i < 4; i++) drawUpgrade(c, i);

        // fire button
        float pulse = 1f + 0.03f * (float) Math.sin(time * 5);
        c.save();
        c.scale(pulse, pulse, rFire.centerX(), rFire.centerY());
        pill(c, rFire, INK, 0xFFF4F1EA);
        text(c, "TAP TO FIRE!", rFire.centerX(), rFire.centerY() + 8 * u, 22 * u, 0xFFFFFFFF, Paint.Align.CENTER);
        c.restore();

        // armory button
        float acx = rArmory.centerX(), acy = rArmory.centerY(), ar = rArmory.width() / 2f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFF4F1EA);
        c.drawCircle(acx, acy, ar, p);
        p.setColor(0xFF6A3A2A);
        c.drawCircle(acx, acy, ar * 0.86f, p);
        p.setColor(0xFF2A2030);
        c.drawCircle(acx, acy, ar * 0.74f, p);
        c.save();
        c.translate(acx, acy + 4 * u);
        c.rotate(-20);
        c.scale(-ar * 0.9f, ar * 0.9f);
        Guns.draw(c, p, path, gun, false, 0, time);
        c.restore();
        text(c, "ARMORY", acx, acy - ar * 0.38f, 11 * u, 0xFFF2D27A, Paint.Align.CENTER);
        if (anyUnseen()) {
            float bx = acx + ar * 0.72f, by = acy - ar * 0.72f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(RED);
            c.drawCircle(bx, by, 11 * u, p);
            text(c, "!", bx, by + 5 * u, 15 * u, 0xFFFFFFFF, Paint.Align.CENTER);
        }

        String stats = "Runs " + fmt(prefs.getInt("runs", 0)) + "  ·  Crates " + fmt(prefs.getInt("crates", 0)) + "  ·  Total " + fmt(prefs.getInt("total", 0)) + "m";
        text(c, stats, (rArmory.right + W) / 2f, H - 40 * u, 11 * u, 0xFF5F574B, Paint.Align.CENTER);
        int owned = Integer.bitCount(unlockMask() & ((1 << Guns.COUNT) - 1));
        text(c, owned + "/" + Guns.COUNT + " guns unlocked", (rArmory.right + W) / 2f, H - 58 * u, 12 * u, INK, Paint.Align.CENTER);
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

    private void drawUpgrade(Canvas c, int slot) {
        int i = UP_ORDER[slot];
        RectF r = rUp[slot];
        c.save();
        if (upShake[slot] > 0) c.translate((float) Math.sin(upShake[slot] * 60) * 5 * u, 0);
        int lv = level(i);
        boolean max = lv >= UP_MAX[i];
        int cst = cost(i);
        boolean afford = !max && coins() >= cst;
        float band = 28 * u;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF5C5560);
        c.drawRoundRect(r, 10 * u, 10 * u, p);
        c.save();
        c.clipRect(r.left, r.bottom - band - 18 * u, r.right, r.bottom);
        p.setColor(afford || max ? UP_COL[i] : 0xFFB9B1A2);
        c.drawRoundRect(r, 10 * u, 10 * u, p);
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * u);
        p.setColor(INK);
        c.drawRoundRect(r, 10 * u, 10 * u, p);
        // badge
        float ir = Math.min(r.width() * 0.34f, 26 * u);
        float icx = r.centerX(), icy = r.top + ir + 8 * u;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFEDE5D2);
        c.drawCircle(icx, icy, ir, p);
        p.setColor(INK);
        c.drawCircle(icx, icy, ir * 0.8f, p);
        drawUpIcon(c, i, icx, icy, ir * 0.5f);
        // name and gain on the coloured strip
        float ny = r.bottom - band - 6 * u;
        text(c, UP_NAMES[i], r.centerX(), ny, 8 * u, INK, Paint.Align.CENTER);
        text(c, UP_GAIN[i] + "  Lv " + lv, r.centerX(), ny - 11 * u, 8.5f * u, 0xFFFFFFFF, Paint.Align.CENTER);
        // cost
        float by = r.bottom - band / 2f;
        rect.set(r.left + 5 * u, r.bottom - band + 3 * u, r.right - 5 * u, r.bottom - 4 * u);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x33000000);
        c.drawRoundRect(rect, 8 * u, 8 * u, p);
        if (max) {
            text(c, "MAX", r.centerX(), by + 5 * u, 13 * u, 0xFFFFFFFF, Paint.Align.CENTER);
        } else {
            String s = fmt(cst);
            p.setTextSize(13 * u);
            float w = p.measureText(s) + 18 * u;
            coinIcon(c, r.centerX() - w / 2f + 7 * u, by, 7 * u);
            text(c, s, r.centerX() - w / 2f + 17 * u, by + 5 * u, 13 * u, afford ? 0xFFFFFFFF : 0xFFF2EEE6, Paint.Align.LEFT);
        }
        c.restore();
    }

    private void drawUpIcon(Canvas c, int i, float x, float y, float s) {
        int col = UP_COL[i];
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        switch (i) {
            case 0: // bullet with burst
                for (int k = 0; k < 8; k++) {
                    double a = k * Math.PI / 4;
                    c.drawCircle(x + (float) Math.cos(a) * s * 0.95f, y + (float) Math.sin(a) * s * 0.95f, s * 0.14f, p);
                }
                rect.set(x - s * 0.28f, y - s * 0.2f, x + s * 0.28f, y + s * 0.65f);
                c.drawRect(rect, p);
                rect.set(x - s * 0.28f, y - s * 0.65f, x + s * 0.28f, y + s * 0.05f);
                c.drawOval(rect, p);
                break;
            case 1: // "1"
                text(c, "1", x, y + s * 0.62f, s * 1.9f, col, Paint.Align.CENTER);
                break;
            case 2: // three bullets
                for (int k = -1; k <= 1; k++) {
                    float bx = x + k * s * 0.55f;
                    rect.set(bx - s * 0.18f, y - s * 0.2f, bx + s * 0.18f, y + s * 0.8f);
                    c.drawRect(rect, p);
                    rect.set(bx - s * 0.18f, y - s * 0.7f, bx + s * 0.18f, y + s * 0.05f);
                    c.drawOval(rect, p);
                }
                break;
            default: // ammo crate
                rect.set(x - s, y - s * 0.7f, x + s, y + s * 0.7f);
                c.drawRoundRect(rect, s * 0.15f, s * 0.15f, p);
                p.setColor(INK);
                for (int k = -1; k <= 1; k++) c.drawRect(x + k * s * 0.45f - s * 0.1f, y - s * 0.4f, x + k * s * 0.45f + s * 0.1f, y + s * 0.4f, p);
                break;
        }
    }

    private void drawArmory(Canvas c) {
        c.drawColor(0xFF2C3B5E);
        // soft diagonal pattern
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(16 * u);
        p.setColor(0x10FFFFFF);
        for (float x = -H; x < W; x += 60 * u) c.drawLine(x, H, x + H * 0.6f, 0, p);
        // grid
        c.save();
        c.clipRect(0, armTop() - 8 * u, W, H - 80 * u);
        Guns.lockFill = 0xFFFFFFFF;
        Guns.lockLine = 0xFFFFFFFF;
        for (int g = 0; g < Guns.COUNT; g++) {
            armCard(g, rect);
            if (rect.bottom < armTop() - 10 * u || rect.top > H) continue;
            drawArmCard(c, g, new RectF(rect));
        }
        c.restore();
        // header
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF2C3B5E);
        c.drawRect(0, 0, W, armTop() - 8 * u, p);
        shadowText(c, "ARMORY", W / 2f, 56 * u, 28 * u, 0xFFF2C14E, Paint.Align.CENTER);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * u);
        p.setColor(0xFFF2C14E);
        c.drawLine(W / 2f - 70 * u, 66 * u, W / 2f + 70 * u, 66 * u, p);
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            c.save();
            c.translate(W / 2f + sgn * 100 * u, 44 * u);
            c.rotate(sgn * 25);
            c.scale(-sgn * 34 * u, 34 * u);
            Guns.lockFill = 0xFFF2C14E;
            Guns.lockLine = 0xFFF2C14E;
            Guns.draw(c, p, path, 1, true, 0, time);
            c.restore();
        }
        text(c, Integer.bitCount(unlockMask() & ((1 << Guns.COUNT) - 1)) + "/" + Guns.COUNT + " unlocked  ·  best " + fmt(best()) + "m", W / 2f, 84 * u, 11 * u, 0xFFB8C2DA, Paint.Align.CENTER);
        // footer
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF2C3B5E);
        c.drawRect(0, H - 80 * u, W, H, p);
        p.setColor(0xFFF4F1EA);
        c.drawCircle(rArmBack.centerX(), rArmBack.centerY(), rArmBack.width() / 2f, p);
        p.setColor(INK);
        c.drawCircle(rArmBack.centerX(), rArmBack.centerY(), rArmBack.width() / 2f - 4 * u, p);
        path.reset();
        float bx = rArmBack.centerX(), by = rArmBack.centerY();
        path.moveTo(bx - 9 * u, by);
        path.lineTo(bx + 6 * u, by - 9 * u);
        path.lineTo(bx + 6 * u, by + 9 * u);
        path.close();
        p.setColor(0xFFF4F1EA);
        c.drawPath(path, p);
        text(c, "Tap a gun to equip it", (rArmBack.right + W) / 2f, by + 5 * u, 12 * u, 0xFFB8C2DA, Paint.Align.CENTER);
        Guns.lockFill = 0xFF1E1A26;
        Guns.lockLine = 0xFF000000;
    }

    private void drawArmCard(Canvas c, int g, RectF r) {
        boolean ok = unlocked(g);
        boolean eq = g == gun;
        int tier = Guns.TIER[g];
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF1F2A44);
        c.drawRoundRect(r, 10 * u, 10 * u, p);
        float band = 20 * u;
        c.save();
        c.clipRect(r.left, r.bottom - band, r.right, r.bottom);
        p.setColor(ok ? Guns.RARITY_COL[tier] : 0xFF4A556E);
        c.drawRoundRect(r, 10 * u, 10 * u, p);
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth((eq ? 3 : 2) * u);
        p.setColor(eq ? TEAL : 0xFF3A4A6E);
        c.drawRoundRect(r, 10 * u, 10 * u, p);
        text(c, Guns.NAMES[g].toUpperCase(Locale.US), r.centerX(), r.top + 16 * u, 9.5f * u, 0xFFFFFFFF, Paint.Align.CENTER);
        text(c, Guns.RARITY[tier], r.centerX(), r.top + 28 * u, 8 * u, Guns.RARITY_COL[tier], Paint.Align.CENTER);
        c.save();
        c.translate(r.centerX(), r.top + (r.height() - band) * 0.6f);
        float s = r.width() * (Guns.SHAPE[g] == 3 ? 0.46f : 0.62f);
        c.scale(-s, s);
        Guns.draw(c, p, path, g, !ok, 0, time);
        c.restore();
        String foot = ok ? Guns.perkText(g) : "Reach " + fmt(Guns.REACH[g]) + "m";
        text(c, foot, r.centerX(), r.bottom - 6 * u, 9 * u, 0xFFFFFFFF, Paint.Align.CENTER);
        if (eq) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * u);
            p.setColor(TEAL);
            path.reset();
            path.moveTo(r.left + 8 * u, r.top + 12 * u);
            path.lineTo(r.left + 12 * u, r.top + 16 * u);
            path.lineTo(r.left + 19 * u, r.top + 7 * u);
            c.drawPath(path, p);
        } else if (!ok) {
            // padlock
            float lx = r.left + 13 * u, ly = r.top + 13 * u;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * u);
            p.setColor(0xFFB8C2DA);
            rect.set(lx - 4 * u, ly - 7 * u, lx + 4 * u, ly + 1 * u);
            c.drawArc(rect, 180, 180, false, p);
            p.setStyle(Paint.Style.FILL);
            rect.set(lx - 6 * u, ly - 2 * u, lx + 6 * u, ly + 7 * u);
            c.drawRoundRect(rect, 2 * u, 2 * u, p);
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
        RectF r1 = new RectF(px + 24 * u, py + 62 * u, px + pw - 24 * u, py + 102 * u);
        pill(c, r1, INK, 0);
        drawFlag(c, r1.left + 24 * u, r1.centerY(), 1f);
        text(c, fmt(Math.round(runDist * tally)) + "m", r1.left + 48 * u, r1.centerY() + 8 * u, 22 * u, 0xFFFFFFFF, Paint.Align.LEFT);
        if (newBest && tally >= 1f) {
            float a = 0.75f + 0.25f * (float) Math.sin(time * 8);
            text(c, "NEW BEST!", r1.right - 14 * u, r1.centerY() + 6 * u, 14 * u, ((int) (255 * a) << 24) | 0xFFD54F, Paint.Align.RIGHT);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFE27A);
        path.reset();
        float ay = py + 120 * u;
        path.moveTo(W / 2f - 14 * u, ay);
        path.lineTo(W / 2f + 14 * u, ay);
        path.lineTo(W / 2f, ay + 14 * u);
        path.close();
        c.drawPath(path, p);
        RectF r2 = new RectF(px + 24 * u, py + 146 * u, px + pw - 24 * u, py + 186 * u);
        pill(c, r2, INK, 0);
        coinIcon(c, r2.left + 24 * u, r2.centerY(), 11 * u);
        text(c, fmt(Math.round(runCoins * tally)), r2.left + 48 * u, r2.centerY() + 8 * u, 22 * u, 0xFFFFFFFF, Paint.Align.LEFT);
        if (collected > 0)
            text(c, "incl. " + collected + " picked up", r2.right - 14 * u, r2.centerY() + 5 * u, 11 * u, 0xFFB8BED0, Paint.Align.RIGHT);
        text(c, runShots + " shots  ·  " + cratesHit + " crates", W / 2f, py + 208 * u, 12 * u, 0xFFCDD2E0, Paint.Align.CENTER);
        rCollect.offsetTo(rCollect.left, py + ph - 76 * u);
        pill(c, rCollect, INK, 0xFFF4F1EA);
        text(c, "COLLECT", rCollect.centerX(), rCollect.centerY() + 7.5f * u, 21 * u, 0xFFFFFFFF, Paint.Align.CENTER);
    }

    private void drawFlag(Canvas c, float x, float y, float sc) {
        float s = u * sc;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * s);
        p.setColor(0xFFFFFFFF);
        c.drawLine(x - 6 * s, y + 11 * s, x - 6 * s, y - 11 * s, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(RED);
        path.reset();
        path.moveTo(x - 6 * s, y - 11 * s);
        path.lineTo(x + 10 * s, y - 5 * s);
        path.lineTo(x - 6 * s, y + 1 * s);
        path.close();
        c.drawPath(path, p);
    }

    private void drawToast(Canvas c) {
        float a = Math.min(1f, toastT / 0.3f);
        p.setTextSize(13 * u);
        float tw = p.measureText(toast) + 32 * u;
        tw = Math.min(tw, W - 20 * u);
        float y = screen == PLAY ? 100 * u : (screen == MENU ? rFire.bottom + 14 * u : H - 130 * u);
        rect.set(W / 2f - tw / 2f, y, W / 2f + tw / 2f, y + 34 * u);
        p.setStyle(Paint.Style.FILL);
        p.setColor(INK);
        p.setAlpha((int) (235 * a));
        c.drawRoundRect(rect, 17 * u, 17 * u, p);
        p.setAlpha(255);
        text(c, toast, W / 2f, y + 22 * u, 13 * u, ((int) (255 * a) << 24) | 0xFFFFFF, Paint.Align.CENTER);
    }
}
